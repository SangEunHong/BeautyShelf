package com.beautyshelf.productimage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class KakaoImageSearchProvider implements ProductImageProvider {

    private static final int CANDIDATE_LIMIT = 3;
    private static final int MINIMUM_IMAGE_SIZE = 300;
    private static final int MAX_URL_CHECKS_PER_SEARCH = 6;
    private static final double MAX_LANDSCAPE_RATIO = 2.0;
    private static final double MAX_PORTRAIT_RATIO = 2.5;

    private final KakaoImageSearchClient kakaoImageSearchClient;
    private final ProductImageUrlVerifier imageUrlVerifier;
    private final ProductImageSourcePolicy sourcePolicy;

    public KakaoImageSearchProvider(
        KakaoImageSearchClient kakaoImageSearchClient,
        ProductImageUrlVerifier imageUrlVerifier,
        ProductImageSourcePolicy sourcePolicy
    ) {
        this.kakaoImageSearchClient = kakaoImageSearchClient;
        this.imageUrlVerifier = imageUrlVerifier;
        this.sourcePolicy = sourcePolicy;
    }

    @Override
    public List<ProductImageCandidateResponse> findCandidates(ProductImageSearchQuery query) {
        List<String> searchTexts = query.toKakaoImageSearchTexts();
        if (searchTexts.isEmpty()) {
            return List.of();
        }

        Map<String, RankedCandidate> candidatesByUrl = new LinkedHashMap<>();
        Map<String, Boolean> accessibilityByUrl = new HashMap<>();
        for (String searchText : searchTexts) {
            for (KakaoImageSearchDocument document : kakaoImageSearchClient.search(searchText)) {
                RankedCandidate candidate = toRankedCandidate(document, query);
                if (candidate != null) {
                    candidatesByUrl.merge(
                        candidate.response().imageUrl(),
                        candidate,
                        (existing, next) -> next.score() > existing.score() ? next : existing
                    );
                }
            }

            verifyHighestRankedCandidates(candidatesByUrl.values(), accessibilityByUrl);
            List<ProductImageCandidateResponse> validCandidates = validCandidates(candidatesByUrl.values(), accessibilityByUrl);
            if (validCandidates.size() >= CANDIDATE_LIMIT) {
                return validCandidates.subList(0, CANDIDATE_LIMIT);
            }
        }

        return validCandidates(candidatesByUrl.values(), accessibilityByUrl);
    }

    private RankedCandidate toRankedCandidate(KakaoImageSearchDocument document, ProductImageSearchQuery query) {
        if (!hasUsableDimensions(document) || sourcePolicy.isBlocked(document)) {
            return null;
        }
        String imageUrl = selectImageUrl(document);
        if (imageUrl == null) {
            return null;
        }

        int score = qualityScore(document, imageUrl);
        String sourceName = StringUtils.hasText(document.displaySiteName())
            ? document.displaySiteName().trim()
            : null;
        ProductImageCandidateResponse response = new ProductImageCandidateResponse(
            sourceName != null ? sourceName : query.displayName(),
            imageUrl,
            blankToNull(document.docUrl()),
            null,
            sourceName,
            score
        );
        return new RankedCandidate(response, score);
    }

    int qualityScore(KakaoImageSearchDocument document, String imageUrl) {
        int score = 0;
        if (sourcePolicy.isTrusted(document, imageUrl)) {
            score += 90;
        }
        if (sourcePolicy.hasOfficialOrCommerceSignal(document)) {
            score += 55;
        }
        if (imageUrl.toLowerCase(Locale.ROOT).startsWith("https://")) {
            score += 15;
        }
        int shortestEdge = Math.min(document.width(), document.height());
        if (shortestEdge >= 1_000) {
            score += 25;
        } else if (shortestEdge >= 500) {
            score += 15;
        }
        double ratio = (double) document.width() / document.height();
        if (ratio >= 0.8 && ratio <= 1.25) {
            score += 25;
        } else if (ratio >= 0.55 && ratio <= 1.5) {
            score += 14;
        }
        if (StringUtils.hasText(document.imageUrl()) && imageUrl.equals(document.imageUrl().trim())) {
            score += 10;
        }
        return score;
    }

    private void verifyHighestRankedCandidates(
        Iterable<RankedCandidate> candidates,
        Map<String, Boolean> accessibilityByUrl
    ) {
        List<RankedCandidate> uncheckedCandidates = new ArrayList<>();
        for (RankedCandidate candidate : candidates) {
            if (!accessibilityByUrl.containsKey(candidate.response().imageUrl())) {
                uncheckedCandidates.add(candidate);
            }
        }
        uncheckedCandidates.sort(Comparator.comparingInt(RankedCandidate::score).reversed());
        if (uncheckedCandidates.size() > MAX_URL_CHECKS_PER_SEARCH) {
            uncheckedCandidates = uncheckedCandidates.subList(0, MAX_URL_CHECKS_PER_SEARCH);
        }
        if (uncheckedCandidates.isEmpty()) {
            return;
        }

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Map<RankedCandidate, Future<Boolean>> checks = new LinkedHashMap<>();
            for (RankedCandidate candidate : uncheckedCandidates) {
                checks.put(candidate, executor.submit(
                    () -> imageUrlVerifier.isAccessibleImage(candidate.response().imageUrl())
                ));
            }
            for (Map.Entry<RankedCandidate, Future<Boolean>> check : checks.entrySet()) {
                boolean accessible = false;
                try {
                    accessible = Boolean.TRUE.equals(check.getValue().get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                } catch (Exception exception) {
                    accessible = false;
                }
                accessibilityByUrl.put(check.getKey().response().imageUrl(), accessible);
            }
        }
    }

    private List<ProductImageCandidateResponse> validCandidates(
        Iterable<RankedCandidate> candidates,
        Map<String, Boolean> accessibilityByUrl
    ) {
        List<RankedCandidate> valid = new ArrayList<>();
        for (RankedCandidate candidate : candidates) {
            if (Boolean.TRUE.equals(accessibilityByUrl.get(candidate.response().imageUrl()))) {
                valid.add(candidate);
            }
        }
        return valid.stream()
            .sorted(Comparator.comparingInt(RankedCandidate::score).reversed())
            .limit(CANDIDATE_LIMIT)
            .map(RankedCandidate::response)
            .toList();
    }

    private boolean hasUsableDimensions(KakaoImageSearchDocument document) {
        if (document.width() == null
            || document.height() == null
            || document.width() < MINIMUM_IMAGE_SIZE
            || document.height() < MINIMUM_IMAGE_SIZE) {
            return false;
        }
        double landscapeRatio = (double) document.width() / document.height();
        double portraitRatio = (double) document.height() / document.width();
        return landscapeRatio <= MAX_LANDSCAPE_RATIO && portraitRatio <= MAX_PORTRAIT_RATIO;
    }

    private String selectImageUrl(KakaoImageSearchDocument document) {
        if (isHttpsUrl(document.imageUrl())) {
            return document.imageUrl().trim();
        }
        if (isHttpsUrl(document.thumbnailUrl())) {
            return document.thumbnailUrl().trim();
        }
        if (isHttpUrl(document.imageUrl())) {
            return document.imageUrl().trim();
        }
        if (isHttpUrl(document.thumbnailUrl())) {
            return document.thumbnailUrl().trim();
        }
        return null;
    }

    private boolean isHttpsUrl(String value) {
        return hasScheme(value, "https");
    }

    private boolean isHttpUrl(String value) {
        return hasScheme(value, "http");
    }

    private boolean hasScheme(String value, String scheme) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        try {
            java.net.URI uri = java.net.URI.create(value.trim());
            return scheme.equalsIgnoreCase(uri.getScheme()) && StringUtils.hasText(uri.getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private record RankedCandidate(ProductImageCandidateResponse response, int score) {
    }
}

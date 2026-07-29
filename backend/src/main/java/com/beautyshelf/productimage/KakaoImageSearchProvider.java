package com.beautyshelf.productimage;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class KakaoImageSearchProvider implements ProductImageProvider {

    private static final int CANDIDATE_LIMIT = 3;
    private static final int MINIMUM_IMAGE_SIZE = 300;
    private static final int MAX_URL_CHECKS_PER_SEARCH = 6;
    private static final double MAX_LANDSCAPE_RATIO = 2.0;
    private static final double MAX_PORTRAIT_RATIO = 2.5;
    private static final Set<String> BLOCKED_COLLECTIONS = Set.of("blog", "cafe", "news", "community");
    private static final Set<String> BLOCKED_DOMAINS = Set.of(
        "blog.naver.com",
        "cafe.naver.com",
        "post.naver.com",
        "tistory.com",
        "cafe.daum.net",
        "news.daum.net",
        "n.news.naver.com"
    );
    private static final Set<String> BLOCKED_SITE_SIGNALS = Set.of(
        "네이버블로그",
        "네이버카페",
        "네이버포스트",
        "티스토리",
        "다음카페",
        "디시인사이드",
        "더쿠",
        "인스티즈",
        "뽐뿌",
        "클리앙"
    );

    private final KakaoImageSearchClient kakaoImageSearchClient;
    private final ProductImageUrlVerifier imageUrlVerifier;
    private final Set<String> trustedDomains;

    public KakaoImageSearchProvider(
        KakaoImageSearchClient kakaoImageSearchClient,
        ProductImageUrlVerifier imageUrlVerifier,
        @Value("${app.kakao.image-search-trusted-domains:oliveyoung.co.kr}") String trustedDomains
    ) {
        this.kakaoImageSearchClient = kakaoImageSearchClient;
        this.imageUrlVerifier = imageUrlVerifier;
        this.trustedDomains = parseDomains(trustedDomains);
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
        if (!hasUsableDimensions(document) || isBlockedSource(document)) {
            return null;
        }
        String imageUrl = selectImageUrl(document);
        if (imageUrl == null) {
            return null;
        }

        int score = qualityScore(document, imageUrl);
        String title = StringUtils.hasText(document.displaySiteName())
            ? document.displaySiteName().trim()
            : query.displayName();
        ProductImageCandidateResponse response = new ProductImageCandidateResponse(
            title,
            imageUrl,
            blankToNull(document.docUrl()),
            null,
            blankToNull(document.displaySiteName()),
            score
        );
        return new RankedCandidate(response, score);
    }

    int qualityScore(KakaoImageSearchDocument document, String imageUrl) {
        int score = 0;
        String sourceHost = hostOf(document.docUrl());
        String imageHost = hostOf(imageUrl);
        if (isTrustedDomain(sourceHost) || isTrustedDomain(imageHost)) {
            score += 80;
        }
        if (hasOfficialSignal(document)) {
            score += 50;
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
        } else if (ratio >= 0.67 && ratio <= 1.5) {
            score += 12;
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

    private boolean isBlockedSource(KakaoImageSearchDocument document) {
        String collection = normalizeSignal(document.collection());
        if (BLOCKED_COLLECTIONS.contains(collection)) {
            return true;
        }
        String siteName = normalizeSignal(document.displaySiteName());
        if (BLOCKED_SITE_SIGNALS.stream().anyMatch(siteName::contains)) {
            return true;
        }
        String sourceHost = hostOf(document.docUrl());
        return BLOCKED_DOMAINS.stream().anyMatch(blocked -> matchesDomain(sourceHost, blocked));
    }

    private boolean hasOfficialSignal(KakaoImageSearchDocument document) {
        String siteName = normalizeSignal(document.displaySiteName());
        return siteName.contains("공식") || siteName.contains("official");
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

    private boolean isTrustedDomain(String host) {
        return trustedDomains.stream().anyMatch(domain -> matchesDomain(host, domain));
    }

    private Set<String> parseDomains(String values) {
        Set<String> domains = new LinkedHashSet<>();
        if (!StringUtils.hasText(values)) {
            return domains;
        }
        for (String value : values.split(",")) {
            String domain = value.trim().toLowerCase(Locale.ROOT);
            if (StringUtils.hasText(domain)) {
                domains.add(domain);
            }
        }
        return Set.copyOf(domains);
    }

    private boolean matchesDomain(String host, String domain) {
        return StringUtils.hasText(host) && (host.equals(domain) || host.endsWith("." + domain));
    }

    private String hostOf(String value) {
        if (!StringUtils.hasText(value)) {
            return "";
        }
        try {
            URI uri = URI.create(value.trim());
            return uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException exception) {
            return "";
        }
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
            URI uri = URI.create(value.trim());
            return scheme.equalsIgnoreCase(uri.getScheme()) && StringUtils.hasText(uri.getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private String normalizeSignal(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private record RankedCandidate(ProductImageCandidateResponse response, int score) {
    }
}
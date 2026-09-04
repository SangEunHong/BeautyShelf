package com.beautyshelf.productimage;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class KakaoImageSearchProvider implements ProductImageProvider {

    private static final int CANDIDATE_LIMIT = 3;
    private static final int MAX_SEARCH_QUERIES = 3;
    private static final int MAX_PAGES_PER_QUERY = 2;
    private static final int MAX_KAKAO_CALLS = 6;
    private static final int MAX_DOCUMENT_VALIDATIONS = 30;
    private static final int MAX_NEW_DOCUMENT_VALIDATIONS_PER_SELECTION = 8;
    private static final int STRICT_MINIMUM_SIZE = 500;
    private static final int BALANCED_MINIMUM_SIZE = 300;
    private static final int RECOVERY_MINIMUM_SIZE = 200;
    private static final double HARD_MAX_LANDSCAPE_RATIO = 3.0;
    private static final double HARD_MAX_PORTRAIT_RATIO = 4.0;
    private static final double STRICT_MAX_LANDSCAPE_RATIO = 1.8;
    private static final double STRICT_MAX_PORTRAIT_RATIO = 2.5;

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
        List<String> searchTexts = query.toKakaoImageSearchTexts().stream()
            .limit(MAX_SEARCH_QUERIES)
            .toList();
        if (searchTexts.isEmpty()) {
            return List.of();
        }

        Map<String, RankedDocument> documentsByKey = new LinkedHashMap<>();
        VerificationState verificationState = new VerificationState();
        int kakaoCalls = 0;

        for (String searchText : searchTexts) {
            for (int page = 1; page <= MAX_PAGES_PER_QUERY && kakaoCalls < MAX_KAKAO_CALLS; page++) {
                KakaoImageSearchPage searchPage = kakaoImageSearchClient.search(searchText, page);
                kakaoCalls++;
                collectDocuments(documentsByKey, searchPage.documents());

                List<ProductImageCandidateResponse> candidates = selectCandidates(
                    documentsByKey.values(), query, verificationState
                );
                if (candidates.size() >= CANDIDATE_LIMIT) {
                    return candidates;
                }
                if (searchPage.end()) {
                    break;
                }
            }
        }

        return selectCandidates(documentsByKey.values(), query, verificationState);
    }

    private void collectDocuments(
        Map<String, RankedDocument> documentsByKey,
        List<KakaoImageSearchDocument> documents
    ) {
        for (KakaoImageSearchDocument document : documents) {
            if (!passesHardFilters(document)) {
                continue;
            }
            String key = documentKey(document);
            RankedDocument ranked = new RankedDocument(document, qualityScore(document));
            documentsByKey.merge(key, ranked, (existing, next) -> next.score() > existing.score() ? next : existing);
        }
    }

    private List<ProductImageCandidateResponse> selectCandidates(
        Iterable<RankedDocument> documents,
        ProductImageSearchQuery query,
        VerificationState verificationState
    ) {
        Map<String, ProductImageCandidateResponse> selectedByUrl = new LinkedHashMap<>();
        int validationLimit = Math.min(
            MAX_DOCUMENT_VALIDATIONS,
            verificationState.documentValidations + MAX_NEW_DOCUMENT_VALIDATIONS_PER_SELECTION
        );
        for (SelectionStage stage : SelectionStage.values()) {
            List<RankedDocument> eligible = new ArrayList<>();
            for (RankedDocument document : documents) {
                if (isEligibleForStage(document.document(), stage)) {
                    eligible.add(document);
                }
            }
            eligible.sort(Comparator.comparingInt(RankedDocument::score).reversed());

            for (RankedDocument ranked : eligible) {
                if (selectedByUrl.size() >= CANDIDATE_LIMIT) {
                    return List.copyOf(selectedByUrl.values());
                }
                String imageUrl = resolveAccessibleImageUrl(ranked.document(), verificationState, validationLimit);
                if (!StringUtils.hasText(imageUrl) || selectedByUrl.containsKey(imageUrl)) {
                    continue;
                }
                selectedByUrl.put(imageUrl, toResponse(ranked, query, imageUrl));
            }
        }
        return List.copyOf(selectedByUrl.values());
    }

    private String resolveAccessibleImageUrl(
        KakaoImageSearchDocument document,
        VerificationState state,
        int validationLimit
    ) {
        String documentKey = documentKey(document);
        if (state.resolvedUrlsByDocument.containsKey(documentKey)) {
            return state.resolvedUrlsByDocument.get(documentKey);
        }
        if (state.attemptedDocuments.contains(documentKey)
            || state.documentValidations >= validationLimit) {
            return null;
        }

        state.attemptedDocuments.add(documentKey);
        state.documentValidations++;
        for (String url : candidateUrls(document)) {
            boolean accessible = state.accessibilityByUrl.computeIfAbsent(url, imageUrlVerifier::isAccessibleImage);
            if (accessible) {
                state.resolvedUrlsByDocument.put(documentKey, url);
                return url;
            }
        }
        return null;
    }

    private List<String> candidateUrls(KakaoImageSearchDocument document) {
        Set<String> urls = new LinkedHashSet<>();
        if (isHttpUrl(document.imageUrl())) {
            urls.add(document.imageUrl().trim());
        }
        if (isHttpUrl(document.thumbnailUrl())) {
            urls.add(document.thumbnailUrl().trim());
        }
        return List.copyOf(urls);
    }

    private ProductImageCandidateResponse toResponse(
        RankedDocument ranked,
        ProductImageSearchQuery query,
        String imageUrl
    ) {
        KakaoImageSearchDocument document = ranked.document();
        String sourceName = StringUtils.hasText(document.displaySiteName())
            ? document.displaySiteName().trim()
            : null;
        return new ProductImageCandidateResponse(
            sourceName != null ? sourceName : query.displayName(),
            imageUrl,
            blankToNull(document.docUrl()),
            null,
            sourceName,
            ranked.score()
        );
    }

    int qualityScore(KakaoImageSearchDocument document) {
        int score = 0;
        String preferredUrl = preferredUrl(document);
        if (sourcePolicy.isTrusted(document, preferredUrl)) {
            score += 90;
        }
        if (sourcePolicy.hasOfficialOrCommerceSignal(document)) {
            score += 55;
        }
        if (StringUtils.hasText(document.displaySiteName())) {
            score += 5;
        } else {
            score -= 10;
        }
        if (StringUtils.hasText(preferredUrl) && preferredUrl.toLowerCase(Locale.ROOT).startsWith("https://")) {
            score += 15;
        }
        int shortestEdge = Math.min(document.width(), document.height());
        if (shortestEdge >= 1_000) {
            score += 25;
        } else if (shortestEdge >= 500) {
            score += 15;
        } else if (shortestEdge >= 300) {
            score += 5;
        } else {
            score -= 5;
        }
        double ratio = ratio(document);
        if (ratio >= 0.8 && ratio <= 1.25) {
            score += 25;
        } else if (ratio >= 0.5 && ratio <= 2.0) {
            score += 10;
        } else {
            score -= 10;
        }
        if (isHttpUrl(document.imageUrl())) {
            score += 10;
        }
        return score;
    }

    private boolean passesHardFilters(KakaoImageSearchDocument document) {
        if (sourcePolicy.isBlocked(document)
            || document.width() == null
            || document.height() == null
            || document.width() < RECOVERY_MINIMUM_SIZE
            || document.height() < RECOVERY_MINIMUM_SIZE
            || candidateUrls(document).isEmpty()) {
            return false;
        }
        double landscapeRatio = ratio(document);
        double portraitRatio = 1.0 / landscapeRatio;
        return landscapeRatio <= HARD_MAX_LANDSCAPE_RATIO && portraitRatio <= HARD_MAX_PORTRAIT_RATIO;
    }

    private boolean isEligibleForStage(KakaoImageSearchDocument document, SelectionStage stage) {
        int shortestEdge = Math.min(document.width(), document.height());
        if (stage == SelectionStage.STRICT) {
            double landscapeRatio = ratio(document);
            double portraitRatio = 1.0 / landscapeRatio;
            return shortestEdge >= STRICT_MINIMUM_SIZE
                && landscapeRatio <= STRICT_MAX_LANDSCAPE_RATIO
                && portraitRatio <= STRICT_MAX_PORTRAIT_RATIO
                && (sourcePolicy.isTrusted(document, preferredUrl(document))
                    || sourcePolicy.hasOfficialOrCommerceSignal(document));
        }
        if (stage == SelectionStage.BALANCED) {
            return shortestEdge >= BALANCED_MINIMUM_SIZE;
        }
        return shortestEdge >= RECOVERY_MINIMUM_SIZE;
    }

    private double ratio(KakaoImageSearchDocument document) {
        return (double) document.width() / document.height();
    }

    private String preferredUrl(KakaoImageSearchDocument document) {
        if (isHttpUrl(document.imageUrl())) {
            return document.imageUrl().trim();
        }
        if (isHttpUrl(document.thumbnailUrl())) {
            return document.thumbnailUrl().trim();
        }
        return "";
    }

    private String documentKey(KakaoImageSearchDocument document) {
        return String.join("|", nullToEmpty(document.imageUrl()), nullToEmpty(document.thumbnailUrl()));
    }

    private boolean isHttpUrl(String value) {
        if (!StringUtils.hasText(value)) {
            return false;
        }
        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            return (scheme.equals("http") || scheme.equals("https")) && StringUtils.hasText(uri.getHost());
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private String blankToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private enum SelectionStage {
        STRICT,
        BALANCED,
        RECOVERY
    }

    private record RankedDocument(KakaoImageSearchDocument document, int score) {
    }

    private static class VerificationState {
        private final Map<String, Boolean> accessibilityByUrl = new HashMap<>();
        private final Map<String, String> resolvedUrlsByDocument = new HashMap<>();
        private final Set<String> attemptedDocuments = new HashSet<>();
        private int documentValidations;
    }
}

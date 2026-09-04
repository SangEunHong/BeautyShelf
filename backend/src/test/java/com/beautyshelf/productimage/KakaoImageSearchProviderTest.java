package com.beautyshelf.productimage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

public class KakaoImageSearchProviderTest {

    @Test
    public void buildsProgressiveQueriesWithoutDuplicatingBrand() {
        ProductImageSearchQuery query = new ProductImageSearchQuery(" Rom&nd ", "Rom&nd  Juicy Tint", null);

        assertThat(query.toKakaoImageSearchTexts()).containsExactly(
            "Rom&nd Juicy Tint",
            "Rom&nd Juicy Tint 화장품",
            "Rom&nd Juicy Tint 공식"
        );
    }

    @Test
    public void strictStageStopsAfterThreeTrustedOfficialCandidates() {
        FakeClient client = new FakeClient(page(List.of(
            document("공식몰", "https://trusted.example/product/1", "https://trusted.example/1.jpg", null, 700, 700),
            document("공식몰", "https://trusted.example/product/2", "https://trusted.example/2.jpg", null, 700, 800),
            document("공식몰", "https://trusted.example/product/3", "https://trusted.example/3.jpg", null, 800, 700)
        ), true));

        assertThat(provider(client, url -> true).findCandidates(query())).hasSize(3);
        assertThat(client.calls).containsExactly("Brand Product|1");
    }

    @Test
    public void balancedStageAllowsNormalUntrustedThreeHundredPixelStoreImages() {
        FakeClient client = new FakeClient(page(List.of(
            document("일반 쇼핑몰", "https://store.example/item/1", "https://cdn.example/1.jpg", null, 350, 420),
            document("판매처", "https://seller.example/item/2", "https://cdn.example/2.jpg", null, 420, 350)
        ), true));

        assertThat(provider(client, url -> true).findCandidates(query()))
            .extracting(ProductImageCandidateResponse::imageUrl)
            .containsExactly("https://cdn.example/1.jpg", "https://cdn.example/2.jpg");
    }

    @Test
    public void recoveryStageAllowsTwoHundredPixelImagesWithoutForcingInvalidResults() {
        FakeClient client = new FakeClient(page(List.of(
            document("판매처", "https://seller.example/item/1", "https://cdn.example/recovery.jpg", null, 240, 300),
            document("판매처", "https://seller.example/item/2", "https://cdn.example/too-small.jpg", null, 199, 300),
            document("판매처", "https://seller.example/item/3", "https://cdn.example/broken.jpg", null, 250, 250)
        ), true));

        List<ProductImageCandidateResponse> candidates = provider(
            client,
            url -> url.endsWith("recovery.jpg")
        ).findCandidates(query());

        assertThat(candidates).singleElement()
            .extracting(ProductImageCandidateResponse::imageUrl)
            .isEqualTo("https://cdn.example/recovery.jpg");
    }

    @Test
    public void blockedSourcesRemainExcludedInEveryStage() {
        FakeClient client = new FakeClient(page(List.of(
            document("W Korea", "https://www.wkorea.com/beauty/1", "https://cdn.example/w.jpg", null, 800, 800),
            document("네이버 블로그", "https://blog.naver.com/1", "https://cdn.example/blog.jpg", null, 400, 400),
            new KakaoImageSearchDocument("news", null, "https://cdn.example/news.jpg", 250, 250, "뉴스", "https://news.example/1", null)
        ), true));

        assertThat(provider(client, url -> true).findCandidates(query())).isEmpty();
    }

    @Test
    public void fallsBackToThumbnailWhenOriginalImageIsUnavailable() {
        KakaoImageSearchDocument document = document(
            "공식몰",
            "https://trusted.example/product/1",
            "https://cdn.example/original.jpg",
            "https://cdn.example/thumb.jpg",
            700,
            700
        );
        List<String> verified = new ArrayList<>();
        ProductImageUrlVerifier verifier = url -> {
            verified.add(url);
            return url.endsWith("thumb.jpg");
        };

        assertThat(provider(new FakeClient(page(List.of(document), true)), verifier).findCandidates(query()))
            .singleElement()
            .extracting(ProductImageCandidateResponse::imageUrl)
            .isEqualTo("https://cdn.example/thumb.jpg");
        assertThat(verified).containsExactly("https://cdn.example/original.jpg", "https://cdn.example/thumb.jpg");
    }

    @Test
    public void requestsSecondPageOnlyWhenFirstPageIsNotEndAndStillShort() {
        Map<String, KakaoImageSearchPage> responses = new LinkedHashMap<>();
        responses.put("Brand Product|1", page(List.of(
            document("공식몰", "https://trusted.example/product/1", "https://cdn.example/1.jpg", null, 700, 700)
        ), false));
        responses.put("Brand Product|2", page(List.of(
            document("공식몰", "https://trusted.example/product/2", "https://cdn.example/2.jpg", null, 700, 700),
            document("공식몰", "https://trusted.example/product/3", "https://cdn.example/3.jpg", null, 700, 700)
        ), true));
        FakeClient client = new FakeClient(responses);

        assertThat(provider(client, url -> true).findCandidates(query())).hasSize(3);
        assertThat(client.calls).containsExactly("Brand Product|1", "Brand Product|2");
    }

    @Test
    public void doesNotRequestSecondPageWhenMetaIsEnd() {
        Map<String, KakaoImageSearchPage> responses = new LinkedHashMap<>();
        responses.put("Brand Product|1", page(List.of(), true));
        responses.put("Brand Product 화장품|1", page(List.of(
            document("공식몰", "https://trusted.example/product/1", "https://cdn.example/1.jpg", null, 700, 700),
            document("공식몰", "https://trusted.example/product/2", "https://cdn.example/2.jpg", null, 700, 700),
            document("공식몰", "https://trusted.example/product/3", "https://cdn.example/3.jpg", null, 700, 700)
        ), true));
        FakeClient client = new FakeClient(responses);

        assertThat(provider(client, url -> true).findCandidates(query())).hasSize(3);
        assertThat(client.calls).containsExactly("Brand Product|1", "Brand Product 화장품|1");
    }

    @Test
    public void limitsTotalKakaoCallsToSix() {
        FakeClient client = new FakeClient(new KakaoImageSearchPage(List.of(), false));

        assertThat(provider(client, url -> true).findCandidates(query())).isEmpty();
        assertThat(client.calls).hasSize(6);
    }

    @Test
    public void removesDuplicateUrlsAndReturnsOnlyAvailableCount() {
        FakeClient client = new FakeClient(page(List.of(
            document("몰", "https://shop.example/1", "https://cdn.example/same.jpg", null, 400, 400),
            document("몰", "https://shop.example/2", "https://cdn.example/same.jpg", null, 500, 500),
            document("몰", "https://shop.example/3", "https://cdn.example/two.jpg", null, 400, 500)
        ), true));

        assertThat(provider(client, url -> true).findCandidates(query()))
            .extracting(ProductImageCandidateResponse::imageUrl)
            .containsExactlyInAnyOrder("https://cdn.example/same.jpg", "https://cdn.example/two.jpg");
    }

    @Test
    public void propagatesKakaoErrorsInsteadOfReturningAnEmptyResult() {
        KakaoImageSearchProvider failingProvider = provider((query, page) -> {
            throw ProductImageSearchException.unavailable(null);
        }, url -> true);

        assertThatThrownBy(() -> failingProvider.findCandidates(query()))
            .isInstanceOf(ProductImageSearchException.class);
    }

    private KakaoImageSearchProvider provider(KakaoImageSearchClient client, ProductImageUrlVerifier verifier) {
        ProductImageSourcePolicy policy = new ProductImageSourcePolicy(
            "trusted.example,oliveyoung.co.kr,amoremall.com",
            "blog.naver.com,cafe.naver.com,post.naver.com,tistory.com,wkorea.com,vogue.co.kr,elle.co.kr",
            "네이버블로그,네이버카페,티스토리,더쿠,wkorea,vogue,elle,뉴스,연예,패션화보,매거진"
        );
        return new KakaoImageSearchProvider(client, verifier, policy);
    }

    private ProductImageSearchQuery query() {
        return new ProductImageSearchQuery("Brand", "Product", null);
    }

    private KakaoImageSearchPage page(List<KakaoImageSearchDocument> documents, boolean end) {
        return new KakaoImageSearchPage(documents, end);
    }

    private KakaoImageSearchDocument document(
        String siteName,
        String docUrl,
        String imageUrl,
        String thumbnailUrl,
        int width,
        int height
    ) {
        return new KakaoImageSearchDocument(
            "etc",
            thumbnailUrl,
            imageUrl,
            width,
            height,
            siteName,
            docUrl,
            "2026-07-29T12:00:00.000+09:00"
        );
    }

    private static class FakeClient implements KakaoImageSearchClient {
        private final Map<String, KakaoImageSearchPage> responses;
        private final KakaoImageSearchPage fallback;
        private final List<String> calls = new ArrayList<>();

        private FakeClient(KakaoImageSearchPage fallback) {
            this.responses = new HashMap<>();
            this.fallback = fallback;
        }

        private FakeClient(Map<String, KakaoImageSearchPage> responses) {
            this.responses = responses;
            this.fallback = new KakaoImageSearchPage(List.of(), true);
        }

        @Override
        public KakaoImageSearchPage search(String query, int page) {
            String key = query + "|" + page;
            calls.add(key);
            return responses.getOrDefault(key, fallback);
        }
    }
}

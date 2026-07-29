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
    public void buildsOfficialFirstQueriesWithoutDuplicatingBrand() {
        ProductImageSearchQuery query = new ProductImageSearchQuery(" Rom&nd ", "Rom&nd  Juicy Tint", null);

        assertThat(query.toKakaoImageSearchTexts()).containsExactly(
            "Rom&nd Juicy Tint 공식몰 상품",
            "Rom&nd Juicy Tint 공식 제품",
            "Rom&nd Juicy Tint 화장품 제품 이미지"
        );
    }

    @Test
    public void excludesBlogCafeNewsCommunityAndEditorialSources() {
        List<KakaoImageSearchDocument> documents = List.of(
            document("blog", "네이버 블로그", "https://blog.naver.com/post/1", "https://images.example/blog.jpg", 600, 600),
            document("etc", "티스토리", "https://beauty.tistory.com/1", "https://images.example/tistory.jpg", 600, 600),
            document("news", "뉴스", "https://news.example/1", "https://images.example/news.jpg", 600, 600),
            document("etc", "더쿠", "https://community.example/1", "https://images.example/community.jpg", 600, 600),
            document("etc", "W Korea", "https://www.wkorea.com/beauty/1", "https://images.example/editorial.jpg", 800, 800),
            document("etc", "VOGUE KOREA", "https://www.vogue.co.kr/beauty/1", "https://images.example/vogue.jpg", 800, 800),
            document("etc", "공식몰", "https://shop.example/product/1", "https://images.example/product.jpg", 600, 600)
        );
        KakaoImageSearchProvider provider = provider(new FakeClient(documents), url -> true);

        assertThat(provider.findCandidates(query())).extracting(ProductImageCandidateResponse::imageUrl)
            .containsExactly("https://images.example/product.jpg");
    }

    @Test
    public void doesNotBlockTrustedOfficialStore() {
        KakaoImageSearchDocument official = document(
            "etc", "브랜드 공식몰", "https://www.amoremall.com/product/1", "https://cdn.amoremall.com/product.jpg", 700, 700
        );

        assertThat(provider(new FakeClient(List.of(official)), url -> true).findCandidates(query()))
            .singleElement()
            .extracting(ProductImageCandidateResponse::imageUrl)
            .isEqualTo("https://cdn.amoremall.com/product.jpg");
    }

    @Test
    public void ranksTrustedAndOfficialCommerceSourcesAheadOfGenericResults() {
        List<KakaoImageSearchDocument> documents = List.of(
            document("etc", "일반 사이트", "https://generic.example/article", "https://generic.example/image.jpg", 800, 800),
            document("etc", "브랜드 공식몰", "https://brand.example/product/1", "https://brand.example/image.jpg", 600, 600),
            document("etc", "올리브영", "https://www.oliveyoung.co.kr/store/goods/1", "https://cdn.oliveyoung.co.kr/image.jpg", 500, 500)
        );
        KakaoImageSearchProvider provider = provider(new FakeClient(documents), url -> true);

        List<ProductImageCandidateResponse> candidates = provider.findCandidates(query());

        assertThat(candidates).extracting(ProductImageCandidateResponse::imageUrl)
            .containsExactly(
                "https://cdn.oliveyoung.co.kr/image.jpg",
                "https://brand.example/image.jpg",
                "https://generic.example/image.jpg"
            );
        assertThat(candidates.get(0).score()).isGreaterThan(candidates.get(2).score());
    }

    @Test
    public void removesSmallExtremeRatioDuplicateAndInaccessibleImages() {
        List<KakaoImageSearchDocument> documents = List.of(
            document("etc", "몰", "https://shop.example/1", "https://images.example/small.jpg", 299, 500),
            document("etc", "몰", "https://shop.example/2", "https://images.example/banner.jpg", 1_000, 400),
            document("etc", "몰", "https://shop.example/3", "https://images.example/tall.jpg", 300, 900),
            document("etc", "몰", "https://shop.example/4", "https://images.example/duplicate.jpg", 700, 700),
            document("etc", "몰", "https://shop.example/5", "https://images.example/duplicate.jpg", 800, 800),
            document("etc", "몰", "https://shop.example/6", "https://images.example/unavailable.jpg", 700, 700),
            document("etc", "몰", "https://shop.example/7", "https://images.example/valid.jpg", 700, 700)
        );
        ProductImageUrlVerifier verifier = url -> !url.endsWith("unavailable.jpg");

        assertThat(provider(new FakeClient(documents), verifier).findCandidates(query()))
            .extracting(ProductImageCandidateResponse::imageUrl)
            .containsExactlyInAnyOrder("https://images.example/duplicate.jpg", "https://images.example/valid.jpg");
    }

    @Test
    public void usesFallbackQueriesOnlyUntilThreeAccessibleCandidatesExist() {
        Map<String, List<KakaoImageSearchDocument>> responses = new LinkedHashMap<>();
        responses.put("Brand Product 공식몰 상품", List.of(
            document("etc", "몰", "https://shop.example/1", "https://images.example/one.jpg", 600, 600)
        ));
        responses.put("Brand Product 공식 제품", List.of(
            document("etc", "공식몰", "https://official.example/2", "https://images.example/two.jpg", 600, 600),
            document("etc", "공식몰", "https://official.example/3", "https://images.example/three.jpg", 600, 600)
        ));
        FakeClient client = new FakeClient(responses);

        assertThat(provider(client, url -> true).findCandidates(query())).hasSize(3);
        assertThat(client.queries).containsExactly("Brand Product 공식몰 상품", "Brand Product 공식 제품");
    }

    @Test
    public void returnsOneCandidateInsteadOfFillingWithBrokenImages() {
        List<KakaoImageSearchDocument> documents = List.of(
            document("etc", "몰", "https://shop.example/1", "https://images.example/valid.jpg", 600, 600),
            document("etc", "몰", "https://shop.example/2", "https://images.example/broken.jpg", 600, 600)
        );

        assertThat(provider(new FakeClient(documents), url -> url.endsWith("valid.jpg")).findCandidates(query()))
            .singleElement()
            .extracting(ProductImageCandidateResponse::imageUrl)
            .isEqualTo("https://images.example/valid.jpg");
    }

    @Test
    public void returnsEmptyForEmptyKakaoResultsAndPropagatesKakaoErrors() {
        assertThat(provider(new FakeClient(List.of()), url -> true).findCandidates(query())).isEmpty();

        KakaoImageSearchProvider failingProvider = provider(query -> {
            throw ProductImageSearchException.unavailable(null);
        }, url -> true);
        assertThatThrownBy(() -> failingProvider.findCandidates(query()))
            .isInstanceOf(ProductImageSearchException.class);
    }

    private KakaoImageSearchProvider provider(KakaoImageSearchClient client, ProductImageUrlVerifier verifier) {
        ProductImageSourcePolicy policy = new ProductImageSourcePolicy(
            "oliveyoung.co.kr,amoremall.com,trusted.example",
            "blog.naver.com,cafe.naver.com,post.naver.com,tistory.com,wkorea.com,vogue.co.kr,elle.co.kr",
            "네이버블로그,네이버카페,티스토리,더쿠,wkorea,vogue,elle"
        );
        return new KakaoImageSearchProvider(client, verifier, policy);
    }

    private ProductImageSearchQuery query() {
        return new ProductImageSearchQuery("Brand", "Product", null);
    }

    private KakaoImageSearchDocument document(
        String collection, String siteName, String docUrl, String imageUrl, int width, int height
    ) {
        return new KakaoImageSearchDocument(
            collection,
            imageUrl == null ? null : imageUrl + "?thumbnail=true",
            imageUrl,
            width,
            height,
            siteName,
            docUrl,
            "2026-07-29T12:00:00.000+09:00"
        );
    }

    private static class FakeClient implements KakaoImageSearchClient {
        private final Map<String, List<KakaoImageSearchDocument>> responses;
        private final List<String> queries = new ArrayList<>();

        private FakeClient(List<KakaoImageSearchDocument> documents) {
            this.responses = new HashMap<>();
            this.responses.put("*", documents);
        }

        private FakeClient(Map<String, List<KakaoImageSearchDocument>> responses) {
            this.responses = responses;
        }

        @Override
        public List<KakaoImageSearchDocument> search(String query) {
            queries.add(query);
            return responses.getOrDefault(query, responses.getOrDefault("*", List.of()));
        }
    }
}

package com.beautyshelf.productimage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

public class KakaoImageSearchProviderTest {

    @Test
    public void buildsKakaoQueryWithNormalizedBrandProductNameAndCosmeticsTerm() {
        ProductImageSearchQuery query = new ProductImageSearchQuery("  Rom&nd  ", "  Juicy   Lasting Tint ", "Figfig");

        assertThat(query.toKakaoImageSearchText()).isEqualTo("Rom&nd Juicy Lasting Tint 화장품");
    }

    @Test
    public void avoidsDuplicatingBrandWhenProductNameAlreadyContainsIt() {
        ProductImageSearchQuery query = new ProductImageSearchQuery("Rom&nd", "Rom&nd Juicy Lasting Tint", null);

        assertThat(query.toKakaoImageSearchText()).isEqualTo("Rom&nd Juicy Lasting Tint 화장품");
    }

    @Test
    public void buildsAUsefulQueryWhenBrandOrProductNameIsMissing() {
        assertThat(new ProductImageSearchQuery(null, "  Cream  ", null).toKakaoImageSearchText())
            .isEqualTo("Cream 화장품");
        assertThat(new ProductImageSearchQuery("  Brand  ", null, null).toKakaoImageSearchText())
            .isEqualTo("Brand 화장품");
        assertThat(new ProductImageSearchQuery(null, null, null).toKakaoImageSearchText()).isEmpty();
    }
    @Test
    public void filtersTenKakaoResultsToThreeDisplayableCandidates() {
        CapturingClient client = new CapturingClient(documents());
        KakaoImageSearchProvider provider = new KakaoImageSearchProvider(client);

        List<ProductImageCandidateResponse> candidates = provider.findCandidates(
            new ProductImageSearchQuery("Brand", "Product", null)
        );

        assertThat(client.query).isEqualTo("Brand Product 화장품");
        assertThat(candidates).hasSize(3);
        assertThat(candidates).extracting(ProductImageCandidateResponse::imageUrl)
            .containsExactly("https://example.com/original.jpg", "https://example.com/thumbnail.jpg", "http://example.com/http-only.jpg");
        assertThat(candidates.get(0).sourceUrl()).isEqualTo("https://example.com/document/1");
        assertThat(candidates.get(0).mallName()).isEqualTo("Kakao Store");
        assertThat(candidates.get(0).productId()).isNull();
    }

    @Test
    public void returnsAnEmptyListForAnEmptyKakaoResponse() {
        KakaoImageSearchProvider provider = new KakaoImageSearchProvider(new CapturingClient(List.of()));

        assertThat(provider.findCandidates(new ProductImageSearchQuery("Brand", "Product", null))).isEmpty();
    }

    @Test
    public void propagatesExternalSearchFailuresInsteadOfHidingThemAsEmptyResults() {
        KakaoImageSearchProvider provider = new KakaoImageSearchProvider(query -> {
            throw ProductImageSearchException.unavailable(null);
        });

        assertThatThrownBy(() -> provider.findCandidates(new ProductImageSearchQuery("Brand", "Product", null)))
            .isInstanceOf(ProductImageSearchException.class)
            .hasMessage("이미지 검색을 일시적으로 사용할 수 없습니다.");
    }

    private List<KakaoImageSearchDocument> documents() {
        List<KakaoImageSearchDocument> documents = new ArrayList<>();
        documents.add(document("https://example.com/original.jpg", "https://example.com/thumb-1.jpg", 640, 640));
        documents.add(document(null, "https://example.com/thumbnail.jpg", 500, 500));
        documents.add(document("http://example.com/http-only.jpg", null, 400, 400));
        documents.add(document("https://example.com/original.jpg", null, 400, 400));
        documents.add(document("ftp://example.com/invalid.jpg", null, 400, 400));
        documents.add(document("https://example.com/tiny.jpg", null, 119, 400));
        documents.add(document("https://example.com/no-width.jpg", null, null, 400));
        documents.add(document("https://example.com/fourth.jpg", null, 400, 400));
        documents.add(document("https://example.com/fifth.jpg", null, 400, 400));
        documents.add(document("https://example.com/sixth.jpg", null, 400, 400));
        return documents;
    }

    private KakaoImageSearchDocument document(String imageUrl, String thumbnailUrl, Integer width, Integer height) {
        return new KakaoImageSearchDocument(
            "news",
            thumbnailUrl,
            imageUrl,
            width,
            height,
            "Kakao Store",
            "https://example.com/document/1",
            "2026-07-29T12:00:00.000+09:00"
        );
    }

    private static class CapturingClient implements KakaoImageSearchClient {

        private final List<KakaoImageSearchDocument> documents;
        private String query;

        private CapturingClient(List<KakaoImageSearchDocument> documents) {
            this.documents = documents;
        }

        @Override
        public List<KakaoImageSearchDocument> search(String query) {
            this.query = query;
            return documents;
        }
    }
}
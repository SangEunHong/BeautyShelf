package com.beautyshelf.productimage;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

public class NaverShoppingImageProviderTest {

    @Test
    public void queryTextUsesBrandProductNameAndShadeName() {
        ProductImageSearchQuery query = new ProductImageSearchQuery("Romand", "Juicy Lasting Tint", "Figfig");

        assertThat(query.toSearchText()).isEqualTo("Romand Juicy Lasting Tint Figfig");
    }

    @Test
    public void returnsTopFiveCandidatesFromMockResponse() {
        CapturingClient client = new CapturingClient(items(8));
        NaverShoppingImageProvider provider = new NaverShoppingImageProvider(client);

        List<ProductImageCandidateResponse> candidates = provider.findCandidates(
            new ProductImageSearchQuery("Brand", "Product", "Shade")
        );

        assertThat(client.query).isEqualTo("Brand Product Shade");
        assertThat(candidates).hasSize(5);
        assertThat(candidates.get(0).score()).isGreaterThanOrEqualTo(candidates.get(4).score());
    }

    @Test
    public void returnsEmptyListWhenSearchHasNoResults() {
        NaverShoppingImageProvider provider = new NaverShoppingImageProvider(new CapturingClient(List.of()));

        List<ProductImageCandidateResponse> candidates = provider.findCandidates(
            new ProductImageSearchQuery("Brand", "Missing Product", null)
        );

        assertThat(candidates).isEmpty();
    }

    private List<NaverShoppingItem> items(int count) {
        List<NaverShoppingItem> items = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            items.add(new NaverShoppingItem(
                "<b>Brand</b> Product Shade " + index,
                "https://example.com/source/" + index,
                "https://example.com/image/" + index + ".jpg",
                "product-" + index,
                "mall"
            ));
        }

        return items;
    }

    private static class CapturingClient implements NaverShoppingClient {

        private final List<NaverShoppingItem> items;
        private String query;

        private CapturingClient(List<NaverShoppingItem> items) {
            this.items = items;
        }

        @Override
        public List<NaverShoppingItem> search(String query, int display) {
            this.query = query;
            return items;
        }
    }
}

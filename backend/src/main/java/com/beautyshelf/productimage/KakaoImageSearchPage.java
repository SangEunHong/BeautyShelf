package com.beautyshelf.productimage;

import java.util.List;

public record KakaoImageSearchPage(
    List<KakaoImageSearchDocument> documents,
    boolean end
) {
    public KakaoImageSearchPage {
        documents = documents == null ? List.of() : List.copyOf(documents);
    }
}

package com.beautyshelf.productimage;

import com.fasterxml.jackson.annotation.JsonProperty;

public record KakaoImageSearchDocument(
    String collection,
    @JsonProperty("thumbnail_url") String thumbnailUrl,
    @JsonProperty("image_url") String imageUrl,
    Integer width,
    Integer height,
    @JsonProperty("display_sitename") String displaySiteName,
    @JsonProperty("doc_url") String docUrl,
    String datetime
) {
}
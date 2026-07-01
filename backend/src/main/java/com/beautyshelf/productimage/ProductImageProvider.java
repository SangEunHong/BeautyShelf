package com.beautyshelf.productimage;

import java.util.List;

public interface ProductImageProvider {

    List<ProductImageCandidateResponse> findCandidates(ProductImageSearchQuery query);
}

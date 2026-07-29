package com.beautyshelf.productimage;

import java.util.List;

public interface KakaoImageSearchClient {

    List<KakaoImageSearchDocument> search(String query);
}
package com.beautyshelf.productimage;

import java.util.List;

public interface NaverShoppingClient {

    List<NaverShoppingItem> search(String query, int display);
}

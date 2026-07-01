package com.beautyshelf.product;

public class ProductUnitNotFoundException extends RuntimeException {

    public ProductUnitNotFoundException() {
        super("Product unit not found.");
    }
}

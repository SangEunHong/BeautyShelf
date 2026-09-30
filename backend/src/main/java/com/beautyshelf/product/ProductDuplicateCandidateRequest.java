package com.beautyshelf.product;

public record ProductDuplicateCandidateRequest(
    String brand,
    String productName,
    String shadeName
) {
}

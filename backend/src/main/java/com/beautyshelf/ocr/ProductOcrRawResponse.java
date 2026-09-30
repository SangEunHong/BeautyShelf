package com.beautyshelf.ocr;

public record ProductOcrRawResponse(
    String rawText,
    String provider,
    DetectedFields detectedFields,
    int detectedCount
) {
    public record DetectedFields(
        DetectedField brand,
        DetectedField productName,
        DetectedField shadeName,
        DetectedField periodAfterOpeningMonths,
        DetectedField expirationDate
    ) { }

    public record DetectedField(String value, String confidence) { }
}

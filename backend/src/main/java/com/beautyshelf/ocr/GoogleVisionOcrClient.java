package com.beautyshelf.ocr;

import com.google.cloud.vision.v1.AnnotateImageRequest;
import com.google.cloud.vision.v1.AnnotateImageResponse;
import com.google.cloud.vision.v1.Feature;
import com.google.cloud.vision.v1.Image;
import com.google.cloud.vision.v1.ImageAnnotatorClient;
import com.google.protobuf.ByteString;
import java.io.IOException;
import org.springframework.stereotype.Component;

@Component
public class GoogleVisionOcrClient {

    public String extractText(byte[] imageBytes) {
        try (ImageAnnotatorClient client = ImageAnnotatorClient.create()) {
            AnnotateImageRequest request = AnnotateImageRequest.newBuilder()
                .setImage(Image.newBuilder().setContent(ByteString.copyFrom(imageBytes)).build())
                .addFeatures(Feature.newBuilder().setType(Feature.Type.DOCUMENT_TEXT_DETECTION).build())
                .build();
            AnnotateImageResponse response = client.batchAnnotateImages(
                java.util.List.of(request)
            ).getResponses(0);
            if (response.hasError()) {
                throw new IllegalStateException("Google Vision returned an error.");
            }
            return response.hasFullTextAnnotation() ? response.getFullTextAnnotation().getText() : "";
        } catch (IOException | RuntimeException exception) {
            throw new ProductOcrException(
                org.springframework.http.HttpStatus.BAD_GATEWAY,
                "OCR_PROVIDER_UNAVAILABLE",
                "OCR 서비스를 사용할 수 없습니다. 잠시 후 다시 시도해 주세요."
            );
        }
    }
}

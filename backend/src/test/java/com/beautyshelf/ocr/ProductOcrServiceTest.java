package com.beautyshelf.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ProductOcrServiceTest {
    private final GoogleVisionOcrClient client = mock(GoogleVisionOcrClient.class);
    private final ProductOcrService service = new ProductOcrService(client, new ProductOcrParser());

    @Test
    void returnsRawTextAndProvider() {
        when(client.extractText(new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff }))
            .thenReturn("ANUA");
        ProductOcrRawResponse response = service.analyze(file("image/jpeg", new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff }));
        assertThat(response.rawText()).isEqualTo("ANUA");
        assertThat(response.provider()).isEqualTo("GOOGLE_VISION");
    }

    @Test
    void acceptsEmptyOcrResult() {
        when(client.extractText(org.mockito.ArgumentMatchers.any())).thenReturn("");
        assertThat(service.analyze(file("image/png", pngHeader())).rawText()).isEmpty();
    }

    @Test
    void rejectsEmptyFile() {
        assertCode(new MockMultipartFile("image", "empty.png", "image/png", new byte[0]), "OCR_IMAGE_EMPTY");
    }

    @Test
    void rejectsUnsupportedMime() {
        assertCode(file("image/gif", pngHeader()), "OCR_IMAGE_UNSUPPORTED");
    }

    @Test
    void rejectsSignatureThatDoesNotMatchMime() {
        assertCode(file("image/png", new byte[] { (byte) 0xff, (byte) 0xd8, (byte) 0xff }), "OCR_IMAGE_UNSUPPORTED");
    }

    @Test
    void rejectsFilesOverTenMegabytes() {
        assertCode(file("image/png", new byte[10 * 1024 * 1024 + 1]), "OCR_IMAGE_TOO_LARGE");
    }

    @Test
    void propagatesProviderFailureAsSafeError() {
        when(client.extractText(org.mockito.ArgumentMatchers.any()))
            .thenThrow(new ProductOcrException(org.springframework.http.HttpStatus.BAD_GATEWAY, "OCR_PROVIDER_UNAVAILABLE", "OCR 서비스를 사용할 수 없습니다."));
        assertCode(file("image/png", pngHeader()), "OCR_PROVIDER_UNAVAILABLE");
    }

    private void assertCode(MockMultipartFile file, String code) {
        assertThatThrownBy(() -> service.analyze(file))
            .isInstanceOfSatisfying(ProductOcrException.class, exception -> assertThat(exception.getCode()).isEqualTo(code));
    }

    private MockMultipartFile file(String contentType, byte[] bytes) {
        return new MockMultipartFile("image", "qa.png", contentType, bytes);
    }

    private byte[] pngHeader() {
        return new byte[] { (byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10 };
    }
}

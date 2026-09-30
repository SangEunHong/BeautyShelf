package com.beautyshelf.ocr;

import java.io.IOException;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProductOcrService {
    private static final long MAX_FILE_SIZE = 10L * 1024L * 1024L;
    private final GoogleVisionOcrClient client;
    private final ProductOcrParser parser;
    private final OcrQuotaReservationService reservationService;
    private final OcrUsageLogRepository usageLogRepository;

    @Autowired
    public ProductOcrService(
        GoogleVisionOcrClient client,
        ProductOcrParser parser,
        OcrQuotaReservationService reservationService,
        OcrUsageLogRepository usageLogRepository
    ) {
        this.client = client;
        this.parser = parser;
        this.reservationService = reservationService;
        this.usageLogRepository = usageLogRepository;
    }

    /** Legacy package-level entry point retained for pure parser/service tests. */
    ProductOcrService(GoogleVisionOcrClient client, ProductOcrParser parser) {
        this(client, parser, null, null);
    }

    ProductOcrRawResponse analyze(MultipartFile image) {
        return analyzeWithoutUsage(validateAndRead(image));
    }

    public ProductOcrRawResponse analyze(Long userId, MultipartFile image) {
        byte[] imageBytes = validateAndRead(image);
        OcrUsageLog reservation = reservationService.reserve(userId);
        return analyzeReserved(imageBytes, reservation);
    }

    private ProductOcrRawResponse analyzeWithoutUsage(byte[] imageBytes) {
        try {
            String rawText = client.extractText(imageBytes);
            return parser.parse(rawText == null ? "" : rawText, "GOOGLE_VISION");
        } catch (ProductOcrException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ProductOcrException(HttpStatus.BAD_GATEWAY, "OCR_PROCESSING_ERROR", "사진 정보를 분석할 수 없습니다.");
        }
    }

    private ProductOcrRawResponse analyzeReserved(byte[] imageBytes, OcrUsageLog reservation) {
        long startedNanos = System.nanoTime();
        try {
            String rawText = client.extractText(imageBytes);
            String normalizedRawText = rawText == null ? "" : rawText;
            ProductOcrRawResponse result = parser.parse(normalizedRawText, "GOOGLE_VISION");
            reservation.completeSuccess(result.detectedCount(), elapsedMillis(startedNanos));
            usageLogRepository.save(reservation);
            return result;
        } catch (ProductOcrException exception) {
            reservation.completeFailure(safeFailureCode(exception), elapsedMillis(startedNanos));
            usageLogRepository.save(reservation);
            throw exception;
        } catch (RuntimeException exception) {
            reservation.completeFailure("OCR_PROCESSING_ERROR", elapsedMillis(startedNanos));
            usageLogRepository.save(reservation);
            throw new ProductOcrException(HttpStatus.BAD_GATEWAY, "OCR_PROCESSING_ERROR", "사진 정보를 분석할 수 없습니다.");
        }
    }

    private byte[] validateAndRead(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new ProductOcrException(HttpStatus.BAD_REQUEST, "OCR_IMAGE_EMPTY", "이미지 파일을 선택해 주세요.");
        }
        if (image.getSize() > MAX_FILE_SIZE) {
            throw new ProductOcrException(HttpStatus.BAD_REQUEST, "OCR_IMAGE_TOO_LARGE", "이미지는 10MB 이하만 업로드할 수 있습니다.");
        }
        String contentType = image.getContentType();
        if (contentType == null || !isSupportedContentType(contentType) || !hasSupportedSignature(image)) {
            throw new ProductOcrException(HttpStatus.BAD_REQUEST, "OCR_IMAGE_UNSUPPORTED", "JPG, PNG, WEBP 이미지만 사용할 수 있습니다.");
        }
        try {
            return image.getBytes();
        } catch (IOException exception) {
            throw new ProductOcrException(HttpStatus.BAD_REQUEST, "OCR_IMAGE_READ_FAILED", "이미지를 읽을 수 없습니다.");
        }
    }

    private boolean isSupportedContentType(String contentType) {
        return switch (contentType.toLowerCase(Locale.ROOT)) {
            case "image/jpeg", "image/jpg", "image/png", "image/webp" -> true;
            default -> false;
        };
    }

    private boolean hasSupportedSignature(MultipartFile image) {
        try {
            byte[] bytes = image.getBytes();
            if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8 && (bytes[2] & 0xff) == 0xff) {
                String contentType = image.getContentType().toLowerCase(Locale.ROOT);
                return contentType.equals("image/jpeg") || contentType.equals("image/jpg");
            }
            if (bytes.length >= 8 && (bytes[0] & 0xff) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
                return image.getContentType().equalsIgnoreCase("image/png");
            }
            return bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P'
                && image.getContentType().equalsIgnoreCase("image/webp");
        } catch (IOException exception) {
            return false;
        }
    }

    private String safeFailureCode(ProductOcrException exception) {
        return "OCR_PROVIDER_UNAVAILABLE".equals(exception.getCode()) ? "VISION_API_ERROR" : exception.getCode();
    }

    private long elapsedMillis(long startedNanos) {
        return Math.max(0L, (System.nanoTime() - startedNanos) / 1_000_000L);
    }
}

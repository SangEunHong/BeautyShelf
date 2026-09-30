package com.beautyshelf.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.beautyshelf.user.User;
import com.beautyshelf.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

class ProductOcrUsageLimitTest {
    private static final Long USER_ID = 15L;
    private final GoogleVisionOcrClient client = mock(GoogleVisionOcrClient.class);
    private final OcrUsageLogRepository usageRepository = mock(OcrUsageLogRepository.class);
    private final OcrQuotaLockRepository lockRepository = mock(OcrQuotaLockRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final User user = mock(User.class);
    private ProductOcrService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-09-30T06:00:00Z"), ZoneId.of("Asia/Seoul"));
        OcrQuotaReservationService reservationService = new OcrQuotaReservationService(
            lockRepository, usageRepository, userRepository, clock, 3, 40, 200, 1500);
        service = new ProductOcrService(client, new ProductOcrParser(), reservationService, usageRepository);
        when(lockRepository.lockForReservation()).thenReturn(Optional.of(mock(OcrQuotaLock.class)));
        when(userRepository.getReferenceById(USER_ID)).thenReturn(user);
        when(usageRepository.countByUserIdAndCreatedAtGreaterThanEqual(eq(USER_ID), any())).thenReturn(0L);
        when(usageRepository.countByUserIdAndCreatedAtBetween(eq(USER_ID), any(), any())).thenReturn(0L);
        when(usageRepository.countByCreatedAtBetween(any(), any())).thenReturn(0L);
        when(usageRepository.saveAndFlush(any(OcrUsageLog.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
        when(usageRepository.save(any(OcrUsageLog.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void successfulVisionCallIsRecordedAndCountsDetectedFields() {
        when(client.extractText(any())).thenReturn("HERA\n블랙 쿠션 파운데이션\nEXP 20281108");

        ProductOcrRawResponse response = service.analyze(USER_ID, validPng());

        assertThat(response.detectedCount()).isGreaterThan(0);
        ArgumentCaptor<OcrUsageLog> captor = ArgumentCaptor.forClass(OcrUsageLog.class);
        verify(usageRepository).saveAndFlush(any(OcrUsageLog.class));
        verify(usageRepository).save(captor.capture());
        OcrUsageLog completed = captor.getValue();
        assertThat(completed.isSuccess()).isTrue();
        assertThat(completed.getDetectedFieldCount()).isEqualTo(response.detectedCount());
    }

    @Test
    void providerFailureIsRecordedButReturnedAsSafeError() {
        when(client.extractText(any())).thenThrow(new ProductOcrException(
            HttpStatus.BAD_GATEWAY, "OCR_PROVIDER_UNAVAILABLE", "OCR unavailable"));

        assertThatThrownBy(() -> service.analyze(USER_ID, validPng()))
            .isInstanceOf(ProductOcrException.class)
            .satisfies(error -> assertThat(((ProductOcrException) error).getCode()).isEqualTo("OCR_PROVIDER_UNAVAILABLE"));
        ArgumentCaptor<OcrUsageLog> captor = ArgumentCaptor.forClass(OcrUsageLog.class);
        verify(usageRepository).saveAndFlush(any(OcrUsageLog.class));
        verify(usageRepository).save(captor.capture());
        OcrUsageLog completed = captor.getValue();
        assertThat(completed.isSuccess()).isFalse();
        assertThat(completed.getFailureCode()).isEqualTo("VISION_API_ERROR");
    }

    @Test
    void emptyOrUnsupportedImageDoesNotCreateUsageLog() {
        assertThatThrownBy(() -> service.analyze(USER_ID,
            new MockMultipartFile("image", "empty.png", "image/png", new byte[0])))
            .isInstanceOf(ProductOcrException.class);

        org.mockito.Mockito.verifyNoInteractions(usageRepository, client);
    }

    @Test
    void minuteLimitBlocksBeforeVisionCall() {
        when(usageRepository.countByUserIdAndCreatedAtGreaterThanEqual(eq(USER_ID), any())).thenReturn(3L);

        assertThatThrownBy(() -> service.analyze(USER_ID, validPng()))
            .isInstanceOfSatisfying(ProductOcrException.class,
                error -> assertThat(error.getCode()).isEqualTo("OCR_RATE_LIMIT_EXCEEDED"));
        org.mockito.Mockito.verifyNoInteractions(client);
    }

    @Test
    void userDailyLimitBlocksBeforeVisionCall() {
        when(usageRepository.countByUserIdAndCreatedAtBetween(eq(USER_ID), any(), any())).thenReturn(40L);

        assertThatThrownBy(() -> service.analyze(USER_ID, validPng()))
            .isInstanceOfSatisfying(ProductOcrException.class,
                error -> assertThat(error.getCode()).isEqualTo("OCR_DAILY_LIMIT_EXCEEDED"));
        org.mockito.Mockito.verifyNoInteractions(client);
    }

    @Test
    void globalDailyLimitBlocksBeforeMonthlyCheck() {
        when(usageRepository.countByCreatedAtBetween(any(), any())).thenReturn(200L);

        assertThatThrownBy(() -> service.analyze(USER_ID, validPng()))
            .isInstanceOfSatisfying(ProductOcrException.class,
                error -> assertThat(error.getCode()).isEqualTo("OCR_GLOBAL_DAILY_LIMIT_EXCEEDED"));
        org.mockito.Mockito.verifyNoInteractions(client);
    }

    @Test
    void globalMonthlyLimitBlocksAfterDailyLimitCheck() {
        when(usageRepository.countByCreatedAtBetween(any(), any())).thenReturn(0L, 1500L);

        assertThatThrownBy(() -> service.analyze(USER_ID, validPng()))
            .isInstanceOfSatisfying(ProductOcrException.class,
                error -> assertThat(error.getCode()).isEqualTo("OCR_GLOBAL_MONTHLY_LIMIT_EXCEEDED"));
        org.mockito.Mockito.verifyNoInteractions(client);
    }

    @Test
    void emptyTextStillRecordsAnExternalCallAsSuccessfulUsage() {
        when(client.extractText(any())).thenReturn("");

        service.analyze(USER_ID, validPng());

        verify(usageRepository).saveAndFlush(any(OcrUsageLog.class));
        verify(usageRepository).save(any(OcrUsageLog.class));
    }

    @Test
    void monthBoundaryUsesCurrentSeoulMonthWithoutResetRows() {
        when(client.extractText(any())).thenReturn("");

        service.analyze(USER_ID, validPng());

        verify(usageRepository).countByCreatedAtBetween(
            LocalDateTime.of(2026, 9, 1, 0, 0), LocalDateTime.of(2026, 9, 30, 15, 0));
    }

    private MockMultipartFile validPng() {
        return new MockMultipartFile("image", "qa.png", "image/png",
            new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
    }
}

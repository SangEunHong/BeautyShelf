package com.beautyshelf.ocr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ProductOcrConcurrencyTest {
    @Test
    void visionCallsAreNotSerializedByReservation() throws Exception {
        GoogleVisionOcrClient client = mock(GoogleVisionOcrClient.class);
        OcrQuotaReservationService reservationService = mock(OcrQuotaReservationService.class);
        OcrUsageLogRepository usageRepository = mock(OcrUsageLogRepository.class);
        when(reservationService.reserve(any())).thenAnswer(invocation -> mock(OcrUsageLog.class));
        AtomicInteger activeCalls = new AtomicInteger();
        AtomicInteger maxActiveCalls = new AtomicInteger();
        CountDownLatch bothEnteredVision = new CountDownLatch(2);
        when(client.extractText(any())).thenAnswer(invocation -> {
            maxActiveCalls.accumulateAndGet(activeCalls.incrementAndGet(), Math::max);
            bothEnteredVision.countDown();
            assertThat(bothEnteredVision.await(2, TimeUnit.SECONDS)).isTrue();
            activeCalls.decrementAndGet();
            return "HERA";
        });
        ProductOcrService service = new ProductOcrService(
            client, new ProductOcrParser(), reservationService, usageRepository);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> service.analyze(15L, validPng()));
            var second = executor.submit(() -> service.analyze(16L, validPng()));
            first.get(3, TimeUnit.SECONDS);
            second.get(3, TimeUnit.SECONDS);
            assertThat(maxActiveCalls.get()).isEqualTo(2);
        } finally {
            executor.shutdownNow();
        }
    }

    private MockMultipartFile validPng() {
        return new MockMultipartFile("image", "qa.png", "image/png",
            new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
    }
}

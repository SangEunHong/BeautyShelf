package com.beautyshelf.auth.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class AuthRateLimiterTest {
    @Test
    void simultaneousAttemptsCannotExceedOneIdentifierLimit() throws Exception {
        var limited = new AuthRateLimitProperties.Policy(2, Duration.ofMinutes(15));
        var generous = new AuthRateLimitProperties.Policy(100, Duration.ofMinutes(15));
        var properties = new AuthRateLimitProperties(
            limited, generous, generous, generous, generous, generous,
            generous, generous, generous, generous, generous, generous, generous, 10_000
        );
        var limiter = new AuthRateLimiter(properties,
            Clock.fixed(Instant.parse("2026-09-29T00:00:00Z"), ZoneId.of("Asia/Seoul")));
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(4);
        try {
            var results = new ArrayList<java.util.concurrent.Future<Boolean>>();
            for (int i = 0; i < 4; i++) {
                int source = i;
                results.add(executor.submit(() -> {
                    start.await();
                    try {
                        limiter.login(" Member@Example.com ", "source-" + source);
                        return true;
                    } catch (AuthRateLimitException exception) {
                        return false;
                    }
                }));
            }
            start.countDown();
            int approved = 0;
            for (var result : results) {
                if (result.get(10, TimeUnit.SECONDS)) {
                    approved++;
                }
            }
            assertThat(approved).isEqualTo(2);
        } finally {
            executor.shutdownNow();
        }
    }
}

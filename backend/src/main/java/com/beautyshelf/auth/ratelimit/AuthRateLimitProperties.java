package com.beautyshelf.auth.ratelimit;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.auth-rate-limit")
public record AuthRateLimitProperties(
    Policy loginIdentifier,
    Policy loginSource,
    Policy emailIdentifierHour,
    Policy emailIdentifierDay,
    Policy emailPurposeHour,
    Policy emailSourceHour,
    Policy verificationIdentifier,
    Policy verificationSource,
    Policy findIdIdentifier,
    Policy findIdSource,
    Policy signupSource,
    Policy recoverySource,
    Policy kakaoSource,
    int maxKeys
) {
    public record Policy(int max, Duration window) {
        public Policy {
            if (max < 1 || window == null || window.isZero() || window.isNegative()) {
                throw new IllegalArgumentException("Auth rate limit settings must be positive.");
            }
        }
    }
}

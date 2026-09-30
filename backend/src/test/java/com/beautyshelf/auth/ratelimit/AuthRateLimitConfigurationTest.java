package com.beautyshelf.auth.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.beautyshelf.common.config.ClockConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AuthRateLimitConfigurationTest {
    @Test
    void applicationPropertiesBindToAllAuthPolicies() {
        new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(ClockConfig.class, AuthRateLimiter.class)
            .run(context -> {
                assertThat(context).hasSingleBean(AuthRateLimiter.class);
                var properties = context.getBean(AuthRateLimitProperties.class);
                assertThat(properties.loginIdentifier().max()).isEqualTo(10);
                assertThat(properties.loginIdentifier().window()).isEqualTo(java.time.Duration.ofMinutes(15));
                assertThat(properties.emailIdentifierDay().max()).isEqualTo(20);
            });
    }
}

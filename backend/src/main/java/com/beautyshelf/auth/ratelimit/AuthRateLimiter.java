package com.beautyshelf.auth.ratelimit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** Short, instance-local fixed windows; no request body or identifier is retained in plaintext. */
@Component
@EnableConfigurationProperties(AuthRateLimitProperties.class)
public class AuthRateLimiter {
    private final AuthRateLimitProperties properties;
    private final Clock clock;
    private final Map<String, Counter> counters = new HashMap<>();
    private long operations;

    public AuthRateLimiter(AuthRateLimitProperties properties, Clock clock) {
        if (properties.maxKeys() < 1) {
            throw new IllegalArgumentException("Auth rate limit max-keys must be positive.");
        }
        List.of(properties.loginIdentifier(), properties.loginSource(),
            properties.emailIdentifierHour(), properties.emailIdentifierDay(), properties.emailPurposeHour(),
            properties.emailSourceHour(), properties.verificationIdentifier(), properties.verificationSource(),
            properties.findIdIdentifier(), properties.findIdSource(), properties.signupSource(),
            properties.recoverySource(), properties.kakaoSource());
        this.properties = properties;
        this.clock = clock;
    }

    public void login(String email, String source) {
        consume(List.of(
            rule("login:identity:", email, properties.loginIdentifier()),
            rule("login:source:", source, properties.loginSource())
        ));
    }

    public void emailSend(String email, String purpose, String source) {
        consume(List.of(
            rule("email:identity:hour:", email, properties.emailIdentifierHour()),
            rule("email:identity:day:", email, properties.emailIdentifierDay()),
            rule("email:purpose:" + purpose + ":", email, properties.emailPurposeHour()),
            rule("email:source:", source, properties.emailSourceHour())
        ));
    }

    public void accountLinkSend(String opaqueToken, String source) {
        consume(List.of(
            rule("email:link-token:", opaqueToken, properties.emailPurposeHour()),
            rule("email:source:", source, properties.emailSourceHour())
        ));
    }

    public void verification(String email, String source) {
        consume(List.of(
            rule("verify:identity:", email, properties.verificationIdentifier()),
            rule("verify:source:", source, properties.verificationSource())
        ));
    }

    public void accountLinkVerification(String opaqueToken, String source) {
        consume(List.of(
            rule("verify:link-token:", opaqueToken, properties.verificationIdentifier()),
            rule("verify:source:", source, properties.verificationSource())
        ));
    }

    public void findId(String nickname, String source) {
        consume(List.of(
            rule("find-id:identity:", nickname, properties.findIdIdentifier()),
            rule("find-id:source:", source, properties.findIdSource())
        ));
    }

    public void signup(String source) {
        consume(List.of(rule("signup:source:", source, properties.signupSource())));
    }

    public void recovery(String source) {
        consume(List.of(rule("recovery:source:", source, properties.recoverySource())));
    }

    public void kakao(String source) {
        consume(List.of(rule("kakao:source:", source, properties.kakaoSource())));
    }

    private Rule rule(String namespace, String value, AuthRateLimitProperties.Policy policy) {
        String normalized = value == null ? "unknown" : value.trim().toLowerCase(Locale.ROOT);
        return new Rule(namespace + sha256(normalized), policy);
    }

    private synchronized void consume(List<Rule> rules) {
        Instant now = clock.instant();
        if (++operations % 256 == 0) {
            counters.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        }
        for (Rule rule : rules) {
            Counter counter = counters.get(rule.key());
            if (counter != null && counter.expiresAt().isAfter(now) && counter.count() >= rule.policy().max()) {
                throw new AuthRateLimitException(Math.max(1, Duration.between(now, counter.expiresAt()).toSeconds() + 1));
            }
        }
        long additionalKeys = rules.stream().filter(rule -> !counters.containsKey(rule.key())).count();
        if (counters.size() + additionalKeys > properties.maxKeys()) {
            counters.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
            additionalKeys = rules.stream().filter(rule -> !counters.containsKey(rule.key())).count();
            if (counters.size() + additionalKeys > properties.maxKeys()) {
                throw new AuthRateLimitException(60);
            }
        }
        for (Rule rule : rules) {
            Counter counter = counters.get(rule.key());
            if (counter == null || !counter.expiresAt().isAfter(now)) {
                counters.put(rule.key(), new Counter(1, now.plus(rule.policy().window())));
            } else {
                counters.put(rule.key(), new Counter(counter.count() + 1, counter.expiresAt()));
            }
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private record Rule(String key, AuthRateLimitProperties.Policy policy) {}
    private record Counter(int count, Instant expiresAt) {}
}

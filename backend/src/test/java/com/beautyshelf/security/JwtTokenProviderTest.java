package com.beautyshelf.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private final JwtTokenProvider provider = provider();

    @Test
    void signedTokenCarriesUserIdAndAuthVersion() {
        String token = provider.createToken(42L, "user@example.test", 7L);

        assertThat(provider.getIdentity(token))
            .isEqualTo(new JwtTokenProvider.TokenIdentity(42L, "user@example.test", 7L));
    }

    @Test
    void tamperedAuthVersionCannotPassSignatureVerification() {
        String token = provider.createToken(42L, "user@example.test", 0L);
        String[] segments = token.split("\\.");
        String payload = new String(java.util.Base64.getUrlDecoder().decode(segments[1]));
        String changed = payload.replace("\"authVersion\":0", "\"authVersion\":1");
        assertThat(changed).isNotEqualTo(payload);
        String tampered = segments[0] + "."
            + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(changed.getBytes())
            + "." + segments[2];

        assertThatThrownBy(() -> provider.getIdentity(tampered)).isInstanceOf(JwtException.class);
    }

    private JwtTokenProvider provider() {
        JwtTokenProvider result = new JwtTokenProvider("test-only-secret-with-at-least-32-bytes", 3_600_000);
        result.initialize();
        return result;
    }
}

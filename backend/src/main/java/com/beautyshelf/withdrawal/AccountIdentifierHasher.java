package com.beautyshelf.withdrawal;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AccountIdentifierHasher {
    private static final String HMAC_SHA_256 = "HmacSHA256";
    private final byte[] secret;
    public AccountIdentifierHasher(@Value("${app.account-withdrawal.hmac-secret}") String secret) {
        if (!StringUtils.hasText(secret) || secret.trim().length() < 32) {
            throw new IllegalStateException("ACCOUNT_WITHDRAWAL_HMAC_SECRET must be at least 32 characters.");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }
    public String hashEmail(String normalizedEmail) { return hmac("EMAIL:" + normalizedEmail); }
    public String hashKakaoProviderId(String providerUserId) { return hmac("KAKAO:" + providerUserId); }
    private String hmac(String value) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA_256);
            mac.init(new SecretKeySpec(secret, HMAC_SHA_256));
            return java.util.HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Unable to hash account identifier.", exception);
        }
    }
}

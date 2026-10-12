package com.beautyshelf.auth;

import jakarta.validation.constraints.AssertTrue;

public record TermsAgreementRequest(
    @AssertTrue(message = "이용약관에 동의해주세요.")
    Boolean termsAgreed,

    @AssertTrue(message = "개인정보 수집·이용에 동의해주세요.")
    Boolean privacyAgreed,

    Boolean marketingAgreed
) {
}

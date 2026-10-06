package com.beautyshelf.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import com.beautyshelf.user.Gender;

public record SignupRequest(
    @NotBlank
    @Email
    String email,

    @NotBlank
    @Size(min = 8, max = 100)
    @Pattern(regexp = ".*[^A-Za-z0-9].*", message = "Password must contain at least one special character.")
    String password,

    @NotBlank
    @Size(max = 100)
    String name,

    @NotNull
    Gender gender,

    @NotBlank
    @Size(min = 2, max = 30)
    String nickname,

    @AssertTrue(message = "이용약관에 동의해주세요.")
    Boolean termsAgreed,

    @AssertTrue(message = "개인정보 처리방침에 동의해주세요.")
    Boolean privacyAgreed,

    Boolean marketingAgreed
) {
}

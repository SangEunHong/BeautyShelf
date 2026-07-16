package com.beautyshelf.auth.email;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record EmailVerificationVerifyRequest(
    @NotBlank(message = "이메일을 입력해주세요.")
    @Email(message = "올바른 이메일 형식으로 입력해주세요.")
    String email,

    @NotBlank(message = "인증번호를 입력해주세요.")
    String code
) {
}

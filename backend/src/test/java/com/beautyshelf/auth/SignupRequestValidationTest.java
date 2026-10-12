package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class SignupRequestValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void nameIsRequiredForLocalSignup() {
        SignupRequest request = request(" ", "nickname");
        assertThat(validator.validate(request)).extracting(violation -> violation.getPropertyPath().toString())
            .contains("name");
    }

    @Test
    void validNameAndNicknameAreAccepted() {
        assertThat(validator.validate(request("Beauty", "nickname"))).isEmpty();
        assertThat(validator.validate(request("Beauty", "x")))
            .extracting(violation -> violation.getPropertyPath().toString()).contains("nickname");
    }

    private SignupRequest request(String name, String nickname) {
        return new SignupRequest("user@example.com", "password!", name, nickname, true, true, false);
    }
}

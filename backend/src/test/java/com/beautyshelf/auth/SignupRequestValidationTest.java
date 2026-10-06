package com.beautyshelf.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.beautyshelf.user.Gender;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

class SignupRequestValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void nameAndGenderAreRequiredForLocalSignup() {
        SignupRequest request = request(" ", null, "nickname");
        assertThat(validator.validate(request)).extracting(violation -> violation.getPropertyPath().toString())
            .contains("name", "gender");
    }

    @Test
    void bothGenderValuesAndValidNicknameAreAccepted() {
        assertThat(validator.validate(request("Beauty", Gender.MALE, "nickname"))).isEmpty();
        assertThat(validator.validate(request("Beauty", Gender.FEMALE, "nickname"))).isEmpty();
        assertThat(validator.validate(request("Beauty", Gender.FEMALE, "x")))
            .extracting(violation -> violation.getPropertyPath().toString()).contains("nickname");
    }

    private SignupRequest request(String name, Gender gender, String nickname) {
        return new SignupRequest("user@example.com", "password!", name, gender, nickname, true, true, false);
    }
}

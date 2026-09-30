package com.beautyshelf.productimage;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

@Target({FIELD, PARAMETER})
@Retention(RUNTIME)
@Constraint(validatedBy = HttpSourceUrlValidator.class)
public @interface HttpSourceUrl {
    String message() default "must be an absolute HTTP(S) URL with a host";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}

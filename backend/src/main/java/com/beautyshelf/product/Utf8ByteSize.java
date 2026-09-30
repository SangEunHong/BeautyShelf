package com.beautyshelf.product;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;
import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

/** MySQL utf8mb4 TEXT capacity is measured in bytes, not Java characters. */
@Target({FIELD, PARAMETER})
@Retention(RUNTIME)
@Constraint(validatedBy = Utf8ByteSizeValidator.class)
public @interface Utf8ByteSize {
    String message() default "UTF-8 length must not exceed {max} bytes";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
    int max();
}

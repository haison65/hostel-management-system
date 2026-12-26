package vn.qlpt.auth;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

/**
 * At least 10 characters (FR-AUTH-01) and at most 72 bytes, because BCrypt does not read further.
 * Null is allowed; add NotNull where a password is required.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ValidPassword.Validator.class)
@interface ValidPassword {

  String message() default "Mật khẩu cần ít nhất 10 ký tự";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  class Validator implements ConstraintValidator<ValidPassword, String> {

    @Override
    public boolean isValid(String password, ConstraintValidatorContext context) {
      if (password == null) {
        return true;
      }
      if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
        context.disableDefaultConstraintViolation();
        context
            .buildConstraintViolationWithTemplate("Mật khẩu quá dài, tối đa 72 ký tự không dấu")
            .addConstraintViolation();
        return false;
      }
      return password.codePointCount(0, password.length()) >= 10;
    }
  }
}

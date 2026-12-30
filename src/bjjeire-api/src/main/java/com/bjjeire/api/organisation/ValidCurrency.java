package com.bjjeire.api.organisation;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Currency;
import java.util.Locale;
import java.util.Set;

/**
 * An ISO 4217 currency code with two decimal places, such as {@code EUR}. Null is allowed.
 *
 * <p>Every amount is stored and sent to Stripe in hundredths. Stripe reads a currency without decimals, such as JPY, in
 * whole units, so 30 yen would be charged as 3,000.
 */
@Documented
@Constraint(validatedBy = ValidCurrency.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidCurrency {
    String message() default "must be an ISO 4217 currency code with two decimal places";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** The decimal places every stored amount assumes. */
    int DECIMALS = 2;

    /** Two decimals in ISO 4217, none at Stripe (docs.stripe.com/currencies, zero-decimal currencies). */
    Set<String> CHARGED_WITHOUT_DECIMALS = Set.of("MGA");

    /** Checks the code with {@link Currency#getInstance(String)}, ignoring case. */
    class Validator implements ConstraintValidator<ValidCurrency, String> {
        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || supports(value);
        }

        /** Whether amounts in this currency can be stored, shown and charged. */
        static boolean supports(String code) {
            String normalised = code.trim().toUpperCase(Locale.ROOT);
            try {
                return Currency.getInstance(normalised).getDefaultFractionDigits() == DECIMALS
                        && !CHARGED_WITHOUT_DECIMALS.contains(normalised);
            } catch (IllegalArgumentException invalid) {
                return false;
            }
        }
    }
}

package com.bjjeire.api.account;

import com.bjjeire.api.bjjeirecompetition.Belt;
import com.bjjeire.api.bjjeirecompetition.Gender;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.LocalDate;

/**
 * The competitor details a sign-up needs (research R11). Nationality, gender and belt may be left out while the holder
 * fills them in; without them {@code profileComplete} is false and no sign-up is allowed.
 *
 * @param academy null for "no academy"
 * @param affiliation the wider team, optional; blank means none
 */
public record SaveCompetitorDetailsCommand(
        @Size(max = 60) String middleName,
        @IsoCountry String nationality,
        @NotNull @Past LocalDate dateOfBirth,
        Gender gender,
        Belt belt,
        @Valid AcademyChoice academy,
        @Size(max = 80) String affiliation,

        @Size(max = 30) @Pattern(regexp = PHONE_PATTERN, message = "must be a phone number") String phone,

        @Valid PostalAddress address) {
    /** Digits, spaces, brackets and hyphens, optionally after a leading plus. */
    public static final String PHONE_PATTERN = "^\\+?[0-9][0-9 ()-]{5,28}$";

    /**
     * The academy the competitor typed (spec 006, #9013).
     *
     * @param gymId retired with the Irish directory: not part of the contract, and refused with 400
     *     {@code ACADEMY_GYM_RETIRED} when a client still sends it
     * @param name the typed name
     */
    @TypedName
    public record AcademyChoice(
            @Schema(hidden = true) String gymId,
            @Size(max = 80) String name) {}

    /** An academy needs a typed name. Choose "no academy" by sending {@code academy: null}. */
    @Documented
    @Constraint(validatedBy = TypedName.Validator.class)
    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    public @interface TypedName {
        String message() default "type an academy name, or choose no academy";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};

        /**
         * Valid when the name is not blank. A choice carrying a {@code gymId} passes here so the service refuses it
         * with the specific {@code ACADEMY_GYM_RETIRED}, not a generic missing-name error.
         */
        class Validator implements ConstraintValidator<TypedName, AcademyChoice> {
            @Override
            public boolean isValid(AcademyChoice value, ConstraintValidatorContext context) {
                return value == null
                        || value.gymId() != null
                        || value.name() != null && !value.name().isBlank();
            }
        }
    }
}

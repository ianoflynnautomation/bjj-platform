package com.bjjeire.api.account;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.bjjeirecompetition.Belt;
import com.bjjeire.api.bjjeirecompetition.Gender;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The rules a save must meet (data-model.md § Account and § CompetitorDetails). */
class SaveAccountCommandTest {
    private static final LocalDate BIRTHDAY = LocalDate.of(1990, 4, 12);

    private static jakarta.validation.ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    @Tag("#5007")
    void shouldAcceptAFullProfile() {
        assertThat(validator.validate(valid())).isEmpty();
    }

    @Test
    @Tag("#7003")
    void shouldAcceptBasicDetailsWithNoCompetitorDetails() {
        assertThat(validator.validate(new SaveAccountCommand("Aoife", "Byrne", null)))
                .isEmpty();
    }

    @Test
    @Tag("#5008")
    void shouldAcceptNoAcademyAndNoAffiliation() {
        assertThat(validator.validate(withAcademy(null, null))).isEmpty();
    }

    @Test
    @Tag("#7003")
    void shouldRequireBothNamesAndADateOfBirthInCompetitorDetails() {
        SaveAccountCommand empty = new SaveAccountCommand(
                " ", "", new SaveCompetitorDetailsCommand(null, null, null, null, null, null, null, null, null));

        assertThat(fields(validator.validate(empty)))
                .containsExactlyInAnyOrder("firstName", "lastName", "competitorDetails.dateOfBirth");
    }

    @Test
    void shouldLimitNamesToSixtyCharactersAndTeamsToEighty() {
        String sixtyOne = "a".repeat(61);
        String eightyOne = "a".repeat(81);
        SaveAccountCommand tooLong = new SaveAccountCommand(
                sixtyOne,
                sixtyOne,
                details(
                        sixtyOne,
                        "IE",
                        BIRTHDAY,
                        new SaveCompetitorDetailsCommand.AcademyChoice(null, eightyOne),
                        eightyOne));

        assertThat(fields(validator.validate(tooLong)))
                .containsExactlyInAnyOrder(
                        "firstName",
                        "lastName",
                        "competitorDetails.middleName",
                        "competitorDetails.academy.name",
                        "competitorDetails.affiliation");
        assertThat(validator.validate(new SaveAccountCommand(
                        "a".repeat(60),
                        "a".repeat(60),
                        details(
                                "a".repeat(60),
                                "IE",
                                BIRTHDAY,
                                new SaveCompetitorDetailsCommand.AcademyChoice(null, "a".repeat(80)),
                                "a".repeat(80)))))
                .isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ie", "IRL", "XX", "I", "Ireland"})
    void shouldRequireAnIsoAlpha2Nationality(String nationality) {
        Set<String> fields = fields(validator.validate(
                new SaveAccountCommand("Aoife", "Byrne", details(null, nationality, BIRTHDAY, null, null))));

        assertThat(fields).containsExactly("competitorDetails.nationality");
    }

    @Test
    void shouldRequireADateOfBirthInThePast() {
        SaveAccountCommand future = new SaveAccountCommand(
                "Aoife", "Byrne", details(null, "IE", LocalDate.now().plusDays(1), null, null));

        assertThat(fields(validator.validate(future))).containsExactly("competitorDetails.dateOfBirth");
    }

    @Test
    @Tag("#5008")
    void shouldNeedAnAcademyNameOrADirectoryGym() {
        assertThat(fields(validator.validate(
                        withAcademy(new SaveCompetitorDetailsCommand.AcademyChoice(null, " "), null))))
                .containsExactly("competitorDetails.academy");
        assertThat(fields(validator.validate(
                        withAcademy(new SaveCompetitorDetailsCommand.AcademyChoice("not-an-object-id", null), null))))
                .containsExactly("competitorDetails.academy.gymId");
        assertThat(validator.validate(withAcademy(
                        new SaveCompetitorDetailsCommand.AcademyChoice("665624c1ad01ce465c6cf456", null), null)))
                .isEmpty();
    }

    @Test
    void shouldCheckTheOptionalPhoneAndAddress() {
        SaveAccountCommand bad = new SaveAccountCommand(
                "Aoife",
                "Byrne",
                new SaveCompetitorDetailsCommand(
                        null,
                        "IE",
                        BIRTHDAY,
                        Gender.FEMALE,
                        Belt.BLUE,
                        null,
                        null,
                        "call me",
                        new PostalAddress("a".repeat(201), "a".repeat(21), "a".repeat(101), "a".repeat(101), "Eire")));

        assertThat(fields(validator.validate(bad)))
                .containsExactlyInAnyOrder(
                        "competitorDetails.phone",
                        "competitorDetails.address.street",
                        "competitorDetails.address.postcode",
                        "competitorDetails.address.city",
                        "competitorDetails.address.region",
                        "competitorDetails.address.country");
    }

    @Test
    @Tag("#7004")
    void shouldCallAnAccountCompleteOnlyWithNamesAndCompetitorDetailsHoldingNationalityDateOfBirthGenderAndBelt() {
        CompetitorDetails details =
                new CompetitorDetails(null, "IE", BIRTHDAY, Gender.FEMALE, Belt.BLUE, null, null, null, null);
        Account complete = Account.builder()
                .firstName("Aoife")
                .lastName("Byrne")
                .competitorDetails(details)
                .build();

        assertThat(complete.isProfileComplete()).isTrue();
        assertThat(complete.toBuilder().competitorDetails(null).build().isProfileComplete())
                .isFalse();
        assertThat(with(
                        complete,
                        new CompetitorDetails(null, null, BIRTHDAY, Gender.FEMALE, Belt.BLUE, null, null, null, null)))
                .isFalse();
        assertThat(with(complete, new CompetitorDetails(null, "IE", BIRTHDAY, null, Belt.BLUE, null, null, null, null)))
                .isFalse();
        assertThat(with(
                        complete,
                        new CompetitorDetails(null, "IE", BIRTHDAY, Gender.FEMALE, null, null, null, null, null)))
                .isFalse();
        assertThat(with(
                        complete,
                        new CompetitorDetails(null, "IE", null, Gender.FEMALE, Belt.BLUE, null, null, null, null)))
                .isFalse();
        assertThat(complete.toBuilder().firstName(" ").build().isProfileComplete())
                .isFalse();
        assertThat(complete.toBuilder().lastName(null).build().isProfileComplete())
                .isFalse();
    }

    private static boolean with(Account account, CompetitorDetails details) {
        return account.toBuilder().competitorDetails(details).build().isProfileComplete();
    }

    private static SaveAccountCommand valid() {
        return new SaveAccountCommand(
                "Aoife",
                "Byrne",
                new SaveCompetitorDetailsCommand(
                        "Máire",
                        "IE",
                        BIRTHDAY,
                        Gender.FEMALE,
                        Belt.BLUE,
                        new SaveCompetitorDetailsCommand.AcademyChoice(null, "Team X"),
                        "Alliance",
                        "+353 87 123 4567",
                        new PostalAddress("1 Main Street", "D01 X2Y3", "Dublin", "Dublin", "IE")));
    }

    private static SaveAccountCommand withAcademy(
            SaveCompetitorDetailsCommand.AcademyChoice academy, String affiliation) {
        return new SaveAccountCommand("Aoife", "Byrne", details("Máire", "IE", BIRTHDAY, academy, affiliation));
    }

    private static SaveCompetitorDetailsCommand details(
            String middleName,
            String nationality,
            LocalDate dateOfBirth,
            SaveCompetitorDetailsCommand.AcademyChoice academy,
            String affiliation) {
        return new SaveCompetitorDetailsCommand(
                middleName, nationality, dateOfBirth, Gender.FEMALE, Belt.BLUE, academy, affiliation, null, null);
    }

    private static Set<String> fields(Set<ConstraintViolation<SaveAccountCommand>> violations) {
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }
}

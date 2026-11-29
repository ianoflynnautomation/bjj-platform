package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bjjeire.api.web.FeatureFlag;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

/**
 * ADR-0019, specs/004-accounts-order-history research R2: the API refuses to start with the placeholder account issuer
 * while either feature that uses accounts is on, anywhere but local development. Otherwise a deployed API would accept
 * nobody's sign-in and the shop's and competitions' account pages would fail at the first request.
 */
class AccountIssuerGuardTest {
    private static final String PLACEHOLDER =
            "https://00000000-0000-0000-0000-000000000000.ciamlogin.com/00000000-0000-0000-0000-000000000000/v2.0";
    private static final String REAL =
            "https://6f1c2b3a-1111-2222-3333-444455556666.ciamlogin.com/" + "6f1c2b3a-1111-2222-3333-444455556666/v2.0";

    @ParameterizedTest
    @ValueSource(strings = {"BjjEireCompetitions", "Merch"})
    void shouldRefuseToStartWithThePlaceholderIssuerWhileAFeatureThatUsesAccountsIsOn(String flag) {
        assertThatThrownBy(() -> AccountIssuerGuard.requireConfigured(
                        auth(PLACEHOLDER), Map.of(flag, true), profiles("production")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bjjeire.account-auth.issuer-uri");
    }

    @ParameterizedTest
    @ValueSource(strings = {"BjjEireCompetitions", "Merch"})
    void shouldRefuseToStartWithNoIssuerWhileAFeatureThatUsesAccountsIsOn(String flag) {
        assertThatThrownBy(() -> AccountIssuerGuard.requireConfigured(auth(" "), Map.of(flag, true), profiles()))
                .isInstanceOf(IllegalStateException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"BjjEireCompetitions", "Merch"})
    void shouldStartWithARealIssuer(String flag) {
        assertThatCode(() ->
                        AccountIssuerGuard.requireConfigured(auth(REAL), Map.of(flag, true), profiles("production")))
                .doesNotThrowAnyException();
    }

    @org.junit.jupiter.api.Test
    void shouldStartWithThePlaceholderWhileBothFeaturesAreOff() {
        assertThatCode(() -> AccountIssuerGuard.requireConfigured(
                        auth(PLACEHOLDER),
                        Map.of(FeatureFlag.BJJEIRE_COMPETITIONS.wireName(), false, FeatureFlag.MERCH.wireName(), false),
                        profiles("production")))
                .doesNotThrowAnyException();
    }

    @org.junit.jupiter.api.Test
    void shouldStartWithThePlaceholderInLocalDevelopment() {
        assertThatCode(() -> AccountIssuerGuard.requireConfigured(
                        auth(PLACEHOLDER), Map.of("Merch", true, "BjjEireCompetitions", true), profiles("local")))
                .doesNotThrowAnyException();
    }

    @org.junit.jupiter.api.Test
    void shouldRefuseToStartWithThePlaceholderWhenLocalRunsNextToADeployedProfile() {
        assertThatThrownBy(() -> AccountIssuerGuard.requireConfigured(
                        auth(PLACEHOLDER), Map.of("Merch", true), profiles("local", "production")))
                .isInstanceOf(IllegalStateException.class);
    }

    private static BjjEireProperties.AccountAuth auth(String issuer) {
        return new BjjEireProperties.AccountAuth(issuer, List.of("api://bjjeire-account-api"), null);
    }

    private static MockEnvironment profiles(String... active) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(active);
        return environment;
    }
}

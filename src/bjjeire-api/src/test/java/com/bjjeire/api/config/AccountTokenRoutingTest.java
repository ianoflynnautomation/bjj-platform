package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.web.FeatureFlagServiceImpl;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * #7001: an account token reaches the account tenant while either feature that uses accounts is on. Every IT runs with
 * both on, so a shop-only site is proven here: with only {@code Merch} on, a real account token must not be sent to the
 * workforce decoder, which would refuse every sign-in.
 */
class AccountTokenRoutingTest {

    @ParameterizedTest
    @Tag("#7001")
    @CsvSource({"true,false,true", "false,true,true", "true,true,true", "false,false,false"})
    void shouldSendAccountTokensToTheAccountTenantWhileEitherFeatureIsOn(
            boolean bjjEireCompetitions, boolean merch, boolean expected) {
        var flags = new FeatureFlagServiceImpl(new BjjEireProperties(
                null, null, null, null, null, Map.of("BjjEireCompetitions", bjjEireCompetitions, "Merch", merch)));

        assertThat(SecurityConfig.accountsEnabled(flags)).isEqualTo(expected);
    }
}

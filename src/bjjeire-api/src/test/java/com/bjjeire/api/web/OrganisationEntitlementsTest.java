package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class OrganisationEntitlementsTest {
    @Test
    void shouldTreatABlankListAsNoEntitlements() {
        assertThat(OrganisationEntitlements.parse(null)).isEmpty();
        assertThat(OrganisationEntitlements.parse("")).isEmpty();
        assertThat(OrganisationEntitlements.parse("  ")).isEmpty();
        assertThat(OrganisationEntitlements.parse("Gym, Attendance,")).containsExactlyInAnyOrder("Gym", "Attendance");
    }

    @Test
    void shouldReplaceAndReset() {
        OrganisationEntitlements entitlements = OrganisationEntitlements.of(Set.of("Gym"));

        entitlements.replace(Set.of("Billing"));

        assertThat(entitlements.includes(FeatureFlag.GYM)).isFalse();
        assertThat(entitlements.includes(FeatureFlag.BILLING)).isTrue();
        entitlements.reset();
        assertThat(entitlements.includes(FeatureFlag.GYM)).isTrue();
        assertThat(entitlements.includes(FeatureFlag.BILLING)).isFalse();
    }
}

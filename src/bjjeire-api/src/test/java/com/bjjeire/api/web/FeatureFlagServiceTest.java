package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bjjeire.api.config.BjjEireProperties;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FeatureFlagServiceTest {
    @Test
    void shouldFailClosedWhenConfigurationIsEmpty() {
        FeatureFlagService service = service(Map.of());

        for (FeatureFlag flag : FeatureFlag.values()) {
            assertThat(service.isEnabled(flag, FeatureFlagContext.anonymous())).isFalse();
        }
    }

    @Test
    void shouldMatchExactWireName() {
        FeatureFlagService service = service(Map.of("Competitions", true, "Merch", false));

        assertThat(service.isEnabled(FeatureFlag.COMPETITIONS, FeatureFlagContext.anonymous()))
                .isTrue();
        assertThat(service.isEnabled(FeatureFlag.MERCH, FeatureFlagContext.anonymous()))
                .isFalse();
    }

    @Test
    void shouldMatchRelaxedConfigurationKey() {
        FeatureFlagService service = service(Map.of("competitions", true, "merch", true));

        assertThat(service.frontendFlags()).containsEntry("Competitions", true).containsEntry("Merch", true);
    }

    @Test
    void shouldPreferExactKeyOverRelaxedKey() {
        Map<String, Boolean> configured = new LinkedHashMap<>();
        configured.put("Competitions", false);
        configured.put("competitions", true);

        FeatureFlagService service = service(configured);

        assertThat(service.isEnabled(FeatureFlag.COMPETITIONS, FeatureFlagContext.anonymous()))
                .isFalse();
    }

    @Test
    void shouldUseFirstRelaxedKeyInConfigurationOrder() {
        Map<String, Boolean> configured = new LinkedHashMap<>();
        configured.put("COMPETITIONS", false);
        configured.put("competitions", true);

        FeatureFlagService service = service(configured);

        assertThat(service.isEnabled(FeatureFlag.COMPETITIONS, FeatureFlagContext.anonymous()))
                .isFalse();
    }

    /** #9011: a switch of the retired directory left in an environment's values is not served. */
    @Test
    @Tag("#9011")
    void shouldOmitUnknownConfigurationKeysFromTheFrontendSnapshot() {
        Map<String, Boolean> configured = new LinkedHashMap<>();
        configured.put("Competitions", true);
        configured.put("Gyms", true);
        configured.put("GymsMap", true);

        assertThat(service(configured).frontendFlags().keySet())
                .containsExactlyInAnyOrder(
                        "Competitions",
                        "Merch",
                        "Gym",
                        "Attendance",
                        "BeltTracking",
                        "Billing",
                        "Booking",
                        "PointOfSale",
                        "FacilityAccess",
                        "MemberApp",
                        "Dashboard",
                        "Reporting",
                        "AttendanceAnalytics",
                        "RevenueForecasting",
                        "MemberInsights")
                .doesNotContain("Gyms", "GymsMap");
        assertThat(service(configured).frontendFlags())
                .containsEntry("Competitions", true)
                // #6026: unconfigured, merch fails closed.
                .containsEntry("Merch", false);
    }

    @Test
    void shouldKeepTheSameResultForAnonymousAndOpaqueSubjects() {
        FeatureFlagService service = service(Map.of("Competitions", true, "Merch", false));
        FeatureFlagContext subject = new FeatureFlagContext("principal-sub-1");

        assertThat(service.isEnabled(FeatureFlag.COMPETITIONS, FeatureFlagContext.anonymous()))
                .isTrue();
        assertThat(service.isEnabled(FeatureFlag.COMPETITIONS, subject)).isTrue();
        assertThat(service.isEnabled(FeatureFlag.MERCH, subject)).isFalse();
        assertThat(service.frontendFlags()).doesNotContainKey("subjectKey");
        assertThat(service.frontendFlags().toString()).doesNotContain("principal-sub-1");
    }

    @Test
    void shouldRejectMutationOfTheFrontendSnapshot() {
        FeatureFlagService service = service(Map.of("Merch", true));
        Map<String, Boolean> snapshot = service.frontendFlags();

        assertThatThrownBy(() -> snapshot.put("Merch", false)).isInstanceOf(UnsupportedOperationException.class);
        assertThat(service.frontendFlags()).containsEntry("Merch", true);
    }

    @Test
    void shouldRejectNullFlagAndNullContext() {
        FeatureFlagService service = service(Map.of());

        assertThatThrownBy(() -> service.isEnabled(null, FeatureFlagContext.anonymous()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> service.isEnabled(FeatureFlag.MERCH, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldRejectEmailAndDisplayNameSubjectKeysWithoutEchoingThem() {
        assertThatThrownBy(() -> new FeatureFlagContext("ian@example.com"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining("ian@example.com")
                .hasMessageNotContaining("@");
        assertThatThrownBy(() -> new FeatureFlagContext("Jane Doe"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageNotContaining("Jane");
    }

    @Test
    void shouldTreatBlankSubjectAsAnonymousAndHideTheKeyFromToString() {
        assertThat(new FeatureFlagContext("   ")).isEqualTo(FeatureFlagContext.anonymous());
        assertThat(new FeatureFlagContext("  principal-sub-1  ")).isEqualTo(new FeatureFlagContext("principal-sub-1"));
        assertThat(new FeatureFlagContext("principal-sub-1").toString()).doesNotContain("principal-sub-1");
    }

    private static FeatureFlagService service(Map<String, Boolean> flags) {
        return new FeatureFlagServiceImpl(new BjjEireProperties(null, null, null, null, null, flags));
    }
}

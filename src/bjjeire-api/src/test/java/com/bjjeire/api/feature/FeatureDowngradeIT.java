package com.bjjeire.api.feature;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.web.FeatureCatalogue;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Withdrawing a feature that has data keeps it readable for 30 days, then switches it off. */
class FeatureDowngradeIT extends MongoIntegrationTest {
    @Autowired
    private FeatureDowngradeReconciler reconciler;

    @Test
    void shouldStayReadableForThirtyDaysAndThenSwitchOff() {
        switchDashboardOn();
        ResponseEntity<String> whileEntitled = post(ApiRoutes.DASHBOARD);
        assertThat(whileEntitled.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        Set<String> withoutDashboard = new HashSet<>(FeatureCatalogue.storedWireNames());
        withoutDashboard.remove("Dashboard");
        entitlements.replace(withoutDashboard);
        reconciler.reconcile();

        FeatureSetting during = saved();
        assertThat(during.getReadOnlyUntil()).isEqualTo(FIXED_NOW.plus(FeatureDowngradeReconciler.WINDOW));
        assertThat(featureFlags.isEnabled(FeatureFlag.DASHBOARD, FeatureFlagContext.anonymous()))
                .isTrue();
        ResponseEntity<String> write = post(ApiRoutes.DASHBOARD);
        assertThat(write.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(write.getBody()).contains("urn:bjjeire:feature-read-only");
        assertThat(post(ApiRoutes.DASHBOARD).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ResponseEntity<String> read = get(ApiRoutes.DASHBOARD);
        assertThat(read.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        during.setReadOnlyUntil(FIXED_NOW.minusSeconds(1));
        mongoTemplate.save(during);
        featureFlags.evict();
        reconciler.reconcile();

        assertThat(saved().getScope()).isEqualTo("off");
        assertThat(mongoTemplate.findAll(FeatureSetting.class)).isNotEmpty();
        assertThat(featureFlags.isEnabled(FeatureFlag.DASHBOARD, FeatureFlagContext.anonymous()))
                .isFalse();
        assertThat(post(ApiRoutes.DASHBOARD).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void shouldRefuseAnOwnerWriteWhileTheExportWindowIsOpen() {
        assertThat(putFeature("Gym", 0L, "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(putFeature("Booking", 0L, "allLocations").getStatusCode()).isEqualTo(HttpStatus.OK);
        Set<String> withoutBooking = new HashSet<>(FeatureCatalogue.storedWireNames());
        withoutBooking.remove("Booking");
        entitlements.replace(withoutBooking);
        reconciler.reconcile();

        FeatureSetting booking = saved("Booking");
        assertThat(booking.getReadOnlyUntil()).isEqualTo(FIXED_NOW.plus(FeatureDowngradeReconciler.WINDOW));
        assertThat(booking.getScope()).isEqualTo("allLocations");

        ResponseEntity<String> switchedOff = putFeature("Booking", booking.getVersion(), "off");
        assertThat(switchedOff.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(switchedOff.getBody()).contains("urn:bjjeire:feature-read-only");
        assertThat(saved("Booking").getScope()).isEqualTo("allLocations");
        assertThat(saved("Booking").getReadOnlyUntil()).isEqualTo(booking.getReadOnlyUntil());
        assertThat(saved("Booking").getVersion()).isEqualTo(booking.getVersion());

        ResponseEntity<String> preset = restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/preset",
                HttpMethod.POST,
                jsonEntity("{\"preset\":\"essentials\",\"dryRun\":true}"),
                String.class);
        assertThat(preset.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(preset.getBody()).contains("urn:bjjeire:feature-read-only");
        assertThat(saved("Booking").getScope()).isEqualTo("allLocations");
        assertThat(saved("Booking").getReadOnlyUntil()).isEqualTo(booking.getReadOnlyUntil());
        assertThat(mongoTemplate.findAll(FeatureSetting.class))
                .extracting(FeatureSetting::getFeature)
                .doesNotContain("Attendance");
    }

    private void switchDashboardOn() {
        ResponseEntity<String> response = restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/Dashboard",
                HttpMethod.PUT,
                jsonEntity("{\"scope\":\"allLocations\",\"version\":0}"),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private FeatureSetting saved() {
        return saved("Dashboard");
    }

    private FeatureSetting saved(String feature) {
        return mongoTemplate.findAll(FeatureSetting.class).stream()
                .filter(setting -> feature.equals(setting.getFeature()))
                .findFirst()
                .orElseThrow();
    }

    private ResponseEntity<String> putFeature(String feature, long version, String scope) {
        return restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/" + feature,
                HttpMethod.PUT,
                jsonEntity("{\"scope\":\"" + scope + "\",\"version\":" + version + "}"),
                String.class);
    }

    private ResponseEntity<String> post(String path) {
        return restTemplate.exchange(path, HttpMethod.POST, new HttpEntity<>(new HttpHeaders()), String.class);
    }

    private ResponseEntity<String> get(String path) {
        return restTemplate.exchange(path, HttpMethod.GET, new HttpEntity<>(new HttpHeaders()), String.class);
    }
}

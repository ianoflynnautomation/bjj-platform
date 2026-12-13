package com.bjjeire.api.feature;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** #9204: switching off names the impact, and confirming keeps the data. */
class FeatureOffImpactIT extends MongoIntegrationTest {
    @Test
    @Tag("#9204")
    void shouldNameTheImpactAndDeleteNothingWhenTheOwnerConfirms() {
        FeatureOffImpact autopay = new FeatureOffImpact() {
            @Override
            public String feature() {
                return "Billing";
            }

            @Override
            public List<String> impactOf(String nextScope, List<String> locationIds) {
                return "off".equals(nextScope) ? List.of("2 members on autopay") : List.of();
            }
        };
        featureOffImpacts.add(autopay);
        try {
            assertThat(put("{\"scope\":\"allLocations\",\"version\":0}").getStatusCode())
                    .isEqualTo(HttpStatus.OK);

            ResponseEntity<String> refused = put("{\"scope\":\"off\",\"version\":1}");
            assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(refused.getBody()).contains("urn:bjjeire:feature-off-impact");
            assertThat(refused.getBody()).contains("2 members on autopay");
            assertThat(saved().getScope()).isEqualTo("allLocations");

            ResponseEntity<String> confirmed = put("{\"scope\":\"off\",\"version\":1,\"confirmImpact\":true}");
            assertThat(confirmed.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(saved().getScope()).isEqualTo("off");
            assertThat(mongoTemplate.findAll(FeatureSetting.class)).hasSize(1);
        } finally {
            featureOffImpacts.remove(autopay);
        }
    }

    private ResponseEntity<String> put(String json) {
        return restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/Billing", HttpMethod.PUT, jsonEntity(json), String.class);
    }

    private FeatureSetting saved() {
        return mongoTemplate.findAll(FeatureSetting.class).get(0);
    }
}

package com.bjjeire.api.feature;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

/** A switch change records who did it and when. */
class FeatureAuditIT extends MongoIntegrationTest {
    @Test
    void shouldRecordWhoSwitchedTheFeature() {
        var response = restTemplate.exchange(
                ApiRoutes.FEATURE_ADMIN + "/Gym",
                HttpMethod.PUT,
                jsonEntity("{\"scope\":\"allLocations\",\"version\":0}"),
                String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        AuditLogEntry entry = mongoTemplate.findOne(
                Query.query(Criteria.where("action").is(AuditAction.FeatureSwitched)), AuditLogEntry.class);

        assertThat(entry).isNotNull();
        assertThat(entry.getActor()).isEqualTo(OWNER_LOGIN_ID);
        assertThat(entry.getEntityType()).isEqualTo("FeatureSetting");
        assertThat(entry.getEntityId()).isEqualTo("Gym");
        assertThat(entry.getTimestampUtc()).isEqualTo(FIXED_NOW);
    }
}

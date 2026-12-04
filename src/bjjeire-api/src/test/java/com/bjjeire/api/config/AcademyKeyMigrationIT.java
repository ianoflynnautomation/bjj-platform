package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.registration.BjjEireCompetitionRegistration;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.Map;
import java.util.TreeMap;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Query;

/**
 * Spec 006 research R3: academies picked from the retired directory were grouped by {@code gym:<id>}. Start-up rewrites
 * every grouping key from the stored name, so the same academy typed later lands in the same team (#9012, SC-003).
 */
class AcademyKeyMigrationIT extends MongoIntegrationTest {
    private static final String REGISTRATIONS = BjjEireCompetitionRegistration.ENTITY_NAME;
    private static final String GYM_A = "665f1c2b9b1e8a0012345678";
    private static final String GYM_B = "665f1c2b9b1e8a0087654321";

    @Autowired
    private MongoIndexInitializer indexes;

    @Test
    @Tag("#9012")
    void shouldRekeyDirectoryAcademiesByNameKeepTheirNamesAndKeepEveryTeamTogether() {
        insert("a1", new Document("gymId", GYM_A).append("name", "Gym X"), "gym:" + GYM_A, "Alliance", "alliance");
        insert("a2", new Document("gymId", GYM_A).append("name", "Gym X"), "gym:" + GYM_A, null, null);
        insert("b1", new Document("gymId", GYM_B).append("name", "Rathmines BJJ"), "gym:" + GYM_B, null, null);
        insert("c1", new Document("name", "Gým  Kilkenny"), "name:gým kilkenny", "Alliánce", "alliánce");
        insert("d1", null, null, null, null);
        Map<String, Integer> teamSizesBefore = teamSizes();

        indexes.migrate();

        assertThat(key("a1")).isEqualTo("name:gym x");
        assertThat(key("a2")).isEqualTo("name:gym x");
        assertThat(key("b1")).isEqualTo("name:rathmines bjj");
        assertThat(key("c1")).isEqualTo("name:gym kilkenny");
        assertThat(key("d1")).isNull();
        assertThat(field("c1", "affiliationKey")).isEqualTo("alliance");
        assertThat(field("a1", "affiliationKey")).isEqualTo("alliance");
        // Names shown on competition pages are untouched; the gym id stays as history.
        Document a1 = registration("a1");
        assertThat(a1.get("academy", Document.class).getString("name")).isEqualTo("Gym X");
        assertThat(a1.get("academy", Document.class).getString("gymId")).isEqualTo(GYM_A);
        // Every team has the same members as before, under its new key.
        assertThat(teamSizes().values()).containsExactlyInAnyOrderElementsOf(teamSizesBefore.values());
    }

    @Test
    @Tag("#9012")
    void shouldChangeNothingOnASecondRun() {
        insert("a1", new Document("gymId", GYM_A).append("name", "Gym X"), "gym:" + GYM_A, null, null);
        indexes.migrate();
        Document once = registration("a1");

        indexes.migrate();

        assertThat(registration("a1")).isEqualTo(once);
    }

    private void insert(String id, Document academy, String academyKey, String affiliation, String affiliationKey) {
        mongoTemplate.insert(
                new Document("_id", id)
                        .append("competitionId", "c1")
                        .append("divisionId", "d1")
                        .append("status", "CONFIRMED")
                        .append("academy", academy)
                        .append("academyKey", academyKey)
                        .append("affiliation", affiliation)
                        .append("affiliationKey", affiliationKey),
                REGISTRATIONS);
    }

    private Document registration(String id) {
        return mongoTemplate.findById(id, Document.class, REGISTRATIONS);
    }

    private String key(String id) {
        return field(id, "academyKey");
    }

    private String field(String id, String name) {
        return registration(id).getString(name);
    }

    private Map<String, Integer> teamSizes() {
        Map<String, Integer> sizes = new TreeMap<>();
        for (Document document : mongoTemplate.find(new Query(), Document.class, REGISTRATIONS)) {
            String academyKey = document.getString("academyKey");
            if (academyKey != null) {
                sizes.merge(academyKey, 1, Integer::sum);
            }
        }
        return sizes;
    }
}

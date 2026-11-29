package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.bjjeirecompetition.BjjEireCompetition;
import com.bjjeire.api.registration.BjjEireCompetitionRegistration;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.mongodb.core.index.IndexInfo;

/** #3017, research R4: the pre-rename collections are dropped at startup, not migrated. */
@ExtendWith(OutputCaptureExtension.class)
class LegacyCollectionDropIT extends MongoIntegrationTest {
    @Autowired
    private MongoIndexInitializer indexes;

    @Test
    @Tag("#3017")
    void shouldDropTheLegacyCollectionsLogTheirCountsAndKeepTheNewOnesIndexed(CapturedOutput output) {
        String competitions = MongoIndexInitializer.LEGACY_COLLECTIONS.get(0);
        String registrations = MongoIndexInitializer.LEGACY_COLLECTIONS.get(1);
        mongoTemplate.insert(List.of(new Document("slug", "a"), new Document("slug", "b")), competitions);
        mongoTemplate.insert(List.of(new Document("status", "CONFIRMED")), registrations);

        indexes.run(new DefaultApplicationArguments());

        assertThat(mongoTemplate.collectionExists(competitions)).isFalse();
        assertThat(mongoTemplate.collectionExists(registrations)).isFalse();
        assertThat(output)
                .contains("Dropped legacy collection " + competitions + " holding 2 document(s)")
                .contains("Dropped legacy collection " + registrations + " holding 1 document(s)");
        assertThat(indexNames(BjjEireCompetition.ENTITY_NAME))
                .contains("ix_bjjeire_competition_slug_unique", "ix_bjjeire_competition_status_date");
        assertThat(indexNames(BjjEireCompetitionRegistration.ENTITY_NAME))
                .contains("ix_registration_competition_division_status", "ux_registration_active_account_division");
    }

    @Test
    @Tag("#3017")
    void shouldStartNormallyAndSaySoWhenTheLegacyCollectionsAreAbsent(CapturedOutput output) {
        indexes.run(new DefaultApplicationArguments());
        indexes.run(new DefaultApplicationArguments());

        for (String legacy : MongoIndexInitializer.LEGACY_COLLECTIONS) {
            assertThat(mongoTemplate.collectionExists(legacy)).isFalse();
            assertThat(output).contains("Legacy collection " + legacy + " not present");
        }
    }

    /**
     * ADR-0019: sign-ups were keyed on {@code competitorId} before the rename. A database built then keeps those
     * indexes, under names the renamed ones would clash with, so start-up retires them. Left in place, the old unique
     * index would see every renamed sign-up as having no competitor, and refuse a second account in the same division.
     */
    @Test
    @Tag("#5020")
    void shouldRetireTheSignUpIndexesKeyedOnTheOldCompetitorIdSoTwoAccountsCanEnterTheSameDivision() {
        String signUps = BjjEireCompetitionRegistration.ENTITY_NAME;
        var collection = mongoTemplate.getCollection(signUps);
        collection.createIndex(
                new Document("competitorId", 1).append("competitionId", 1).append("divisionId", 1),
                new com.mongodb.client.model.IndexOptions()
                        .name("ux_registration_active_competitor_division")
                        .unique(true)
                        .partialFilterExpression(new Document("active", true)));
        collection.createIndex(
                new Document("competitorId", 1).append("competitionId", 1).append("unpaidSlot", 1),
                new com.mongodb.client.model.IndexOptions()
                        .name("ux_registration_unpaid_slot")
                        .unique(true)
                        .partialFilterExpression(new Document("unpaidSlot", new Document("$exists", true))));
        collection.createIndex(
                new Document("competitorId", 1).append("createdAt", 1),
                new com.mongodb.client.model.IndexOptions().name("ix_registration_competitor"));

        indexes.run(new DefaultApplicationArguments());

        assertThat(indexNames(signUps))
                .doesNotContain(
                        "ux_registration_active_competitor_division",
                        "ux_registration_unpaid_slot",
                        "ix_registration_competitor")
                .contains(
                        "ux_registration_active_account_division",
                        "ux_registration_account_unpaid_slot",
                        "ix_registration_account");
        Document first = new Document("accountId", "665624c1ad01ce465c6cf401")
                .append("competitionId", "665624c1ad01ce465c6cf4aa")
                .append("divisionId", "d1")
                .append("active", true);
        Document second = new Document(first).append("accountId", "665624c1ad01ce465c6cf402");
        second.remove("_id");
        collection.insertOne(first);
        collection.insertOne(second);
        assertThat(collection.countDocuments()).isEqualTo(2);
    }

    private List<String> indexNames(String collection) {
        return mongoTemplate.indexOps(collection).getIndexInfo().stream()
                .map(IndexInfo::getName)
                .toList();
    }
}

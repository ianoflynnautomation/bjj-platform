package com.bjjeire.api.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.bjjeire.api.account.Account;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.competition.CompetitionTestData;
import com.bjjeire.api.competition.DivisionResult;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.BootstrapProperties;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderStatus;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.ProductStatus;
import com.bjjeire.api.registration.CompetitionRegistration;
import com.bjjeire.api.registration.RegistrationStatus;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.LocalDate;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** The first start stamps every existing record onto the first location, and a second start changes nothing (#9130). */
class OrganisationDataMoveIT extends MongoIntegrationTest {
    @Autowired
    private OrganisationDataMove move;

    @Autowired
    private BjjEireProperties properties;

    /** The first location follows the same currency rule as one an owner adds: two decimal places (#9110). */
    @Test
    @Tag("#9110")
    void shouldRefuseToStartWithAFirstLocationInACurrencyWithoutTwoDecimals() {
        mongoTemplate.remove(new Query(), OrganisationLocation.class);
        BootstrapProperties yen =
                new BootstrapProperties(new BootstrapProperties.Location("", "", "", "", "", "", "", "JPY"), "");

        assertThatThrownBy(() -> new OrganisationDataMove(mongoTemplate, properties, yen).move())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("bjj-platform.bootstrap.location.currency");
        assertThat(mongoTemplate.count(new Query(), OrganisationLocation.class)).isZero();
    }

    @Test
    @Tag("#9130")
    void shouldStampExistingRecordsOnceAndLeaveTheCountsUnchanged() {
        mongoTemplate.remove(new Query(), OrganisationSettings.class);
        mongoTemplate.remove(new Query(), OrganisationLocation.class);

        Competition competition = insertKeptRecords();

        long competitions = mongoTemplate.count(new Query(), Competition.class);
        long signUps = mongoTemplate.count(new Query(), CompetitionRegistration.class);
        long accounts = mongoTemplate.count(new Query(), Account.class);
        long products = mongoTemplate.count(new Query(), Product.class);
        long orders = mongoTemplate.count(new Query(), MerchOrder.class);

        assertThat(move.move()).isTrue();

        assertThat(mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class))
                .isNotNull();
        assertThat(mongoTemplate.count(new Query(), OrganisationLocation.class)).isEqualTo(1);
        assertThat(mongoTemplate.findById(OrganisationIds.BOOTSTRAP_LOCATION, OrganisationLocation.class))
                .isNotNull();
        assertThat(mongoTemplate.find(
                        Query.query(Criteria.where("locationId").is(OrganisationIds.BOOTSTRAP_LOCATION)),
                        Competition.class))
                .hasSize((int) competitions);
        assertThat(mongoTemplate.find(
                        Query.query(Criteria.where("locationId").is(OrganisationIds.BOOTSTRAP_LOCATION)),
                        CompetitionRegistration.class))
                .hasSize((int) signUps);
        assertThat(mongoTemplate.find(
                        Query.query(Criteria.where("locationId").is(OrganisationIds.BOOTSTRAP_LOCATION)),
                        Product.class))
                .hasSize((int) products);
        assertThat(mongoTemplate.find(
                        Query.query(Criteria.where("locationId").is(OrganisationIds.BOOTSTRAP_LOCATION)),
                        MerchOrder.class))
                .hasSize((int) orders);
        assertThat(mongoTemplate.count(new Query(), Competition.class)).isEqualTo(competitions);
        assertThat(mongoTemplate.count(new Query(), CompetitionRegistration.class))
                .isEqualTo(signUps);
        assertThat(mongoTemplate.count(new Query(), Account.class)).isEqualTo(accounts);
        assertThat(mongoTemplate.count(new Query(), Product.class)).isEqualTo(products);
        assertThat(mongoTemplate.count(new Query(), MerchOrder.class)).isEqualTo(orders);

        assertKeptFieldsSurvive(competition);

        Logger logger = (Logger) LoggerFactory.getLogger(OrganisationDataMove.class);
        ListAppender<ILoggingEvent> appended = new ListAppender<>();
        appended.start();
        logger.addAppender(appended);
        try {
            assertThat(move.move()).isFalse();
        } finally {
            logger.detachAppender(appended);
        }
        assertThat(appended.list).anyMatch(event -> event.getFormattedMessage().contains("nothing to move"));
        assertThat(mongoTemplate.count(new Query(), OrganisationLocation.class)).isEqualTo(1);
        assertThat(mongoTemplate.count(new Query(), OrganisationSettings.class)).isEqualTo(1);
    }

    private Competition insertKeptRecords() {
        Competition competition =
                CompetitionTestData.competition("kept", CompetitionStatus.PUBLISHED, LocalDate.parse("2026-06-27"));
        competition.setCurrency("USD");
        competition
                .getDivisions()
                .getFirst()
                .setResult(DivisionResult.builder()
                        .goldRegistrationId("aaaaaaaaaaaaaaaaaaaaaaaa")
                        .recordedAt(FIXED_NOW)
                        .build());
        mongoTemplate.insert(competition);
        mongoTemplate.insert(CompetitionRegistration.builder()
                .competitionId(competition.getId())
                .status(RegistrationStatus.CONFIRMED)
                .displayName("Kept")
                .build());
        mongoTemplate.insert(Account.builder()
                .issuer("https://issuer.example")
                .subject("kept")
                .email("kept@example.test")
                .build());
        mongoTemplate.insert(Product.builder()
                .slug("kept-tee")
                .name("Kept Tee")
                .kind(ProductKind.RASHGUARD)
                .description("Kept.")
                .priceCents(4500)
                .currency("USD")
                .status(ProductStatus.DRAFT)
                .version(0L)
                .build());
        mongoTemplate.insert(MerchOrder.builder()
                .status(OrderStatus.CONFIRMED)
                .email("kept@example.test")
                .build());
        return competition;
    }

    /** The move stamps a location and leaves every other stored field, including a currency, as it was. */
    private void assertKeptFieldsSurvive(Competition competition) {
        Competition kept = mongoTemplate.findById(competition.getId(), Competition.class);
        assertThat(kept).isNotNull();
        assertThat(kept.getCurrency()).isEqualTo("USD");
        assertThat(kept.getName()).isEqualTo("Competition kept");
        assertThat(kept.getEntryFeeCents()).isEqualTo(2500);
        assertThat(kept.getDivisions()).hasSize(1);
        assertThat(kept.getDivisions().getFirst().getResult()).isNotNull();
        assertThat(kept.getDivisions().getFirst().getResult().getGoldRegistrationId())
                .isEqualTo("aaaaaaaaaaaaaaaaaaaaaaaa");
        CompetitionRegistration signUp = mongoTemplate.findOne(
                Query.query(Criteria.where("competitionId").is(competition.getId())), CompetitionRegistration.class);
        assertThat(signUp).isNotNull();
        assertThat(signUp.getDisplayName()).isEqualTo("Kept");
        assertThat(signUp.getLocationId()).isEqualTo(OrganisationIds.BOOTSTRAP_LOCATION);
        Product keptProduct =
                mongoTemplate.findOne(Query.query(Criteria.where("slug").is("kept-tee")), Product.class);
        assertThat(keptProduct).isNotNull();
        assertThat(keptProduct.getCurrency()).isEqualTo("USD");
        assertThat(keptProduct.getPriceCents()).isEqualTo(4500);
        assertThat(keptProduct.getName()).isEqualTo("Kept Tee");
        assertThat(keptProduct.getLocationId()).isEqualTo(OrganisationIds.BOOTSTRAP_LOCATION);
    }
}

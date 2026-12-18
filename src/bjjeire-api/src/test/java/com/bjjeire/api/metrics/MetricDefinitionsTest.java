package com.bjjeire.api.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.GymPayment;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.web.FeatureFlag;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.bson.Document;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * The metric catalogue (spec 010 T088, ADR-0034). A figure and its drill-down list read the same query, so these
 * definitions are the one place a figure's rule lives.
 */
@Tag("#9280")
class MetricDefinitionsTest {
    private static final ZoneId DUBLIN = ZoneId.of("Europe/Dublin");
    private static final LocalDate SUNDAY = LocalDate.parse("2026-05-31");
    private static final MetricWindow HERE_TODAY =
            MetricWindow.of(List.of(new MetricWindow.Slice(DUBLIN, SUNDAY, List.of("here"))));

    @Test
    void shouldGiveEveryMetricAUniqueKeyAVersionAndTheFeatureThatOwnsIt() {
        Set<String> keys = Arrays.stream(Metric.values()).map(Metric::key).collect(Collectors.toSet());

        assertThat(keys).hasSize(Metric.values().length);
        assertThat(Metric.values())
                .allSatisfy(metric -> assertThat(metric.version()).isPositive());
        assertThat(Metric.fromKey("activeMembers")).contains(Metric.ACTIVE_MEMBERS);
        assertThat(Metric.fromKey("takings")).isEmpty();
        assertThat(Metric.CHECK_INS.flag()).isEqualTo(FeatureFlag.ATTENDANCE);
        assertThat(Metric.REVENUE.flag()).isEqualTo(FeatureFlag.BILLING);
        assertThat(Arrays.stream(Metric.values()).filter(Metric::money))
                .containsExactlyInAnyOrder(Metric.REVENUE, Metric.FAILED_PAYMENTS);
    }

    @Test
    void shouldReadEachMetricFromItsOwnRecords() {
        assertThat(MetricDefinitions.source(Metric.ACTIVE_MEMBERS)).isEqualTo(Member.class);
        assertThat(MetricDefinitions.source(Metric.NEW_MEMBERS)).isEqualTo(Member.class);
        assertThat(MetricDefinitions.source(Metric.NEW_TRIALS)).isEqualTo(Membership.class);
        assertThat(MetricDefinitions.source(Metric.SESSIONS)).isEqualTo(ClassSession.class);
        assertThat(MetricDefinitions.source(Metric.CHECK_INS)).isEqualTo(Attendance.class);
        assertThat(MetricDefinitions.source(Metric.REVENUE)).isEqualTo(GymPayment.class);
        assertThat(MetricDefinitions.source(Metric.FAILED_PAYMENTS)).isEqualTo(GymPayment.class);
    }

    @Test
    void shouldCountActiveMembersAtTheirHomeLocation() {
        Document query = query(Metric.ACTIVE_MEMBERS, HERE_TODAY);

        assertThat(query.get("state")).isEqualTo(Member.ACTIVE);
        assertThat(in(query, "homeLocationId")).containsExactly("here");
    }

    @Test
    void shouldStartTheWeekOnMondayAtMidnightWhereTheLocationIs() {
        Document query = query(Metric.NEW_MEMBERS, HERE_TODAY);

        Document createdAt = (Document) query.get("createdAt");
        assertThat(createdAt.get("$gte")).isEqualTo(Instant.parse("2026-05-24T23:00:00Z"));
        assertThat(createdAt.get("$lt")).isEqualTo(Instant.parse("2026-05-31T23:00:00Z"));
        assertThat(((Document) query.get("state")).get("$ne")).isEqualTo(Member.DELETED);
    }

    @Test
    void shouldCountTrialsStartedThisWeekAndCheckInsOnTheDay() {
        Document trials = query(Metric.NEW_TRIALS, HERE_TODAY);
        assertThat(trials.get("state")).isEqualTo(Membership.TRIAL);
        assertThat(((Document) trials.get("startsOn")).get("$gte")).isEqualTo(LocalDate.parse("2026-05-25"));
        assertThat(((Document) trials.get("startsOn")).get("$lte")).isEqualTo(SUNDAY);

        Document checkIns = query(Metric.CHECK_INS, HERE_TODAY);
        assertThat(checkIns.get("sessionDate")).isEqualTo(SUNDAY);
        assertThat(in(checkIns, "locationId")).containsExactly("here");
    }

    @Test
    void shouldLeaveCancelledSessionsOutOfToday() {
        Document query = query(Metric.SESSIONS, HERE_TODAY);

        assertThat(((Document) query.get("state")).get("$ne")).isEqualTo(ClassSession.CANCELLED);
        Document startsAt = (Document) query.get("startsAt");
        assertThat(startsAt.get("$gte")).isEqualTo(Instant.parse("2026-05-30T23:00:00Z"));
        assertThat(startsAt.get("$lt")).isEqualTo(Instant.parse("2026-05-31T23:00:00Z"));
    }

    @Test
    void shouldReadRevenueForTheMonthToDateAndAllOfLastMonth() {
        Document thisMonth = query(Metric.REVENUE, HERE_TODAY);
        assertThat(thisMonth.get("status")).isEqualTo(GymPayment.SUCCEEDED);
        Document at = (Document) thisMonth.get("at");
        assertThat(at.get("$gte")).isEqualTo(Instant.parse("2026-04-30T23:00:00Z"));
        assertThat(at.get("$lt")).isEqualTo(Instant.parse("2026-05-31T23:00:00Z"));

        Document lastMonth = query(Metric.REVENUE, HERE_TODAY.previousMonth());
        Document lastAt = (Document) lastMonth.get("at");
        assertThat(lastAt.get("$gte")).isEqualTo(Instant.parse("2026-03-31T23:00:00Z"));
        assertThat(lastAt.get("$lt")).isEqualTo(Instant.parse("2026-04-30T23:00:00Z"));

        assertThat(query(Metric.FAILED_PAYMENTS, HERE_TODAY).get("status")).isEqualTo(GymPayment.FAILED);
    }

    @Test
    void shouldJoinLocationsInDifferentZonesEachWithItsOwnDay() {
        MetricWindow twoZones = MetricWindow.of(List.of(
                new MetricWindow.Slice(DUBLIN, SUNDAY, List.of("here")),
                new MetricWindow.Slice(ZoneId.of("America/New_York"), LocalDate.parse("2026-05-30"), List.of("ny"))));

        Document query = query(Metric.CHECK_INS, twoZones);

        @SuppressWarnings("unchecked")
        List<Document> either = (List<Document>) query.get("$or");
        assertThat(either).hasSize(2);
        assertThat(either.get(1).get("sessionDate")).isEqualTo(LocalDate.parse("2026-05-30"));
    }

    @Test
    void shouldMatchNothingWhenTheWindowHasNoLocation() {
        assertThat(MetricWindow.of(List.of()).isEmpty()).isTrue();
        assertThat(HERE_TODAY.isEmpty()).isFalse();
        assertThat(HERE_TODAY.locationIds()).containsExactly("here");
    }

    private static Document query(Metric metric, MetricWindow window) {
        return MetricDefinitions.query(metric, window).getQueryObject();
    }

    @SuppressWarnings("unchecked")
    private static List<String> in(Document query, String field) {
        return (List<String>) ((Document) query.get(field)).get("$in");
    }
}

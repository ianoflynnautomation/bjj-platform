package com.bjjeire.api.memberhealth;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.belt.MemberRank;
import com.bjjeire.api.belt.RankReadiness;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.awaitility.Awaitility;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Member insights (spec 010 slice S12). Today is 31 May 2026 in Dublin. The label rules are {@link HealthRulesTest}'s;
 * this class holds the nightly run, who sees the labels, the drafted message, the opt-out and the look-back.
 */
class MemberInsightsIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String THERE = "d5000000000000000000003f";
    private static final String ADMIN = ApiRoutes.MEMBER_INSIGHTS + "/admin";
    private static final LocalDate TODAY = LocalDate.parse("2026-05-31");
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int[] FALLING = {0, 0, 0, 0, 3, 3, 3, 3, 3, 3, 3, 3};
    private static final int[] STEADY_FOUR = {4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4, 4};

    @Autowired
    private MemberHealthSweep sweep;

    private String falling;
    private String thriving;
    private String child;
    private String elsewhere;

    @BeforeEach
    void membersAtTwoLocations() {
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(THERE)
                .name("Cork")
                .timeZone("Europe/Dublin")
                .currency("EUR")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        featureFlags.evict();
        for (String feature : List.of("Gym", "Attendance", "Dashboard", "MemberInsights")) {
            switchOn(feature);
        }
        falling = member("Aoife Byrne", "1990-04-02", HERE, "aoife-athlete");
        thriving = member("Brian Daly", "1988-01-20", HERE, null);
        child = member("Ciara Doyle", TODAY.minusYears(16).toString(), HERE, null);
        elsewhere = member("Dara Walsh", "1992-07-07", THERE, null);
        checkIns(falling, HERE, FALLING);
        checkIns(thriving, HERE, STEADY_FOUR);
        checkIns(child, HERE, FALLING);
        checkIns(elsewhere, THERE, FALLING);
        readyForTheNextStripe(thriving);
    }

    @Test
    @Tag("#9320")
    void shouldLabelEachAdultNightlyWithTheReasonsAndLeaveOutChildren() {
        sweep.sweep();

        JsonNode insights = body(get(ADMIN, OWNER_TOKEN));
        assertThat(insights.path("computedOn").asString()).isEqualTo("2026-05-31");
        assertThat(row(insights, falling).path("label").asString()).isEqualTo("drifting");
        JsonNode reason = row(insights, falling).path("reasons").get(0);
        assertThat(reason.path("code").asString()).isEqualTo("attendanceDown");
        assertThat(reason.path("value").asDouble()).isZero();
        assertThat(reason.path("usual").asDouble()).isEqualTo(2.0);
        assertThat(row(insights, falling).path("name").asString()).isEqualTo("Aoife Byrne");
        assertThat(row(insights, thriving).path("label").asString()).isEqualTo("thriving");
        assertThat(insights.path("members").findValuesAsString("memberId")).doesNotContain(child);
        assertThat(insights.path("counts").path("drifting").asInt()).isEqualTo(2);
        assertThat(insights.path("counts").path("thriving").asInt()).isEqualTo(1);
        assertThat(mongoTemplate.count(memberQuery(child), MemberHealth.class)).isZero();

        // Only one label filter at a time; the run is safe to repeat and keeps one record a member.
        JsonNode drifting = body(get(ADMIN + "?label=drifting", OWNER_TOKEN));
        assertThat(drifting.path("members").findValuesAsString("memberId"))
                .containsExactlyInAnyOrder(falling, elsewhere);
        sweep.sweep();
        assertThat(mongoTemplate.count(memberQuery(falling), MemberHealth.class))
                .isEqualTo(1);
        assertThat(mongoTemplate
                        .findOne(memberQuery(falling), MemberHealth.class)
                        .getHistory())
                .hasSize(1);
    }

    @Test
    @Tag("#9321")
    void shouldDraftAMessageForADriftingMemberAndSendNothingWithoutAPerson() {
        sweep.sweep();

        JsonNode detail = body(get(ADMIN + "/member/" + falling, COACH_TOKEN));
        assertThat(detail.path("label").asString()).isEqualTo("drifting");
        assertThat(detail.path("reasons")).isNotEmpty();
        assertThat(detail.path("history").get(0).path("label").asString()).isEqualTo("drifting");
        assertThat(detail.path("draft").path("source").asString()).isEqualTo("template");
        assertThat(detail.path("draft").path("text").asString()).startsWith("Hi Aoife,");

        // A thriving member has no draft. Nothing was mailed by the run or the reads.
        assertThat(body(get(ADMIN + "/member/" + thriving, COACH_TOKEN))
                                .path("draft")
                                .isMissingNode()
                        || body(get(ADMIN + "/member/" + thriving, COACH_TOKEN))
                                .path("draft")
                                .isNull())
                .isTrue();
        assertThat(mailer.sent()).isEmpty();

        // A child has no health view at all.
        assertThat(get(ADMIN + "/member/" + child, OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9324")
    void shouldLeaveOutAnOptedOutMemberFromTheNextRunAndRestoreThemWhenTheyOptBackIn() {
        String athlete = accountToken("aoife-athlete");
        assertThat(body(get(ApiRoutes.ME_INSIGHTS_OPT_OUT, athlete))
                        .path("optOut")
                        .asBoolean())
                .isFalse();
        sweep.sweep();
        assertThat(row(body(get(ADMIN, OWNER_TOKEN)), falling).path("label").asString())
                .isEqualTo("drifting");

        JsonNode saved = body(put(ApiRoutes.ME_INSIGHTS_OPT_OUT, "{\"optOut\":true}", athlete));
        assertThat(saved.path("optOut").asBoolean()).isTrue();
        assertThat(mongoTemplate.findById(falling, Member.class).isInsightsOptOut())
                .isTrue();

        // From the next run, staff see only that they opted out.
        sweep.sweep();
        JsonNode row = row(body(get(ADMIN, OWNER_TOKEN)), falling);
        assertThat(row.path("optedOut").asBoolean()).isTrue();
        assertThat(row.path("label").isNull() || row.path("label").isMissingNode())
                .isTrue();
        assertThat(row.path("reasons")).isEmpty();
        JsonNode detail = body(get(ADMIN + "/member/" + falling, OWNER_TOKEN));
        assertThat(detail.path("optedOut").asBoolean()).isTrue();
        assertThat(detail.path("history")).isEmpty();
        assertThat(detail.path("draft").isNull() || detail.path("draft").isMissingNode())
                .isTrue();
        MemberHealth stored = mongoTemplate.findOne(memberQuery(falling), MemberHealth.class);
        assertThat(stored.getLabel()).isNull();
        assertThat(stored.getReasons()).isEmpty();
        assertThat(stored.getHistory()).isEmpty();

        body(put(ApiRoutes.ME_INSIGHTS_OPT_OUT, "{\"optOut\":false}", athlete));
        sweep.sweep();
        assertThat(row(body(get(ADMIN, OWNER_TOKEN)), falling).path("label").asString())
                .isEqualTo("drifting");

        // An athlete who is not a member has nothing to opt out of.
        assertThat(get(ApiRoutes.ME_INSIGHTS_OPT_OUT, accountToken("stranger")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        // The body is required.
        assertThat(put(ApiRoutes.ME_INSIGHTS_OPT_OUT, "{}", athlete).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#9323")
    void shouldCountHowManyMembersLabelledDriftingNinetyToOneHundredAndEightyDaysAgoCancelledSince() {
        // Labelled drifting 100 days ago, and cancelled 30 days after.
        String cancelled = labelledDriftingOn("Eoin Kelly", TODAY.minusDays(100));
        membership(cancelled, TODAY.minusDays(70));
        // Labelled drifting 120 days ago, still a member.
        labelledDriftingOn("Fiadh Ryan", TODAY.minusDays(120));
        // Labelled drifting 30 days ago: too recent to judge.
        String recent = labelledDriftingOn("Gearoid Nolan", TODAY.minusDays(30));
        membership(recent, TODAY.minusDays(10));
        // Labelled drifting 150 days ago, cancelled 95 days later: outside the 90 days.
        String late = labelledDriftingOn("Hannah Burke", TODAY.minusDays(150));
        membership(late, TODAY.minusDays(55));
        // Labelled drifting 200 days ago: before the window.
        labelledDriftingOn("Iarla Quinn", TODAY.minusDays(200));
        // Labelled drifting 210 days ago, and no longer labelled from 199 days ago once they cancelled.
        String left = member("Kate Walsh", "1985-03-03", HERE, null);
        mongoTemplate.insert(MemberHealth.builder()
                .id(new ObjectId().toHexString())
                .memberId(left)
                .locationId(HERE)
                .computedOn(TODAY.minusDays(199))
                .history(new ArrayList<>(List.of(
                        new MemberHealth.HistoryEntry(TODAY.minusDays(210), HealthRules.DRIFTING),
                        new MemberHealth.HistoryEntry(TODAY.minusDays(199), HealthRules.UNLABELLED))))
                .build());
        membership(left, TODAY.minusDays(200));
        // Labelled drifting 200 days ago and still drifting when the window opens; cancelled 30 days into it.
        String stillDrifting = driftingFromUntil("Jack Doyle", TODAY.minusDays(200), TODAY.minusDays(60));
        membership(stillDrifting, TODAY.minusDays(150));

        JsonNode lookBack = body(get(ADMIN + "/look-back", OWNER_TOKEN));

        assertThat(lookBack.path("from").asString())
                .isEqualTo(TODAY.minusDays(180).toString());
        assertThat(lookBack.path("to").asString()).isEqualTo(TODAY.minusDays(90).toString());
        assertThat(lookBack.path("labelledDrifting").asInt()).isEqualTo(4);
        assertThat(lookBack.path("cancelled").asInt()).isEqualTo(2);
    }

    @Test
    @Tag("#9320")
    void shouldShowLabelsOnlyToStaffWithMemberInsightsAtTheirLocationsAndNeverToTheMember() {
        sweep.sweep();

        // A coach and a manager see their own location only.
        for (String token : List.of(COACH_TOKEN, MANAGER_TOKEN)) {
            JsonNode insights = body(get(ADMIN, token));
            assertThat(insights.path("members").findValuesAsString("memberId")).doesNotContain(elsewhere);
            assertThat(get(ADMIN + "/member/" + elsewhere, token).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            ResponseEntity<String> there = get(ADMIN + "?locationId=" + THERE, token);
            assertThat(JSON.readTree(there.getBody()).path("reason").asString()).isEqualTo("location");
        }
        assertThat(body(get(ADMIN, OWNER_TOKEN)).path("members").findValuesAsString("memberId"))
                .contains(elsewhere);

        // The front desk and an athlete are refused.
        ResponseEntity<String> desk = get(ADMIN, FRONT_DESK_TOKEN);
        assertThat(desk.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(JSON.readTree(desk.getBody()).path("reason").asString()).isEqualTo("role");
        assertThat(get(ADMIN, accountToken("aoife-athlete")).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // The member's own reads and the member record carry no label.
        String own = get(ApiRoutes.ME_INSIGHTS_OPT_OUT, accountToken("aoife-athlete"))
                .getBody();
        String record = get(ApiRoutes.MEMBER + "/admin/" + falling, OWNER_TOKEN).getBody();
        for (String body : List.of(own, record)) {
            assertThat(body).doesNotContain("drifting").doesNotContain("attendanceDown");
        }

        // Off, the routes are gone.
        switchOff("MemberInsights");
        assertThat(get(ADMIN, OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(ApiRoutes.ME_INSIGHTS_OPT_OUT, accountToken("aoife-athlete"))
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9280")
    void shouldShowMembersDriftingOnTheDashboardToStaffWhoMaySeeMemberInsights() {
        sweep.sweep();

        JsonNode dashboard = body(get(ApiRoutes.DASHBOARD + "/admin", OWNER_TOKEN));
        assertThat(figure(dashboard, "membersDrifting").path("value").asLong()).isEqualTo(2);
        JsonNode list = body(get(ApiRoutes.DASHBOARD + "/admin/figure/membersDrifting", OWNER_TOKEN));
        assertThat(list.path("count").asLong()).isEqualTo(2);
        assertThat(list.path("rows").findValuesAsString("id")).containsExactlyInAnyOrder(falling, elsewhere);

        JsonNode coach = body(get(ApiRoutes.DASHBOARD + "/admin", COACH_TOKEN));
        assertThat(figure(coach, "membersDrifting").path("value").asLong()).isEqualTo(1);

        JsonNode desk = body(get(ApiRoutes.DASHBOARD + "/admin", FRONT_DESK_TOKEN));
        assertThat(desk.path("figures").findValuesAsString("key")).doesNotContain("membersDrifting");
        assertThat(get(ApiRoutes.DASHBOARD + "/admin/figure/membersDrifting", FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);

        switchOff("MemberInsights");
        assertThat(body(get(ApiRoutes.DASHBOARD + "/admin", OWNER_TOKEN))
                        .path("figures")
                        .findValuesAsString("key"))
                .doesNotContain("membersDrifting");
    }

    @Test
    @Tag("#9320")
    void shouldStopLabellingAMemberOnceTheyHoldNoLiveMembership() {
        sweep.sweep();
        assertThat(row(body(get(ADMIN, OWNER_TOKEN)), falling).path("label").asString())
                .isEqualTo("drifting");

        mongoTemplate.updateMulti(
                memberQuery(falling),
                new Update().set("state", Membership.CANCELLED).set("cancelledOn", TODAY),
                Membership.class);

        // Off the list and their own view at once, before the next run.
        assertThat(body(get(ADMIN, OWNER_TOKEN)).path("members").findValuesAsString("memberId"))
                .doesNotContain(falling);
        assertThat(get(ADMIN + "/member/" + falling, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        sweep.sweep();

        MemberHealth health = mongoTemplate.findOne(memberQuery(falling), MemberHealth.class);
        assertThat(health.getLabel()).isNull();
        assertThat(health.getHistory())
                .extracting(MemberHealth.HistoryEntry::label)
                .containsExactly(HealthRules.DRIFTING, HealthRules.UNLABELLED);
        assertThat(get(ADMIN + "/member/" + falling, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(figure(body(get(ApiRoutes.DASHBOARD + "/admin", OWNER_TOKEN)), "membersDrifting")
                        .path("value")
                        .asInt())
                .isEqualTo(1);
        // A second run adds nothing.
        sweep.sweep();
        assertThat(mongoTemplate
                        .findOne(memberQuery(falling), MemberHealth.class)
                        .getHistory())
                .hasSize(2);
    }

    @Test
    @Tag("#9320")
    void shouldLeaveOutLocationsWhereMemberInsightsIsOffAndInactiveMembers() {
        sweep.sweep();
        assertThat(body(get(ADMIN, OWNER_TOKEN)).path("members").findValuesAsString("memberId"))
                .contains(elsewhere);

        // Attendance off in Cork: Member insights reads check-ins, so it no longer applies there.
        putFeature(
                "Attendance",
                "{\"scope\":\"chosenLocations\",\"locationIds\":[\"" + HERE
                        + "\"],\"version\":%d,\"confirmImpact\":true}");

        assertThat(body(get(ADMIN, OWNER_TOKEN)).path("members").findValuesAsString("memberId"))
                .doesNotContain(elsewhere)
                .contains(falling);
        assertThat(get(ADMIN + "?locationId=" + THERE, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(ADMIN + "/member/" + elsewhere, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        // The dashboard figure and the records behind it follow the same locations.
        assertThat(figure(body(get(ApiRoutes.DASHBOARD + "/admin", OWNER_TOKEN)), "membersDrifting")
                        .path("value")
                        .asInt())
                .isEqualTo(1);
        assertThat(body(get(ApiRoutes.DASHBOARD + "/admin/figure/membersDrifting", OWNER_TOKEN))
                        .path("rows")
                        .findValuesAsString("id"))
                .containsExactly(falling);
        sweep.sweep();
        MemberHealth there = mongoTemplate.findOne(memberQuery(elsewhere), MemberHealth.class);
        assertThat(there.getLabel()).isNull();
        assertThat(there.getHistory().getLast().label()).isEqualTo(HealthRules.UNLABELLED);

        // An inactive member has no view either.
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(falling)),
                new Update().set("state", Member.INACTIVE),
                Member.class);
        assertThat(get(ADMIN + "/member/" + falling, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9323")
    void shouldEndEveryLabelWhenMemberInsightsIsSwitchedOffEverywhere() {
        sweep.sweep();
        switchOff("MemberInsights");

        sweep.sweep();

        for (String memberId : List.of(falling, thriving, elsewhere)) {
            MemberHealth health = mongoTemplate.findOne(memberQuery(memberId), MemberHealth.class);
            assertThat(health.getLabel()).isNull();
            assertThat(health.getHistory().getLast())
                    .isEqualTo(new MemberHealth.HistoryEntry(TODAY, HealthRules.UNLABELLED));
        }
    }

    @Test
    @Tag("#9322")
    void shouldLeaveOutAMemberWithNoDateOfBirthWhomSomeoneElsePaysFor() {
        // A parent joins online and pays; their teenager has their own email and no date of birth.
        String parent = member("Orla Fitzgerald", "1980-02-02", HERE, null);
        String teenager = member("Rory Fitzgerald", null, HERE, null);
        String paysForThemselves = member("Sean Murphy", null, HERE, null);
        String payerId = payer(parent, List.of(parent, teenager));
        String ownPayerId = payer(paysForThemselves, List.of(paysForThemselves));
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("_id").in(parent, teenager)),
                new Update().set("payerId", payerId),
                Member.class);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(paysForThemselves)),
                new Update().set("payerId", ownPayerId),
                Member.class);
        checkIns(teenager, HERE, FALLING);
        checkIns(paysForThemselves, HERE, FALLING);

        sweep.sweep();

        assertThat(mongoTemplate.count(memberQuery(teenager), MemberHealth.class))
                .isZero();
        assertThat(mongoTemplate
                        .findOne(memberQuery(paysForThemselves), MemberHealth.class)
                        .getLabel())
                .isEqualTo(HealthRules.DRIFTING);
    }

    @Test
    @Tag("#9323")
    void shouldKeepAMembersHistoryWhenTheyMoveToALocationWithMemberInsights() {
        // Worked out at a location now out of scope, then the member moved here.
        mongoTemplate.insert(MemberHealth.builder()
                .id(new ObjectId().toHexString())
                .memberId(falling)
                .locationId(new ObjectId().toHexString())
                .computedOn(TODAY.minusDays(100))
                .history(new ArrayList<>(List.of(
                        new MemberHealth.HistoryEntry(TODAY.minusDays(120), HealthRules.DRIFTING),
                        new MemberHealth.HistoryEntry(TODAY.minusDays(100), HealthRules.STEADY))))
                .build());

        sweep.sweep();

        assertThat(mongoTemplate
                        .findOne(memberQuery(falling), MemberHealth.class)
                        .getHistory())
                .extracting(MemberHealth.HistoryEntry::label)
                .containsExactly(HealthRules.DRIFTING, HealthRules.STEADY, HealthRules.DRIFTING);
        assertThat(body(get(ADMIN + "/look-back", OWNER_TOKEN))
                        .path("labelledDrifting")
                        .asInt())
                .isEqualTo(1);
    }

    @Test
    // Erasure leaves no health record (living spec, User Story 13 "Who is left out").
    @Tag("#9320")
    void shouldRemoveAMembersHealthWhenTheyAreErased() {
        sweep.sweep();
        assertThat(mongoTemplate.count(memberQuery(falling), MemberHealth.class))
                .isEqualTo(1);

        assertThat(post(ApiRoutes.MEMBER + "/admin/" + falling + "/erase", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(mongoTemplate.count(memberQuery(falling), MemberHealth.class))
                        .isZero());
        // The next run does not bring it back.
        sweep.sweep();
        assertThat(mongoTemplate.count(memberQuery(falling), MemberHealth.class))
                .isZero();
    }

    // --- seed ---

    private String member(String name, String dateOfBirth, String locationId, String athleteId) {
        String id = new ObjectId().toHexString();
        mongoTemplate.insert(Member.builder()
                .id(id)
                .name(name)
                .email(id + "@example.test")
                .dateOfBirth(dateOfBirth)
                .athleteId(athleteId)
                .homeLocationId(locationId)
                .state(Member.ACTIVE)
                .createdAt(Instant.parse("2025-01-01T10:00:00Z"))
                .build());
        mongoTemplate.insert(Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(id)
                .planId(new ObjectId().toHexString())
                .soldAtLocationId(locationId)
                .startsOn(LocalDate.parse("2025-01-01"))
                .state(Membership.ACTIVE)
                .billingMode(Membership.MANUAL)
                .build());
        return id;
    }

    /** {@code perWeek[i]} check-ins in week i back from today, each on a different day of that week. */
    private void checkIns(String memberId, String locationId, int[] perWeek) {
        List<Attendance> rows = new ArrayList<>();
        for (int week = 0; week < perWeek.length; week++) {
            for (int n = 0; n < perWeek[week]; n++) {
                LocalDate day = TODAY.minusDays(7L * week + n);
                rows.add(Attendance.builder()
                        .id(new ObjectId().toHexString())
                        .memberId(memberId)
                        .sessionId(new ObjectId().toHexString())
                        .locationId(locationId)
                        .sessionDate(day)
                        .at(day.atTime(19, 0).toInstant(ZoneOffset.UTC))
                        .method(Attendance.FRONT_DESK)
                        .opId(new ObjectId().toHexString())
                        .build());
            }
        }
        mongoTemplate.insertAll(rows);
    }

    private void readyForTheNextStripe(String memberId) {
        mongoTemplate.insert(MemberRank.builder()
                .id(new ObjectId().toHexString())
                .memberId(memberId)
                .beltSystemId(new ObjectId().toHexString())
                .rank("white")
                .stripes(2)
                .since(TODAY.minusWeeks(10))
                .readiness(new RankReadiness(true, new ArrayList<>(), new ArrayList<>(), FIXED_NOW))
                .build());
    }

    /** A member whose kept history says they were labelled drifting on {@code on}, and steady before. */
    private String labelledDriftingOn(String name, LocalDate on) {
        String memberId = member(name, "1985-03-03", HERE, null);
        mongoTemplate.insert(MemberHealth.builder()
                .id(new ObjectId().toHexString())
                .memberId(memberId)
                .locationId(HERE)
                .label(HealthRules.STEADY)
                .computedOn(TODAY)
                .history(new ArrayList<>(List.of(
                        new MemberHealth.HistoryEntry(on.minusDays(20), HealthRules.STEADY),
                        new MemberHealth.HistoryEntry(on, HealthRules.DRIFTING),
                        new MemberHealth.HistoryEntry(on.plusDays(14), HealthRules.STEADY))))
                .build());
        return memberId;
    }

    /** A member labelled drifting on {@code from}, steady before, and steady again on {@code until}. */
    private String driftingFromUntil(String name, LocalDate from, LocalDate until) {
        String memberId = member(name, "1985-03-03", HERE, null);
        mongoTemplate.insert(MemberHealth.builder()
                .id(new ObjectId().toHexString())
                .memberId(memberId)
                .locationId(HERE)
                .label(HealthRules.STEADY)
                .computedOn(TODAY)
                .history(new ArrayList<>(List.of(
                        new MemberHealth.HistoryEntry(from, HealthRules.DRIFTING),
                        new MemberHealth.HistoryEntry(until, HealthRules.STEADY))))
                .build());
        return memberId;
    }

    private String payer(String memberId, List<String> memberIds) {
        String id = new ObjectId().toHexString();
        mongoTemplate.insert(Payer.builder()
                .id(id)
                .memberId(memberId)
                .name("Payer " + id)
                .email(id + "@payer.example.test")
                .memberIds(new ArrayList<>(memberIds))
                .build());
        return id;
    }

    private void membership(String memberId, LocalDate cancelledOn) {
        mongoTemplate.insert(Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(memberId)
                .planId(new ObjectId().toHexString())
                .soldAtLocationId(HERE)
                .startsOn(LocalDate.parse("2025-01-01"))
                .state(Membership.CANCELLED)
                .cancelledOn(cancelledOn)
                .billingMode(Membership.MANUAL)
                .build());
    }

    private static Query memberQuery(String memberId) {
        return Query.query(Criteria.where("memberId").is(memberId));
    }

    // --- switches ---

    private void switchOn(String feature) {
        putFeature(feature, "{\"scope\":\"allLocations\",\"version\":%d}");
    }

    private void switchOff(String feature) {
        putFeature(feature, "{\"scope\":\"off\",\"version\":%d,\"confirmImpact\":true}");
    }

    private void putFeature(String feature, String bodyTemplate) {
        long version = 0;
        for (JsonNode row : body(get(ApiRoutes.FEATURE_ADMIN, OWNER_TOKEN))) {
            if (feature.equals(row.path("feature").asString())
                    || feature.equals(row.path("follows").asString())) {
                version = row.path("version").asLong(0);
            }
        }
        ResponseEntity<String> saved = exchange(
                HttpMethod.PUT, ApiRoutes.FEATURE_ADMIN + "/" + feature, bodyTemplate.formatted(version), OWNER_TOKEN);
        assertThat(saved.getStatusCode()).as(feature + " " + saved.getBody()).isEqualTo(HttpStatus.OK);
        featureFlags.evict();
    }

    // --- reading ---

    private static JsonNode row(JsonNode insights, String memberId) {
        for (JsonNode row : insights.path("members")) {
            if (memberId.equals(row.path("memberId").asString())) {
                return row;
            }
        }
        throw new AssertionError("No member " + memberId + " in " + insights);
    }

    private static JsonNode figure(JsonNode dashboard, String key) {
        for (JsonNode figure : dashboard.path("figures")) {
            if (key.equals(figure.path("key").asString())) {
                return figure;
            }
        }
        throw new AssertionError("No figure " + key + " in " + dashboard);
    }

    private static JsonNode body(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).as(response.getBody()).isEqualTo(HttpStatus.OK);
        return JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(HttpMethod.GET, path, null, token);
    }

    private ResponseEntity<String> put(String path, String json, String token) {
        return exchange(HttpMethod.PUT, path, json, token);
    }

    private ResponseEntity<String> post(String path, String token) {
        return exchange(HttpMethod.POST, path, null, token);
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String json, String token) {
        return restTemplate.exchange(path, method, jsonEntity(json, token), String.class);
    }
}

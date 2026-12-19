package com.bjjeire.api.report;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.billing.Invoice;
import com.bjjeire.api.billing.InvoiceLine;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailAttachment;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reports, their lists, export and schedules (spec 010 slice S10). The period is April 2026 at two locations: Dublin
 * (the manager's, coach's and front desk's) and Cork. Every figure below is counted by hand from the seed.
 */
class ReportIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String THERE = "d5000000000000000000001f";
    private static final String REPORT = ApiRoutes.REPORT + "/admin";
    private static final String APRIL = "from=2026-04-01&to=2026-04-30";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private ReportScheduleSweep scheduleSweep;

    @Autowired
    private com.bjjeire.api.membership.CancelledOnBackfill cancelledOnBackfill;

    private final Map<String, String> members = new HashMap<>();
    private final Map<String, String> memberships = new HashMap<>();
    private String monthly;
    private String kids;

    @BeforeEach
    void aprilAtTwoLocations() {
        mongoTemplate.remove(new org.springframework.data.mongodb.core.query.Query(), ReportSchedule.class);
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(THERE)
                .name("Cork")
                .timeZone("Europe/Dublin")
                .currency("EUR")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        featureFlags.evict();
        for (String feature : List.of("Reporting", "Gym", "Attendance", "Billing")) {
            switchOn(feature);
        }
        monthly = plan("Monthly");
        kids = plan("Fíor-Óg Kids");

        member("aoife", HERE, Member.ACTIVE, "2026-03-10T09:00:00Z");
        member("brian", HERE, Member.ACTIVE, "2026-04-05T09:00:00Z");
        member("ciara", HERE, Member.INACTIVE, "2026-04-20T09:00:00Z");
        member("donal", HERE, Member.DELETED, "2026-04-22T09:00:00Z");
        member("eimear", THERE, Member.ACTIVE, "2026-04-25T09:00:00Z");
        member("fiona", HERE, Member.ACTIVE, "2026-03-25T09:00:00Z");

        membership("m1", "aoife", monthly, HERE, "2026-03-10", Membership.ACTIVE, null, null);
        membership("m2", "brian", monthly, HERE, "2026-02-01", Membership.CANCELLED, null, "2026-04-15");
        membership("m3", "ciara", kids, HERE, "2026-01-01", Membership.CANCELLING, "2026-05-28", "2026-04-28");
        membership("m4", "eimear", kids, THERE, "2025-12-01", Membership.ENDED, "2026-04-10", null);
        membership("m5", "fiona", monthly, HERE, "2026-03-25", Membership.TRIAL, "2026-04-08", null);
        membership("m6", "fiona", monthly, HERE, "2026-03-01", Membership.CANCELLED, "2026-03-05", null);

        String inv1 = invoice(
                HERE,
                List.of(
                        line(InvoiceLine.MEMBERSHIP, memberships.get("m1"), "Monthly", 5000),
                        line(InvoiceLine.SIGN_UP_FEE, memberships.get("m1"), "Sign-up fee", 2000)),
                "run|1");
        payment("aoife", HERE, 7000, Payment.CARD, Payment.SUCCEEDED, "2026-04-03T10:00:00Z", inv1, null);
        payment("brian", HERE, 3000, Payment.CASH, Payment.SUCCEEDED, "2026-04-10T10:00:00Z", null, "m2");
        String inv2 = invoice(HERE, List.of(line(InvoiceLine.SALE, null, "2 × Rashguard", 2500)), "sale|1");
        payment("aoife", HERE, 2500, Payment.TERMINAL, Payment.SUCCEEDED, "2026-04-20T10:00:00Z", inv2, null);
        payment("brian", HERE, 4000, Payment.CARD, Payment.FAILED, "2026-04-12T10:00:00Z", inv1, null);
        String inv3 = invoice(THERE, List.of(line(InvoiceLine.MEMBERSHIP, memberships.get("m4"), "Kids", 4000)), "r");
        payment("eimear", THERE, 4000, Payment.CARD, Payment.SUCCEEDED, "2026-04-08T10:00:00Z", inv3, null);
        payment("aoife", HERE, 9000, Payment.CASH, Payment.SUCCEEDED, "2026-05-02T10:00:00Z", null, "m1");

        attend("aoife", HERE, "2026-04-02");
        attend("brian", HERE, "2026-04-09");
        attend("aoife", HERE, "2026-04-30");
        attend("eimear", THERE, "2026-04-03");
        attend("eimear", THERE, "2026-05-01");
    }

    @Test
    @Tag("#9290")
    void shouldShowRevenueByPlanLocationItemAndMethodForThePeriod() {
        assertThat(revenue(body(get(REPORT + "/revenue?" + APRIL + "&dimension=location", OWNER_TOKEN))))
                .containsExactlyInAnyOrderEntriesOf(Map.of(HERE, 12500L, THERE, 4000L, "", 16500L));
        assertThat(revenue(body(get(REPORT + "/revenue?" + APRIL + "&dimension=method", OWNER_TOKEN))))
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("card", 11000L, "cash", 3000L, "terminal", 2500L, "", 16500L));
        JsonNode byPlan = body(get(REPORT + "/revenue?" + APRIL + "&dimension=plan", OWNER_TOKEN));
        assertThat(revenue(byPlan))
                .containsExactlyInAnyOrderEntriesOf(Map.of(monthly, 8000L, kids, 4000L, "none", 4500L, "", 16500L));
        assertThat(row(byPlan, "revenue", kids).path("label").asString()).isEqualTo("Fíor-Óg Kids");
        assertThat(revenue(body(get(REPORT + "/revenue?" + APRIL + "&dimension=item", OWNER_TOKEN))))
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("membership", 12000L, "signUpFee", 2000L, "Rashguard", 2500L, "", 16500L));
        JsonNode byDefault = body(get(REPORT + "/revenue?" + APRIL, OWNER_TOKEN));
        assertThat(byDefault.path("dimension").asString()).isEqualTo("location");
        assertThat(row(byDefault, "revenue", "").path("currency").asString()).isEqualTo("EUR");
        assertThat(row(byDefault, "revenue", "").path("version").asInt()).isPositive();
    }

    @Test
    @Tag("#9290")
    void shouldShowRetentionAndAttendanceForThePeriodAndLocations() {
        JsonNode retention = body(get(REPORT + "/retention?" + APRIL, OWNER_TOKEN));
        assertThat(value(retention, "joins")).isEqualTo(3);
        assertThat(value(retention, "cancellations")).isEqualTo(2);
        assertThat(value(retention, "activeAtStart")).isEqualTo(4);
        JsonNode churn = row(retention, "churnRate", "");
        assertThat(churn.path("value").asLong()).isEqualTo(5000);
        assertThat(churn.path("count").asLong()).isEqualTo(2);
        assertThat(churn.path("base").asLong()).isEqualTo(4);
        JsonNode stay = row(retention, "averageMembershipDays", "");
        assertThat(stay.path("value").asLong()).isEqualTo(101);
        assertThat(stay.path("count").asLong()).isEqualTo(2);

        JsonNode spring = body(get(REPORT + "/retention?from=2026-03-01&to=2026-04-30", OWNER_TOKEN));
        JsonNode march = row(spring, "retentionByJoinMonth", "2026-03");
        assertThat(march.path("count").asLong()).isEqualTo(2);
        assertThat(march.path("value").asLong()).isEqualTo(2);
        JsonNode april = row(spring, "retentionByJoinMonth", "2026-04");
        assertThat(april.path("count").asLong()).isEqualTo(3);
        assertThat(april.path("value").asLong()).isEqualTo(2);

        JsonNode dublin = body(get(REPORT + "/retention?" + APRIL + "&locationId=" + HERE, OWNER_TOKEN));
        assertThat(dublin.path("locationIds")).hasSize(1);
        assertThat(value(dublin, "joins")).isEqualTo(2);
        assertThat(row(dublin, "churnRate", "").path("value").asLong()).isEqualTo(6666);
        assertThat(row(dublin, "averageMembershipDays", "").path("value").asLong())
                .isEqualTo(73);

        JsonNode attendance = body(get(REPORT + "/attendance?" + APRIL, OWNER_TOKEN));
        assertThat(row(attendance, "checkIns", "").path("value").asLong()).isEqualTo(4);
        assertThat(row(attendance, "checkIns", HERE).path("value").asLong()).isEqualTo(3);
        assertThat(row(attendance, "checkIns", THERE).path("value").asLong()).isEqualTo(1);
    }

    @Test
    @Tag("#9290")
    void shouldLeadEveryReportRowToTheRecordsBehindItWithMatchingCounts() {
        List<String> reports = List.of(
                "revenue?" + APRIL + "&dimension=plan",
                "revenue?" + APRIL + "&dimension=item",
                "revenue?" + APRIL + "&dimension=method",
                "retention?from=2026-03-01&to=2026-04-30",
                "attendance?" + APRIL);
        int checked = 0;
        for (String report : reports) {
            JsonNode body = body(get(REPORT + "/" + report, OWNER_TOKEN));
            for (JsonNode row : body.path("rows")) {
                UriComponentsBuilder drill = UriComponentsBuilder.fromPath(REPORT + "/drilldown")
                        .queryParam("metric", row.path("metric").asString())
                        .queryParam("from", body.path("from").asString())
                        .queryParam("to", body.path("to").asString());
                if (row.hasNonNull("dimension")) {
                    drill.queryParam("dimension", row.path("dimension").asString());
                }
                if (row.hasNonNull("key")) {
                    drill.queryParam("key", row.path("key").asString());
                }
                if (row.hasNonNull("currency")) {
                    drill.queryParam("currency", row.path("currency").asString());
                }
                JsonNode list = body(get(drill.encode().build().toUriString(), OWNER_TOKEN));
                String what = report + " " + row;
                assertThat(list.path("version").asInt())
                        .as(what)
                        .isEqualTo(row.path("version").asInt());
                assertThat(list.path("count").asLong())
                        .as(what)
                        .isEqualTo(row.path("count").asLong());
                assertThat(list.path("rows")).as(what).hasSize(row.path("count").asInt());
                if ("revenue".equals(row.path("metric").asString())) {
                    assertThat(list.path("total").asLong())
                            .as(what)
                            .isEqualTo(row.path("value").asLong());
                }
                checked++;
            }
        }
        assertThat(checked).isGreaterThan(15);
        JsonNode cancellations = body(get(REPORT + "/drilldown?metric=churnRate&" + APRIL, OWNER_TOKEN));
        assertThat(cancellations.path("rows").findValuesAsString("label")).containsExactlyInAnyOrder("brian", "ciara");
        assertThat(get(REPORT + "/drilldown?metric=takings&" + APRIL, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(REPORT + "/takings?" + APRIL, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(REPORT + "/retention?from=2026-04-30&to=2026-04-01", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(get(REPORT + "/retention?from=2025-01-01&to=2026-04-01", OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#9293")
    void shouldGiveCoachesAndFrontDeskNoReportsAndManagersOnlyTheirLocations() {
        for (String token : List.of(COACH_TOKEN, FRONT_DESK_TOKEN)) {
            for (String path : List.of(
                    "/revenue?" + APRIL,
                    "/retention?" + APRIL,
                    "/revenue/export?" + APRIL,
                    "/drilldown?metric=revenue&" + APRIL,
                    "/schedule")) {
                ResponseEntity<String> refused = get(REPORT + path, token);
                assertThat(refused.getStatusCode()).as(path).isEqualTo(HttpStatus.FORBIDDEN);
                assertThat(JSON.readTree(refused.getBody()).path("reason").asString())
                        .as(path)
                        .isEqualTo("role");
                assertThat(refused.getBody()).as(path).doesNotContain("12500").doesNotContain("Monthly");
            }
        }

        JsonNode manager = body(get(REPORT + "/revenue?" + APRIL, MANAGER_TOKEN));
        assertThat(manager.path("locationIds")).hasSize(1);
        assertThat(revenue(manager)).containsExactlyInAnyOrderEntriesOf(Map.of(HERE, 12500L, "", 12500L));
        assertThat(value(body(get(REPORT + "/retention?" + APRIL, MANAGER_TOKEN)), "joins"))
                .isEqualTo(2);
        ResponseEntity<String> elsewhere = get(REPORT + "/revenue?" + APRIL + "&locationId=" + THERE, MANAGER_TOKEN);
        assertThat(elsewhere.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(JSON.readTree(elsewhere.getBody()).path("reason").asString()).isEqualTo("location");
        assertThat(get(REPORT + "/drilldown?metric=joins&" + APRIL + "&locationId=" + THERE, MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get(REPORT + "/revenue?" + APRIL + "&locationId=" + new ObjectId().toHexString(), MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        switchOff("Billing");
        assertThat(get(REPORT + "/revenue?" + APRIL, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        switchOff("Reporting");
        assertThat(get(REPORT + "/retention?" + APRIL, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @Tag("#9291")
    void shouldExportTheReportAsUtf8CsvHoldingOnlyTheCallersScope() {
        ResponseEntity<byte[]> owner = getBytes(REPORT + "/revenue/export?" + APRIL + "&dimension=plan", OWNER_TOKEN);
        assertThat(owner.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(owner.getHeaders().getContentType().toString()).startsWith("text/csv");
        assertThat(owner.getHeaders().getContentDisposition().getFilename())
                .isEqualTo("revenue-2026-04-01-2026-04-30.csv");
        byte[] bytes = owner.getBody();
        assertThat(bytes).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        String csv = new String(bytes, StandardCharsets.UTF_8);
        assertThat(csv).contains("Fíor-Óg Kids").contains("16500");
        assertThat(csv.lines())
                .hasSize(1
                        + body(get(REPORT + "/revenue?" + APRIL + "&dimension=plan", OWNER_TOKEN))
                                .path("rows")
                                .size());

        String manager = new String(
                getBytes(REPORT + "/revenue/export?" + APRIL + "&dimension=location", MANAGER_TOKEN)
                        .getBody(),
                StandardCharsets.UTF_8);
        assertThat(manager).contains(HERE).doesNotContain(THERE).doesNotContain("16500");
    }

    @Test
    @Tag("#9291")
    void shouldMailASchedulePerRecipientScopeOncePerPeriod() {
        // FIXED_NOW is Sunday 31 May; the last full week is Monday 18 to Sunday 24 May.
        payment("aoife", HERE, 1100, Payment.CASH, Payment.SUCCEEDED, "2026-05-19T10:00:00Z", null, "m1");
        payment("eimear", THERE, 2200, Payment.CASH, Payment.SUCCEEDED, "2026-05-20T10:00:00Z", null, "m4");
        String body = """
                {"name":"Weekly takings","report":"revenue","dimension":"location","locationIds":[],
                 "recipientStaffIds":["%s","%s","%s"],"cadence":"weekly","day":7}""".formatted(OWNER_LOGIN_ID, MANAGER_LOGIN_ID, COACH_LOGIN_ID);
        ResponseEntity<String> saved = exchange(HttpMethod.POST, REPORT + "/schedule", body, OWNER_TOKEN);
        assertThat(saved.getStatusCode()).as(saved.getBody()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(get(REPORT + "/schedule", OWNER_TOKEN))).hasSize(1);

        scheduleSweep.sweep();

        List<MailMessage> sent = mailer.awaitSent(2);
        assertThat(sent)
                .extracting(MailMessage::to)
                .containsExactlyInAnyOrder("owner@example.test", "manager@example.test");
        MailAttachment ownerCsv = attachment(sent, "owner@example.test");
        assertThat(ownerCsv.filename()).isEqualTo("revenue-2026-05-18-2026-05-24.csv");
        assertThat(new String(ownerCsv.content(), StandardCharsets.UTF_8))
                .contains(THERE)
                .contains("3300");
        String managerCsv = new String(attachment(sent, "manager@example.test").content(), StandardCharsets.UTF_8);
        assertThat(managerCsv).contains(HERE).contains("1100").doesNotContain(THERE);

        scheduleSweep.sweep();
        assertThat(mailer.sent()).hasSize(2);
        assertThat(mongoTemplate.findAll(ReportSchedule.class).getFirst().getLastSentPeriod())
                .isEqualTo("2026-05-18");

        // A manager may not name another location, nor a recipient who is not staff.
        String elsewhere = body.replace("\"locationIds\":[]", "\"locationIds\":[\"" + THERE + "\"]");
        assertThat(exchange(HttpMethod.POST, REPORT + "/schedule", elsewhere, MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        String stranger = body.replace(COACH_LOGIN_ID, new ObjectId().toHexString());
        assertThat(exchange(HttpMethod.POST, REPORT + "/schedule", stranger, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        String id =
                body(get(REPORT + "/schedule", OWNER_TOKEN)).get(0).path("id").asString();
        assertThat(exchange(HttpMethod.DELETE, REPORT + "/schedule/" + id, null, MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(exchange(HttpMethod.DELETE, REPORT + "/schedule/" + id, null, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(body(get(REPORT + "/schedule", OWNER_TOKEN))).isEmpty();
    }

    @Test
    @Tag("#9290")
    void shouldCountAMembershipCancelledThroughTheApiButNotACancelledTrial() {
        String version = "{\"version\":0}";
        membership("m7", "fiona", monthly, HERE, "2026-05-28", Membership.TRIAL, "2026-06-10", null);
        String paying = memberships.get("m1");
        String trial = memberships.get("m7");
        for (String id : List.of(paying, trial)) {
            ResponseEntity<String> cancelled =
                    exchange(HttpMethod.POST, ApiRoutes.MEMBERSHIP + "/admin/" + id + "/cancel", version, OWNER_TOKEN);
            assertThat(cancelled.getStatusCode()).as(cancelled.getBody()).isEqualTo(HttpStatus.OK);
        }

        assertThat(mongoTemplate.findById(paying, Membership.class).getCancelledOn())
                .isEqualTo(LocalDate.parse("2026-05-31"));
        assertThat(mongoTemplate.findById(trial, Membership.class).getCancelledOn())
                .isNull();
        assertThat(value(body(get(REPORT + "/retention?from=2026-05-01&to=2026-05-31", OWNER_TOKEN)), "cancellations"))
                .isEqualTo(1);
    }

    // --- data ---

    @Test
    @Tag("#9290")
    void shouldDateCancellationsMadeBeforeTheCancelDateWasStored() {
        // Cancelled before slice S10 stored the day: no cancelledOn. m8 was cancelled straight away on 20 April (the
        // audit log says so), m9 gave 30 days' notice ending 20 May, and m10 left no trace at all.
        String notice = new ObjectId().toHexString();
        mongoTemplate.insert(MembershipPlan.builder()
                .id(notice)
                .name("Notice")
                .kind(MembershipPlan.RECURRING)
                .locationIds(List.of(HERE))
                .cancellation(new com.bjjeire.api.membership.PlanCancellation(30))
                .anyOpenHours(true)
                .active(true)
                .build());
        membership("m8", "aoife", monthly, HERE, "2026-02-01", Membership.CANCELLED, null, null);
        membership("m9", "brian", notice, HERE, "2026-02-01", Membership.CANCELLING, "2026-05-20", null);
        membership("m10", "fiona", monthly, HERE, "2026-01-01", Membership.CANCELLED, null, null);
        // A trial cancelled on day 5 of 14, before S10: not a cancellation, so it stays undated despite its audit
        // entry.
        String trialPlan = new ObjectId().toHexString();
        mongoTemplate.insert(MembershipPlan.builder()
                .id(trialPlan)
                .name("Trial")
                .kind(MembershipPlan.RECURRING)
                .locationIds(List.of(HERE))
                .trialDays(14)
                .anyOpenHours(true)
                .active(true)
                .build());
        membership("m11", "brian", trialPlan, HERE, "2026-04-01", Membership.CANCELLED, "2026-04-05", null);
        mongoTemplate.insert(com.bjjeire.api.audit.AuditLogEntry.builder()
                .id(new ObjectId().toHexString())
                .action(com.bjjeire.api.audit.AuditAction.Update)
                .entityType(Membership.ENTITY_NAME)
                .entityId(memberships.get("m11"))
                .timestampUtc(Instant.parse("2026-04-05T10:00:00Z"))
                .build());
        mongoTemplate.insert(com.bjjeire.api.audit.AuditLogEntry.builder()
                .id(new ObjectId().toHexString())
                .action(com.bjjeire.api.audit.AuditAction.Update)
                .entityType(Membership.ENTITY_NAME)
                .entityId(memberships.get("m8"))
                .timestampUtc(Instant.parse("2026-04-20T10:00:00Z"))
                .build());

        cancelledOnBackfill.backfill();
        cancelledOnBackfill.backfill();

        assertThat(cancelledOn("m8")).isEqualTo(LocalDate.parse("2026-04-20"));
        assertThat(cancelledOn("m9")).isEqualTo(LocalDate.parse("2026-04-20"));
        assertThat(cancelledOn("m10")).isNull();
        assertThat(cancelledOn("m11")).isNull();
        assertThat(cancelledOn("m2")).isEqualTo(LocalDate.parse("2026-04-15"));
        JsonNode retention = body(get(REPORT + "/retention?" + APRIL, OWNER_TOKEN));
        assertThat(value(retention, "cancellations")).isEqualTo(4);
        // m8 and m9 were live on 1 April; m10, with no day, is not counted as live in any later period.
        assertThat(value(retention, "activeAtStart")).isEqualTo(6);
    }

    @Test
    @Tag("#9291")
    void shouldStillSendTheOtherSchedulesWhenOneFails() {
        // A payment stored with no currency makes the revenue report fail to build; the sweep logs it, keeps that
        // period claimed, and still sends the attendance schedule due the same day.
        mongoTemplate.insert(Payment.builder()
                .id(new ObjectId().toHexString())
                .memberId(members.get("aoife"))
                .membershipId(memberships.get("m1"))
                .locationId(HERE)
                .processor(Payment.PROCESSOR_NONE)
                .method(Payment.CASH)
                .amount(1000)
                .status(Payment.SUCCEEDED)
                .at(Instant.parse("2026-05-19T10:00:00Z"))
                .build());
        for (String report : List.of("revenue", "attendance")) {
            String body = """
                    {"name":"Weekly %s","report":"%s","locationIds":[],
                     "recipientStaffIds":["%s"],"cadence":"weekly","day":7}""".formatted(report, report, OWNER_LOGIN_ID);
            assertThat(exchange(HttpMethod.POST, REPORT + "/schedule", body, OWNER_TOKEN)
                            .getStatusCode())
                    .isEqualTo(HttpStatus.CREATED);
        }

        scheduleSweep.sweep();

        assertThat(mailer.awaitSent(1))
                .extracting(MailMessage::subject)
                .singleElement()
                .satisfies(subject -> assertThat(subject).contains("Weekly attendance"));
        assertThat(mongoTemplate.findAll(ReportSchedule.class))
                .extracting(ReportSchedule::getLastSentPeriod)
                .containsOnly("2026-05-18");
    }

    @Test
    @Tag("#9290")
    void shouldCountRevenueWithNoPaymentMethodAsOther() {
        payment("aoife", HERE, 1500, null, Payment.SUCCEEDED, "2026-04-21T10:00:00Z", null, "m1");

        JsonNode byMethod = body(get(REPORT + "/revenue?" + APRIL + "&dimension=method", OWNER_TOKEN));

        assertThat(revenue(byMethod)).containsEntry("other", 1500L);
    }

    @Test
    @Tag("#9290")
    void shouldCountAHandPaymentWithNoMembershipAsThePlanNone() {
        payment("aoife", HERE, 2000, "cash", Payment.SUCCEEDED, "2026-04-22T10:00:00Z", null, null);

        JsonNode byPlan = body(get(REPORT + "/revenue?" + APRIL + "&dimension=plan", OWNER_TOKEN));

        assertThat(revenue(byPlan)).containsEntry("none", 6500L).containsEntry("", 18500L);
    }

    @Test
    @Tag("#9293")
    void shouldLetAManagerScheduleAReportOnlyToThemselves() {
        String toOthers = """
                {"name":"Weekly","report":"attendance","locationIds":[],
                 "recipientStaffIds":["%s","%s"],"cadence":"weekly","day":1}""".formatted(MANAGER_LOGIN_ID, OWNER_LOGIN_ID);
        ResponseEntity<String> refused = exchange(HttpMethod.POST, REPORT + "/schedule", toOthers, MANAGER_TOKEN);
        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(refused.getBody()).contains("\"reason\":\"role\"");

        String toSelf = toOthers.replace(",\"" + OWNER_LOGIN_ID + "\"", "");
        assertThat(exchange(HttpMethod.POST, REPORT + "/schedule", toSelf, MANAGER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
    }

    private LocalDate cancelledOn(String key) {
        return mongoTemplate.findById(memberships.get(key), Membership.class).getCancelledOn();
    }

    private String plan(String name) {
        String id = new ObjectId().toHexString();
        mongoTemplate.insert(MembershipPlan.builder()
                .id(id)
                .name(name)
                .kind(MembershipPlan.RECURRING)
                .locationIds(List.of(HERE, THERE))
                .anyOpenHours(true)
                .active(true)
                .build());
        return id;
    }

    private void member(String name, String locationId, String state, String createdAt) {
        String id = new ObjectId().toHexString();
        members.put(name, id);
        mongoTemplate.insert(Member.builder()
                .id(id)
                .name(name)
                .homeLocationId(locationId)
                .state(state)
                .createdAt(Instant.parse(createdAt))
                .build());
    }

    private void membership(
            String key,
            String member,
            String planId,
            String locationId,
            String startsOn,
            String state,
            String endsOn,
            String cancelledOn) {
        String id = new ObjectId().toHexString();
        memberships.put(key, id);
        mongoTemplate.insert(Membership.builder()
                .id(id)
                .memberId(members.get(member))
                .planId(planId)
                .soldAtLocationId(locationId)
                .startsOn(LocalDate.parse(startsOn))
                .endsOn(endsOn == null ? null : LocalDate.parse(endsOn))
                .cancelledOn(cancelledOn == null ? null : LocalDate.parse(cancelledOn))
                .state(state)
                .build());
    }

    private static InvoiceLine line(String kind, String refId, String description, int amount) {
        return new InvoiceLine(kind, refId, null, description, amount, 0, 0);
    }

    private String invoice(String locationId, List<InvoiceLine> lines, String runKey) {
        String id = new ObjectId().toHexString();
        mongoTemplate.insert(Invoice.builder()
                .id(id)
                .runKey(runKey + "|" + id)
                .locationId(locationId)
                .lines(new ArrayList<>(lines))
                .total(lines.stream().mapToInt(InvoiceLine::amount).sum())
                .currency("EUR")
                .status(Invoice.PAID)
                .build());
        return id;
    }

    private void payment(
            String member,
            String locationId,
            int amount,
            String method,
            String status,
            String at,
            String invoiceId,
            String membershipKey) {
        mongoTemplate.insert(Payment.builder()
                .id(new ObjectId().toHexString())
                .memberId(members.get(member))
                .invoiceId(invoiceId)
                .membershipId(membershipKey == null ? null : memberships.get(membershipKey))
                .locationId(locationId)
                .processor(invoiceId == null ? Payment.PROCESSOR_NONE : Payment.STRIPE)
                .method(method)
                .amount(amount)
                .currency("EUR")
                .status(status)
                .at(Instant.parse(at))
                .build());
    }

    private void attend(String member, String locationId, String day) {
        LocalDate date = LocalDate.parse(day);
        mongoTemplate.insert(com.bjjeire.api.attendance.Attendance.builder()
                .id(new ObjectId().toHexString())
                .memberId(members.get(member))
                .locationId(locationId)
                .at(date.atTime(18, 0).atZone(java.time.ZoneOffset.UTC).toInstant())
                .sessionDate(date)
                .method(com.bjjeire.api.attendance.Attendance.FRONT_DESK)
                .opId(new ObjectId().toHexString())
                .build());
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

    /** The revenue rows by key; the total row's key is "". */
    private static Map<String, Long> revenue(JsonNode report) {
        Map<String, Long> rows = new HashMap<>();
        for (JsonNode row : report.path("rows")) {
            if ("revenue".equals(row.path("metric").asString())) {
                rows.put(row.path("key").asString(""), row.path("value").asLong());
            }
        }
        return rows;
    }

    private static long value(JsonNode report, String metric) {
        return row(report, metric, "").path("value").asLong();
    }

    private static JsonNode row(JsonNode report, String metric, String key) {
        for (JsonNode row : report.path("rows")) {
            if (metric.equals(row.path("metric").asString())
                    && key.equals(row.path("key").asString(""))) {
                return row;
            }
        }
        throw new AssertionError("No row " + metric + "/" + key + " in " + report);
    }

    private static MailAttachment attachment(List<MailMessage> sent, String to) {
        return sent.stream()
                .filter(message -> to.equals(message.to()))
                .findFirst()
                .orElseThrow()
                .attachments()
                .getFirst();
    }

    private static JsonNode body(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).as(response.getBody()).isEqualTo(HttpStatus.OK);
        return JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(HttpMethod.GET, path, null, token);
    }

    private ResponseEntity<byte[]> getBytes(String path, String token) {
        return restTemplate.exchange(path, HttpMethod.GET, jsonEntity(null, token), byte[].class);
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String json, String token) {
        return restTemplate.exchange(path, method, jsonEntity(json, token), String.class);
    }
}

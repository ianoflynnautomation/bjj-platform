package com.bjjeire.api.belt;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.timetable.ClassSession;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.awaitility.Awaitility;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Promotions recorded by staff, imported ranks, and one rank across locations. */
class PromotionIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String THERE = "c4000000000000000000000f";
    private static final String MEMBER = "c40000000000000000000001";
    private static final String THERE_COACH_ID = "5af0000000000000000000c4";
    private static final String BELT_ADMIN = ApiRoutes.BELT + "/admin";
    private static final LocalDate TODAY = LocalDate.ofInstant(FIXED_NOW, ZoneOffset.UTC);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private String adultId;

    @BeforeEach
    void beltTrackingOnWithAMember() {
        assertThat(exchange(
                                HttpMethod.PUT,
                                ApiRoutes.FEATURE_ADMIN + "/BeltTracking",
                                "{\"scope\":\"allLocations\",\"version\":0}",
                                OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        mongoTemplate.insert(Member.builder()
                .id(MEMBER)
                .name("Aoife Byrne")
                .email("aoife.byrne@example.test")
                .dateOfBirth("1994-03-02")
                .homeLocationId(HERE)
                .athleteId("aoife-athlete")
                .state(Member.ACTIVE)
                .build());
        for (JsonNode system : body(get(BELT_ADMIN + "/system", OWNER_TOKEN))) {
            if ("adult".equals(system.path("kind").asString())) {
                adultId = system.path("id").asString();
            }
        }
    }

    @Test
    @Tag("#9234")
    void shouldKeepAnImportedRankAndCountTimeAtRankFromItsDate() {
        JsonNode imported = json(importRank("blue", 0, "2026-01-11"));
        assertThat(imported.path("source").asString()).isEqualTo("import");
        assertThat(imported.path("on").asString()).isEqualTo("2026-01-11");
        requirement("blue", 1, null, 20);

        JsonNode ready = readinessFor(MEMBER, body(get(BELT_ADMIN + "/readiness?locationId=" + HERE, COACH_TOKEN)));
        assertThat(ready.path("rank").asString()).isEqualTo("blue");
        assertThat(ready.path("since").asString()).isEqualTo("2026-01-11");
        assertThat(ready.path("met").get(0).path("requirement").asString()).isEqualTo(Readiness.WEEKS_AT_RANK);
        assertThat(ready.path("met").get(0).path("actual").asInt()).isEqualTo(20);

        assertThat(importRank("purple", 0, "2026-02-01").getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ResponseEntity<String> byCoach = post(BELT_ADMIN + "/rank", importJson("blue", 0, "2026-01-11"), COACH_TOKEN);
        assertThat(byCoach.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        JsonNode progress = body(get(ApiRoutes.ME_PROGRESS, accountToken("aoife-athlete")));
        assertThat(progress).hasSize(1);
        assertThat(progress.get(0).path("rankName").asString()).isEqualTo("Blue");
        assertThat(progress.get(0).path("history").get(0).path("on").asString()).isEqualTo("2026-01-11");
        assertThat(progress.get(0).path("next").path("stripes").asInt()).isEqualTo(1);
    }

    @Test
    @Tag("#9232")
    void shouldRecordAPromotionWithTheDateAndCoachAndTellTheMember() {
        importRank("blue", 0, "2026-01-11");

        ResponseEntity<String> recorded = post(BELT_ADMIN + "/promotion", promotionJson("blue", 1, null), COACH_TOKEN);

        assertThat(recorded.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode promotion = json(recorded);
        assertThat(promotion.path("on").asString()).isEqualTo(TODAY.toString());
        assertThat(promotion.path("byStaffId").asString()).isEqualTo(COACH_LOGIN_ID);
        assertThat(promotion.path("source").asString()).isEqualTo("coach");
        JsonNode profile = body(get(BELT_ADMIN + "/member/" + MEMBER, FRONT_DESK_TOKEN));
        assertThat(profile.path("ranks").get(0).path("rank").asString()).isEqualTo("blue");
        assertThat(profile.path("ranks").get(0).path("stripes").asInt()).isEqualTo(1);
        JsonNode latest = profile.path("promotions").get(0);
        assertThat(latest.path("byName").asString()).isEqualTo("Colm Coach");
        assertThat(latest.path("on").asString()).isEqualTo(TODAY.toString());
        List<MailMessage> sent = mailer.awaitSent(1);
        assertThat(sent.get(0).to()).isEqualTo("aoife.byrne@example.test");
        assertThat(sent.get(0).body()).contains("Blue").contains("1 stripe");
    }

    @Test
    @Tag("#9232")
    void shouldKeepOneOfTwoIdenticalPromotionsRecordedAtOnce() throws Exception {
        importRank("blue", 0, "2026-01-11");
        String body = promotionJson("blue", 1, null);
        CountDownLatch start = new CountDownLatch(1);
        Callable<HttpStatus> record = () -> {
            start.await();
            return HttpStatus.valueOf(post(BELT_ADMIN + "/promotion", body, COACH_TOKEN)
                    .getStatusCode()
                    .value());
        };
        List<HttpStatus> statuses = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<HttpStatus> first = pool.submit(record);
            Future<HttpStatus> second = pool.submit(record);
            start.countDown();
            statuses.add(first.get());
            statuses.add(second.get());
        }

        assertThat(statuses).containsExactlyInAnyOrder(HttpStatus.CREATED, HttpStatus.CONFLICT);
        assertThat(mongoTemplate.count(new Query(), Promotion.class)).isEqualTo(2);
        ResponseEntity<String> again = post(BELT_ADMIN + "/promotion", body, MANAGER_TOKEN);
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(json(again).path("type").asString()).isEqualTo("urn:bjjeire:promotion-exists");
    }

    @Test
    @Tag("#9232")
    void shouldSupersedeAPromotionWithACorrectionOnce() {
        importRank("blue", 0, "2026-01-11");
        String wrong = json(post(BELT_ADMIN + "/promotion", promotionJson("blue", 2, null), COACH_TOKEN))
                .path("id")
                .asString();

        ResponseEntity<String> corrected =
                post(BELT_ADMIN + "/promotion", promotionJson("blue", 1, wrong), OWNER_TOKEN);

        assertThat(corrected.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(json(corrected).path("supersedes").asString()).isEqualTo(wrong);
        JsonNode profile = body(get(BELT_ADMIN + "/member/" + MEMBER, COACH_TOKEN));
        assertThat(profile.path("ranks").get(0).path("stripes").asInt()).isEqualTo(1);
        assertThat(profile.path("promotions")).hasSize(2);
        assertThat(profile.path("promotions").findValuesAsString("id")).doesNotContain(wrong);
        assertThat(mongoTemplate.findById(wrong, Promotion.class).getToStripes())
                .isEqualTo(2);
        assertThat(post(BELT_ADMIN + "/promotion", promotionJson("blue", 3, wrong), OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Tag("#9232")
    void shouldRefuseACorrectionDatedBeforeTheRankItCorrectsFromAndSayItWasCorrected() {
        importRank("blue", 0, "2026-01-11");
        String wrong = json(post(BELT_ADMIN + "/promotion", promotionJson("blue", 2, null), COACH_TOKEN))
                .path("id")
                .asString();
        mailer.awaitSent(1);
        mailer.reset();

        ResponseEntity<String> tooEarly = post(
                BELT_ADMIN + "/promotion",
                promotionJson("blue", 1, wrong).replace("}", ",\"on\":\"2026-01-01\"}"),
                OWNER_TOKEN);
        ResponseEntity<String> backwards =
                post(BELT_ADMIN + "/promotion", promotionJson("blue", 0, wrong), OWNER_TOKEN);
        ResponseEntity<String> corrected =
                post(BELT_ADMIN + "/promotion", promotionJson("blue", 1, wrong), OWNER_TOKEN);

        assertThat(tooEarly.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(tooEarly.getBody()).contains("DATE_TOO_EARLY");
        assertThat(backwards.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(corrected.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        MailMessage mail = mailer.awaitSent(1).get(0);
        assertThat(mail.subject()).isEqualTo("Your promotion was corrected");
        assertThat(mail.body()).contains("Blue, 1 stripe");
    }

    @Test
    @Tag("#9234")
    void shouldLetOnlyTheOwnerCorrectAnImportedRank() {
        String imported = json(importRank("purple", 0, "2026-01-11")).path("id").asString();

        ResponseEntity<String> byCoach =
                post(BELT_ADMIN + "/promotion", promotionJson("white", 0, imported), COACH_TOKEN);
        ResponseEntity<String> byOwner =
                post(BELT_ADMIN + "/promotion", promotionJson("blue", 4, imported), OWNER_TOKEN);

        assertThat(byCoach.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(byOwner.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(body(get(BELT_ADMIN + "/member/" + MEMBER, COACH_TOKEN))
                        .path("ranks")
                        .get(0)
                        .path("rank")
                        .asString())
                .isEqualTo("blue");
    }

    @Test
    @Tag("#9231")
    void shouldRefuseARequirementThatAsksForNothing() {
        ResponseEntity<String> empty = exchange(
                HttpMethod.PUT,
                BELT_ADMIN + "/requirement",
                "{\"beltSystemId\":\"%s\",\"toRank\":\"blue\",\"toStripes\":1}".formatted(adultId),
                OWNER_TOKEN);

        assertThat(empty.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(empty.getBody()).contains("REQUIREMENT_EMPTY");
    }

    @Test
    @Tag("#9231")
    void shouldListAMemberOnceTheirCurriculumIsSignedOffAndRefreshReadinessOnAttendance() {
        importRank("blue", 0, "2026-01-11");
        ResponseEntity<String> item = post(
                BELT_ADMIN + "/curriculum",
                "{\"beltSystemId\":\"%s\",\"name\":\"Armbar from guard\"}".formatted(adultId),
                OWNER_TOKEN);
        assertThat(item.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String itemId = json(item).path("id").asString();
        assertThat(exchange(
                                HttpMethod.PUT,
                                BELT_ADMIN + "/requirement",
                                "{\"beltSystemId\":\"%s\",\"toRank\":\"blue\",\"toStripes\":1,\"minClasses\":1,\"curriculumItemIds\":[\"%s\"]}"
                                        .formatted(adultId, itemId),
                                OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        attend(HERE, TODAY.minusDays(1));
        assertThat(body(get(BELT_ADMIN + "/readiness?locationId=" + HERE, COACH_TOKEN))
                        .findValuesAsString("memberId"))
                .doesNotContain(MEMBER);

        String signOff = "{\"memberId\":\"%s\",\"curriculumItemId\":\"%s\"}".formatted(MEMBER, itemId);
        ResponseEntity<String> first = post(BELT_ADMIN + "/sign-off", signOff, COACH_TOKEN);
        ResponseEntity<String> again = post(BELT_ADMIN + "/sign-off", signOff, COACH_TOKEN);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(again.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(json(again).path("id").asString())
                .isEqualTo(json(first).path("id").asString());
        assertThat(mongoTemplate.count(new Query(), CurriculumSignOff.class)).isEqualTo(1);
        assertThat(heldReadiness().isReady()).isTrue();

        // The next step needs two classes since the promotion a week ago. One is recorded; the roll call adds the
        // second,
        // and the stored readiness turns ready without anyone reading the list.
        requirement("blue", 2, 2, null);
        assertThat(post(
                                BELT_ADMIN + "/promotion",
                                promotionJson("blue", 1, null)
                                        .replace("}", ",\"on\":\"%s\"}".formatted(TODAY.minusDays(7))),
                                COACH_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        exchange(
                HttpMethod.PUT,
                ApiRoutes.FEATURE_ADMIN + "/Attendance",
                "{\"scope\":\"allLocations\",\"version\":0}",
                OWNER_TOKEN);
        assertThat(heldReadiness().isReady()).isFalse();
        String session = rollCallSession();
        assertThat(post(
                                ApiRoutes.ATTENDANCE + "/admin/roll-call",
                                "{\"sessionId\":\"%s\",\"memberIds\":[\"%s\"],\"opId\":\"op-belt\"}"
                                        .formatted(session, MEMBER),
                                COACH_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(heldReadiness().isReady()).isTrue());
    }

    @Test
    @Tag("#9235")
    void shouldHoldOneRankAtEveryLocationAndCountClassesFromEveryLocation() {
        openThere();
        importRank("blue", 0, "2026-01-11");
        String aWeekAgo = promotionJson("blue", 1, null).replace("}", ",\"on\":\"%s\"}".formatted(TODAY.minusDays(7)));
        assertThat(post(BELT_ADMIN + "/promotion", aWeekAgo, COACH_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        requirement("blue", 2, 3, null);
        attend(HERE, TODAY.minusDays(7));
        attend(THERE, TODAY.minusDays(2));
        attend(THERE, TODAY.minusDays(1));
        attend(HERE, TODAY);

        String thereCoach = staffToken(THERE_COACH_ID, StaffRole.COACH);
        JsonNode atThere = body(get(BELT_ADMIN + "/member/" + MEMBER + "?locationId=" + THERE, thereCoach));
        JsonNode atHere = body(get(BELT_ADMIN + "/member/" + MEMBER + "?locationId=" + HERE, COACH_TOKEN));
        assertThat(atThere.path("ranks").get(0).path("stripes").asInt()).isEqualTo(1);
        assertThat(atHere.path("ranks").get(0).path("stripes").asInt()).isEqualTo(1);

        JsonNode ready = readinessFor(MEMBER, body(get(BELT_ADMIN + "/readiness?locationId=" + THERE, thereCoach)));
        assertThat(ready.path("ready").asBoolean()).isTrue();
        assertThat(ready.path("met").get(0).path("actual").asInt()).isEqualTo(3);
        JsonNode everywhere = readinessFor(MEMBER, body(get(BELT_ADMIN + "/readiness", thereCoach)));
        assertThat(everywhere.path("locationId").asString()).isEqualTo(THERE);
        assertThat(mongoTemplate.count(new Query(), Promotion.class)).isEqualTo(2);
        assertThat(mongoTemplate.findAll(MemberRank.class).get(0).getReadiness().isReady())
                .isTrue();
    }

    @Test
    @Tag("#9235")
    void shouldHideRanksWhereALocationStopsUsingTheSystemAndKeepThem() {
        importRank("blue", 0, "2026-01-11");
        JsonNode adult = system(adultId);
        String withoutHere =
                adult.deepCopy().toString().replace("\"locationIds\":[\"" + HERE + "\"]", "\"locationIds\":[]");

        assertThat(exchange(HttpMethod.PUT, BELT_ADMIN + "/system/" + adultId, withoutHere, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);

        assertThat(body(get(BELT_ADMIN + "/member/" + MEMBER + "?locationId=" + HERE, COACH_TOKEN))
                        .path("ranks"))
                .isEmpty();
        assertThat(post(BELT_ADMIN + "/promotion", promotionJson("blue", 1, null), COACH_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(mongoTemplate.count(new Query(), MemberRank.class)).isEqualTo(1);
        assertThat(mongoTemplate.count(new Query(), Promotion.class)).isEqualTo(1);
    }

    @Test
    @Tag("#9231")
    void shouldAwardNothingWithoutAStaffCaller() {
        importRank("blue", 0, "2026-01-11");
        requirement("blue", 1, 1, null);
        attend(HERE, TODAY);

        assertThat(post(BELT_ADMIN + "/promotion", promotionJson("blue", 1, null), accountToken("aoife-athlete"))
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(post(BELT_ADMIN + "/promotion", promotionJson("blue", 1, null), FRONT_DESK_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        JsonNode ready = readinessFor(MEMBER, body(get(BELT_ADMIN + "/readiness?locationId=" + HERE, COACH_TOKEN)));
        assertThat(ready.path("ready").asBoolean()).isTrue();
        assertThat(mongoTemplate.count(new Query(), Promotion.class)).isEqualTo(1);
        assertThat(mongoTemplate.findAll(MemberRank.class).get(0).getStripes()).isZero();
    }

    private JsonNode system(String id) {
        for (JsonNode system : body(get(BELT_ADMIN + "/system", OWNER_TOKEN))) {
            if (id.equals(system.path("id").asString())) {
                return system;
            }
        }
        throw new AssertionError("No system " + id);
    }

    private void openThere() {
        mongoTemplate.insert(OrganisationLocation.builder()
                .id(THERE)
                .name("Cork")
                .timeZone("Europe/Dublin")
                .currency("EUR")
                .state(LocationState.OPEN)
                .version(0L)
                .build());
        insertStaff(THERE_COACH_ID, "cork.coach@example.test", "Cara Coach", StaffRole.COACH, List.of(THERE));
        featureFlags.evict();
        JsonNode adult = system(adultId);
        String bothLocations = adult.toString()
                .replace("\"locationIds\":[\"" + HERE + "\"]", "\"locationIds\":[\"" + HERE + "\",\"" + THERE + "\"]");
        assertThat(exchange(HttpMethod.PUT, BELT_ADMIN + "/system/" + adultId, bothLocations, OWNER_TOKEN)
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    private RankReadiness heldReadiness() {
        return mongoTemplate
                .findOne(Query.query(Criteria.where("memberId").is(MEMBER)), MemberRank.class)
                .getReadiness();
    }

    /** A plan, a membership and a session tomorrow, so a roll call is allowed. */
    private String rollCallSession() {
        String plan = new ObjectId().toHexString();
        mongoTemplate.insert(MembershipPlan.builder()
                .id(plan)
                .name("Monthly")
                .kind(MembershipPlan.RECURRING)
                .locationIds(List.of(HERE))
                .anyOpenHours(true)
                .active(true)
                .build());
        mongoTemplate.insert(Membership.builder()
                .id(new ObjectId().toHexString())
                .memberId(MEMBER)
                .planId(plan)
                .soldAtLocationId(HERE)
                .state(Membership.ACTIVE)
                .build());
        String session = new ObjectId().toHexString();
        mongoTemplate.insert(ClassSession.builder()
                .id(session)
                .locationId(HERE)
                .classId(new ObjectId().toHexString())
                .startsAt(FIXED_NOW.plus(Duration.ofHours(18)))
                .endsAt(FIXED_NOW.plus(Duration.ofHours(19)))
                .state(ClassSession.SCHEDULED)
                .build());
        return session;
    }

    private void attend(String locationId, LocalDate day) {
        mongoTemplate.insert(Attendance.builder()
                .id(new ObjectId().toHexString())
                .memberId(MEMBER)
                .sessionId(new ObjectId().toHexString())
                .locationId(locationId)
                .at(day.atStartOfDay(ZoneOffset.UTC).toInstant())
                .sessionDate(day)
                .method(Attendance.ROLL_CALL)
                .opId(new ObjectId().toHexString())
                .build());
    }

    private void requirement(String toRank, int toStripes, Integer minClasses, Integer minWeeks) {
        String classes = minClasses == null ? "" : ",\"minClasses\":" + minClasses;
        String weeks = minWeeks == null ? "" : ",\"minWeeksAtRank\":" + minWeeks;
        ResponseEntity<String> saved = exchange(
                HttpMethod.PUT,
                BELT_ADMIN + "/requirement",
                "{\"beltSystemId\":\"%s\",\"toRank\":\"%s\",\"toStripes\":%d%s%s}"
                        .formatted(adultId, toRank, toStripes, classes, weeks),
                OWNER_TOKEN);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    private ResponseEntity<String> importRank(String rank, int stripes, String on) {
        ResponseEntity<String> response = post(BELT_ADMIN + "/rank", importJson(rank, stripes, on), OWNER_TOKEN);
        assertThat(response.getStatusCode()).isIn(HttpStatus.CREATED, HttpStatus.CONFLICT);
        return response;
    }

    private String importJson(String rank, int stripes, String on) {
        return "{\"memberId\":\"%s\",\"beltSystemId\":\"%s\",\"rank\":\"%s\",\"stripes\":%d,\"on\":\"%s\"}"
                .formatted(MEMBER, adultId, rank, stripes, on);
    }

    private String promotionJson(String toRank, int toStripes, String supersedes) {
        String correction = supersedes == null ? "" : ",\"supersedes\":\"%s\"".formatted(supersedes);
        return "{\"memberId\":\"%s\",\"beltSystemId\":\"%s\",\"toRank\":\"%s\",\"toStripes\":%d,\"locationId\":\"%s\"%s}"
                .formatted(MEMBER, adultId, toRank, toStripes, HERE, correction);
    }

    private static JsonNode readinessFor(String memberId, JsonNode list) {
        for (JsonNode row : list) {
            if (memberId.equals(row.path("memberId").asString())) {
                return row;
            }
        }
        throw new AssertionError("Not on the readiness list: " + memberId + " in " + list);
    }

    private static JsonNode body(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return json(response);
    }

    private static JsonNode json(ResponseEntity<String> response) {
        return JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> post(String path, String json, String token) {
        return exchange(HttpMethod.POST, path, json, token);
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(HttpMethod.GET, path, null, token);
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String json, String token) {
        if (json != null) {
            return restTemplate.exchange(path, method, jsonEntity(json, token), String.class);
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return restTemplate.exchange(path, method, new HttpEntity<>(headers), String.class);
    }
}

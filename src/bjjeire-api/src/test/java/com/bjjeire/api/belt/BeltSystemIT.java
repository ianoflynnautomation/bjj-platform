package com.bjjeire.api.belt;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.StaffPermission;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.organisation.OrganisationIds;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The organisation's belt systems: provided, edited, and chosen per location ({@code #9230}). */
class BeltSystemIT extends MongoIntegrationTest {
    private static final String HERE = OrganisationIds.BOOTSTRAP_LOCATION;
    private static final String BELT_ADMIN = ApiRoutes.BELT + "/admin";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Map<StaffRole, String> TOKENS = Map.of(
            StaffRole.OWNER, OWNER_TOKEN,
            StaffRole.MANAGER, MANAGER_TOKEN,
            StaffRole.COACH, COACH_TOKEN,
            StaffRole.FRONT_DESK, FRONT_DESK_TOKEN);

    @BeforeEach
    void beltTrackingOn() {
        assertThat(put(ApiRoutes.FEATURE_ADMIN + "/BeltTracking", "{\"scope\":\"allLocations\",\"version\":0}")
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @Tag("#9230")
    void shouldProvideTheAdultAndKidsSystemsOnceUsedAtEveryLocation() {
        JsonNode first = body(get(BELT_ADMIN + "/system", COACH_TOKEN));
        JsonNode again = body(get(BELT_ADMIN + "/system", OWNER_TOKEN));

        assertThat(first).hasSize(2);
        assertThat(again).hasSize(2);
        JsonNode adult = byKind(first, "adult");
        assertThat(adult.path("name").asString()).isEqualTo("Adult");
        assertThat(keys(adult)).containsExactly("white", "blue", "purple", "brown", "black");
        assertThat(rank(adult, "white").path("stripes").asInt()).isEqualTo(4);
        assertThat(rank(adult, "black").path("stripes").asInt()).isZero();
        assertThat(adult.path("locationIds").get(0).asString()).isEqualTo(HERE);
        JsonNode kids = byKind(first, "kids");
        assertThat(keys(kids)).startsWith("white", "grey-white", "grey", "grey-black", "yellow-white");
        assertThat(keys(kids)).endsWith("green-black");
        assertThat(mongoTemplate.findAll(BeltSystem.class)).hasSize(2);
    }

    @Test
    @Tag("#9230")
    void shouldLetTheOwnerEditNamesColoursStripesOrderAndLocations() {
        JsonNode adult = byKind(body(get(BELT_ADMIN + "/system", OWNER_TOKEN)), "adult");
        String id = adult.path("id").asString();
        String edited = """
                {"name":"Adult BJJ","locationIds":[],"version":%d,"ranks":[
                  {"key":"white","name":"White belt","colour":"#FAFAFA","stripes":4,"order":1},
                  {"key":"blue","name":"Blue belt","colour":"#2563EB","stripes":3,"order":2},
                  {"key":"purple","name":"Purple belt","colour":"#7E22CE","stripes":4,"order":3},
                  {"key":"brown","name":"Brown belt","colour":"#78350F","stripes":4,"order":4},
                  {"key":"black","name":"Black belt","colour":"#000000","stripes":0,"order":5}]}
                """.formatted(adult.path("version").asLong());

        assertThat(put(BELT_ADMIN + "/system/" + id, edited, COACH_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        JsonNode saved = body(put(BELT_ADMIN + "/system/" + id, edited, OWNER_TOKEN));

        assertThat(saved.path("name").asString()).isEqualTo("Adult BJJ");
        assertThat(rank(saved, "blue").path("name").asString()).isEqualTo("Blue belt");
        assertThat(rank(saved, "blue").path("colour").asString()).isEqualTo("#2563EB");
        assertThat(rank(saved, "blue").path("stripes").asInt()).isEqualTo(3);
        assertThat(saved.path("locationIds")).isEmpty();
        assertThat(put(BELT_ADMIN + "/system/" + id, edited, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(body(get(BELT_ADMIN + "/system?locationId=" + HERE, COACH_TOKEN)))
                .extracting(node -> node.path("kind").asString())
                .containsExactly("kids");
    }

    @Test
    @Tag("#9230")
    void shouldAddACustomSystemAndRefuseRanksThatDoNotFit() {
        String judo = """
                {"name":"Judo","locationIds":["%s"],"ranks":[
                  {"key":"white","name":"White","colour":"#FFFFFF","stripes":0,"order":1},
                  {"key":"yellow","name":"Yellow","colour":"#FACC15","stripes":0,"order":2}]}
                """.formatted(HERE);
        ResponseEntity<String> created = post(BELT_ADMIN + "/system", judo, OWNER_TOKEN);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(json(created).path("kind").asString()).isEqualTo("custom");

        String duplicateKey = judo.replace("\"key\":\"yellow\"", "\"key\":\"white\"");
        assertThat(post(BELT_ADMIN + "/system", duplicateKey, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        String fiveStripes = judo.replace("\"stripes\":0,\"order\":2", "\"stripes\":5,\"order\":2");
        assertThat(post(BELT_ADMIN + "/system", fiveStripes, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        String badColour = judo.replace("#FACC15", "yellow");
        assertThat(post(BELT_ADMIN + "/system", badColour, OWNER_TOKEN).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    @Tag("#9230")
    void shouldRefuseToRemoveARankAMemberHolds() {
        JsonNode adult = byKind(body(get(BELT_ADMIN + "/system", OWNER_TOKEN)), "adult");
        mongoTemplate.insert(MemberRank.builder()
                .memberId("c40000000000000000000001")
                .beltSystemId(adult.path("id").asString())
                .rank("purple")
                .stripes(0)
                .since(LocalDate.parse("2026-01-01"))
                .build());
        String withoutPurple = """
                {"name":"Adult","locationIds":["%s"],"version":%d,"ranks":[
                  {"key":"white","name":"White","colour":"#FFFFFF","stripes":4,"order":1},
                  {"key":"blue","name":"Blue","colour":"#1D4ED8","stripes":4,"order":2}]}
                """.formatted(HERE, adult.path("version").asLong());

        ResponseEntity<String> refused =
                put(BELT_ADMIN + "/system/" + adult.path("id").asString(), withoutPurple);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(keys(byKind(body(get(BELT_ADMIN + "/system", OWNER_TOKEN)), "adult")))
                .contains("purple");
    }

    @Test
    @Tag("#9230")
    void shouldRefuseFewerStripesThanAMemberHolds() {
        JsonNode adult = byKind(body(get(BELT_ADMIN + "/system", OWNER_TOKEN)), "adult");
        mongoTemplate.insert(MemberRank.builder()
                .memberId("c40000000000000000000001")
                .beltSystemId(adult.path("id").asString())
                .rank("blue")
                .stripes(4)
                .since(LocalDate.parse("2026-01-01"))
                .build());
        String twoBlueStripes = """
                {"name":"Adult","locationIds":["%s"],"version":%d,"ranks":[
                  {"key":"white","name":"White","colour":"#FFFFFF","stripes":4,"order":1},
                  {"key":"blue","name":"Blue","colour":"#1D4ED8","stripes":2,"order":2},
                  {"key":"purple","name":"Purple","colour":"#7E22CE","stripes":4,"order":3},
                  {"key":"brown","name":"Brown","colour":"#78350F","stripes":4,"order":4},
                  {"key":"black","name":"Black","colour":"#000000","stripes":0,"order":5}]}
                """.formatted(HERE, adult.path("version").asLong());

        ResponseEntity<String> refused =
                put(BELT_ADMIN + "/system/" + adult.path("id").asString(), twoBlueStripes);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    @Tag("#9230")
    void shouldApplyTheRoleMatrixToBeltRoutes() {
        String systemId = byKind(body(get(BELT_ADMIN + "/system", OWNER_TOKEN)), "adult")
                .path("id")
                .asString();
        List<Call> calls = List.of(
                new Call(HttpMethod.GET, BELT_ADMIN + "/system", null, StaffPermission.BELT_PROMOTE),
                new Call(HttpMethod.POST, BELT_ADMIN + "/system", "{}", StaffPermission.BELT_SETUP),
                new Call(HttpMethod.PUT, BELT_ADMIN + "/system/" + systemId, "{}", StaffPermission.BELT_SETUP),
                new Call(HttpMethod.PUT, BELT_ADMIN + "/requirement", "{}", StaffPermission.BELT_SETUP),
                new Call(
                        HttpMethod.GET,
                        BELT_ADMIN + "/requirement?beltSystemId=" + systemId,
                        null,
                        StaffPermission.BELT_PROMOTE),
                new Call(HttpMethod.POST, BELT_ADMIN + "/curriculum", "{}", StaffPermission.BELT_SETUP),
                new Call(HttpMethod.POST, BELT_ADMIN + "/rank", "{}", StaffPermission.BELT_SETUP),
                new Call(HttpMethod.GET, BELT_ADMIN + "/readiness", null, StaffPermission.BELT_PROMOTE),
                new Call(HttpMethod.POST, BELT_ADMIN + "/promotion", "{}", StaffPermission.BELT_PROMOTE),
                new Call(HttpMethod.POST, BELT_ADMIN + "/sign-off", "{}", StaffPermission.BELT_PROMOTE),
                new Call(
                        HttpMethod.GET,
                        BELT_ADMIN + "/member/c40000000000000000000001",
                        null,
                        StaffPermission.MEMBER_VIEW));
        List<String> failures = new ArrayList<>();
        for (Call call : calls) {
            for (StaffRole role : StaffRole.values()) {
                ResponseEntity<String> response = exchange(call.method(), call.path(), call.body(), TOKENS.get(role));
                boolean refusedByRole = response.getStatusCode().value() == 403
                        && "role".equals(json(response).path("reason").asString());
                if (call.permission().permits(role) == refusedByRole) {
                    failures.add(role + " " + call.method() + " " + call.path() + ": " + response.getStatusCode());
                }
            }
            ResponseEntity<String> athlete =
                    exchange(call.method(), call.path(), call.body(), accountToken("belt-athlete"));
            if (athlete.getStatusCode() != HttpStatus.FORBIDDEN) {
                failures.add("athlete " + call.method() + " " + call.path() + ": " + athlete.getStatusCode());
            }
        }
        assertThat(failures).isEmpty();
    }

    @Test
    @Tag("#9230")
    void shouldAnswerNotFoundWhileBeltTrackingIsOff() {
        assertThat(put(ApiRoutes.FEATURE_ADMIN + "/BeltTracking", "{\"scope\":\"off\",\"version\":1}")
                        .getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(get(BELT_ADMIN + "/system", OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get(ApiRoutes.ME_PROGRESS, accountToken("belt-athlete")).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    private static JsonNode byKind(JsonNode systems, String kind) {
        for (JsonNode system : systems) {
            if (kind.equals(system.path("kind").asString())) {
                return system;
            }
        }
        throw new AssertionError("No " + kind + " system");
    }

    private static JsonNode rank(JsonNode system, String key) {
        for (JsonNode rank : system.path("ranks")) {
            if (key.equals(rank.path("key").asString())) {
                return rank;
            }
        }
        throw new AssertionError("No rank " + key);
    }

    private static List<String> keys(JsonNode system) {
        List<String> keys = new ArrayList<>();
        system.path("ranks").forEach(rank -> keys.add(rank.path("key").asString()));
        return keys;
    }

    private static JsonNode body(ResponseEntity<String> response) {
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return json(response);
    }

    private static JsonNode json(ResponseEntity<String> response) {
        return response.getBody() == null ? JSON.createObjectNode() : JSON.readTree(response.getBody());
    }

    private ResponseEntity<String> post(String path, String json, String token) {
        return exchange(HttpMethod.POST, path, json, token);
    }

    private ResponseEntity<String> put(String path, String json) {
        return exchange(HttpMethod.PUT, path, json, OWNER_TOKEN);
    }

    private ResponseEntity<String> put(String path, String json, String token) {
        return exchange(HttpMethod.PUT, path, json, token);
    }

    private ResponseEntity<String> get(String path, String token) {
        return exchange(HttpMethod.GET, path, null, token);
    }

    private ResponseEntity<String> exchange(HttpMethod method, String path, String json, String token) {
        HttpEntity<String> entity = json == null ? new HttpEntity<>(headers(token)) : jsonEntity(json, token);
        return restTemplate.exchange(path, method, entity, String.class);
    }

    private static HttpHeaders headers(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }

    private record Call(HttpMethod method, String path, String body, StaffPermission permission) {}
}

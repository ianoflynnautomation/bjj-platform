package com.bjjeire.api.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.GeoCoordinates;
import com.bjjeire.api.common.Location;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.testsupport.MongoIntegrationTest;
import com.bjjeire.api.testsupport.OpenApiResponseValidator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class OpenApiContractIT extends MongoIntegrationTest {
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldExposeMigratedEndpointsAndRequireBearerAuthForWriteOperations() throws Exception {
        ResponseEntity<String> response = restTemplate.getForEntity("/v3/api-docs", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode document = objectMapper.readTree(response.getBody());

        assertThat(document.at("/components/securitySchemes/BearerAuth/type").asText())
                .isEqualTo("http");
        assertThat(document.at("/components/securitySchemes/BearerAuth/scheme").asText())
                .isEqualTo("bearer");
        assertThat(document.at("/paths").propertyNames())
                .contains(ApiRoutes.DONATE + "/bitcoin/qr", ApiRoutes.COMPETITION + "/academies");

        // #9013: academy suggestions are a public read.
        assertThat(document.at(operationPointer(ApiRoutes.COMPETITION + "/academies", "get"))
                        .has("security"))
                .isFalse();
    }

    @Test
    void shouldPublishCompetitionRoutesWithBearerAuthOnEveryAdminOperation() throws Exception {
        JsonNode document = objectMapper.readTree(openApiDocument().getBody());

        assertThat(document.at("/paths").propertyNames())
                .contains(
                        ApiRoutes.COMPETITION,
                        ApiRoutes.COMPETITION + "/{slug}",
                        ApiRoutes.COMPETITION + "/admin",
                        ApiRoutes.COMPETITION + "/admin/{id}",
                        ApiRoutes.COMPETITION + "/{id}",
                        ApiRoutes.COMPETITION + "/{id}/publish");
        assertThat(document.at(operationPointer(ApiRoutes.COMPETITION, "get")).has("security"))
                .isFalse();
        assertThat(document.at(operationPointer(ApiRoutes.COMPETITION + "/{slug}", "get"))
                        .has("security"))
                .isFalse();
        // Admin reads are GETs, which the method-based rule alone would leave unmarked.
        assertThat(hasBearerSecurity(document.at(operationPointer(ApiRoutes.COMPETITION + "/admin", "get"))))
                .isTrue();
        assertThat(hasBearerSecurity(document.at(operationPointer(ApiRoutes.COMPETITION + "/admin/{id}", "get"))))
                .isTrue();
        assertThat(hasBearerSecurity(document.at(operationPointer(ApiRoutes.COMPETITION, "post"))))
                .isTrue();
        assertThat(document.at(operationPointer(ApiRoutes.COMPETITION, "post") + "/security"))
                .hasSize(1);
    }

    /** ADR-0002: the served document must describe what the competitor routes really answer. */
    @Test
    void shouldPublishTheCompetitorProfileRoutesWithTheirRealResponses() throws Exception {
        JsonNode document = objectMapper.readTree(openApiDocument().getBody());
        String me = ApiRoutes.ACCOUNT + "/me";

        for (String method : new String[] {"get", "put", "delete"}) {
            assertThat(hasBearerSecurity(document.at(operationPointer(me, method))))
                    .as(method)
                    .isTrue();
        }
        // No 404 before the first save: an unsaved profile is a 200 with saved false.
        assertThat(document.at(operationPointer(me, "get") + "/responses").propertyNames())
                .contains("200")
                .doesNotContain("404");
        assertThat(document.at(operationPointer(me, "put") + "/responses").propertyNames())
                .contains("200", "400");
        assertThat(document.at(operationPointer(me, "delete") + "/responses").propertyNames())
                .contains("204", "409")
                .doesNotContain("200");
    }

    /**
     * FR-009: sign-in is by email code in the account tenant only. The API never takes, stores, sets or resets a
     * password, so no route or schema mentions one ({@code #5011} withdrawn).
     */
    @Test
    @org.junit.jupiter.api.Tag("#7016")
    void shouldOfferNoPasswordRouteOrField() throws Exception {
        String document = openApiDocument().getBody();

        assertThat(document.toLowerCase(java.util.Locale.ROOT)).doesNotContain("password");
        // A segment, so /feature/admin/preset is a feature preset and not a password-reset route.
        assertThat(objectMapper.readTree(document).at("/paths").propertyNames())
                .noneMatch(path -> java.util.Arrays.stream(path.split("/"))
                        .anyMatch(segment -> segment.equals("reset") || segment.equals("forgot")));
    }

    @Test
    void shouldReturnAPublicCompetitionListingThatMatchesTheServedSchema() throws Exception {
        mongoTemplate.insert(Competition.builder()
                .slug("bjjeire")
                .name("BjjEire")
                .date(java.time.LocalDate.parse("2026-06-27"))
                .venue(new Location(
                        "1 Main Street",
                        "National Arena",
                        new GeoCoordinates("Point", List.of(-6.26, 53.35), null, null)))
                .entryFeeCents(2500)
                .registrationOpensAt(Instant.parse("2026-05-01T09:00:00Z"))
                .registrationClosesAt(Instant.parse("2026-06-20T20:00:00Z"))
                .status(CompetitionStatus.PUBLISHED)
                .build());

        OpenApiResponseValidator validator = new OpenApiResponseValidator(
                objectMapper.readTree(openApiDocument().getBody()));

        assertListingMatches(validator, ApiRoutes.COMPETITION);
    }

    @Test
    void shouldExportOpenApiArtifactWhenRequestedByCi() throws Exception {
        String artifactPath = System.getenv("OPENAPI_ARTIFACT_PATH");
        Assumptions.assumeTrue(artifactPath != null && !artifactPath.isBlank());

        ResponseEntity<String> response = restTemplate.getForEntity("/v3/api-docs", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode document = objectMapper.readTree(response.getBody());
        assertThat(document.hasNonNull("openapi")).isTrue();
        assertThat(document.hasNonNull("paths")).isTrue();

        Path output = Path.of(artifactPath);
        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }
        Files.writeString(output, response.getBody());
    }

    /** Spec 010 S1: the feature routes are additions, and each operation keeps a single x-ai-tool marking. */
    @Test
    void shouldPublishFeatureSwitchesAsAdditionsWithAiToolMarkings() throws Exception {
        JsonNode document = objectMapper.readTree(openApiDocument().getBody());

        assertThat(document.at("/paths").propertyNames())
                .contains(
                        ApiRoutes.COMPETITION,
                        ApiRoutes.FEATURE_FLAG,
                        ApiRoutes.FEATURE_FLAG + "/locations",
                        ApiRoutes.FEATURE_ADMIN,
                        ApiRoutes.FEATURE_ADMIN + "/{feature}",
                        ApiRoutes.FEATURE_ADMIN + "/preset");
        assertThat(document.at("/components/schemas").propertyNames())
                .contains(
                        "FeatureSettingView",
                        "UpdateFeatureCommand",
                        "ApplyPresetCommand",
                        "PresetResult",
                        "FeatureChange",
                        "FeatureImpact");

        assertReadTool(document, ApiRoutes.FEATURE_FLAG, "get");
        assertReadTool(document, ApiRoutes.FEATURE_FLAG + "/locations", "get");
        assertReadTool(document, ApiRoutes.FEATURE_ADMIN, "get");
        assertWriteTool(document, ApiRoutes.FEATURE_ADMIN + "/{feature}", "put");
        assertWriteTool(document, ApiRoutes.FEATURE_ADMIN + "/preset", "post");
    }

    /** Spec 010 S2: member, plan and timetable operations each carry one x-ai-tool marking. */
    @Test
    void shouldPublishGymOperationsAsAiTools() throws Exception {
        JsonNode document = objectMapper.readTree(openApiDocument().getBody());

        assertThat(document.at("/paths").propertyNames())
                .contains(
                        ApiRoutes.MEMBER + "/admin",
                        ApiRoutes.MEMBERSHIP_PLAN,
                        ApiRoutes.MEMBERSHIP_PLAN + "/admin",
                        ApiRoutes.MEMBERSHIP + "/admin",
                        ApiRoutes.TIMETABLE,
                        ApiRoutes.TIMETABLE + "/admin/class",
                        ApiRoutes.ME_MEMBERSHIP,
                        ApiRoutes.ME_FAMILY);
        assertThat(document.at("/components/schemas").propertyNames())
                .contains(
                        "MemberDto",
                        "MembershipPlanDto",
                        "MembershipDto",
                        "ManualPaymentDto",
                        "TimetableClassDto",
                        "ClassSessionDto");

        assertWriteTool(document, ApiRoutes.MEMBER + "/admin", "post");
        assertReadTool(document, ApiRoutes.MEMBER + "/admin", "get");
        assertWriteTool(document, ApiRoutes.MEMBER + "/admin/{id}/payment", "post");
        assertReadTool(document, ApiRoutes.MEMBERSHIP_PLAN, "get");
        assertWriteTool(document, ApiRoutes.MEMBERSHIP_PLAN + "/admin", "post");
        assertReadTool(document, ApiRoutes.TIMETABLE, "get");
        assertWriteTool(document, ApiRoutes.TIMETABLE + "/admin/class", "post");
        assertReadTool(document, ApiRoutes.ME_MEMBERSHIP, "get");
        assertReadTool(document, ApiRoutes.ME_FAMILY, "get");
    }

    private static void assertReadTool(JsonNode document, String route, String method) {
        JsonNode operation = document.at(operationPointer(route, method));
        assertThat(operation.has("xx-ai-tool")).isFalse();
        assertThat(operation.at("/x-ai-tool/kind").asString()).isEqualTo("read");
    }

    private static void assertWriteTool(JsonNode document, String route, String method) {
        JsonNode operation = document.at(operationPointer(route, method));
        assertThat(operation.has("xx-ai-tool")).isFalse();
        assertThat(operation.at("/x-ai-tool/kind").asString()).isEqualTo("write");
        assertThat(operation.at("/x-ai-tool/confirm").asString()).isEqualTo("true");
    }

    private ResponseEntity<String> openApiDocument() {
        ResponseEntity<String> response = restTemplate.getForEntity("/v3/api-docs", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response;
    }

    private void assertListingMatches(OpenApiResponseValidator validator, String route) throws Exception {
        ResponseEntity<String> response = restTemplate.getForEntity(route + "?page=1&pageSize=20", String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.at("/data").size()).isGreaterThan(0);
        assertThat(body.at("/pagination/previousPageUrl").isNull()).isTrue();
        assertThat(validator.validateGet(route, body)).isEmpty();
    }

    // Builds a JSON Pointer into the OpenAPI paths object, escaping '/' as '~1' per RFC 6901.
    private static String operationPointer(String route, String httpMethod) {
        return "/paths/" + route.replace("/", "~1") + "/" + httpMethod;
    }

    private static boolean hasBearerSecurity(JsonNode operation) {
        JsonNode security = operation.path("security");
        if (!security.isArray()) {
            return false;
        }

        return StreamSupport.stream(security.spliterator(), false)
                .map(requirement -> requirement.path("BearerAuth"))
                .anyMatch(scopes -> scopes.isArray()
                        && StreamSupport.stream(scopes.spliterator(), false)
                                .map(JsonNode::asText)
                                .toList()
                                .equals(List.of()));
    }
}

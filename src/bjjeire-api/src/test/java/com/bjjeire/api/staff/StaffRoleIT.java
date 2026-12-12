package com.bjjeire.api.staff;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.StaffPermission;
import com.bjjeire.api.common.StaffRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Spec 007 FR-001a, FR-004: every staff route family against every role. A role the permission does not list is refused
 * with 403 {@code reason} {@code role}; a role it lists gets past authorization (whatever the handler then answers).
 */
@Tag("#9103")
class StaffRoleIT extends StaffIntegrationTest {
    private static final String ID = "/aaaaaaaaaaaaaaaaaaaaaaaa";

    private record Route(HttpMethod method, String path, StaffPermission permission) {}

    private static final List<Route> ROUTES = List.of(
            new Route(HttpMethod.GET, ApiRoutes.COMPETITION + "/admin", StaffPermission.COMPETITION_VIEW),
            new Route(HttpMethod.GET, ApiRoutes.COMPETITION + "/admin" + ID, StaffPermission.COMPETITION_VIEW),
            new Route(
                    HttpMethod.GET,
                    ApiRoutes.COMPETITION + "/admin" + ID + "/result",
                    StaffPermission.COMPETITION_VIEW),
            new Route(HttpMethod.POST, ApiRoutes.COMPETITION, StaffPermission.COMPETITION_EDIT),
            new Route(HttpMethod.PUT, ApiRoutes.COMPETITION + ID, StaffPermission.COMPETITION_EDIT),
            new Route(HttpMethod.POST, ApiRoutes.COMPETITION + ID + "/publish", StaffPermission.COMPETITION_EDIT),
            new Route(HttpMethod.POST, ApiRoutes.COMPETITION + ID + "/finish", StaffPermission.COMPETITION_EDIT),
            new Route(HttpMethod.POST, ApiRoutes.COMPETITION + ID + "/cancel", StaffPermission.COMPETITION_EDIT),
            new Route(HttpMethod.GET, ApiRoutes.COMPETITION + "/admin/summary", StaffPermission.MONEY_FIGURES),
            new Route(HttpMethod.GET, ApiRoutes.COMPETITION + "/admin/registration", StaffPermission.SIGN_UP_VIEW),
            new Route(HttpMethod.GET, ApiRoutes.COMPETITION + ID + "/registration", StaffPermission.SIGN_UP_VIEW),
            new Route(
                    HttpMethod.PUT,
                    ApiRoutes.COMPETITION + ID + "/registration" + ID + "/division",
                    StaffPermission.SIGN_UP_MANAGE),
            new Route(
                    HttpMethod.POST,
                    ApiRoutes.COMPETITION + ID + "/registration" + ID + "/cancel",
                    StaffPermission.SIGN_UP_MANAGE),
            new Route(HttpMethod.POST, ApiRoutes.COMPETITION + ID + "/team-merge", StaffPermission.RESULT_RECORD),
            new Route(
                    HttpMethod.PUT,
                    ApiRoutes.COMPETITION + ID + "/division" + ID + "/result",
                    StaffPermission.RESULT_RECORD),
            new Route(
                    HttpMethod.DELETE,
                    ApiRoutes.COMPETITION + ID + "/division" + ID + "/result",
                    StaffPermission.RESULT_RECORD),
            new Route(HttpMethod.GET, ApiRoutes.PRODUCT + "/admin", StaffPermission.SHOP_MANAGE),
            new Route(HttpMethod.POST, ApiRoutes.PRODUCT + "/admin", StaffPermission.SHOP_MANAGE),
            new Route(HttpMethod.PUT, ApiRoutes.PRODUCT + "/admin" + ID + "/stock", StaffPermission.SHOP_MANAGE),
            new Route(HttpMethod.GET, ApiRoutes.ORDER + "/admin", StaffPermission.ORDER_VIEW),
            new Route(HttpMethod.POST, ApiRoutes.ORDER + "/admin" + ID + "/dispatch", StaffPermission.ORDER_DISPATCH),
            new Route(HttpMethod.POST, ApiRoutes.ORDER + "/admin" + ID + "/refund", StaffPermission.REFUND),
            new Route(HttpMethod.GET, ApiRoutes.ORDER + "/admin/summary", StaffPermission.MONEY_FIGURES),
            new Route(HttpMethod.GET, ApiRoutes.ORDER + "/admin/dashboard", StaffPermission.MONEY_FIGURES),
            new Route(HttpMethod.GET, ApiRoutes.ORDER + "/admin/settings", StaffPermission.ORGANISATION_MANAGE),
            new Route(HttpMethod.GET, ApiRoutes.ACCOUNT + "/admin", StaffPermission.ORGANISATION_MANAGE),
            new Route(HttpMethod.GET, ApiRoutes.ORGANISATION + "/admin", StaffPermission.ORGANISATION_MANAGE),
            new Route(HttpMethod.GET, ApiRoutes.ORGANISATION + "/admin/location", StaffPermission.LOCATION_VIEW),
            new Route(HttpMethod.POST, ApiRoutes.ORGANISATION + "/admin/location", StaffPermission.ORGANISATION_MANAGE),
            new Route(HttpMethod.GET, ApiRoutes.STAFF_ADMIN_LOGINS, StaffPermission.ORGANISATION_MANAGE),
            new Route(HttpMethod.POST, ApiRoutes.STAFF_ADMIN_LOGINS, StaffPermission.ORGANISATION_MANAGE),
            new Route(HttpMethod.GET, ApiRoutes.STAFF_ADMIN_SUPPORT_GRANTS, StaffPermission.ORGANISATION_MANAGE));

    private static final Map<StaffRole, String> TOKENS = Map.of(
            StaffRole.OWNER, OWNER_TOKEN,
            StaffRole.MANAGER, MANAGER_TOKEN,
            StaffRole.COACH, COACH_TOKEN,
            StaffRole.FRONT_DESK, FRONT_DESK_TOKEN);

    @Test
    void shouldAllowEachRouteFamilyToExactlyTheRolesItsPermissionLists() {
        List<String> failures = new ArrayList<>();
        for (Route route : ROUTES) {
            for (StaffRole role : StaffRole.values()) {
                ResponseEntity<String> response = restTemplate.exchange(
                        route.path(), route.method(), jsonEntity("{}", TOKENS.get(role)), String.class);
                int status = response.getStatusCode().value();
                if (route.permission().permits(role)) {
                    if (status == 401 || status == 403 && isRoleRefusal(response)) {
                        failures.add(role + " refused " + route.method() + " " + route.path() + ": " + status);
                    }
                } else if (status != 403 || !isRoleRefusal(response)) {
                    failures.add(role + " not refused by role " + route.method() + " " + route.path() + ": " + status
                            + " " + response.getBody());
                }
            }
        }
        assertThat(failures).isEmpty();
    }

    @Test
    void shouldChangeNothingWhenARoleIsRefused() {
        ResponseEntity<String> refused = restTemplate.postForEntity(
                ApiRoutes.STAFF_ADMIN_LOGINS,
                jsonEntity(
                        "{ \"email\": \"x@example.test\", \"displayName\": \"X\", \"role\": \"OWNER\", \"locationIds\": [] }",
                        MANAGER_TOKEN),
                String.class);

        assertThat(refused.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(body(refused).at("/type").asString()).isEqualTo("urn:bjjeire:forbidden");
        assertThat(body(refused).at("/reason").asString()).isEqualTo("role");
        assertThat(mongoTemplate.findAll(StaffLogin.class))
                .noneMatch(login -> "x@example.test".equals(login.getEmail()));
    }

    /** Anything the security configuration does not name is the owner's. */
    @Test
    void shouldKeepUnnamedRoutesForTheOwner() {
        for (String token : List.of(MANAGER_TOKEN, COACH_TOKEN, FRONT_DESK_TOKEN)) {
            assertThat(get("/actuator/metrics", token).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(get("/actuator/metrics", OWNER_TOKEN).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    /** Every staff member may read who they are, whatever their role. */
    @Test
    void shouldLetEveryRoleReadItsOwnLogin() {
        TOKENS.forEach((role, token) -> assertThat(
                        body(get(ApiRoutes.STAFF_ME, token)).at("/role").asString())
                .isEqualTo(role.name()));
    }

    private boolean isRoleRefusal(ResponseEntity<String> response) {
        return response.getBody() != null
                && "role".equals(body(response).at("/reason").asString());
    }
}

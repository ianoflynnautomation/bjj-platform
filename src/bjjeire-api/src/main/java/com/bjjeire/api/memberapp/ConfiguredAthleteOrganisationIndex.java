package com.bjjeire.api.memberapp;

import com.bjjeire.api.config.ControlPlaneProperties;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Asks the control plane for the athlete's other organisations. With no base URL, which is every environment until the
 * control plane is deployed, the answer is none and this API adds only itself.
 *
 * <p>The read is {@code GET /platform/v1/me/organisations} with the athlete's bearer token
 * ({@code specs/005-bjj-gym-platform/contracts/control-plane-api.md}). Each row names the organisation by {@code slug};
 * that slug is the id this API shows. The tenant write {@code PUT /platform/v1/athletes/{athleteOid}/organisations}
 * needs a tenant service token and is not this slice: the control plane is not deployed, and that write belongs with
 * the athlete index (read by 011).
 */
@Component
@Slf4j
public class ConfiguredAthleteOrganisationIndex implements AthleteOrganisationIndex {
    private final ControlPlaneProperties controlPlane;
    private final RestClient client = RestClient.create();

    /** @param controlPlane the control plane origin. Blank means this API lists only itself. */
    public ConfiguredAthleteOrganisationIndex(ControlPlaneProperties controlPlane) {
        this.controlPlane = controlPlane;
    }

    @Override
    public List<AthleteOrganisation> organisations(String athleteId) {
        if (controlPlane.baseUrl().isBlank() || athleteId == null || athleteId.isBlank()) {
            return List.of();
        }
        String token = athleteToken();
        if (token.isBlank()) {
            return List.of();
        }
        try {
            ListedOrganisation[] body = client.get()
                    .uri(controlPlane.baseUrl() + "/platform/v1/me/organisations")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .retrieve()
                    .body(ListedOrganisation[].class);
            return listed(body);
        } catch (RestClientException failure) {
            log.warn("The control plane did not list organisations");
            return List.of();
        }
    }

    private static List<AthleteOrganisation> listed(ListedOrganisation[] body) {
        if (body == null) {
            return List.of();
        }
        List<AthleteOrganisation> found = new ArrayList<>();
        for (ListedOrganisation row : body) {
            if (row == null || row.slug() == null || row.slug().isBlank()) {
                continue;
            }
            String name = row.name() == null || row.name().isBlank() ? row.slug() : row.name();
            found.add(new AthleteOrganisation(row.slug(), name, row.url() == null ? "" : row.url(), ""));
        }
        return List.copyOf(found);
    }

    /** The signed-in athlete's raw token, or blank when this call has no athlete JWT. */
    private static String athleteToken() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
            String value = jwtAuthentication.getToken().getTokenValue();
            return value == null ? "" : value;
        }
        return "";
    }

    /**
     * One row of {@code GET /platform/v1/me/organisations}. {@code region} and {@code kinds} are part of that contract
     * and are not shown on the phone.
     */
    private record ListedOrganisation(String slug, String name, String region, String url, List<String> kinds) {}
}

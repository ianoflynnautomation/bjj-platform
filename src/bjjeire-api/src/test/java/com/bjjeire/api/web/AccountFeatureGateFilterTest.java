package com.bjjeire.api.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bjjeire.api.config.BjjEireProperties;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.json.ProblemDetailJacksonMixin;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

/**
 * #7001: the account serves BJJ Éire competitions and merch, so its routes exist while either flag is on and answer 404
 * before authentication while both are off.
 */
class AccountFeatureGateFilterTest {

    @ParameterizedTest
    @Tag("#7001")
    @ValueSource(
            strings = {
                "/api/v1/account",
                "/api/v1/account/me",
                "/api/v1/account/me/competitions",
                // Security and MVC match the decoded path, so the gate must too.
                "/api/v1/%61ccount/me"
            })
    void shouldAnswerNotFoundOnEveryAccountRouteWhileBothFeaturesAreOff(String path) throws Exception {
        gated(false, false)
                // A URI keeps the percent-encoding as written; a String would be encoded again.
                .perform(get(URI.create(path)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:bjjeire:not-found"))
                .andExpect(jsonPath("$.detail").value(AccountFeatureGateFilter.DETAIL))
                .andExpect(jsonPath("$.traceId").exists());
        gated(false, false).perform(put("/api/v1/account/me")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @Tag("#7001")
    @CsvSource({"true,false", "false,true", "true,true"})
    void shouldServeTheAccountWhileEitherFeatureIsOn(boolean bjjEireCompetitions, boolean merch) throws Exception {
        gated(bjjEireCompetitions, merch).perform(get("/api/v1/account/me")).andExpect(status().isOk());
        gated(bjjEireCompetitions, merch).perform(put("/api/v1/account/me")).andExpect(status().isOk());
    }

    @Test
    @Tag("#7001")
    void shouldLeaveOtherRoutesAloneWhileBothFeaturesAreOff() throws Exception {
        gated(false, false).perform(get("/api/v1/gym")).andExpect(status().isOk());
    }

    /** As the application's mapper writes a problem: extensions at top level, not under "properties". */
    private static JsonMapper problemMapper() {
        return JsonMapper.builder()
                .addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class)
                .build();
    }

    private static MockMvc gated(boolean bjjEireCompetitions, boolean merch) {
        FeatureFlagService flags = new FeatureFlagServiceImpl(new BjjEireProperties(
                null, null, null, null, null, Map.of("BjjEireCompetitions", bjjEireCompetitions, "Merch", merch)));
        return MockMvcBuilders.standaloneSetup(new TestController())
                .addFilters(new AccountFeatureGateFilter(flags, problemMapper()))
                .build();
    }

    @RestController
    private static final class TestController {
        @GetMapping({"/api/v1/account", "/api/v1/account/me", "/api/v1/account/me/competitions", "/api/v1/gym"})
        ResponseEntity<String> get() {
            return ResponseEntity.ok("ok");
        }

        @PutMapping("/api/v1/account/me")
        ResponseEntity<String> put() {
            return ResponseEntity.ok("ok");
        }
    }
}

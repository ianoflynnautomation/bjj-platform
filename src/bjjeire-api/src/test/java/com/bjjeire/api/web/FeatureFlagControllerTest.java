package com.bjjeire.api.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.config.BjjEireProperties;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class FeatureFlagControllerTest {
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        BjjEireProperties properties = new BjjEireProperties(
                null,
                new BjjEireProperties.Cors(List.of("https://bjjeire.com")),
                null,
                null,
                null,
                Map.of("BjjEireCompetitions", true, "Merch", false));

        mockMvc = mockMvc(properties);
    }

    private static MockMvc mockMvc(BjjEireProperties properties) {
        return MockMvcBuilders.standaloneSetup(new FeatureFlagController(new FeatureFlagServiceImpl(properties)))
                .build();
    }

    @Test
    void shouldReturnFrontendFeatureFlagsWhenListing() throws Exception {
        mockMvc.perform(get(ApiRoutes.FEATURE_FLAG))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.BjjEireCompetitions").value(true))
                .andExpect(jsonPath("$.Merch").value(false));
    }

    @Test
    void shouldMatchRelaxedConfigurationKeysWhenListing() throws Exception {
        BjjEireProperties properties = new BjjEireProperties(
                null, null, null, null, null, Map.of("bjj-eire-competitions", true, "merch", true));

        MockMvc relaxedKeyMockMvc = mockMvc(properties);

        relaxedKeyMockMvc
                .perform(get(ApiRoutes.FEATURE_FLAG))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.BjjEireCompetitions").value(true))
                .andExpect(jsonPath("$.Merch").value(true));
    }

    @Test
    void shouldIgnoreCallerIdentityWhenListing() throws Exception {
        mockMvc.perform(get(ApiRoutes.FEATURE_FLAG).param("subjectKey", "ian@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.BjjEireCompetitions").value(true))
                .andExpect(content().string(not(containsString("ian@example.com"))));
    }
}

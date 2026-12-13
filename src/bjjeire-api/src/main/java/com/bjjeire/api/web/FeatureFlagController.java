package com.bjjeire.api.web;

import com.bjjeire.api.common.ApiRoutes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Serves the anonymous catalogue snapshot. This route does not accept a caller identity. */
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.FEATURE_FLAG)
public class FeatureFlagController {
    private final FeatureFlagService featureFlags;

    /**
     * Returns every catalogue flag.
     *
     * @return wire name to boolean, evaluated anonymously
     */
    @GetMapping
    @Operation(
            summary = "List which features are on",
            extensions = {
                @Extension(
                        name = "x-ai-tool",
                        properties = {
                            @ExtensionProperty(name = "kind", value = "read"),
                            @ExtensionProperty(name = "confirm", value = "false"),
                            @ExtensionProperty(name = "summary", value = "Which catalogue features are on anywhere")
                        })
            })
    public ResponseEntity<Map<String, Boolean>> get() {
        return ResponseEntity.ok(featureFlags.frontendFlags());
    }

    /** @return each open location's organisation flags */
    @GetMapping("/locations")
    @Operation(
            summary = "List which features are on at each location",
            extensions = {
                @Extension(
                        name = "x-ai-tool",
                        properties = {
                            @ExtensionProperty(name = "kind", value = "read"),
                            @ExtensionProperty(name = "confirm", value = "false"),
                            @ExtensionProperty(
                                    name = "summary",
                                    value = "Which Gym and Insights features are on at each open location")
                        })
            })
    public ResponseEntity<Map<String, Map<String, Boolean>>> locations() {
        return ResponseEntity.ok(featureFlags.locations());
    }
}

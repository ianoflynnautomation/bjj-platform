package com.bjjeire.api.feature;

import com.bjjeire.api.common.ApiRoutes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.extensions.Extension;
import io.swagger.v3.oas.annotations.extensions.ExtensionProperty;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The owner's feature switches. Staff who are not the owner are refused by the security rules. */
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.FEATURE_ADMIN)
public class FeatureAdminController {
    private final FeatureAdminService features;

    /** @return every Gym and Insights feature */
    @GetMapping
    @Operation(
            summary = "List the organisation's feature switches",
            extensions = {
                @Extension(
                        name = "x-ai-tool",
                        properties = {
                            @ExtensionProperty(name = "kind", value = "read"),
                            @ExtensionProperty(name = "confirm", value = "false"),
                            @ExtensionProperty(
                                    name = "summary",
                                    value = "List Gym and Insights features, entitlement, scope and needs")
                        })
            })
    public ResponseEntity<List<FeatureSettingView>> list() {
        return ResponseEntity.ok(features.list());
    }

    /**
     * @param feature wire name
     * @param command the new scope
     * @return the row after the write
     */
    @PutMapping("/{feature}")
    @Operation(
            summary = "Switch one feature on or off",
            extensions = {
                @Extension(
                        name = "x-ai-tool",
                        properties = {
                            @ExtensionProperty(name = "kind", value = "write"),
                            @ExtensionProperty(name = "confirm", value = "true"),
                            @ExtensionProperty(name = "summary", value = "Change one feature switch")
                        })
            })
    public ResponseEntity<FeatureSettingView> update(
            @PathVariable String feature, @Valid @RequestBody UpdateFeatureCommand command) {
        return ResponseEntity.ok(features.update(feature, command));
    }

    /**
     * @param command essentials or complete
     * @return the change list
     */
    @PostMapping("/preset")
    @Operation(
            summary = "Preview or apply a feature preset",
            extensions = {
                @Extension(
                        name = "x-ai-tool",
                        properties = {
                            @ExtensionProperty(name = "kind", value = "write"),
                            @ExtensionProperty(name = "confirm", value = "true"),
                            @ExtensionProperty(
                                    name = "summary",
                                    value = "Preview or apply the Essentials or Complete preset")
                        })
            })
    public ResponseEntity<PresetResult> preset(@Valid @RequestBody ApplyPresetCommand command) {
        return ResponseEntity.ok(features.applyPreset(command));
    }
}

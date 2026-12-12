package com.bjjeire.api.staff;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.staff.StaffCommands.RegisterPasskeyCommand;
import com.bjjeire.api.staff.StaffDtos.PasskeyOptionsDto;
import com.bjjeire.api.staff.StaffDtos.StaffMeDto;
import com.bjjeire.api.staff.StaffDtos.StaffPasskeyDto;
import com.bjjeire.api.web.ApiProblems;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in staff member and their passkeys. Any staff token; devices need a staff login, not support access. */
@Tag(name = "Staff")
@SecurityRequirement(name = "BearerAuth")
@RestController
@Profile("!seeder")
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.STAFF_ME)
public class StaffMeController {
    private final StaffMeService meService;

    @GetMapping
    @Operation(summary = "Who is signed in", description = "The role and locations as they stand now.")
    public ResponseEntity<StaffMeDto> getStaffMe() {
        return ResponseEntity.ok(meService.me());
    }

    @PostMapping("/passkey/options")
    @Operation(
            summary = "Start registering a passkey",
            description = "Options for navigator.credentials.create. Answer within 5 minutes.")
    public ResponseEntity<PasskeyOptionsDto> startStaffPasskeyRegistration() {
        return ResponseEntity.ok(meService.registrationOptions());
    }

    @PostMapping("/passkey")
    @Operation(summary = "Register a passkey", description = "400 when the answer does not verify.")
    public ResponseEntity<StaffPasskeyDto> registerStaffPasskey(@RequestBody @Valid RegisterPasskeyCommand command) {
        StaffPasskeyDto saved = meService.registerPasskey(command.ceremonyId(), command.credential(), command.label());
        return ResponseEntity.created(URI.create(ApiRoutes.STAFF_ME + "/passkey/" + saved.id()))
                .body(saved);
    }

    @DeleteMapping("/passkey/{id}")
    @Operation(summary = "Remove one of my passkeys")
    public ResponseEntity<Void> removeStaffPasskey(@PathVariable @ValidObjectId String id) {
        if (!meService.removePasskey(id)) {
            throw ApiProblems.notFound();
        }
        return ResponseEntity.noContent().build();
    }
}

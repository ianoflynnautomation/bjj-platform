package com.bjjeire.api.account;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The organiser's account tools (User Story 7, research R8). Every route needs the writer scope; {@code SecurityConfig}
 * puts that rule above the account holder's. There is no route that changes an account (FR-030).
 */
@Tag(name = "Account administration")
@SecurityRequirement(name = "BearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(AccountAdminController.ADMIN)
public class AccountAdminController {
    static final String ADMIN = ApiRoutes.ACCOUNT + "/admin";
    private static final String PROBLEM = "application/problem+json";

    private final AccountAdminService accountAdminService;

    @GetMapping
    @Operation(
            summary = "Find an account by its email",
            description = "The whole email only: letter case and surrounding spaces are ignored, nothing else. A"
                    + " partial email or a name finds nothing (404). Returns the basic details, competitor details,"
                    + " competition sign-ups and linked merch orders.")
    @ApiResponse(responseCode = "200", description = "The account")
    @ApiResponse(
            responseCode = "404",
            description = "No account has that email",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<AdminAccountDto> findAccount(@RequestParam String email) {
        return ResponseEntity.ok(accountAdminService.findByEmail(email));
    }

    @DeleteMapping("/{id}")
    @Operation(
            summary = "Delete an account on its holder's request",
            description = "The same rules and results as the holder's own deletion: the account, its details and its"
                    + " sign-in are erased, its merch orders released, and the deletion recorded as made by the"
                    + " organiser. Returns 409 account-deletion-blocked while a competition sign-up is awaiting payment"
                    + " or confirmed in a competition that has not finished. A second delete is 404.")
    @ApiResponse(responseCode = "204", description = "The account is deleted")
    @ApiResponse(responseCode = "404", description = "No such account", content = @Content(mediaType = PROBLEM))
    @ApiResponse(
            responseCode = "409",
            description = "account-deletion-blocked: the holder has an open sign-up",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<Void> deleteAccount(@PathVariable @ValidObjectId String id) {
        accountAdminService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

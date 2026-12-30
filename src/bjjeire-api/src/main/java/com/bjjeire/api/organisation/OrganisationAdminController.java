package com.bjjeire.api.organisation;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.organisation.LocationCommands.CloseLocationCommand;
import com.bjjeire.api.organisation.LocationCommands.CreateLocationCommand;
import com.bjjeire.api.organisation.LocationCommands.UpdateLocationCommand;
import com.bjjeire.api.organisation.OrganisationDtos.LocationDto;
import com.bjjeire.api.organisation.OrganisationDtos.OrganisationAdminDto;
import com.bjjeire.api.organisation.PaymentDtos.OnboardingCommand;
import com.bjjeire.api.organisation.PaymentDtos.OnboardingLinkDto;
import com.bjjeire.api.organisation.PaymentDtos.PaymentSettingsDto;
import com.bjjeire.api.organisation.PaymentDtos.SwitchPaymentModeCommand;
import com.bjjeire.api.web.ApiProblems;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The owner's organisation settings and locations. Every route needs the writer scope until the staff slice;
 * {@code SecurityConfig} enforces it.
 */
@Tag(name = "Organisation administration")
@SecurityRequirement(name = "BearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(OrganisationAdminController.ADMIN)
public class OrganisationAdminController {
    static final String ADMIN = ApiRoutes.ORGANISATION + "/admin";
    private static final String LOCATIONS = ADMIN + "/location";

    private final OrganisationService organisationService;
    private final PaymentSettingsService paymentSettingsService;

    @GetMapping
    @Operation(summary = "The organisation's settings, including its payment mode")
    public ResponseEntity<OrganisationAdminDto> getOrganisationForAdmin() {
        return organisationService.getAdmin().map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }

    @PutMapping
    @Operation(
            summary = "Update the organisation's public details",
            description = "Changes the name, logo, favicon and contact email. The slug and the payment mode stay as"
                    + " they are. A logo or favicon must be an https address. Send the version from the last read; a"
                    + " missing version is 400, and a stale one is 409: reload and retry.")
    public ResponseEntity<OrganisationAdminDto> updateOrganisation(
            @RequestBody @Valid UpdateOrganisationCommand command) {
        return organisationService.update(command).map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }

    @PutMapping("/financial-year-end")
    @Operation(
            summary = "Set the organisation's financial year end",
            description = "The revenue forecast runs to this day. Until it is set, the year ends on 31 December. A day"
                    + " the month does not have every year (29 February) is 400. Send the version from the last read;"
                    + " a stale one is 409.")
    public ResponseEntity<OrganisationAdminDto> updateFinancialYearEnd(
            @RequestBody @Valid FinancialYearEndCommand command) {
        return organisationService
                .updateFinancialYearEnd(command)
                .map(ResponseEntity::ok)
                .orElseThrow(ApiProblems::notFound);
    }

    @GetMapping("/location")
    @Operation(summary = "List the organisation's locations, open and closed")
    public ResponseEntity<PagedResponse<LocationDto>> listLocations(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ResponseEntity.ok(organisationService.listLocations(new PaginationRequest(page, pageSize), LOCATIONS));
    }

    @PostMapping("/location")
    @Operation(
            summary = "Add a location",
            description = "The name is unique for this organisation, ignoring case. A country that is not an ISO"
                    + " 3166-1 alpha-2 code, a time zone that is not an IANA id, or a currency that is not ISO 4217"
                    + " with two decimal places is 400. The same name again is 409. Not safe to retry: a second"
                    + " create with a new name inserts again.")
    public ResponseEntity<LocationDto> createLocation(@RequestBody @Valid CreateLocationCommand command) {
        LocationDto created = organisationService.createLocation(command);
        return ResponseEntity.created(URI.create(LOCATIONS + "/" + created.id()))
                .body(created);
    }

    @PutMapping("/location/{id}")
    @Operation(
            summary = "Replace a location",
            description = "Send the full location and the version from the last read. A missing version is 400, and a"
                    + " stale one is 409. A closed location can be edited; it stays closed until it is not.")
    public ResponseEntity<LocationDto> updateLocation(
            @PathVariable @ValidObjectId String id, @RequestBody @Valid UpdateLocationCommand command) {
        return organisationService
                .updateLocation(id, command)
                .map(ResponseEntity::ok)
                .orElseThrow(ApiProblems::notFound);
    }

    @PostMapping("/location/{id}/close")
    @Operation(
            summary = "Close a location",
            description = "Past competitions and orders stay. A competition still to come, or a paid order that has"
                    + " not been sent, is 409 location-in-use. Closing a location that is already closed is 409. A"
                    + " stale version is 409.")
    public ResponseEntity<LocationDto> closeLocation(
            @PathVariable @ValidObjectId String id, @RequestBody @Valid CloseLocationCommand command) {
        return organisationService
                .closeLocation(id, command)
                .map(ResponseEntity::ok)
                .orElseThrow(ApiProblems::notFound);
    }

    @GetMapping("/payments")
    @Operation(
            summary = "Where the organisation's takings are paid, and the platform fee",
            description = "The payment mode, the platform fee in basis points (0 is 0%), the central account and one"
                    + " entry per location. A payee whose Stripe onboarding started is PENDING until Stripe reports it"
                    + " can take charges; this read asks Stripe and connects it then. sellingBlocked marks a location"
                    + " that cannot sell until its account is connected.")
    public ResponseEntity<PaymentSettingsDto> getPaymentSettings() {
        return paymentSettingsService.get().map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }

    @PostMapping("/payments/onboarding")
    @Operation(
            summary = "Start or resume Stripe onboarding for a payment account",
            description =
                    "Without locationId, the organisation's central account; with it, that location's own. Returns"
                            + " Stripe's single-use onboarding address, which comes back to /admin/payments. Creates the"
                            + " Stripe account once and reuses it, so it is safe to retry. An account already connected is 409."
                            + " Stripe unreachable is 502 payment-unavailable; Stripe refusing is 502"
                            + " payment-setup-refused.")
    public ResponseEntity<OnboardingLinkDto> startPaymentOnboarding(
            @RequestBody(required = false) @Valid OnboardingCommand command) {
        return ResponseEntity.ok(paymentSettingsService.startOnboarding(command));
    }

    @PutMapping("/payments/mode")
    @Operation(
            summary = "Switch between one central account and an account per location",
            description = "confirm must be true, or 400 with field Confirm. Send the organisation's version from the"
                    + " last read; a stale one is 409. Payments already taken stay with the account that received"
                    + " them, and are refunded from it.")
    public ResponseEntity<PaymentSettingsDto> switchPaymentMode(@RequestBody @Valid SwitchPaymentModeCommand command) {
        return paymentSettingsService
                .switchMode(command)
                .map(ResponseEntity::ok)
                .orElseThrow(ApiProblems::notFound);
    }
}

package com.bjjeire.api.order;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.web.ApiProblems;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The signed-in holder's merch orders (accounts User Story 2, ADR-0019). Every route needs an account token and acts on
 * the caller's own orders only: any other order answers 404, as an unknown id does (#7010). Merch must be on.
 */
@Tag(name = "Account orders")
@SecurityRequirement(name = "BearerAuth")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.ACCOUNT_ORDERS)
public class AccountOrderController {
    private static final String PROBLEM = "application/problem+json";

    private final OrderService orderService;

    @GetMapping
    @Operation(
            summary = "List your orders",
            description = "Every order linked to your account, newest first, with canResumePayment while an unpaid"
                    + " order's hold lasts.")
    public ResponseEntity<PagedResponse<AccountOrderSummaryDto>> listOwnOrders(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ResponseEntity.ok(orderService.listForAccount(
                AccountIdentity.from(jwt), new PaginationRequest(page, pageSize), ApiRoutes.ACCOUNT_ORDERS));
    }

    @GetMapping("/{id}")
    @Operation(
            summary = "Get one of your orders",
            description = "Its items, amounts, delivery details, status, tracking reference and any refund.")
    @ApiResponse(responseCode = "200", description = "The order")
    @ApiResponse(
            responseCode = "404",
            description = "No order with this id is linked to your account",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<AccountOrderDto> getOwnOrder(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt, @PathVariable @ValidObjectId String id) {
        return orderService
                .getForAccount(id, AccountIdentity.from(jwt))
                .map(ResponseEntity::ok)
                .orElseThrow(ApiProblems::notFound);
    }

    @PostMapping("/{id}/checkout")
    @Operation(
            summary = "Return to payment",
            description = "The order's open Stripe Checkout page again, while its hold lasts. 409 hold-expired once the"
                    + " hold ended, and 409 payment-received when Stripe already has the money.")
    @ApiResponse(responseCode = "200", description = "The open Checkout page")
    @ApiResponse(
            responseCode = "404",
            description = "No order with this id is linked to your account",
            content = @Content(mediaType = PROBLEM))
    @ApiResponse(
            responseCode = "409",
            description = "hold-expired or payment-received",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<OrderCheckoutDto> resumeOwnCheckout(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt, @PathVariable @ValidObjectId String id) {
        return ResponseEntity.ok(orderService.resumeForAccount(id, AccountIdentity.from(jwt)));
    }
}

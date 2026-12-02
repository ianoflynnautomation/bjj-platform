package com.bjjeire.api.order;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.web.ApiProblems;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
 * The organiser's orders (User Story 5) and the sales dashboard (User Story 6). Every route needs the writer scope;
 * {@code SecurityConfig} enforces it.
 */
@Tag(name = "BJJ Éire merch order administration")
@SecurityRequirement(name = "BearerAuth")
@RestController
@RequiredArgsConstructor
@RequestMapping(OrderAdminController.ADMIN)
public class OrderAdminController {
    static final String ADMIN = ApiRoutes.ORDER + "/admin";

    private static final ZoneId IRELAND = ZoneId.of("Europe/Dublin");
    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final OrderAdminService orderAdminService;
    private final DashboardService dashboardService;
    private final Clock clock;

    @GetMapping
    @Operation(
            summary = "List orders, newest first",
            description = "Every status unless status is given, and any refund unless refundStatus is given (repeat it"
                    + " for several: refundStatus=PENDING&refundStatus=FAILED lists the refunds still to settle). Each"
                    + " row has the items and sizes, the amounts, the shopper's email and delivery address, and where"
                    + " the payment, refund and dispatch stand. Add format=csv for every matching order as a CSV"
                    + " download.")
    public ResponseEntity<PagedResponse<AdminOrderDto>> listOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) List<OrderRefundStatus> refundStatus,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ResponseEntity.ok(
                orderAdminService.list(status, refundStatus, new PaginationRequest(page, pageSize), ADMIN));
    }

    @GetMapping("/summary")
    @Operation(
            summary = "Count what the shop has waiting for the organiser",
            description = "awaitingDispatch is the total of status=CONFIRMED (paid, not yet sent); unsettledRefunds is"
                    + " the total of refundStatus=PENDING&refundStatus=FAILED. Zero when nothing waits.")
    public ResponseEntity<OrderAdminSummaryDto> getOrderSummary() {
        return ResponseEntity.ok(orderAdminService.summary());
    }

    @GetMapping(params = "format=csv", produces = "text/csv")
    @Operation(
            summary = "Export orders as CSV",
            description = "Every matching order, newest first, named order-<Irish date>.csv. A value a spreadsheet"
                    + " would run as a formula starts with an apostrophe.")
    public ResponseEntity<String> exportOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) List<OrderRefundStatus> refundStatus) {
        String filename = "order-" + LocalDate.now(clock.withZone(IRELAND)) + ".csv";
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(filename)
                                .build()
                                .toString())
                .body(orderAdminService.exportCsv(status, refundStatus));
    }

    @PostMapping("/{id}/dispatch")
    @Operation(
            summary = "Mark a paid order dispatched",
            description = "Mails the shopper, with the tracking reference if one is given (at most 100 characters)."
                    + " An order that is not paid and waiting is 409 order-not-confirmed. Dispatching a dispatched"
                    + " order returns it unchanged.")
    public ResponseEntity<AdminOrderDto> dispatchOrder(
            @PathVariable @ValidObjectId String id, @RequestBody(required = false) @Valid DispatchCommand command) {
        return orderAdminService.dispatch(id, command).map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }

    @PostMapping("/{id}/refund")
    @Operation(
            summary = "Cancel an order with a full refund",
            description = "Refunds the full amount to the original payment method and mails the shopper once it"
                    + " completes. An order not yet sent gets its stock back. A dispatched order needs"
                    + " confirmDispatched: true (409 dispatched-needs-confirmation otherwise) and keeps its stock out."
                    + " An unpaid order is 409 order-not-refundable. A refund Stripe could not complete shows as"
                    + " refund.status FAILED; asking again retries it. A completed or pending refund is returned"
                    + " unchanged.")
    public ResponseEntity<AdminOrderDto> refundOrder(
            @PathVariable @ValidObjectId String id, @RequestBody(required = false) RefundCommand command) {
        return orderAdminService.refund(id, command).map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }

    @GetMapping("/dashboard")
    @Operation(
            summary = "Sales and stock for a period",
            description = "Orders paid in the period, the money they took (delivery included), refunds completed in it"
                    + " and the net; units and money per product and size, best sellers first; and the stock left of"
                    + " every product size, with sizes at or below lowStockLevel marked low and none left marked"
                    + " soldOut. Periods are whole Irish days ending today; TODAY when none is given. CUSTOM needs from and to (ISO dates, to"
                    + " included); without both, with from after to, or outside 2000-01-01 to today, it is 400. An order counts when it was paid"
                    + " and its refund when the refund completed, as the orders list shows them.")
    public ResponseEntity<DashboardDto> getDashboard(
            @RequestParam(defaultValue = "TODAY") DashboardPeriod period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(dashboardService.dashboard(period, from, to));
    }

    @GetMapping("/settings")
    @Operation(summary = "Get the shop's settings: the flat delivery fee")
    public ResponseEntity<ShopSettingsDto> getSettings() {
        return ResponseEntity.ok(orderAdminService.getSettings());
    }

    @PutMapping("/settings")
    @Operation(
            summary = "Set the flat delivery fee",
            description = "0 to 5000 cents. Applies to orders made from now on. Send the version from the last read; a"
                    + " stale one is 409.")
    public ResponseEntity<ShopSettingsDto> updateSettings(@RequestBody @Valid ShopSettingsCommand command) {
        return ResponseEntity.ok(orderAdminService.updateSettings(command));
    }
}

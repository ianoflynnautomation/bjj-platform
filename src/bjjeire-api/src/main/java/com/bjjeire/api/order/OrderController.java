package com.bjjeire.api.order;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.config.ClientIps;
import com.bjjeire.api.web.ApiProblems;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Checkout, for guests and account holders (shop User Story 3, ADR-0016, ADR-0019). An order is never read here: a
 * signed-out shopper learns its number and payment state from {@code checkout-status}, and reads it in the account it
 * is linked to ({@code AccountOrderController}).
 */
@Tag(name = "BJJ Éire merch orders")
@RestController
@RequestMapping(ApiRoutes.ORDER)
public class OrderController {
    private static final String PROBLEM = "application/problem+json";

    private final OrderService orderService;
    private final BjjEireProperties properties;

    public OrderController(OrderService orderService, BjjEireProperties properties) {
        this.orderService = orderService;
        this.properties = properties;
    }

    @GetMapping("/delivery")
    @Operation(
            summary = "Get the delivery fee",
            description = "One flat fee per order, in euro cents, and where BJJ Éire delivers: IE and GB-NIR"
                    + " (Northern Ireland).")
    public ResponseEntity<ShopDeliveryDto> getDelivery() {
        return ResponseEntity.ok(orderService.getDelivery());
    }

    @PostMapping
    @Operation(
            summary = "Start a checkout",
            description = "Holds the stock of every line for 30 minutes and returns a Stripe Checkout page for the"
                    + " items plus delivery, at the shop's own prices. No account is needed. With an account token the"
                    + " order belongs to that account from now on and goes to its verified email; the body's email is"
                    + " then ignored. A token that is present but not valid answers 401, and the organiser's 403: it"
                    + " is never treated as a guest. Each line names the price the shopper saw and the body names the"
                    + " delivery fee they saw; if either changed, nothing is held and 409 basket-changed lists what"
                    + " changed. Not idempotent: each call makes a new order.")
    @ApiResponse(responseCode = "201", description = "The stock is held; send the shopper to checkoutUrl")
    @ApiResponse(
            responseCode = "400",
            description = "Validation failed, such as a quantity of 0, a missing email or a malformed Eircode",
            content = @Content(mediaType = PROBLEM))
    @ApiResponse(
            responseCode = "401",
            description = "A bearer token was sent and is not valid",
            content = @Content(mediaType = PROBLEM))
    @ApiResponse(
            responseCode = "409",
            description = "basket-changed (with lines[] and nowDeliveryCents), size-sold-out, basket-too-large,"
                    + " too-many-unpaid or delivery-not-available. Nothing was charged",
            content = @Content(mediaType = PROBLEM))
    @ApiResponse(
            responseCode = "502",
            description = "payment-unavailable: Stripe could not be reached; the stock was released",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<OrderCheckoutDto> createOrder(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @RequestBody @Valid CreateOrderCommand command,
            HttpServletRequest request) {
        String clientIp =
                ClientIps.resolve(request, null, properties.rateLimit().trustedProxyAddresses());
        // SecurityConfig lets through no token or an account token only, so a Jwt here is an account holder's.
        AccountIdentity account = jwt == null ? null : AccountIdentity.from(jwt);
        OrderCheckoutDto checkout = orderService.create(command, clientIp, account);
        return ResponseEntity.created(URI.create(ApiRoutes.ACCOUNT_ORDERS + "/" + checkout.orderId()))
                .body(checkout);
    }

    @GetMapping("/checkout-status")
    @Operation(
            summary = "Get a checkout's payment state",
            description = "For the page Stripe returns to: the order number and AWAITING_PAYMENT, CONFIRMED or"
                    + " NOT_PAID, by the Stripe Checkout session id in the return address. No personal data. 404 for"
                    + " an unknown session, or one whose order was made more than 24 hours ago.")
    @ApiResponse(responseCode = "200", description = "The order number and payment state")
    @ApiResponse(
            responseCode = "404",
            description = "Unknown session, or older than 24 hours",
            content = @Content(mediaType = PROBLEM))
    public ResponseEntity<CheckoutStatusDto> getCheckoutStatus(
            @Parameter(description = "The Stripe Checkout session id") @RequestParam(name = "session") String session) {
        return orderService.checkoutStatus(session).map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }
}

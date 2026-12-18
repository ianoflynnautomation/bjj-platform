package com.bjjeire.api.billing;

import com.bjjeire.api.billing.BillingDtos.ApplyDiscountCommand;
import com.bjjeire.api.billing.BillingDtos.BillingHistoryDto;
import com.bjjeire.api.billing.BillingDtos.BillingRefundCommand;
import com.bjjeire.api.billing.BillingDtos.BillingRefundDto;
import com.bjjeire.api.billing.BillingDtos.BillingSettingsDto;
import com.bjjeire.api.billing.BillingDtos.DiscountDto;
import com.bjjeire.api.billing.BillingDtos.MembershipDiscountsDto;
import com.bjjeire.api.billing.BillingDtos.SaveBillingSettingsCommand;
import com.bjjeire.api.billing.BillingDtos.SaveDiscountCommand;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Staff billing (spec 010 slice S6). A member's history needs {@code MONEY_FIGURES}, a refund {@code REFUND}, discounts
 * {@code PLAN_MANAGE}, and the location's billing rules the owner (security configuration).
 */
@RestController
@RequestMapping(ApiRoutes.BILLING + "/admin")
@SecurityRequirement(name = "BearerAuth")
public class BillingAdminController {
    private final BillingService billing;

    /** @param billing gym billing */
    public BillingAdminController(BillingService billing) {
        this.billing = billing;
    }

    /** @param memberId the member @return every invoice, payment, refund, discount and failed attempt */
    @GetMapping("/member/{memberId}")
    @AiTool(kind = "read", summary = "Read a member's billing history")
    public BillingHistoryDto history(@PathVariable @ValidObjectId String memberId) {
        return billing.history(memberId);
    }

    /** @param paymentId the payment @param command how much and why @return the refund */
    @PostMapping("/payment/{paymentId}/refund")
    @AiTool(kind = "write", confirm = true, summary = "Refund part or all of a payment")
    public ResponseEntity<BillingRefundDto> refund(
            @PathVariable @ValidObjectId String paymentId, @Valid @RequestBody BillingRefundCommand command) {
        BillingRefundDto refund = billing.refund(paymentId, command);
        return ResponseEntity.created(URI.create(ApiRoutes.BILLING + "/admin/payment/" + paymentId + "/refund"))
                .body(refund);
    }

    /** @return every discount, by name */
    @GetMapping("/discount")
    @AiTool(kind = "read", summary = "List discounts")
    public List<DiscountDto> discounts() {
        return billing.discounts();
    }

    /** @param command the discount @return it, stored */
    @PostMapping("/discount")
    @AiTool(kind = "write", confirm = true, summary = "Create a discount")
    public ResponseEntity<DiscountDto> createDiscount(@Valid @RequestBody SaveDiscountCommand command) {
        DiscountDto created = billing.createDiscount(command);
        return ResponseEntity.created(URI.create(ApiRoutes.BILLING + "/admin/discount/" + created.id()))
                .body(created);
    }

    /** @param id the discount @param command the whole discount and its version @return it, stored */
    @PutMapping("/discount/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Change a discount")
    public DiscountDto updateDiscount(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody SaveDiscountCommand command) {
        return billing.updateDiscount(id, command);
    }

    /** @param membershipId the membership @param command the discount @return what it now takes each period */
    @PostMapping("/membership/{membershipId}/discount")
    @AiTool(kind = "write", confirm = true, summary = "Apply a discount to a membership")
    public MembershipDiscountsDto applyDiscount(
            @PathVariable @ValidObjectId String membershipId, @Valid @RequestBody ApplyDiscountCommand command) {
        return billing.applyDiscount(membershipId, command);
    }

    /** @param locationId the location @return its billing rules */
    @GetMapping("/settings/{locationId}")
    @AiTool(kind = "read", summary = "Read a location's billing rules")
    public BillingSettingsDto settings(@PathVariable @ValidObjectId String locationId) {
        return billing.settings(locationId);
    }

    /** @param locationId the location @param command tax, retries and methods @return the rules, stored */
    @PutMapping("/settings/{locationId}")
    @AiTool(kind = "write", confirm = true, summary = "Change a location's billing rules")
    public BillingSettingsDto saveSettings(
            @PathVariable @ValidObjectId String locationId, @Valid @RequestBody SaveBillingSettingsCommand command) {
        return billing.saveSettings(locationId, command);
    }
}

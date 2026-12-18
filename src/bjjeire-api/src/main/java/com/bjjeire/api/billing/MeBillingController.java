package com.bjjeire.api.billing;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.billing.BillingDtos.HostedPageDto;
import com.bjjeire.api.billing.BillingDtos.MyBillingDto;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in payer's billing: invoices, payments, a new payment method, and paying an invoice now. */
@RestController
@SecurityRequirement(name = "BearerAuth")
public class MeBillingController {
    private final BillingService billing;

    /** @param billing gym billing */
    public MeBillingController(BillingService billing) {
        this.billing = billing;
    }

    /** @param jwt the account token @return what they pay for; empty when they pay for no one */
    @GetMapping(ApiRoutes.ME_BILLING)
    @AiTool(kind = "read", summary = "Read the signed-in payer's invoices and payments")
    public MyBillingDto mine(@AuthenticationPrincipal Jwt jwt) {
        return billing.mine(AccountIdentity.from(jwt).subject());
    }

    /** @param jwt the account token @return the hosted page to save a new method on */
    @PostMapping(ApiRoutes.ME_BILLING + "/payment-method")
    @AiTool(kind = "write", summary = "Start saving a new payment method")
    public HostedPageDto paymentMethod(@AuthenticationPrincipal Jwt jwt) {
        return billing.updateMyPaymentMethod(AccountIdentity.from(jwt).subject());
    }

    /** @param jwt the account token @param invoiceId one of their unpaid invoices @return the hosted page */
    @PostMapping(ApiRoutes.ME_BILLING + "/invoice/{invoiceId}/pay")
    @AiTool(kind = "write", summary = "Pay an unpaid invoice now")
    public HostedPageDto pay(@AuthenticationPrincipal Jwt jwt, @PathVariable @ValidObjectId String invoiceId) {
        return billing.payMyInvoice(AccountIdentity.from(jwt).subject(), invoiceId);
    }
}

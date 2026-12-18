package com.bjjeire.api.membership;

import java.util.List;

/**
 * What joining stored, and where the payer saves a payment method.
 *
 * @param invoiceId the first period's invoice; null when nothing is due yet (a trial)
 * @param setupUrl the processor's hosted page; the first charge is made once the method is saved there
 */
public record JoinResultDto(
        String payerId, List<String> memberIds, List<String> membershipIds, String invoiceId, String setupUrl) {}

package com.bjjeire.api.registration;

/**
 * What BJJ Éire competitions have waiting for the organiser, for the admin overview (#8003). Each count is the total of
 * the list filtered the same way.
 *
 * @param openForSignUp competitions taking sign-ups now: {@code GET /bjjeire-competition/admin?openForSignUp=true}
 * @param awaitingPayment sign-ups in any competition not yet paid: {@code GET
 *     /bjjeire-competition/admin/registration?status=AWAITING_PAYMENT}
 */
public record BjjEireCompetitionAdminSummaryDto(long openForSignUp, long awaitingPayment) {}

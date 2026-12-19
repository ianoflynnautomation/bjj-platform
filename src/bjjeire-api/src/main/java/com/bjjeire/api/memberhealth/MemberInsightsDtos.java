package com.bjjeire.api.memberhealth;

import java.time.LocalDate;
import java.util.List;

/** Member insights' wire shape (spec 010 slice S12). Staff with {@code INSIGHTS_VIEW} only; never in a member route. */
public final class MemberInsightsDtos {
    private MemberInsightsDtos() {}

    /**
     * Members' health labels at the caller's locations.
     *
     * @param computedOn the latest run's day; absent before the first run
     * @param locationIds the locations covered
     * @param counts over every adult member covered, whatever the filter
     * @param members the labelled and opted-out members, drifting first, then by name
     */
    public record MemberInsightsDto(
            LocalDate computedOn,
            List<String> locationIds,
            MemberInsightsCountsDto counts,
            List<MemberHealthRowDto> members) {}

    /**
     * How many members carry each label.
     *
     * @param thriving labelled thriving
     * @param steady labelled steady
     * @param drifting labelled drifting
     * @param optedOut opted out: no label
     */
    public record MemberInsightsCountsDto(int thriving, int steady, int drifting, int optedOut) {}

    /**
     * One member's label.
     *
     * @param memberId the member
     * @param name their name
     * @param locationId their home location
     * @param label {@code thriving}, {@code steady} or {@code drifting}; absent when they opted out
     * @param optedOut whether they opted out; then nothing else about their health is shown
     * @param reasons why, attendance first; empty when opted out
     * @param computedOn the run's day
     */
    public record MemberHealthRowDto(
            String memberId,
            String name,
            String locationId,
            String label,
            boolean optedOut,
            List<HealthReasonDto> reasons,
            LocalDate computedOn) {}

    /**
     * One reason.
     *
     * @param code {@code attendanceDown}, {@code attendanceUsual}, {@code attendanceUp}, {@code missedBookings},
     *     {@code failedPayments}, {@code frozen}, {@code noRecentPromotion}, {@code promotionReady}, {@code streak} or
     *     {@code longTenure}
     * @param value the member's figure: check-ins a week, a count, or weeks
     * @param usual what it is compared with: their usual check-ins a week, or the organisation's usual weeks between
     *     promotions
     */
    public record HealthReasonDto(String code, Double value, Double usual) {}

    /**
     * One member's health view.
     *
     * @param memberId the member
     * @param name their name
     * @param locationId their home location
     * @param label absent when they opted out
     * @param optedOut whether they opted out
     * @param reasons why
     * @param computedOn the run's day
     * @param history each day the label changed, oldest first, over the last 26 weeks; empty when opted out
     * @param draft for a drifting member only: a message staff may send themselves. Nothing is sent from here
     */
    public record MemberHealthDto(
            String memberId,
            String name,
            String locationId,
            String label,
            boolean optedOut,
            List<HealthReasonDto> reasons,
            LocalDate computedOn,
            List<HealthHistoryDto> history,
            HealthDraftDto draft) {}

    /**
     * A label from a given day.
     *
     * @param on the day it was first given
     * @param label the label
     */
    public record HealthHistoryDto(LocalDate on, String label) {}

    /**
     * A drafted personal message (umbrella FR-074).
     *
     * @param source {@code template} until the member insights agent drafts it (slice S13)
     * @param text the message
     */
    public record HealthDraftDto(String source, String text) {}

    /**
     * How well the labels work (#9323).
     *
     * @param from the first day a label counts: 180 days ago
     * @param to the last: 90 days ago, so each member has had 90 days since
     * @param labelledDrifting members labelled drifting at any time in that window, at the locations covered
     * @param cancelled those of them with a membership cancelled within 90 days of their first drifting day in it
     */
    public record MemberInsightsLookBackDto(LocalDate from, LocalDate to, int labelledDrifting, int cancelled) {}
}

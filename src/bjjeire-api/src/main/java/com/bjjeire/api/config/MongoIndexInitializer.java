package com.bjjeire.api.config;

import com.bjjeire.api.access.AccessEvent;
import com.bjjeire.api.account.Account;
import com.bjjeire.api.account.DeletedAccount;
import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.attendance.CheckInPoint;
import com.bjjeire.api.attendance.MemberCode;
import com.bjjeire.api.belt.BeltSystem;
import com.bjjeire.api.belt.CurriculumItem;
import com.bjjeire.api.belt.CurriculumSignOff;
import com.bjjeire.api.belt.MemberRank;
import com.bjjeire.api.belt.Promotion;
import com.bjjeire.api.belt.RankRequirement;
import com.bjjeire.api.billing.Discount;
import com.bjjeire.api.billing.Invoice;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.billing.Refund;
import com.bjjeire.api.booking.Booking;
import com.bjjeire.api.booking.PrivateSlot;
import com.bjjeire.api.competition.AcademyNames;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.feature.FeatureSetting;
import com.bjjeire.api.forecast.Forecast;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.memberapp.NotificationPreference;
import com.bjjeire.api.memberapp.PushSubscription;
import com.bjjeire.api.memberhealth.MemberHealth;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.metrics.MetricRollup;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderStripeEvent;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.pos.PosItem;
import com.bjjeire.api.pos.PosReader;
import com.bjjeire.api.pos.Sale;
import com.bjjeire.api.pos.TillDay;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.registration.CompetitionRegistration;
import com.bjjeire.api.registration.StripeEvent;
import com.bjjeire.api.staff.StaffCeremony;
import com.bjjeire.api.staff.StaffCredential;
import com.bjjeire.api.staff.StaffLink;
import com.bjjeire.api.staff.StaffLogin;
import com.bjjeire.api.staff.StaffSession;
import com.bjjeire.api.staff.SupportGrant;
import com.bjjeire.api.timetable.ClassSession;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.mongodb.core.schema.JsonSchemaObject;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@Order(1)
public class MongoIndexInitializer implements ApplicationRunner {
    private static final Duration EXPIRE_AT_STORED_DATE = Duration.ZERO;

    /**
     * Collections from before ADR-0015 (research R4) and ADR-0019 (specs/004-accounts-order-history research R1),
     * dropped at startup. Nothing was live, so none is migrated. Remove one release after each rename, together with
     * {@link #dropLegacyCollections()}.
     */
    /** Sign-up indexes on {@code competitorId}, from before ADR-0019. Dropped at startup, before the renamed ones. */
    static final List<String> RETIRED_COMPETITOR_REGISTRATION_INDEXES = List.of(
            "ux_registration_active_competitor_division", "ux_registration_unpaid_slot", "ix_registration_competitor");

    static final List<String> LEGACY_COLLECTIONS =
            List.of("Tournament", "TournamentRegistration", "Competitor", "DeletedCompetitor");

    private final MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {

        if (args.containsOption("validate") || args.containsOption("help")) {
            log.info("Skipping index ensure — no-database mode requested");
            return;
        }

        dropLegacyCollections();
        migrate();
        ensureIndexes();
        log.info("All Mongo indexes ensured");
    }

    private void ensureIndexes() {
        ensureFeatureSettingIndexes();
        ensureLocationIndexes();
        ensureStaffIndexes();
        ensureCompetitionIndexes();
        ensureProductIndexes();
        ensureOrderIndexes();
        ensureAccountIndexes();
        ensureRegistrationIndexes();
        ensureGymIndexes();
        ensureAttendanceIndexes();
        ensureBeltIndexes();
        ensureBillingIndexes();
        ensureBookingIndexes();
        ensurePosIndexes();
        ensureMetricIndexes();
        ensureForecastIndexes();
        ensureMemberHealthIndexes();
    }

    /** Slice S12: one health record a member, and the list and dashboard figure by location and label. */
    private void ensureMemberHealthIndexes() {
        ensure(
                MemberHealth.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .named("ux_member_health_member")
                        .unique());
        ensure(
                MemberHealth.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("label", Sort.Direction.ASC)
                        .named("ix_member_health_location_label"));
    }

    /**
     * Booking (spec 010 slice S7): one active booking per person and session or slot, the waitlist in order, a member's
     * bookings, the trial limit per email and location, and a coach's slots.
     */
    private void ensureBookingIndexes() {
        ensure(
                Booking.ENTITY_NAME,
                new Index()
                        .on("activeKey", Sort.Direction.ASC)
                        .named("ux_bookings_active_key")
                        .unique()
                        .partial(PartialIndexFilter.of(
                                Criteria.where("activeKey").exists(true))));
        ensure(
                Booking.ENTITY_NAME,
                new Index()
                        .on("sessionId", Sort.Direction.ASC)
                        .on("state", Sort.Direction.ASC)
                        .on("waitlistedAt", Sort.Direction.ASC)
                        .named("ix_bookings_session_state_waitlisted"));
        ensure(
                Booking.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC)
                        .named("ix_bookings_member_created"));
        ensure(
                Booking.ENTITY_NAME,
                new Index()
                        .on("state", Sort.Direction.ASC)
                        .on("endsAt", Sort.Direction.ASC)
                        .named("ix_bookings_state_ends"));
        ensure(
                Booking.ENTITY_NAME,
                new Index()
                        .on("prospect.emailKey", Sort.Direction.ASC)
                        .on("locationId", Sort.Direction.ASC)
                        .named("ix_bookings_prospect_location")
                        .partial(
                                PartialIndexFilter.of(Criteria.where("prospect").exists(true))));
        ensure(
                PrivateSlot.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("state", Sort.Direction.ASC)
                        .on("startsAt", Sort.Direction.ASC)
                        .named("ix_private_slots_location_state_starts"));
        ensure(
                PrivateSlot.ENTITY_NAME,
                new Index()
                        .on("coachId", Sort.Direction.ASC)
                        .on("startsAt", Sort.Direction.ASC)
                        .named("ix_private_slots_coach_starts"));
    }

    /**
     * Point of sale (spec 010 slice S9): one till day per location and day, a till day's sales, the sale a reader
     * payment belongs to, a location's items, and a reader paired once.
     */
    private void ensurePosIndexes() {
        ensure(
                TillDay.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("day", Sort.Direction.ASC)
                        .named("ux_till_day_location_day")
                        .unique());
        ensure(
                Sale.ENTITY_NAME,
                new Index()
                        .on("tillDayId", Sort.Direction.ASC)
                        .on("at", Sort.Direction.ASC)
                        .named("ix_sale_till_day"));
        ensure(Sale.ENTITY_NAME, new Index().on("paymentId", Sort.Direction.ASC).named("ix_sale_payment"));
        ensure(
                PosItem.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("name", Sort.Direction.ASC)
                        .named("ix_pos_item_location"));
        ensure(
                PosReader.ENTITY_NAME,
                new Index()
                        .on("processorRef", Sort.Direction.ASC)
                        .named("ux_pos_reader_ref")
                        .unique());
    }

    /** The rollup key, and the filters the metric catalogue reads (ADR-0034, spec 010 SC-005). */
    private void ensureForecastIndexes() {
        // Slice S11: one kept forecast a day for each set of locations.
        ensure(
                Forecast.ENTITY_NAME,
                new Index()
                        .on("madeOn", Sort.Direction.ASC)
                        .on("locationKey", Sort.Direction.ASC)
                        .named("ux_forecasts_made_on_locations")
                        .unique());
    }

    private void ensureMetricIndexes() {
        // Slice S10: the S5 key had no grain, so a compacted month would clash with its first day. Retire it first.
        dropObsolete(MetricRollup.ENTITY_NAME, "ux_metric_rollups_key");
        ensure(
                MetricRollup.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("grain", Sort.Direction.ASC)
                        .on("day", Sort.Direction.ASC)
                        .on("metric", Sort.Direction.ASC)
                        .on("dimensions", Sort.Direction.ASC)
                        .named("ux_metric_rollups_grain_key")
                        .unique());
        ensure(
                Membership.ENTITY_NAME,
                new Index()
                        .on("soldAtLocationId", Sort.Direction.ASC)
                        .on("cancelledOn", Sort.Direction.ASC)
                        .named("ix_memberships_location_cancelled"));
        ensure(
                Member.ENTITY_NAME,
                new Index()
                        .on("homeLocationId", Sort.Direction.ASC)
                        .on("state", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.ASC)
                        .named("ix_members_location_state_created"));
        ensure(
                Membership.ENTITY_NAME,
                new Index()
                        .on("soldAtLocationId", Sort.Direction.ASC)
                        .on("state", Sort.Direction.ASC)
                        .on("startsOn", Sort.Direction.ASC)
                        .named("ix_memberships_location_state_starts"));
        ensure(
                Payment.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("status", Sort.Direction.ASC)
                        .on("at", Sort.Direction.ASC)
                        .named("ix_payments_location_status_at"));
    }

    /** Gym billing (spec 010 slice S6, ADR-0033): one invoice per period, the run's queries, the history. */
    private void ensureBillingIndexes() {
        ensure(
                Invoice.ENTITY_NAME,
                new Index()
                        .on("runKey", Sort.Direction.ASC)
                        .named("ux_invoices_run_key")
                        .unique());
        ensure(
                Invoice.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("status", Sort.Direction.ASC)
                        .on("nextAttemptOn", Sort.Direction.ASC)
                        .named("ix_invoices_location_status_next_attempt"));
        ensure(
                Invoice.ENTITY_NAME,
                new Index()
                        .on("status", Sort.Direction.ASC)
                        .on("dueOn", Sort.Direction.ASC)
                        .named("ix_invoices_status_due"));
        ensure(
                Invoice.ENTITY_NAME,
                new Index()
                        .on("payerId", Sort.Direction.ASC)
                        .on("issuedAt", Sort.Direction.ASC)
                        .named("ix_invoices_payer_issued"));
        ensure(
                Invoice.ENTITY_NAME,
                new Index().on("lines.memberId", Sort.Direction.ASC).named("ix_invoices_line_member"));
        ensure(
                Invoice.ENTITY_NAME,
                new Index().on("membershipIds", Sort.Direction.ASC).named("ix_invoices_memberships"));
        ensure(
                Payment.ENTITY_NAME,
                new Index().on("invoiceId", Sort.Direction.ASC).named("ix_payments_invoice"));
        ensure(
                Payment.ENTITY_NAME,
                new Index().on("payerId", Sort.Direction.ASC).named("ix_payments_payer"));
        ensure(
                Refund.ENTITY_NAME,
                new Index().on("paymentId", Sort.Direction.ASC).named("ix_refunds_payment"));
        ensure(
                Discount.ENTITY_NAME,
                new Index()
                        .on("code", Sort.Direction.ASC)
                        .named("ux_discounts_code")
                        .unique()
                        .sparse());
        ensure(
                Payer.ENTITY_NAME,
                new Index()
                        .on("athleteId", Sort.Direction.ASC)
                        .named("ix_payers_athlete")
                        .sparse());
    }

    private void ensureBeltIndexes() {
        ensure(
                BeltSystem.ENTITY_NAME,
                new Index()
                        .on("seedKey", Sort.Direction.ASC)
                        .named("ux_belt_systems_seed_key")
                        .unique()
                        .sparse());
        ensure(
                RankRequirement.ENTITY_NAME,
                new Index()
                        .on("beltSystemId", Sort.Direction.ASC)
                        .on("step.toRank", Sort.Direction.ASC)
                        .on("step.toStripe", Sort.Direction.ASC)
                        .named("ux_rank_requirements_step")
                        .unique());
        ensure(
                CurriculumItem.ENTITY_NAME,
                new Index().on("beltSystemId", Sort.Direction.ASC).named("ix_curriculum_items_system"));
        ensure(
                MemberRank.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .on("beltSystemId", Sort.Direction.ASC)
                        .named("ux_member_ranks_member_system")
                        .unique());
        ensure(
                MemberRank.ENTITY_NAME,
                new Index().on("beltSystemId", Sort.Direction.ASC).named("ix_member_ranks_system"));
        ensure(
                Promotion.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .on("beltSystemId", Sort.Direction.ASC)
                        .on("on", Sort.Direction.ASC)
                        .named("ix_promotions_member_system"));
        ensure(
                Promotion.ENTITY_NAME,
                new Index()
                        .on("supersedes", Sort.Direction.ASC)
                        .named("ux_promotions_supersedes")
                        .unique()
                        .sparse());
        ensure(
                CurriculumSignOff.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .on("curriculumItemId", Sort.Direction.ASC)
                        .named("ux_curriculum_sign_offs_member_item")
                        .unique());
    }

    private void ensureGymIndexes() {
        ensure(
                Member.ENTITY_NAME,
                new Index()
                        .on("email", Sort.Direction.ASC)
                        .named("ux_members_email")
                        .unique()
                        .partial(PartialIndexFilter.of(Criteria.where("email").type(JsonSchemaObject.Type.STRING))));
        ensure(
                Member.ENTITY_NAME,
                new Index()
                        .on("identityKey", Sort.Direction.ASC)
                        .named("ux_members_identity")
                        .unique()
                        .partial(PartialIndexFilter.of(
                                Criteria.where("identityKey").type(JsonSchemaObject.Type.STRING))));
        ensure(
                Member.ENTITY_NAME,
                new Index()
                        .on("athleteId", Sort.Direction.ASC)
                        .named("ux_members_athlete")
                        .unique()
                        .partial(PartialIndexFilter.of(
                                Criteria.where("athleteId").type(JsonSchemaObject.Type.STRING))));
        ensure(
                PushSubscription.ENTITY_NAME,
                new Index()
                        .on("endpoint", Sort.Direction.ASC)
                        .named("ux_push_subscriptions_endpoint")
                        .unique());
        ensure(
                PushSubscription.ENTITY_NAME,
                new Index().on("memberId", Sort.Direction.ASC).named("ix_push_subscriptions_member"));
        ensure(
                NotificationPreference.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .named("ux_notification_preferences_member")
                        .unique());
        ensure(
                Membership.ENTITY_NAME,
                new Index().on("memberId", Sort.Direction.ASC).named("ix_memberships_member"));
        ensure(
                ClassSession.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("startsAt", Sort.Direction.ASC)
                        .named("ix_class_sessions_location_starts"));
        ensure(
                ClassSession.ENTITY_NAME,
                new Index()
                        .on("classId", Sort.Direction.ASC)
                        .on("startsAt", Sort.Direction.ASC)
                        .named("ux_class_sessions_class_starts")
                        .unique());
        ensure(
                Payment.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .on("status", Sort.Direction.ASC)
                        .named("ix_payments_member_status"));
    }

    private void ensureAttendanceIndexes() {
        ensure(
                Attendance.ENTITY_NAME,
                new Index()
                        .on("opId", Sort.Direction.ASC)
                        .named("ux_attendance_op")
                        .unique());
        ensure(
                Attendance.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .on("sessionId", Sort.Direction.ASC)
                        .named("ux_attendance_member_session")
                        .unique()
                        .partial(PartialIndexFilter.of(
                                Criteria.where("sessionId").type(JsonSchemaObject.Type.STRING))));
        ensure(
                Attendance.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("sessionDate", Sort.Direction.ASC)
                        .named("ix_attendance_location_date"));
        ensure(
                Attendance.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .on("sessionDate", Sort.Direction.ASC)
                        .named("ix_attendance_member_date"));
        ensure(
                AccessEvent.ENTITY_NAME,
                new Index()
                        .on("opId", Sort.Direction.ASC)
                        .named("ux_access_events_op")
                        .unique());
        ensure(
                AccessEvent.ENTITY_NAME,
                new Index()
                        .on("locationId", Sort.Direction.ASC)
                        .on("at", Sort.Direction.DESC)
                        .named("ix_access_events_location_at"));
        ensure(
                AccessEvent.ENTITY_NAME,
                new Index().on("at", Sort.Direction.DESC).named("ix_access_events_at"));
        ensure(
                CheckInPoint.ENTITY_NAME,
                new Index()
                        .on("tokenId", Sort.Direction.ASC)
                        .named("ux_check_in_points_token")
                        .unique());
        ensure(
                MemberCode.ENTITY_NAME,
                new Index()
                        .on("memberId", Sort.Direction.ASC)
                        .named("ux_member_codes_member")
                        .unique());
        ensure(
                MemberCode.ENTITY_NAME,
                new Index()
                        .on("staticCodeHash", Sort.Direction.ASC)
                        .named("ux_member_codes_hash")
                        .unique());
    }

    private void ensureFeatureSettingIndexes() {
        ensure(
                FeatureSetting.ENTITY_NAME,
                new Index()
                        .on("feature", Sort.Direction.ASC)
                        .named("ux_feature_settings_feature")
                        .unique());
    }

    private void ensureRegistrationIndexes() {
        // ADR-0019: sign-ups were keyed on competitorId before the rename. Retire those indexes first: the old unique
        // ones would see every renamed sign-up as having no competitor and refuse a second account in a division, and
        // one shares a name the renamed index used to take. Remove one release after specs/004-accounts-order-history.
        for (String retired : RETIRED_COMPETITOR_REGISTRATION_INDEXES) {
            dropObsolete(CompetitionRegistration.ENTITY_NAME, retired);
        }

        // FR-020: one active sign-up per competitor and division. Partial, so ended sign-ups do not count.
        ensure(
                CompetitionRegistration.ENTITY_NAME,
                new Index()
                        .on("accountId", Sort.Direction.ASC)
                        .on("competitionId", Sort.Direction.ASC)
                        .on("divisionId", Sort.Direction.ASC)
                        .named("ux_registration_active_account_division")
                        .unique()
                        .partial(PartialIndexFilter.of(Criteria.where("active").is(true))));

        // FR-041: at most two unpaid sign-ups per competitor and competition. Slot 0 or 1 while awaiting payment.
        ensure(
                CompetitionRegistration.ENTITY_NAME,
                new Index()
                        .on("accountId", Sort.Direction.ASC)
                        .on("competitionId", Sort.Direction.ASC)
                        .on("unpaidSlot", Sort.Direction.ASC)
                        .named("ux_registration_account_unpaid_slot")
                        .unique()
                        .partial(PartialIndexFilter.of(
                                Criteria.where("unpaidSlot").exists(true))));

        ensure(
                CompetitionRegistration.ENTITY_NAME,
                new Index()
                        .on("competitionId", Sort.Direction.ASC)
                        .on("divisionId", Sort.Direction.ASC)
                        .on("status", Sort.Direction.ASC)
                        .named("ix_registration_competition_division_status"));

        ensure(
                CompetitionRegistration.ENTITY_NAME,
                new Index()
                        .on("accountId", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.ASC)
                        .named("ix_registration_account"));

        ensure(
                CompetitionRegistration.ENTITY_NAME,
                new Index()
                        .on("status", Sort.Direction.ASC)
                        .on("holdExpiresAt", Sort.Direction.ASC)
                        .named("ix_registration_status_holdExpiresAt"));

        ensure(
                CompetitionRegistration.ENTITY_NAME,
                new Index()
                        .on("financialRecordsExpireAt", Sort.Direction.ASC)
                        .named("ix_registration_financialRecordsExpireAt")
                        .sparse());

        ensure(
                CompetitionRegistration.ENTITY_NAME,
                new Index()
                        .on("payment.checkoutSessionId", Sort.Direction.ASC)
                        .named("ix_registration_checkoutSessionId"));

        ensure(
                StripeEvent.ENTITY_NAME,
                new Index()
                        .on("expiresAt", Sort.Direction.ASC)
                        .named("ttl_stripeEvent_expiresAt")
                        .expire(EXPIRE_AT_STORED_DATE));
    }

    private void ensureAccountIndexes() {
        ensure(
                Account.ENTITY_NAME,
                new Index()
                        .on("issuer", Sort.Direction.ASC)
                        .on("subject", Sort.Direction.ASC)
                        .named("ux_account_identity")
                        .unique());

        // The daily inactivity sweep (specs/004-accounts-order-history research R9): accounts not signed in to for 3
        // years, then warned accounts whose 30 days have passed.
        ensure(
                Account.ENTITY_NAME,
                new Index().on("lastSignInAt", Sort.Direction.ASC).named("ix_account_lastSignInAt"));

        ensure(
                Account.ENTITY_NAME,
                new Index()
                        .on("inactivityWarnedAt", Sort.Direction.ASC)
                        .named("ix_account_inactivityWarnedAt")
                        .sparse());

        // The organiser's lookup by exact email (research R8, #7030). Not unique: two issuers may hold one email.
        ensure(
                Account.ENTITY_NAME,
                new Index()
                        .on("email", Sort.Direction.ASC)
                        .named("ix_account_email")
                        .sparse());

        // The export's per-account limit counts the holder's exports in the last hour (research R7).
        ensure(
                "AuditLog",
                new Index()
                        .on("action", Sort.Direction.ASC)
                        .on("entityId", Sort.Direction.ASC)
                        .on("timestampUtc", Sort.Direction.ASC)
                        .named("ix_auditLog_action_entityId_timestampUtc"));

        ensure(
                DeletedAccount.ENTITY_NAME,
                new Index()
                        .on("issuer", Sort.Direction.ASC)
                        .on("subject", Sort.Direction.ASC)
                        .named("ix_deletedAccount_issuer_subject_unique")
                        .unique());
    }

    private void ensureProductIndexes() {
        ensure(
                Product.ENTITY_NAME,
                new Index()
                        .on("slug", Sort.Direction.ASC)
                        .named("ux_product_slug")
                        .unique());

        // The public catalogue: published products by kind, then name (#6001).
        ensure(
                Product.ENTITY_NAME,
                new Index()
                        .on("status", Sort.Direction.ASC)
                        .on("kind", Sort.Direction.ASC)
                        .on("name", Sort.Direction.ASC)
                        .named("ix_product_status_kind_name"));
    }

    private void ensureOrderIndexes() {
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("number", Sort.Direction.ASC)
                        .named("ux_order_number")
                        .unique());

        // A desk sale records one order however often its event is delivered (spec 010 slice S9, #9251).
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("saleId", Sort.Direction.ASC)
                        .named("ux_order_sale")
                        .unique()
                        .partial(PartialIndexFilter.of(Criteria.where("saleId").exists(true))));

        // The organiser's list, newest first, filtered by status (#6018).
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("status", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC)
                        .named("ix_order_status_created"));

        // The admin overview's unsettled refunds and the list filtered to them, newest first (#8003).
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("refund.status", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC)
                        .named("ix_order_refundStatus_created"));

        // Dashboard sales and refunds in a period (#6022).
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("payment.paidAt", Sort.Direction.ASC)
                        .named("ix_order_paidAt")
                        .sparse());
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("refundedAt", Sort.Direction.ASC)
                        .named("ix_order_refundedAt")
                        .sparse());

        // The hold sweep (FR-011).
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("status", Sort.Direction.ASC)
                        .on("holdExpiresAt", Sort.Direction.ASC)
                        .named("ix_order_hold"));

        // Research R7: at most three unpaid orders per email and per client address, exact under concurrency. Each
        // unpaid order holds a slot, 0 to 2; a slot is removed with any change of state. Partial, so ended orders do
        // not count.
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("email", Sort.Direction.ASC)
                        .on("emailSlot", Sort.Direction.ASC)
                        .named("ux_order_unpaid_email_slot")
                        .unique()
                        .partial(PartialIndexFilter.of(
                                Criteria.where("emailSlot").exists(true))));
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("clientIp", Sort.Direction.ASC)
                        .on("ipSlot", Sort.Direction.ASC)
                        .named("ux_order_unpaid_ip_slot")
                        .unique()
                        .partial(PartialIndexFilter.of(Criteria.where("ipSlot").exists(true))));

        ensureAccountOrderIndexes();
    }

    /** How orders are read after checkout (accounts User Stories 2 and 3, the return page), and how long they stay. */
    private void ensureAccountOrderIndexes() {
        // #7008: an account's orders, newest first. Partial, so guest orders stay out of it.
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("accountId", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC)
                        .named("ix_order_account_created")
                        .partial(PartialIndexFilter.of(
                                Criteria.where("accountId").exists(true))));
        // #7012: guest orders under an account's verified email, newest first. Not partial: a partial filter cannot say
        // "accountId absent", so the query's other conditions are checked on the few documents an email holds.
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("email", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC)
                        .named("ix_order_guest_email_created"));
        // #7011: the return page asks by Stripe Checkout session id.
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index().on("payment.checkoutSessionId", Sort.Direction.ASC).named("ix_order_checkoutSessionId"));

        // Research R11: paid orders go after six years, expired ones after 30 days. Unpaid orders have none.
        ensure(
                MerchOrder.ENTITY_NAME,
                new Index()
                        .on("retainUntil", Sort.Direction.ASC)
                        .named("ttl_order_retainUntil")
                        .expire(EXPIRE_AT_STORED_DATE));

        ensure(
                OrderStripeEvent.ENTITY_NAME,
                new Index()
                        .on("expiresAt", Sort.Direction.ASC)
                        .named("ttl_orderStripeEvent_expiresAt")
                        .expire(EXPIRE_AT_STORED_DATE));
    }

    private void ensureLocationIndexes() {
        ensure(
                OrganisationLocation.ENTITY_NAME,
                new Index()
                        .on("name", Sort.Direction.ASC)
                        .named("ux_location_name")
                        .unique()
                        .collation(Collation.of("en").strength(Collation.ComparisonLevel.secondary())));
    }

    /** Staff logins, passkeys, links, sessions, ceremonies and support grants (spec 007 slice 5). */
    private void ensureStaffIndexes() {
        // Emails are stored lower case, so a plain unique index is enough.
        ensure(
                StaffLogin.ENTITY_NAME,
                new Index()
                        .on("email", Sort.Direction.ASC)
                        .named("ux_staff_email")
                        .unique());
        ensure(
                StaffLogin.ENTITY_NAME,
                new Index()
                        .on("role", Sort.Direction.ASC)
                        .on("state", Sort.Direction.ASC)
                        .named("ix_staff_role_state"));
        ensure(
                StaffCredential.ENTITY_NAME,
                new Index()
                        .on("credentialId", Sort.Direction.ASC)
                        .named("ux_staff_credential_id")
                        .unique());
        ensure(
                StaffCredential.ENTITY_NAME,
                new Index().on("staffLoginId", Sort.Direction.ASC).named("ix_staff_credential_login"));
        ensure(
                StaffLink.ENTITY_NAME,
                new Index()
                        .on("tokenHash", Sort.Direction.ASC)
                        .named("ux_staff_link_token")
                        .unique());
        ensure(
                StaffLink.ENTITY_NAME,
                new Index()
                        .on("expiresAt", Sort.Direction.ASC)
                        .named("ttl_staff_link_expiresAt")
                        .expire(EXPIRE_AT_STORED_DATE));
        ensure(
                StaffSession.ENTITY_NAME,
                new Index()
                        .on("refreshTokenHash", Sort.Direction.ASC)
                        .named("ux_staff_session_token")
                        .unique());
        ensure(
                StaffSession.ENTITY_NAME,
                new Index().on("family", Sort.Direction.ASC).named("ix_staff_session_family"));
        ensure(
                StaffSession.ENTITY_NAME,
                new Index()
                        .on("expiresAt", Sort.Direction.ASC)
                        .named("ttl_staff_session_expiresAt")
                        .expire(EXPIRE_AT_STORED_DATE));
        ensure(
                StaffCeremony.ENTITY_NAME,
                new Index()
                        .on("expiresAt", Sort.Direction.ASC)
                        .named("ttl_staff_ceremony_expiresAt")
                        .expire(EXPIRE_AT_STORED_DATE));
        ensure(
                SupportGrant.ENTITY_NAME,
                new Index().on("startsAt", Sort.Direction.DESC).named("ix_support_grant_startsAt"));
    }

    private void ensureCompetitionIndexes() {
        ensure(
                Competition.ENTITY_NAME,
                new Index()
                        .on("slug", Sort.Direction.ASC)
                        .named("ix_bjjeire_competition_slug_unique")
                        .unique());

        ensure(
                Competition.ENTITY_NAME,
                new Index()
                        .on("status", Sort.Direction.ASC)
                        .on("date", Sort.Direction.ASC)
                        .named("ix_bjjeire_competition_status_date"));
    }

    public void migrate() {
        long versionedCompetitions = initializeVersion(Competition.ENTITY_NAME);
        long teamKeys = rekeyTeamsByName();
        log.info("Stored-document migration rekeyed {} sign-up(s) by academy and affiliation name", teamKeys);
        log.info("Stored-document migration updated {} competition versions", versionedCompetitions);
    }

    // Remove one release after specs/002-merge-tournaments-competitions (ADR-0015, research R4).
    private void dropLegacyCollections() {
        for (String legacy : LEGACY_COLLECTIONS) {
            if (!mongoTemplate.collectionExists(legacy)) {
                log.info("Legacy collection {} not present", legacy);
                continue;
            }
            long documents = mongoTemplate.getCollection(legacy).countDocuments();
            mongoTemplate.dropCollection(legacy);
            log.info("Dropped legacy collection {} holding {} document(s)", legacy, documents);
        }
    }

    /**
     * Spec 006 research R3: academies picked from the retired Irish directory were grouped by {@code gym:<id>}, and
     * names were compared without ignoring accents. Every sign-up's {@code academyKey} and {@code affiliationKey} is
     * recomputed from its stored name, so the same academy typed later joins the same team. Idempotent: a second run
     * finds every key already equal to the recomputed one. The stored {@code academy.gymId} is left as history.
     */
    private long rekeyTeamsByName() {
        Query everySignUp = new Query();
        everySignUp.fields().include("_id", "academy.name", "academyKey", "affiliation", "affiliationKey");
        long rekeyed = 0;
        for (Document signUp : mongoTemplate.find(everySignUp, Document.class, CompetitionRegistration.ENTITY_NAME)) {
            Document academy = signUp.get("academy", Document.class);
            String academyKey = AcademyNames.academyKey(academy == null ? null : academy.getString("name"));
            String affiliationKey = AcademyNames.normalise(signUp.getString("affiliation"));
            if (Objects.equals(academyKey, signUp.getString("academyKey"))
                    && Objects.equals(affiliationKey, signUp.getString("affiliationKey"))) {
                continue;
            }
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(signUp.get("_id"))),
                    new Update().set("academyKey", academyKey).set("affiliationKey", affiliationKey),
                    CompetitionRegistration.ENTITY_NAME);
            rekeyed++;
        }
        return rekeyed;
    }

    private long initializeVersion(String collection) {
        return mongoTemplate
                .updateMulti(
                        Query.query(Criteria.where("version").exists(false)), Update.update("version", 0L), collection)
                .getModifiedCount();
    }

    private void ensure(String collection, Index index) {
        String created = mongoTemplate.indexOps(collection).createIndex(index);
        log.info("Ensured index {} on collection {}", created, collection);
    }

    private void dropObsolete(String collection, String name) {
        try {
            mongoTemplate.indexOps(collection).dropIndex(name);
            log.info("Retired obsolete index {} on collection {}", name, collection);
        } catch (RuntimeException exception) {
            log.debug("Obsolete index {} on collection {} already absent", name, collection);
        }
    }
}

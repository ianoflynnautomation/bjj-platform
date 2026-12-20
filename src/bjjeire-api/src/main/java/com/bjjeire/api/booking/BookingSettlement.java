package com.bjjeire.api.booking;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.billing.BillingService;
import com.bjjeire.api.billing.InvoiceLine;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import com.bjjeire.api.timetable.TimetableService;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionOperations;

/**
 * What happens to bookings after they are made: credits taken and given back, late fees, the waitlist moving up, a
 * cancelled class, a check-in, and the end of a class. Every step moves a booking with a conditional update, so running
 * it twice (a redelivered event, two copies of the sweep) changes nothing the second time.
 */
@Component
@Slf4j
class BookingSettlement {
    private final MongoTemplate mongoTemplate;
    private final TimetableService timetable;
    private final BillingService billing;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final BookingMailSender mail;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final BjjEireProperties properties;

    /** Wires the collaborators. */
    BookingSettlement(
            MongoTemplate mongoTemplate,
            TimetableService timetable,
            BillingService billing,
            FeatureFlagService featureFlags,
            LocationGuard locationGuard,
            BookingMailSender mail,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            BjjEireProperties properties) {
        this.mongoTemplate = mongoTemplate;
        this.timetable = timetable;
        this.billing = billing;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.mail = mail;
        this.events = events;
        this.transactions = transactions;
        this.properties = properties;
    }

    /** @return the location's rules, or the defaults before the owner saves any */
    BookingRules rules(String locationId) {
        BookingRules stored = mongoTemplate.findById(locationId, BookingRules.class);
        return stored == null ? BookingRules.defaults(locationId) : stored;
    }

    /** @return the location's currency, closed locations included */
    String currency(String locationId) {
        return locationGuard.requireUsable(locationId, locationId).currency();
    }

    /** @return the class's name, or "Class" when it is gone */
    String className(String classId) {
        TimetableClass timetableClass = classId == null ? null : mongoTemplate.findById(classId, TimetableClass.class);
        return timetableClass == null ? "Class" : timetableClass.getName();
    }

    /**
     * Takes one class-pack credit from the member's active class pack, when they have one with classes left.
     *
     * @return the membership the credit came from, or null when none was taken
     */
    String takeCredit(String memberId) {
        List<String> packPlans =
                mongoTemplate
                        .find(Query.query(Criteria.where("kind").is(MembershipPlan.CLASS_PACK)), MembershipPlan.class)
                        .stream()
                        .map(MembershipPlan::getId)
                        .toList();
        if (packPlans.isEmpty()) {
            return null;
        }
        Membership taken = mongoTemplate.findAndModify(
                Query.query(Criteria.where("memberId")
                        .is(memberId)
                        .and("planId")
                        .in(packPlans)
                        .and("state")
                        .is(Membership.ACTIVE)
                        .and("classesLeft")
                        .gt(0)),
                new Update().inc("classesLeft", -1).inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Membership.class);
        return taken == null ? null : taken.getId();
    }

    /** Gives back the credit the booking took, once. */
    void returnCredit(Booking booking) {
        if (booking.getCreditMembershipId() == null) {
            return;
        }
        Booking cleared = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(booking.getId())
                        .and("creditMembershipId")
                        .is(booking.getCreditMembershipId())),
                new Update().unset("creditMembershipId"),
                Booking.class);
        if (cleared != null) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(booking.getCreditMembershipId())),
                    new Update().inc("classesLeft", 1).inc("version", 1),
                    Membership.class);
        }
    }

    /**
     * Applies a late or no-show fee: raised through billing where Billing is on at the location, otherwise kept on the
     * booking for staff to collect by hand.
     */
    void chargeFee(Booking booking, int fee) {
        if (fee <= 0 || booking.getMemberId() == null) {
            return;
        }
        if (!featureFlags.isEnabled(FeatureFlag.BILLING, FeatureFlagContext.at(booking.getLocationId()))) {
            return;
        }
        String description = (Booking.NO_SHOW.equals(booking.getState()) ? "No-show fee: " : "Late cancellation: ")
                + className(classIdOf(booking));
        billing.raiseCharge(new BillingService.OneOffCharge(
                        InvoiceLine.LATE_FEE,
                        booking.getId(),
                        booking.getMemberId(),
                        booking.getLocationId(),
                        description,
                        fee,
                        currency(booking.getLocationId())))
                .ifPresent(invoiceId -> mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id").is(booking.getId())),
                        Update.update("feeInvoiceId", invoiceId),
                        Booking.class));
    }

    /** Gives a session place back and tells the waitlist, after the booking has left {@code booked}. */
    void freePlace(String sessionId) {
        timetable.releasePlace(sessionId);
        transactions.executeWithoutResult(status -> events.publishEvent(new PlaceFreed(sessionId)));
    }

    /**
     * Moves the first person waiting into a freed place, if it is still before the owner's cut-off, and tells them.
     * Someone who left the waitlist meanwhile is skipped.
     */
    void promote(String sessionId, Instant now) {
        ClassSession session = mongoTemplate.findById(sessionId, ClassSession.class);
        if (session == null || !ClassSession.SCHEDULED.equals(session.getState())) {
            return;
        }
        BookingRules rules = rules(session.getLocationId());
        Instant cutOff = session.getStartsAt().minus(Duration.ofHours(rules.getWaitlistCutOffHours()));
        if (!now.isBefore(cutOff)) {
            return;
        }
        while (true) {
            Booking first = mongoTemplate.findOne(
                    Query.query(Criteria.where("sessionId")
                                    .is(sessionId)
                                    .and("state")
                                    .is(Booking.WAITLISTED))
                            .with(Sort.by("waitlistedAt", "_id")),
                    Booking.class);
            if (first == null || !timetable.reservePlace(sessionId)) {
                return;
            }
            Booking moved = mongoTemplate.findAndModify(
                    Query.query(
                            Criteria.where("_id").is(first.getId()).and("state").is(Booking.WAITLISTED)),
                    new Update().set("state", Booking.BOOKED).inc("version", 1),
                    FindAndModifyOptions.options().returnNew(true),
                    Booking.class);
            if (moved == null) {
                timetable.releasePlace(sessionId);
                continue;
            }
            String credit = takeCredit(moved.getMemberId());
            if (credit != null) {
                mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id").is(moved.getId())),
                        Update.update("creditMembershipId", credit),
                        Booking.class);
            }
            Contact contact = contactOf(moved);
            if (contact.email() != null) {
                mail.send(BookingMail.placeFromWaitlist(
                        contact.email(),
                        contact.name(),
                        className(session.getClassId()),
                        session.getStartsAt(),
                        locationGuard.zoneOf(session.getLocationId())));
            }
            String movedId = moved.getId();
            transactions.executeWithoutResult(status -> events.publishEvent(new WaitlistPlaceOpened(movedId)));
            return;
        }
    }

    /** A cancelled class: every booking is cancelled, credits come back, everyone is told, and no one is a no-show. */
    void sessionCancelled(String sessionId, Instant now) {
        ClassSession session = mongoTemplate.findById(sessionId, ClassSession.class);
        if (session == null) {
            return;
        }
        List<Booking> open = mongoTemplate.find(
                Query.query(
                        Criteria.where("sessionId").is(sessionId).and("state").in(Booking.BOOKED, Booking.WAITLISTED)),
                Booking.class);
        String className = className(session.getClassId());
        for (Booking booking : open) {
            Booking cancelled = mongoTemplate.findAndModify(
                    Query.query(Criteria.where("_id")
                            .is(booking.getId())
                            .and("state")
                            .in(Booking.BOOKED, Booking.WAITLISTED)),
                    new Update()
                            .set("state", Booking.CANCELLED)
                            .set("cancelledAt", now)
                            .unset("activeKey")
                            .inc("version", 1),
                    Booking.class);
            if (cancelled == null) {
                continue;
            }
            returnCredit(booking);
            Contact contact = contactOf(booking);
            if (contact.email() != null) {
                mail.send(BookingMail.classCancelled(
                        contact.email(),
                        contact.name(),
                        className,
                        session.getStartsAt(),
                        locationGuard.zoneOf(session.getLocationId())));
            }
        }
    }

    /** A check-in for a booked session marks the booking attended; the credit stays used. */
    void attended(String attendanceId) {
        Attendance attendance = mongoTemplate.findById(attendanceId, Attendance.class);
        if (attendance == null || attendance.getSessionId() == null) {
            return;
        }
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("sessionId")
                        .is(attendance.getSessionId())
                        .and("memberId")
                        .is(attendance.getMemberId())
                        .and("state")
                        .is(Booking.BOOKED)),
                new Update().set("state", Booking.ATTENDED).unset("activeKey").inc("version", 1),
                Booking.class);
    }

    /** A visitor who booked a trial became a member: their trials are marked converted (#9244). */
    void converted(String membershipId) {
        Membership membership = mongoTemplate.findById(membershipId, Membership.class);
        Member member = membership == null ? null : mongoTemplate.findById(membership.getMemberId(), Member.class);
        if (member == null || member.getEmail() == null) {
            return;
        }
        mongoTemplate.updateMulti(
                Query.query(Criteria.where("prospect.emailKey")
                        .is(emailKey(member.getEmail()))
                        .and("convertedMemberId")
                        .exists(false)),
                new Update().set("convertedMemberId", member.getId()).inc("version", 1),
                Booking.class);
    }

    /**
     * Settles booked places in sessions that have ended at {@code locations}: attended with a check-in, otherwise a
     * no-show under the owner's rule (#9222). Trial visitors are offered membership once instead (#9244).
     *
     * @return how many bookings moved
     */
    int settleEnded(Instant now, Set<String> locations) {
        Query query = Query.query(new Criteria()
                .andOperator(
                        Criteria.where("state")
                                .is(Booking.BOOKED)
                                .and("endsAt")
                                .lte(now)
                                .and("sessionId")
                                .exists(true)
                                .and("locationId")
                                .in(locations),
                        new Criteria()
                                .orOperator(
                                        Criteria.where("memberId").exists(true),
                                        Criteria.where("followUpSentAt").exists(false))));
        int moved = 0;
        for (Booking booking : mongoTemplate.find(query, Booking.class)) {
            ClassSession session = mongoTemplate.findById(booking.getSessionId(), ClassSession.class);
            if (session == null
                    || ClassSession.CANCELLED.equals(session.getState())
                    || session.getEndsAt().isAfter(now)) {
                continue;
            }
            if (booking.getProspect() != null) {
                moved += followUp(booking, session, now) ? 1 : 0;
            } else if (checkedIn(booking)) {
                attendedBooking(booking);
                moved++;
            } else if (noShow(booking, now)) {
                moved++;
            }
        }
        return moved;
    }

    private boolean followUp(Booking booking, ClassSession session, Instant now) {
        Booking claimed = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(booking.getId())
                        .and("followUpSentAt")
                        .exists(false)),
                Update.update("followUpSentAt", now),
                Booking.class);
        if (claimed == null) {
            return false;
        }
        mail.send(BookingMail.trialFollowUp(
                booking.getProspect().email(),
                booking.getProspect().name(),
                className(session.getClassId()),
                properties.publicSiteUrl() + "/join"));
        return true;
    }

    private boolean checkedIn(Booking booking) {
        return mongoTemplate.exists(
                Query.query(Criteria.where("memberId")
                        .is(booking.getMemberId())
                        .and("sessionId")
                        .is(booking.getSessionId())),
                Attendance.class);
    }

    private void attendedBooking(Booking booking) {
        mongoTemplate.updateFirst(
                Query.query(
                        Criteria.where("_id").is(booking.getId()).and("state").is(Booking.BOOKED)),
                new Update().set("state", Booking.ATTENDED).unset("activeKey").inc("version", 1),
                Booking.class);
    }

    private boolean noShow(Booking booking, Instant now) {
        LateRules.Outcome outcome = LateRules.forNoShow(rules(booking.getLocationId()));
        Update update = new Update()
                .set("state", outcome.state())
                .set("cancelledAt", now)
                .unset("activeKey")
                .inc("version", 1);
        if (outcome.fee() > 0) {
            update.set("fee", outcome.fee());
        }
        Booking moved = mongoTemplate.findAndModify(
                Query.query(
                        Criteria.where("_id").is(booking.getId()).and("state").is(Booking.BOOKED)),
                update,
                FindAndModifyOptions.options().returnNew(true),
                Booking.class);
        if (moved == null) {
            return false;
        }
        if (!outcome.keepCredit()) {
            returnCredit(moved);
        }
        chargeFee(moved, outcome.fee());
        return true;
    }

    /** Who to write to about a booking: the visitor, the member, or the member's payer when the member has no email. */
    Contact contactOf(Booking booking) {
        if (booking.getProspect() != null) {
            return new Contact(
                    booking.getProspect().email(), booking.getProspect().name());
        }
        Member member =
                booking.getMemberId() == null ? null : mongoTemplate.findById(booking.getMemberId(), Member.class);
        if (member == null) {
            return new Contact(null, null);
        }
        if (member.getEmail() != null) {
            return new Contact(member.getEmail(), member.getName());
        }
        Payer payer = member.getPayerId() == null ? null : mongoTemplate.findById(member.getPayerId(), Payer.class);
        return new Contact(payer == null ? null : payer.getEmail(), payer == null ? member.getName() : payer.getName());
    }

    private String classIdOf(Booking booking) {
        if (booking.getSessionId() == null) {
            return null;
        }
        ClassSession session = mongoTemplate.findById(booking.getSessionId(), ClassSession.class);
        return session == null ? null : session.getClassId();
    }

    /** @return the email as the trial limit and conversion compare it */
    static String emailKey(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    record Contact(String email, String name) {}

    /** @return whether a booking for a class at this instant has started */
    static boolean started(Instant startsAt, Instant now) {
        return !now.isBefore(startsAt);
    }
}

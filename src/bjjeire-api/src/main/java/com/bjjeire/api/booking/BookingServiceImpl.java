package com.bjjeire.api.booking;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.billing.BillingService;
import com.bjjeire.api.billing.InvoiceLine;
import com.bjjeire.api.booking.BookingDtos.BookCommand;
import com.bjjeire.api.booking.BookingDtos.BookPrivateCommand;
import com.bjjeire.api.booking.BookingDtos.BookingDto;
import com.bjjeire.api.booking.BookingDtos.BookingRulesDto;
import com.bjjeire.api.booking.BookingDtos.PrivateSlotDto;
import com.bjjeire.api.booking.BookingDtos.SaveBookingRulesCommand;
import com.bjjeire.api.booking.BookingDtos.SavePrivateSlotCommand;
import com.bjjeire.api.booking.BookingDtos.TrialCommand;
import com.bjjeire.api.booking.BookingDtos.TrialResultDto;
import com.bjjeire.api.booking.BookingDtos.TrialSessionDto;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.LocationGuard.HostingLocation;
import com.bjjeire.api.staff.StaffLogin;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import com.bjjeire.api.timetable.TimetableService;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.FeatureGuard;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.server.ResponseStatusException;

/**
 * Bookings as members, staff and visitors make them. Places are the session's counter (research R8), taken before the
 * booking is stored and given back if the store fails. What happens afterwards is {@link BookingSettlement}'s.
 */
@Service
public class BookingServiceImpl implements BookingService {
    /** How far back a member's own list reaches. */
    private static final Duration HISTORY = Duration.ofDays(30);

    private final MongoTemplate mongoTemplate;
    private final BookingSettlement settlement;
    private final TimetableService timetable;
    private final BillingService billing;
    private final FeatureGuard featureGuard;
    private final FeatureFlagService featureFlags;
    private final LocationGuard locationGuard;
    private final BookingMailSender mail;
    private final AuditRecorder auditRecorder;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final Clock clock;

    /** Wires the collaborators. */
    public BookingServiceImpl(
            MongoTemplate mongoTemplate,
            BookingSettlement settlement,
            TimetableService timetable,
            BillingService billing,
            FeatureGuard featureGuard,
            FeatureFlagService featureFlags,
            LocationGuard locationGuard,
            BookingMailSender mail,
            AuditRecorder auditRecorder,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.settlement = settlement;
        this.timetable = timetable;
        this.billing = billing;
        this.featureGuard = featureGuard;
        this.featureFlags = featureFlags;
        this.locationGuard = locationGuard;
        this.mail = mail;
        this.auditRecorder = auditRecorder;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    public List<BookingDto> mine(String athleteId) {
        Set<String> members = reachableMembers(athleteId);
        if (members.isEmpty()) {
            return List.of();
        }
        Set<String> bookingOn = bookingLocations();
        Query query = Query.query(Criteria.where("memberId")
                        .in(members)
                        .and("locationId")
                        .in(bookingOn)
                        .and("endsAt")
                        .gte(clock.instant().minus(HISTORY)))
                .with(Sort.by("startsAt"));
        return mongoTemplate.find(query, Booking.class).stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    public BookingDto book(String athleteId, BookCommand command) {
        ClassSession session = requireSession(command.sessionId());
        featureGuard.require(FeatureFlag.BOOKING, session.getLocationId());
        TimetableClass timetableClass = requireBookable(session);
        Member member = requireMemberFor(athleteId, command.memberId());
        String activeKey = session.getId() + "|" + member.getId();
        if (mongoTemplate.exists(Query.query(Criteria.where("activeKey").is(activeKey)), Booking.class)) {
            throw alreadyBooked();
        }
        BookingRules rules = settlement.rules(session.getLocationId());
        Instant now = clock.instant();
        Booking booking = Booking.builder()
                .id(new ObjectId().toHexString())
                .sessionId(session.getId())
                .locationId(session.getLocationId())
                .startsAt(session.getStartsAt())
                .endsAt(session.getEndsAt())
                .memberId(member.getId())
                .bookedBy(athleteId.equals(member.getAthleteId()) ? Booking.BY_MEMBER : Booking.BY_PAYER)
                .activeKey(activeKey)
                .rule(LateRules.describe(rules, settlement.currency(session.getLocationId())))
                .createdAt(now)
                .version(0L)
                .build();
        boolean placed = timetable.reservePlace(session.getId());
        if (placed) {
            booking.setState(Booking.BOOKED);
        } else if (Boolean.TRUE.equals(command.waitlist())) {
            booking.setState(Booking.WAITLISTED);
            booking.setWaitlistedAt(now);
        } else {
            throw ApiProblems.conflict(
                    ProblemTypes.SESSION_FULL,
                    timetableClass.getName() + " is full. You can join the waitlist.",
                    Map.of("waitlist", true));
        }
        try {
            mongoTemplate.insert(booking);
        } catch (DuplicateKeyException twice) {
            if (placed) {
                timetable.releasePlace(session.getId());
            }
            throw alreadyBooked();
        }
        if (placed) {
            String credit = settlement.takeCredit(member.getId());
            if (credit != null) {
                booking.setCreditMembershipId(credit);
                mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id").is(booking.getId())),
                        Update.update("creditMembershipId", credit),
                        Booking.class);
            }
            confirm(booking.getId());
        }
        return toDto(booking);
    }

    @Override
    public BookingDto cancelMine(String athleteId, String bookingId) {
        Booking booking = mongoTemplate.findById(bookingId, Booking.class);
        if (booking == null || booking.getMemberId() == null) {
            throw ApiProblems.notFound();
        }
        featureGuard.require(FeatureFlag.BOOKING, booking.getLocationId());
        if (!reachableMembers(athleteId).contains(booking.getMemberId())) {
            throw ApiProblems.forbidden();
        }
        if (booking.getPrivateSlotId() != null) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "Ask the gym to cancel a private lesson.");
        }
        Instant now = clock.instant();
        LateRules.Outcome outcome = Booking.WAITLISTED.equals(booking.getState())
                ? new LateRules.Outcome(Booking.CANCELLED, false, 0)
                : LateRules.forCancel(settlement.rules(booking.getLocationId()), booking.getStartsAt(), now);
        return cancel(booking, outcome, now);
    }

    @Override
    public BookingRulesDto memberRules(String locationId) {
        featureGuard.require(FeatureFlag.BOOKING, locationId);
        return toDto(settlement.rules(locationId));
    }

    @Override
    public List<PrivateSlotDto> openSlots(String locationId) {
        featureGuard.require(FeatureFlag.BOOKING, locationId);
        Query query = Query.query(Criteria.where("locationId")
                        .is(locationId)
                        .and("state")
                        .is(PrivateSlot.OPEN)
                        .and("startsAt")
                        .gt(clock.instant()))
                .with(Sort.by("startsAt"));
        return toSlotDtos(mongoTemplate.find(query, PrivateSlot.class));
    }

    @Override
    public BookingDto bookPrivate(String athleteId, String slotId, BookPrivateCommand command) {
        PrivateSlot slot = mongoTemplate.findById(slotId, PrivateSlot.class);
        if (slot == null) {
            throw ApiProblems.notFound();
        }
        featureGuard.require(FeatureFlag.BOOKING, slot.getLocationId());
        Member member = requireMemberFor(athleteId, command == null ? null : command.memberId());
        Instant now = clock.instant();
        String bookingId = new ObjectId().toHexString();
        PrivateSlot held = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(slotId)
                        .and("state")
                        .is(PrivateSlot.OPEN)
                        .and("startsAt")
                        .gt(now)),
                new Update()
                        .set("state", PrivateSlot.BOOKED)
                        .set("bookingId", bookingId)
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                PrivateSlot.class);
        if (held == null) {
            throw ApiProblems.conflict(ProblemTypes.SLOT_TAKEN, "That time is no longer free.");
        }
        Booking booking = Booking.builder()
                .id(bookingId)
                .privateSlotId(slotId)
                .locationId(slot.getLocationId())
                .startsAt(slot.getStartsAt())
                .endsAt(slot.getStartsAt().plus(Duration.ofMinutes(slot.getDurationMinutes())))
                .memberId(member.getId())
                .bookedBy(athleteId.equals(member.getAthleteId()) ? Booking.BY_MEMBER : Booking.BY_PAYER)
                .state(Booking.BOOKED)
                .activeKey("slot|" + slotId)
                .payment(Booking.PAY_FREE)
                .createdAt(now)
                .version(0L)
                .build();
        mongoTemplate.insert(booking);
        StaffLogin coach = mongoTemplate.findById(slot.getCoachId(), StaffLogin.class);
        String coachName = coach == null ? "your coach" : coach.getDisplayName();
        if (slot.getPrice() > 0) {
            pay(booking, slot, member, coachName);
        }
        ZoneId zone = locationGuard.zoneOf(slot.getLocationId());
        BookingSettlement.Contact contact = settlement.contactOf(booking);
        if (contact.email() != null) {
            mail.send(BookingMail.privateLessonBooked(
                    contact.email(), contact.name(), coachName, slot.getStartsAt(), zone, paymentLine(booking, slot)));
        }
        if (coach != null && coach.getEmail() != null) {
            mail.send(BookingMail.privateLessonForCoach(
                    coach.getEmail(), coach.getDisplayName(), member.getName(), slot.getStartsAt(), zone));
        }
        confirm(booking.getId());
        return toDto(booking);
    }

    /** Tells the members' app after the booking is stored. A trial is not a member and does not call this. */
    private void confirm(String bookingId) {
        transactions.executeWithoutResult(status -> events.publishEvent(new BookingConfirmed(bookingId)));
    }

    /**
     * A lesson that will not happen is not charged: its invoice is voided while nothing was collected. A paid one stays
     * paid for staff to refund from the member's billing. The billing run claims an invoice with a version bump before
     * charging it, and the void checks that version, so the two never both act.
     *
     * @return true when the lesson's invoice was voided
     */
    private boolean voidLesson(Booking booking) {
        if (booking.getPaymentInvoiceId() == null || !billing.voidCharge(InvoiceLine.PRIVATE_LESSON, booking.getId())) {
            return false;
        }
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(booking.getId())),
                new Update().set("payment", Booking.PAY_FREE),
                Booking.class);
        return true;
    }

    /** Raises the lesson through billing where Billing is on and the member has a payer; otherwise it is to pay. */
    private void pay(Booking booking, PrivateSlot slot, Member member, String coachName) {
        booking.setPayment(Booking.PAY_TO_PAY);
        if (featureFlags.isEnabled(FeatureFlag.BILLING, FeatureFlagContext.at(slot.getLocationId()))) {
            billing.raiseCharge(new BillingService.OneOffCharge(
                            InvoiceLine.PRIVATE_LESSON,
                            booking.getId(),
                            member.getId(),
                            slot.getLocationId(),
                            "Private lesson with " + coachName,
                            slot.getPrice(),
                            slot.getCurrency()))
                    .ifPresent(invoiceId -> {
                        booking.setPayment(Booking.PAY_INVOICED);
                        booking.setPaymentInvoiceId(invoiceId);
                    });
        }
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(booking.getId())),
                new Update()
                        .set("payment", booking.getPayment())
                        .set("paymentInvoiceId", booking.getPaymentInvoiceId()),
                Booking.class);
    }

    private static String paymentLine(Booking booking, PrivateSlot slot) {
        String price = LateRules.money(slot.getPrice(), slot.getCurrency());
        return switch (booking.getPayment()) {
            case Booking.PAY_INVOICED -> "The lesson costs " + price + ". We will charge your saved payment method.";
            case Booking.PAY_TO_PAY -> "The lesson costs " + price + ". Pay at the front desk.";
            default -> "There is nothing to pay.";
        };
    }

    @Override
    public List<BookingDto> classList(String sessionId) {
        ClassSession session = requireSession(sessionId);
        featureGuard.require(FeatureFlag.BOOKING, session.getLocationId());
        locationGuard.requireReach(session.getLocationId());
        Query query = Query.query(
                        Criteria.where("sessionId").is(sessionId).and("state").ne(Booking.CANCELLED))
                .with(Sort.by("createdAt", "_id"));
        List<BookingDto> list = new ArrayList<>(mongoTemplate.find(query, Booking.class).stream()
                .map(this::toDto)
                .toList());
        list.sort(Comparator.comparing((BookingDto dto) -> Booking.WAITLISTED.equals(dto.state()))
                .thenComparing(dto -> dto.waitlistPosition() == null ? 0 : dto.waitlistPosition()));
        return list;
    }

    @Override
    public BookingDto cancelByStaff(String bookingId) {
        Booking booking = mongoTemplate.findById(bookingId, Booking.class);
        if (booking == null) {
            throw ApiProblems.notFound();
        }
        featureGuard.require(FeatureFlag.BOOKING, booking.getLocationId());
        locationGuard.requireReach(booking.getLocationId());
        BookingDto cancelled = cancel(booking, new LateRules.Outcome(Booking.CANCELLED, false, 0), clock.instant());
        if (booking.getPrivateSlotId() != null) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(booking.getPrivateSlotId())),
                    new Update()
                            .set("state", PrivateSlot.OPEN)
                            .unset("bookingId")
                            .inc("version", 1),
                    PrivateSlot.class);
            if (voidLesson(booking)) {
                cancelled = toDto(mongoTemplate.findById(bookingId, Booking.class));
            }
        }
        auditRecorder.record(AuditAction.Update, Booking.ENTITY_NAME, bookingId, 1);
        return cancelled;
    }

    /** Moves a booked or waiting booking out under {@code outcome}, then gives back the place and any credit. */
    private BookingDto cancel(Booking booking, LateRules.Outcome outcome, Instant now) {
        String from = booking.getState();
        if (!Booking.BOOKED.equals(from) && !Booking.WAITLISTED.equals(from)) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This booking is not open.");
        }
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
                        Criteria.where("_id").is(booking.getId()).and("state").is(from)),
                update,
                FindAndModifyOptions.options().returnNew(true),
                Booking.class);
        if (moved == null) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This booking changed. Reload it.");
        }
        if (!Booking.BOOKED.equals(from)) {
            return toDto(moved);
        }
        if (!outcome.keepCredit()) {
            settlement.returnCredit(moved);
        }
        settlement.chargeFee(moved, outcome.fee());
        if (moved.getSessionId() != null) {
            settlement.freePlace(moved.getSessionId());
        }
        return toDto(mongoTemplate.findById(moved.getId(), Booking.class));
    }

    @Override
    public BookingRulesDto rules(String locationId) {
        guardStaff(locationId);
        return toDto(settlement.rules(locationId));
    }

    @Override
    public BookingRulesDto saveRules(String locationId, SaveBookingRulesCommand command) {
        guardStaff(locationId);
        if (!BookingRules.knownRule(command.lateRule())) {
            throw ApiProblems.validation("LateRule", "Choose none, useCredit or fee.", "LATE_RULE_UNKNOWN");
        }
        BookingRules rules = settlement.rules(locationId);
        Versions.requireMatch(command.version(), rules.getVersion());
        rules.setCancelWindowHours(command.cancelWindowHours());
        rules.setLateRule(command.lateRule());
        rules.setLateFee(command.lateFee());
        rules.setWaitlistCutOffHours(command.waitlistCutOffHours());
        rules.setTrialLimit(command.trialLimit());
        rules.setVersion(command.version() + 1);
        Query current = Query.query(Criteria.where("_id").is(locationId));
        if (command.version() > 0) {
            current.addCriteria(Criteria.where("version").is(command.version()));
        }
        try {
            mongoTemplate.upsert(
                    current,
                    new Update()
                            .set("cancelWindowHours", rules.getCancelWindowHours())
                            .set("lateRule", rules.getLateRule())
                            .set("lateFee", rules.getLateFee())
                            .set("waitlistCutOffHours", rules.getWaitlistCutOffHours())
                            .set("trialLimit", rules.getTrialLimit())
                            .set("version", rules.getVersion()),
                    BookingRules.class);
        } catch (DuplicateKeyException stale) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "These rules changed. Reload them.");
        }
        auditRecorder.record(AuditAction.Update, BookingRules.ENTITY_NAME, locationId, 1);
        return toDto(rules);
    }

    @Override
    public List<PrivateSlotDto> slots(String locationId) {
        guardStaff(locationId);
        Query query = Query.query(Criteria.where("locationId")
                        .is(locationId)
                        .and("startsAt")
                        .gt(clock.instant()))
                .with(Sort.by("startsAt"));
        return toSlotDtos(mongoTemplate.find(query, PrivateSlot.class));
    }

    @Override
    public PrivateSlotDto createSlot(SavePrivateSlotCommand command) {
        HostingLocation location = locationGuard.requireOpen(command.locationId());
        featureGuard.require(FeatureFlag.BOOKING, command.locationId());
        locationGuard.requireReach(command.locationId());
        requireOwnSlot(command.coachId());
        StaffLogin coach = mongoTemplate.findById(command.coachId(), StaffLogin.class);
        if (coach == null) {
            throw ApiProblems.validation("CoachId", "Choose a coach.", "COACH_UNKNOWN");
        }
        if (!command.startsAt().isAfter(clock.instant())) {
            throw ApiProblems.validation("StartsAt", "Choose a time in the future.", "DATE_IN_PAST");
        }
        PrivateSlot slot = PrivateSlot.builder()
                .id(new ObjectId().toHexString())
                .coachId(command.coachId())
                .locationId(command.locationId())
                .startsAt(command.startsAt())
                .durationMinutes(command.durationMinutes())
                .price(command.price())
                .currency(location.currency())
                .state(PrivateSlot.OPEN)
                .version(0L)
                .build();
        mongoTemplate.insert(slot);
        auditRecorder.record(AuditAction.Create, PrivateSlot.ENTITY_NAME, slot.getId(), 1);
        return toSlotDtos(List.of(slot)).getFirst();
    }

    @Override
    public void deleteSlot(String slotId) {
        PrivateSlot slot = mongoTemplate.findById(slotId, PrivateSlot.class);
        if (slot == null) {
            throw ApiProblems.notFound();
        }
        guardStaff(slot.getLocationId());
        requireOwnSlot(slot.getCoachId());
        long removed = mongoTemplate
                .remove(
                        Query.query(
                                Criteria.where("_id").is(slotId).and("state").is(PrivateSlot.OPEN)),
                        PrivateSlot.class)
                .getDeletedCount();
        if (removed == 0) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "A booked lesson cannot be removed. Cancel it first.");
        }
        auditRecorder.record(AuditAction.Delete, PrivateSlot.ENTITY_NAME, slotId, 1);
    }

    @Override
    public List<TrialSessionDto> trialWeek(String locationId, LocalDate from) {
        featureGuard.require(FeatureFlag.BOOKING, locationId);
        ZoneId zone = locationGuard.zoneOf(locationId);
        Instant now = clock.instant();
        LocalDate start = from == null ? LocalDate.now(clock.withZone(zone)) : from;
        Instant weekStart = start.atStartOfDay(zone).toInstant();
        Instant weekEnd = start.plusDays(7).atStartOfDay(zone).toInstant();
        Query query = Query.query(Criteria.where("locationId")
                        .is(locationId)
                        .and("state")
                        .is(ClassSession.SCHEDULED)
                        .and("startsAt")
                        .gte(weekStart.isAfter(now) ? weekStart : now)
                        .lt(weekEnd))
                .with(Sort.by("startsAt"));
        Map<String, TimetableClass> classes = new HashMap<>();
        List<TrialSessionDto> offered = new ArrayList<>();
        for (ClassSession session : mongoTemplate.find(query, ClassSession.class)) {
            TimetableClass timetableClass = classes.computeIfAbsent(
                    session.getClassId(), id -> mongoTemplate.findById(id, TimetableClass.class));
            if (timetableClass == null || TimetableClass.BOOKING_OFF.equals(timetableClass.getBooking())) {
                continue;
            }
            Integer placesLeft =
                    session.getCapacity() == null ? null : Math.max(0, session.getCapacity() - session.getBooked());
            offered.add(new TrialSessionDto(
                    session.getId(),
                    session.getClassId(),
                    timetableClass.getName(),
                    locationId,
                    session.getStartsAt(),
                    session.getEndsAt(),
                    placesLeft));
        }
        return offered;
    }

    @Override
    public TrialResultDto bookTrial(TrialCommand command) {
        ClassSession session = requireSession(command.sessionId());
        featureGuard.require(FeatureFlag.BOOKING, session.getLocationId());
        TimetableClass timetableClass = requireBookable(session);
        String name = command.name().trim();
        String emailKey = BookingSettlement.emailKey(command.email());
        BookingRules rules = settlement.rules(session.getLocationId());
        long trials = mongoTemplate.count(
                Query.query(Criteria.where("prospect.emailKey")
                        .is(emailKey)
                        .and("locationId")
                        .is(session.getLocationId())
                        .and("state")
                        .ne(Booking.CANCELLED)),
                Booking.class);
        if (trials >= rules.getTrialLimit()) {
            throw trialLimit();
        }
        if (!timetable.reservePlace(session.getId())) {
            throw ApiProblems.conflict(
                    ProblemTypes.SESSION_FULL, timetableClass.getName() + " is full.", Map.of("waitlist", false));
        }
        Booking booking = Booking.builder()
                .id(new ObjectId().toHexString())
                .sessionId(session.getId())
                .locationId(session.getLocationId())
                .startsAt(session.getStartsAt())
                .endsAt(session.getEndsAt())
                .prospect(new Booking.Prospect(name, command.email().trim(), emailKey))
                .bookedBy(Booking.BY_VISITOR)
                .state(Booking.BOOKED)
                .activeKey(session.getId() + "|trial:" + emailKey)
                .createdAt(clock.instant())
                .version(0L)
                .build();
        try {
            mongoTemplate.insert(booking);
        } catch (DuplicateKeyException twice) {
            timetable.releasePlace(session.getId());
            throw trialLimit();
        }
        mail.send(BookingMail.trialBooked(
                booking.getProspect().email(),
                name,
                timetableClass.getName(),
                session.getStartsAt(),
                locationGuard.zoneOf(session.getLocationId())));
        return new TrialResultDto(booking.getId(), session.getId(), timetableClass.getName(), session.getStartsAt());
    }

    private ClassSession requireSession(String sessionId) {
        ClassSession session = mongoTemplate.findById(sessionId, ClassSession.class);
        if (session == null) {
            throw ApiProblems.notFound();
        }
        return session;
    }

    /** The class takes bookings, and the session is scheduled and has not started. */
    private TimetableClass requireBookable(ClassSession session) {
        TimetableClass timetableClass = mongoTemplate.findById(session.getClassId(), TimetableClass.class);
        if (timetableClass == null || TimetableClass.BOOKING_OFF.equals(timetableClass.getBooking())) {
            throw ApiProblems.conflict(ProblemTypes.BOOKING_OFF, "This class takes no bookings.");
        }
        if (!ClassSession.SCHEDULED.equals(session.getState())
                || BookingSettlement.started(session.getStartsAt(), clock.instant())) {
            throw ApiProblems.conflict(ProblemTypes.BOOKING_OFF, "This class has started or is cancelled.");
        }
        return timetableClass;
    }

    /** The member a booking is for: the caller's own, or one they pay for or look after. */
    private Member requireMemberFor(String athleteId, String memberId) {
        Set<String> reachable = reachableMembers(athleteId);
        String target = memberId;
        if (target == null) {
            Member own = linked(athleteId);
            target = own == null ? null : own.getId();
        }
        if (target == null || !reachable.contains(target)) {
            throw ApiProblems.forbidden();
        }
        Member member = mongoTemplate.findById(target, Member.class);
        if (member == null || Member.DELETED.equals(member.getState())) {
            throw ApiProblems.forbidden();
        }
        return member;
    }

    /** The caller's own member, the members their payer pays for, and the members they are guardian of. */
    private Set<String> reachableMembers(String athleteId) {
        Set<String> ids = new LinkedHashSet<>();
        Member own = linked(athleteId);
        if (own != null) {
            ids.add(own.getId());
            mongoTemplate.find(Query.query(Criteria.where("guardianIds").is(own.getId())), Member.class).stream()
                    .map(Member::getId)
                    .forEach(ids::add);
        }
        for (Payer payer :
                mongoTemplate.find(Query.query(Criteria.where("athleteId").is(athleteId)), Payer.class)) {
            if (payer.getMemberIds() != null) {
                ids.addAll(payer.getMemberIds());
            }
        }
        return ids;
    }

    private Member linked(String athleteId) {
        return mongoTemplate.findOne(
                Query.query(
                        Criteria.where("athleteId").is(athleteId).and("state").ne(Member.DELETED)),
                Member.class);
    }

    private Set<String> bookingLocations() {
        Set<String> on = new LinkedHashSet<>();
        featureFlags.locations().forEach((locationId, flags) -> {
            if (Boolean.TRUE.equals(flags.get(FeatureFlag.BOOKING.wireName()))) {
                on.add(locationId);
            }
        });
        return on;
    }

    private void guardStaff(String locationId) {
        locationGuard.requireUsable(locationId, locationId);
        featureGuard.require(FeatureFlag.BOOKING, locationId);
        locationGuard.requireReach(locationId);
    }

    /** A coach changes only their own slots; an owner or manager any coach's. */
    private static void requireOwnSlot(String coachId) {
        StaffAccess.current()
                .filter(staff -> staff.role() == StaffRole.COACH)
                .filter(staff -> !Objects.equals(staff.staffLoginId(), coachId))
                .ifPresent(staff -> {
                    throw ApiProblems.forbiddenRole("A coach manages only their own private lessons.");
                });
    }

    private static ResponseStatusException alreadyBooked() {
        return ApiProblems.conflict(ProblemTypes.ALREADY_BOOKED, "This class is already booked.");
    }

    private static ResponseStatusException trialLimit() {
        return ApiProblems.conflict(ProblemTypes.TRIAL_LIMIT, "You have already booked a trial here.");
    }

    private BookingDto toDto(Booking booking) {
        String memberName;
        if (booking.getProspect() != null) {
            memberName = booking.getProspect().name();
        } else {
            Member member = mongoTemplate.findById(booking.getMemberId(), Member.class);
            memberName = member == null ? null : member.getName();
        }
        String className = null;
        if (booking.getSessionId() != null) {
            ClassSession session = mongoTemplate.findById(booking.getSessionId(), ClassSession.class);
            className = settlement.className(session == null ? null : session.getClassId());
        } else if (booking.getPrivateSlotId() != null) {
            className = "Private lesson";
        }
        Integer position = Booking.WAITLISTED.equals(booking.getState()) ? waitlistPosition(booking) : null;
        return new BookingDto(
                booking.getId(),
                booking.getSessionId(),
                booking.getPrivateSlotId(),
                booking.getLocationId(),
                booking.getMemberId(),
                memberName,
                booking.getProspect() != null,
                className,
                booking.getStartsAt(),
                booking.getEndsAt(),
                booking.getState(),
                position,
                booking.getRule(),
                booking.getFee(),
                settlement.currency(booking.getLocationId()),
                booking.getPayment(),
                booking.getVersion());
    }

    /** 1 for the first person waiting: those who joined earlier, the id breaking a tie. */
    private int waitlistPosition(Booking booking) {
        Criteria earlier = new Criteria()
                .orOperator(
                        Criteria.where("waitlistedAt").lt(booking.getWaitlistedAt()),
                        Criteria.where("waitlistedAt")
                                .is(booking.getWaitlistedAt())
                                .and("_id")
                                .lt(new ObjectId(booking.getId())));
        long ahead = mongoTemplate.count(
                Query.query(new Criteria()
                        .andOperator(
                                Criteria.where("sessionId")
                                        .is(booking.getSessionId())
                                        .and("state")
                                        .is(Booking.WAITLISTED),
                                earlier)),
                Booking.class);
        return (int) ahead + 1;
    }

    private BookingRulesDto toDto(BookingRules rules) {
        String currency = settlement.currency(rules.getId());
        return new BookingRulesDto(
                rules.getId(),
                rules.getCancelWindowHours(),
                rules.getLateRule(),
                rules.getLateFee(),
                currency,
                rules.getWaitlistCutOffHours(),
                rules.getTrialLimit(),
                LateRules.describe(rules, currency),
                rules.getVersion());
    }

    private List<PrivateSlotDto> toSlotDtos(List<PrivateSlot> slots) {
        Map<String, String> names = new HashMap<>();
        return slots.stream()
                .map(slot -> new PrivateSlotDto(
                        slot.getId(),
                        slot.getCoachId(),
                        names.computeIfAbsent(slot.getCoachId(), id -> {
                            StaffLogin coach = mongoTemplate.findById(id, StaffLogin.class);
                            return coach == null ? null : coach.getDisplayName();
                        }),
                        slot.getLocationId(),
                        slot.getStartsAt(),
                        slot.getDurationMinutes(),
                        slot.getPrice(),
                        slot.getCurrency(),
                        slot.getState(),
                        slot.getVersion()))
                .toList();
    }
}

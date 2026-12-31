package com.bjjeire.api.memberapp;

import com.bjjeire.api.belt.BeltSystem;
import com.bjjeire.api.belt.Promotion;
import com.bjjeire.api.belt.PromotionRecorded;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.billing.PaymentFailed;
import com.bjjeire.api.booking.Booking;
import com.bjjeire.api.booking.BookingConfirmed;
import com.bjjeire.api.booking.WaitlistPlaceOpened;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagContext;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Sends the four member notices. Push when a phone has that kind on and the push service accepts it; otherwise email,
 * unless the member turned that kind off for email too. A second delivery of the same notice does nothing.
 *
 * <p>The booking, billing and belt features keep their own mail. This adds the phone, and a short email when the phone
 * cannot take the notice. With the member app on, a member can therefore receive both.
 */
@Component
@Slf4j
public class MemberAppNotifier {
    private final MongoTemplate mongoTemplate;
    private final WebPushTransport push;
    private final MemberAppMailSender mail;
    private final FeatureFlagService featureFlags;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final TransactionTemplate claims;

    /** Wires the collaborators. The claim commits on its own, so a duplicate does not abort the listener. */
    public MemberAppNotifier(
            MongoTemplate mongoTemplate,
            WebPushTransport push,
            MemberAppMailSender mail,
            FeatureFlagService featureFlags,
            ObjectMapper objectMapper,
            Clock clock,
            PlatformTransactionManager transactions) {
        this.mongoTemplate = mongoTemplate;
        this.push = push;
        this.mail = mail;
        this.featureFlags = featureFlags;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.claims = new TransactionTemplate(transactions);
        this.claims.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** A place was taken (#9272). */
    public void onBookingConfirmed(BookingConfirmed event) {
        Booking booking = mongoTemplate.findById(event.bookingId(), Booking.class);
        if (booking == null || booking.getMemberId() == null) {
            return;
        }
        String name = className(booking);
        tell(
                "booking",
                booking.getId(),
                booking.getMemberId(),
                booking.getLocationId(),
                "Your booking is confirmed",
                "Your place in " + name + " is booked.");
    }

    /** A waitlist place became a booking (#9272). */
    public void onWaitlistPlaceOpened(WaitlistPlaceOpened event) {
        Booking booking = mongoTemplate.findById(event.bookingId(), Booking.class);
        if (booking == null || booking.getMemberId() == null) {
            return;
        }
        String name = className(booking);
        tell(
                "waitlist",
                booking.getId(),
                booking.getMemberId(),
                booking.getLocationId(),
                "A place opened for you",
                "A place opened in " + name + " and it is yours.");
    }

    /** A charge failed (#9272). */
    public void onPaymentFailed(PaymentFailed event) {
        Payment payment = mongoTemplate.findById(event.paymentId(), Payment.class);
        if (payment == null || payment.getMemberId() == null) {
            return;
        }
        tell(
                "payment",
                payment.getId(),
                payment.getMemberId(),
                payment.getLocationId(),
                "A payment did not go through",
                "A payment did not go through. Open the app to see what to do next.");
    }

    /** A promotion was stored (#9272). */
    public void onPromotionRecorded(PromotionRecorded event) {
        Promotion promotion = mongoTemplate.findById(event.promotionId(), Promotion.class);
        if (promotion == null || promotion.getMemberId() == null) {
            return;
        }
        tell(
                "promotion",
                promotion.getId(),
                promotion.getMemberId(),
                promotion.getLocationId(),
                "Your promotion was recorded",
                "Your promotion to " + rankName(promotion) + " was recorded.");
    }

    private String rankName(Promotion promotion) {
        if (promotion.getToRank() == null) {
            return "your next rank";
        }
        BeltSystem system = promotion.getBeltSystemId() == null
                ? null
                : mongoTemplate.findById(promotion.getBeltSystemId(), BeltSystem.class);
        return system == null
                ? promotion.getToRank()
                : system.rankLabel(promotion.getToRank(), promotion.getToStripes());
    }

    private void tell(String kind, String sourceId, String memberId, String locationId, String subject, String body) {
        if (!appOn(locationId) || !claim(kind, sourceId)) {
            return;
        }
        Member member = mongoTemplate.findById(memberId, Member.class);
        if (member == null || Member.DELETED.equals(member.getState())) {
            return;
        }
        if (pushAll(memberId, kind, payload(kind, subject, body))
                || !emailAllows(memberId, kind)
                || member.getEmail() == null
                || member.getEmail().isBlank()) {
            return;
        }
        mail.send(new MailMessage(member.getEmail(), subject, body));
    }

    private boolean pushAll(String memberId, String kind, String payload) {
        boolean pushed = false;
        List<PushSubscription> phones =
                mongoTemplate.find(Query.query(Criteria.where("memberId").is(memberId)), PushSubscription.class);
        for (PushSubscription phone : phones) {
            pushed = pushOne(phone, kind, payload) || pushed;
        }
        return pushed;
    }

    private boolean pushOne(PushSubscription phone, String kind, String payload) {
        if (phone.getKinds() == null || !phone.getKinds().allows(kind)) {
            return false;
        }
        boolean accepted = phone.getKeys() != null
                && push.send(
                        phone.getEndpoint(),
                        phone.getKeys().getP256dh(),
                        phone.getKeys().getAuth(),
                        payload);
        if (!accepted) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(phone.getId())),
                    Update.update("lastFailureAt", clock.instant()),
                    PushSubscription.class);
        }
        return accepted;
    }

    private boolean appOn(String locationId) {
        FeatureFlagContext context = locationId == null || locationId.isBlank()
                ? FeatureFlagContext.anonymous()
                : FeatureFlagContext.at(locationId);
        return featureFlags.isEnabled(FeatureFlag.MEMBER_APP, context);
    }

    /**
     * @return false when this notice was already claimed. The insert commits in its own transaction. A failed write
     *     aborts only that transaction, so the listener can still mark its event complete.
     */
    private boolean claim(String kind, String sourceId) {
        DataIntegrityViolationException conflict = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                claims.execute(status -> {
                    mongoTemplate.insert(MemberAppDelivery.builder()
                            .id(MemberAppDelivery.idFor(kind, sourceId))
                            .at(clock.instant())
                            .build());
                    return null;
                });
                return true;
            } catch (DuplicateKeyException already) {
                return false;
            } catch (DataIntegrityViolationException raced) {
                conflict = raced;
            }
        }
        if (conflict == null) {
            return false;
        }
        throw conflict;
    }

    private boolean emailAllows(String memberId, String kind) {
        NotificationPreference stored = mongoTemplate.findOne(
                Query.query(Criteria.where("memberId").is(memberId)), NotificationPreference.class);
        return stored == null || stored.allows(kind);
    }

    private String className(Booking booking) {
        if (booking.getSessionId() == null) {
            return "your private lesson";
        }
        ClassSession session = mongoTemplate.findById(booking.getSessionId(), ClassSession.class);
        if (session == null || session.getClassId() == null) {
            return "your class";
        }
        TimetableClass timetableClass = mongoTemplate.findById(session.getClassId(), TimetableClass.class);
        if (timetableClass == null
                || timetableClass.getName() == null
                || timetableClass.getName().isBlank()) {
            return "your class";
        }
        return timetableClass.getName();
    }

    private String payload(String kind, String title, String body) {
        try {
            return objectMapper.writeValueAsString(Map.of("kind", kind, "title", title, "body", body));
        } catch (JacksonException failure) {
            log.warn("Member app notice had no push payload");
            return "";
        }
    }
}

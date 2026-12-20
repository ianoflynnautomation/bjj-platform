package com.bjjeire.api.memberapp;

import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.memberapp.MemberAppDtos.AthleteOrganisationsDto;
import com.bjjeire.api.memberapp.MemberAppDtos.KindsCommand;
import com.bjjeire.api.memberapp.MemberAppDtos.KindsDto;
import com.bjjeire.api.memberapp.MemberAppDtos.OrganisationChoiceDto;
import com.bjjeire.api.memberapp.MemberAppDtos.PushSubscriptionDto;
import com.bjjeire.api.memberapp.MemberAppDtos.SubscribeCommand;
import com.bjjeire.api.organisation.OrganisationSettings;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/** Subscriptions and the organisation chooser. Notices themselves are {@link MemberAppNotifier}'s. */
@Service
public class MemberAppServiceImpl implements MemberAppService {
    private final MongoTemplate mongoTemplate;
    private final AthleteOrganisationIndex organisations;
    private final BjjEireProperties properties;
    private final Clock clock;

    /** Wires the collaborators. */
    public MemberAppServiceImpl(
            MongoTemplate mongoTemplate,
            AthleteOrganisationIndex organisations,
            BjjEireProperties properties,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.organisations = organisations;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public PushSubscriptionDto subscribe(String athleteId, SubscribeCommand command) {
        Member member = requireMember(athleteId);
        String endpoint = command.endpoint().trim();
        if (!endpoint.startsWith("https://")) {
            throw ApiProblems.validation("Endpoint", "The push endpoint must be an https URL.", "FIELD_INVALID");
        }
        if (mongoTemplate.exists(Query.query(Criteria.where("endpoint").is(endpoint)), PushSubscription.class)) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "That phone is already registered.");
        }
        PushSubscription stored = mongoTemplate.insert(PushSubscription.builder()
                .id(new ObjectId().toHexString())
                .memberId(member.getId())
                .endpoint(endpoint)
                .keys(PushSubscription.Keys.builder()
                        .p256dh(command.keys().p256dh())
                        .auth(command.keys().auth())
                        .build())
                .kinds(PushSubscription.Kinds.allOn())
                .createdAt(clock.instant())
                .build());
        return toDto(stored);
    }

    @Override
    public List<PushSubscriptionDto> subscriptions(String athleteId) {
        Member member = requireMember(athleteId);
        return mongoTemplate
                .find(Query.query(Criteria.where("memberId").is(member.getId())), PushSubscription.class)
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    public PushSubscriptionDto kinds(String athleteId, String subscriptionId, KindsCommand command) {
        PushSubscription stored = requireOwn(athleteId, subscriptionId);
        stored.setKinds(kinds(command));
        mongoTemplate.save(stored);
        return toDto(stored);
    }

    @Override
    public void unsubscribe(String athleteId, String subscriptionId) {
        PushSubscription stored = requireOwn(athleteId, subscriptionId);
        mongoTemplate.remove(stored);
    }

    @Override
    public KindsDto notificationKinds(String athleteId) {
        Member member = requireMember(athleteId);
        NotificationPreference stored = preference(member.getId());
        return stored == null ? KindsDto.allOn() : KindsDto.from(stored);
    }

    @Override
    public KindsDto setNotificationKinds(String athleteId, KindsCommand command) {
        Member member = requireMember(athleteId);
        NotificationPreference stored = preference(member.getId());
        if (stored == null) {
            stored = NotificationPreference.builder()
                    .id(new ObjectId().toHexString())
                    .memberId(member.getId())
                    .build();
        }
        stored.setBooking(command.booking());
        stored.setWaitlist(command.waitlist());
        stored.setPayment(command.payment());
        stored.setPromotion(command.promotion());
        mongoTemplate.save(stored);
        return KindsDto.from(stored);
    }

    @Override
    public AthleteOrganisationsDto organisations(String athleteId) {
        OrganisationSettings settings = mongoTemplate.findOne(new Query(), OrganisationSettings.class);
        String slug = text(
                settings == null ? null : settings.getSlug(),
                properties.organisation().slug());
        String name = text(
                settings == null ? null : settings.getName(),
                properties.organisation().name());
        String logo = settings == null || settings.getLogoUrl() == null ? "" : settings.getLogoUrl();
        Map<String, OrganisationChoiceDto> choices = new LinkedHashMap<>();
        choices.put(slug, new OrganisationChoiceDto(slug, name, properties.publicSiteUrl(), logo, true));
        for (AthleteOrganisation other : organisations.organisations(athleteId)) {
            addOther(choices, other);
        }
        return new AthleteOrganisationsDto(athleteId, List.copyOf(choices.values()));
    }

    private static void addOther(Map<String, OrganisationChoiceDto> choices, AthleteOrganisation other) {
        if (other == null || other.id() == null || other.id().isBlank() || choices.containsKey(other.id())) {
            return;
        }
        choices.put(
                other.id(),
                new OrganisationChoiceDto(
                        other.id(),
                        other.name() == null ? other.id() : other.name(),
                        other.url() == null ? "" : other.url(),
                        other.logoUrl() == null ? "" : other.logoUrl(),
                        false));
    }

    private static String text(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private Member requireMember(String athleteId) {
        Member member = mongoTemplate.findOne(
                Query.query(
                        Criteria.where("athleteId").is(athleteId).and("state").ne(Member.DELETED)),
                Member.class);
        if (member == null) {
            throw ApiProblems.notFound();
        }
        return member;
    }

    private PushSubscription requireOwn(String athleteId, String subscriptionId) {
        Member member = requireMember(athleteId);
        PushSubscription stored = mongoTemplate.findById(subscriptionId, PushSubscription.class);
        if (stored == null || !member.getId().equals(stored.getMemberId())) {
            throw ApiProblems.notFound();
        }
        return stored;
    }

    private NotificationPreference preference(String memberId) {
        return mongoTemplate.findOne(
                Query.query(Criteria.where("memberId").is(memberId)), NotificationPreference.class);
    }

    private static PushSubscription.Kinds kinds(KindsCommand command) {
        return PushSubscription.Kinds.builder()
                .booking(command.booking())
                .waitlist(command.waitlist())
                .payment(command.payment())
                .promotion(command.promotion())
                .build();
    }

    private PushSubscriptionDto toDto(PushSubscription stored) {
        return new PushSubscriptionDto(stored.getId(), stored.getEndpoint(), KindsDto.from(stored.getKinds()));
    }
}

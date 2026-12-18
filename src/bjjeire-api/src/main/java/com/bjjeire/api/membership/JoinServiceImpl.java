package com.bjjeire.api.membership;

import com.bjjeire.api.billing.BillingDtos.HostedPageDto;
import com.bjjeire.api.billing.BillingService;
import com.bjjeire.api.billing.Discount;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.member.MemberDto;
import com.bjjeire.api.member.MemberIdentity;
import com.bjjeire.api.member.MemberService;
import com.bjjeire.api.member.MemberWaiver;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.member.SaveMemberCommand;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureGuard;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Joining online (spec 010 #9211, #9212). Everything that can refuse is checked first; then the processor customer and
 * the hosted setup page are made, so a processor that cannot be reached stores nothing. The payer, members, memberships
 * and first invoice are stored in one transaction: a member who already exists stores none of it.
 */
@Service
public class JoinServiceImpl implements JoinService {
    static final String JOIN_PATH = "/join";
    static final String COMPLETE_PATH = "/join/complete";

    private final MongoTemplate mongoTemplate;
    private final MemberService members;
    private final MembershipService memberships;
    private final BillingService billing;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final TransactionOperations transactions;
    private final BjjEireProperties properties;
    private final Clock clock;

    /** Wires the collaborators. */
    public JoinServiceImpl(
            MongoTemplate mongoTemplate,
            MemberService members,
            MembershipService memberships,
            BillingService billing,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            TransactionOperations transactions,
            BjjEireProperties properties,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.members = members;
        this.memberships = memberships;
        this.billing = billing;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.transactions = transactions;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public JoinResultDto join(JoinCommand command, String athleteId) {
        String locationId = locationGuard.requireOpen(command.locationId()).id();
        featureGuard.require(FeatureFlag.GYM, locationId);
        featureGuard.require(FeatureFlag.BILLING, locationId);
        if (command.waiver() == null) {
            throw ApiProblems.validation("Waiver", "Read and sign the waiver to join.", "WAIVER_REQUIRED");
        }
        if (command.members().stream().filter(JoinCommand.JoinMember::self).count() > 1) {
            throw ApiProblems.validation("Members", "Only one member can be you.", "SELF_TWICE");
        }
        String email = MemberIdentity.email(command.payer().email());
        if (email == null || email.indexOf('@') < 0) {
            throw ApiProblems.validation("Payer.Email", "Enter an email address.", "EMAIL_INVALID");
        }
        requirePlan(command.planId(), locationId);
        Optional<Discount> discount = billing.discountForJoin(command.discountCode(), command.planId());
        billing.requirePaymentAccount(locationId);

        Payer payer = Payer.builder()
                .id(new ObjectId().toHexString())
                .athleteId(athleteId)
                .name(command.payer().name().trim())
                .email(email)
                .processorCustomerRefs(new LinkedHashMap<>())
                .version(0L)
                .build();
        String site = properties.publicSiteUrl();
        HostedPageDto setup = billing.startSetup(payer, locationId, site + COMPLETE_PATH, site + JOIN_PATH);

        return Objects.requireNonNull(transactions.execute(status -> {
            MemberWaiver waiver = new MemberWaiver(
                    command.waiver().version().trim(),
                    clock.instant(),
                    command.waiver().signedBy().trim());
            List<String> memberIds = new ArrayList<>();
            for (JoinCommand.JoinMember joining : command.members()) {
                MemberDto member = members.create(new SaveMemberCommand(
                        joining.name(),
                        joining.self() ? email : joining.email(),
                        null,
                        joining.dateOfBirth(),
                        locationId,
                        payer.getId(),
                        List.of(),
                        waiver,
                        joining.self() ? athleteId : null,
                        null,
                        null));
                memberIds.add(member.id());
                if (joining.self()) {
                    payer.setMemberId(member.id());
                }
            }
            payer.setMemberIds(memberIds);
            mongoTemplate.insert(payer);
            List<String> membershipIds = new ArrayList<>();
            for (String memberId : memberIds) {
                MembershipDto opened =
                        memberships.open(new OpenMembershipCommand(memberId, command.planId(), locationId, null));
                membershipIds.add(opened.id());
                discount.ifPresent(taken -> mongoTemplate.updateFirst(
                        Query.query(Criteria.where("_id").is(opened.id())),
                        new Update().addToSet("discountIds", taken.getId()),
                        Membership.class));
            }
            List<Membership> stored =
                    mongoTemplate.find(Query.query(Criteria.where("_id").in(membershipIds)), Membership.class);
            stored.sort(java.util.Comparator.comparing(membership -> membershipIds.indexOf(membership.getId())));
            String invoiceId = billing.raiseFirst(stored).orElse(null);
            return new JoinResultDto(
                    payer.getId(), List.copyOf(memberIds), List.copyOf(membershipIds), invoiceId, setup.url());
        }));
    }

    private void requirePlan(String planId, String locationId) {
        MembershipPlan plan = mongoTemplate.findById(planId, MembershipPlan.class);
        if (plan == null
                || !plan.isActive()
                || plan.getLocationIds() == null
                || !plan.getLocationIds().contains(locationId)) {
            throw ApiProblems.notFound();
        }
    }
}

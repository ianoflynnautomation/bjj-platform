package com.bjjeire.api.member;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureGuard;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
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

/** Stores members and payers. A membership is opened by the caller when a plan is named. */
@Service
public class MemberServiceImpl implements MemberService {
    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final AuditRecorder auditRecorder;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final Clock clock;

    /** Wires the collaborators. */
    public MemberServiceImpl(
            MongoTemplate mongoTemplate,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            AuditRecorder auditRecorder,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.auditRecorder = auditRecorder;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    public MemberDto create(SaveMemberCommand command) {
        Prepared prepared = prepare(command, null);
        Member member = Member.builder()
                .id(new ObjectId().toHexString())
                .name(command.name().trim())
                .email(prepared.email())
                .phone(blank(command.phone()))
                .dateOfBirth(prepared.dateOfBirth())
                .identityKey(prepared.identityKey())
                .homeLocationId(command.homeLocationId())
                .payerId(blank(command.payerId()))
                .guardianIds(list(command.guardianIds()))
                .waiver(command.waiver())
                .athleteId(blank(command.athleteId()))
                .state(Member.INACTIVE)
                .createdAt(clock.instant())
                .version(0L)
                .build();
        insert(member);
        auditRecorder.record(AuditAction.Create, Member.ENTITY_NAME, member.getId(), 1);
        return MemberMapper.toDto(member);
    }

    @Override
    public MemberDto update(String id, SaveMemberCommand command) {
        Member member = live(id);
        guard(member.getHomeLocationId());
        Versions.requireMatch(command.version(), member.getVersion());
        Prepared prepared = prepare(command, id);
        member.setName(command.name().trim());
        member.setEmail(prepared.email());
        member.setPhone(blank(command.phone()));
        member.setDateOfBirth(prepared.dateOfBirth());
        member.setIdentityKey(prepared.identityKey());
        member.setHomeLocationId(command.homeLocationId());
        member.setPayerId(blank(command.payerId()));
        member.setGuardianIds(list(command.guardianIds()));
        member.setWaiver(command.waiver());
        member.setAthleteId(blank(command.athleteId()));
        member.setVersion(member.getVersion() + 1);
        save(member);
        auditRecorder.record(AuditAction.Update, Member.ENTITY_NAME, member.getId(), 1);
        return MemberMapper.toDto(member);
    }

    @Override
    public MemberDto get(String id) {
        Member member = find(id);
        guard(member.getHomeLocationId());
        return MemberMapper.toDto(member);
    }

    @Override
    public PagedResponse<MemberDto> list(PaginationRequest page, Collection<String> locationIds, List<String> onlyIds) {
        if (locationIds.isEmpty() || onlyIds != null && onlyIds.isEmpty()) {
            return PagedResponses.of(List.of(), page, 0);
        }
        Query query = new Query(criteria(locationIds, onlyIds));
        long total = mongoTemplate.count(query, Member.class);
        query.with(Sort.by("name"));
        query.skip((long) (page.page() - 1) * page.pageSize()).limit(page.pageSize());
        List<MemberDto> items = mongoTemplate.find(query, Member.class).stream()
                .map(MemberMapper::toDto)
                .toList();
        return PagedResponses.of(items, page, total);
    }

    @Override
    public MemberDto erase(String id) {
        Member member = live(id);
        guard(member.getHomeLocationId());
        member.setName("");
        member.setEmail(null);
        member.setPhone(null);
        member.setDateOfBirth(null);
        member.setIdentityKey(null);
        member.setAthleteId(null);
        member.setWaiver(null);
        member.setState(Member.DELETED);
        member.setVersion(member.getVersion() + 1);
        save(member);
        String memberId = member.getId();
        transactions.executeWithoutResult(status -> events.publishEvent(new MemberErased(memberId)));
        auditRecorder.record(AuditAction.MemberErased, Member.ENTITY_NAME, memberId, 1);
        return MemberMapper.toDto(member);
    }

    @Override
    public PayerDto savePayer(SavePayerCommand command) {
        if (command.memberId() != null) {
            live(command.memberId());
        }
        Payer payer = Payer.builder()
                .id(new ObjectId().toHexString())
                .memberId(blank(command.memberId()))
                .name(command.name().trim())
                .email(MemberIdentity.email(command.email()))
                .memberIds(list(command.memberIds()))
                .version(0L)
                .build();
        mongoTemplate.insert(payer);
        auditRecorder.record(AuditAction.Create, Payer.ENTITY_NAME, payer.getId(), 1);
        return MemberMapper.toDto(payer);
    }

    @Override
    public List<PayerDto> payers(Collection<String> locationIds) {
        if (locationIds.isEmpty()) {
            return List.of();
        }
        List<String> memberIds = mongoTemplate
                .find(
                        Query.query(Criteria.where("homeLocationId")
                                .in(locationIds)
                                .and("state")
                                .ne(Member.DELETED)),
                        Member.class)
                .stream()
                .map(Member::getId)
                .toList();
        if (memberIds.isEmpty()) {
            return List.of();
        }
        Query query = Query.query(new Criteria()
                .orOperator(
                        Criteria.where("memberId").in(memberIds),
                        Criteria.where("memberIds").in(memberIds)));
        return mongoTemplate.find(query, Payer.class).stream()
                .map(MemberMapper::toDto)
                .toList();
    }

    private Prepared prepare(SaveMemberCommand command, String currentId) {
        guard(command.homeLocationId());
        String email = MemberIdentity.email(command.email());
        if (email != null && email.indexOf('@') < 0) {
            throw ApiProblems.validation("Email", "Enter an email address.", "EMAIL_INVALID");
        }
        String dob = blank(command.dateOfBirth());
        if (dob != null) {
            parseDob(dob);
        }
        String key = identityKey(command.name(), email, dob);
        refuseDuplicate("email", email, currentId);
        refuseDuplicate("identityKey", key, currentId);
        refuseDuplicate("athleteId", blank(command.athleteId()), currentId);
        return new Prepared(email, dob, key);
    }

    private void guard(String locationId) {
        locationGuard.requireOpen(locationId);
        featureGuard.require(FeatureFlag.GYM, locationId);
        locationGuard.requireReach(locationId);
    }

    private static String identityKey(String name, String email, String dob) {
        if (email != null) {
            return null;
        }
        if (dob == null) {
            throw ApiProblems.validation(
                    "DateOfBirth", "A member without an email needs a date of birth.", "IDENTITY_REQUIRED");
        }
        return MemberIdentity.key(name, dob);
    }

    private void refuseDuplicate(String field, String value, String currentId) {
        if (value == null) {
            return;
        }
        Query query = Query.query(Criteria.where(field).is(value).and("state").ne(Member.DELETED));
        Member existing = mongoTemplate.findOne(query, Member.class);
        if (existing != null && !existing.getId().equals(currentId)) {
            throw exists();
        }
    }

    @Override
    public InsightsOptOutDto insightsOptOut(String athleteId) {
        return new InsightsOptOutDto(ownMember(athleteId).isInsightsOptOut());
    }

    @Override
    public InsightsOptOutDto setInsightsOptOut(String athleteId, boolean optOut) {
        Member member = mongoTemplate.findAndModify(
                ownMemberQuery(athleteId),
                new Update().set("insightsOptOut", optOut).inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Member.class);
        if (member == null) {
            throw ApiProblems.notFound();
        }
        return new InsightsOptOutDto(member.isInsightsOptOut());
    }

    private Member ownMember(String athleteId) {
        Member member = mongoTemplate.findOne(ownMemberQuery(athleteId), Member.class);
        if (member == null) {
            throw ApiProblems.notFound();
        }
        return member;
    }

    private static Query ownMemberQuery(String athleteId) {
        return Query.query(
                Criteria.where("athleteId").is(athleteId).and("state").ne(Member.DELETED));
    }

    private Member live(String id) {
        Member member = find(id);
        if (Member.DELETED.equals(member.getState())) {
            throw ApiProblems.notFound();
        }
        return member;
    }

    private Member find(String id) {
        Member member = mongoTemplate.findById(id, Member.class);
        if (member == null) {
            throw ApiProblems.notFound();
        }
        return member;
    }

    private void insert(Member member) {
        try {
            mongoTemplate.insert(member);
        } catch (DuplicateKeyException exception) {
            throw exists();
        }
    }

    private void save(Member member) {
        try {
            mongoTemplate.save(member);
        } catch (DuplicateKeyException exception) {
            throw exists();
        }
    }

    private static org.springframework.web.server.ResponseStatusException exists() {
        return ApiProblems.conflict(ProblemTypes.MEMBER_EXISTS, "A member with these details already exists.");
    }

    private static Criteria criteria(Collection<String> locationIds, List<String> onlyIds) {
        List<Criteria> parts = new ArrayList<>();
        parts.add(Criteria.where("state").ne(Member.DELETED));
        parts.add(Criteria.where("homeLocationId").in(locationIds));
        if (onlyIds != null) {
            parts.add(Criteria.where("_id").in(onlyIds));
        }
        return new Criteria().andOperator(parts);
    }

    private static void parseDob(String dob) {
        try {
            LocalDate.parse(dob);
        } catch (DateTimeParseException exception) {
            throw ApiProblems.validation("DateOfBirth", "Use a date.", "DATE_INVALID");
        }
    }

    private static String blank(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static List<String> list(List<String> values) {
        return values == null ? List.of() : List.copyOf(values);
    }

    private record Prepared(String email, String dateOfBirth, String identityKey) {}
}

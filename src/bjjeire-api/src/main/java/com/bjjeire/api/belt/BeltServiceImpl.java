package com.bjjeire.api.belt;

import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.belt.BeltDtos.BeltRankDto;
import com.bjjeire.api.belt.BeltDtos.BeltSystemDto;
import com.bjjeire.api.belt.BeltDtos.CurriculumItemDto;
import com.bjjeire.api.belt.BeltDtos.HeldRankDto;
import com.bjjeire.api.belt.BeltDtos.ImportRankCommand;
import com.bjjeire.api.belt.BeltDtos.MemberBeltsDto;
import com.bjjeire.api.belt.BeltDtos.ProgressDto;
import com.bjjeire.api.belt.BeltDtos.PromotionDto;
import com.bjjeire.api.belt.BeltDtos.RankRequirementDto;
import com.bjjeire.api.belt.BeltDtos.ReadinessDto;
import com.bjjeire.api.belt.BeltDtos.RecordPromotionCommand;
import com.bjjeire.api.belt.BeltDtos.SaveBeltSystemCommand;
import com.bjjeire.api.belt.BeltDtos.SaveCurriculumItemCommand;
import com.bjjeire.api.belt.BeltDtos.SaveRankRequirementCommand;
import com.bjjeire.api.belt.BeltDtos.SignOffCommand;
import com.bjjeire.api.belt.BeltDtos.SignOffDto;
import com.bjjeire.api.belt.BeltDtos.StepDto;
import com.bjjeire.api.belt.Readiness.Result;
import com.bjjeire.api.belt.Readiness.Step;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.common.StaffPermission;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.LocationState;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.staff.StaffLogin;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import com.bjjeire.api.web.FeatureGuard;
import com.bjjeire.api.web.ProblemTypes;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Belt systems, requirements, readiness and promotions. A promotion moves the member's rank with a write that matches
 * the promotion the caller read, so of two identical promotions recorded at once one is kept (spec edge case).
 */
@Service
@Profile("!seeder")
public class BeltServiceImpl implements BeltService {
    private static final DateTimeFormatter MAIL_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final FeatureFlagService featureFlags;
    private final AuditRecorder auditRecorder;
    private final AuditInfoProvider auditInfo;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final Clock clock;
    private final BeltMailSender mailSender;

    /** Wires the collaborators. */
    public BeltServiceImpl(
            MongoTemplate mongoTemplate,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            FeatureFlagService featureFlags,
            AuditRecorder auditRecorder,
            AuditInfoProvider auditInfo,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            Clock clock,
            BeltMailSender mailSender) {
        this.mongoTemplate = mongoTemplate;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.featureFlags = featureFlags;
        this.auditRecorder = auditRecorder;
        this.auditInfo = auditInfo;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
        this.mailSender = mailSender;
    }

    @Override
    public List<BeltSystemDto> systems(String locationId) {
        if (locationId != null) {
            featureGuard.require(FeatureFlag.BELT_TRACKING, locationId);
            locationGuard.requireReach(locationId);
        }
        return allSystems().stream()
                .filter(system -> locationId == null || system.usedAt(locationId))
                .map(BeltServiceImpl::toDto)
                .toList();
    }

    @Override
    public BeltSystemDto createSystem(SaveBeltSystemCommand command) {
        validateRanks(command.ranks());
        BeltSystem system = BeltSystem.builder()
                .id(new ObjectId().toHexString())
                .name(command.name().trim())
                .kind(BeltSystem.CUSTOM)
                .ranks(toRanks(command.ranks()))
                .locationIds(locations(command.locationIds(), List.of()))
                .createdAt(clock.instant())
                .version(0L)
                .build();
        mongoTemplate.insert(system);
        auditRecorder.record(AuditAction.Create, BeltSystem.ENTITY_NAME, system.getId(), 1);
        return toDto(system);
    }

    @Override
    public BeltSystemDto updateSystem(String id, SaveBeltSystemCommand command) {
        BeltSystem system = system(id);
        if (command.version() == null) {
            throw ApiProblems.validation("Version", "Send the version you read.", "FIELD_REQUIRED");
        }
        validateRanks(command.ranks());
        requireHeldRanksFit(id, system, command.ranks());
        List<String> locationIds = locations(command.locationIds(), system.getLocationIds());
        long matched = mongoTemplate
                .updateFirst(
                        Query.query(Criteria.where("_id").is(id).and("version").is(command.version())),
                        new Update()
                                .set("name", command.name().trim())
                                .set("ranks", toRanks(command.ranks()))
                                .set("locationIds", locationIds)
                                .inc("version", 1),
                        BeltSystem.class)
                .getMatchedCount();
        if (matched == 0) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "Someone changed this belt system. Reload it.");
        }
        auditRecorder.record(AuditAction.Update, BeltSystem.ENTITY_NAME, id, 1);
        return toDto(system(id));
    }

    @Override
    public List<RankRequirementDto> requirements(String beltSystemId) {
        BeltSystem system = system(beltSystemId);
        return mongoTemplate
                .find(Query.query(Criteria.where("beltSystemId").is(beltSystemId)), RankRequirement.class)
                .stream()
                .sorted(Comparator.comparingInt(requirement -> Readiness.position(
                        system.getRanks(),
                        requirement.getStep().toRank(),
                        requirement.getStep().toStripe())))
                .map(BeltServiceImpl::toDto)
                .toList();
    }

    @Override
    public RankRequirementDto saveRequirement(SaveRankRequirementCommand command) {
        BeltSystem system = system(command.beltSystemId());
        requireStep(system, command.toRank(), command.toStripes(), "ToRank", "ToStripes");
        List<String> itemIds = command.curriculumItemIds() == null
                ? List.of()
                : List.copyOf(new LinkedHashSet<>(command.curriculumItemIds()));
        if (command.minClasses() == null
                && command.minWeeksAtRank() == null
                && command.minAge() == null
                && itemIds.isEmpty()) {
            throw ApiProblems.validation(
                    "MinClasses",
                    "Set at least one of classes, weeks, age or a curriculum technique.",
                    "REQUIREMENT_EMPTY");
        }
        if (!itemIds.isEmpty()
                && mongoTemplate.count(
                                Query.query(Criteria.where("_id")
                                        .in(itemIds)
                                        .and("beltSystemId")
                                        .is(system.getId())),
                                CurriculumItem.class)
                        != itemIds.size()) {
            throw ApiProblems.validation(
                    "CurriculumItemIds", "Choose techniques from this system's curriculum.", "CURRICULUM_UNKNOWN");
        }
        Step to = new Step(command.toRank(), command.toStripes());
        Step from = Readiness.previous(system.getRanks(), to).orElse(null);
        RankStep step = new RankStep(
                from == null ? null : from.rank(), from == null ? null : from.stripes(), to.rank(), to.stripes());
        Query query = Query.query(Criteria.where("beltSystemId")
                .is(system.getId())
                .and("step.toRank")
                .is(to.rank())
                .and("step.toStripe")
                .is(to.stripes()));
        Update update = new Update()
                .set("step", step)
                .set("curriculumItemIds", itemIds)
                .setOnInsert("beltSystemId", system.getId())
                .inc("version", 1);
        setOrUnset(update, "minClasses", command.minClasses());
        setOrUnset(update, "minWeeksAtRank", command.minWeeksAtRank());
        setOrUnset(update, "minAge", command.minAge());
        FindAndModifyOptions options =
                FindAndModifyOptions.options().upsert(true).returnNew(true);
        RankRequirement saved;
        try {
            saved = mongoTemplate.findAndModify(query, update, options, RankRequirement.class);
        } catch (DuplicateKeyException race) {
            // Two first saves for the same step: the second becomes a replacement.
            saved = mongoTemplate.findAndModify(query, update, options, RankRequirement.class);
        }
        RankRequirement stored = Objects.requireNonNull(saved);
        auditRecorder.record(AuditAction.Update, RankRequirement.ENTITY_NAME, stored.getId(), 1);
        return toDto(stored);
    }

    @Override
    public List<CurriculumItemDto> curriculum(String beltSystemId) {
        system(beltSystemId);
        return mongoTemplate
                .find(
                        Query.query(Criteria.where("beltSystemId").is(beltSystemId))
                                .with(Sort.by("name")),
                        CurriculumItem.class)
                .stream()
                .map(BeltServiceImpl::toDto)
                .toList();
    }

    @Override
    public CurriculumItemDto addCurriculumItem(SaveCurriculumItemCommand command) {
        BeltSystem system = system(command.beltSystemId());
        CurriculumItem item = CurriculumItem.builder()
                .id(new ObjectId().toHexString())
                .beltSystemId(system.getId())
                .name(command.name().trim())
                .link(link(command.link()))
                .build();
        mongoTemplate.insert(item);
        auditRecorder.record(AuditAction.Create, CurriculumItem.ENTITY_NAME, item.getId(), 1);
        return toDto(item);
    }

    @Override
    public List<ReadinessDto> readiness(String locationId, String beltSystemId) {
        List<String> locations = readinessScope(locationId);
        List<BeltSystem> systems = allSystems().stream()
                .filter(system -> beltSystemId == null || system.getId().equals(beltSystemId))
                .toList();
        // Each member and system once, at the first location in scope that uses the system and where they belong.
        Map<String, String> locationOfRank = new LinkedHashMap<>();
        Map<String, MemberRank> ranks = new HashMap<>();
        for (String location : locations) {
            Set<String> usedHere = systems.stream()
                    .filter(system -> system.usedAt(location))
                    .map(BeltSystem::getId)
                    .collect(Collectors.toSet());
            Set<String> memberIds = membersAt(location);
            if (usedHere.isEmpty() || memberIds.isEmpty()) {
                continue;
            }
            for (MemberRank rank : mongoTemplate.find(
                    Query.query(Criteria.where("memberId")
                            .in(memberIds)
                            .and("beltSystemId")
                            .in(usedHere)),
                    MemberRank.class)) {
                if (locationOfRank.putIfAbsent(rank.getId(), location) == null) {
                    ranks.put(rank.getId(), rank);
                }
            }
        }
        if (ranks.isEmpty()) {
            return List.of();
        }
        Map<String, Member> members =
                liveMembers(ranks.values().stream().map(MemberRank::getMemberId).collect(Collectors.toSet()));
        Map<String, BeltSystem> byId =
                systems.stream().collect(Collectors.toMap(BeltSystem::getId, Function.identity()));
        List<ReadinessDto> ready = new ArrayList<>();
        for (Map.Entry<String, String> entry : locationOfRank.entrySet()) {
            MemberRank rank = ranks.get(entry.getKey());
            Member member = members.get(rank.getMemberId());
            if (member == null) {
                continue;
            }
            BeltSystem system = byId.get(rank.getBeltSystemId());
            Result result = evaluateAndStore(member, rank, system, today(entry.getValue()));
            if (result.ready()) {
                ready.add(toReadiness(member, system, rank, entry.getValue(), result));
            }
        }
        ready.sort(Comparator.comparing(ReadinessDto::memberName, Comparator.nullsLast(String::compareTo)));
        return ready;
    }

    /** The named location, or every location the caller reaches where belt tracking is on. */
    private List<String> readinessScope(String locationId) {
        if (locationId != null) {
            featureGuard.require(FeatureFlag.BELT_TRACKING, locationId);
            locationGuard.requireReach(locationId);
            return List.of(locationId);
        }
        Optional<Set<String>> reachable = locationGuard.reachable();
        return featureFlags.locations().entrySet().stream()
                .filter(entry -> Boolean.TRUE.equals(entry.getValue().get(FeatureFlag.BELT_TRACKING.wireName())))
                .map(Map.Entry::getKey)
                .filter(id -> reachable.isEmpty() || reachable.get().contains(id))
                .sorted()
                .toList();
    }

    private ReadinessDto toReadiness(
            Member member, BeltSystem system, MemberRank rank, String locationId, Result result) {
        return new ReadinessDto(
                member.getId(),
                member.getName(),
                system.getId(),
                system.getName(),
                locationId,
                rank.getRank(),
                rankOf(system, rank.getRank()).map(BeltRank::name).orElse(rank.getRank()),
                rank.getStripes(),
                rank.getSince(),
                toDto(system, result.next()),
                true,
                result.met(),
                result.missing());
    }

    /** Members whose home is {@code locationId}, or who trained there. */
    private Set<String> membersAt(String locationId) {
        Set<String> memberIds = new HashSet<>(mongoTemplate.findDistinct(
                Query.query(Criteria.where("locationId").is(locationId)), "memberId", Attendance.class, String.class));
        mongoTemplate
                .find(Query.query(Criteria.where("homeLocationId").is(locationId)), Member.class)
                .forEach(member -> memberIds.add(member.getId()));
        return memberIds;
    }

    @Override
    public PromotionDto recordPromotion(RecordPromotionCommand command) {
        Member member = liveMember(command.memberId());
        BeltSystem system = system(command.beltSystemId());
        featureGuard.require(FeatureFlag.BELT_TRACKING, command.locationId());
        locationGuard.requireOpen(command.locationId());
        locationGuard.requireReach(command.locationId());
        requireReach(member);
        if (!system.usedAt(command.locationId())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This location does not use this belt system.");
        }
        requireStep(system, command.toRank(), command.toStripes(), "ToRank", "ToStripes");
        LocalDate today = today(command.locationId());
        LocalDate on = command.on() == null ? today : command.on();
        if (on.isAfter(today)) {
            throw ApiProblems.validation("On", "A promotion cannot be in the future.", "DATE_IN_FUTURE");
        }
        MemberRank held = heldRank(member.getId(), system.getId());
        String promotionId = new ObjectId().toHexString();
        Promotion.PromotionBuilder promotion = Promotion.builder()
                .id(promotionId)
                .memberId(member.getId())
                .beltSystemId(system.getId())
                .toRank(command.toRank())
                .toStripes(command.toStripes())
                .on(on)
                .byStaffId(auditInfo.currentUser())
                .locationId(command.locationId())
                .source(Promotion.COACH)
                .recordedAt(clock.instant());
        MemberRank moved;
        if (command.supersedes() != null) {
            Promotion superseded = correctable(command.supersedes(), member, system, held);
            requireCorrectionFits(system, superseded, command, on);
            promotion
                    .fromRank(superseded.getFromRank())
                    .fromStripes(superseded.getFromStripes())
                    .supersedes(superseded.getId());
            moved = move(held, command.toRank(), command.toStripes(), on, promotionId);
        } else if (held != null) {
            requireForward(system, held, command, on);
            promotion.fromRank(held.getRank()).fromStripes(held.getStripes());
            moved = move(held, command.toRank(), command.toStripes(), on, promotionId);
        } else {
            moved = firstRank(member.getId(), system.getId(), command.toRank(), command.toStripes(), on, promotionId);
        }
        Promotion stored = promotion.build();
        store(stored, held, moved, true);
        auditRecorder.record(AuditAction.Create, Promotion.ENTITY_NAME, promotionId, 1);
        tell(member, system, stored);
        evaluateAndStore(member, heldRank(member.getId(), system.getId()), system, today);
        return toDto(stored, system, names(List.of(stored)));
    }

    /**
     * Every rank a member holds stays in the system with at least the stripes they hold, so an edit applies to future
     * promotions only.
     */
    private void requireHeldRanksFit(String id, BeltSystem system, List<BeltRankDto> ranks) {
        Set<String> kept = ranks.stream().map(BeltRankDto::key).collect(Collectors.toSet());
        List<String> removed = system.getRanks().stream()
                .map(BeltRank::key)
                .filter(key -> !kept.contains(key))
                .toList();
        if (!removed.isEmpty()
                && mongoTemplate.exists(
                        Query.query(Criteria.where("beltSystemId")
                                .is(id)
                                .and("rank")
                                .in(removed)),
                        MemberRank.class)) {
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT, "A member holds a rank you removed. Keep that rank in the system.");
        }
        for (BeltRankDto rank : ranks) {
            if (mongoTemplate.exists(
                    Query.query(Criteria.where("beltSystemId")
                            .is(id)
                            .and("rank")
                            .is(rank.key())
                            .and("stripes")
                            .gt(rank.stripes())),
                    MemberRank.class)) {
                throw ApiProblems.conflict(
                        ProblemTypes.CONFLICT,
                        "A member holds more stripes on " + rank.name() + " than you set. Keep at least that many.");
            }
        }
    }

    /** The member's latest promotion in the system, which a correction replaces once. */
    private Promotion correctable(String supersedes, Member member, BeltSystem system, MemberRank held) {
        Promotion superseded = mongoTemplate.findById(supersedes, Promotion.class);
        if (superseded == null
                || !superseded.getMemberId().equals(member.getId())
                || !superseded.getBeltSystemId().equals(system.getId())) {
            throw ApiProblems.notFound();
        }
        if (held == null || !supersedes.equals(held.getPromotionId())) {
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT, "Only the member's latest promotion can be corrected, once.");
        }
        if (Promotion.IMPORT.equals(superseded.getSource()) && !mayImport()) {
            throw ApiProblems.forbiddenRole("Only the owner can correct an imported rank.");
        }
        return superseded;
    }

    /**
     * A correction still moves the member forward from the rank the corrected promotion started at, and is not dated
     * before the promotion that gave them that rank.
     */
    private void requireCorrectionFits(
            BeltSystem system, Promotion superseded, RecordPromotionCommand command, LocalDate on) {
        if (superseded.getFromRank() != null
                && Readiness.position(system.getRanks(), command.toRank(), command.toStripes())
                        <= Readiness.position(
                                system.getRanks(), superseded.getFromRank(), superseded.getFromStripes())) {
            throw promotionExists();
        }
        LocalDate previous = previousPromotionDay(superseded);
        if (previous != null && on.isBefore(previous)) {
            throw ApiProblems.validation(
                    "On", "A promotion cannot be dated before the member's last one.", "DATE_TOO_EARLY");
        }
    }

    /**
     * The date of the promotion that gave the member the rank {@code promotion} started from: the one not corrected
     * since. Ranks only move forward, so that rank was set once.
     */
    private LocalDate previousPromotionDay(Promotion promotion) {
        if (promotion.getFromRank() == null) {
            return null;
        }
        List<Promotion> all = mongoTemplate.find(
                Query.query(Criteria.where("memberId")
                        .is(promotion.getMemberId())
                        .and("beltSystemId")
                        .is(promotion.getBeltSystemId())),
                Promotion.class);
        Set<String> corrected = all.stream()
                .map(Promotion::getSupersedes)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return all.stream()
                .filter(candidate -> !candidate.getId().equals(promotion.getId()))
                .filter(candidate -> !corrected.contains(candidate.getId()))
                .filter(candidate -> promotion.getFromRank().equals(candidate.getToRank())
                        && Objects.equals(promotion.getFromStripes(), candidate.getToStripes()))
                .map(Promotion::getOn)
                .findFirst()
                .orElse(null);
    }

    /** Whether the caller holds {@link StaffPermission#BELT_SETUP}, which imports ranks. */
    private static boolean mayImport() {
        Authentication caller = SecurityContextHolder.getContext().getAuthentication();
        if (caller == null) {
            return false;
        }
        Set<String> allowed = Set.of(StaffPermission.BELT_SETUP.authorities());
        return caller.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(allowed::contains);
    }

    /** A promotion moves the member forward, on or after the date of their last one. */
    private static void requireForward(
            BeltSystem system, MemberRank held, RecordPromotionCommand command, LocalDate on) {
        if (Readiness.position(system.getRanks(), command.toRank(), command.toStripes())
                <= Readiness.position(system.getRanks(), held.getRank(), held.getStripes())) {
            throw promotionExists();
        }
        if (held.getSince() != null && on.isBefore(held.getSince())) {
            throw ApiProblems.validation(
                    "On", "A promotion cannot be dated before the member's last one.", "DATE_TOO_EARLY");
        }
    }

    @Override
    public PromotionDto importRank(ImportRankCommand command) {
        Member member = liveMember(command.memberId());
        BeltSystem system = system(command.beltSystemId());
        if (member.getHomeLocationId() != null) {
            featureGuard.require(FeatureFlag.BELT_TRACKING, member.getHomeLocationId());
        }
        requireStep(system, command.rank(), command.stripes(), "Rank", "Stripes");
        LocalDate today = today(member.getHomeLocationId());
        if (command.on().isAfter(today)) {
            throw ApiProblems.validation("On", "A promotion cannot be in the future.", "DATE_IN_FUTURE");
        }
        if (heldRank(member.getId(), system.getId()) != null) {
            throw promotionExists();
        }
        String promotionId = new ObjectId().toHexString();
        MemberRank moved =
                firstRank(member.getId(), system.getId(), command.rank(), command.stripes(), command.on(), promotionId);
        Promotion stored = Promotion.builder()
                .id(promotionId)
                .memberId(member.getId())
                .beltSystemId(system.getId())
                .toRank(command.rank())
                .toStripes(command.stripes())
                .on(command.on())
                .byStaffId(auditInfo.currentUser())
                .source(Promotion.IMPORT)
                .recordedAt(clock.instant())
                .build();
        store(stored, null, moved, false);
        auditRecorder.record(AuditAction.Create, Promotion.ENTITY_NAME, promotionId, 1);
        evaluateAndStore(member, moved, system, today);
        return toDto(stored, system, names(List.of(stored)));
    }

    @Override
    public SignedOff signOff(SignOffCommand command) {
        Member member = liveMember(command.memberId());
        requireReach(member);
        CurriculumItem item = mongoTemplate.findById(command.curriculumItemId(), CurriculumItem.class);
        if (item == null) {
            throw ApiProblems.notFound();
        }
        if (member.getHomeLocationId() != null) {
            featureGuard.require(FeatureFlag.BELT_TRACKING, member.getHomeLocationId());
        }
        LocalDate today = today(member.getHomeLocationId());
        LocalDate on = command.on() == null ? today : command.on();
        if (on.isAfter(today)) {
            throw ApiProblems.validation("On", "A sign-off cannot be in the future.", "DATE_IN_FUTURE");
        }
        CurriculumSignOff existing = signOffOf(member.getId(), item.getId());
        if (existing != null) {
            return new SignedOff(toDto(existing), false);
        }
        CurriculumSignOff signOff = CurriculumSignOff.builder()
                .id(new ObjectId().toHexString())
                .memberId(member.getId())
                .curriculumItemId(item.getId())
                .byStaffId(auditInfo.currentUser())
                .on(on)
                .build();
        try {
            mongoTemplate.insert(signOff);
        } catch (DuplicateKeyException race) {
            return new SignedOff(toDto(signOffOf(member.getId(), item.getId())), false);
        }
        auditRecorder.record(AuditAction.Create, CurriculumSignOff.ENTITY_NAME, signOff.getId(), 1);
        refreshReadiness(member.getId());
        return new SignedOff(toDto(signOff), true);
    }

    @Override
    public MemberBeltsDto memberBelts(String memberId, String locationId) {
        Member member = liveMember(memberId);
        requireReach(member);
        List<BeltSystem> systems;
        if (locationId != null) {
            featureGuard.require(FeatureFlag.BELT_TRACKING, locationId);
            locationGuard.requireReach(locationId);
            systems = allSystems().stream()
                    .filter(system -> system.usedAt(locationId))
                    .toList();
        } else {
            Optional<Set<String>> reachable = locationGuard.reachable();
            systems = allSystems().stream()
                    .filter(system -> reachable.isEmpty()
                            || system.getLocationIds().stream().anyMatch(reachable.get()::contains))
                    .toList();
        }
        Map<String, BeltSystem> byId =
                systems.stream().collect(Collectors.toMap(BeltSystem::getId, Function.identity()));
        List<HeldRankDto> ranks = ranksOf(member.getId(), byId.keySet()).stream()
                .map(rank -> toDto(rank, byId.get(rank.getBeltSystemId())))
                .toList();
        return new MemberBeltsDto(member.getId(), ranks, history(member.getId(), byId));
    }

    @Override
    public List<ProgressDto> progress(String athleteId) {
        Member member = mongoTemplate.findOne(
                Query.query(
                        Criteria.where("athleteId").is(athleteId).and("state").ne(Member.DELETED)),
                Member.class);
        if (member == null) {
            return List.of();
        }
        if (member.getHomeLocationId() != null) {
            featureGuard.require(FeatureFlag.BELT_TRACKING, member.getHomeLocationId());
        }
        Map<String, BeltSystem> systems =
                allSystems().stream().collect(Collectors.toMap(BeltSystem::getId, Function.identity()));
        LocalDate today = today(member.getHomeLocationId());
        List<PromotionDto> history = history(member.getId(), systems);
        List<ProgressDto> progress = new ArrayList<>();
        for (MemberRank rank : ranksOf(member.getId(), systems.keySet())) {
            BeltSystem system = systems.get(rank.getBeltSystemId());
            Result result = evaluateAndStore(member, rank, system, today);
            HeldRankDto held = toDto(rank, system);
            progress.add(new ProgressDto(
                    system.getId(),
                    system.getName(),
                    held.rank(),
                    held.rankName(),
                    held.colour(),
                    held.stripes(),
                    held.since(),
                    toDto(system, result.next()),
                    result.requirementsSet(),
                    result.ready(),
                    result.met(),
                    result.missing(),
                    history.stream()
                            .filter(promotion -> promotion.beltSystemId().equals(system.getId()))
                            .toList()));
        }
        return progress;
    }

    @Override
    public void refreshReadiness(String memberId) {
        Member member = mongoTemplate.findById(memberId, Member.class);
        if (member == null || Member.DELETED.equals(member.getState())) {
            return;
        }
        List<MemberRank> ranks =
                mongoTemplate.find(Query.query(Criteria.where("memberId").is(memberId)), MemberRank.class);
        if (ranks.isEmpty()) {
            return;
        }
        LocalDate today = today(member.getHomeLocationId());
        for (MemberRank rank : ranks) {
            BeltSystem system = mongoTemplate.findById(rank.getBeltSystemId(), BeltSystem.class);
            if (system != null) {
                evaluateAndStore(member, rank, system, today);
            }
        }
    }

    // --- promotions ---

    /** Moves the rank only while it still holds the promotion the caller read. */
    private MemberRank move(MemberRank held, String rank, int stripes, LocalDate on, String promotionId) {
        MemberRank moved = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(held.getId())
                        .and("promotionId")
                        .is(held.getPromotionId())),
                new Update()
                        .set("rank", rank)
                        .set("stripes", stripes)
                        .set("since", on)
                        .set("promotionId", promotionId),
                FindAndModifyOptions.options().returnNew(true),
                MemberRank.class);
        if (moved == null) {
            throw promotionExists();
        }
        return moved;
    }

    private MemberRank firstRank(
            String memberId, String beltSystemId, String rank, int stripes, LocalDate on, String promotionId) {
        MemberRank first = MemberRank.builder()
                .id(new ObjectId().toHexString())
                .memberId(memberId)
                .beltSystemId(beltSystemId)
                .rank(rank)
                .stripes(stripes)
                .since(on)
                .promotionId(promotionId)
                .build();
        try {
            return mongoTemplate.insert(first);
        } catch (DuplicateKeyException race) {
            throw promotionExists();
        }
    }

    /**
     * Stores the promotion, and the event when a coach recorded it. If that fails the rank goes back to what it was, so
     * a rank never names a promotion that does not exist.
     */
    private void store(Promotion promotion, MemberRank before, MemberRank moved, boolean publish) {
        try {
            transactions.executeWithoutResult(status -> {
                mongoTemplate.insert(promotion);
                if (publish) {
                    events.publishEvent(new PromotionRecorded(promotion.getId()));
                }
            });
        } catch (RuntimeException failure) {
            Query current = Query.query(
                    Criteria.where("_id").is(moved.getId()).and("promotionId").is(promotion.getId()));
            if (before == null) {
                mongoTemplate.remove(current, MemberRank.class);
            } else {
                mongoTemplate.updateFirst(
                        current,
                        new Update()
                                .set("rank", before.getRank())
                                .set("stripes", before.getStripes())
                                .set("since", before.getSince())
                                .set("promotionId", before.getPromotionId()),
                        MemberRank.class);
            }
            if (failure instanceof DuplicateKeyException) {
                throw ApiProblems.conflict(ProblemTypes.CONFLICT, "That promotion has already been corrected.");
            }
            throw failure;
        }
    }

    private void tell(Member member, BeltSystem system, Promotion promotion) {
        if (member.getEmail() == null || member.getEmail().isBlank()) {
            return;
        }
        String rank = rankOf(system, promotion.getToRank()).map(BeltRank::name).orElse(promotion.getToRank());
        String stripes = switch (promotion.getToStripes()) {
            case 0 -> "";
            case 1 -> ", 1 stripe";
            default -> ", " + promotion.getToStripes() + " stripes";
        };
        String first = member.getName() == null ? "" : " " + member.getName().split(" ")[0];
        if (promotion.getSupersedes() != null) {
            String body = "Hello" + first + ".\n\nYour promotion in " + system.getName() + " has been corrected. On "
                    + MAIL_DATE.format(promotion.getOn()) + " you were promoted to " + rank + stripes + ".\n";
            mailSender.send(new MailMessage(member.getEmail(), "Your promotion was corrected", body));
            return;
        }
        String body = "Congratulations" + first + ".\n\nOn " + MAIL_DATE.format(promotion.getOn())
                + " you were promoted to " + rank + stripes + " in " + system.getName() + ".\n";
        mailSender.send(new MailMessage(member.getEmail(), "You have been promoted", body));
    }

    private static RuntimeException promotionExists() {
        return ApiProblems.conflict(
                ProblemTypes.PROMOTION_EXISTS, "The member already holds this rank or a higher one in this system.");
    }

    // --- readiness ---

    private Result evaluateAndStore(Member member, MemberRank rank, BeltSystem system, LocalDate today) {
        Step next = Readiness.next(system.getRanks(), rank.getRank(), rank.getStripes())
                .orElse(null);
        RankRequirement requirement = next == null ? null : requirementFor(system.getId(), next);
        Map<String, String> itemNames = new HashMap<>();
        if (requirement != null && !requirement.getCurriculumItemIds().isEmpty()) {
            mongoTemplate
                    .find(
                            Query.query(Criteria.where("_id").in(requirement.getCurriculumItemIds())),
                            CurriculumItem.class)
                    .forEach(item -> itemNames.put(item.getId(), item.getName()));
        }
        Set<String> signedOff =
                mongoTemplate
                        .find(Query.query(Criteria.where("memberId").is(member.getId())), CurriculumSignOff.class)
                        .stream()
                        .map(CurriculumSignOff::getCurriculumItemId)
                        .collect(Collectors.toSet());
        Readiness.Inputs inputs = new Readiness.Inputs(
                classesSince(member.getId(), rank.getSince()),
                rank.getSince(),
                dateOfBirth(member.getDateOfBirth()),
                signedOff,
                itemNames);
        Result result =
                Readiness.evaluate(system.getRanks(), rank.getRank(), rank.getStripes(), requirement, inputs, today);
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(rank.getId())),
                Update.update(
                        "readiness",
                        new RankReadiness(result.ready(), result.met(), result.missing(), clock.instant())),
                MemberRank.class);
        return result;
    }

    /** Classes at any of the organisation's locations after the day of the last promotion (FR-035). */
    private int classesSince(String memberId, LocalDate since) {
        Criteria criteria = Criteria.where("memberId").is(memberId);
        if (since != null) {
            criteria = criteria.and("sessionDate").gt(since);
        }
        return (int) mongoTemplate.count(Query.query(criteria), Attendance.class);
    }

    private RankRequirement requirementFor(String beltSystemId, Step step) {
        return mongoTemplate.findOne(
                Query.query(Criteria.where("beltSystemId")
                        .is(beltSystemId)
                        .and("step.toRank")
                        .is(step.rank())
                        .and("step.toStripe")
                        .is(step.stripes())),
                RankRequirement.class);
    }

    private static LocalDate dateOfBirth(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException unreadable) {
            return null;
        }
    }

    // --- reads ---

    /** Every system, writing the adult and kids systems the first time. */
    private List<BeltSystem> allSystems() {
        ensureDefaults();
        return mongoTemplate.find(new Query().with(Sort.by("createdAt", "_id")), BeltSystem.class);
    }

    private void ensureDefaults() {
        Query seeded = Query.query(Criteria.where("seedKey").in(BeltSystem.ADULT, BeltSystem.KIDS));
        if (mongoTemplate.count(seeded, BeltSystem.class) >= 2) {
            return;
        }
        List<String> open =
                mongoTemplate
                        .find(Query.query(Criteria.where("state").is(LocationState.OPEN)), OrganisationLocation.class)
                        .stream()
                        .map(OrganisationLocation::getId)
                        .toList();
        insertDefault(BeltSystem.ADULT, "Adult", BeltDefaults.adult(), open, 0);
        insertDefault(BeltSystem.KIDS, "Kids", BeltDefaults.kids(), open, 1);
    }

    private void insertDefault(String seedKey, String name, List<BeltRank> ranks, List<String> locations, int offset) {
        if (mongoTemplate.exists(Query.query(Criteria.where("seedKey").is(seedKey)), BeltSystem.class)) {
            return;
        }
        try {
            mongoTemplate.insert(BeltSystem.builder()
                    .id(new ObjectId().toHexString())
                    .name(name)
                    .kind(seedKey)
                    .seedKey(seedKey)
                    .ranks(ranks)
                    .locationIds(locations)
                    .createdAt(clock.instant().plusMillis(offset))
                    .version(0L)
                    .build());
        } catch (DuplicateKeyException anotherReadWroteIt) {
            // A concurrent first read wrote it; the unique seed key keeps one.
        }
    }

    private BeltSystem system(String id) {
        BeltSystem system = id == null ? null : mongoTemplate.findById(id, BeltSystem.class);
        if (system == null) {
            throw ApiProblems.notFound();
        }
        return system;
    }

    private Member liveMember(String id) {
        Member member = mongoTemplate.findById(id, Member.class);
        if (member == null || Member.DELETED.equals(member.getState())) {
            throw ApiProblems.notFound();
        }
        return member;
    }

    private Map<String, Member> liveMembers(Collection<String> ids) {
        return mongoTemplate
                .find(Query.query(Criteria.where("_id").in(ids).and("state").ne(Member.DELETED)), Member.class)
                .stream()
                .collect(Collectors.toMap(Member::getId, Function.identity()));
    }

    /**
     * Staff reach a member whose home is at one of their locations, or who trained at one (FR-035: a rank is the same
     * at every location). An owner reaches every member.
     */
    private void requireReach(Member member) {
        Optional<Set<String>> reachable = locationGuard.reachable();
        if (reachable.isEmpty() || reachable.get().contains(member.getHomeLocationId())) {
            return;
        }
        boolean trainedThere = mongoTemplate.exists(
                Query.query(Criteria.where("memberId")
                        .is(member.getId())
                        .and("locationId")
                        .in(reachable.get())),
                Attendance.class);
        if (!trainedThere) {
            throw ApiProblems.forbiddenLocation();
        }
    }

    private MemberRank heldRank(String memberId, String beltSystemId) {
        return mongoTemplate.findOne(
                Query.query(Criteria.where("memberId")
                        .is(memberId)
                        .and("beltSystemId")
                        .is(beltSystemId)),
                MemberRank.class);
    }

    private List<MemberRank> ranksOf(String memberId, Collection<String> systemIds) {
        if (systemIds.isEmpty()) {
            return List.of();
        }
        return mongoTemplate.find(
                Query.query(Criteria.where("memberId")
                        .is(memberId)
                        .and("beltSystemId")
                        .in(systemIds)),
                MemberRank.class);
    }

    private CurriculumSignOff signOffOf(String memberId, String itemId) {
        return mongoTemplate.findOne(
                Query.query(Criteria.where("memberId")
                        .is(memberId)
                        .and("curriculumItemId")
                        .is(itemId)),
                CurriculumSignOff.class);
    }

    /** Every promotion no later one supersedes, newest first. */
    private List<PromotionDto> history(String memberId, Map<String, BeltSystem> systems) {
        if (systems.isEmpty()) {
            return List.of();
        }
        List<Promotion> all = mongoTemplate.find(
                Query.query(Criteria.where("memberId")
                        .is(memberId)
                        .and("beltSystemId")
                        .in(systems.keySet())),
                Promotion.class);
        Set<String> superseded = all.stream()
                .map(Promotion::getSupersedes)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<Promotion> effective = all.stream()
                .filter(promotion -> !superseded.contains(promotion.getId()))
                .sorted(Comparator.comparing(Promotion::getOn)
                        .thenComparing(Promotion::getRecordedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                        .reversed())
                .toList();
        Map<String, String> names = names(effective);
        return effective.stream()
                .map(promotion -> toDto(promotion, systems.get(promotion.getBeltSystemId()), names))
                .toList();
    }

    private Map<String, String> names(List<Promotion> promotions) {
        List<String> ids = promotions.stream()
                .map(Promotion::getByStaffId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<String, String> names = new HashMap<>();
        for (StaffLogin login :
                mongoTemplate.find(Query.query(Criteria.where("_id").in(ids)), StaffLogin.class)) {
            if (login.getDisplayName() != null) {
                names.put(login.getId(), login.getDisplayName());
            }
        }
        return names;
    }

    private LocalDate today(String locationId) {
        return LocalDate.ofInstant(
                clock.instant(), locationId == null ? ZoneOffset.UTC : locationGuard.zoneOf(locationId));
    }

    // --- validation ---

    private static void validateRanks(List<BeltRankDto> ranks) {
        Set<String> keys = new HashSet<>();
        Set<Integer> orders = new HashSet<>();
        for (BeltRankDto rank : ranks) {
            if (!keys.add(rank.key())) {
                throw ApiProblems.validation("Ranks", "Give each rank its own key.", "RANK_KEY_DUPLICATE");
            }
            if (!orders.add(rank.order())) {
                throw ApiProblems.validation(
                        "Ranks", "Give each rank its own place in the order.", "RANK_ORDER_DUPLICATE");
            }
        }
    }

    private static void requireStep(
            BeltSystem system, String rank, int stripes, String rankField, String stripesField) {
        BeltRank found = rankOf(system, rank)
                .orElseThrow(() -> ApiProblems.validation(rankField, "Choose a rank in this system.", "RANK_UNKNOWN"));
        if (stripes > found.stripes()) {
            throw ApiProblems.validation(stripesField, "That rank has fewer stripes.", "STRIPES_OUT_OF_RANGE");
        }
    }

    private List<String> locations(List<String> requested, List<String> current) {
        if (requested == null) {
            return List.of();
        }
        List<String> ids = List.copyOf(new LinkedHashSet<>(requested));
        for (String id : ids) {
            if (current == null || !current.contains(id)) {
                locationGuard.requireOpen(id);
            }
        }
        return ids;
    }

    private static String link(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            URI uri = URI.create(trimmed);
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null) {
                return trimmed;
            }
        } catch (IllegalArgumentException unreadable) {
            // Falls through to the validation problem.
        }
        throw ApiProblems.validation("Link", "Use an https link.", "LINK_INVALID");
    }

    private static void setOrUnset(Update update, String field, Integer value) {
        if (value == null) {
            update.unset(field);
        } else {
            update.set(field, value);
        }
    }

    // --- mapping ---

    private static Optional<BeltRank> rankOf(BeltSystem system, String key) {
        if (system == null || key == null) {
            return Optional.empty();
        }
        return system.getRanks().stream().filter(rank -> rank.key().equals(key)).findFirst();
    }

    private static List<BeltRank> toRanks(List<BeltRankDto> ranks) {
        return ranks.stream()
                .sorted(Comparator.comparingInt(BeltRankDto::order))
                .map(rank -> new BeltRank(
                        rank.key(),
                        rank.name().trim(),
                        rank.colour().toUpperCase(Locale.ROOT),
                        rank.stripes(),
                        rank.order()))
                .toList();
    }

    private static BeltSystemDto toDto(BeltSystem system) {
        List<BeltRankDto> ranks = system.getRanks().stream()
                .sorted(Comparator.comparingInt(BeltRank::order))
                .map(rank -> new BeltRankDto(rank.key(), rank.name(), rank.colour(), rank.stripes(), rank.order()))
                .toList();
        return new BeltSystemDto(
                system.getId(),
                system.getName(),
                system.getKind(),
                ranks,
                system.getLocationIds() == null ? List.of() : system.getLocationIds(),
                system.getVersion() == null ? 0L : system.getVersion());
    }

    private static RankRequirementDto toDto(RankRequirement requirement) {
        RankStep step = requirement.getStep();
        return new RankRequirementDto(
                requirement.getId(),
                requirement.getBeltSystemId(),
                step.fromRank(),
                step.fromStripe(),
                step.toRank(),
                step.toStripe(),
                requirement.getMinClasses(),
                requirement.getMinWeeksAtRank(),
                requirement.getMinAge(),
                requirement.getCurriculumItemIds() == null ? List.of() : requirement.getCurriculumItemIds());
    }

    private static CurriculumItemDto toDto(CurriculumItem item) {
        return new CurriculumItemDto(item.getId(), item.getBeltSystemId(), item.getName(), item.getLink());
    }

    private static SignOffDto toDto(CurriculumSignOff signOff) {
        return new SignOffDto(
                signOff.getId(),
                signOff.getMemberId(),
                signOff.getCurriculumItemId(),
                signOff.getByStaffId(),
                signOff.getOn());
    }

    private static StepDto toDto(BeltSystem system, Step step) {
        if (step == null) {
            return null;
        }
        Optional<BeltRank> rank = rankOf(system, step.rank());
        return new StepDto(
                step.rank(),
                rank.map(BeltRank::name).orElse(step.rank()),
                rank.map(BeltRank::colour).orElse(null),
                step.stripes());
    }

    private static HeldRankDto toDto(MemberRank held, BeltSystem system) {
        Optional<BeltRank> rank = rankOf(system, held.getRank());
        return new HeldRankDto(
                held.getBeltSystemId(),
                system == null ? null : system.getName(),
                held.getRank(),
                rank.map(BeltRank::name).orElse(held.getRank()),
                rank.map(BeltRank::colour).orElse(null),
                held.getStripes(),
                held.getSince());
    }

    private static PromotionDto toDto(Promotion promotion, BeltSystem system, Map<String, String> names) {
        return new PromotionDto(
                promotion.getId(),
                promotion.getMemberId(),
                promotion.getBeltSystemId(),
                promotion.getFromRank(),
                promotion.getFromStripes(),
                promotion.getToRank(),
                rankOf(system, promotion.getToRank()).map(BeltRank::name).orElse(promotion.getToRank()),
                promotion.getToStripes(),
                promotion.getOn(),
                promotion.getByStaffId(),
                names.get(promotion.getByStaffId()),
                promotion.getLocationId(),
                promotion.getSupersedes(),
                promotion.getSource());
    }
}

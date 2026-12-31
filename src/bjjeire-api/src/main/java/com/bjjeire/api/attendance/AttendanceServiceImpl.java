package com.bjjeire.api.attendance;

import com.bjjeire.api.access.AccessEvent;
import com.bjjeire.api.access.AccessRules;
import com.bjjeire.api.access.AccessSettings;
import com.bjjeire.api.attendance.AttendanceDtos.AttendanceDto;
import com.bjjeire.api.attendance.AttendanceDtos.AttendanceOverrideCommand;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInCommand;
import com.bjjeire.api.attendance.AttendanceDtos.CheckInResult;
import com.bjjeire.api.attendance.AttendanceDtos.KioskCode;
import com.bjjeire.api.attendance.AttendanceDtos.KioskMembership;
import com.bjjeire.api.attendance.AttendanceDtos.KioskPairCommand;
import com.bjjeire.api.attendance.AttendanceDtos.KioskPairResult;
import com.bjjeire.api.attendance.AttendanceDtos.KioskSession;
import com.bjjeire.api.attendance.AttendanceDtos.KioskToday;
import com.bjjeire.api.attendance.AttendanceDtos.RefusalDto;
import com.bjjeire.api.attendance.AttendanceDtos.RollCallCommand;
import com.bjjeire.api.attendance.AttendanceDtos.SyncCheckInsCommand;
import com.bjjeire.api.attendance.AttendanceDtos.SyncCheckInsResult;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.membership.Membership;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.timetable.ClassSession;
import com.bjjeire.api.timetable.TimetableClass;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.bson.types.ObjectId;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/** Check-in from a tablet, a code, the app or a roll, and the record of who was present. */
@Service
@Profile("!seeder")
public class AttendanceServiceImpl implements AttendanceService {
    private static final Pattern OBJECT_ID = Pattern.compile(ValidObjectId.OBJECT_ID_PATTERN);
    private static final Duration PAST = Duration.ofHours(24);
    private static final Duration FUTURE = Duration.ofSeconds(30);

    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final FeatureFlagService featureFlags;
    private final AuditRecorder auditRecorder;
    private final AuditInfoProvider auditInfo;
    private final ApplicationEventPublisher events;
    private final TransactionOperations transactions;
    private final Clock clock;
    private final KioskTokens kioskTokens;
    private final AttendanceCodeKey codeKey;

    /** Wires the collaborators. */
    public AttendanceServiceImpl(
            MongoTemplate mongoTemplate,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            FeatureFlagService featureFlags,
            AuditRecorder auditRecorder,
            AuditInfoProvider auditInfo,
            ApplicationEventPublisher events,
            TransactionOperations transactions,
            Clock clock,
            KioskTokens kioskTokens,
            AttendanceCodeKey codeKey) {
        this.mongoTemplate = mongoTemplate;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.featureFlags = featureFlags;
        this.auditRecorder = auditRecorder;
        this.auditInfo = auditInfo;
        this.events = events;
        this.transactions = transactions;
        this.clock = clock;
        this.kioskTokens = kioskTokens;
        this.codeKey = codeKey;
    }

    @Override
    public KioskPairResult pair(KioskPairCommand command) {
        featureGuard.require(FeatureFlag.ATTENDANCE, command.locationId());
        locationGuard.requireOpen(command.locationId());
        locationGuard.requireReach(command.locationId());
        String pointId = newId();
        String tokenId = UUID.randomUUID().toString();
        KioskTokens.Issued issued = kioskTokens.issue(pointId, tokenId, command.locationId());
        CheckInPoint point = CheckInPoint.builder()
                .id(pointId)
                .locationId(command.locationId())
                .kind(CheckInPoint.KIOSK)
                .name(command.name().trim())
                .deviceTokenHash(RotatingCodes.sha256Hex(issued.accessToken()))
                .tokenId(tokenId)
                .pairedBy(auditInfo.currentUser())
                .build();
        mongoTemplate.insert(point);
        auditRecorder.record(AuditAction.Create, CheckInPoint.ENTITY_NAME, pointId, 1);
        return new KioskPairResult(pointId, command.locationId(), point.getName(), issued.accessToken());
    }

    @Override
    public void revoke(String pointId) {
        CheckInPoint point = mongoTemplate.findById(pointId, CheckInPoint.class);
        if (point == null) {
            throw ApiProblems.notFound();
        }
        featureGuard.require(FeatureFlag.ATTENDANCE, point.getLocationId());
        locationGuard.requireReach(point.getLocationId());
        if (point.getRevokedAt() != null) {
            return;
        }
        point.setRevokedAt(clock.instant());
        mongoTemplate.save(point);
        auditRecorder.record(AuditAction.Update, CheckInPoint.ENTITY_NAME, pointId, 1);
    }

    @Override
    public KioskToday today(String locationId) {
        featureGuard.require(FeatureFlag.ATTENDANCE, locationId);
        ZoneId zone = locationGuard.zoneOf(locationId);
        AccessSettings policy = policy();
        return new KioskToday(
                locationId,
                zone.getId(),
                policy.isPastDueRefuses(),
                policy.getPastDueRefuseAfterDays(),
                sessions(locationId, zone),
                codes(locationId));
    }

    @Override
    public CheckInResult kioskCheckIn(String pointId, String locationId, CheckInCommand command) {
        featureGuard.require(FeatureFlag.ATTENDANCE, locationId);
        Instant at = requireAt(command.at());
        return attempt(
                pointId,
                locationId,
                classSession(command.sessionId()),
                resolveKiosk(command.code(), at),
                command.opId(),
                at);
    }

    @Override
    public SyncCheckInsResult sync(String pointId, String locationId, SyncCheckInsCommand command) {
        List<CheckInResult> results = new ArrayList<>();
        for (CheckInCommand one : command.checkIns()) {
            results.add(kioskCheckIn(pointId, locationId, one));
        }
        return new SyncCheckInsResult(results);
    }

    @Override
    public CheckInResult appCheckIn(String athleteId, CheckInCommand command) {
        Member member = mongoTemplate.findOne(
                Query.query(
                        Criteria.where("athleteId").is(athleteId).and("state").ne(Member.DELETED)),
                Member.class);
        if (member == null) {
            throw ApiProblems.notFound();
        }
        ClassSession session = classSession(command.sessionId());
        String locationId = session != null ? session.getLocationId() : member.getHomeLocationId();
        if (locationId == null) {
            throw ApiProblems.notFound();
        }
        featureGuard.require(FeatureFlag.ATTENDANCE, locationId);
        Instant at = requireAt(command.at());
        String own = member.getId() + RotatingCodes.SEPARATOR;
        String code = command.code().startsWith(own) ? command.code().substring(own.length()) : command.code();
        boolean matches = RotatingCodes.matches(codeKey.bytes(), member.getId(), code, at);
        return attempt(
                null, locationId, session, new Resolved(member.getId(), Attendance.APP, !matches), command.opId(), at);
    }

    @Override
    public AttendanceDtos.CheckInCode rotatingCode(String athleteId) {
        Member member = mongoTemplate.findOne(
                Query.query(
                        Criteria.where("athleteId").is(athleteId).and("state").ne(Member.DELETED)),
                Member.class);
        if (member == null) {
            throw ApiProblems.notFound();
        }
        if (member.getHomeLocationId() != null) {
            featureGuard.require(FeatureFlag.ATTENDANCE, member.getHomeLocationId());
        } else if (!featureFlags.isEnabled(FeatureFlag.ATTENDANCE, FeatureFlagContext.anonymous())) {
            throw ApiProblems.notFound();
        }
        Instant now = clock.instant();
        long window = Math.floorDiv(now.getEpochSecond(), RotatingCodes.WINDOW_SECONDS);
        Instant expiresAt = Instant.ofEpochSecond((window + 1) * RotatingCodes.WINDOW_SECONDS);
        return new AttendanceDtos.CheckInCode(
                RotatingCodes.presentable(codeKey.bytes(), member.getId(), now), expiresAt);
    }

    @Override
    public List<CheckInResult> rollCall(RollCallCommand command) {
        ClassSession session = classSession(command.sessionId());
        featureGuard.require(FeatureFlag.ATTENDANCE, session.getLocationId());
        locationGuard.requireReach(session.getLocationId());
        Instant at = requireAt(command.at());
        List<CheckInResult> results = new ArrayList<>();
        for (String memberId : command.memberIds()) {
            results.add(rollOne(session, memberId, command.opId() + "/" + memberId, at));
        }
        return results;
    }

    @Override
    public CheckInResult override(String accessEventId, AttendanceOverrideCommand command) {
        AccessEvent original = mongoTemplate.findById(accessEventId, AccessEvent.class);
        if (original == null) {
            throw ApiProblems.notFound();
        }
        featureGuard.require(FeatureFlag.ATTENDANCE, original.getLocationId());
        featureGuard.require(FeatureFlag.FACILITY_ACCESS, original.getLocationId());
        locationGuard.requireReach(original.getLocationId());
        if (AccessEvent.UNKNOWN_CODE.equals(original.getReason()) || original.getMemberId() == null) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "An unknown code cannot be overridden.");
        }
        Instant at = original.getAt() == null ? clock.instant() : original.getAt();
        AttendanceOverride details =
                new AttendanceOverride(auditInfo.currentUser(), command.reason().trim());
        return store(new Attempt(
                original.getCheckInPointId(),
                original.getLocationId(),
                original.getSessionId(),
                original.getMemberId(),
                Attendance.FRONT_DESK,
                original.getOpId() + ":override",
                at,
                AccessEvent.OVERRIDDEN,
                original.getReason(),
                true,
                details));
    }

    @Override
    public List<RefusalDto> refusals() {
        List<Criteria> parts = new ArrayList<>();
        parts.add(Criteria.where("at").gte(clock.instant().minus(PAST)));
        parts.add(Criteria.where("memberId").ne(null));
        Criteria reach = locationGuard.reachableCriteria("locationId");
        if (reach != null) {
            parts.add(reach);
        }
        // An override keeps the refusal's time, so the id settles which of the two came last.
        Query query = Query.query(new Criteria().andOperator(parts))
                .with(Sort.by(Sort.Direction.DESC, "at").and(Sort.by(Sort.Direction.DESC, "_id")));
        Set<Entry> seen = new HashSet<>();
        Map<String, Boolean> open = new HashMap<>();
        List<AccessEvent> rows = new ArrayList<>();
        for (AccessEvent event : mongoTemplate.find(query, AccessEvent.class)) {
            boolean latest = seen.add(new Entry(event.getMemberId(), event.getLocationId(), event.getSessionId()));
            if (latest
                    && AccessEvent.REFUSED.equals(event.getOutcome())
                    && open.computeIfAbsent(event.getLocationId(), this::overridable)) {
                rows.add(event);
            }
        }
        Map<String, String> names =
                names(rows.stream().map(AccessEvent::getMemberId).toList());
        Map<String, ClassSession> sessions =
                sessionsById(rows.stream().map(AccessEvent::getSessionId).toList());
        Map<String, String> classNames = classNames(List.copyOf(sessions.values()));
        return rows.stream()
                .map(row -> toRefusal(row, names, sessions.get(row.getSessionId()), classNames))
                .toList();
    }

    @Override
    public PagedResponse<AttendanceDto> list(PaginationRequest page, String locationId, String memberId) {
        Query query = Query.query(listCriteria(locationId, memberId));
        long total = mongoTemplate.count(query, Attendance.class);
        query.with(Sort.by(Sort.Direction.DESC, "at"));
        query.skip((long) (page.page() - 1) * page.pageSize()).limit(page.pageSize());
        List<Attendance> rows = mongoTemplate.find(query, Attendance.class);
        Map<String, String> names =
                names(rows.stream().map(Attendance::getMemberId).toList());
        Map<String, ClassSession> sessions =
                sessionsById(rows.stream().map(Attendance::getSessionId).toList());
        Map<String, String> classNames = classNames(List.copyOf(sessions.values()));
        List<AttendanceDto> items = rows.stream()
                .map(row -> toDto(row, names, sessions.get(row.getSessionId()), classNames))
                .toList();
        return PagedResponses.of(items, page, total);
    }

    private CheckInResult rollOne(ClassSession session, String memberId, String opId, Instant at) {
        Resolved resolved = live(memberId) == null
                ? new Resolved(null, Attendance.ROLL_CALL, true)
                : new Resolved(memberId, Attendance.ROLL_CALL, false);
        return attempt(null, session.getLocationId(), session, resolved, opId, at);
    }

    private CheckInResult attempt(
            String pointId, String locationId, ClassSession session, Resolved resolved, String opId, Instant at) {
        String sessionId = session == null ? null : session.getId();
        AccessRules.Decision decision = decide(resolved, session, locationId, at);
        return store(new Attempt(
                pointId,
                locationId,
                sessionId,
                resolved.memberId(),
                resolved.method(),
                opId,
                at,
                decision.outcome(),
                decision.reason(),
                false,
                null));
    }

    private AccessRules.Decision decide(Resolved resolved, ClassSession session, String locationId, Instant at) {
        if (resolved.unknownCode() || resolved.memberId() == null) {
            return AccessRules.Decision.refuse(AccessEvent.UNKNOWN_CODE);
        }
        if (session != null && !locationId.equals(session.getLocationId())) {
            return AccessRules.Decision.refuse(AccessEvent.NOT_COVERED);
        }
        AccessSettings policy = policy();
        return AccessRules.decide(
                memberships(resolved.memberId()),
                locationId,
                at,
                locationGuard.zoneOf(locationId),
                session != null,
                policy.isPastDueRefuses(),
                policy.getPastDueRefuseAfterDays());
    }

    private CheckInResult store(Attempt attempt) {
        boolean facility = facilityOn(attempt.locationId());
        CheckInResult replayed = replay(attempt.opId(), facility);
        if (replayed != null) {
            return replayed;
        }
        AccessEvent event = facility ? insertEvent(eventFrom(attempt)) : null;
        if (facility && event == null) {
            CheckInResult raced = replay(attempt.opId(), true);
            if (raced != null) {
                return raced;
            }
        }
        Attendance attendance = null;
        if (shouldAttend(attempt)) {
            attendance = insertAttendance(attendanceFrom(attempt));
        }
        return result(attempt.outcome(), attempt.reason(), attempt.memberId(), attendance, event, attempt.opId());
    }

    private boolean shouldAttend(Attempt attempt) {
        boolean letIn =
                AccessEvent.ALLOWED.equals(attempt.outcome()) || AccessEvent.OVERRIDDEN.equals(attempt.outcome());
        if (!letIn) {
            return false;
        }
        if (attempt.override() || attempt.sessionId() != null) {
            return true;
        }
        return policy().isCountEntriesAsAttendance();
    }

    private Resolved resolveKiosk(String code, Instant at) {
        int dot = code.indexOf(RotatingCodes.SEPARATOR);
        String head = dot > 0 ? code.substring(0, dot) : "";
        if (OBJECT_ID.matcher(head).matches()) {
            boolean valid = RotatingCodes.matches(codeKey.bytes(), head, code.substring(dot + 1), at);
            if (!valid || live(head) == null) {
                return new Resolved(null, Attendance.KIOSK, true);
            }
            return new Resolved(head, Attendance.KIOSK, false);
        }
        MemberCode stored = mongoTemplate.findOne(
                Query.query(Criteria.where("staticCodeHash")
                        .is(RotatingCodes.sha256Hex(code))
                        .and("revokedAt")
                        .is(null)),
                MemberCode.class);
        if (stored == null || live(stored.getMemberId()) == null) {
            return new Resolved(null, Attendance.CODE, true);
        }
        return new Resolved(stored.getMemberId(), Attendance.CODE, false);
    }

    private CheckInResult replay(String opId, boolean facility) {
        if (facility) {
            AccessEvent event = findEvent(opId);
            if (event != null) {
                return fromEvent(event);
            }
        }
        Attendance attendance = findAttendanceByOp(opId);
        if (attendance == null) {
            return null;
        }
        return result(AccessEvent.ALLOWED, null, attendance.getMemberId(), attendance, null, opId);
    }

    private CheckInResult fromEvent(AccessEvent event) {
        Attendance attendance = findAttendanceByOp(event.getOpId());
        if (attendance == null && event.getSessionId() != null && event.getMemberId() != null) {
            attendance = findAttendanceBySession(event.getMemberId(), event.getSessionId());
        }
        return result(event.getOutcome(), event.getReason(), event.getMemberId(), attendance, event, event.getOpId());
    }

    private AccessEvent insertEvent(AccessEvent event) {
        try {
            transactions.executeWithoutResult(status -> mongoTemplate.insert(event));
        } catch (DuplicateKeyException duplicate) {
            return null;
        }
        auditRecorder.record(AuditAction.Create, AccessEvent.ENTITY_NAME, event.getId(), 1);
        return event;
    }

    private Attendance insertAttendance(Attendance row) {
        try {
            transactions.executeWithoutResult(status -> {
                mongoTemplate.insert(row);
                events.publishEvent(new AttendanceRecorded(row.getId()));
            });
        } catch (DuplicateKeyException duplicate) {
            return existingAttendance(row);
        }
        auditRecorder.record(AuditAction.Create, Attendance.ENTITY_NAME, row.getId(), 1);
        return row;
    }

    private Attendance existingAttendance(Attendance row) {
        Attendance byOp = findAttendanceByOp(row.getOpId());
        if (byOp != null) {
            return byOp;
        }
        if (row.getSessionId() == null) {
            return null;
        }
        return findAttendanceBySession(row.getMemberId(), row.getSessionId());
    }

    private List<KioskSession> sessions(String locationId, ZoneId zone) {
        LocalDate day = clock.instant().atZone(zone).toLocalDate();
        Instant start = day.atStartOfDay(zone).toInstant();
        Instant end = day.plusDays(1).atStartOfDay(zone).toInstant();
        List<ClassSession> rows = mongoTemplate.find(
                Query.query(Criteria.where("locationId")
                                .is(locationId)
                                .and("startsAt")
                                .gte(start)
                                .lt(end)
                                .and("state")
                                .is(ClassSession.SCHEDULED))
                        .with(Sort.by("startsAt")),
                ClassSession.class);
        Map<String, String> classNames = classNames(rows);
        List<KioskSession> sessions = new ArrayList<>();
        for (ClassSession row : rows) {
            sessions.add(new KioskSession(
                    row.getId(), classNames.get(row.getClassId()), row.getStartsAt(), row.getEndsAt()));
        }
        return sessions;
    }

    private List<KioskCode> codes(String locationId) {
        Map<String, MembershipPlan> plans = new HashMap<>();
        Set<String> covering = new HashSet<>();
        for (MembershipPlan plan : mongoTemplate.findAll(MembershipPlan.class)) {
            plans.put(plan.getId(), plan);
            if (plan.getLocationIds() != null && plan.getLocationIds().contains(locationId)) {
                covering.add(plan.getId());
            }
        }
        if (covering.isEmpty()) {
            return List.of();
        }
        List<Membership> rows =
                mongoTemplate.find(Query.query(Criteria.where("planId").in(covering)), Membership.class);
        Map<String, List<Membership>> byMember = new LinkedHashMap<>();
        for (Membership row : rows) {
            byMember.computeIfAbsent(row.getMemberId(), id -> new ArrayList<>()).add(row);
        }
        List<KioskCode> codes = new ArrayList<>();
        for (Map.Entry<String, List<Membership>> entry : byMember.entrySet()) {
            addCode(codes, entry.getKey(), entry.getValue(), plans);
        }
        return codes;
    }

    private void addCode(
            List<KioskCode> codes, String memberId, List<Membership> rows, Map<String, MembershipPlan> plans) {
        if (live(memberId) == null) {
            return;
        }
        String code = ensureCode(memberId);
        if (code == null) {
            return;
        }
        codes.add(new KioskCode(memberId, code, snapshots(rows, plans)));
    }

    private String ensureCode(String memberId) {
        MemberCode existing =
                mongoTemplate.findOne(Query.query(Criteria.where("memberId").is(memberId)), MemberCode.class);
        if (existing != null) {
            return existing.getRevokedAt() == null
                    ? RotatingCodes.staticCode(codeKey.bytes(), memberId, existing.getGeneration())
                    : null;
        }
        String code = RotatingCodes.staticCode(codeKey.bytes(), memberId, 1);
        MemberCode created = MemberCode.builder()
                .id(newId())
                .memberId(memberId)
                .generation(1)
                .staticCodeHash(RotatingCodes.sha256Hex(code))
                .build();
        try {
            mongoTemplate.insert(created);
        } catch (DuplicateKeyException duplicate) {
            return ensureCode(memberId);
        }
        return code;
    }

    private List<KioskMembership> snapshots(List<Membership> rows, Map<String, MembershipPlan> plans) {
        List<KioskMembership> snapshots = new ArrayList<>();
        for (Membership row : rows) {
            MembershipPlan plan = plans.get(row.getPlanId());
            if (plan != null) {
                snapshots.add(snapshot(row, plan));
            }
        }
        return snapshots;
    }

    private static KioskMembership snapshot(Membership row, MembershipPlan plan) {
        List<String> locations = plan.getLocationIds() == null ? List.of() : List.copyOf(plan.getLocationIds());
        List<com.bjjeire.api.membership.AccessWindow> windows =
                plan.getAccessWindows() == null ? List.of() : List.copyOf(plan.getAccessWindows());
        return new KioskMembership(
                row.getState(),
                plan.getId(),
                plan.getKind(),
                locations,
                plan.isAnyOpenHours(),
                windows,
                row.getClassesLeft(),
                row.getNextBillingOn());
    }

    private List<AccessRules.Covered> memberships(String memberId) {
        List<AccessRules.Covered> covered = new ArrayList<>();
        List<Membership> rows =
                mongoTemplate.find(Query.query(Criteria.where("memberId").is(memberId)), Membership.class);
        for (Membership row : rows) {
            MembershipPlan plan = mongoTemplate.findById(row.getPlanId(), MembershipPlan.class);
            if (plan != null) {
                covered.add(new AccessRules.Covered(row, plan));
            }
        }
        return covered;
    }

    private ClassSession classSession(String sessionId) {
        if (sessionId == null) {
            return null;
        }
        ClassSession session = mongoTemplate.findById(sessionId, ClassSession.class);
        if (session == null) {
            throw ApiProblems.notFound();
        }
        return session;
    }

    private Instant requireAt(Instant at) {
        Instant now = clock.instant();
        Instant when = at == null ? now : at;
        if (when.isBefore(now.minus(PAST)) || when.isAfter(now.plus(FUTURE))) {
            throw ApiProblems.validation("At", "Check-in time must be within the last 24 hours.", "INVALID_VALUE");
        }
        return when;
    }

    private boolean facilityOn(String locationId) {
        return featureFlags.isEnabled(FeatureFlag.FACILITY_ACCESS, FeatureFlagContext.at(locationId));
    }

    private boolean overridable(String locationId) {
        return facilityOn(locationId)
                && featureFlags.isEnabled(FeatureFlag.ATTENDANCE, FeatureFlagContext.at(locationId));
    }

    private AccessSettings policy() {
        AccessSettings stored = mongoTemplate.findById(AccessSettings.ID, AccessSettings.class);
        return stored == null ? AccessSettings.builder().id(AccessSettings.ID).build() : stored;
    }

    private Member live(String memberId) {
        Member member = mongoTemplate.findById(memberId, Member.class);
        if (member == null || Member.DELETED.equals(member.getState())) {
            return null;
        }
        return member;
    }

    private Criteria listCriteria(String locationId, String memberId) {
        List<Criteria> parts = new ArrayList<>();
        Criteria reach = locationGuard.reachableCriteria("locationId");
        if (reach != null) {
            parts.add(reach);
        }
        if (locationId != null && !locationId.isBlank()) {
            featureGuard.require(FeatureFlag.ATTENDANCE, locationId);
            locationGuard.requireReach(locationId);
            parts.add(Criteria.where("locationId").is(locationId));
        }
        if (memberId != null && !memberId.isBlank()) {
            parts.add(Criteria.where("memberId").is(memberId));
        }
        if (parts.isEmpty()) {
            return new Criteria();
        }
        return new Criteria().andOperator(parts);
    }

    private AccessEvent eventFrom(Attempt attempt) {
        return AccessEvent.builder()
                .id(newId())
                .memberId(attempt.memberId())
                .checkInPointId(attempt.pointId())
                .locationId(attempt.locationId())
                .sessionId(attempt.sessionId())
                .at(attempt.at())
                .outcome(attempt.outcome())
                .reason(attempt.reason())
                .opId(attempt.opId())
                .build();
    }

    private Attendance attendanceFrom(Attempt attempt) {
        return Attendance.builder()
                .id(newId())
                .memberId(attempt.memberId())
                .sessionId(attempt.sessionId())
                .locationId(attempt.locationId())
                .at(attempt.at())
                .sessionDate(attempt.at()
                        .atZone(locationGuard.zoneOf(attempt.locationId()))
                        .toLocalDate())
                .method(attempt.method())
                .opId(attempt.opId())
                .override(attempt.overrideDetails())
                .build();
    }

    private CheckInResult result(
            String outcome, String reason, String memberId, Attendance attendance, AccessEvent event, String opId) {
        String shown =
                AccessEvent.ALLOWED.equals(outcome) || AccessEvent.OVERRIDDEN.equals(outcome) ? name(memberId) : null;
        return new CheckInResult(
                outcome,
                reason,
                memberId,
                shown,
                attendance == null ? null : attendance.getId(),
                event == null ? null : event.getId(),
                opId);
    }

    private static RefusalDto toRefusal(
            AccessEvent row, Map<String, String> names, ClassSession session, Map<String, String> classNames) {
        return new RefusalDto(
                row.getId(),
                row.getMemberId(),
                names.get(row.getMemberId()),
                row.getLocationId(),
                row.getSessionId(),
                session == null ? null : classNames.get(session.getClassId()),
                session == null ? null : session.getStartsAt(),
                row.getAt(),
                row.getReason());
    }

    private static AttendanceDto toDto(
            Attendance row, Map<String, String> names, ClassSession session, Map<String, String> classNames) {
        AttendanceOverride override = row.getOverride();
        return new AttendanceDto(
                row.getId(),
                row.getMemberId(),
                names.get(row.getMemberId()),
                row.getSessionId(),
                session == null ? null : classNames.get(session.getClassId()),
                session == null ? null : session.getStartsAt(),
                row.getLocationId(),
                row.getAt(),
                row.getSessionDate(),
                row.getMethod(),
                row.getOpId(),
                override == null ? null : override.getBy(),
                override == null ? null : override.getReason());
    }

    private Map<String, ClassSession> sessionsById(List<String> ids) {
        Set<String> wanted = new HashSet<>(ids);
        wanted.remove(null);
        Map<String, ClassSession> sessions = new HashMap<>();
        if (wanted.isEmpty()) {
            return sessions;
        }
        for (ClassSession session :
                mongoTemplate.find(Query.query(Criteria.where("_id").in(wanted)), ClassSession.class)) {
            sessions.put(session.getId(), session);
        }
        return sessions;
    }

    private Map<String, String> classNames(List<ClassSession> rows) {
        Set<String> ids = new HashSet<>();
        for (ClassSession row : rows) {
            if (row.getClassId() != null) {
                ids.add(row.getClassId());
            }
        }
        Map<String, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        for (TimetableClass timetableClass :
                mongoTemplate.find(Query.query(Criteria.where("_id").in(ids)), TimetableClass.class)) {
            names.put(timetableClass.getId(), timetableClass.getName());
        }
        return names;
    }

    private Map<String, String> names(List<String> ids) {
        Map<String, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        for (Member member :
                mongoTemplate.find(Query.query(Criteria.where("_id").in(ids)), Member.class)) {
            names.put(member.getId(), member.getName());
        }
        return names;
    }

    private String name(String memberId) {
        if (memberId == null) {
            return null;
        }
        Member member = mongoTemplate.findById(memberId, Member.class);
        return member == null ? null : member.getName();
    }

    private AccessEvent findEvent(String opId) {
        return mongoTemplate.findOne(Query.query(Criteria.where("opId").is(opId)), AccessEvent.class);
    }

    private Attendance findAttendanceByOp(String opId) {
        return mongoTemplate.findOne(Query.query(Criteria.where("opId").is(opId)), Attendance.class);
    }

    private Attendance findAttendanceBySession(String memberId, String sessionId) {
        return mongoTemplate.findOne(
                Query.query(
                        Criteria.where("memberId").is(memberId).and("sessionId").is(sessionId)),
                Attendance.class);
    }

    private static String newId() {
        return new ObjectId().toHexString();
    }

    /** One member coming in at one place, for one class or none. */
    private record Entry(String memberId, String locationId, String sessionId) {}

    private record Resolved(String memberId, String method, boolean unknownCode) {}

    private record Attempt(
            String pointId,
            String locationId,
            String sessionId,
            String memberId,
            String method,
            String opId,
            Instant at,
            String outcome,
            String reason,
            boolean override,
            AttendanceOverride overrideDetails) {}
}

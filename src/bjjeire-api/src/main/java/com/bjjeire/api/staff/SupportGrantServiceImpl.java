package com.bjjeire.api.staff;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditLogEntry;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.UriService;
import com.bjjeire.api.staff.StaffCommands.CreateSupportGrantCommand;
import com.bjjeire.api.staff.StaffDtos.SupportActionDto;
import com.bjjeire.api.staff.StaffDtos.SupportGrantDto;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

@Service
@Profile("!seeder")
@RequiredArgsConstructor
public class SupportGrantServiceImpl implements SupportGrantService {
    private final MongoTemplate mongoTemplate;
    private final StaffLinks links;
    private final StaffSessions sessions;
    private final StaffMails mails;
    private final StaffDirectory directory;
    private final AuditRecorder auditRecorder;
    private final UriService uriService;
    private final Clock clock;

    @Override
    public PagedResponse<SupportGrantDto> list(PaginationRequest pagination, String basePath) {
        Query query = new Query();
        long total = mongoTemplate.count(query, SupportGrant.class);
        query.with(PageRequest.of(
                pagination.page() - 1, pagination.pageSize(), Sort.by(Sort.Direction.DESC, "startsAt", "_id")));
        Instant now = clock.instant();
        List<SupportGrantDto> grants = mongoTemplate.find(query, SupportGrant.class).stream()
                .map(grant -> toDto(grant, now))
                .toList();
        return PagedResponses.withNavigationLinks(PagedResponses.of(grants, pagination, total), uriService, basePath);
    }

    @Override
    public SupportGrantDto create(CreateSupportGrantCommand command) {
        StaffAccess owner = StaffAccess.current().orElseThrow(ApiProblems::forbidden);
        Instant now = clock.instant();
        Duration length = Duration.ofHours(command.hours());
        if (length.compareTo(SupportGrant.LONGEST) > 0) {
            length = SupportGrant.LONGEST;
        }
        SupportGrant grant = mongoTemplate.insert(SupportGrant.builder()
                .operatorEmail(StaffSessionServiceImpl.normalise(command.operatorEmail()))
                .reason(command.reason().trim())
                .grantedBy(owner.staffLoginId())
                .startsAt(now)
                .endsAt(now.plus(length))
                .createdAt(now)
                .build());
        auditRecorder.record(AuditAction.Create, SupportGrant.ENTITY_NAME, grant.getId(), 1);
        mails.support(grant, links.create(StaffLinkPurpose.SUPPORT, null, grant.getId(), grant.getEndsAt()));
        return toDto(grant, now);
    }

    @Override
    public Optional<SupportGrantDto> end(String id) {
        SupportGrant existing = mongoTemplate.findById(id, SupportGrant.class);
        if (existing == null) {
            return Optional.empty();
        }
        Instant now = clock.instant();
        SupportGrant ended = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(id)
                        .and("endedAt")
                        .is(null)
                        .and("endsAt")
                        .gt(now)),
                new Update().set("endedAt", now),
                FindAndModifyOptions.options().returnNew(true),
                SupportGrant.class);
        if (ended == null) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This support access has already ended.");
        }
        directory.evictGrant(id);
        sessions.revokeGrant(id);
        auditRecorder.record(AuditAction.Update, SupportGrant.ENTITY_NAME, id, 1);
        return Optional.of(toDto(ended, now));
    }

    @Override
    public Optional<PagedResponse<SupportActionDto>> actions(String id, PaginationRequest pagination, String basePath) {
        if (!mongoTemplate.exists(Query.query(Criteria.where("_id").is(id)), SupportGrant.class)) {
            return Optional.empty();
        }
        Query query = Query.query(Criteria.where("supportGrantId").is(id));
        long total = mongoTemplate.count(query, AuditLogEntry.class);
        query.with(PageRequest.of(
                pagination.page() - 1, pagination.pageSize(), Sort.by(Sort.Direction.ASC, "timestampUtc", "_id")));
        List<SupportActionDto> actions = mongoTemplate.find(query, AuditLogEntry.class).stream()
                .map(entry -> new SupportActionDto(
                        entry.getTimestampUtc(),
                        entry.getAction() == null ? null : entry.getAction().name(),
                        entry.getEntityType(),
                        entry.getEntityId()))
                .toList();
        return Optional.of(PagedResponses.withNavigationLinks(
                PagedResponses.of(actions, pagination, total), uriService, basePath));
    }

    private static SupportGrantDto toDto(SupportGrant grant, Instant now) {
        return new SupportGrantDto(
                grant.getId(),
                grant.getOperatorEmail(),
                grant.getReason(),
                grant.getGrantedBy(),
                grant.getStartsAt(),
                grant.getEndsAt(),
                grant.getEndedAt(),
                grant.liveAt(now));
    }
}

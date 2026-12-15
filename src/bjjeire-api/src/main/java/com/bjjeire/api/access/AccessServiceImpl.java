package com.bjjeire.api.access;

import com.bjjeire.api.access.AccessDtos.AccessEventDto;
import com.bjjeire.api.access.AccessDtos.AccessSettingsDto;
import com.bjjeire.api.access.AccessDtos.UpdateAccessSettingsCommand;
import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureGuard;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/** Reads the access log and stores the owner's entry policy. */
@Service
public class AccessServiceImpl implements AccessService {
    private final MongoTemplate mongoTemplate;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final AuditRecorder auditRecorder;

    /** Wires the collaborators. */
    public AccessServiceImpl(
            MongoTemplate mongoTemplate,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            AuditRecorder auditRecorder) {
        this.mongoTemplate = mongoTemplate;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.auditRecorder = auditRecorder;
    }

    @Override
    public PagedResponse<AccessEventDto> log(PaginationRequest page, String locationId) {
        Query query = Query.query(criteria(locationId));
        long total = mongoTemplate.count(query, AccessEvent.class);
        query.with(Sort.by(Sort.Direction.DESC, "at"));
        query.skip((long) (page.page() - 1) * page.pageSize()).limit(page.pageSize());
        List<AccessEvent> rows = mongoTemplate.find(query, AccessEvent.class);
        Map<String, String> memberNames = names(rows);
        Map<String, String> pointNames = pointNames(rows);
        List<AccessEventDto> items = new ArrayList<>();
        for (AccessEvent row : rows) {
            items.add(toDto(row, memberNames, pointNames));
        }
        return PagedResponses.of(items, page, total);
    }

    @Override
    public AccessSettingsDto settings() {
        return toDto(storedOrDefault());
    }

    @Override
    public AccessSettingsDto update(UpdateAccessSettingsCommand command) {
        AccessSettings stored = mongoTemplate.findById(AccessSettings.ID, AccessSettings.class);
        long current = stored == null ? 0L : stored.getVersion();
        Versions.requireMatch(command.version(), current);
        AccessSettings next = stored == null ? new AccessSettings() : stored;
        next.setId(AccessSettings.ID);
        next.setCountEntriesAsAttendance(command.countEntriesAsAttendance());
        next.setPastDueRefuses(command.pastDueRefuses());
        next.setPastDueRefuseAfterDays(command.pastDueRefuseAfterDays());
        next.setVersion(current + 1);
        if (stored == null) {
            mongoTemplate.insert(next);
        } else {
            mongoTemplate.save(next);
        }
        auditRecorder.record(AuditAction.Update, AccessSettings.ENTITY_NAME, AccessSettings.ID, 1);
        return toDto(next);
    }

    private Criteria criteria(String locationId) {
        List<Criteria> parts = new ArrayList<>();
        Criteria reach = locationGuard.reachableCriteria("locationId");
        if (reach != null) {
            parts.add(reach);
        }
        if (locationId != null && !locationId.isBlank()) {
            featureGuard.require(FeatureFlag.FACILITY_ACCESS, locationId);
            locationGuard.requireReach(locationId);
            parts.add(Criteria.where("locationId").is(locationId));
        }
        if (parts.isEmpty()) {
            return new Criteria();
        }
        return new Criteria().andOperator(parts);
    }

    private AccessSettings storedOrDefault() {
        AccessSettings stored = mongoTemplate.findById(AccessSettings.ID, AccessSettings.class);
        return stored == null ? AccessSettings.builder().id(AccessSettings.ID).build() : stored;
    }

    private Map<String, String> names(List<AccessEvent> rows) {
        List<String> ids = new ArrayList<>();
        for (AccessEvent row : rows) {
            if (row.getMemberId() != null) {
                ids.add(row.getMemberId());
            }
        }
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

    private Map<String, String> pointNames(List<AccessEvent> rows) {
        List<String> ids = new ArrayList<>();
        for (AccessEvent row : rows) {
            if (row.getCheckInPointId() != null) {
                ids.add(row.getCheckInPointId());
            }
        }
        Map<String, String> names = new HashMap<>();
        if (ids.isEmpty()) {
            return names;
        }
        Query points = Query.query(Criteria.where("_id").in(ids));
        for (Document point : mongoTemplate.find(points, Document.class, "checkInPoints")) {
            Object id = point.get("_id");
            if (id != null) {
                names.put(id.toString(), point.getString("name"));
            }
        }
        return names;
    }

    private static AccessEventDto toDto(
            AccessEvent row, Map<String, String> memberNames, Map<String, String> pointNames) {
        return new AccessEventDto(
                row.getId(),
                row.getMemberId(),
                memberNames.get(row.getMemberId()),
                row.getCheckInPointId(),
                pointNames.get(row.getCheckInPointId()),
                row.getLocationId(),
                row.getSessionId(),
                row.getAt(),
                row.getOutcome(),
                row.getReason(),
                row.getOpId());
    }

    private static AccessSettingsDto toDto(AccessSettings settings) {
        long version = settings.getVersion() == null ? 0L : settings.getVersion();
        return new AccessSettingsDto(
                settings.isCountEntriesAsAttendance(),
                settings.isPastDueRefuses(),
                settings.getPastDueRefuseAfterDays(),
                version);
    }
}

package com.bjjeire.api.staff;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditInfoProvider;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.StaffRole;
import com.bjjeire.api.common.UriService;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.staff.StaffCommands.InviteStaffCommand;
import com.bjjeire.api.staff.StaffCommands.UpdateStaffCommand;
import com.bjjeire.api.staff.StaffDtos.StaffLoginDto;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import com.mongodb.MongoException;
import java.time.Clock;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.server.ResponseStatusException;

@Service
@Profile("!seeder")
@RequiredArgsConstructor
public class StaffAdminServiceImpl implements StaffAdminService {
    /** Attempts of a change that conflicted with another owner change at the same moment. */
    private static final int OWNER_CHANGE_ATTEMPTS = 5;

    private final MongoTemplate mongoTemplate;
    private final TransactionOperations transactions;
    private final LocationGuard locationGuard;
    private final StaffLinks links;
    private final StaffSessions sessions;
    private final StaffMails mails;
    private final StaffViews views;
    private final StaffDirectory directory;
    private final AuditRecorder auditRecorder;
    private final AuditInfoProvider auditInfo;
    private final UriService uriService;
    private final Clock clock;

    @Override
    public PagedResponse<StaffLoginDto> list(PaginationRequest pagination, String basePath) {
        Query query = Query.query(Criteria.where("state").ne(StaffLoginState.REMOVED));
        long total = mongoTemplate.count(query, StaffLogin.class);
        query.with(PageRequest.of(
                pagination.page() - 1, pagination.pageSize(), Sort.by(Sort.Direction.ASC, "displayName", "_id")));
        List<StaffLoginDto> logins = mongoTemplate.find(query, StaffLogin.class).stream()
                .map(views::login)
                .toList();
        return PagedResponses.withNavigationLinks(PagedResponses.of(logins, pagination, total), uriService, basePath);
    }

    @Override
    public StaffLoginDto invite(InviteStaffCommand command) {
        String email = StaffSessionServiceImpl.normalise(command.email());
        List<String> locations = locations(command.role(), command.locationIds(), List.of());
        StaffLogin existing =
                mongoTemplate.findOne(Query.query(Criteria.where("email").is(email)), StaffLogin.class);
        StaffLogin invited;
        if (existing == null) {
            try {
                invited = mongoTemplate.insert(StaffLogin.builder()
                        .email(email)
                        .displayName(command.displayName().trim())
                        .role(command.role())
                        .locationIds(locations)
                        .state(StaffLoginState.INVITED)
                        .securityVersion(0L)
                        .version(0L)
                        .createdAt(clock.instant())
                        .createdBy(actor())
                        .build());
            } catch (DuplicateKeyException duplicate) {
                throw alreadyStaff();
            }
            auditRecorder.record(AuditAction.Create, StaffLogin.ENTITY_NAME, invited.getId(), 1);
        } else if (existing.getState() == StaffLoginState.REMOVED) {
            invited = mongoTemplate.findAndModify(
                    Query.query(Criteria.where("_id")
                            .is(existing.getId())
                            .and("state")
                            .is(StaffLoginState.REMOVED)),
                    new Update()
                            .set("displayName", command.displayName().trim())
                            .set("role", command.role())
                            .set("locationIds", locations)
                            .set("state", StaffLoginState.INVITED)
                            .unset("removedAt")
                            .inc("securityVersion", 1)
                            .inc("version", 1),
                    FindAndModifyOptions.options().returnNew(true),
                    StaffLogin.class);
            if (invited == null) {
                throw alreadyStaff();
            }
            directory.evictLogin(invited.getId());
            auditRecorder.record(AuditAction.Update, StaffLogin.ENTITY_NAME, invited.getId(), 1);
        } else {
            throw alreadyStaff();
        }
        links.deleteUnusedInvites(invited.getId());
        mails.invite(invited, links.create(StaffLinkPurpose.INVITE, invited.getId()));
        return views.login(invited);
    }

    @Override
    public Optional<StaffLoginDto> update(String id, UpdateStaffCommand command) {
        StaffLogin current = mongoTemplate.findById(id, StaffLogin.class);
        if (current == null || current.getState() == StaffLoginState.REMOVED) {
            return Optional.empty();
        }
        List<String> locations = locations(command.role(), command.locationIds(), current.getLocationIds());
        boolean securityChange = current.getRole() != command.role()
                || !Set.copyOf(current.getLocationIds()).equals(Set.copyOf(locations));
        boolean leavesOwners = current.getRole() == StaffRole.OWNER && command.role() != StaffRole.OWNER;
        Update update = new Update()
                .set("displayName", command.displayName().trim())
                .set("role", command.role())
                .set("locationIds", locations)
                .inc("version", 1);
        if (securityChange) {
            update.inc("securityVersion", 1);
        }
        StaffLogin saved = ownerChange(current, leavesOwners, () -> {
            StaffLogin changed = mongoTemplate.findAndModify(
                    Query.query(Criteria.where("_id")
                            .is(id)
                            .and("version")
                            .is(command.version())
                            .and("state")
                            .ne(StaffLoginState.REMOVED)),
                    update,
                    FindAndModifyOptions.options().returnNew(true),
                    StaffLogin.class);
            if (changed == null) {
                throw ApiProblems.conflict(
                        ProblemTypes.CONFLICT, "This staff member was changed by someone else. Reload and try again.");
            }
            return changed;
        });
        directory.evictLogin(id);
        auditRecorder.record(AuditAction.Update, StaffLogin.ENTITY_NAME, id, 1);
        return Optional.of(views.login(saved));
    }

    @Override
    public boolean remove(String id) {
        StaffLogin current = mongoTemplate.findById(id, StaffLogin.class);
        if (current == null || current.getState() == StaffLoginState.REMOVED) {
            return false;
        }
        ownerChange(
                current,
                current.getRole() == StaffRole.OWNER,
                () -> mongoTemplate.findAndModify(
                        Query.query(Criteria.where("_id").is(id).and("state").ne(StaffLoginState.REMOVED)),
                        new Update()
                                .set("state", StaffLoginState.REMOVED)
                                .set("removedAt", clock.instant())
                                .inc("securityVersion", 1)
                                .inc("version", 1),
                        FindAndModifyOptions.options().returnNew(true),
                        StaffLogin.class));
        directory.evictLogin(id);
        sessions.revokeLogin(id);
        links.deleteUnusedInvites(id);
        auditRecorder.record(AuditAction.Delete, StaffLogin.ENTITY_NAME, id, 1);
        return true;
    }

    @Override
    public Optional<StaffLoginDto> reinvite(String id) {
        StaffLogin login = mongoTemplate.findById(id, StaffLogin.class);
        if (login == null || login.getState() == StaffLoginState.REMOVED) {
            return Optional.empty();
        }
        if (login.getState() != StaffLoginState.INVITED) {
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT, "This staff member has already signed in. They can ask for a sign-in link.");
        }
        links.deleteUnusedInvites(id);
        mails.invite(login, links.create(StaffLinkPurpose.INVITE, id));
        auditRecorder.record(AuditAction.Update, StaffLogin.ENTITY_NAME, id, 1);
        return Optional.of(views.login(login));
    }

    @Override
    public boolean removePasskey(String id, String passkeyId) {
        long removed = mongoTemplate
                .remove(
                        Query.query(Criteria.where("_id")
                                .is(passkeyId)
                                .and("staffLoginId")
                                .is(id)),
                        StaffCredential.class)
                .getDeletedCount();
        if (removed > 0) {
            auditRecorder.record(AuditAction.Delete, StaffCredential.ENTITY_NAME, passkeyId, removed);
        }
        return removed > 0;
    }

    /**
     * Runs a change to a login. When the change takes an active owner away, it runs in a transaction that first counts
     * the other active owners and bumps every active owner's guard, so two such changes at once write the same
     * documents: one is aborted, retried, and then sees the owner the other left (FR-002).
     */
    private StaffLogin ownerChange(StaffLogin current, boolean takesOwnerAway, Supplier<StaffLogin> change) {
        if (!takesOwnerAway || current.getState() != StaffLoginState.ACTIVE) {
            return change.get();
        }
        for (int attempt = 1; ; attempt++) {
            try {
                return transactions.execute(status -> {
                    Criteria activeOwners = Criteria.where("role")
                            .is(StaffRole.OWNER)
                            .and("state")
                            .is(StaffLoginState.ACTIVE);
                    long others = mongoTemplate.count(
                            Query.query(Criteria.where("role")
                                    .is(StaffRole.OWNER)
                                    .and("state")
                                    .is(StaffLoginState.ACTIVE)
                                    .and("_id")
                                    .ne(current.getId())),
                            StaffLogin.class);
                    if (others == 0) {
                        throw ApiProblems.conflict(
                                ProblemTypes.LAST_OWNER,
                                "An organisation always keeps one owner. Make someone else an owner first.");
                    }
                    mongoTemplate.updateMulti(
                            Query.query(activeOwners), new Update().inc("ownerGuard", 1), StaffLogin.class);
                    return change.get();
                });
            } catch (DataAccessException conflict) {
                if (attempt >= OWNER_CHANGE_ATTEMPTS || !isTransient(conflict)) {
                    throw conflict;
                }
            }
        }
    }

    private static boolean isTransient(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof MongoException mongo
                    && (mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)
                            || mongo.getCode() == 112)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The locations a role is saved with: none for an owner; at least one for anyone else, each existing, and each new
     * one open. A location the login already has may since have closed.
     */
    private List<String> locations(StaffRole role, List<String> requested, List<String> current) {
        if (role == StaffRole.OWNER) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        requested.stream().filter(Objects::nonNull).map(String::trim).forEach(unique::add);
        if (unique.isEmpty()) {
            throw ApiProblems.validation(
                    "LocationIds", "Choose at least one location for this role.", "LOCATION_REQUIRED");
        }
        for (String locationId : unique) {
            if (!org.bson.types.ObjectId.isValid(locationId)) {
                throw ApiProblems.validation("LocationIds", "This is not a location id.", "INVALID_OBJECT_ID");
            }
            if (current != null && current.contains(locationId)) {
                locationGuard.requireUsable(locationId, locationId);
            } else {
                locationGuard.requireOpen(locationId);
            }
        }
        return List.copyOf(unique);
    }

    private String actor() {
        return StaffAccess.current()
                .map(access -> access.staffLoginId() != null ? access.staffLoginId() : access.subject())
                .orElse(auditInfo.currentUser());
    }

    private static ResponseStatusException alreadyStaff() {
        return ApiProblems.conflict(ProblemTypes.CONFLICT, "This email already has a staff login.");
    }
}

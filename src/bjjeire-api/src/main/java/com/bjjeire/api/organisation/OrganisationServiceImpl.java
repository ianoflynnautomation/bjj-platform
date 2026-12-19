package com.bjjeire.api.organisation;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.common.HttpUrls;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PagedResponses;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.UriService;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.competition.CompetitionStatus;
import com.bjjeire.api.config.PaymentsProperties;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.order.OrderStatus;
import com.bjjeire.api.organisation.LocationCommands.CloseLocationCommand;
import com.bjjeire.api.organisation.LocationCommands.CreateLocationCommand;
import com.bjjeire.api.organisation.LocationCommands.LocationAddressCommand;
import com.bjjeire.api.organisation.LocationCommands.UpdateLocationCommand;
import com.bjjeire.api.organisation.OrganisationDtos.LocationDto;
import com.bjjeire.api.organisation.OrganisationDtos.OrganisationAdminDto;
import com.bjjeire.api.organisation.OrganisationDtos.OrganisationPublicDto;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/** Mongo implementation of {@link OrganisationService}. */
@Service
@RequiredArgsConstructor
public class OrganisationServiceImpl implements OrganisationService {
    private static final String EUR = "EUR";

    private final MongoTemplate mongoTemplate;
    private final AuditRecorder auditRecorder;
    private final ApiCache cache;
    private final UriService uriService;
    private final Clock clock;
    private final LocationGuard locationGuard;
    private final PaymentsProperties payments;

    @Override
    public Optional<OrganisationPublicDto> getPublic() {
        OrganisationSettings settings = settings();
        if (settings == null) {
            return Optional.empty();
        }
        return Optional.of(new OrganisationPublicDto(
                settings.getName(),
                settings.getLogoUrl(),
                settings.getFaviconUrl(),
                settings.getContactEmail(),
                defaultCurrency(),
                payments.feeBasisPoints()));
    }

    @Override
    public Optional<OrganisationAdminDto> getAdmin() {
        return Optional.ofNullable(settings()).map(OrganisationServiceImpl::toAdmin);
    }

    @Override
    public Optional<OrganisationAdminDto> update(UpdateOrganisationCommand command) {
        OrganisationSettings existing = settings();
        if (existing == null) {
            return Optional.empty();
        }
        String logoUrl = httpsOrNull(command.logoUrl(), "LogoUrl");
        String faviconUrl = httpsOrNull(command.faviconUrl(), "FaviconUrl");
        if (!command.version().equals(existing.getVersion())) {
            throw changed("This organisation was changed. Reload it and try again.");
        }
        OrganisationSettings saved = modifySettings(
                existing.getVersion(),
                new Update()
                        .set("name", command.name().trim())
                        .set("logoUrl", logoUrl)
                        .set("faviconUrl", faviconUrl)
                        .set("contactEmail", command.contactEmail().trim()));
        if (saved == null) {
            throw changed("This organisation was changed. Reload it and try again.");
        }
        auditRecorder.record(AuditAction.Update, OrganisationSettings.ENTITY_NAME, saved.getId(), 1);
        return Optional.of(toAdmin(saved));
    }

    @Override
    public Optional<OrganisationAdminDto> updateFinancialYearEnd(FinancialYearEndCommand command) {
        OrganisationSettings existing = settings();
        if (existing == null) {
            return Optional.empty();
        }
        if (!FinancialYearEnd.valid(command.month(), command.day())) {
            throw ApiProblems.validation(
                    "Day", "Choose a day that month has in every year.", "FINANCIAL_YEAR_END_INVALID");
        }
        if (!command.version().equals(existing.getVersion())) {
            throw changed("This organisation was changed. Reload it and try again.");
        }
        OrganisationSettings saved = modifySettings(
                existing.getVersion(),
                new Update().set("financialYearEnd", new FinancialYearEnd(command.month(), command.day())));
        if (saved == null) {
            throw changed("This organisation was changed. Reload it and try again.");
        }
        auditRecorder.record(AuditAction.Update, OrganisationSettings.ENTITY_NAME, saved.getId(), 1);
        return Optional.of(toAdmin(saved));
    }

    @Override
    public PagedResponse<LocationDto> listLocations(PaginationRequest pagination, String basePath) {
        // A manager lists only the locations they work at (spec 007 #9102).
        Query query = new Query();
        locationGuard
                .reachable()
                .ifPresent(ids -> query.addCriteria(Criteria.where("_id").in(ids)));
        long total = mongoTemplate.count(query, OrganisationLocation.class);
        query.with(PageRequest.of(pagination.page() - 1, pagination.pageSize(), Sort.by(Sort.Direction.ASC, "name")));
        List<LocationDto> locations = mongoTemplate.find(query, OrganisationLocation.class).stream()
                .map(OrganisationServiceImpl::toDto)
                .toList();
        return PagedResponses.withNavigationLinks(
                PagedResponses.of(locations, pagination, total), uriService, basePath);
    }

    @Override
    public LocationDto createLocation(CreateLocationCommand command) {
        OrganisationLocation location = OrganisationLocation.builder()
                .name(command.name().trim())
                .address(address(command.address()))
                .coordinates(command.coordinates())
                .timeZone(command.timeZone().trim())
                .currency(command.currency().trim().toUpperCase(Locale.ROOT))
                .state(LocationState.OPEN)
                .version(0L)
                .build();
        OrganisationLocation saved;
        try {
            saved = mongoTemplate.insert(location);
        } catch (DuplicateKeyException duplicate) {
            throw nameTaken(duplicate);
        }
        afterLocationWrite(AuditAction.Create, saved.getId());
        return toDto(saved);
    }

    @Override
    public Optional<LocationDto> updateLocation(String id, UpdateLocationCommand command) {
        OrganisationLocation existing = mongoTemplate.findById(id, OrganisationLocation.class);
        if (existing == null) {
            return Optional.empty();
        }
        if (!command.version().equals(existing.getVersion())) {
            throw changed("This location was changed. Reload it and try again.");
        }
        OrganisationLocation saved;
        try {
            saved = modifyLocation(
                    id,
                    command.version(),
                    new Update()
                            .set("name", command.name().trim())
                            .set("address", address(command.address()))
                            .set("coordinates", command.coordinates())
                            .set("timeZone", command.timeZone().trim())
                            .set("currency", command.currency().trim().toUpperCase(Locale.ROOT)));
        } catch (DuplicateKeyException duplicate) {
            throw nameTaken(duplicate);
        }
        if (saved == null) {
            throw changed("This location was changed. Reload it and try again.");
        }
        afterLocationWrite(AuditAction.Update, id);
        return Optional.of(toDto(saved));
    }

    @Override
    public Optional<LocationDto> closeLocation(String id, CloseLocationCommand command) {
        OrganisationLocation existing = mongoTemplate.findById(id, OrganisationLocation.class);
        if (existing == null) {
            return Optional.empty();
        }
        if (!command.version().equals(existing.getVersion())) {
            throw changed("This location was changed. Reload it and try again.");
        }
        if (existing.getState() == LocationState.CLOSED) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This location is already closed.");
        }
        if (inUse(existing)) {
            throw ApiProblems.conflict(
                    ProblemTypes.LOCATION_IN_USE,
                    "This location still has a competition to come or a paid order that has not been sent.");
        }
        OrganisationLocation saved = modifyLocation(
                id,
                command.version(),
                new Update().set("state", LocationState.CLOSED).set("closedAt", clock.instant()));
        if (saved == null) {
            throw changed("This location was changed. Reload it and try again.");
        }
        afterLocationWrite(AuditAction.Update, id);
        return Optional.of(toDto(saved));
    }

    private boolean inUse(OrganisationLocation location) {
        ZoneId zone = ZoneId.of(location.getTimeZone());
        LocalDate today = clock.instant().atZone(zone).toLocalDate();
        boolean competition = mongoTemplate.exists(
                Query.query(Criteria.where("locationId")
                        .is(location.getId())
                        .and("status")
                        .nin(CompetitionStatus.CANCELLED, CompetitionStatus.FINISHED)
                        .and("date")
                        .gte(today)),
                Competition.class);
        if (competition) {
            return true;
        }
        return mongoTemplate.exists(
                Query.query(Criteria.where("locationId")
                        .is(location.getId())
                        .and("status")
                        .is(OrderStatus.CONFIRMED)),
                MerchOrder.class);
    }

    private String defaultCurrency() {
        OrganisationLocation open = mongoTemplate.findOne(
                Query.query(Criteria.where("state").is(LocationState.OPEN))
                        .with(Sort.by(Sort.Direction.ASC, "name"))
                        .limit(1),
                OrganisationLocation.class);
        if (open != null && open.getCurrency() != null) {
            return open.getCurrency();
        }
        OrganisationLocation any = mongoTemplate.findOne(
                new Query().with(Sort.by(Sort.Direction.ASC, "name")).limit(1), OrganisationLocation.class);
        return any == null || any.getCurrency() == null ? EUR : any.getCurrency();
    }

    private OrganisationSettings settings() {
        return mongoTemplate.findById(OrganisationIds.SETTINGS, OrganisationSettings.class);
    }

    private OrganisationSettings modifySettings(Long version, Update update) {
        update.inc("version", 1);
        return mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(OrganisationIds.SETTINGS)
                        .and("version")
                        .is(version)),
                update,
                FindAndModifyOptions.options().returnNew(true),
                OrganisationSettings.class);
    }

    private OrganisationLocation modifyLocation(String id, Long version, Update update) {
        update.inc("version", 1);
        return mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(id).and("version").is(version)),
                update,
                FindAndModifyOptions.options().returnNew(true),
                OrganisationLocation.class);
    }

    private void afterLocationWrite(AuditAction action, String id) {
        auditRecorder.record(action, OrganisationLocation.ENTITY_NAME, id, 1);
        cache.removeByTag(ApiCache.COMPETITIONS_TAG);
        cache.removeByTag(ApiCache.MERCH_TAG);
    }

    private static LocationAddress address(LocationAddressCommand command) {
        String region = command.region();
        return new LocationAddress(
                command.street().trim(),
                command.postcode().trim(),
                command.city().trim(),
                region == null || region.isBlank() ? null : region.trim(),
                command.country().trim().toUpperCase(Locale.ROOT));
    }

    private static String httpsOrNull(String url, String field) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String trimmed = url.trim();
        if (!trimmed.regionMatches(true, 0, "https://", 0, "https://".length()) || !HttpUrls.isHttpOrHttps(trimmed)) {
            throw ApiProblems.validation(field, "Use an https address.", "INVALID_URL");
        }
        try {
            URI uri = URI.create(trimmed);
            if (!"https".equalsIgnoreCase(uri.getScheme())) {
                throw ApiProblems.validation(field, "Use an https address.", "INVALID_URL");
            }
        } catch (IllegalArgumentException rejected) {
            throw ApiProblems.validation(field, "Use an https address.", "INVALID_URL");
        }
        return trimmed;
    }

    private static OrganisationAdminDto toAdmin(OrganisationSettings settings) {
        return new OrganisationAdminDto(
                settings.getSlug(),
                settings.getName(),
                settings.getLogoUrl(),
                settings.getFaviconUrl(),
                settings.getContactEmail(),
                settings.getPaymentMode() == null ? PaymentMode.CENTRAL : settings.getPaymentMode(),
                settings.getFinancialYearEnd() == null ? FinancialYearEnd.DEFAULT : settings.getFinancialYearEnd(),
                settings.getVersion());
    }

    private static LocationDto toDto(OrganisationLocation location) {
        return new LocationDto(
                location.getId(),
                location.getName(),
                location.getAddress(),
                location.getCoordinates(),
                location.getTimeZone(),
                location.getCurrency(),
                location.getState(),
                location.getClosedAt(),
                location.getVersion());
    }

    private static OptimisticLockingFailureException changed(String message) {
        return new OptimisticLockingFailureException(message);
    }

    private static RuntimeException nameTaken(DuplicateKeyException duplicate) {
        RuntimeException conflict =
                ApiProblems.conflict(ProblemTypes.CONFLICT, "Another location already uses this name.");
        conflict.addSuppressed(duplicate);
        return conflict;
    }
}

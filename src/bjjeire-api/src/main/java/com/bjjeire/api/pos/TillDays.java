package com.bjjeire.api.pos;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.billing.BillingService;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.pos.PosDtos.CloseTillDayCommand;
import com.bjjeire.api.pos.PosDtos.TillDayDto;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/**
 * Till days (#9253). One per location and calendar day ({@code ux_till_day_location_day}), opened by the first sale.
 * Closing reads the day's sales and their payments and refunds from the ledger, and fixes the figures.
 */
@Component
class TillDays {
    private final MongoTemplate mongoTemplate;
    private final BillingService billing;
    private final LocationGuard locationGuard;
    private final AuditRecorder auditRecorder;
    private final Clock clock;

    TillDays(
            MongoTemplate mongoTemplate,
            BillingService billing,
            LocationGuard locationGuard,
            AuditRecorder auditRecorder,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.billing = billing;
        this.locationGuard = locationGuard;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
    }

    /** @return the location's calendar day now */
    LocalDate today(String locationId) {
        return clock.instant().atZone(locationGuard.zoneOf(locationId)).toLocalDate();
    }

    /**
     * @return today's open till day at the location, opened now when this is the first sale
     * @throws org.springframework.web.server.ResponseStatusException 409 {@code till-closed} once it was closed
     */
    TillDay openToday(String locationId) {
        LocalDate day = today(locationId);
        Instant now = clock.instant();
        TillDay current;
        try {
            // Each sale moves the version, so a close read before a sale started is refused: it would miss that sale.
            // A closed day does not match, so the upsert's insert hits the unique index instead.
            current = mongoTemplate.findAndModify(
                    Query.query(Criteria.where("locationId")
                            .is(locationId)
                            .and("day")
                            .is(day)
                            .and("state")
                            .is(TillDay.OPEN)),
                    new Update()
                            .setOnInsert("_id", new ObjectId().toHexString())
                            .setOnInsert("openedAt", now)
                            .setOnInsert(
                                    "openedBy",
                                    StaffAccess.current()
                                            .map(StaffAccess::staffLoginId)
                                            .orElse(null))
                            .setOnInsert("openingFloat", 0)
                            .inc("version", 1),
                    FindAndModifyOptions.options().upsert(true).returnNew(true),
                    TillDay.class);
        } catch (DuplicateKeyException openedAtTheSameMoment) {
            current = mongoTemplate.findOne(
                    Query.query(Criteria.where("locationId")
                            .is(locationId)
                            .and("day")
                            .is(day)),
                    TillDay.class);
        }
        if (current == null || !TillDay.OPEN.equals(current.getState())) {
            throw ApiProblems.conflict(
                    ProblemTypes.TILL_CLOSED, "The till is closed for today. Sales start again tomorrow.");
        }
        return current;
    }

    /**
     * Moves the version again once a sale is stored, while the day is still open.
     *
     * @return false when the till closed between opening the day and storing the sale
     */
    boolean confirmSale(String tillDayId) {
        return mongoTemplate
                        .updateFirst(
                                Query.query(Criteria.where("_id")
                                        .is(tillDayId)
                                        .and("state")
                                        .is(TillDay.OPEN)),
                                new Update().inc("version", 1),
                                TillDay.class)
                        .getModifiedCount()
                == 1;
    }

    /** @return the till day, or one not opened yet with nothing in it */
    TillDayDto read(String locationId, LocalDate day, String currency) {
        TillDay stored = mongoTemplate.findOne(
                Query.query(
                        Criteria.where("locationId").is(locationId).and("day").is(day)),
                TillDay.class);
        if (stored == null) {
            return new TillDayDto(
                    null, locationId, day, TillDay.OPEN, currency, 0, 0, 0, 0, 0, 0, 0, 0, null, null, null, null, 0L);
        }
        return toDto(stored, currency);
    }

    TillDayDto close(String id, CloseTillDayCommand command, String currency) {
        TillDay day = mongoTemplate.findById(id, TillDay.class);
        if (day == null) {
            throw ApiProblems.notFound();
        }
        locationGuard.requireReach(day.getLocationId());
        if (!TillDay.OPEN.equals(day.getState())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "This till day is already closed.");
        }
        Versions.requireMatch(command.version(), day.getVersion());
        List<Sale> sales = salesOf(id);
        long pending = sales.stream().filter(TillDays::pending).count();
        if (pending > 0) {
            throw ApiProblems.conflict(
                    ProblemTypes.CONFLICT,
                    (pending == 1 ? "1 sale is" : pending + " sales are")
                            + " still open or waiting on the reader. Finish or cancel them before closing the till.");
        }
        BillingService.DeskFigures figures = figures(sales);
        int expected = TillMaths.expectedCash(command.openingFloat(), figures.cashTotal(), figures.cashRefunds());
        TillDay closed = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(id)
                        .and("state")
                        .is(TillDay.OPEN)
                        .and("version")
                        .is(day.getVersion())),
                new Update()
                        .set("state", TillDay.CLOSED)
                        .set("closedAt", clock.instant())
                        .set(
                                "closedBy",
                                StaffAccess.current()
                                        .map(StaffAccess::staffLoginId)
                                        .orElse(null))
                        .set("openingFloat", command.openingFloat())
                        .set("cardTotal", figures.cardTotal())
                        .set("cashTotal", figures.cashTotal())
                        .set("refunds", figures.refunds())
                        .set("cashRefunds", figures.cashRefunds())
                        .set("expectedCash", expected)
                        .set("cashCounted", command.cashCounted())
                        .set("difference", TillMaths.difference(command.cashCounted(), expected))
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                TillDay.class);
        if (closed == null) {
            // A sale started or another close came between the read and the write.
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "The till changed. Read it again and retry.");
        }
        auditRecorder.record(AuditAction.Update, TillDay.ENTITY_NAME, id, 1);
        return toDto(closed, currency);
    }

    private TillDayDto toDto(TillDay day, String currency) {
        List<Sale> sales = salesOf(day.getId());
        int completed = (int) sales.stream()
                .filter(sale -> Sale.COMPLETED.equals(sale.getState()))
                .count();
        int pending = (int) sales.stream().filter(TillDays::pending).count();
        if (TillDay.CLOSED.equals(day.getState())) {
            return new TillDayDto(
                    day.getId(),
                    day.getLocationId(),
                    day.getDay(),
                    day.getState(),
                    currency,
                    completed,
                    pending,
                    day.getCardTotal(),
                    day.getCashTotal(),
                    day.getRefunds(),
                    day.getCashRefunds(),
                    day.getOpeningFloat(),
                    day.getExpectedCash(),
                    day.getCashCounted(),
                    day.getDifference(),
                    day.getOpenedAt(),
                    day.getClosedAt(),
                    day.getVersion());
        }
        BillingService.DeskFigures figures = figures(sales);
        return new TillDayDto(
                day.getId(),
                day.getLocationId(),
                day.getDay(),
                day.getState(),
                currency,
                completed,
                pending,
                figures.cardTotal(),
                figures.cashTotal(),
                figures.refunds(),
                figures.cashRefunds(),
                day.getOpeningFloat(),
                TillMaths.expectedCash(day.getOpeningFloat(), figures.cashTotal(), figures.cashRefunds()),
                null,
                null,
                day.getOpenedAt(),
                null,
                day.getVersion());
    }

    private BillingService.DeskFigures figures(List<Sale> sales) {
        return billing.deskFigures(sales.stream().map(Sale::getInvoiceId).toList());
    }

    private List<Sale> salesOf(String tillDayId) {
        return mongoTemplate.find(Query.query(Criteria.where("tillDayId").is(tillDayId)), Sale.class);
    }

    private static boolean pending(Sale sale) {
        return Sale.OPEN.equals(sale.getState()) || Sale.AWAITING_READER.equals(sale.getState());
    }
}

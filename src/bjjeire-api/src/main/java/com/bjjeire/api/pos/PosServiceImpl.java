package com.bjjeire.api.pos;

import com.bjjeire.api.audit.AuditAction;
import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.billing.BillingService;
import com.bjjeire.api.billing.InvoiceLine;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.billing.PaymentProcessor;
import com.bjjeire.api.common.StaffAccess;
import com.bjjeire.api.common.Versions;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.membership.PlanPrice;
import com.bjjeire.api.organisation.LocationGuard;
import com.bjjeire.api.organisation.LocationGuard.HostingLocation;
import com.bjjeire.api.pos.PosDtos.CardPaymentCommand;
import com.bjjeire.api.pos.PosDtos.CloseTillDayCommand;
import com.bjjeire.api.pos.PosDtos.PairReaderCommand;
import com.bjjeire.api.pos.PosDtos.PosCatalogueDto;
import com.bjjeire.api.pos.PosDtos.PosItemDto;
import com.bjjeire.api.pos.PosDtos.PosPlanDto;
import com.bjjeire.api.pos.PosDtos.PosProductDto;
import com.bjjeire.api.pos.PosDtos.PosReaderDto;
import com.bjjeire.api.pos.PosDtos.PosSizeDto;
import com.bjjeire.api.pos.PosDtos.ReceiptCommand;
import com.bjjeire.api.pos.PosDtos.SaleDto;
import com.bjjeire.api.pos.PosDtos.SaleLineCommand;
import com.bjjeire.api.pos.PosDtos.SaleLineDto;
import com.bjjeire.api.pos.PosDtos.SavePosItemCommand;
import com.bjjeire.api.pos.PosDtos.StartSaleCommand;
import com.bjjeire.api.pos.PosDtos.TillDayDto;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.ProductRules;
import com.bjjeire.api.product.ProductStatus;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.product.StockLedger;
import com.bjjeire.api.product.StockLedger.StockLine;
import com.bjjeire.api.web.ApiProblems;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureGuard;
import com.bjjeire.api.web.ProblemTypes;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.bson.types.ObjectId;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Point of sale's use cases (spec 010 slice S9). Prices and tax come from the ledger; money is taken only through
 * {@link BillingService}, never a processor (ADR-0033, {@code ProcessorBoundaryTest}).
 */
@Service
public class PosServiceImpl implements PosService {
    private static final Map<String, String> PLAN_KIND_BY_LINE = Map.of(
            SaleLine.DROP_IN, MembershipPlan.DROP_IN,
            SaleLine.CLASS_PACK, MembershipPlan.CLASS_PACK,
            SaleLine.MEMBERSHIP, MembershipPlan.FIXED_TERM);

    private final MongoTemplate mongoTemplate;
    private final BillingService billing;
    private final TillDays tillDays;
    private final StockLedger stockLedger;
    private final LocationGuard locationGuard;
    private final FeatureGuard featureGuard;
    private final AuditRecorder auditRecorder;
    private final PosMailSender mail;
    private final Clock clock;

    /** Wires the collaborators. */
    public PosServiceImpl(
            MongoTemplate mongoTemplate,
            BillingService billing,
            TillDays tillDays,
            StockLedger stockLedger,
            LocationGuard locationGuard,
            FeatureGuard featureGuard,
            AuditRecorder auditRecorder,
            PosMailSender mail,
            Clock clock) {
        this.mongoTemplate = mongoTemplate;
        this.billing = billing;
        this.tillDays = tillDays;
        this.stockLedger = stockLedger;
        this.locationGuard = locationGuard;
        this.featureGuard = featureGuard;
        this.auditRecorder = auditRecorder;
        this.mail = mail;
        this.clock = clock;
    }

    // ---- Catalogue --------------------------------------------------------------------------------------------------

    @Override
    public PosCatalogueDto catalogue(String locationId) {
        HostingLocation location = guard(locationId);
        List<PosPlanDto> plans = new ArrayList<>();
        Query planQuery = Query.query(Criteria.where("active")
                .is(true)
                .and("locationIds")
                .is(locationId)
                .and("kind")
                .in(PLAN_KIND_BY_LINE.values()));
        planQuery.with(Sort.by("name"));
        for (MembershipPlan plan : mongoTemplate.find(planQuery, MembershipPlan.class)) {
            priceAt(plan, location)
                    .ifPresent(price ->
                            plans.add(new PosPlanDto(plan.getId(), plan.getName(), lineKindOf(plan.getKind()), price)));
        }
        Query productQuery = Query.query(
                Criteria.where("locationId").is(locationId).and("status").is(ProductStatus.PUBLISHED));
        productQuery.with(Sort.by("name"));
        List<PosProductDto> products = mongoTemplate.find(productQuery, Product.class).stream()
                .filter(product -> location.currency().equals(product.getCurrency()))
                .map(product -> new PosProductDto(
                        product.getId(),
                        product.getName(),
                        product.getPriceCents(),
                        product.getSizes().stream()
                                .map(size -> new PosSizeDto(size.getId().name(), ProductRules.available(size)))
                                .toList()))
                .toList();
        List<PosItemDto> items = itemsAt(locationId, true);
        return new PosCatalogueDto(locationId, location.currency(), plans, products, items, readersAt(locationId));
    }

    // ---- Sales ------------------------------------------------------------------------------------------------------

    @Override
    public SaleDto start(StartSaleCommand command) {
        HostingLocation location = guard(command.locationId());
        Member member = command.memberId() == null ? null : requireMember(command.memberId());
        Basket basket = basket(command, location, member);
        // The merch is held from now, so an online checkout cannot sell the same units while the desk waits on a card.
        Optional<StockLine> shortOf = stockLedger.holdAll(basket.stock());
        if (shortOf.isPresent()) {
            throw outOfStock(shortOf.get());
        }
        try {
            Sale sale = open(location, member, basket);
            auditRecorder.record(AuditAction.Create, Sale.ENTITY_NAME, sale.getId(), 1);
            return toDto(sale);
        } catch (RuntimeException refused) {
            stockLedger.releaseAll(basket.stock());
            throw refused;
        }
    }

    /** What a sale holds before anything is written: its lines, the invoice's charges and the merch to hold. */
    private record Basket(List<SaleLine> lines, List<BillingService.DeskLine> charges, List<StockLine> stock) {}

    private Basket basket(StartSaleCommand command, HostingLocation location, Member member) {
        List<SaleLine> lines = new ArrayList<>();
        List<BillingService.DeskLine> charges = new ArrayList<>();
        List<StockLine> stock = new ArrayList<>();
        for (SaleLineCommand line : command.lines()) {
            Priced priced = price(line, location, member);
            if (SaleLine.PRODUCT.equals(line.kind())) {
                stock.add(new StockLine(line.refId(), SizeId.valueOf(priced.sizeId()), line.quantity()));
            }
            lines.add(priced.line());
            charges.add(priced.charge());
        }
        return new Basket(lines, charges, stock);
    }

    /** Raises the sale's invoice and stores the sale in today's till; undone when the till closed meanwhile. */
    private Sale open(HostingLocation location, Member member, Basket basket) {
        TillDay day = tillDays.openToday(location.id());
        String saleId = new ObjectId().toHexString();
        BillingService.DeskInvoice invoice = billing.raiseDesk(new BillingService.DeskCharge(
                saleId, location.id(), member == null ? null : member.getId(), location.currency(), basket.charges()));
        Sale sale = Sale.builder()
                .id(saleId)
                .locationId(location.id())
                .tillDayId(day.getId())
                .memberId(member == null ? null : member.getId())
                .lines(taxed(basket.lines(), invoice))
                .invoiceId(invoice.invoiceId())
                .state(Sale.OPEN)
                .taxTotal(invoice.taxTotal())
                .total(invoice.total())
                .currency(location.currency())
                .soldBy(staffId())
                .at(clock.instant())
                .version(0L)
                .build();
        mongoTemplate.insert(sale);
        // A close that read the till before this sale existed now fails on the version; one that won first leaves a
        // closed till, and the sale is withdrawn.
        if (!tillDays.confirmSale(day.getId())) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id").is(saleId)),
                    new Update().set("state", Sale.CANCELLED).inc("version", 1),
                    Sale.class);
            billing.voidDesk(invoice.invoiceId());
            throw ApiProblems.conflict(
                    ProblemTypes.TILL_CLOSED, "The till is closed for today. Sales start again tomorrow.");
        }
        return sale;
    }

    /** The lines with the tax the ledger worked out for each. */
    private static List<SaleLine> taxed(List<SaleLine> lines, BillingService.DeskInvoice invoice) {
        List<SaleLine> taxed = new ArrayList<>();
        for (int index = 0; index < lines.size(); index++) {
            SaleLine line = lines.get(index);
            InvoiceLine charged = invoice.lines().get(index);
            taxed.add(new SaleLine(
                    line.kind(),
                    line.refId(),
                    line.sizeId(),
                    line.description(),
                    line.quantity(),
                    line.unitPrice(),
                    line.amount(),
                    charged.taxRate(),
                    charged.taxAmount(),
                    line.membershipId()));
        }
        return taxed;
    }

    /** The merch on a sale, as held from the shelf. */
    static List<StockLine> stockOf(Sale sale) {
        return sale.getLines().stream()
                .filter(line -> SaleLine.PRODUCT.equals(line.kind()))
                .map(line -> new StockLine(line.refId(), SizeId.valueOf(line.sizeId()), line.quantity()))
                .toList();
    }

    private RuntimeException outOfStock(StockLine line) {
        Product product = mongoTemplate.findById(line.productId(), Product.class);
        return ApiProblems.conflict(
                ProblemTypes.OUT_OF_STOCK,
                "Not enough of " + (product == null ? "that product" : product.getName()) + " " + line.sizeId()
                        + " left.");
    }

    @Override
    public SaleDto get(String saleId) {
        return toDto(requireSale(saleId));
    }

    @Override
    public List<SaleDto> list(String locationId, String day) {
        guard(locationId);
        LocalDate on = day == null || day.isBlank() ? tillDays.today(locationId) : parseDay(day);
        TillDay till = mongoTemplate.findOne(
                Query.query(
                        Criteria.where("locationId").is(locationId).and("day").is(on)),
                TillDay.class);
        if (till == null) {
            return List.of();
        }
        Query query = Query.query(Criteria.where("tillDayId").is(till.getId()));
        query.with(Sort.by(Sort.Direction.DESC, "at"));
        return mongoTemplate.find(query, Sale.class).stream().map(this::toDto).toList();
    }

    @Override
    public SaleDto payCash(String saleId) {
        Sale sale = requireSale(saleId);
        String paymentId = new ObjectId().toHexString();
        Sale claimed = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(saleId).and("state").is(Sale.OPEN)),
                new Update()
                        .set("state", Sale.COMPLETED)
                        .set("method", Payment.CASH)
                        .set("paymentId", paymentId)
                        .set("completedAt", clock.instant())
                        .unset("failureCode")
                        .unset("readerId")
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Sale.class);
        if (claimed == null) {
            throw notOpen(sale);
        }
        try {
            billing.payDeskCash(sale.getInvoiceId(), paymentId);
        } catch (RuntimeException refused) {
            mongoTemplate.updateFirst(
                    Query.query(
                            Criteria.where("_id").is(saleId).and("paymentId").is(paymentId)),
                    new Update()
                            .set("state", Sale.OPEN)
                            .unset("method")
                            .unset("completedAt")
                            .inc("version", 1),
                    Sale.class);
            throw refused;
        }
        // The memberships and the merch follow from the payment's event, as for a card: one path, retried until done.
        auditRecorder.record(AuditAction.Update, Sale.ENTITY_NAME, saleId, 1);
        return toDto(claimed);
    }

    @Override
    public SaleDto payCard(String saleId, CardPaymentCommand command) {
        Sale sale = requireSale(saleId);
        PosReader reader = mongoTemplate.findById(command.readerId(), PosReader.class);
        if (reader == null || !sale.getLocationId().equals(reader.getLocationId())) {
            throw ApiProblems.validation("ReaderId", "Choose a reader paired to this location.", "READER_UNKNOWN");
        }
        String paymentId = new ObjectId().toHexString();
        Sale claimed = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(saleId).and("state").is(Sale.OPEN)),
                new Update()
                        .set("state", Sale.AWAITING_READER)
                        .set("paymentId", paymentId)
                        .set("readerId", reader.getId())
                        .unset("failureCode")
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Sale.class);
        if (claimed == null) {
            throw notOpen(sale);
        }
        try {
            billing.startDeskCard(sale.getInvoiceId(), paymentId, reader.getProcessorRef());
        } catch (RuntimeException refused) {
            mongoTemplate.updateFirst(
                    Query.query(Criteria.where("_id")
                            .is(saleId)
                            .and("paymentId")
                            .is(paymentId)
                            .and("state")
                            .is(Sale.AWAITING_READER)),
                    new Update().set("state", Sale.OPEN).inc("version", 1),
                    Sale.class);
            throw refused;
        }
        auditRecorder.record(AuditAction.Update, Sale.ENTITY_NAME, saleId, 1);
        return toDto(claimed);
    }

    @Override
    public SaleDto cancel(String saleId) {
        Sale sale = requireSale(saleId);
        if (Sale.AWAITING_READER.equals(sale.getState())) {
            PosReader reader = mongoTemplate.findById(sale.getReaderId(), PosReader.class);
            String readerRef = reader == null ? null : reader.getProcessorRef();
            if (!billing.cancelDeskCard(sale.getPaymentId(), readerRef)) {
                throw ApiProblems.conflict(
                        ProblemTypes.CONFLICT, "The card was already taken. The sale completes in a moment.");
            }
        } else if (!Sale.OPEN.equals(sale.getState())) {
            throw notOpen(sale);
        }
        // Voided first: an invoice already paid means the money was taken, and the sale is not cancelled.
        if (!billing.voidDesk(sale.getInvoiceId())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "The sale is already paid. Read it again.");
        }
        Sale cancelled = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id")
                        .is(saleId)
                        .and("state")
                        .in(Sale.OPEN, Sale.AWAITING_READER)
                        .and("version")
                        .is(sale.getVersion())),
                new Update().set("state", Sale.CANCELLED).inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                Sale.class);
        if (cancelled == null) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "The sale changed. Read it again and retry.");
        }
        stockLedger.releaseAll(stockOf(sale));
        auditRecorder.record(AuditAction.Update, Sale.ENTITY_NAME, saleId, 1);
        return toDto(cancelled);
    }

    @Override
    public SaleDto sendReceipt(String saleId, ReceiptCommand command) {
        Sale sale = requireSale(saleId);
        if (!Sale.COMPLETED.equals(sale.getState())) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "A receipt is sent once the sale is paid.");
        }
        String to =
                command != null && command.email() != null && !command.email().isBlank()
                        ? command.email().trim()
                        : memberEmail(sale.getMemberId());
        if (to == null) {
            throw ApiProblems.validation("Email", "Enter an email address to send the receipt to.", "EMAIL_REQUIRED");
        }
        mail.send(PosMail.receipt(to, sale, locationGuard.zoneOf(sale.getLocationId())));
        Sale sent = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(saleId)),
                new Update().set("receiptSentAt", clock.instant()),
                FindAndModifyOptions.options().returnNew(true),
                Sale.class);
        return toDto(sent);
    }

    // ---- Items and readers ------------------------------------------------------------------------------------------

    @Override
    public List<PosItemDto> items(String locationId) {
        guard(locationId);
        return itemsAt(locationId, false);
    }

    @Override
    public PosItemDto createItem(SavePosItemCommand command) {
        guard(command.locationId());
        PosItem item = PosItem.builder()
                .id(new ObjectId().toHexString())
                .locationId(command.locationId())
                .name(command.name().trim())
                .price(command.price())
                .taxRate(command.taxRate())
                .active(command.active())
                .version(0L)
                .build();
        mongoTemplate.insert(item);
        auditRecorder.record(AuditAction.Create, PosItem.ENTITY_NAME, item.getId(), 1);
        return toDto(item);
    }

    @Override
    public PosItemDto updateItem(String id, SavePosItemCommand command) {
        PosItem item = mongoTemplate.findById(id, PosItem.class);
        if (item == null) {
            throw ApiProblems.notFound();
        }
        guard(item.getLocationId());
        if (!item.getLocationId().equals(command.locationId())) {
            throw ApiProblems.validation("LocationId", "An item stays at its location.", "LOCATION_FIXED");
        }
        Versions.requireMatch(command.version(), item.getVersion());
        PosItem saved = mongoTemplate.findAndModify(
                Query.query(Criteria.where("_id").is(id).and("version").is(item.getVersion())),
                new Update()
                        .set("name", command.name().trim())
                        .set("price", command.price())
                        .set("taxRate", command.taxRate())
                        .set("active", command.active())
                        .inc("version", 1),
                FindAndModifyOptions.options().returnNew(true),
                PosItem.class);
        if (saved == null) {
            throw ApiProblems.conflict(ProblemTypes.CONFLICT, "The item changed. Read it again and retry.");
        }
        auditRecorder.record(AuditAction.Update, PosItem.ENTITY_NAME, id, 1);
        return toDto(saved);
    }

    @Override
    public List<PosReaderDto> readers(String locationId) {
        guard(locationId);
        return readersAt(locationId);
    }

    @Override
    public PosReaderDto pairReader(PairReaderCommand command) {
        guard(command.locationId());
        String ref = command.processorRef().trim();
        PaymentProcessor.ReaderInfo info = billing.readReader(command.locationId(), ref);
        PosReader reader = PosReader.builder()
                .id(new ObjectId().toHexString())
                .locationId(command.locationId())
                .label(command.label().trim())
                .processorRef(ref)
                .deviceType(info.deviceType())
                .pairedAt(clock.instant())
                .pairedBy(staffId())
                .build();
        try {
            mongoTemplate.insert(reader);
        } catch (DuplicateKeyException pairedBefore) {
            throw ApiProblems.validation(
                    "ProcessorRef", "That reader is already paired to a location.", "READER_PAIRED");
        }
        auditRecorder.record(AuditAction.Create, PosReader.ENTITY_NAME, reader.getId(), 1);
        return toDto(reader);
    }

    @Override
    public void unpairReader(String id) {
        PosReader reader = mongoTemplate.findById(id, PosReader.class);
        if (reader == null) {
            throw ApiProblems.notFound();
        }
        guard(reader.getLocationId());
        mongoTemplate.remove(Query.query(Criteria.where("_id").is(id)), PosReader.class);
        auditRecorder.record(AuditAction.Delete, PosReader.ENTITY_NAME, id, 1);
    }

    // ---- Till -------------------------------------------------------------------------------------------------------

    @Override
    public TillDayDto tillDay(String locationId, String day) {
        HostingLocation location = guard(locationId);
        LocalDate on = day == null || day.isBlank() ? tillDays.today(locationId) : parseDay(day);
        return tillDays.read(locationId, on, location.currency());
    }

    @Override
    public TillDayDto closeTillDay(String id, CloseTillDayCommand command) {
        TillDay day = mongoTemplate.findById(id, TillDay.class);
        if (day == null) {
            throw ApiProblems.notFound();
        }
        HostingLocation location = guard(day.getLocationId());
        return tillDays.close(id, command, location.currency());
    }

    // ---- Helpers ----------------------------------------------------------------------------------------------------

    private HostingLocation guard(String locationId) {
        HostingLocation location = locationGuard.requireUsable(locationId, locationId);
        featureGuard.require(FeatureFlag.POINT_OF_SALE, location.id());
        locationGuard.requireReach(location.id());
        return location;
    }

    private Sale requireSale(String saleId) {
        Sale sale = mongoTemplate.findById(saleId, Sale.class);
        if (sale == null) {
            throw ApiProblems.notFound();
        }
        guard(sale.getLocationId());
        return sale;
    }

    private Member requireMember(String memberId) {
        Member member = mongoTemplate.findById(memberId, Member.class);
        if (member == null || Member.DELETED.equals(member.getState())) {
            throw ApiProblems.validation("MemberId", "Choose a member who is on the books.", "MEMBER_UNKNOWN");
        }
        // As for the member's billing: staff sell only to members of their own locations.
        locationGuard.requireReach(member.getHomeLocationId());
        return member;
    }

    /** A priced line, the charge it puts on the invoice, and for a product the size asked for. */
    private record Priced(SaleLine line, BillingService.DeskLine charge, String sizeId) {}

    private Priced price(SaleLineCommand command, HostingLocation location, Member member) {
        String kind = command.kind();
        if (PLAN_KIND_BY_LINE.containsKey(kind)) {
            return pricePlan(command, location, member);
        }
        if (SaleLine.PRODUCT.equals(kind)) {
            return priceProduct(command, location);
        }
        if (SaleLine.OTHER.equals(kind)) {
            PosItem item = mongoTemplate.findById(command.refId(), PosItem.class);
            if (item == null || !item.isActive() || !location.id().equals(item.getLocationId())) {
                throw unknownLine();
            }
            int amount = item.getPrice() * command.quantity();
            return new Priced(
                    new SaleLine(
                            kind,
                            item.getId(),
                            null,
                            item.getName(),
                            command.quantity(),
                            item.getPrice(),
                            amount,
                            item.getTaxRate(),
                            0,
                            null),
                    new BillingService.DeskLine(
                            describe(command.quantity(), item.getName()), amount, InvoiceLine.SALE, item.getTaxRate()),
                    null);
        }
        throw ApiProblems.validation(
                "Lines", "Sell a drop-in, class pack, membership, product or item.", "SALE_KIND_INVALID");
    }

    private Priced pricePlan(SaleLineCommand command, HostingLocation location, Member member) {
        if (member == null) {
            throw ApiProblems.validation(
                    "MemberId", "Choose the member a drop-in, class pack or membership is for.", "MEMBER_REQUIRED");
        }
        if (command.quantity() != 1) {
            throw ApiProblems.validation("Lines", "Sell one plan per line.", "PLAN_QUANTITY");
        }
        MembershipPlan plan = mongoTemplate.findById(command.refId(), MembershipPlan.class);
        if (plan == null
                || !plan.isActive()
                || !PLAN_KIND_BY_LINE.get(command.kind()).equals(plan.getKind())
                || plan.getLocationIds() == null
                || !plan.getLocationIds().contains(location.id())) {
            throw unknownLine();
        }
        int price = priceAt(plan, location).orElseThrow(PosServiceImpl::unknownLine);
        return new Priced(
                new SaleLine(
                        command.kind(),
                        plan.getId(),
                        null,
                        plan.getName(),
                        1,
                        price,
                        price,
                        0,
                        0,
                        new ObjectId().toHexString()),
                new BillingService.DeskLine(plan.getName(), price, InvoiceLine.MEMBERSHIP, null),
                null);
    }

    private Priced priceProduct(SaleLineCommand command, HostingLocation location) {
        SizeId size;
        try {
            size = command.sizeId() == null ? null : SizeId.valueOf(command.sizeId());
        } catch (IllegalArgumentException unknown) {
            size = null;
        }
        Product product = mongoTemplate.findById(command.refId(), Product.class);
        if (size == null
                || product == null
                || product.getStatus() != ProductStatus.PUBLISHED
                || !location.id().equals(product.getLocationId())
                || !location.currency().equals(product.getCurrency())) {
            throw unknownLine();
        }
        String description = product.getName() + " " + size.name();
        int amount = product.getPriceCents() * command.quantity();
        return new Priced(
                new SaleLine(
                        SaleLine.PRODUCT,
                        product.getId(),
                        size.name(),
                        description,
                        command.quantity(),
                        product.getPriceCents(),
                        amount,
                        0,
                        0,
                        null),
                new BillingService.DeskLine(describe(command.quantity(), description), amount, InvoiceLine.SALE, null),
                size.name());
    }

    private static Optional<Integer> priceAt(MembershipPlan plan, HostingLocation location) {
        if (plan.getPrices() == null) {
            return Optional.empty();
        }
        for (PlanPrice price : plan.getPrices()) {
            if (location.id().equals(price.locationId()) && location.currency().equals(price.currency())) {
                return Optional.of(price.amount());
            }
        }
        return Optional.empty();
    }

    private static String lineKindOf(String planKind) {
        for (Map.Entry<String, String> entry : PLAN_KIND_BY_LINE.entrySet()) {
            if (entry.getValue().equals(planKind)) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static String describe(int quantity, String name) {
        return quantity == 1 ? name : quantity + " × " + name;
    }

    private List<PosItemDto> itemsAt(String locationId, boolean activeOnly) {
        Criteria criteria = Criteria.where("locationId").is(locationId);
        if (activeOnly) {
            criteria = criteria.and("active").is(true);
        }
        return mongoTemplate.find(Query.query(criteria).with(Sort.by("name")), PosItem.class).stream()
                .map(PosServiceImpl::toDto)
                .toList();
    }

    private List<PosReaderDto> readersAt(String locationId) {
        return mongoTemplate
                .find(Query.query(Criteria.where("locationId").is(locationId)).with(Sort.by("label")), PosReader.class)
                .stream()
                .map(PosServiceImpl::toDto)
                .toList();
    }

    /** The member's payer's email, or the member's own; null for a walk-in. */
    private String memberEmail(String memberId) {
        if (memberId == null) {
            return null;
        }
        Member member = mongoTemplate.findById(memberId, Member.class);
        if (member == null) {
            return null;
        }
        if (member.getPayerId() != null) {
            Payer payer = mongoTemplate.findById(member.getPayerId(), Payer.class);
            if (payer != null && payer.getEmail() != null) {
                return payer.getEmail();
            }
        }
        return member.getEmail();
    }

    private static LocalDate parseDay(String day) {
        try {
            return LocalDate.parse(day);
        } catch (DateTimeParseException unreadable) {
            throw ApiProblems.validation("Day", "Use a date such as 2026-05-31.", "DATE_INVALID");
        }
    }

    private static String staffId() {
        return StaffAccess.current().map(StaffAccess::staffLoginId).orElse(null);
    }

    private static RuntimeException unknownLine() {
        return ApiProblems.validation(
                "Lines", "One of the lines is not sold at this location, or is not on sale.", "SALE_LINE_UNKNOWN");
    }

    private static RuntimeException notOpen(Sale sale) {
        String detail = switch (sale.getState()) {
            case Sale.AWAITING_READER -> "The sale is waiting on the card reader.";
            case Sale.COMPLETED -> "The sale is already paid.";
            default -> "The sale is cancelled.";
        };
        return ApiProblems.conflict(ProblemTypes.CONFLICT, detail);
    }

    private SaleDto toDto(Sale sale) {
        String memberName = null;
        if (sale.getMemberId() != null) {
            Member member = mongoTemplate.findById(sale.getMemberId(), Member.class);
            memberName = member == null ? null : member.getName();
        }
        return new SaleDto(
                sale.getId(),
                sale.getLocationId(),
                sale.getTillDayId(),
                sale.getMemberId(),
                memberName,
                sale.getLines().stream()
                        .map(line -> new SaleLineDto(
                                line.kind(),
                                line.refId(),
                                line.sizeId(),
                                line.description(),
                                line.quantity(),
                                line.unitPrice(),
                                line.amount(),
                                line.taxRate(),
                                line.taxAmount(),
                                line.membershipId()))
                        .toList(),
                sale.getTaxTotal(),
                sale.getTotal(),
                sale.getCurrency(),
                sale.getState(),
                sale.getMethod(),
                sale.getPaymentId(),
                sale.getReaderId(),
                sale.getInvoiceId(),
                sale.getFailureCode(),
                sale.getAt(),
                sale.getCompletedAt(),
                sale.getReceiptSentAt(),
                sale.getVersion());
    }

    static PosItemDto toDto(PosItem item) {
        return new PosItemDto(
                item.getId(),
                item.getLocationId(),
                item.getName(),
                item.getPrice(),
                item.getTaxRate(),
                item.isActive(),
                item.getVersion());
    }

    static PosReaderDto toDto(PosReader reader) {
        return new PosReaderDto(
                reader.getId(),
                reader.getLocationId(),
                reader.getLabel(),
                reader.getProcessorRef(),
                reader.getDeviceType());
    }
}

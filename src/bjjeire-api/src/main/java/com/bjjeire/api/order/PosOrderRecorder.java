package com.bjjeire.api.order;

import com.bjjeire.api.common.ApiCache;
import com.bjjeire.api.pos.Sale;
import com.bjjeire.api.pos.SaleLine;
import com.bjjeire.api.pos.StockSold;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.product.StockLedger;
import com.bjjeire.api.product.StockLedger.StockLine;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Merch sold at the front desk (spec 010 slice S9, #9251, FR-052). The sale becomes a {@link OrderChannel#POS} order,
 * handed over at once, so it shows with the shop's orders; then its held units leave the shelf. The order's unique
 * {@code saleId} makes a redelivered {@link StockSold} record nothing and take no stock twice.
 *
 * <p>The sale held its units when it started, so selling commits that hold; the order and the stock change are one
 * listener transaction.
 */
@Component
class PosOrderRecorder {

    private final MongoTemplate mongoTemplate;
    private final StockLedger stockLedger;
    private final ApiCache cache;
    private final Random random = new SecureRandom();

    PosOrderRecorder(MongoTemplate mongoTemplate, StockLedger stockLedger, ApiCache cache) {
        this.mongoTemplate = mongoTemplate;
        this.stockLedger = stockLedger;
        this.cache = cache;
    }

    /** A completed desk sale sold merch. */
    @ApplicationModuleListener
    public void onStockSold(StockSold event) {
        Sale sale = mongoTemplate.findById(event.saleId(), Sale.class);
        if (sale == null || !Sale.COMPLETED.equals(sale.getState())) {
            return;
        }
        List<OrderLine> lines = new ArrayList<>();
        List<StockLine> stock = new ArrayList<>();
        for (SaleLine line : sale.getLines()) {
            if (!SaleLine.PRODUCT.equals(line.kind())) {
                continue;
            }
            SizeId size = SizeId.valueOf(line.sizeId());
            lines.add(orderLine(line, size));
            stock.add(new StockLine(line.refId(), size, line.quantity()));
        }
        if (lines.isEmpty() || !record(sale, lines)) {
            return;
        }
        // The sale held these units when it started; selling them takes them off the shelf and the hold.
        stockLedger.commitAll(stock);
        cache.removeByTag(ApiCache.MERCH_TAG);
    }

    /** The product as sold, with its name, kind and first photo copied as an online order copies them. */
    private OrderLine orderLine(SaleLine line, SizeId size) {
        Product product = mongoTemplate.findById(line.refId(), Product.class);
        String photo = product == null || product.getPhotos().isEmpty()
                ? null
                : product.getPhotos().getFirst();
        return OrderLine.builder()
                .productId(line.refId())
                .productName(product == null ? line.description() : product.getName())
                .kind(product == null ? null : product.getKind())
                .sizeId(size)
                .quantity(line.quantity())
                .unitPriceCents(line.unitPrice())
                .photo(photo)
                .build();
    }

    /** @return true when this call recorded the order; false when the sale already has one */
    private boolean record(Sale sale, List<OrderLine> lines) {
        Instant paidAt = sale.getCompletedAt() == null ? sale.getAt() : sale.getCompletedAt();
        int items = lines.stream().mapToInt(OrderLine::lineCents).sum();
        if (mongoTemplate.exists(Query.query(Criteria.where("saleId").is(sale.getId())), MerchOrder.class)) {
            return false;
        }
        MerchOrder order = MerchOrder.builder()
                .id(new ObjectId().toHexString())
                .number(OrderRules.number(paidAt, random))
                .status(OrderStatus.DISPATCHED)
                .channel(OrderChannel.POS)
                .saleId(sale.getId())
                .lines(lines)
                .itemsCents(items)
                .deliveryCents(0)
                .totalCents(items)
                .currency(sale.getCurrency())
                .locationId(sale.getLocationId())
                .payment(OrderPayment.builder()
                        .status(OrderPaymentStatus.PAID)
                        .paidAt(paidAt)
                        .build())
                .dispatch(OrderDispatch.builder()
                        .dispatchedAt(paidAt)
                        .by(sale.getSoldBy())
                        .build())
                .createdOnUtc(paidAt)
                .retainUntil(paidAt.atZone(ZoneOffset.UTC)
                        .plusYears(OrderRules.PAID_RETENTION_YEARS)
                        .toInstant())
                .build();
        // A duplicate key aborts the listener's transaction, so it is not retried here (ADR-0017): the registry runs
        // the listener again, and the check above finds the order or a new number is drawn.
        mongoTemplate.insert(order);
        return true;
    }
}

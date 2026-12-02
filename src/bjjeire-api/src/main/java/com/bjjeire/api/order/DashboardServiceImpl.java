package com.bjjeire.api.order;

import com.bjjeire.api.order.SalesDashboard.Range;
import com.bjjeire.api.product.ProductService;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

/**
 * Reads the period's orders and every product for {@link SalesDashboard}: one query on {@code payment.paidAt}, one on
 * {@code refundedAt} (both indexed), and the products through {@link ProductService}. Not cached: it must match the
 * orders list as it stands (research R10).
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {
    private final MongoTemplate mongoTemplate;
    private final ProductService productService;
    private final Clock clock;

    @Override
    public DashboardDto dashboard(DashboardPeriod period, LocalDate from, LocalDate to) {
        Range range = SalesDashboard.range(period, from, to, LocalDate.now(clock.withZone(OrderRules.IRELAND)));
        return SalesDashboard.calculate(
                period,
                range,
                mongoTemplate.find(between("payment.paidAt", range), MerchOrder.class),
                mongoTemplate.find(between("refundedAt", range), MerchOrder.class),
                productService.getAllOffers());
    }

    private static Query between(String field, Range range) {
        return Query.query(Criteria.where(field).gte(range.start()).lt(range.end()));
    }
}

package com.bjjeire.api.order;

import com.bjjeire.api.account.AccountDataContributor;
import com.bjjeire.api.account.AccountDataExportDto;
import com.bjjeire.api.account.AccountDataSections;
import com.bjjeire.api.account.AccountOrderOwner;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * The account's linked orders for its data export (accounts #7028), by the one {@link LinkedOrders} rule. Leaves out
 * what is not the holder's (#7029): the Stripe ids and page, the client address, and the organiser's name on a dispatch
 * or refund and the refund's failure note.
 */
@Component
@RequiredArgsConstructor
class OrderDataContributor implements AccountDataContributor {
    private final MongoTemplate mongoTemplate;

    @Override
    public void contribute(AccountOrderOwner owner, AccountDataSections sections) {
        Query query = Query.query(LinkedOrders.linkedTo(owner)).with(Sort.by(Sort.Direction.DESC, "createdAt"));
        sections.addOrders(mongoTemplate.find(query, MerchOrder.class).stream()
                .map(OrderDataContributor::toExport)
                .toList());
    }

    private static AccountDataExportDto.ExportedOrderDto toExport(MerchOrder order) {
        OrderPayment payment = order.getPayment();
        OrderDispatch dispatch = order.getDispatch();
        OrderRefund refund = order.getRefund();
        DeliveryAddress address = order.getAddress();
        List<OrderLine> lines = order.getLines() == null ? List.of() : order.getLines();
        return new AccountDataExportDto.ExportedOrderDto(
                order.getId(),
                order.getNumber(),
                order.getStatus() == null ? null : order.getStatus().name(),
                order.getCreatedOnUtc(),
                lines.stream()
                        .map(line -> new AccountDataExportDto.ExportedOrderLineDto(
                                line.getProductName(),
                                line.getKind() == null ? null : line.getKind().name(),
                                line.getSizeId() == null
                                        ? null
                                        : line.getSizeId().name(),
                                line.getQuantity(),
                                line.getUnitPriceCents()))
                        .toList(),
                order.getItemsCents(),
                order.getDeliveryCents(),
                order.getTotalCents(),
                order.getCurrency(),
                order.getEmail(),
                address == null
                        ? null
                        : new AccountDataExportDto.ExportedAddressDto(
                                address.getName(),
                                address.getLine1(),
                                address.getLine2(),
                                address.getTown(),
                                address.getCounty(),
                                address.getPostcode(),
                                address.getCountry(),
                                address.getPhone()),
                payment == null ? null : payment.getPaidAt(),
                order.getExpiredAt(),
                dispatch == null
                        ? null
                        : new AccountDataExportDto.ExportedDispatchDto(
                                dispatch.getDispatchedAt(), dispatch.getTrackingReference()),
                refund == null
                        ? null
                        : new AccountDataExportDto.ExportedRefundDto(
                                refund.getAmountCents(),
                                refund.getStatus() == null
                                        ? null
                                        : refund.getStatus().name(),
                                refund.getRequestedAt(),
                                refund.getCompletedAt()),
                order.getRefundedAt());
    }
}

package com.bjjeire.api.order;

import com.bjjeire.api.account.AccountLinkedOrders;
import com.bjjeire.api.account.AccountOrderOwner;
import com.bjjeire.api.account.AdminAccountDto;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

/**
 * An account's linked orders for the organiser's account view (accounts #7030), by the one {@link LinkedOrders} rule.
 */
@Component
@RequiredArgsConstructor
class OrderAccountLinks implements AccountLinkedOrders {
    private final MongoTemplate mongoTemplate;

    @Override
    public List<AdminAccountDto.AdminAccountOrderDto> linkedTo(AccountOrderOwner owner) {
        Query query = Query.query(LinkedOrders.linkedTo(owner)).with(Sort.by(Sort.Direction.DESC, "createdAt"));
        query.fields().include("_id", "number", "createdAt", "status", "totalCents", "currency");
        return mongoTemplate.find(query, MerchOrder.class).stream()
                .map(order -> new AdminAccountDto.AdminAccountOrderDto(
                        order.getId(),
                        order.getNumber(),
                        order.getCreatedOnUtc(),
                        order.getStatus() == null ? null : order.getStatus().name(),
                        order.getTotalCents(),
                        order.getCurrency()))
                .toList();
    }
}

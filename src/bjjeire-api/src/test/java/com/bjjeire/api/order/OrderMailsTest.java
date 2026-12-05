package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.product.ProductKind;
import com.bjjeire.api.product.SizeId;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A confirmed order is written in the currency it was charged in (#9113). */
class OrderMailsTest {
    @Test
    void shouldConfirmADollarOrderInDollars() {
        MerchOrder order = MerchOrder.builder()
                .number("BJE-1")
                .email("kept@example.test")
                .currency("USD")
                .deliveryCents(650)
                .totalCents(5150)
                .lines(List.of(OrderLine.builder()
                        .productName("Harp")
                        .kind(ProductKind.RASHGUARD)
                        .sizeId(SizeId.M)
                        .quantity(1)
                        .unitPriceCents(4500)
                        .build()))
                .address(DeliveryAddress.builder()
                        .name("Aoife")
                        .line1("1 Shop Street")
                        .town("Galway")
                        .county("Galway")
                        .country("IE")
                        .build())
                .build();

        String body = OrderMails.confirmed(order, null).body();

        assertThat(body).contains("USD 45.00").contains("USD 6.50").contains("USD 51.50");
        assertThat(body).doesNotContain("€");
    }
}

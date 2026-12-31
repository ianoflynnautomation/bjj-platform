package com.bjjeire.api.order;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes the organiser's order export (#6018, FR-018) as RFC 4180 CSV, one row per order. A value a spreadsheet would
 * run as a formula is prefixed with an apostrophe (OWASP CSV injection), as {@code RegistrationCsv} does.
 */
final class OrderCsv {
    static final List<String> COLUMNS = List.of(
            "number",
            "createdAt",
            "paidAt",
            "status",
            "items",
            "itemsCents",
            "deliveryCents",
            "totalCents",
            "name",
            "email",
            "phone",
            "line1",
            "line2",
            "town",
            "county",
            "postcode",
            "country",
            "paymentStatus",
            "refundStatus",
            "dispatchedAt",
            "trackingReference");

    private static final String LINE_END = "\r\n";

    /** A sale at the front desk has no delivery address: its columns stay blank. */
    private static final DeliveryAddressDto NO_ADDRESS =
            new DeliveryAddressDto(null, null, null, null, null, null, null, null);

    private OrderCsv() {}

    static String write(List<AdminOrderDto> rows) {
        StringBuilder csv = new StringBuilder(String.join(",", COLUMNS)).append(LINE_END);
        for (AdminOrderDto row : rows) {
            DeliveryAddressDto address = row.address() == null ? NO_ADDRESS : row.address();
            csv.append(Stream.of(
                                    row.number(),
                                    row.createdAt(),
                                    row.paidAt(),
                                    row.status(),
                                    items(row.lines()),
                                    row.itemsCents(),
                                    row.deliveryCents(),
                                    row.totalCents(),
                                    address.name(),
                                    row.email(),
                                    address.phone(),
                                    address.line1(),
                                    address.line2(),
                                    address.town(),
                                    address.county(),
                                    address.postcode(),
                                    address.country(),
                                    row.paymentStatus(),
                                    row.refund() == null ? null : row.refund().status(),
                                    row.dispatch() == null
                                            ? null
                                            : row.dispatch().dispatchedAt(),
                                    row.dispatch() == null
                                            ? null
                                            : row.dispatch().trackingReference())
                            .map(OrderCsv::cell)
                            .collect(Collectors.joining(",")))
                    .append(LINE_END);
        }
        return csv.toString();
    }

    /** {@code Harp Rashguard M x2; Logo T-Shirt L x1}: one cell a person can read. */
    private static String items(List<OrderLineDto> lines) {
        return lines.stream()
                .map(line -> line.productName() + " " + line.sizeId() + " x" + line.quantity())
                .collect(Collectors.joining("; "));
    }

    static String cell(Object value) {
        if (value == null) {
            return "";
        }
        String text = Objects.toString(value);
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            text = "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }
}

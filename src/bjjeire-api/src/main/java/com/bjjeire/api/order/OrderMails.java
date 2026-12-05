package com.bjjeire.api.order;

import com.bjjeire.api.common.MailMessage;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The text of order mails. Plain text; the site is English only. Every mail links to the order in the account, which
 * opens after sign-in with the order's email (FR-015, ADR-0019); none carries a key. A released order's mails carry no
 * link: it belongs to no account (#7025).
 */
final class OrderMails {
    private OrderMails() {}

    /**
     * The order's page in the account.
     *
     * @param siteUrl the site's origin
     * @return null when the order was released by an account deletion
     */
    static String accountLink(String siteUrl, MerchOrder order) {
        return order.getReleasedAt() != null ? null : siteUrl + "/account/orders/" + order.getId();
    }

    /** The closing lines that lead back to the order, or nothing for a released order. */
    private static String viewYourOrder(String link) {
        return link == null ? "" : "\nView your order: " + link + "\nSign in with this email address to see it.\n";
    }

    /**
     * #6007: what was bought, what was paid, where it goes, and the link to the order (#7018).
     *
     * @param orderLink the order in the account, or null for a released order
     */
    static MailMessage confirmed(MerchOrder order, String orderLink) {
        String body = """
                Thank you for your order. Your payment was received and your order is confirmed.

                Order: %s

                %s
                Delivery: %s
                Paid: %s

                Delivering to:
                %s

                We will email you again when your order is on its way.
                %s""".formatted(
                        order.getNumber(),
                        lines(order),
                        money(order.getDeliveryCents(), order),
                        money(order.getTotalCents(), order),
                        address(order.getAddress()),
                        viewYourOrder(orderLink));
        return new MailMessage(order.getEmail(), "Order confirmed: " + order.getNumber(), body);
    }

    /** FR-013: the payment arrived after the hold ended and the stock was gone, so it was returned in full. */
    static MailMessage refundedSoldOut(MerchOrder order, String orderLink) {
        String body = """
                Your payment arrived after the items were released from your basket, and they have since sold out.

                Order: %s

                %s

                We have issued a full refund of %s to your original payment method. It can take 5 to 10 days to
                appear. Nothing else is needed from you.
                %s""".formatted(
                        order.getNumber(), lines(order), money(order.getTotalCents(), order), viewYourOrder(orderLink));
        return new MailMessage(order.getEmail(), "Order not confirmed, refund issued: " + order.getNumber(), body);
    }

    /** #6019: the order left, with its tracking reference when the organiser gave one. */
    static MailMessage dispatched(MerchOrder order, String orderLink) {
        String tracking = order.getDispatch() == null || order.getDispatch().getTrackingReference() == null
                ? "We did not get a tracking reference for this parcel."
                : "Tracking reference: " + order.getDispatch().getTrackingReference();
        String body = """
                Your order is on its way.

                Order: %s

                %s

                %s

                Delivering to:
                %s
                %s""".formatted(
                order.getNumber(), lines(order), tracking, address(order.getAddress()), viewYourOrder(orderLink));
        return new MailMessage(order.getEmail(), "Your order is on its way: " + order.getNumber(), body);
    }

    /** #6020: the organiser cancelled the order and the full amount went back to the original payment method. */
    static MailMessage cancelledRefunded(MerchOrder order, String orderLink) {
        String body = """
                Your order has been cancelled and refunded in full.

                Order: %s

                %s

                Refunded: %s, to your original payment method. It can take 5 to 10 days to appear.
                If you did not ask for this, reply to this email.
                %s""".formatted(
                        order.getNumber(), lines(order), money(order.getTotalCents(), order), viewYourOrder(orderLink));
        return new MailMessage(order.getEmail(), "Order cancelled and refunded: " + order.getNumber(), body);
    }

    private static String lines(MerchOrder order) {
        return order.getLines().stream()
                .map(line -> "%s, size %s × %d: %s"
                        .formatted(
                                line.getProductName(),
                                line.getSizeId(),
                                line.getQuantity(),
                                money(line.lineCents(), order)))
                .collect(Collectors.joining("\n"));
    }

    private static String address(DeliveryAddress address) {
        StringBuilder text = new StringBuilder(address.getName()).append('\n').append(address.getLine1());
        if (address.getLine2() != null && !address.getLine2().isBlank()) {
            text.append('\n').append(address.getLine2());
        }
        text.append('\n').append(address.getTown()).append(", ").append(address.getCounty());
        if (address.getPostcode() != null && !address.getPostcode().isBlank()) {
            text.append('\n').append(address.getPostcode());
        }
        text.append('\n').append("GB".equals(address.getCountry()) ? "Northern Ireland" : "Ireland");
        return text.toString();
    }

    /**
     * Euro keeps the existing `€45.00` text. Any other currency is named, so a dollar charge is not written as euros.
     */
    static String money(int cents, MerchOrder order) {
        String currency = order.getCurrency();
        if (currency == null || currency.isBlank() || "EUR".equals(currency)) {
            return String.format(Locale.ROOT, "€%d.%02d", cents / 100, cents % 100);
        }
        return String.format(Locale.ROOT, "%s %d.%02d", currency, cents / 100, cents % 100);
    }
}

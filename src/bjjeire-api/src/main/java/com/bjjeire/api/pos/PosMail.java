package com.bjjeire.api.pos;

import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.common.MailMessage;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The words of a desk sale's receipt. Times are the location's. */
final class PosMail {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("d MMMM yyyy 'at' HH:mm", Locale.ENGLISH);

    private PosMail() {}

    /** A completed sale's receipt (#9252). */
    static MailMessage receipt(String to, Sale sale, ZoneId zone) {
        StringBuilder body = new StringBuilder("Thank you for your purchase.\n\n");
        for (SaleLine line : sale.getLines()) {
            body.append(line.quantity())
                    .append(" × ")
                    .append(line.description())
                    .append("  ")
                    .append(money(line.amount(), sale.getCurrency()))
                    .append('\n');
        }
        body.append("\nTotal: ")
                .append(money(sale.getTotal(), sale.getCurrency()))
                .append("\nTax: ")
                .append(money(sale.getTaxTotal(), sale.getCurrency()))
                .append("\nPaid by ")
                .append(Payment.CASH.equals(sale.getMethod()) ? "cash" : "card")
                .append(" on ")
                .append(WHEN.format(sale.getCompletedAt().atZone(zone)))
                .append(".\n");
        return new MailMessage(to, "Your receipt", body.toString());
    }

    static String money(int minor, String currency) {
        return currency + " " + (minor / 100) + "." + String.format(Locale.ROOT, "%02d", Math.abs(minor % 100));
    }
}

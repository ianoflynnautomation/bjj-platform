package com.bjjeire.api.billing;

import com.bjjeire.api.common.MailMessage;
import java.util.Locale;
import java.util.Map;

/** The words of billing's mail. Amounts are shown in major units with the currency code. */
final class BillingMail {
    private BillingMail() {}

    /**
     * One receipt per paid invoice, to the payer: every line before discounts, every discount, the tax and the total.
     */
    static MailMessage receipt(String to, String payerName, Invoice invoice, Map<String, String> memberNames) {
        StringBuilder body = new StringBuilder();
        body.append("Hello ").append(name(payerName)).append(",\n\n");
        body.append("Thank you. We received your payment for the period from ")
                .append(invoice.getPeriodStart())
                .append(".\n\n");
        for (InvoiceLine line : invoice.getLines()) {
            body.append(line.description());
            String member = memberNames.get(line.memberId());
            if (member != null && !line.description().contains(member)) {
                body.append(" (").append(member).append(')');
            }
            body.append(": ")
                    .append(money(invoice.amountBeforeDiscounts(line), invoice.getCurrency()))
                    .append('\n');
        }
        for (AppliedDiscount discount : invoice.getDiscounts()) {
            body.append(discount.name())
                    .append(": -")
                    .append(money(discount.amount(), invoice.getCurrency()))
                    .append('\n');
        }
        if (invoice.getTaxTotal() > 0) {
            int net = invoice.getLines().stream().mapToInt(InvoiceLine::amount).sum();
            // Tax already inside the prices must not read as one more thing to add up.
            body.append(net == invoice.getTotal() ? "Tax included: " : "Tax: ")
                    .append(money(invoice.getTaxTotal(), invoice.getCurrency()))
                    .append('\n');
        }
        body.append("Total paid: ")
                .append(money(invoice.getTotal(), invoice.getCurrency()))
                .append('\n');
        return new MailMessage(to, "Your receipt", body.toString());
    }

    /** The bank asked the payer to confirm: they pay the invoice on the hosted page from their billing page. */
    static MailMessage confirmationNeeded(String to, String payerName, Invoice invoice, String billingUrl) {
        String body = "Hello " + name(payerName) + ",\n\n"
                + "Your bank needs you to confirm the payment of "
                + money(invoice.getTotal(), invoice.getCurrency()) + " for the period from "
                + invoice.getPeriodStart() + ".\n\n"
                + "Confirm it here: " + billingUrl + "\n";
        return new MailMessage(to, "Please confirm your payment", body);
    }

    /** The retries ran out. */
    static MailMessage pastDue(String to, String payerName, Invoice invoice, String billingUrl) {
        String body = "Hello " + name(payerName) + ",\n\n"
                + "We could not take the payment of " + money(invoice.getTotal(), invoice.getCurrency())
                + " for the period from " + invoice.getPeriodStart() + ", so your membership is now past due.\n\n"
                + "Pay or update your payment method here: " + billingUrl + "\n";
        return new MailMessage(to, "Your membership is past due", body);
    }

    /** The owner hears about each past-due invoice. */
    static MailMessage pastDueToOwner(String to, String payerName, Invoice invoice) {
        String body = "A membership is past due.\n\n"
                + "Payer: " + name(payerName) + "\n"
                + "Amount: " + money(invoice.getTotal(), invoice.getCurrency()) + "\n"
                + "Period from: " + invoice.getPeriodStart() + "\n";
        return new MailMessage(to, "A membership is past due", body);
    }

    static String money(int minorUnits, String currency) {
        return String.format(Locale.ROOT, "%d.%02d %s", minorUnits / 100, Math.abs(minorUnits % 100), currency);
    }

    private static String name(String payerName) {
        return payerName == null || payerName.isBlank() ? "there" : payerName;
    }
}

package com.bjjeire.api.common;

import com.bjjeire.api.config.BjjEireProperties;

/** Stamps the organisation onto outbound mail (spec 007, #9140). */
public final class OrganisationMail {
    private OrganisationMail() {}

    /** Appends the sender name and the organisation name. A blank organisation leaves the mail unchanged. */
    public static MailMessage sign(MailMessage message, BjjEireProperties.Organisation organisation) {
        String sender = organisation.mailSenderName();
        String name = organisation.name();
        if (sender.isBlank() && name.isBlank()) {
            return message;
        }
        return new MailMessage(
                message.to(), message.subject(), message.body() + "\n" + sender + "\n" + name, message.attachments());
    }

    /** {@code Display Name <address>}, with quotes and line breaks stripped from the display name. */
    public static String fromHeader(String address, String displayName) {
        String safe = displayName == null
                ? ""
                : displayName
                        .replaceAll("[\\r\\n\"]", "")
                        .replace("<", "")
                        .replace(">", "")
                        .trim();
        if (safe.isEmpty()) {
            return address;
        }
        return "\"" + safe + "\" <" + address + ">";
    }
}

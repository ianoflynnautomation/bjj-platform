package com.bjjeire.api.common;

import java.util.List;

/**
 * One plain-text mail, to a competitor, a shopper, a member or staff.
 *
 * @param to recipient address
 * @param attachments files sent with it; usually none
 */
public record MailMessage(String to, String subject, String body, List<MailAttachment> attachments) {
    public MailMessage {
        attachments = attachments == null ? List.of() : List.copyOf(attachments);
    }

    /** A mail with no attachment. */
    public MailMessage(String to, String subject, String body) {
        this(to, subject, body, List.of());
    }
}

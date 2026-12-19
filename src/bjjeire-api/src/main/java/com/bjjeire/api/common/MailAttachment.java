package com.bjjeire.api.common;

/**
 * A file sent with a mail, such as a scheduled report's CSV (spec 010 slice S10).
 *
 * @param filename the name the recipient sees
 * @param contentType its media type
 * @param content its bytes
 */
public record MailAttachment(String filename, String contentType, byte[] content) {
    public MailAttachment {
        content = content.clone();
    }

    /** @return a copy of the bytes */
    @Override
    public byte[] content() {
        return content.clone();
    }
}

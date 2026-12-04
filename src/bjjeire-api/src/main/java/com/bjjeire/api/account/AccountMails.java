package com.bjjeire.api.account;

import com.bjjeire.api.common.MailMessage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The text of account mails. Plain text; the site is English only. */
final class AccountMails {
    private static final ZoneId IRELAND = ZoneId.of("Europe/Dublin");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private AccountMails() {}

    /**
     * #7033: nobody has signed in for 3 years, so the account goes in 30 days unless its holder signs in. Says what is
     * erased and what is kept, as the delete dialog does (#7021).
     *
     * @param deleteAfter when the sweep may delete the account
     */
    static MailMessage inactivityWarning(String to, String siteUrl, Instant deleteAfter, String organisationName) {
        String name = organisationName == null || organisationName.isBlank() ? "this site" : organisationName;
        String body = """
                Nobody has signed in to your %s account with this email address for 3 years.

                To keep the account, sign in before %s: %s/account
                Signing in is all it takes. Nothing else is needed.

                If you do not sign in within 30 days, we will delete the account. Your details and competitor details
                will be erased. Any merch orders are kept for six years after payment, because the law requires us to
                keep accounting records, but they will no longer be linked to you and will not come back if you make
                a new account.

                If you no longer want the account, you need do nothing.
                """.formatted(name, DAY.format(deleteAfter.atZone(IRELAND)), siteUrl);
        return new MailMessage(to, "Your " + name + " account will be deleted in 30 days", body);
    }
}

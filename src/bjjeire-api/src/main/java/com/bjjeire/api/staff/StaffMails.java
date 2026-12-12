package com.bjjeire.api.staff;

import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.config.BjjEireProperties;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The wording of staff mail. Each carries one link to the staff sign-in page (`/staff/sign-in/link`). */
@Component
@RequiredArgsConstructor
class StaffMails {
    static final String LINK_PATH = "/staff/sign-in/link?token=";
    private static final DateTimeFormatter UTC =
            DateTimeFormatter.ofPattern("d MMM yyyy HH:mm 'UTC'").withZone(ZoneOffset.UTC);

    private final BjjEireProperties properties;
    private final StaffMailSender sender;

    void invite(StaffLogin login, String token) {
        sender.send(new MailMessage(
                login.getEmail(),
                "You are invited to run " + organisation(),
                "Hello " + login.getDisplayName() + ",\n\n"
                        + "You have been invited to " + organisation() + " as " + roleName(login) + ".\n"
                        + "Open this link within 7 days to sign in and set up your passkey. It works once:\n\n"
                        + link(token) + "\n"));
    }

    void signIn(StaffLogin login, String token) {
        sender.send(new MailMessage(
                login.getEmail(),
                "Your sign-in link for " + organisation(),
                "Hello " + login.getDisplayName() + ",\n\n"
                        + "Open this link within 15 minutes to sign in. It works once:\n\n" + link(token) + "\n\n"
                        + "If you did not ask for it, you can ignore this mail.\n"));
    }

    void support(SupportGrant grant, String token) {
        sender.send(new MailMessage(
                grant.getOperatorEmail(),
                "Support access to " + organisation(),
                "An owner of " + organisation() + " granted you support access until " + UTC.format(grant.getEndsAt())
                        + ".\nReason: " + grant.getReason() + "\n\n"
                        + "Open this link to sign in. It works once. Everything you do is recorded:\n\n"
                        + link(token) + "\n"));
    }

    private String link(String token) {
        return properties.publicSiteUrl() + LINK_PATH + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    private String organisation() {
        String name = properties.organisation().name();
        return name.isBlank() ? "your organisation" : name;
    }

    private static String roleName(StaffLogin login) {
        return switch (login.getRole()) {
            case OWNER -> "an owner";
            case MANAGER -> "a manager";
            case COACH -> "a coach";
            case FRONT_DESK -> "front desk";
        };
    }

    static String format(Instant instant) {
        return UTC.format(instant);
    }
}

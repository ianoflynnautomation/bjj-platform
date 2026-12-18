package com.bjjeire.api.booking;

import com.bjjeire.api.common.MailMessage;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The words of booking's mail. Times are the location's local time. */
final class BookingMail {
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEEE d MMMM 'at' HH:mm", Locale.ENGLISH);

    private BookingMail() {}

    /** The first person waiting was moved in (#9241). */
    static MailMessage placeFromWaitlist(String to, String name, String className, Instant starts, ZoneId zone) {
        String body = "Hello " + name(name) + ",\n\n"
                + "A place came free and it is yours: " + className + " on " + when(starts, zone) + ".\n\n"
                + "If you can no longer come, cancel the booking so the next person can have it.\n";
        return new MailMessage(to, "You have a place in " + className, body);
    }

    /** The class was cancelled; any class-pack credit is back (FR-045). */
    static MailMessage classCancelled(String to, String name, String className, Instant starts, ZoneId zone) {
        String body = "Hello " + name(name) + ",\n\n"
                + "Sorry, " + className + " on " + when(starts, zone) + " is cancelled.\n\n"
                + "Your booking is cancelled too. If it used a class from your pack, the class is back.\n";
        return new MailMessage(to, className + " is cancelled", body);
    }

    /** A member booked a private lesson: to the member (#9243). */
    static MailMessage privateLessonBooked(
            String to, String name, String coachName, Instant starts, ZoneId zone, String paymentLine) {
        String body = "Hello " + name(name) + ",\n\n"
                + "Your private lesson with " + coachName + " is booked for " + when(starts, zone) + ".\n\n"
                + paymentLine + "\n";
        return new MailMessage(to, "Your private lesson is booked", body);
    }

    /** A member booked a private lesson: to the coach (#9243). */
    static MailMessage privateLessonForCoach(
            String to, String coachName, String memberName, Instant starts, ZoneId zone) {
        String body = "Hello " + name(coachName) + ",\n\n" + memberName + " booked your private lesson on "
                + when(starts, zone) + ".\n";
        return new MailMessage(to, "Private lesson booked: " + memberName, body);
    }

    /** A visitor booked a trial (#9244). */
    static MailMessage trialBooked(String to, String name, String className, Instant starts, ZoneId zone) {
        String body = "Hello " + name(name) + ",\n\n"
                + "Your trial class is booked: " + className + " on " + when(starts, zone) + ".\n\n"
                + "Arrive ten minutes early and tell the front desk your name.\n";
        return new MailMessage(to, "Your trial class is booked", body);
    }

    /** After the trial: the visitor is offered membership (#9244). */
    static MailMessage trialFollowUp(String to, String name, String className, String joinUrl) {
        String body = "Hello " + name(name) + ",\n\n"
                + "Thanks for coming to " + className + ". We hope you enjoyed it.\n\n"
                + "To keep training with us, choose a membership here: " + joinUrl + "\n";
        return new MailMessage(to, "Thanks for training with us", body);
    }

    private static String when(Instant starts, ZoneId zone) {
        return WHEN.format(starts.atZone(zone));
    }

    private static String name(String name) {
        return name == null || name.isBlank() ? "there" : name;
    }
}

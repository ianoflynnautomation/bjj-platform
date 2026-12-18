package com.bjjeire.api.booking;

import com.bjjeire.api.common.Mailer;
import com.bjjeire.api.common.OrganisationMail;
import com.bjjeire.api.common.RetryingMailSender;
import com.bjjeire.api.config.BjjEireProperties;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/**
 * Waitlist places, cancelled classes, private lessons and trials (#9241, #9243, #9244). A mail that cannot be sent
 * never undoes the booking. Failures are counted as {@value #FAILURE_METRIC}.
 */
@Component
public class BookingMailSender extends RetryingMailSender {
    static final String FAILURE_METRIC = "booking.mail.failures";

    /** Wires the shared retry policy. */
    public BookingMailSender(Mailer mailer, MeterRegistry meterRegistry, BjjEireProperties properties) {
        super(
                mailer,
                meterRegistry,
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(2),
                FAILURE_METRIC,
                "Booking",
                message -> OrganisationMail.sign(message, properties.organisation()));
    }
}

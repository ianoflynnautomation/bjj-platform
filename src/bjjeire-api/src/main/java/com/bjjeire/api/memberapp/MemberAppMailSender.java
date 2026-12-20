package com.bjjeire.api.memberapp;

import com.bjjeire.api.common.Mailer;
import com.bjjeire.api.common.OrganisationMail;
import com.bjjeire.api.common.RetryingMailSender;
import com.bjjeire.api.config.BjjEireProperties;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/**
 * Email used when a phone cannot take a Web Push. A mail that cannot be sent never undoes the booking, payment or
 * promotion. Failures are counted as {@value #FAILURE_METRIC}.
 */
@Component
public class MemberAppMailSender extends RetryingMailSender {
    static final String FAILURE_METRIC = "memberapp.mail.failures";

    /** Wires the shared retry policy. */
    public MemberAppMailSender(Mailer mailer, MeterRegistry meterRegistry, BjjEireProperties properties) {
        super(
                mailer,
                meterRegistry,
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(2),
                FAILURE_METRIC,
                "Member app",
                message -> OrganisationMail.sign(message, properties.organisation()));
    }
}

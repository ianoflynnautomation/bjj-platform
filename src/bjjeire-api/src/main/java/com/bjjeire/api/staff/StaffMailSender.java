package com.bjjeire.api.staff;

import com.bjjeire.api.common.Mailer;
import com.bjjeire.api.common.OrganisationMail;
import com.bjjeire.api.common.RetryingMailSender;
import com.bjjeire.api.config.BjjEireProperties;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/** Sends staff mail (links) with the shared retry policy. Failures are counted as {@value #FAILURE_METRIC}. */
@Component
class StaffMailSender extends RetryingMailSender {
    static final String FAILURE_METRIC = "staff.mail.failures";

    StaffMailSender(Mailer mailer, MeterRegistry meterRegistry, BjjEireProperties properties) {
        super(
                mailer,
                meterRegistry,
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(2),
                FAILURE_METRIC,
                "Staff",
                message -> OrganisationMail.sign(message, properties.organisation()));
    }
}

package com.bjjeire.api.belt;

import com.bjjeire.api.common.Mailer;
import com.bjjeire.api.common.OrganisationMail;
import com.bjjeire.api.common.RetryingMailSender;
import com.bjjeire.api.config.BjjEireProperties;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/**
 * Tells a member about a promotion after it is stored (#9232). A mail that cannot be sent never undoes the promotion.
 * Failures are counted as {@value #FAILURE_METRIC}.
 */
@Component
public class BeltMailSender extends RetryingMailSender {
    static final String FAILURE_METRIC = "belt.mail.failures";

    /** Wires the shared retry policy. */
    public BeltMailSender(Mailer mailer, MeterRegistry meterRegistry, BjjEireProperties properties) {
        super(
                mailer,
                meterRegistry,
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(2),
                FAILURE_METRIC,
                "Promotion",
                message -> OrganisationMail.sign(message, properties.organisation()));
    }
}

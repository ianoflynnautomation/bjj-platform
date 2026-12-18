package com.bjjeire.api.billing;

import com.bjjeire.api.common.Mailer;
import com.bjjeire.api.common.OrganisationMail;
import com.bjjeire.api.common.RetryingMailSender;
import com.bjjeire.api.config.BjjEireProperties;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/**
 * Receipts, confirmation links and past-due notices (#9211–#9214). A mail that cannot be sent never undoes the ledger
 * change. Failures are counted as {@value #FAILURE_METRIC}.
 */
@Component
public class BillingMailSender extends RetryingMailSender {
    static final String FAILURE_METRIC = "billing.mail.failures";

    /** Wires the shared retry policy. */
    public BillingMailSender(Mailer mailer, MeterRegistry meterRegistry, BjjEireProperties properties) {
        super(
                mailer,
                meterRegistry,
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(2),
                FAILURE_METRIC,
                "Billing",
                message -> OrganisationMail.sign(message, properties.organisation()));
    }
}

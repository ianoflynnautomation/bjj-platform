package com.bjjeire.api.pos;

import com.bjjeire.api.common.Mailer;
import com.bjjeire.api.common.OrganisationMail;
import com.bjjeire.api.common.RetryingMailSender;
import com.bjjeire.api.config.BjjEireProperties;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/** Desk sale receipts (#9252). A receipt that cannot be sent never undoes the sale. Failures are counted. */
@Component
public class PosMailSender extends RetryingMailSender {
    static final String FAILURE_METRIC = "pos.mail.failures";

    /** Wires the shared retry policy. */
    public PosMailSender(Mailer mailer, MeterRegistry meterRegistry, BjjEireProperties properties) {
        super(
                mailer,
                meterRegistry,
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(2),
                FAILURE_METRIC,
                "Point of sale",
                message -> OrganisationMail.sign(message, properties.organisation()));
    }
}

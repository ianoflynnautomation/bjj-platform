package com.bjjeire.api.report;

import com.bjjeire.api.common.Mailer;
import com.bjjeire.api.common.OrganisationMail;
import com.bjjeire.api.common.RetryingMailSender;
import com.bjjeire.api.config.BjjEireProperties;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/** Scheduled reports (#9291). Failures are counted as {@value #FAILURE_METRIC}. */
@Component
public class ReportMailSender extends RetryingMailSender {
    static final String FAILURE_METRIC = "report.mail.failures";

    /** Wires the shared retry policy. */
    public ReportMailSender(Mailer mailer, MeterRegistry meterRegistry, BjjEireProperties properties) {
        super(
                mailer,
                meterRegistry,
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(2),
                FAILURE_METRIC,
                "Report",
                message -> OrganisationMail.sign(message, properties.organisation()));
    }
}

package com.bjjeire.api.account;

import com.bjjeire.api.common.Mailer;
import com.bjjeire.api.common.RetryingMailSender;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.concurrent.Executors;
import org.springframework.stereotype.Component;

/**
 * Sends account mail after the change it reports is saved, with the shared retry policy of {@link RetryingMailSender}.
 * Failures are counted as {@value #FAILURE_METRIC}.
 */
@Component
class AccountMailSender extends RetryingMailSender {
    static final String FAILURE_METRIC = "account.mail.failures";

    AccountMailSender(Mailer mailer, MeterRegistry meterRegistry) {
        super(
                mailer,
                meterRegistry,
                Executors.newVirtualThreadPerTaskExecutor(),
                Duration.ofSeconds(2),
                FAILURE_METRIC,
                "Account");
    }
}

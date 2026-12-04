package com.bjjeire.api.account;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.bjjeire.api.audit.AuditRecorder;
import com.bjjeire.api.config.BjjEireProperties;
import com.bjjeire.api.web.FeatureFlag;
import com.bjjeire.api.web.FeatureFlagService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;

class AccountInactivitySweepTest {
    /**
     * While both features are off the account cannot be reached (#7001), so a warned holder could not sign in to keep
     * it. The sweep neither warns nor deletes then (FR-031: the 3 years run only while the holder can sign in).
     */
    @Test
    @Tag("#7033")
    @Tag("#7034")
    void shouldNeitherWarnNorDeleteWhileBothAccountFeaturesAreOff() {
        MongoTemplate mongoTemplate = mock(MongoTemplate.class);
        FeatureFlagService flags = mock(FeatureFlagService.class);
        given(flags.isEnabled(any(FeatureFlag.class), any())).willReturn(false);
        BjjEireProperties properties = new BjjEireProperties(
                null,
                null,
                null,
                null,
                null,
                java.util.Map.of(),
                null,
                null,
                null,
                new BjjEireProperties.Stripe("", "", "http://localhost:5173", ""),
                null,
                null,
                null,
                null);
        AccountInactivitySweep sweep = new AccountInactivitySweep(
                mongoTemplate,
                mock(AccountDeletionBlockers.class),
                mock(AccountEraser.class),
                mock(AccountMailSender.class),
                mock(AuditRecorder.class),
                Clock.fixed(Instant.parse("2026-05-31T00:00:00Z"), ZoneOffset.UTC),
                properties,
                flags);

        sweep.sweep();

        verifyNoInteractions(mongoTemplate);
    }
}

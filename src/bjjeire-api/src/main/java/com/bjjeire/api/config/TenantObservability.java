package com.bjjeire.api.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Labels every metric with this process's organisation (#9152). Logs and traces take the same value from
 * {@code bjjeire.tenant} in {@code application.yml}.
 */
@Configuration
public class TenantObservability {
    @Bean
    MeterRegistryCustomizer<MeterRegistry> tenantCommonTag(@Value("${bjjeire.tenant}") String tenant) {
        return registry -> registry.config().commonTags("tenant", tenant);
    }
}

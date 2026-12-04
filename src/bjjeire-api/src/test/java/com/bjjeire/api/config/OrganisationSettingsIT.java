package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/** The API refuses to start without an organisation (#9142). Not the shared Spring context: that one is valid. */
@Tag("#9142")
class OrganisationSettingsIT {
    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(GuardConfiguration.class);

    @Test
    void shouldRefuseToStartWhenTheOrganisationNameIsMissing() {
        runner.withPropertyValues(
                        "bjjeire.organisation.slug=bjjeire",
                        "bjjeire.organisation.public-url=https://example.test",
                        "bjjeire.organisation.contact-email=desk@example.test")
                .run(context -> assertThat(failureText(context)).contains("bjjeire.organisation.name"));
    }

    @Test
    void shouldRefuseToStartWhenTheSlugIsMissing() {
        valid().withPropertyValues("bjjeire.organisation.slug=")
                .run(context -> assertThat(failureText(context)).contains("bjjeire.organisation.slug"));
    }

    @Test
    void shouldRefuseToStartWhenThePublicUrlIsNotAUrl() {
        valid().withPropertyValues("bjjeire.organisation.public-url=not-a-url")
                .run(context -> assertThat(failureText(context)).contains("bjjeire.organisation.public-url"));
    }

    @Test
    void shouldRefuseToStartWhenTheContactEmailIsMissing() {
        valid().withPropertyValues("bjjeire.organisation.contact-email=")
                .run(context -> assertThat(failureText(context)).contains("bjjeire.organisation.contact-email"));
    }

    @Test
    void shouldStartOnTheLocalProfileWithoutAnOrganisation() {
        runner.withInitializer(context -> context.getEnvironment().setActiveProfiles("local"))
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void shouldStartWhenTheOrganisationIsComplete() {
        valid().run(context -> assertThat(context).hasNotFailed());
    }

    private ApplicationContextRunner valid() {
        return runner.withPropertyValues(
                "bjjeire.organisation.name=Test Organisation",
                "bjjeire.organisation.slug=bjjeire",
                "bjjeire.organisation.public-url=https://example.test",
                "bjjeire.organisation.contact-email=desk@example.test");
    }

    private static String failureText(AssertableApplicationContext context) {
        assertThat(context).hasFailed();
        StringBuilder text = new StringBuilder();
        for (Throwable current = context.getStartupFailure(); current != null; current = current.getCause()) {
            if (current.getMessage() != null) {
                text.append(current.getMessage()).append('\n');
            }
        }
        return text.toString();
    }

    @Configuration
    @EnableConfigurationProperties(BjjEireProperties.class)
    static class GuardConfiguration {
        @Bean
        String organisationGuard(BjjEireProperties properties, Environment environment) {
            OrganisationSettingsGuard.requireConfigured(properties.organisation(), environment);
            return "ok";
        }
    }
}

package com.bjjeire.api.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import org.springframework.core.io.FileSystemResource;

/** The API refuses to start without an organisation (#9142). Not the shared Spring context: that one is valid. */
@Tag("#9142")
class OrganisationSettingsIT {
    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withUserConfiguration(GuardConfiguration.class);

    @Test
    void shouldRefuseToStartWhenTheOrganisationNameIsMissing() {
        runner.withPropertyValues(
                        "bjj-platform.organisation.slug=bjjeire",
                        "bjj-platform.organisation.public-url=https://example.test",
                        "bjj-platform.organisation.contact-email=desk@example.test")
                .run(context -> assertThat(failureText(context)).contains("bjj-platform.organisation.name"));
    }

    @Test
    void shouldRefuseToStartWhenTheSlugIsMissing() {
        valid().withPropertyValues("bjj-platform.organisation.slug=")
                .run(context -> assertThat(failureText(context)).contains("bjj-platform.organisation.slug"));
    }

    @Test
    void shouldRefuseToStartWhenThePublicUrlIsNotAUrl() {
        valid().withPropertyValues("bjj-platform.organisation.public-url=not-a-url")
                .run(context -> assertThat(failureText(context)).contains("bjj-platform.organisation.public-url"));
    }

    @Test
    void shouldRefuseToStartWhenTheContactEmailIsMissing() {
        valid().withPropertyValues("bjj-platform.organisation.contact-email=")
                .run(context -> assertThat(failureText(context)).contains("bjj-platform.organisation.contact-email"));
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

    /** Only the retired setting names: main application.yml must not read them, so all four are missing. */
    @Test
    @Tag("#9188")
    void shouldRefuseToStartWhenOnlyTheOldSettingNamesAreSet() {
        fromEnvironment(Map.of(
                        "BJJEIRE_ORGANISATION_SLUG", "bjjeire",
                        "BJJEIRE_ORGANISATION_NAME", "BJJ Éire",
                        "BJJEIRE_ORGANISATION_PUBLIC_URL", "https://bjjeire.com",
                        "BJJEIRE_ORGANISATION_CONTACT_EMAIL", "info@bjjeire.com"))
                .run(context -> assertThat(failureText(context))
                        .contains(
                                "bjj-platform.organisation.name",
                                "bjj-platform.organisation.slug",
                                "bjj-platform.organisation.public-url",
                                "bjj-platform.organisation.contact-email"));
    }

    /** The platform's setting names, in the form contracts/settings.md gives them, bind the organisation. */
    @Test
    @Tag("#9188")
    void shouldStartAndPresentTheOrganisationFromThePlatformSettingNames() {
        fromEnvironment(Map.of(
                        "BJJPLATFORM_ORGANISATION_SLUG", "bjjeire",
                        "BJJPLATFORM_ORGANISATION_NAME", "BJJ Éire",
                        "BJJPLATFORM_ORGANISATION_PUBLICURL", "https://bjjeire.com",
                        "BJJPLATFORM_ORGANISATION_CONTACTEMAIL", "info@bjjeire.com"))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(BjjEireProperties.class)
                                    .organisation()
                                    .name())
                            .isEqualTo("BJJ Éire");
                });
    }

    /**
     * The process environment as the cluster sets it, under the API's real application.yml. The test classpath's
     * application.yml replaces the main one, so the main file is read from the module folder.
     */
    private ApplicationContextRunner fromEnvironment(Map<String, Object> variables) {
        return runner.withInitializer(context -> {
            var sources = context.getEnvironment().getPropertySources();
            sources.replace(
                    StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                    new SystemEnvironmentPropertySource(
                            StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME, variables));
            try {
                new YamlPropertySourceLoader()
                        .load("main-application.yml", new FileSystemResource("src/main/resources/application.yml"))
                        .forEach(sources::addLast);
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private ApplicationContextRunner valid() {
        return runner.withPropertyValues(
                "bjj-platform.organisation.name=Test Organisation",
                "bjj-platform.organisation.slug=bjjeire",
                "bjj-platform.organisation.public-url=https://example.test",
                "bjj-platform.organisation.contact-email=desk@example.test");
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

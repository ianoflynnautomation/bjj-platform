package com.bjjeire.api.config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import org.springframework.core.env.Environment;

/**
 * Refuses to start an API whose organisation settings are missing (spec 007, #9142, FR-024). Local development may omit
 * them: the {@code local} profile is the only one that skips this check.
 */
final class OrganisationSettingsGuard {
    static final Pattern SLUG = Pattern.compile("^[a-z0-9](?:[a-z0-9-]{1,38}[a-z0-9])$");
    static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern HTTP = Pattern.compile("https?://\\S+");

    private static final String LOCAL_PROFILE = "local";

    private OrganisationSettingsGuard() {}

    /**
     * @param organisation the configured organisation; null is treated as blank
     * @param environment the running profiles
     * @throws IllegalStateException when {@code local} is not the only active profile and the name, slug, public URL or
     *     contact email is missing or not valid. The message names every such property.
     */
    static void requireConfigured(BjjEireProperties.Organisation organisation, Environment environment) {
        if (Arrays.equals(environment.getActiveProfiles(), new String[] {LOCAL_PROFILE})) {
            return;
        }
        BjjEireProperties.Organisation org =
                organisation == null ? new BjjEireProperties.Organisation("", "", "", "", "") : organisation;
        List<String> invalid = new ArrayList<>();
        check(invalid, org.name(), "bjj-platform.organisation.name", n -> n.length() <= 80);
        check(
                invalid,
                org.slug(),
                "bjj-platform.organisation.slug",
                n -> SLUG.matcher(n).matches());
        check(
                invalid,
                org.publicUrl(),
                "bjj-platform.organisation.public-url",
                n -> HTTP.matcher(n).matches());
        check(
                invalid,
                org.contactEmail(),
                "bjj-platform.organisation.contact-email",
                n -> EMAIL.matcher(n).matches());
        if (!invalid.isEmpty()) {
            throw new IllegalStateException(String.join(", ", invalid)
                    + (invalid.size() == 1 ? " is" : " are")
                    + " missing or not valid. The API refuses to start until they are set.");
        }
    }

    private static void check(List<String> invalid, String value, String property, Predicate<String> valid) {
        if (value == null || value.isBlank() || !valid.test(value)) {
            invalid.add(property);
        }
    }
}

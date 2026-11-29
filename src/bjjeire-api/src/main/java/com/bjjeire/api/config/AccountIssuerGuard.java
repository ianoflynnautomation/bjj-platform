package com.bjjeire.api.config;

import com.bjjeire.api.web.FeatureFlag;
import java.util.Arrays;
import java.util.Map;
import org.springframework.core.env.Environment;

/**
 * Refuses to start an API that would accept nobody's account sign-in (ADR-0019, specs/004-accounts-order-history
 * research R2). Accounts serve BJJ Éire competitions and merch, so either flag on needs a real account issuer. Local
 * development may keep the placeholder: it signs account holders in through its own issuer (ADR-0014).
 */
final class AccountIssuerGuard {
    /** The all-zero tenant id the defaults carry until the External ID tenant exists. */
    static final String PLACEHOLDER_TENANT = "00000000-0000-0000-0000-000000000000";

    private static final String LOCAL_PROFILE = "local";

    private AccountIssuerGuard() {}

    /**
     * Fails startup when a feature that uses accounts is on and the account issuer is not configured.
     *
     * @param accountAuth the configured account issuer
     * @param featureFlags the configured flags, by wire name
     * @param environment the running profiles
     * @throws IllegalStateException when {@code BjjEireCompetitions} or {@code Merch} is on, {@code local} is not the
     *     only active profile, and the issuer is blank or the all-zero placeholder
     */
    static void requireConfigured(
            BjjEireProperties.AccountAuth accountAuth, Map<String, Boolean> featureFlags, Environment environment) {
        boolean accountsUsed =
                isOn(featureFlags, FeatureFlag.BJJEIRE_COMPETITIONS) || isOn(featureFlags, FeatureFlag.MERCH);
        // Local alone, as for local sign-in (ADR-0014): next to a deployed profile it would take two mistakes, not one.
        if (!accountsUsed || Arrays.equals(environment.getActiveProfiles(), new String[] {LOCAL_PROFILE})) {
            return;
        }
        String issuer = accountAuth == null ? null : accountAuth.issuerUri();
        if (issuer == null || issuer.isBlank() || issuer.contains(PLACEHOLDER_TENANT)) {
            throw new IllegalStateException("bjjeire.account-auth.issuer-uri (ACCOUNT_ISSUER_URI) is blank or the"
                    + " all-zero placeholder, but BjjEireCompetitions or Merch is on. Accounts would refuse every"
                    + " sign-in. Set the External ID tenant's issuer, or switch both features off.");
        }
    }

    private static boolean isOn(Map<String, Boolean> featureFlags, FeatureFlag flag) {
        return featureFlags.entrySet().stream()
                .anyMatch(entry ->
                        entry.getKey().equalsIgnoreCase(flag.wireName()) && Boolean.TRUE.equals(entry.getValue()));
    }
}

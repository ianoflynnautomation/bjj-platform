package com.bjjeire.api.common;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

public final class ApiRoutes {
    public static final String DONATE = "/api/v1/donate";
    public static final String FEATURE_FLAG = "/api/v1/featureflag";

    /** In-house competitions: set-up, public pages, results. */
    public static final String COMPETITION = "/api/v1/competition";
    /** The signed-in holder's own BJJ Éire account, for competitions and merch (ADR-0019). */
    public static final String ACCOUNT = "/api/v1/account";
    /** A competitor's sign-ups, and the payment webhook. */
    public static final String REGISTRATION = "/api/v1/registration";
    /** BJJ Éire merch: the catalogue, its photos and the organiser's product admin (ADR-0016). */
    public static final String PRODUCT = "/api/v1/product";
    /** BJJ Éire merch: guest orders, the shop's payment webhook and the organiser's order admin (ADR-0016). */
    public static final String ORDER = "/api/v1/order";
    /** The signed-in holder's merch orders (ADR-0019). Governed by {@code Merch} as well as by the account gate. */
    public static final String ACCOUNT_ORDERS = ACCOUNT + "/orders";
    /** The return page's question after Stripe Checkout: number and payment state by session id (ADR-0019). */
    public static final String ORDER_CHECKOUT_STATUS = ORDER + "/checkout-status";
    /** The organisation this API serves, and its locations (spec 007 slice 4). */
    public static final String ORGANISATION = "/api/v1/organisation";
    /** Local development only: issues an organiser token (ADR-0014). Absent everywhere else. */
    public static final String LOCAL_SIGN_IN = "/api/v1/local-sign-in";

    /** Staff sign-in, the signed-in staff member, and the owner's staff tools (spec 007 slice 5, ADR-0024). */
    public static final String STAFF = "/api/v1/staff";

    public static final String STAFF_SESSION = STAFF + "/session";
    public static final String STAFF_ME = STAFF + "/me";
    public static final String STAFF_ADMIN = STAFF + "/admin";
    public static final String STAFF_ADMIN_LOGINS = STAFF_ADMIN + "/login";
    public static final String STAFF_ADMIN_SUPPORT_GRANTS = STAFF_ADMIN + "/support-grant";
    /** Local development only: issues an account token for a typed email (ADR-0014). Absent everywhere else. */
    public static final String LOCAL_ACCOUNT_SIGN_IN = LOCAL_SIGN_IN + "/account";

    /** The one write with no bearer token; authenticated by Stripe's signature (ADR-0013). */
    public static final String STRIPE_WEBHOOK = REGISTRATION + "/stripe-webhook";

    /** The shop's own signed webhook, the second write with no bearer token (ADR-0016). */
    public static final String ORDER_STRIPE_WEBHOOK = ORDER + "/stripe-webhook";

    /**
     * The platform's Stripe Connect webhook, interim until the control plane receives Connect events (spec 007 research
     * R10). A write with no bearer token: authenticated by Stripe's signature, then re-read from Stripe by id.
     */
    public static final String STRIPE_CONNECT_WEBHOOK = "/api/v1/stripe/connect-webhook";

    /** The control plane forwards a Connect event id here (ADR-0025). Platform service token only; unused until 008. */
    public static final String INTERNAL_STRIPE_EVENTS = "/internal/v1/stripe-events";

    private static final String[] PAYMENT_EVENT_PREFIXES = {STRIPE_CONNECT_WEBHOOK, INTERNAL_STRIPE_EVENTS};

    private static final String[] COMPETITION_FEATURE_PREFIXES = {COMPETITION, REGISTRATION};

    private static final String[] ACCOUNT_FEATURE_PREFIXES = {ACCOUNT};

    private static final String[] MERCH_FEATURE_PREFIXES = {PRODUCT, ORDER, ACCOUNT_ORDERS};

    private static final String[] ORGANISATION_FEATURE_PREFIXES = {ORGANISATION, STAFF};

    private ApiRoutes() {}

    /**
     * Tells whether a request path belongs to the competitions feature.
     *
     * <p>These paths are governed by the {@code Competitions} flag and are exempt from read-only mode (ADR-0013).
     * Adding a prefix here exempts it from read-only mode; removing one makes its writes answer 405 in production.
     *
     * <p>The path is percent-decoded first, because Spring Security and Spring MVC match the decoded path: without that
     * {@code /api/v1/%63ompetition} would slip past a check that the router then treats as {@code /api/v1/competition}.
     *
     * @param requestUri the raw request URI, as {@code HttpServletRequest.getRequestURI()} returns it
     * @return true for a competition, competitor or registration route
     */
    public static boolean isCompetitionFeaturePath(String requestUri) {
        return startsWithAny(requestUri, COMPETITION_FEATURE_PREFIXES);
    }

    /**
     * Tells whether a request path belongs to the BJJ Éire merch shop.
     *
     * <p>These paths are governed by the {@code Merch} flag and are exempt from read-only mode (ADR-0016), under the
     * same rule as {@link #isCompetitionFeaturePath}: the path is percent-decoded first.
     *
     * @param requestUri the raw request URI, as {@code HttpServletRequest.getRequestURI()} returns it
     * @return true for a product or order route, including the account's orders
     */
    public static boolean isMerchFeaturePath(String requestUri) {
        return startsWithAny(requestUri, MERCH_FEATURE_PREFIXES);
    }

    /**
     * Tells whether a request path belongs to the account, which serves competitions and merch (ADR-0019).
     *
     * <p>These paths exist while {@code Competitions} or {@code Merch} is on and are exempt from read-only mode, under
     * the same rule as {@link #isCompetitionFeaturePath}: the path is percent-decoded first.
     *
     * @param requestUri the raw request URI, as {@code HttpServletRequest.getRequestURI()} returns it
     * @return true for an account route
     */
    public static boolean isAccountFeaturePath(String requestUri) {
        return startsWithAny(requestUri, ACCOUNT_FEATURE_PREFIXES);
    }

    /**
     * Tells whether a request path belongs to the organisation, its locations or its staff (spec 007 slices 4 and 5).
     * Staff must be able to sign in while the site is read-only.
     *
     * <p>These paths are exempt from read-only mode, under the same rule as {@link #isCompetitionFeaturePath}: the path
     * is percent-decoded first. They are not behind a feature flag.
     *
     * @param requestUri the raw request URI, as {@code HttpServletRequest.getRequestURI()} returns it
     * @return true for an organisation or staff route
     */
    public static boolean isOrganisationFeaturePath(String requestUri) {
        return startsWithAny(requestUri, ORGANISATION_FEATURE_PREFIXES);
    }

    /**
     * Tells whether a request path receives Stripe Connect events (spec 007 slice 6). Stripe must reach them while the
     * site is read-only, as it reaches the two feature webhooks. They are not behind a feature flag: an event may be
     * for either feature.
     *
     * @param requestUri the raw request URI, as {@code HttpServletRequest.getRequestURI()} returns it
     * @return true for the Connect webhook or the internal event route
     */
    public static boolean isPaymentEventPath(String requestUri) {
        return startsWithAny(requestUri, PAYMENT_EVENT_PREFIXES);
    }

    private static boolean startsWithAny(String requestUri, String[] prefixes) {
        if (requestUri == null) {
            return false;
        }
        String path;
        try {
            path = URLDecoder.decode(requestUri.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException malformedEncoding) {
            // The container rejects it before any handler runs. Treat it as ours so no rule is skipped.
            return true;
        }
        for (String prefix : prefixes) {
            if (path.equals(prefix) || path.startsWith(prefix + "/")) {
                return true;
            }
        }
        return false;
    }
}

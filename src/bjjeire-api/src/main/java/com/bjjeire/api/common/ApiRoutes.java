package com.bjjeire.api.common;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class ApiRoutes {
    public static final String DONATE = "/api/v1/donate";
    public static final String FEATURE_FLAG = "/api/v1/featureflag";
    /** The owner's feature switches (spec 010). Not {@code /featureflag}. */
    public static final String FEATURE_ADMIN = "/api/v1/feature/admin";

    public static final String MEMBER = "/api/v1/member";
    public static final String MEMBERSHIP_PLAN = "/api/v1/membership-plan";
    public static final String MEMBERSHIP = "/api/v1/membership";
    public static final String TIMETABLE = "/api/v1/timetable";
    public static final String ME_MEMBERSHIP = "/api/v1/me/membership";
    public static final String ME_FAMILY = "/api/v1/me/family";
    /** An athlete checking in. Governed by Attendance, not by the membership routes. */
    public static final String ME_CHECK_IN = "/api/v1/me/check-in";

    public static final String ATTENDANCE = "/api/v1/attendance";
    public static final String ACCESS = "/api/v1/access";
    public static final String BELT = "/api/v1/belt";
    public static final String ME_PROGRESS = "/api/v1/me/progress";
    public static final String JOIN = "/api/v1/join";
    public static final String BILLING = "/api/v1/billing";
    public static final String ME_BILLING = "/api/v1/me/billing";
    public static final String BOOKING = "/api/v1/booking";
    public static final String ME_BOOKING = "/api/v1/me/booking";
    public static final String TRIAL = "/api/v1/trial";
    public static final String ME_PUSH = "/api/v1/me/push-subscription";
    /** The signed-in athlete's organisations (spec 010 slice S8, #9271). The index is not stored here. */
    public static final String ME_ORGANISATIONS = "/api/v1/me/organisations";
    /** Email notification kinds, for a phone that has no push subscription (#9272). */
    public static final String ME_NOTIFICATION_KINDS = "/api/v1/me/notification-kinds";

    public static final String POS = "/api/v1/pos";
    public static final String DASHBOARD = "/api/v1/dashboard";
    public static final String REPORT = "/api/v1/report";
    public static final String ATTENDANCE_ANALYTICS = "/api/v1/attendance-analytics";
    public static final String FORECAST = "/api/v1/forecast";
    public static final String MEMBER_INSIGHTS = "/api/v1/member-insights";
    public static final String ME_INSIGHTS_OPT_OUT = "/api/v1/me/insights-opt-out";

    public static final List<String> GYM_PREFIXES =
            List.of(MEMBER, MEMBERSHIP_PLAN, MEMBERSHIP, TIMETABLE, ME_MEMBERSHIP, ME_FAMILY);
    public static final List<String> ATTENDANCE_PREFIXES = List.of(ATTENDANCE, ME_CHECK_IN);
    public static final List<String> ACCESS_PREFIXES = List.of(ACCESS);
    public static final List<String> BELT_PREFIXES = List.of(BELT, ME_PROGRESS);
    public static final List<String> BILLING_PREFIXES = List.of(JOIN, BILLING, ME_BILLING);
    public static final List<String> BOOKING_PREFIXES = List.of(BOOKING, ME_BOOKING, TRIAL);
    public static final List<String> MEMBER_APP_PREFIXES = List.of(ME_PUSH, ME_ORGANISATIONS, ME_NOTIFICATION_KINDS);
    public static final List<String> POS_PREFIXES = List.of(POS);
    public static final List<String> DASHBOARD_PREFIXES = List.of(DASHBOARD);
    public static final List<String> REPORT_PREFIXES = List.of(REPORT);
    public static final List<String> ATTENDANCE_ANALYTICS_PREFIXES = List.of(ATTENDANCE_ANALYTICS);
    public static final List<String> FORECAST_PREFIXES = List.of(FORECAST);
    public static final List<String> MEMBER_INSIGHTS_PREFIXES = List.of(MEMBER_INSIGHTS, ME_INSIGHTS_OPT_OUT);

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

    private static final String[] SWITCHABLE_FEATURE_PREFIXES = switchablePrefixes();

    private ApiRoutes() {}

    private static String[] switchablePrefixes() {
        List<String> prefixes = new ArrayList<>();
        prefixes.add(FEATURE_ADMIN);
        prefixes.addAll(GYM_PREFIXES);
        prefixes.addAll(ATTENDANCE_PREFIXES);
        prefixes.addAll(ACCESS_PREFIXES);
        prefixes.addAll(BELT_PREFIXES);
        prefixes.addAll(BILLING_PREFIXES);
        prefixes.addAll(BOOKING_PREFIXES);
        prefixes.addAll(MEMBER_APP_PREFIXES);
        prefixes.addAll(POS_PREFIXES);
        prefixes.addAll(DASHBOARD_PREFIXES);
        prefixes.addAll(REPORT_PREFIXES);
        prefixes.addAll(ATTENDANCE_ANALYTICS_PREFIXES);
        prefixes.addAll(FORECAST_PREFIXES);
        prefixes.addAll(MEMBER_INSIGHTS_PREFIXES);
        return prefixes.toArray(String[]::new);
    }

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

    /**
     * Tells whether a request path belongs to a Gym or Insights feature, or to the owner's feature switches.
     *
     * <p>These paths are exempt from read-only mode so an owner can switch a feature on, and so a later slice's routes
     * are governed by their own flag. {@code /api/v1/feature} does not match {@code /api/v1/featureflag}. A prefix
     * matches the path or the path plus a segment, so {@code /member} does not match {@code /member-insights}.
     *
     * @param requestUri the raw request URI
     * @return true for a switchable feature route
     */
    public static boolean isSwitchableFeaturePath(String requestUri) {
        return startsWithAny(requestUri, SWITCHABLE_FEATURE_PREFIXES);
    }

    /**
     * Tells whether a raw URI matches one of {@code prefixes}, percent-decoded, as a whole segment.
     *
     * @param requestUri the raw request URI
     * @param prefixes path prefixes
     * @return true when one prefix matches
     */
    public static boolean matchesAny(String requestUri, List<String> prefixes) {
        return startsWithAny(requestUri, prefixes.toArray(String[]::new));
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

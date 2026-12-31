package com.bjjeire.api.organisation;

/**
 * Stripe Connect as the organisation's payment settings need it (research R10). {@link StripeConnectGatewayImpl} is the
 * real one; integration tests use a recording fake.
 */
public interface StripeConnectGateway {
    /**
     * Creates a connected account that behaves as a Standard account: full Stripe dashboard, the account pays Stripe's
     * fees and carries its own losses, Stripe collects its requirements (research R10).
     *
     * @param country ISO 3166-1 alpha-2, the payee's country
     * @param email the organisation's contact email, prefilled on onboarding; may be null
     * @param idempotencyKey one key per payee, so two clicks create one account
     * @return the account id, {@code acct_...}
     * @throws ConnectGatewayException when Stripe cannot be reached or refuses
     */
    String createAccount(String country, String email, String idempotencyKey);

    /**
     * An Account Link that takes the owner through Stripe's hosted onboarding.
     *
     * @return the single-use onboarding URL
     * @throws ConnectGatewayException when Stripe cannot be reached or refuses
     */
    String onboardingLink(String accountId, String refreshUrl, String returnUrl);

    /**
     * Whether Stripe reports the account can take charges.
     *
     * @throws ConnectGatewayException when Stripe cannot be reached or refuses
     */
    boolean chargesEnabled(String accountId);

    /**
     * Fetches one event from Stripe by id, on the connected account it belongs to (ADR-0025): the only source of truth
     * for a Connect event. Nothing a caller sends is trusted beyond the id.
     *
     * @param eventId {@code evt_...}
     * @param account {@code acct_...}, sent as the {@code Stripe-Account} header
     * @return the event JSON exactly as Stripe serves it
     * @throws ConnectGatewayException when Stripe does not know the event on that account, or cannot be reached
     */
    String fetchEvent(String eventId, String account);

    /** Stripe could not be reached, refused, or does not know the object. */
    class ConnectGatewayException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private final boolean notFound;
        private final boolean refused;

        public ConnectGatewayException(String message, Throwable cause, boolean notFound, boolean refused) {
            super(message, cause);
            this.notFound = notFound;
            this.refused = refused;
        }

        /** Stripe answered and refused the request: the same request fails again until its cause is fixed. */
        public boolean refused() {
            return refused;
        }

        /** Stripe answered that the object does not exist: retrying will not help. */
        public boolean notFound() {
            return notFound;
        }
    }
}

package com.bjjeire.api.testsupport;

import com.bjjeire.api.organisation.StripeConnectGateway;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Stands in for Stripe Connect in integration tests: creates numbered accounts, answers charges-enabled as told, and
 * serves only the events a test put on an account, as Stripe would.
 */
public class RecordingStripeConnectGateway implements StripeConnectGateway {
    /** One account creation, as asked. */
    public record CreatedAccount(String accountId, String country, String email, String idempotencyKey) {}

    private final List<CreatedAccount> created = new CopyOnWriteArrayList<>();
    private final Map<String, String> accountsByKey = new ConcurrentHashMap<>();
    private final Set<String> chargesEnabled = ConcurrentHashMap.newKeySet();
    private final Map<String, String> events = new ConcurrentHashMap<>();
    private final List<String> fetches = new CopyOnWriteArrayList<>();
    private final AtomicInteger sequence = new AtomicInteger();
    private final AtomicBoolean unreachable = new AtomicBoolean();
    private final AtomicBoolean refusing = new AtomicBoolean();
    private final Set<String> refusedKeys = ConcurrentHashMap.newKeySet();

    @Override
    public String createAccount(String country, String email, String idempotencyKey) {
        failIfUnreachable();
        // Like Stripe: a key replays its first answer, whether that was a refusal or an account.
        if (refusing.get()) {
            refusedKeys.add(idempotencyKey);
        }
        if (refusedKeys.contains(idempotencyKey)) {
            throw new ConnectGatewayException("Stripe refused the account (test)", null, false, true);
        }
        return accountsByKey.computeIfAbsent(idempotencyKey, key -> {
            String id = "acct_test" + sequence.incrementAndGet();
            created.add(new CreatedAccount(id, country, email, key));
            return id;
        });
    }

    @Override
    public String onboardingLink(String accountId, String refreshUrl, String returnUrl) {
        failIfUnreachable();
        return "https://connect.stripe.test/setup/" + accountId + "?return=" + returnUrl;
    }

    @Override
    public boolean chargesEnabled(String accountId) {
        failIfUnreachable();
        return chargesEnabled.contains(accountId);
    }

    @Override
    public String fetchEvent(String eventId, String account) {
        failIfUnreachable();
        fetches.add(account + "/" + eventId);
        String event = events.get(account + "/" + eventId);
        if (event == null) {
            throw new ConnectGatewayException("No such event: " + eventId + " (test)", null, true, true);
        }
        return event;
    }

    /** Stripe reports {@code accountId} can take charges from now on. */
    public void enableCharges(String accountId) {
        chargesEnabled.add(accountId);
    }

    /** Stripe holds {@code eventJson} under {@code eventId} on {@code account}. */
    public void putEvent(String account, String eventId, String eventJson) {
        events.put(account + "/" + eventId, eventJson);
    }

    public void failAll(boolean fail) {
        unreachable.set(fail);
    }

    /** Stripe answers, and refuses every new account. */
    public void refuseAccounts(boolean refuse) {
        refusing.set(refuse);
    }

    public List<CreatedAccount> created() {
        return List.copyOf(created);
    }

    /** Each fetch as {@code account/eventId}, in order. */
    public List<String> fetches() {
        return List.copyOf(fetches);
    }

    private void failIfUnreachable() {
        if (unreachable.get()) {
            throw new ConnectGatewayException("Stripe is unreachable (test)", null, false, false);
        }
    }

    public void reset() {
        created.clear();
        accountsByKey.clear();
        chargesEnabled.clear();
        events.clear();
        fetches.clear();
        unreachable.set(false);
        refusing.set(false);
        refusedKeys.clear();
    }
}

package com.bjjeire.api.testsupport;

import com.bjjeire.api.billing.LedgerEvent;
import com.bjjeire.api.billing.Payment;
import com.bjjeire.api.billing.PaymentProcessor;
import com.bjjeire.api.billing.StripeLedgerEvents;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import tools.jackson.databind.JsonNode;

/**
 * Stands in for Stripe in gym billing's integration tests: records every call and answers with Stripe-shaped ids.
 * Events are read by the real {@link StripeLedgerEvents}, so a test confirms a payment the way Stripe would: by an
 * event the Connect door fetches by id.
 */
public class RecordingPaymentProcessor implements PaymentProcessor {
    private final List<CustomerRequest> customers = new CopyOnWriteArrayList<>();
    private final List<SetupRequest> setups = new CopyOnWriteArrayList<>();
    private final java.util.concurrent.atomic.AtomicReference<Runnable> duringNextCharge =
            new java.util.concurrent.atomic.AtomicReference<>();
    private final Map<String, String> savedMethods = new java.util.concurrent.ConcurrentHashMap<>();
    private final List<ChargeRequest> charges = new CopyOnWriteArrayList<>();
    private final List<HostedPaymentRequest> hostedPayments = new CopyOnWriteArrayList<>();
    private final List<RefundRequest> refunds = new CopyOnWriteArrayList<>();
    private final List<InPersonRequest> inPersonPayments = new CopyOnWriteArrayList<>();
    private final Map<String, String> inPersonRefs = new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Set<String> paidAtReader = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final Queue<ChargeResult> nextOutcomes = new ConcurrentLinkedQueue<>();
    private final AtomicInteger sequence = new AtomicInteger();
    private volatile ChargeResult.Outcome defaultOutcome = ChargeResult.Outcome.PROCESSING;

    @Override
    public String name() {
        return Payment.STRIPE;
    }

    @Override
    public String createCustomer(CustomerRequest request) {
        customers.add(request);
        return "cus_test_" + sequence.incrementAndGet();
    }

    @Override
    public HostedSession setupPaymentMethod(SetupRequest request) {
        setups.add(request);
        String id = "cs_test_setup_" + sequence.incrementAndGet();
        return new HostedSession(id, "https://checkout.stripe.test/c/setup/" + id);
    }

    @Override
    public ChargeResult chargeOffSession(ChargeRequest request) {
        charges.add(request);
        Runnable during = duringNextCharge.getAndSet(null);
        if (during != null) {
            during.run();
        }
        String ref = "pi_test_" + sequence.incrementAndGet();
        ChargeResult scripted = nextOutcomes.poll();
        if (scripted != null) {
            return new ChargeResult(scripted.outcome(), ref, scripted.failureCode());
        }
        return new ChargeResult(
                defaultOutcome, ref, defaultOutcome == ChargeResult.Outcome.FAILED ? "card_declined" : null);
    }

    @Override
    public HostedSession startHostedPayment(HostedPaymentRequest request) {
        hostedPayments.add(request);
        String id = "cs_test_pay_" + sequence.incrementAndGet();
        return new HostedSession(id, "https://checkout.stripe.test/c/pay/" + id);
    }

    @Override
    public ReaderInfo readReader(String readerRef, com.bjjeire.api.common.PaymentRoute route) {
        if (!readerRef.startsWith("tmr_")) {
            throw new ProcessorException("No such reader " + readerRef, null);
        }
        return new ReaderInfo(readerRef, "Simulated reader", "simulated_wisepos_e");
    }

    @Override
    public String startInPersonPayment(InPersonRequest request) {
        inPersonPayments.add(request);
        String ref = "pi_desk_" + request.paymentId();
        inPersonRefs.put(request.paymentId(), ref);
        return ref;
    }

    @Override
    public boolean cancelInPersonPayment(
            String readerRef, String processorRef, com.bjjeire.api.common.PaymentRoute route) {
        return !paidAtReader.contains(processorRef);
    }

    /** The reader took the card for {@code processorRef}, so a cancel comes too late. */
    public void paidAtReader(String processorRef) {
        paidAtReader.add(processorRef);
    }

    public List<InPersonRequest> inPersonPayments() {
        return List.copyOf(inPersonPayments);
    }

    @Override
    public RefundResult refund(RefundRequest request) {
        refunds.add(request);
        return new RefundResult("re_test_" + sequence.incrementAndGet(), RefundResult.SUCCEEDED);
    }

    @Override
    public Optional<LedgerEvent> interpret(JsonNode event) {
        return StripeLedgerEvents.interpret(event, savedMethods::get);
    }

    /** What the processor answers when asked which kind of method {@code methodRef} is. */
    public void savedMethod(String methodRef, String method) {
        savedMethods.put(methodRef, method);
    }

    /** Runs {@code action} while the next charge is with the processor, to race it deterministically. */
    public void duringNextCharge(Runnable action) {
        duringNextCharge.set(action);
    }

    /** The next charge answers with {@code outcome}; later charges fall back to the default. */
    public void scriptCharge(ChargeResult.Outcome outcome, String failureCode) {
        nextOutcomes.add(new ChargeResult(outcome, null, failureCode));
    }

    /** Every unscripted charge answers with {@code outcome}. */
    public void chargesAnswer(ChargeResult.Outcome outcome) {
        defaultOutcome = outcome;
    }

    public List<CustomerRequest> customers() {
        return List.copyOf(customers);
    }

    public List<SetupRequest> setups() {
        return List.copyOf(setups);
    }

    public List<ChargeRequest> charges() {
        return List.copyOf(charges);
    }

    public List<HostedPaymentRequest> hostedPayments() {
        return List.copyOf(hostedPayments);
    }

    public List<RefundRequest> refunds() {
        return List.copyOf(refunds);
    }

    public void reset() {
        customers.clear();
        setups.clear();
        savedMethods.clear();
        duringNextCharge.set(null);
        charges.clear();
        hostedPayments.clear();
        refunds.clear();
        inPersonPayments.clear();
        inPersonRefs.clear();
        paidAtReader.clear();
        nextOutcomes.clear();
        defaultOutcome = ChargeResult.Outcome.PROCESSING;
    }
}

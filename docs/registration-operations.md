# BJJ Éire competition sign-ups: signals, alerts and switching on

What to watch once the `Competitions` flag is on, and what must exist
before it is. The behaviour is in
[specs/features/competitions.md](../specs/features/competitions.md). Payments
are covered by [ADR-0013](adr/0013-stripe-hosted-checkout-and-webhooks.md), and
running Stripe locally by [stripe-local.md](stripe-local.md).

## Metrics

Every counter is a Micrometer meter. The names below are their Prometheus
form: Micrometer changes the dots to underscores and adds `_total`.

**How they reach Prometheus.** The API serves every meter as Prometheus text
at `/metrics` with no token, **only on its metrics port** (`METRICS_PORT`,
9464; `config/MetricsPortConfig`). The API port, which the public route
forwards every path to, never serves the meters, however the path is written
(the controller checks the port, not the path), and the metrics port answers
nothing else. `/metrics` is left out of the published API description. The `bjj-api` ServiceMonitor in `bjj-platform-gitops`
(`kubernetes/apps/base/bjj-platform/app/servicemonitor.yaml`) scrapes the Service
port named `metrics` every 30 seconds in staging and production. The dev
overlay deletes it. The `bjj-platform-deploy` chart must declare that port: a
container port and a Service port `metrics` → 9464. Until it does, the
ServiceMonitor matches no Service port, so Prometheus shows no `bjj-api` target
at all and no meter is scraped. Until 2026-11-17, `/metrics` answered 200 with an empty page, because it
asked the scrape for an empty set of names, which matches nothing. So no API
meter reached Prometheus before that fix (`web/OperationalEndpointIT`). The
mesh lets Prometheus reach the pod: `allow-observability-to-bjj-platform-app` in
`istio-system/policy/ambient-authorization-policies.yaml` allows the
`observability` namespace. Confirm the target is up in Prometheus before
relying on the alerts.

**`/metrics` must not be reachable from outside the cluster.** Keep port 9464
off every `HTTPRoute` and gateway listener. `web/OperationalEndpointIT`
proves the API port refuses `/metrics`.

Every series also carries `tenant`, the organisation slug.

| Prometheus name | Counts | Code |
|---|---|---|
| `registration_signup_started_total` | sign-ups that took a place and went to Stripe Checkout | `RegistrationServiceImpl.create` |
| `registration_signup_confirmed_total` | sign-ups the payment webhook confirmed, late payments included | `RegistrationServiceImpl.afterConfirmed` |
| `registration_signup_expired_total` | unpaid holds that ended and gave their place back (expiry webhook, hold sweep, competition cancelled) | `RegistrationServiceImpl.expire` |
| `registration_refund_requested_total` | refunds asked of Stripe, retries included | `CancellationServiceImpl.issueRefund`, `RegistrationServiceImpl.refundLatePayment` |
| `registration_refund_succeeded_total` | refunds recorded as completed, at once or by the `refund.updated` webhook | same, plus `CancellationServiceImpl.onRefundUpdated` |
| `registration_refund_failures_total` | refunds Stripe refused, reported failed, or could not be reached for | `RegistrationMetrics.refundFailed` |
| `registration_payment_unconfirmed_total` | holds Stripe reports as paid (or could not report on for a day) with no confirming webhook | `RegistrationServiceImpl.alertUnconfirmedPayment` |
| `registration_webhook_rejected_total{reason}` | webhook deliveries refused before any change: `unconfigured` (503), `signature` (400), `malformed` (400) | `StripeWebhookServiceImpl` |
| `registration_mail_failures_total` | mails still unsent after three attempts | `RegistrationMailSender` |
| `account_identity_deletion_failures_total` | account deletions the identity directory (Graph) did not complete | `AccountServiceImpl` |

Two kinds of counter:

- **Outcomes** count once per sign-up. A Stripe event that arrives twice
  counts once, because each increments only after its guarded save changed
  the sign-up: `signup_confirmed`, `signup_expired`, `refund_succeeded`,
  `payment_unconfirmed`. `signup_started` increments after the sign-up and its
  checkout are saved.
- **Attempts** count every try, Stripe's retries included:
  `refund_requested` increments before each call to Stripe; `refund_failures`
  increments on every refusal, so a late-payment refund that Stripe keeps
  refusing counts again on each webhook retry; `webhook_rejected` counts every
  refused delivery, and Stripe retries 400 and 503. Alert on any increase,
  not on a total.

## Logs

Every step logs one line with the sign-up id. These are `INFO` unless marked:
`Sign-up … started`, `… confirmed`, `… expired unpaid`, `… cancelled by …`,
`Late payment … refunded in full` (`WARN`), `Stripe webhook rejected: …`
(`WARN`) and `Stripe webhook refused: STRIPE_WEBHOOK_SECRET is blank or a
placeholder` (`ERROR`). A line that starts with `ALERT`
(`ERROR`) needs a person: a failed refund, a paid sign-up with no webhook, or
a result whose undo was refused three times. Card details never reach the
API, so no log line contains them. The sign-up code logs ids, not email
addresses or competitor names. One exception: when a mail fails, the line
includes the SMTP server's error message, and that can name the recipient.

## Alerts

Two alerts need the organiser on the same day. Three more show something is
misconfigured. The same rules are deployed in `bjj-platform-gitops`
(`kubernetes/apps/base/bjj-platform/app/prometheusrule.yaml`). Each one keeps the
`tenant` label from the series, so one organisation's alert does not describe
another's. Dev deletes that `PrometheusRule` while observability is off.

```yaml
apiVersion: monitoring.coreos.com/v1
kind: PrometheusRule
metadata:
  name: bjj-platform-registration-rules
spec:
  groups:
    - name: bjj-platform-registration
      rules:
        # A competitor is owed money that Stripe has not returned.
        - alert: BjjEireRefundFailed
          expr: sum by (tenant) (increase(registration_refund_failures_total[15m])) > 0
          labels:
            severity: critical
            tenant: "{{ $labels.tenant }}"
          annotations:
            summary: A refund failed and must be resolved by hand
            description: >-
              Find the ALERT log line for the sign-up id. The organiser's sign-up list shows
              "Refund pending". Retry from the cancelled competition, or refund in the Stripe dashboard.
        # Money was taken, but the sign-up was never confirmed.
        - alert: BjjEirePaymentUnconfirmed
          expr: sum by (tenant) (increase(registration_payment_unconfirmed_total[15m])) > 0
          labels:
            severity: critical
            tenant: "{{ $labels.tenant }}"
          annotations:
            summary: Stripe took a payment that no webhook confirmed
            description: >-
              Check the webhook endpoint in the Stripe dashboard, then resend the event
              (docs/stripe-local.md § A payment that was never confirmed). The place stays held.
        - alert: BjjEireWebhookRejected
          expr: sum by (tenant) (increase(registration_webhook_rejected_total[15m])) > 5
          labels:
            severity: warning
            tenant: "{{ $labels.tenant }}"
          annotations:
            summary: Stripe webhook deliveries are being refused
            description: >-
              reason="unconfigured": STRIPE_WEBHOOK_SECRET is blank or a placeholder.
              reason="signature": the secret does not match the endpoint registered in Stripe, or someone else
              is calling the route. Payments are not confirmed while this lasts.
        - alert: BjjEireMailFailing
          expr: sum by (tenant) (increase(registration_mail_failures_total[30m])) > 0
          labels:
            severity: warning
            tenant: "{{ $labels.tenant }}"
          annotations:
            summary: Sign-up mail is not being delivered
            description: Check the SMTP relay and its ServiceEntry. Sign-ups are unaffected; competitors miss mail.
        - alert: BjjEireIdentityDeletionFailed
          expr: sum by (tenant) (increase(account_identity_deletion_failures_total[1h])) > 0
          labels:
            severity: warning
            tenant: "{{ $labels.tenant }}"
          annotations:
            summary: A deleted account is still in the competitor tenant
            description: >-
              The API already refuses the account. Delete the user in the tenant by hand, then check the
              Graph credentials and permission.
```

A health check that needs no alert: `registration_signup_started_total` keeps
rising while `registration_signup_confirmed_total` stays flat. That means
checkouts are opened but none are confirmed. Read the Stripe dashboard's
webhook attempts before anything else.

## Before the flag goes on in a cluster

These are done outside this repository. Do them in this order (research R15).
Each must be in place before the next starts.

1. **Competitor tenant** (T001): the external tenant, the SPA and API app
   registrations in `bjj-platform-terraform-azurerm-aks`
   (`main.app-registrations.tf`), and the Graph permission to delete users
   (T009). Then the `VITE_APP_COMPETITOR_*` build arguments in CI; they are
   baked into the image (ADR-0006).
2. **Key Vault secrets**: apply the terraform so that the four
   `bjj-api-competitor-*` and `bjj-api-stripe-*` secrets hold real values. They
   are placeholders today.
3. **Chart** (`bjj-platform-deploy`): the API chart takes the Stripe values from a
   Kubernetes secret by reference, and the mail settings (`SPRING_MAIL_*`,
   `MAIL_FROM`, `STRIPE_SUCCESS_URL_BASE`) from values. It also declares the
   metrics port: a container port and a Service port named `metrics` → 9464, which
   the `bjj-api` ServiceMonitor already targets.
4. **GitOps** (`bjj-platform-gitops`): an `ExternalSecret` for the four names in
   `kubernetes/apps/base/bjj-platform/app/externalsecrets.yaml` and the preview
   copies, the Helm release mapping, and `ServiceEntry` resources in
   `kubernetes/apps/base/istio-egress/config/service-entries.yaml` for
   `api.stripe.com`, the competitor tenant's sign-in host,
   `graph.microsoft.com` and the SMTP relay. Check the `bjj-api` target is up in Prometheus (see [Metrics](#metrics)), then add the `PrometheusRule` above.
5. **Stripe**: register the webhook endpoint
   `https://<api host>/api/v1/registration/stripe-webhook` for
   `checkout.session.completed`, `checkout.session.async_payment_succeeded`,
   `checkout.session.expired`, `checkout.session.async_payment_failed`,
   `refund.created`, `refund.updated` and `refund.failed`, and put its signing
   secret in Key Vault. Use test keys in previews and live keys in production
   only.
6. **Content**: the privacy notice and the terms of entry, including the
   liability waiver. The owner supplies the wording (FR-012).
7. **Preview run**: in a preview with Stripe test mode, run the seven manual
   scenarios in
   [quickstart.md](../specs/001-tournament-registration/quickstart.md) (T112),
   the load check (T110), and the `bjj-platform-tests` competitions suite.
8. **Switch on**: `FEATURE_COMPETITIONS=true` for the API.

# Architecture: once-only scheduled work

The practice in [spec.md](spec.md), drawn on the estate in [ADR-0022](../../docs/adr/0022-namespace-and-database-per-organisation.md) and [ADR-0021](../../docs/adr/0021-control-plane-second-deployable.md). BJJ Éire is the first organisation (`org-bjjeire`). A second organisation is shown so the boundary is visible. Nothing in this diagram is a new service for clean-ups.

## Estate

```mermaid
flowchart TB
  visitor["Visitor or athlete"]
  cf["Cloudflare<br/>DNS, CDN, WAF"]
  gitops["bjjeire-gitops<br/>Flux reconciles one HelmRelease per organisation"]

  subgraph region ["AKS, one cluster per region"]
    ingress["Istio ingress"]

    subgraph platform ["namespace platform, EU only"]
      control["Control plane<br/>registry, plans, provisioning<br/>no member, sign-up or order data"]
    end

    subgraph orgA ["namespace org-bjjeire"]
      feA["Frontend copies<br/>one image, runtime config"]
      apiA1["API copy A<br/>same image, sweeps armed"]
      apiA2["API copy B<br/>same image, sweeps armed"]
    end

    subgraph orgB ["namespace org-other"]
      apiB["API copies<br/>own sweeps"]
    end

    subgraph mongo ["Percona MongoDB, one replica set per region"]
      dbA[("database org_bjjeire<br/>sign-ups, orders, accounts<br/>shedLock claim<br/>event hand-off")]
      dbB[("database org_other<br/>own claim, own data")]
    end

    vault["Key Vault<br/>External Secrets<br/>one database user per organisation"]
    blob["Blob storage<br/>Percona backups, per database"]
    prom["Prometheus<br/>scrapes GET /metrics<br/>series labelled with the organisation"]
  end

  stripe["Stripe"]
  mail["Mail provider"]
  issuers["Identity issuers"]

  visitor --> cf --> ingress
  ingress --> feA
  ingress --> apiA1
  ingress --> apiA2
  feA --> apiA1
  feA --> apiA2

  gitops --> orgA
  gitops --> orgB
  control -.->|"writes the tenant inputs"| gitops

  vault --> orgA
  vault --> orgB
  apiA1 --> dbA
  apiA2 --> dbA
  apiB --> dbB
  dbA --> blob
  dbB --> blob

  apiA1 --> stripe
  apiA1 --> mail
  apiA1 --> issuers
  apiA2 --> stripe
  apiB --> stripe

  apiA1 -.-> prom
  apiA2 -.-> prom
  apiB -.-> prom
```

Network policy on each organisation namespace is default-deny. Egress from the API copies is only to that region's MongoDB, Stripe, the mail provider and the identity issuers. Istio refuses cross-namespace traffic except from the ingress gateway and the platform namespace. The control plane never opens an organisation database. A query never filters by organisation, because the process is started with one database user's credentials.

## A clean-up falling due

Every API copy arms the same clocks. The claim is one document in that organisation's `shedLock` collection. The copy that takes the claim does the work. The other copy returns without calling Stripe or the mail provider.

```mermaid
sequenceDiagram
  participant CopyA as API copy A
  participant CopyB as API copy B
  participant Claim as shedLock in org_bjjeire
  participant Data as sign-ups and orders
  participant Outside as Stripe or mail

  Note over CopyA, CopyB: The same clean-up falls due on every copy
  CopyA->>Claim: Claim this clean-up until its deadline
  CopyB->>Claim: Claim this clean-up until its deadline
  Claim-->>CopyA: Granted
  Claim-->>CopyB: Already held
  CopyA->>Data: One guarded update
  CopyA->>Outside: One lookup, or one mail when the clean-up sends mail
  CopyB-->>CopyB: Skip
  Note over CopyA, Claim: If copy A stops, the claim expires. Copy B may finish the same clean-up. The update and the mail stay safe to repeat, so the person still sees one outcome.
```

The event hand-off is a different collection in the same database (`event_publication`). A confirmed payment is recorded there and retried until handled. It is not a clean-up claim, and it is not a broker. One copy resubmits overdue events; a delivery that already started can still overlap, and the listener stays safe to run twice.

## Deliberately absent

| Not deployed | Why it stays off this diagram |
|---|---|
| Shared cache used as a lock | No cache is run for these organisations. A claim that disappears on failover, or a cache shared by every organisation, breaks the isolation above. |
| Message bus for clean-ups | The clocks are a few repeating clean-ups, not a stream of tasks. Events already travel by the hand-off in the organisation database. |
| A lock service in the platform namespace | One organisation's stuck claim would then sit on a service the others need. The claim stays in `org_<slug>`. |

A bus or a cache can be added later for a real queue of independent tasks. That is a separate decision, and it is not required to run a second copy or a second organisation.

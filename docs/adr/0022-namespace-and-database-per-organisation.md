# ADR-0022: A namespace per organisation on a regional cluster, a database per organisation on a regional replica set

- **Status:** Accepted (2026-12-04, #330); the estate it describes is not built yet
- **Applied in spec 007 (2026-12-30):** the application half only. The API stays single-tenant and no query filters by organisation; `locationId` scopes records inside one organisation. The per-organisation namespaces, the tenants ResourceSet and the Percona replica set wait for the control-plane sub-record.
- **Date:** 2026-12-04
- **Applies to:** `bjj-platform-gitops` (a `bjj-eire-tenants` ResourceSet, `apps/base/percona-mongodb`), `bjj-platform-terraform-azurerm-aks` (AKS tier, a `tenants` node pool, PBM Blob containers, Key Vault), `bjj-platform-deploy` (the `bjj-eire` chart without its MongoDB subchart for tenants); [specs/005-bjj-gym-platform/](../../specs/005-bjj-gym-platform/spec.md) research R2, R3, R15. Replaces the `bjj-mongodb` subchart for tenants. Amends the constitution's cloud section (amendment 1.5.0).

## Context

The owner chose isolation per gym (spec 005, Q1): its own environment and its
own data store, on one shared cluster, because a cluster per gym would cost more
each month than a plan charges.

What the estate has today, read from the sibling repositories (the clusters
themselves are torn down while the platform is built):

- one AKS cluster per environment in Sweden Central, on the **Free** tier
  (`aks_sku_tier` default), with one user pool `apps` of `Standard_D2ps_v6`,
  1–3 nodes;
- MongoDB as the `bjj-mongodb` subchart of the `bjj-eire` release: a
  single-node replica set, no high availability, and backups that restore the
  whole disk;
- a Flux Operator `ResourceSet` and `ResourceSetInputProvider` that already
  create a namespace, quota, limit range and HelmRelease per preview
  environment (`apps/base/bjj-eire-preview`).

## Decision

**One production cluster per region, a namespace per organisation in it, and one
MongoDB replica set per region holding one database per organisation.**

- **Environment.** Each organisation gets a namespace `org-<slug>` with a
  `ResourceQuota` and `LimitRange` sized by its plan, a default-deny
  `NetworkPolicy` (egress only to the region's MongoDB, Stripe, the mail
  provider and the identity issuers), an Istio `AuthorizationPolicy` that denies
  cross-namespace traffic except from the ingress gateway and the platform
  namespace, and its own HelmRelease of the `bjj-eire` chart without the
  MongoDB subchart.
- **Rendering.** A `ResourceSet` named `bjj-eire-tenants` renders all of that
  from one `ResourceSetInputProvider` per organisation, the same pattern as
  `bjj-eire-previews`, without the preview TTL janitor. The control plane
  (ADR-0021) writes the inputs.
- **Data.** Each region runs a 3-member replica set across availability zones,
  managed by the Percona Operator for MongoDB, with Percona Backup for MongoDB
  writing to the region's Blob storage, point-in-time recovery on. Each
  organisation gets a database `org_<slug>` and a user whose only role is
  `readWrite` on that database, with credentials in the region's Key Vault
  synced by External Secrets.
- **What "separate data store" means.** A separate database with its own
  credentials and backups on a shared replica set. A dedicated replica set for a
  large chain is an operator action (a connection-string change), not a plan
  feature at launch.
- **Cluster capacity.** The Standard AKS tier and a `tenants` node pool per
  region (D4ps_v6, 2–10 nodes).

## Consequences

- The application code stays single-tenant: a request never works out which
  organisation it belongs to, and no query filters by tenant. Isolation is
  enforced by the namespace, the network policies and database credentials
  (spec SC-002).
- One organisation's data can be restored alone (PBM selective restore), and a
  faulty organisation is contained by its quota (SC-003).
- Memory stays roughly flat as organisations grow, because the database tier is
  shared; the per-organisation cost is its pods.
- MongoDB stays a replica set, which ADR-0017's transactions need.
- Running a database operator is new work for the owner, and the Free tier no
  longer fits. If the operator proves too costly to run, MongoDB Atlas is the
  fallback, and needs its own ADR.
- Removing the network or database isolation and filtering by an organisation
  id instead would make every query responsible for not leaking data.

## Alternatives considered

- **A cluster per organisation.** Rejected by the owner: about €150–300 a month
  each, slow to create, and N upgrades.
- **vCluster per organisation.** Stronger isolation, more moving parts, not
  needed while every tenant runs our code.
- **One shared app with a tenant id on every row.** Rejected by the owner.
- **A MongoDB StatefulSet per organisation.** About 1 Gi of memory each before
  any data.
- **Cosmos DB for MongoDB.** Excluded by the constitution.

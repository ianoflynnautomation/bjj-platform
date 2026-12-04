# Contract: Tenant provisioning inputs (planned)

The control plane provisions or changes a tenant by applying one **Static `ResourceSetInputProvider`** to its region's cluster. A ResourceSet named `bjj-eire-tenants` in `bjjeire-gitops` (modelled on `apps/base/bjj-eire-preview/controller/resourceset.yaml`) renders that input into the tenant's resources. This input document is the contract between `bjjeire-platform` and `bjjeire-gitops`.

## Input provider

```yaml
apiVersion: fluxcd.controlplane.io/v1
kind: ResourceSetInputProvider
metadata:
  name: org-<slug>
  namespace: flux-system
  labels:
    bjjeire.io/tenant: "true"          # selector used by the ResourceSet
spec:
  type: Static
  defaultValues:
    slug: "<slug>"                      # ^[a-z0-9-]{3,40}$
    displayName: "<name>"
    state: "active"                     # active | suspended | closing
    ring: "2"                           # 0 | 1 | 2 → image tag from the overlay's ring tags
    pinTag: ""                          # set while pinUntil is in the future
    modules: "Competitions,Merch,Memberships"
    apiReplicas: "2"
    quotaCpu: "2"
    quotaMemory: "3Gi"
    paymentMode: "central"              # central | perLocation
    hostname: "<slug>.<platform domain>"
```

The control plane's workload identity may **only** create, patch and delete `ResourceSetInputProvider` objects labelled `bjjeire.io/tenant=true` in `flux-system`. It needs no other cluster rights.

## What the ResourceSet renders for each input

| Step | Resources |
|---|---|
| namespace | `Namespace org-<slug>` (labels: `bjjeire.io/tenant=<slug>`, `istio.io/dataplane-mode: ambient`, `gateway-access: "true"`, pod security baseline/restricted), `ResourceQuota`, `LimitRange` |
| isolation | `NetworkPolicy` (default deny; egress to the region's Mongo, DNS, the Istio egress gateway), Istio `AuthorizationPolicy` (allow from the ingress gateway, and from the `bjj-platform` service account to `/internal/*` only) |
| secrets | `ExternalSecret`s from the regional Key Vault: `mongo-org-<slug>` (connection string scoped to `org_<slug>`), `staff-issuer-key-<slug>`, `platform-service-token-<slug>`, the mail provider's key |
| database | `Job db-bootstrap-<slug>` (idempotent): create database `org_<slug>` and user `org_<slug>` with `readWrite@org_<slug>`, and indexes via the API's `MongoIndexInitializer` on first start |
| app | A `HelmRelease bjj-eire` with `bjj-mongodb.enabled=false`, the image tag for the ring (or `pinTag`), `FEATURE_*` env from `modules`, `READ_ONLY_MODE_ENABLED` from `state`, runtime SPA config env, `HTTPRoute` on `hostname` (external-dns → the region's tunnel) |
| bootstrap | `Job owner-bootstrap-<slug>`: create the first owner `StaffLogin` from the sign-up and send the one-time sign-in link |

## Status reported back

The control plane watches the rendered HelmRelease's `Ready` condition and the two Jobs' completion. It records each as a `ProvisioningRun` step. Provisioning is **done** when the HelmRelease is Ready and `GET https://<hostname>/api/v1/featureflag` answers with the expected modules. Its target is under 10 minutes, inside SC-001's 15.

## Deletion

Removing the input provider makes the ResourceSet garbage-collect the namespace. The database is **not** dropped by Flux. The control plane drops it in the `closed` step, after the export window (R13), and the backups age out of PBM retention 30 days later.

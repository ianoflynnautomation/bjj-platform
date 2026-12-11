# Name map: Rename the platform's infrastructure to BJJ Platform

**Spec**: [spec.md](spec.md) · **Research**: [research.md](research.md)

No MongoDB document shape changes. The "entities" here are names. Every row is one rename that a pull request must make, together with every reference to it. `<env>` is `dev`, `stg` or `prod`, as the clusters spell it today.

## Azure and Entra (terraform; tfvars set by the owner)

| Old | New | How |
| --- | --- | --- |
| `rg-bjjeire-<env>-sdc-01` | `rg-bjj-platform-<env>-sdc-01` | tfvars `resource_group_name`; replaced (R2) |
| `aks-bjjeire-<env>-sdc-01` | `aks-bjj-platform-<env>-sdc-01` | tfvars `aks_cluster_name`; replaced. NSG, oauth2-proxy app display name and private-DNS link names follow it |
| Key Vault (tfvars `kv_name`) | `kv-bjjplatform-<env>-sdc` | tfvars; at most 24 characters (R3) |
| images storage (tfvars) | `stbjjplatformimg<env>01` | tfvars; check that the name is free |
| atest history storage (tfvars) | `stbjjplatformatest<env>01` | tfvars; dev only today. Run history is not kept (ADR-0005: advisory) |
| `stbjjeiresharedswn01` (state) | `stbjjplatformsharedswn01` | last step, `-migrate-state` (R9) |
| `uami-bjjeire-api-*`, `uami-bjjeire-seeder-*` | `uami-bjj-platform-api-*`, `uami-bjj-platform-seeder-*` | variable defaults |
| `fic-bjjeire-api`, `fic-bjjeire-seeder`, `fic-gha-prenv-bjjeire-*` | `fic-bjj-platform-api`, `fic-bjj-platform-seeder`, `fic-gha-prenv-bjj-platform-*` | locals |
| subject `system:serviceaccount:bjjeire:bjjeire-api` (and seeder) | `system:serviceaccount:bjj-platform-app:bjj-platform-api` (and seeder) | locals; fixes R4.1 |
| Cloudflare name prefixes `bjjeire-`, `bjjeire-tests-` | `bjj-platform-`, `bjj-platform-tests-` | variable defaults; tunnel replaced, hostnames unchanged |
| app registration display names `bjjeire-{api,spa,tests}-<env>` | `bjj-platform-{api,spa,tests}-<env>` | changed in place. **Identifier URIs `api://bjjeire-*` unchanged** |
| `module.bjjeire_app_registrations`, `modules/bjjeire-app-registrations` | `module.bjj_platform_app_registrations`, `modules/bjj-platform-app-registrations` | `moved` block (R3) |
| outputs `bjjeire_{api_client_id,spa_client_id,api_audience,spa_msal_tenant_id,tests_client_id,tests_client_secret}`, `bjjeire_{api,seeder}_identity_client_id`, `bjjeire_cloudflare_tests_service_token_client_{id,secret}`, `bjjeire_pw_test_user_{upn,password}` | `bjj_platform_*` | tests repo `refresh-env.sh` follows (all eight it reads); the app repo's `docs/acceptance-ci-debug.md` follows (slice 4); the flux-bootstrap repo follows if it reads the identity client ids by output name |
| tfvars `gha_pr_env_app_repo`, tests repo name | `bjj-platform`, `bjj-platform-tests` | fixes R4.2 |

## Flux, Kubernetes and gitops paths

| Old | New |
| --- | --- |
| `kubernetes/clusters/aks-bjjeire-<env>-sdc-01/` | `kubernetes/clusters/aks-bjj-platform-<env>-sdc-01/` (also the flux-bootstrap repo's sync path) |
| `kubernetes/apps/overlays/aks-bjjeire-<env>-sdc-01/` | `kubernetes/apps/overlays/aks-bjj-platform-<env>-sdc-01/` |
| `kubernetes/apps/base/bjj-eire/`, `…/bjj-eire-preview/` | `kubernetes/apps/base/bjj-platform/`, `…/bjj-platform-preview/` |
| overlay subfolders `…/bjj-eire/` | `…/bjj-platform/` |
| namespace `bjjeire-app` | `bjj-platform-app` |
| Kustomization, HelmRelease and OCIRepository `bjj-eire`; `bjj-eire-image-automation`; `bjj-eire-preview` | `bjj-platform`, `bjj-platform-image-automation`, `bjj-platform-preview` |
| ResourceSet `bjj-eire-previews`, input provider `bjj-eire-prs`, values ConfigMap `bjj-eire-ephemeral-values`, receiver `bjj-eire-preview-oidc` | `bjj-platform-previews`, `bjj-platform-prs`, `bjj-platform-ephemeral-values`, `bjj-platform-preview-oidc` |
| ServiceAccounts `bjjeire-api`, `bjjeire-seeder` | `bjj-platform-api`, `bjj-platform-seeder` |
| seeder pod label `app.kubernetes.io/name: bjjeire-seeder` (set by the deploy chart's `seeder-job.yaml`) | `bjj-platform-seeder`, in the same change as the selectors that read it: `base/bjj-platform/app/networkpolicy.yaml` (MongoDB ingress, seeder egress), the preview `controller/resourceset.yaml` and `sha-env/manifests.yaml` |
| ImagePolicies and ImageRepositories `bjjeire-{api,frontend,seeder}`; setter markers `bjjeire-app:bjjeire-*:tag` | `bjj-platform-{api,frontend,seeder}`; `bjj-platform-app:bjj-platform-*:tag` |
| NetworkPolicies `allow-ingress-to-bjjeire-app`, `allow-bjjeire-app-internal` | `allow-ingress-to-bjj-platform-app`, `allow-bjj-platform-app-internal` |
| labels and annotations `bjjeire.io/{ephemeral,sha-env,env-id,preview}` | `bjj-platform.io/…` (Kyverno policies, the ResourceSet, the sha-env manifests) |
| ARC runner releases `gha-runner-scale-set-bjjeire`, `…-bjjeire-tests` (files `helmrelease-bjjeire*.yaml`) | `…-bjj-platform`, `…-bjj-platform-tests`. The `runnerScaleSetName` values (`runs-on` labels) do not change |
| service address `bjj-api.bjjeire-app.svc.cluster.local` | `bjj-api.bjj-platform-app.svc.cluster.local` |
| PrometheusRule, GrafanaDashboard and alert names containing `bjjeire` or `bjj-eire` | `bjj-platform` form |
| docs `docs/bjj-eire.md`, `docs/bjj-eire-preview.md` | `docs/bjj-platform.md`, `docs/bjj-platform-preview.md` |

## MongoDB

| Old | New | How |
| --- | --- | --- |
| `bjjeire_dev`, `bjjeire_stg`, `bjjeire_prod`, `bjjeire_preview` | `bjj_platform_dev`, `bjj_platform_stg`, `bjj_platform_prod`, `bjj_platform_preview` | values: the seeder, `bjj-mongodb` and `bjj-api` keys must agree. Reseeded, not migrated |
| collection names | **unchanged** | spec 007 R2 keeps `BjjEireCompetition*` until a later record |

## Helm (deploy)

| Old | New |
| --- | --- |
| folders `bjj-eire/`, `bjj-eire-{api,web,mongodb}/`, `manifests/bjj-eire-*` | `bjj-platform/`, `bjj-platform-{api,web,mongodb}/`, `manifests/bjj-platform-*` |
| umbrella chart `bjj-eire`, published as `oci://ghcr.io/ianoflynnautomation/bjj-eire` | `bjj-platform`, `oci://ghcr.io/ianoflynnautomation/bjj-platform` (first release 0.3.0) |
| subcharts `bjj-api`, `bjj-frontend`, `bjj-mongodb` | unchanged |
| release-please package keys `bjj-eire*/artifact` | `bjj-platform*/artifact`, versions kept |
| script defaults: namespace `bjjeire-app`, release `bjj-eire`; dev container volumes `bjj-eire-*`; kind cluster `bjj-eire` | `bjj-platform-app`, `bjj-platform`, `bjj-platform-*`, `bjj-platform` |
| `observability/manifests/bjjeire-tests-dashboard.yaml` | `bjj-platform-tests-dashboard.yaml` |

## App settings

See [contracts/settings.md](contracts/settings.md).

## Tests repo

| Old | New |
| --- | --- |
| package `bjjeire.web.systemtests` and its description | `bjj-platform.web.systemtests`, "BJJ Platform acceptance tests" |
| `acceptance.bjjeire.test` | `acceptance.bjj-platform.test` (also in the app's `seeder/data-test/**`) |
| `bjjEireCompetition*` identifiers, `bjjeire-competition*.ts` files, `competitions-bjjeire*.spec.ts` | `competition*` (FR-013) |
| tag `@bjjeire-competitions-on` | `@competitions-on` |
| setting `BJJEIRE_COMPETITIONS_FLAG` | `COMPETITIONS_FLAG` |
| `tf_out bjjeire_*` | `tf_out bjj_platform_*` |

## Kept (keep list, FR-006)

- **The BJJ Éire organisation's values**: slug `bjjeire`, name "BJJ Éire", `bjjeire.com` and every subdomain, `info@bjjeire.com`, and the mail sender.
- **Outside systems**: the `MyBjjEire` GitHub team, the `bjjeire` GitHub App and its key file `bjjeire.private-key.pem` (terraform `variables.identity.tf`, `main.github-actions.tf`, `docs/runbooks/setup.md`; kept until the owner renames the App), the `bjjeire/requirements` GitLab project, and the Entra identifier URIs `api://bjjeire-*`. The module builds the API audience from its display name today, so T023 decouples them first.
- **Repositories outside this rename**: `bjjeire-terraform-gitops-bootstrap`, formerly `bjjeire-terraform-gitops-flux-bootstrap` (owner's, not mounted).
- **Hand-made Entra groups**: `grp-bjjeire-aks-admins` and `grp-bjjeire-internal-users`. They are created outside terraform (`docs/runbooks/setup.md`) and named in tfvars. They are kept until the owner renames them in Entra and in tfvars.
- **This workspace**: clone folders (`/workspaces/bjjeire-*`) and `BJJ_EIRE_*_ROOT`.
- **App code names**: `com.bjjeire`, `BjjEire*` classes, `src/bjjeire-*`, `urn:bjjeire:*`, and the `BjjEireCompetition*` collections.
- **History**: changelogs, released tags, ADRs and closed design records.

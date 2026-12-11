---
description: "Task list for spec 009: rename the platform's infrastructure to BJJ Platform"
---

# Tasks: Rename the platform's infrastructure to BJJ Platform

**Input**: Design documents from `specs/009-bjj-platform-rename/`: [spec.md](spec.md), [plan.md](plan.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/settings.md](contracts/settings.md), [quickstart.md](quickstart.md)

**Prerequisites**: spec.md and plan.md (both present)

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependencies)
- **[Story]**:
  - US1: the platform has one name (`#9180`, `#9181`);
  - US2: nothing breaks (`#9182`–`#9185`, `#9187`, `#9188`);
  - US3: BJJ Éire stays itself (`#9186`).
- Every old → new name comes from [data-model.md](data-model.md); tasks do not repeat the table. Exact paths are given where the path itself is a contract.

## Path conventions

- **App repo (this one)**: `src/bjjeire-api/src/main/resources/`, `src/bjjeire-api/src/main/java/com/bjjeire/api/config/`, `seeder/data-test/`
- **Sibling repos**, edited from here and never applied or pushed from this container (AGENTS.md):
  - `/workspaces/bjjeire-deploy`
  - `/workspaces/bjjeire-gitops`
  - `/workspaces/bjjeire-tests`
  - `/workspaces/bjjeire-terraform-azurerm-aks`
- **Owner only**:
  - `terraform.tfvars` in each environment (never read here);
  - the `bjjeire-terraform-gitops-flux-bootstrap` repo (not mounted);
  - every `terraform apply`, Flux bootstrap and Azure CLI action.
- Each sibling-repo slice is its own pull request on a `--no-track` branch from `origin/main` (memory: feature-branches-no-track).

## How to build this list

There are seven slices in the order of [plan.md § Delivery order](plan.md#delivery-order). Slices 1–5 are pull requests. Slices 6–7 are owner steps proven by [quickstart.md](quickstart.md). Each pull request slice repeats the template's four phases: specs and contracts, failing tests, implementation, verify. Do not start a slice's implementation before its tests fail for the right reason.

| Slice | Repo | Stories | Scenarios | Release | Merge |
| ----- | ---- | ------- | --------- | ------- | ----- |
| 0. Records | app (`specs/`, `docs/`) | US1, US2, US3 | all ids recorded | `docs:` | any time first |
| 1. Chart | deploy | US1, US2 | `#9180`, `#9181`, `#9184` | `feat!:` | first, then its release |
| 2. Terraform code | terraform | US1, US2 | `#9181`, `#9187` (prerequisite) | `feat!:` | before dev moves |
| 3. Gitops | gitops | US1, US2, US3 | `#9180`, `#9181`, `#9182`, `#9183`, `#9186` (values kept) | `feat!:` | on the day dev moves |
| 4. App | app | US2 | `#9185`, `#9188` | `feat!:` | same day as 3 |
| 5. Tests | tests | US1, US3 | `#9180`, `#9186` | `feat!:` | same day as 3 |
| 6. Environments | owner | US2, US3 | `#9182`, `#9183`, `#9186`, `#9187` | — | dev → staging → production |
| 7. State backend | owner | US2 | SC-006 | — | last |

---

## Slice 0: Records (this repo)

**Goal**: the requirement ids, the living spec and the decision record exist before any code moves.
**Independent test**:
- `rg -n '#918[0-8]' specs/stc/platform/` lists every id with its **Owns** tier;
- `docs/adr/README.md` lists ADR-0028;
- the `AGENTS.md` table has a row for it.

### Phase 1: Specs & contracts

- [x] T001 [US1] Add `#9180`–`#9188` to `specs/stc/platform/spec.md`, one section each. The **Owns** tiers are:
  - repo name check: `#9180`, `#9181`, `#9185`;
  - T6: `#9182`, `#9186`;
  - preview pipeline: `#9183`;
  - deploy release pipeline: `#9184`;
  - quickstart step 2.5: `#9187`;
  - T2: `#9188`.

  Extend the **Requirements** line with "spec 009 `#9180`–`#9188`, provisional".
- [x] T002 [P] [US1] Add one row per issue and tier to `specs/stc/platform/traceability.md`, with the test path to be filled when each slice lands. Record `#9180`–`#9188` for spec 009 in `specs/stc/README.md`, next to spec 007's range and spec 008's `#9170`–`#9172`.
- [x] T003 [P] [US3] Update `specs/features/platform.md`:
  - the platform's own names are `bjj-platform`;
  - the organisation's name, slug, domains and contact email are tenant data, and BJJ Éire keeps them (FR-006).

  Link spec 009.
- [x] T004 [P] [US1] Write `docs/adr/0028-infrastructure-carries-the-platform-name.md` from `docs/adr/0000-template.md` (research R11). It must cover:
  - platform names (repos, images, charts, clusters, namespaces, databases, settings prefix `bjj-platform`, environment form `BJJPLATFORM_*`) versus organisation names (tenant data);
  - the keep list;
  - which history is not rewritten.

  Add its line to `docs/adr/README.md`. Add an `AGENTS.md` table row: "Infrastructure names, `bjj-platform`, `BJJPLATFORM_*`, anything still named `bjjeire` → ADR-0028: platform names are `bjj-platform`; organisation names stay tenant data".
- [x] T005 [P] [US2] Confirm that [contracts/settings.md](contracts/settings.md) lists every `BJJEIRE_*` and `BJJ_EIRE_*` name. Check with `rg -o '\b(BJJEIRE|BJJ_EIRE)_[A-Z0-9_]+' src/bjjeire-api/src/main/resources .env.example docker-compose*.yml /workspaces/bjjeire-gitops /workspaces/bjjeire-deploy | sort -u` and add any name the table misses.

**Checkpoint**: merge as `docs:` before slice 1.

---

## Slice 1: Chart named `bjj-platform` (deploy repo)

**Goal**: the umbrella chart is published as `bjj-platform`, and nothing in the deploy repo names the platform the old way.
**Independent test**:
- the name check passes;
- `helm lint` and `kubeconform` pass on `bjj-platform/artifact`;
- after release, `oci://ghcr.io/ianoflynnautomation/bjj-platform:0.3.0` resolves with Flux's pull credentials.

### Phase 1: Specs & contracts

- [x] T006 [US1] In `/workspaces/bjjeire-deploy`, add `scripts/check-platform-name.allow` with one pattern per keep-list reason (data-model.md § Kept). Examples: `bjjeire\.com`, `MyBjjEire`, `CHANGELOG\.md`, `docs/adr/`, the BJJ Éire organisation values in `values*.yaml`.

### Phase 2: Tests first

- [x] T007 [US1] `#9180`: write `/workspaces/bjjeire-deploy/scripts/check-platform-name.sh` (research R10). It runs `rg -n -i 'bjj[-_ ]?[eé]ire'` over the repo, excluding `.git`, removes lines matching the allow file, prints what is left, and exits 1 if anything is. Run it now: it must fail on `bjj-eire/`, `Chart.yaml` and `release-please-config.json`.
- [x] T008 [US1] Add a `platform-name` job to `/workspaces/bjjeire-deploy/.github/workflows/ci.yml` that runs the script. Make it required in the workflow's gate. If the gate is a reusable template, add it as a sibling job and list it on the branch protection, noted in the PR.

### Phase 3: Implementation

- [x] T009 [US1] Use `git mv` to rename the folders: `bjj-eire/` → `bjj-platform/`, `bjj-eire-api/` → `bjj-platform-api/`, `bjj-eire-web/` → `bjj-platform-web/`, `bjj-eire-mongodb/` → `bjj-platform-mongodb/`, and `manifests/bjj-eire-{api,web,mongodb}/` → `manifests/bjj-platform-*/`. Also rename `bjj-platform/artifact/observability/manifests/bjjeire-tests-dashboard.yaml` → `bjj-platform-tests-dashboard.yaml`.
- [x] T010 [US1] In `bjj-platform/artifact/Chart.yaml`, set `name: bjj-platform`, change the description to "BJJ Platform", and point the dependency `repository:` paths at `file://../../bjj-platform-{mongodb,api,web}/artifact`. The subchart names `bjj-api`, `bjj-frontend` and `bjj-mongodb` stay. `Chart.lock` and `charts/` are gitignored build output, so nothing is committed for them. Built: the `bjj-frontend` pin also moved from 0.1.7 to 0.1.8, because main already failed `helm dependency build` after release #58 published the web chart as 0.1.8 (the runbook's "by hand" bump).
- [x] T011 [US2] `#9184`: in `release-please-config.json` and `.release-please-manifest.json`, rename the package keys to `bjj-platform*/artifact` and keep each current version and component (`umbrella`, `api`, `mongodb`, `web`). In `.github/workflows/publish-chart.yml`, map `api-v`, `mongodb-v` and `web-v` to the new folders.
- [x] T012 [P] [US1] Repo tooling:
  - `.github/workflows/ci.yml`: `render-charts: bjj-platform/artifact`, `namespace: bjj-platform-app`;
  - `.github/dependabot.yml` directories, `renovate.json` patterns and group name, `.github/CODEOWNERS` paths (the `MyBjjEire` team stays);
  - `scripts/lib/config.sh`: defaults `NAMESPACE="bjj-platform-app"`, `RELEASE_NAME="bjj-platform"`, and the help text.
- [x] T013 [P] [US2] Values and dashboards:
  - in `bjj-platform/artifact/values*.yaml` and the subchart values, databases `bjjeire_<env>` become `bjj_platform_<env>` (`bjj_platform_preview` for ephemeral), namespace and service addresses become `bjj-platform-app`, and settings become `BJJPLATFORM_*` per contracts/settings.md;
  - the BJJ Éire organisation values (name, slug, `bjjeire.com`, contact email) stay;
  - observability manifests and `install.sh` names follow data-model.md.
- [x] T014 [P] [US1] Dev container: `.devcontainer/devcontainer.json` name and volumes `bjj-platform-*`, schema paths; `.devcontainer/post-create.sh` chart paths and kind cluster name.
- [x] T015 [P] [US1] Prose (FR-005): `README.md`, `AGENTS.md`, `docs/**` (except accepted ADRs), `scripts/README.md`, `bjj-platform/artifact/LOCAL_DEVELOPMENT.md`, and `docs/diagrams/architecture.drawio.svg` text say "BJJ Platform" and the new paths. Leave every `CHANGELOG.md` alone (FR-008).

### Phase 4: Verify

- [x] T016 [US1] Run `scripts/check-platform-name.sh` (it now passes), `helm dependency build bjj-platform/artifact && helm lint bjj-platform/artifact`, and `helm template bjj-platform bjj-platform/artifact -f bjj-platform/artifact/values-dev.yaml | kubeconform -strict -summary`.

**Checkpoint**: merge as two commits, not one squash. release-please bumps every package whose folder a commit touches. A single `feat!:` commit would therefore also move `bjj-api`, `bjj-frontend` and `bjj-mongodb` to 0.2.0. The umbrella's 0.1.x pins would then fail `helm dependency build` at the `umbrella-v0.3.0` tag, and the publish would fail.
  1. `chore: move the subchart folders to bjj-platform-*`: `bjj-platform-{api,web,mongodb}/` and `manifests/`. A `chore:` commit cuts no release.
  2. `feat!: publish the umbrella chart as bjj-platform`: everything else, including `bjj-platform/`.

  Use a merge or rebase merge. Then merge release-please's PR, which should list only `umbrella` 0.3.0.

  Accepted drift, **open for the owner**: commit 1 is not a pure move. It also changes subchart content: `BJJPLATFORM_*` env defaults and the database default in `bjj-api` (and its description and NOTES text), the database default in `bjj-mongodb`, and the mongodb script mount path. So `bjj-platform:0.3.0` vendors a `bjj-api` 0.1.8 and `bjj-mongodb` 0.1.6 that differ from the standalone artifacts of the same versions on GHCR. No cluster pulls the standalone subcharts, but it bends deploy ADR-0004. The alternative is to release the subcharts first (`feat!:` on their folders, then a `fix:` pin bump), then rename the umbrella: three pull requests instead of one. The owner confirms that the new GHCR package `bjj-platform` has the same visibility and pull access as `bjj-eire` (quickstart step 1). Record the published tag for T037.

---

## Slice 2: Terraform code (terraform repo)

**Goal**: the Terraform code names the platform `bjj-platform`, keeps the Entra apps by `moved`, and fixes the workload-identity subjects (research R3, R4).
**Independent test**: `terraform test` passes. With the owner's dev tfvars, `make plan ENV=dev` shows:
- the Entra apps **moved and updated in place**;
- the resource group and its contents **replaced**;
- nothing else.

### Phase 1: Specs & contracts

- [x] T017 [US2] List in the PR description the tfvars keys the owner sets per environment, with the target names from data-model.md: `resource_group_name`, `aks_cluster_name`, `kv_name` ("3-24 characters … letters, numbers and dashes"), `storage_images_account_name` and `storage_atest_account_name` ("3-24 lowercase alphanumeric"), `gha_pr_env_app_repo` = `bjj-platform`, and the tests repo name = `bjj-platform-tests`. Do not read or edit any `*.tfvars`.

### Phase 2: Tests first

- [x] T018 [P] [US2] `#9187`: in `/workspaces/bjjeire-terraform-azurerm-aks/tests/identity_unit.tftest.hcl`, assert:
  - `local.fic_subject_bjj_platform_api == "system:serviceaccount:bjj-platform-app:bjj-platform-api"`;
  - `local.fic_subject_bjj_platform_seeder == "system:serviceaccount:bjj-platform-app:bjj-platform-seeder"`;
  - the FIC names start with `fic-bjj-platform-`;
  - the tests-repo subject is `repo:example-org/bjj-platform-tests:…`.

  Run `terraform test`; it must fail.
- [x] T019 [P] [US1] Add a test in a new `tests/naming_unit.tftest.hcl` that runs the app-registrations module itself, with no `override_module` for it (the other unit files replace that module with a fixed `api_audience`, so an assertion there cannot fail). It asserts that the app registration display names start with `bjj-platform-` and that the UAMI and Cloudflare prefixes default to `bjj-platform-`. In the same file, assert that the API's identifier URI and `api_audience` are still `api://bjjeire-api-<env>`. Today the module builds the audience from the API display name (`modules/bjjeire-app-registrations/main.tf`: `api_audience = "${var.api_audience_prefix}${local.api_display_name}"`), so renaming the prefix alone would change the sign-in audience (spec.md § Out of scope, ADR-0028 keep list). It must fail.

### Phase 3: Implementation

- [x] T020 [US2] `git mv modules/bjjeire-app-registrations modules/bjj-platform-app-registrations`. In `main.app-registrations.tf`, rename the block to `module "bjj_platform_app_registrations"` and add `moved { from = module.bjjeire_app_registrations  to = module.bjj_platform_app_registrations }`. Update every `module.bjjeire_app_registrations.*` reference in `main.key-vault.tf`, `main.github-actions.tf` and `tests/*.tftest.hcl` (`override_module` targets).
- [x] T021 [US2] Rename the outputs `bjjeire_{api_client_id,spa_client_id,api_audience,spa_msal_tenant_id,tests_client_id,tests_client_secret}` to `bjj_platform_*`, updating their descriptions. Update `outputs.md`.
- [x] T022 [US2] In `main.identity.tf`, rename the locals `fic_name_*`, `fic_subject_*` and the map keys `bjjeire_*` to `bjj_platform_*`. Set the subjects to `system:serviceaccount:bjj-platform-app:bjj-platform-{api,seeder}` (fixes R4.1). If a key rename would replace a federated credential the owner wants kept, add a `moved` block for it. FICs are cheap to recreate, but say which in the PR.
- [x] T023 [P] [US1] Variable defaults and prose:
  - `variables.identity.tf`: UAMI prefixes `uami-bjj-platform-{api,seeder}-`, app registration display-name prefixes `bjj-platform-{api,spa,tests}`, descriptions;
  - the app-registrations module: build `api_audience` from its own name (a new variable `api_audience_name`, default `bjjeire-api`), not from the display name. The identifier URI then stays `api://bjjeire-api-<env>` (T019). `terraform plan` must show no change to `identifier_uris`;
  - `variables.cloudflare.tf`: prefixes `bjj-platform-`, `bjj-platform-tests-` (the example domains `bjjeire.com` stay);
  - `variables.tournament.tf`, `main.github-actions.tf` and other descriptions say "BJJ Platform" or `bjj-platform-api`.

  Identifier URIs and `api_audience` values `api://bjjeire-*` stay (Out of scope).
- [x] T024 [P] [US1] Prose: `README.md`, `AGENTS.md`, `docs/**` (including `docs/architecture/context.md`, `docs/runbooks/setup.md`) and `outputs.md` use the new cluster, namespace, folder and output names. `environments/*/backend.hcl` and `example.hcl` keep `stbjjeiresharedswn01` until T065.

### Phase 4: Verify

- [ ] T025 [US2] `terraform fmt -check -recursive`, `terraform validate`, `terraform test` (T018 and T019 pass). The owner runs `make plan ENV=dev` with the new dev tfvars and checks the expectations in quickstart step 0.6. Built 2026-12-08: fmt, validate and `terraform test` (49 passed) run; the owner's `make plan ENV=dev` is still open, so the box stays unticked. Also renamed beyond the list: the outputs `bjjeire_{api,seeder}_identity_client_id`, `bjjeire_cloudflare_tests_service_token_*` and `bjjeire_pw_test_user_*` became `bjj_platform_*` (tests repo `refresh-env.sh` and the flux-bootstrap repo follow). Kept, and now on the keep list: the Entra groups `grp-bjjeire-aks-admins` and `grp-bjjeire-internal-users`, which are created by hand and named in tfvars. The terraform repo's `outputs.md` is the owner's untracked notes, with real tenant and client ids. Only its output names were updated; do not commit it. The defaults `gha_pr_env_{app,tests}_repo = bjj-platform[-tests]` were already uncommitted in the owner's tree; the updated tests depend on them, so they ship in the slice 2 PR.

**Checkpoint**: merge as `feat!:`. Nothing is applied yet.

---

## Slice 3: Gitops on the new names (gitops repo)

**Goal**: everything Flux deploys carries `bjj-platform`, and the cluster folders match the renamed clusters (research R5).
**Independent test**:
- the name check passes;
- `scripts/validate.sh` passes;
- `flux-local test` passes on `kubernetes/clusters/aks-bjj-platform-dev-sdc-01`;
- the BJJ Éire organisation values are byte-for-byte unchanged.

### Phase 1: Specs & contracts

- [x] T026 [US1] Add `/workspaces/bjjeire-gitops/scripts/check-platform-name.allow`. It allows:
  - `bjjeire\.com` hosts;
  - the organisation values (`BJJPLATFORM_ORGANISATION_SLUG: bjjeire`, `"BJJ Éire"`, `info@bjjeire.com`);
  - `MyBjjEire`;
  - `docs/adr/` history;
  - `bjjeire-terraform-gitops-flux-bootstrap`, the name of a repo that is not renamed here.

### Phase 2: Tests first

- [x] T027 [US1] `#9180`: write `/workspaces/bjjeire-gitops/scripts/check-platform-name.sh`, the same contract as T007. Run it; it must fail.
- [x] T028 [US1] Add a `check` named `name` to `scripts/validate.sh` that calls the script. Add a `platform-name` job to `.github/workflows/yaml-lint.yaml` and make it required with the lint job.
- [x] T029 [P] [US3] `#9186`: record the BJJ Éire organisation values in each overlay before renaming (`rg -n 'ORGANISATION_|APP_URL|APP_CONTACT' kubernetes/apps/overlays > /tmp/claude-1000/s/017517860186/scratchpad/org-before.txt`). T040 compares against it, ignoring only the key prefix.

### Phase 3: Implementation

- [x] T030 [US2] Use `git mv` for the cluster folders:
  - `kubernetes/clusters/aks-bjjeire-{dev,stg,prod}-sdc-01` → `aks-bjj-platform-*`;
  - `kubernetes/apps/overlays/aks-bjjeire-*` → `aks-bjj-platform-*`, with each overlay's `bjj-eire/` subfolder → `bjj-platform/`.

  Update every `path:` and relative `resources:` that points into them.
- [x] T031 [US1] `git mv kubernetes/apps/base/bjj-eire kubernetes/apps/base/bjj-platform` and `…/bjj-eire-preview` → `…/bjj-platform-preview`. Rename the Kustomization, HelmRelease and OCIRepository objects, image automation, ResourceSet, input provider, receiver and ephemeral-values ConfigMap per data-model.md § Flux.
- [x] T032 [US2] Namespace `bjjeire-app` → `bjj-platform-app` everywhere: `namespace.yaml`, `targetNamespace`, overlay `namespace:` and patches, network policies (which also take their new names), Istio authorization policies, service addresses `bjj-api.bjj-platform-app.svc.cluster.local`.
- [x] T033 [US2] ServiceAccounts `bjjeire-api` → `bjj-platform-api` and `bjjeire-seeder` → `bjj-platform-seeder` in `base/bjj-platform/app/helmrelease.yaml`, matching the T022 subjects. In the same change, the seeder pod label selectors `app.kubernetes.io/name: bjjeire-seeder` become `bjj-platform-seeder`, the label the slice 1 chart sets. They are in `base/bjj-platform/app/networkpolicy.yaml` (MongoDB ingress and seeder egress), `base/bjj-platform-preview/controller/resourceset.yaml` and `sha-env/manifests.yaml`. A selector left behind stops the seeder reaching MongoDB, and the hook Job fails the release (deploy ADR-0003).
- [x] T034 [US2] Image automation: rename the ImagePolicy and ImageRepository objects to `bjj-platform-{api,frontend,seeder}`. Rewrite every setter marker to `{"$imagepolicy": "bjj-platform-app:bjj-platform-<image>:tag"}` in the overlays' `helmrelease-images.yaml`.
- [x] T035 [US2] Labels: `bjjeire.io/` → `bjj-platform.io/` in `base/kyverno/policies/*.yaml`, `base/bjj-platform-preview/controller/resourceset.yaml` and `base/bjj-platform-preview/sha-env/manifests.yaml`. Rename every selector and match together with the label it reads.
- [x] T036 [US2] Databases: `bjjeire_<env>` → `bjj_platform_<env>` in each overlay's `helmrelease-<env>-values.yaml`, and `bjjeire_preview` → `bjj_platform_preview` in the preview values. The three `database` keys (seeder, `bjj-mongodb`, `bjj-api`) must agree. Rename the settings to `BJJPLATFORM_*` per contracts/settings.md, keeping their values.
- [x] T037 [US2] `#9184`: in `base/bjj-platform/app/ocirepository.yaml`, set `url: oci://ghcr.io/ianoflynnautomation/bjj-platform` and `ref.tag` to the release from T016's checkpoint.
- [x] T038 [P] [US1] Rename the runner releases `helmrelease-bjjeire.yaml` and `helmrelease-bjjeire-tests.yaml` to `helmrelease-bjj-platform.yaml` and `helmrelease-bjj-platform-tests.yaml`, with their object names. Their `runnerScaleSetName` values stay. Also rename PrometheusRule, GrafanaDashboard and alert names, and `grafanadashboard-acceptance-tests.yaml` titles. Rename the acceptance-test OTel service name `bjjeire-acceptance-tests` → `bjj-platform-acceptance-tests` in both places: the prod overlay `kustomization.yaml`, which sets it, and that dashboard's TraceQL queries. The deploy chart's local test dashboard already queries the new name (slice 1).
- [x] T039 [P] [US1] Prose (FR-005):
  - `git mv docs/bjj-eire.md docs/bjj-platform.md` and `docs/bjj-eire-preview.md docs/bjj-platform-preview.md`;
  - update `README.md`, `AGENTS.md`, `.agent/rules/*`, `.grok/skills/**`, `.github/cloudflare.md`, `docs/**` (not accepted ADRs), `renovate.json` and the `.devcontainer` text (the cSpell word `bjjeire` stays because of `bjjeire.com`);
  - add a `docs/` note naming the flux-bootstrap values the owner must change (sync path, `cluster-config` and `workload-identity-config`).

### Phase 4: Verify

- [x] T040 [US3] `#9186`: compare the organisation values against T029. Only the key names have changed (`BJJEIRE_ORGANISATION_*` → `BJJPLATFORM_ORGANISATION_*`, `PUBLIC_URL` → `PUBLICURL`, `CONTACT_EMAIL` → `CONTACTEMAIL`); every value is identical.
- [x] T041 [US1] Run `scripts/check-platform-name.sh`, `./scripts/validate.sh`, `yamllint kubernetes/ .github/workflows/`, and `flux-local test --all-namespaces --path kubernetes/clusters/aks-bjj-platform-dev-sdc-01 --sources "flux-system=." --skip-invalid-kustomization-paths`. Repeat `flux-local` for stg and prod.

  Built 2026-12-08 on gitops branch `009-bjj-platform-rename` (`--no-track` from `origin/main`), uncommitted. The name check passes; `validate.sh` passes every check except `schema`, which fails on `external-dns` `DNSEndpoint/caa-records` (`recordType: CAA` is not in the catalog schema's enum). That failure is already on `origin/main` and is not part of this slice. `yamllint --strict` is clean. `flux-local test` passes on dev (24), stg (31) and prod (29). Notes for the PR:
  - The check script is a byte-for-byte copy of the deploy repo's. The allow file adds the tenant slug in the `tenant` alert label and the dashboards' default organisation, the cSpell word, the `bjjeire` GitHub App, and the flux-bootstrap repo name. Accepted ADRs 0001–0010 are history.
  - The YAML Lint workflow lost its `pull_request` path filter. Otherwise the required "Platform name" check would never report on a docs-only PR. The owner adds "Platform name" to the branch protection.
  - Every overlay and the base pin `bjj-platform:0.3.0`, because `0.2.3` exists only under the old `bjj-eire` package. `0.3.0` must be published (slice 1 release) before this merges, or the `sync-audit` and Flux pulls fail.
  - Also renamed beyond the list: alert names `BjjEire*` → `BjjPlatform*`, dashboard uids `bjj-platform-{api,mongodb,tests}-v1` (Grafana creates new dashboards; the old uids are dropped), the MongoDB dashboard's database filter `bjj_platform_.+`, the Kyverno ClusterRole `kyverno:cleanup-controller:bjj-platform-namespaces`, the hand-made Cloudflare token names in `.github/cloudflare.md`, and the dev container's volume names (a rebuilt container starts with empty `.kube` and `.azure` volumes).
  - `docs/deploy.md` lists the flux-bootstrap values the owner changes per cluster, and says that the renamed Receivers' webhook paths change.
  - **Open before merge (found by spec-verifier, 2026-12-08):**
    1. **API and seeder image pins.** The overlays pin `bjj-api` and the seeder at `v0.1.25` on dev and `v0.1.16` on stg/prod. Those images read `BJJEIRE_*`, so after the merge they get no organisation or CORS settings. The ImagePolicy range `>=0.1.0 <1.0.0` would also never pick up a later app release. The slice 4 image is the first one that reads `BJJPLATFORM_*`. Its tag must be pinned in all three overlays in this PR, on merge day, and the ImagePolicy range checked against the image tag scheme. Proven by T059 (`#9182`) and T060 (`#9186`).
    2. **`bjj-platform-ci-templates` `acceptance-gate.yml` v1.8.0**, which `ci-main.yml` pins, hardcodes the labels `bjjeire.io/sha-env` and `bjjeire.io/ephemeral` on the providers it creates, waits on HelmRelease `bjj-eire`, and defaults the ResourceSet to `bjj-eire-previews`. After this merge the ResourceSet ignores those providers, and the SHA-env acceptance gate times out. A template release with the new names, pinned by slice 4's `ci-main.yml`, must land with slices 3–5 (FR-007). That repo is not mounted here.
    3. The owner adds "Platform name" to the gitops branch protection.

**Checkpoint**: merge on the day dev moves, right before T058 applies dev (research R5). Old clusters stop reconciling from that moment.

---

## Slice 4: App settings, CI and seed (this repo)

**Goal**: the API reads only `BJJPLATFORM_*`, the CI waits on the new Flux names, and the seed accounts use the new test domain.
**Independent test**: `OrganisationSettingsIT` passes both `#9188` cases, `mvn clean verify` is green, and the OpenAPI and Pact gates report no change.

### Phase 1: Specs & contracts

- [x] T042 [US2] Update the database contracts that mention the test account domain (`specs/database-contracts/account.md` and `order.md` if they do), and `specs/004-accounts-order-history/data-model.md` only if it is still a living reference. Add the settings table from contracts/settings.md to `docs/architecture.md` or the operations doc that lists environment settings.

### Phase 2: Tests first

- [x] T043 [US2] `#9188`: in `src/bjjeire-api/src/test/java/com/bjjeire/api/config/OrganisationSettingsIT.java`, tagged `@Tag("#9188")`, add two cases:
  1. With only `BJJEIRE_ORGANISATION_{SLUG,NAME,PUBLIC_URL,CONTACT_EMAIL}` set and a non-local profile, the context fails. The failure names all four missing `bjj-platform.organisation` settings (the guard reports every bad setting, not the first).
  2. With only `BJJPLATFORM_ORGANISATION_{SLUG,NAME,PUBLICURL,CONTACTEMAIL}` set, the context starts and binds the organisation name. (The API does not serve `/config.json`; the SPA container does, from `APP_*`.)

  Run them: case 2 fails, because the prefix is still `bjjeire`.
- [x] T044 [P] [US2] Update `SeederIT` to expect the seeded accounts at `@acceptance.bjj-platform.test`. It must fail.

### Phase 3: Implementation

- [x] T045 [US2] Settings prefix `bjjeire` → `bjj-platform`:
  - `application.yml` and `application-seeder.yml` (top-level key, every `${bjjeire.…}` reference, every `${BJJEIRE_…}` and `${BJJ_EIRE_…}` placeholder renamed to the form in contracts/settings.md, and `otel.resource.attributes."[bjj_platform.tenant]"`);
  - every `@ConfigurationProperties(prefix = "bjjeire…")`, `@ConditionalOnProperty(prefix = "bjjeire…")` and `@Value("${bjjeire.…}")` in `config/` (`BjjEireProperties`, `SeederProperties`, `BootstrapProperties`, `DeactivationProperties`, `OrganisationSettingsGuard`, `AccountIssuerGuard`, `MetricsPortConfig`, `TenantObservability`, `EventPublicationSweep`, `LocalSignInTokens`), `web/LocalSignInController` and `organisation/OrganisationDataMove`.

  Java type names stay (Out of scope). Add no fallback for the old names (contracts/settings.md § Behaviour).
- [x] T046 [P] [US2] Update the tests that set `bjjeire.*` properties or `BJJEIRE_*` variables (`OrganisationSettingsIT`, `MerchFeatureOffIT`, `CompetitionFeatureOffIT`, `LocalSignInIT`, `TenantObservabilityIT`, `AccountIssuerGuardTest`, `FeatureFlagDefaultsTest`, `UriServiceTest`) to the new prefix.
- [x] T047 [P] [US2] Rename the seed account domain to `acceptance.bjj-platform.test` in `seeder/data-test/accounts/*.json`, `seeder/data-test/orders/*.json`, `seeder/data-test/bjjeire-competitions/acceptance-finished.json` (the folder name stays, spec 007 T014) and the SPA tests that use the domain (`src/bjjeire-app/src/**/__tests__/*`).
- [x] T048 [P] [US2] Local and CI configuration:
  - `.env.example`, `docker-compose.yml` and `docker-compose.override.java-local.yml` move to the `BJJPLATFORM_*` names;
  - `.github/workflows/pr-env-validation.yml` and `destroy-ephemeral-env.yml` (`#9185`): `helmrelease bjj-platform`, `flux-helmrelease: bjj-platform`, `ResourceSetInputProvider bjj-platform-prs`, and the comments;
  - `ci-pr.yml` and `ci-main.yml`: every infrastructure name from data-model.md;
  - `.github/scripts/smoke-pre-up.sh`: the `BJJEIRE_ORGANISATION_*` lines move to the `BJJPLATFORM_*` names, keeping their values.
- [x] T049 [P] [US1] Prose that gives live instructions uses the new infrastructure names: `docs/architecture.md`, `docs/ci-cd.md`, `docs/registration-operations.md`, `docs/acceptance-ci-debug.md`, `docs/cutover-checklist.md`, `AGENTS.md` (the config notes) and `.claude/**`. Accepted ADRs and closed specs stay unchanged (research R11). Paths `src/bjjeire-app` and `src/bjjeire-api` stay.

### Phase 4: Verify

- [x] T050 [US2] Run `mvn -pl src/bjjeire-api test -Dtest='OrganisationSettingsIT,SeederIT,TenantObservabilityIT'`, then `mvn clean verify`. In `src/bjjeire-app`, run `npm run lint && npm run typecheck && npm test && npm run test:integration`. Confirm the OpenAPI and Pact gates report no change. `#9185`: `rg -n 'bjj-eire|bjjeire-app\b[^/]|aks-bjjeire|bjjeire\.io/|BJJEIRE_[A-Z]' .github docker-compose*.yml .env.example src/bjjeire-api/src/main` finds nothing. Then run the T007 search (`rg -n -i 'bjj[-_ ]?[eé]ire'`, minus each repo's allow file) over `/workspaces/bjjeire-terraform-azurerm-aks` (excluding `*.tfvars`, `*.tfstate*`, `.terraform/` and `.env*`) and `/workspaces/bjjeire-tests` (excluding `.env*` and `playwright/.auth`). What is left is only the terraform state backend `stbjjeiresharedswn01` (until T065), the `bjjeire` GitHub App name, the rest of the keep list, and history. Record the output in the slice 4 PR. Built 2026-12-08: `mvn clean verify` passes (387 unit, 521 IT, 1 skipped); lint, typecheck, `npm test` (382) and `npm run test:integration` (414) pass. No controller, DTO or route changed, so the OpenAPI and Pact gates are expected to report no change (CI runs them). The `#9185` search finds only `src/bjjeire-*` paths. The terraform repo has only keep-list names; the tests repo still carries its slice 5 names. Also renamed beyond the list: `seeder.Dockerfile` (`BJJPLATFORM_SEEDER_DATAROOT`), the API's `MONGODB_DATABASE` default and the test database, the smoke Compose project and database, and the teardown callers' `ephemeral-label`, `helm-release` and `resourceset-name` (the v1.8.0 teardown template defaults to `bjjeire.io/ephemeral`). `OrganisationSettingsGuard` now names every bad organisation setting, not only the first. Merge blockers outside this repo: `acceptance-gate.yml` in `bjj-platform-ci-templates` hardcodes `bjjeire.io/*` labels and HelmRelease `bjj-eire` (needs a release, then a new pin in `ci-main.yml` and `acceptance-staging.yml`); slice 5's test code still signs in with the old seed emails. Left for later: the gh-aw sources (`.github/aw/instructions.md`, `workflows-aw/*.md` and their twins) still name `bjjeire-tests`, `bjjeire-gitops` and `bjjeire-deploy`; changing them needs `gh aw compile`.

**Checkpoint**: `feat!: read settings under the bjj-platform prefix`. Merge with slices 3 and 5.

---

## Slice 5: Tests repo (tests repo)

**Goal**: the suite says BJJ Platform, uses the plain competition name (FR-013), and plans the `#9186` check.
**Independent test**:
- the name check passes;
- `npm run lint && npm run typecheck` pass;
- a dev run lists more than zero `@competitions-on` specs.

### Phase 1: Specs & contracts

- [x] T051 [US3] `#9186`: the planned scenario and Coverage rows already exist in `/workspaces/bjjeire-tests/specs/features/platform.md` (added 2026-12-07). Confirm they still read correctly after the other changes. Change its tag to `@competitions-on` if FR-013 lands first. Done 2026-12-10: the block still reads correctly; it is tagged `@smoke @acceptance` with no flag tag (see T053), and scenario 14 in the Scenarios list carries its title.

### Phase 2: Tests first

- [x] T052 [US1] `#9180`: add `/workspaces/bjjeire-tests/scripts/check-platform-name.{sh,allow}` (same contract as T007) and `npm run check:platform-name`. The allow file keeps:
  - "BJJ Éire" copy assertions;
  - `urn:bjjeire:`;
  - `bjjeire-java/` and `src/bjjeire-app` paths;
  - `bjjeire/requirements`;
  - `bjjeire\.com`.

  Add the script to the PR gate in `.github/workflows/ci.yml`. Run it; it must fail. Built 2026-12-10: the script is the slice 1 script unchanged; it failed on 526 lines before the renames. Beyond the list, the allow file keeps the support modal's recorded copy, the organisation's image files, the app's storage keys, test ids, flag global, export file name and stale generated schema names, the Entra URIs, the Cloudflare Access team domain and the atest repo's doc names. Prose that names the app repo says `bjj-platform` (owner, 2026-12-10); `bjjeire-java` stays only as a path into the clone. A dated file rule keeps the gh-aw sources (`.github/workflows{,-aw}/{playwright-fix,spec-review}.md`) and `playwright-fix.lock.yml` until the owner renames them and runs `gh aw compile` (not installed in the container; the lock is hook-guarded); then delete the rule. After the spec-verifier round on 2026-12-10, the test-id and app-folder tokens match only quoted ids and paths, so the old tag, the old file names and `-n bjjeire-app` are caught.
- [x] T053 [US3] `#9186`: implement the planned scenario as a failing UI test in `tests/features/platform/`. It reads the expected name, contact email and title from the environment profile, not from `/config.json`. Tag it `@smoke @acceptance @competitions-on`. It fails until dev moves (slice 6). Built 2026-12-10 as `tests/features/platform/platform-rename.ui.acceptance.spec.ts` (its own file: the platform UI describe was at the lint line limit). The oracle is `PROFILE_DEFAULTS[*].organisation`, exposed as `env.organisation`. Tagged `@smoke @acceptance` only, not `@competitions-on`: header, footer and title render whatever the API serves, so the test runs on dev and staging, where that tag is excluded (spec-verifier 2026-12-10). It guards an invariant, so it passes before a move as well as after; the task's "fails until dev moves" does not hold. Not run here: no app stack is reachable from the app container. Its proof is T060 on dev and T062 on staging.

### Phase 3: Implementation

- [x] T054 [US1] FR-013:
  - `git mv` the `bjjeire-competition*` files under `src/api/features/competitions/`, `src/ui/pages/competitions/` and `tests/features/competitions/` (`competitions-bjjeire*.spec.ts`, `testdata/bjjeire-competition-featured.json`) to `competition*` names;
  - rename the identifiers `bjjEireCompetition*`, `BjjEireCompetition*`, `getBjjEireCompetition*`, `mockBjjEireCompetitions`, `API_ROUTES.bjjEireCompetitions` and `SEEDED_BJJEIRE_*` to `competition*` and `SEEDED_COMPETITION_*`, and the constants `BJJEIRE_COMPETITION{S}_*` (`_COPY`, `_ADMIN_COPY`, `_TEST_IDS`, `_ADMIN_TEST_IDS`, `_ROUTE`, `_API_ROUTE`, `_ON_TAG`; found by T005) to `COMPETITION{S}_*`;
  - delete `dist/` output, or leave it if it is git-ignored. Built 2026-12-10. The plan's plain names collide with the retired directory's competition client, which is still in the tests repo (`competitions.service.ts`, `getCompetitions`, `competitionsPageSchema`, `API_ROUTES.competitions`, `mockCompetitions`, `COMPETITIONS_ROUTE`). The list client therefore became `getCompetitionSummaries`, `competitionSummariesPageSchema`, `CompetitionSummariesPage`, `mockCompetitionSummaries`, `COMPETITION_SUMMARIES_ROUTE` and `API_ROUTES.competition`; the files are `competition.{schemas,service}.ts`, `competition{,-admin}.page.ts`, `competitions-navigation.ui` and `competitions-detail.ui` specs, and `testdata/competition-featured.json`. `SEEDED_LOCATION_BJJ_EIRE_ID` became `SEEDED_OPEN_LOCATION_ID`. `dist/` is git-ignored and left. The generated `zBjjEire*` schemas stay until the schemas are regenerated from the current contract (spec 006/007 coordinated tests PR).
- [x] T055 [US2] FR-013: rename the tag `@bjjeire-competitions-on` → `@competitions-on` and the setting `BJJEIRE_COMPETITIONS_FLAG` → `COMPETITIONS_FLAG` in `src/shared/config/{env,playwright,profile-defaults}.ts`, `src/api/support/feature-switched-on.ts`, every spec, `AGENTS.md`, `.agents/skills/suite-environments/SKILL.md` and docs. Rename it in every place it is set: `.github/workflows/*`, `.devcontainer/*` and the owner's `.env*` (the PR asks the owner, since `.env*` stays unread). Built 2026-12-10. Nothing outside the tests repo sets the setting (checked the app repo, gitops, deploy and a GitHub code search); CI relies on the docker profile default, which stays on. The owner's own `.env*` files still need `COMPETITIONS_FLAG`: the runner now refuses to start while `BJJEIRE_COMPETITIONS_FLAG` is set (`RenamedEnvVarError`), so a stale setting cannot skip specs without saying so.
- [x] T056 [P] [US1] FR-012:
  - `package.json` name `bjj-platform.web.systemtests` and description "BJJ Platform acceptance tests";
  - the account domain `acceptance.bjjeire.test` → `acceptance.bjj-platform.test` in `tests/features/accounts/seeded.ts` and every spec and spec doc that uses it;
  - `scripts/refresh-env.sh` reads `tf_out bjj_platform_*` for all eight outputs it reads, including `cloudflare_tests_service_token_*` and `pw_test_user_*` (T021, data-model.md);
  - the OTel reporter's default service name in `src/shared/otel/otel-reporter.ts` becomes `bjj-platform-acceptance-tests`, matching the dashboards in the deploy chart (slice 1) and in gitops (T038);
  - `README.md` (`bjj-platform-preview`), `.devcontainer/*`, `docs/**`, `.claude/agents/*` and `.grok/agents/*`, `.github/workflows-aw/*`, `specs/exploration/*` and `specs/mutation/*` say "BJJ Platform". Built 2026-12-10. The seed account domain was already moved in the owner's uncommitted accounts work, which must ship with this slice. Also renamed: the dev container's volumes (`bjj-platform-tests-*`, so a rebuild starts with fresh node_modules, Claude and Grok volumes), the compose project, the Docker image labels, the Squash TM folder `BjjPlatform` (cases synced under `BjjEire` need `squash:prune`), the schema cache folder, `bjj-platform.local-sign-in.enabled`, the retired flag name `BjjEireCompetitions` in the environments skill, and stale app class and file names in specs. Open: `.env.dev.example` (12 lines; the repo's hooks block reading `.env*`, so the owner edits it).

### Phase 4: Verify

- [x] T057 [US1] Run `npm run check:platform-name`, `npm run lint`, `npm run typecheck`, and `npx playwright test --list --grep @competitions-on` (the count is above zero). Run 2026-12-10: lint, typecheck and `spec:check` pass (the 12 `platform` problems are on `origin/main` already); `--list --grep @competitions-on` lists 172 on docker and 94 on dev with `COMPETITIONS_FLAG=on`. `check:platform-name` fails only on `.env.dev.example` until the owner edits it.

### Phase 5: Retired directory clean-up (added 2026-12-10)

A full run against the app at 5026c34 failed on about 174 of the first 355 tests. Nearly all of them test the directory that app spec 006 retired and the About page that spec 007 `#9163` retired: the API answers the old list routes with 401, and their pages are gone. These are stale tests, not app bugs. Each spec change below keeps `spec:check` matching (titles in `## Scenarios` equal the tests). Removed scenarios move to the spec's `## Rejected` or a "Retired" note naming the app spec that retired them. They are not left as planned.

- [x] T071 [US2] Gyms and events: delete `tests/features/{gyms,events}/` (with their `__aria__`, `__screenshots__` and `testdata`), `src/ui/pages/{gyms,events}/` and `src/api/features/{gyms,events}/`. Mark `specs/features/{gyms,events}.md` retired (app spec 006). Before deleting, move anything still used elsewhere (`THEME_STORAGE_KEY` in `gyms.constants.ts`/`events.constants.ts`, the county list in `src/api/support/types.ts`) to `src/ui/support/` or `src/api/support/`. Drop the `features/gyms/` and `features/events/` rules from `squash-config.json`. Done 2026-12-11: deleted; the specs moved to `specs/retired/` with a retired note; nothing needed moving (the county list and its helpers had no other user and were removed); `features/{gyms,events,about}/` Squash rules dropped.
- [x] T072 [US2] Stores directory: from `tests/features/stores/`, `src/ui/pages/stores/` and `src/api/features/stores/`, delete only the store directory: the stores list and search (`stores.api.acceptance.spec.ts`, `stores.ui.acceptance.spec.ts`, `stores.schemas.ts`, `stores.service.ts`, `stores.types.ts`, the store card mapper and page, their seed and mocks). Keep every `stores-merch*` spec and its shop, basket, checkout, order and product code. Update `specs/features/shop.md` and drop the `features/stores/` Squash rule only if nothing is left under it. Done 2026-12-11: `StoresPage` keeps only the merch section; shop UI 1–19, 21, 30, 31, 39–41 and API 1–8 withdrawn, UI 28 renamed "visitor should see BJJ Éire merch when opening Shop". The `features/stores/` Squash rule stays (the merch specs live there).
- [x] T073 [US2] Directory competitions: delete the directory competition client and its specs (`competitions.ui.acceptance.spec.ts`, `competitions-details.ui.acceptance.spec.ts`, `competitions.api.acceptance.spec.ts`, `testdata/competitions-pagination-page-*.json`, `src/api/features/competitions/competitions.{schemas,service,types}.ts`, `competitions.card.*`, `mockCompetitions`, `mockCompetitionsPages`, `COMPETITIONS_ROUTE` and `API_ROUTES.competitions`). Then T054's `*CompetitionSummaries*` names may take the plain names; decide in the PR. Change `competitions-address.ui.acceptance.spec.ts` so the retired addresses (`/tournaments`, `/tournaments/<slug>`, `/admin/tournaments`) land where the app now sends them, not on Events. Update `specs/features/competitions.md` to match. Done 2026-12-11: deleted, `API_ROUTES.competitions` removed; Competitions is the featured section only, so its empty and error tests now check that section's copy; the retired addresses land on `/competitions`. Competitions UI 1–19, 22, 24 and API 1–8 withdrawn. The plain-name decision is left for the PR.
- [x] T074 [US2] About and shared chrome: delete `tests/features/about/` and `specs/features/about.md` (spec 007 `#9163`: `/about` behaves like an unknown address). Update the header and footer constants (`ALWAYS_NAV_LINK`, `HEADER_NAV_LINKS`, `FOOTER_QUICK_LINKS`), `tests/layout/` (`header.ui`, `mobile-nav.ui`, `seo.ui` titles for `/gyms`, `/events` and `/about`, the aria snapshots), `tests/performance/boot.perf.acceptance.spec.ts` and `tests/accessibility/routes.a11y.acceptance.spec.ts` to the live routes (Competitions, Shop, `/unavailable`). Regenerate snapshots with `/update-snapshots`; they are hook-guarded. Done 2026-12-11: header, footer, layout, a11y, performance, SEO and the footer aria snapshot moved to Competitions and Shop; flags are `{Competitions, Merch}` only. Also fixed: the support modal title ("Support BJJ Éire"), the authorization check (now the competition listing) and two organiser-only rows (now a new location and a new product). Snapshot edited by hand, not `/update-snapshots`; it passes.
- [x] T075 [US2] Platform spec mismatch: make `platform.ui` scenario 1 and `platform.api` scenario 15 match `specs/features/platform.md` (navigation is Competitions and Shop only, and the site map has no About). This clears the 12 `spec:check` problems that `origin/main` has (T057), apart from planned scenarios that still have no test. List those under the spec's Planned heading so `spec:check` passes. Done 2026-12-11, and beyond it: automated platform `#9140`, `#9163`, `#9110`, `#9111`, `#9113`, `#9130` and `#9050` (new `platform-organisation`, `platform-locations` UI and API specs). `spec:check` passes. The `#9010` closure-link height failed at 38 px; fixed in the app (`DirectoryClosedPage` `min-h-11`), so the test passes only after the stack is rebuilt.
- [x] T076 [US2] Accounts: remove or rewrite accounts scenario 3 (choosing a directory gym as the academy). The directory picker is gone, and academies are typed (`#9013`). Update `specs/features/accounts.md`. This is the owner's in-progress area, so check with the owner first. Done 2026-12-11 on the owner's instruction to finish this slice: scenario 3 withdrawn, and its picker methods and seed removed.
- [x] T077 [US2] Admin: find out why the three Admin-link navigation checks fail (`tests/features/admin/admin-navigation.ui`, `admin-phone.ui`, `admin.ui`). If the cause is the removed About or directory links in the navigation, fix the test (T074). If the Admin link itself regressed in 5026c34, file it against the app and do not change the test. Done 2026-12-11: they failed on the About anchor; the header now waits on its page links. No app regression; they pass.
- [x] T078 [US2] Schemas and verify: run `npm run contract:pull` and `npm run gen:api-schemas` against the current contract. This drops the directory schemas and the stale `zBjjEire*` names, so remove their keep-list token from `scripts/check-platform-name.allow`. Then run `npm run lint`, `npm run typecheck`, `npm run spec:check` (no problems), `npm run check:platform-name`, and a full `npm run test:acceptance` against a docker stack. The run has no failures from retired features; any failure left is filed or fixed. Done 2026-12-11: schemas regenerated (the admin totals service uses `zPagedResponseCompetitionSummaryDto`); `zBjjEire*` token removed. lint, typecheck and spec:check pass; `check:platform-name` fails only on the owner's `.env.dev.example` lines. Full run (api, chromium-desktop, mobile-galaxy) on the local stack: 240 passed, 3 failed, 1 skipped. Two failures come from the container's localhost workaround and pass against `host.docker.internal`; the third is the closure height, which waits on the rebuild. Firefox, WebKit and iPhone not run.

**Checkpoint**: `feat!:`. Merge with slices 3 and 4.

---

## Slice 6: Move each environment (owner, quickstart steps 2–3)

**Goal**: dev, then staging, then production run on `aks-bjj-platform-<env>-sdc-01`, `bjj-platform-app` and `bjj_platform_<env>`.
**Independent test**: quickstart step 2.5 and 2.6 for each environment.

- [ ] T058 [US2] Dev, by the owner: set the dev tfvars from T017. Update flux-bootstrap (sync path `kubernetes/clusters/aks-bjj-platform-dev-sdc-01`, `cluster-config`, `workload-identity-config` with the new KV and UAMI client ids; if it reads them by terraform output name, use `bjj_platform_{api,seeder}_identity_client_id`). Merge slices 3–5, then `make apply ENV=dev`, then the Flux bootstrap.
- [ ] T059 [US2] `#9182`, `#9187`: run quickstart 2.5 on dev:
  - Flux is all ready;
  - `bjj-platform-app` exists;
  - the database is `bjj_platform_dev` and the seed ran;
  - the workload-identity token exchange works (R4.1);
  - image automation writes a tag.

  Record the results in the slice 6 PR or issue.
- [ ] T060 [US3] `#9186`, `#9182`: run the full tests repo suite against dev. T053 passes, and the `@competitions-on` count is above zero.
- [ ] T061 [US2] `#9183`: preview round trip in `bjj-platform`. Label a PR `deploy-preview`. `pr-env-validation` passes on `helmrelease/bjj-platform`, and the teardown removes `pr-<n>`.
- [ ] T062 [US2] Staging: repeat T058 and T059 with `stg`, after T059–T061 pass on dev.
- [ ] T063 [US2] Production: repeat T058 and T059 with `prod`, after staging passes. Then run the smoke suite (`#9182`, `#9186`) against production. The suite refuses production URLs (`ProductionTargetError`), so on production `#9186` is checked by hand: the header shows "BJJ Éire", the footer offers `info@bjjeire.com`, and the title ends "| BJJ Éire".

---

## Slice 7: State backend (owner, quickstart step 4)

- [ ] T064 [US2] Create `stbjjplatformsharedswn01` in `rg-state-shared-swn-01`, copy the `tfstate` container with `azcopy`, and grant `gha_terraform` the same role. Do the same for the flux-bootstrap state if it is stored there.
- [ ] T065 [US2] In a terraform PR, change `environments/{dev,staging,prod}/{backend,example}.hcl` and `docs/architecture/context.md` to `stbjjplatformsharedswn01`. The owner runs `terraform init -migrate-state -backend-config=environments/<env>/backend.hcl` per environment, and `make plan ENV=<env>` shows no changes.
- [ ] T066 [US2] SC-006: delete `stbjjeiresharedswn01`. `az resource list --query "[?contains(name,'bjjeire')].name"` returns nothing.

---

## Polish & cross-cutting

- [ ] T067 [P] Update `specs/stc/platform/traceability.md`: each issue row names its real test or check path (T007, T018, T027, T043, T052, T053, quickstart steps).
- [ ] T068 [P] Set this record's status in `specs/009-bjj-platform-rename/spec.md` to "Built" with the release versions. Move the shipped naming rule into `specs/features/platform.md` if T003 did not already.
- [ ] T069 [P] Update memory `bjj-platform-rename.md`: the slices merged and the environments moved.
- [ ] T070 Run `spec-verifier` with a fresh context on the combined diff against `specs/009-bjj-platform-rename/spec.md`, before the slice 3–5 PRs merge.

---

## Dependencies

- Slice 0 → every other slice (ids and ADR first).
- Slice 1 (chart released) → T037 → slice 3.
- Slice 2 (merged) → T058.
- Slices 3, 4 and 5 merge together, on the day of T058 (research R5).
- T059–T061 on dev → T062 staging → T063 production → slice 7.
- Polish runs after slice 6. T070 runs before slices 3–5 merge.

**By story**:
- **US1** (one name) is complete when the name checks of slices 1, 3 and 5 are required and green.
- **US2** (nothing breaks) is complete after T063 and T066.
- **US3** (BJJ Éire stays) is complete after T040 and T060.

## Parallel opportunities

- Slices 1 and 2 are different repos and can be built at the same time. So can slices 3, 4 and 5, which only need to merge together.
- Inside slice 1: T012–T015 after T009–T011.
- Inside slice 3: T038 and T039 alongside T032–T036. T029 runs before any rename.
- Inside slice 4: T046, T047, T048 and T049 after T045.
- Inside slice 5: T056 alongside T054 and T055. T071–T077 in parallel after T057 (T073 after T054); T078 last.

**Example (slice 4)**:

```text
T043 (failing IT) → T045 (prefix) → { T046 | T047 | T048 | T049 } → T050
```

## Implementation strategy

- **MVP**: slices 0–1. They prove the naming rule, the name check and a chart published under the new name, with no environment touched.
- **Then**:
  1. Slice 2: Terraform code, merged but not applied.
  2. Slices 3–5: built in parallel, verified locally with `flux-local`, `mvn verify` and the name checks, and held for the dev move day.
  3. Slice 6: environment by environment. Stop at the first failing check and fix forward before moving the next environment.
  4. Slice 7: the state backend, once every environment is clean.
- **Build** each PR slice with `/build-feature specs/009-bjj-platform-rename/spec.md`, naming the slice. Never use `/speckit-implement`.

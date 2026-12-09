# Implementation Plan: Rename the platform's infrastructure to BJJ Platform

**Branch**: `009-bjj-platform-rename` | **Date**: 2026-12-07 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/009-bjj-platform-rename/spec.md`

## Summary

Give the platform one name, `bjj-platform`, everywhere it runs, while the BJJ Éire organisation keeps its own. The change spans six repos and three environments, and runs in this order:

1. The deploy repo republishes the umbrella chart as `bjj-platform`.
2. One pull request each in gitops, the app and tests, merged on the day of the dev move:
   - **gitops**: renames every folder, Flux object, namespace, label, image policy and database, and swaps in the `aks-bjj-platform-*` cluster folders;
   - **app**: moves the settings prefix to `bjj-platform`, updates its CI and seed account domain;
   - **tests**: renames the platform and leftover feature names.
3. Terraform replaces each environment's resource group under its new names, in place: dev, then staging, then production. A `moved` block keeps the Entra apps (research R2, R3).
4. The Terraform state backend moves last (R9).

A name check in each repo's required CI gate keeps the old name from coming back (R10). ADR-0028 records which names belong to the platform and which belong to an organisation (R11).

## Technical Context

**Language/Version**:
- Java 25 (API settings only)
- TypeScript (tests repo)
- YAML: Flux, Kustomize and Helm 3
- HCL: Terraform with azurerm, azuread, cloudflare and github providers

**Primary Dependencies**:
- Flux 2.8 (Kustomization, HelmRelease, OCIRepository, ResourceSet, image automation)
- release-please, GHCR OCI charts
- Spring Boot relaxed binding, Kyverno, ARC runners

**Storage**: MongoDB. Databases are renamed and reseeded, not migrated. No document shape changes. Terraform state lives in Azure Blob.

**Testing**:
- T2: `OrganisationSettingsIT` (`#9188`).
- Terraform: `terraform test`.
- gitops: `validate.sh` and `flux-local`.
- deploy: `helm lint`, `kubeconform` and chart unit tests.
- T6: the existing smoke, competition and merch runs, plus one scenario (`#9186`).
- Name checks: R10.

**Target Platform**: AKS dev, staging and production via Flux, previews on dev. Production has no live users (owner, 2026-12-03).

**Project Type**: Infrastructure and configuration rename across repos: app, gitops, deploy, tests, terraform, and flux-bootstrap (owner-run, not mounted here).

**Performance Goals**: none. Each environment is unavailable while its apply runs, which is accepted.

**Constraints**:
- Azure name limits: Key Vault and storage accounts are at most 24 characters, and storage allows no hyphen.
- Entra identifier URIs stay unchanged.
- Changelogs and history are not rewritten.
- No Terraform, Flux bootstrap or chart install is run from this container.

**Scale/Scope**:
- About 2,600 lines across gitops, deploy and tests.
- 3 clusters and 4 databases.
- 23 app setting names.
- 6 Terraform outputs.
- 1 chart.

## Constitution Check

*GATE: must pass before research. Re-checked after design.*

Constitution 1.5.0.

- [x] **I. Spec → Contract → Tests → Code → Cloud**:
  - spec clarified;
  - the settings contract is in [contracts/settings.md](contracts/settings.md);
  - `#9188` fails first in `OrganisationSettingsIT`;
  - deployment is still Flux from gitops with the chart from deploy.
- [x] **II. Package-by-feature (ADR-0001)**: no package moves. Java code names are out of scope.
- [x] **III. Contracts are artifacts (ADR-0002)**: the OpenAPI document and Pact are unchanged. The environment-name contract is written down and changes in the same release in deploy, gitops, docker compose and `.env.example`.
- [x] **IV. Test-first at the owning tier**:
  - T2 for `#9188`;
  - T6 for `#9186`;
  - infrastructure proofs in [quickstart.md](quickstart.md) for `#9182`, `#9183`, `#9184` and `#9187`;
  - repo checks for `#9180`, `#9181` and `#9185`.
- [x] **V. Public reads, authenticated writes, fail-closed flags**:
  - Issuers and audiences stay as they are, because the identifier URIs are kept.
  - The flag the tests use is renamed only in the tests repo (FR-013). The `FEATURE_*` names stay.
- [x] **CI aggregator (ADR-0003)**: this repo gets no new job. The name checks join the required gates of gitops, deploy and tests (R10).
- [x] **Images by digest (ADR-0004)**: image names are already `bjj-platform-*` and stay unchanged.
- [x] **Cloud**: still AKS, Flux and in-cluster MongoDB; no new stack. The namespace and database per organisation (ADR-0022) keep their shape. Only the platform's own default namespace and database names change.

**Post-design re-check**: passes. One spec change came out of research R2 (below).

## Project Structure

### Documentation (this feature)

```text
specs/009-bjj-platform-rename/
├── spec.md
├── plan.md            # this file
├── research.md        # R1–R11
├── data-model.md      # the name map
├── contracts/
│   └── settings.md    # app environment names
├── quickstart.md      # validation, step by step
└── tasks.md           # /speckit-tasks
```

### Source code (each repo)

```text
bjjeire-deploy/                         # pull request 1 (merge first)
  bjj-platform/ bjj-platform-{api,web,mongodb}/ manifests/bjj-platform-*/
  release-please-config.json .release-please-manifest.json
  .github/workflows/{ci,publish-chart}.yml .github/{CODEOWNERS,dependabot.yml} renovate.json
  scripts/lib/config.sh .devcontainer/ docs/ README.md AGENTS.md scripts/check-platform-name.sh

bjjeire-gitops/                         # pull request 2 (merge on dev-move day)
  kubernetes/clusters/aks-bjj-platform-{dev,stg,prod}-sdc-01/
  kubernetes/apps/overlays/aks-bjj-platform-*/bjj-platform/
  kubernetes/apps/base/bjj-platform{,-preview}/
  kubernetes/apps/base/{kyverno,istio-system,actions-runner-system,observability}/   # labels, policies, runner releases
  docs/ README.md AGENTS.md .agent/ .grok/ renovate.json .github/ scripts/check-platform-name.sh

bjjeire-java/ (this repo)               # pull request 3 (same day)
  src/bjjeire-api/src/main/resources/application*.yml
  src/bjjeire-api/src/main/java/com/bjjeire/api/config/*Properties.java, *Guard.java, TenantObservability.java, …   # prefix only
  src/bjjeire-api/src/test/java/com/bjjeire/api/config/OrganisationSettingsIT.java   # #9188
  seeder/data-test/** src/bjjeire-api/src/test/java/com/bjjeire/api/seeder/SeederIT.java   # account domain
  .env.example docker-compose*.yml .github/workflows/{pr-env-validation,destroy-ephemeral-env,ci-pr,ci-main}.yml
  docs/ AGENTS.md .claude/ docs/adr/0028-*.md docs/adr/README.md specs/features/platform.md specs/stc/platform/

bjjeire-tests/                          # pull request 4 (same day)
  package.json src/shared/config/{env,playwright,profile-defaults}.ts scripts/refresh-env.sh
  src/{api,ui}/**/ tests/features/** (competition renames, account domain) .github/ docs/ README.md AGENTS.md

bjjeire-terraform-azurerm-aks/          # pull request 5 (code; tfvars by the owner per environment)
  modules/bjj-platform-app-registrations/ main.app-registrations.tf (moved block, outputs)
  main.identity.tf variables.identity.tf variables.cloudflare.tf tests/*.tftest.hcl docs/ README.md
  environments/*/backend.hcl            # last, with the state move (R9)

bjjeire-terraform-gitops-flux-bootstrap/   # owner; not mounted. Sync path and ConfigMap values
```

**Structure decision**: no new layout. Every change is a rename in place, following [data-model.md](data-model.md).

## Delivery order

| Step | Repo | Depends on | Proves |
| ---- | ---- | ---------- | ------ |
| 1 | deploy pull request, then its release | — | `#9184` |
| 2 | terraform code pull request (`moved` block, prefixes, outputs, subjects) | — | quickstart 0.6 |
| 3 | gitops, app and tests pull requests, merged together on the dev-move day | 1 (chart tag) | `#9180`, `#9181`, `#9185`, `#9188` |
| 4 | dev: tfvars, flux-bootstrap, apply, bootstrap | 2, 3 | `#9182`, `#9183`, `#9186`, `#9187` |
| 5 | staging, then production: same as step 4 | 4 passes | `#9182`, `#9187` |
| 6 | state backend move | 5 | SC-006 |

The app pull request is a `feat!:` release, because the environment names change. The deploy and tests pull requests are also `feat!:`, because the chart and package names change.

## Spec change from research

**FR-009 ordering.** The spec said each old cluster is destroyed only after its replacement passes. Research R2 shows the new and old stacks cannot run at the same time: they conflict on the shared Entra apps, Cloudflare DNS and GitHub secrets. Making that possible would mean splitting the Terraform root. Each environment is therefore replaced in place. The safety net is the order: dev must pass before staging, and staging before production. The spec's FR-009 and its "Rebuilding a cluster" edge case are updated in the same change as this plan.

## Complexity Tracking

| Deviation | Why needed | Simpler alternative rejected because |
| --------- | ---------- | ------------------------------------ |
| Environment names follow Spring's relaxed form (`BJJPLATFORM_*`, `…_PUBLICURL`), not `BJJ_PLATFORM_*` | One name per setting, including the CORS origins that bind by index | `BJJ_PLATFORM_*` binds to `bjj.platform.*`, a different tree; mixing forms invites silent misses (R7) |
| A sixth repo (flux-bootstrap) is changed by the owner, outside this workspace | It owns the Flux sync path and the ConfigMaps that Flux substitutes into every app | Moving those into gitops is a separate decision (ADR) and is not needed for a rename |
| Old clusters stop reconciling between the gitops merge and their own apply | One folder tree on `main` keeps the name check and every later change simple | Keeping two trees for weeks duplicates every edit and breaks `#9180` (R5) |

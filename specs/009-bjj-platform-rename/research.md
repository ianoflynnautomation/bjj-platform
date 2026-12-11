# Research: Rename the platform's infrastructure to BJJ Platform

**Spec**: [spec.md](spec.md) · **Date**: 2026-12-07

Surveyed on 2026-12-07 across the five mounted repos:

| Repo | Lines naming the platform |
| ---- | ------------------------- |
| gitops | about 700 |
| deploy | about 570 |
| tests | about 1,360 |
| terraform | the `*.tf` files only; `*.tfvars` are not read (AGENTS.md) |
| app | — |

A sixth repo, `bjjeire-terraform-gitops-flux-bootstrap`, is not mounted. It creates the Flux bootstrap and the `cluster-config` and `workload-identity-config` ConfigMaps (gitops `AGENTS.md`).

## R1. One naming rule

- **Decision**: the platform's name in each form:

  | Form | Name | Example |
  | ---- | ---- | ------- |
  | Kebab case (folders, Kubernetes objects, charts, Azure names that allow hyphens) | `bjj-platform` | `kubernetes/apps/base/bjj-platform` |
  | Snake case (MongoDB databases, Terraform identifiers and outputs) | `bjj_platform` | `bjj_platform_dev` |
  | Squashed, for Azure names that allow no hyphen and for Spring's environment form | `bjjplatform` | `stbjjplatformimgdev01`, `BJJPLATFORM_TENANT` |
  | Label and annotation domain | `bjj-platform.io/` | `bjj-platform.io/sha-env` |
  | Prose | "BJJ Platform" | |

  Every renamed object is listed in [data-model.md](data-model.md).
- **Rationale**: Kubernetes, Azure, MongoDB and Spring each restrict names differently. A single rule per form makes the search in `#9180` mechanical: any remaining `bjjeire`, `bjj-eire`, `bjj_eire` or `BjjEire` is either on the keep list or a miss.
- **Alternatives considered**: `bjjp` as a short form everywhere. Rejected because nobody would recognise it in a dashboard or a resource group.

## R2. How a cluster gets its new name: replaced in place, one environment at a time

- **Decision**: each environment keeps its Terraform state key (`<env>.tfstate`). The owner changes the name variables in that environment's `terraform.tfvars`, and one apply replaces the resource group and everything in it. Azure names cannot change, so a new name means a new resource. The order is dev, then staging, then production. The next environment starts only after the previous one passes `#9182` and `#9187`.
- **Why not "build new, verify, then destroy old"** (the spec's first wording of FR-009): the new and old stacks would compete for resources that exist only once:
  - Entra app registrations, whose identifier URIs stay `api://bjjeire-*` (Out of scope) and must be unique in the tenant;
  - the Cloudflare tunnel's DNS records for the unchanged `bjjeire.com` hostnames;
  - the GitHub Actions secrets and variables that Terraform writes to the app and tests repos.

  Running both stacks side by side would mean splitting the Terraform root into a shared stack and a per-cluster stack. That is a bigger change than the rename, and it buys nothing while there are no live users. Dev being moved and passing first is what lowers the risk for staging and production. **The spec's FR-009 and edge case are amended to match** (see the spec's Clarifications).
- **Alternatives considered**:
  - A new state key per environment, running next to the old one: blocked by the conflicts above.
  - `terraform destroy` followed by `apply`: the same result as a replacing apply, with one more step.

## R3. Terraform: what changes in code and what the owner changes in tfvars

- **In code (this record)**:
  - `modules/bjjeire-app-registrations` becomes `modules/bjj-platform-app-registrations`, and the module block becomes `module.bjj_platform_app_registrations`. A `moved` block keeps the Entra apps from being replaced, because a replaced app registration gets new client ids and drops every consent.
  - The outputs `bjjeire_*` become `bjj_platform_*`. The tests repo's `scripts/refresh-env.sh` follows (FR-012).
  - Prefixes, locals, defaults and the module address change from `bjjeire` to `bjj-platform` in their form (R1):
    - the UAMI prefixes `uami-bjjeire-*`;
    - the federated credential names `fic-bjjeire-*`;
    - the Cloudflare name prefixes `bjjeire-`;
    - the app registration display-name prefixes in `variables.identity.tf`;
    - descriptions.
  - The workload-identity subjects become `system:serviceaccount:bjj-platform-app:bjj-platform-api` and `…:bjj-platform-seeder`. See R4 for an existing mismatch these fix.
  - The unit tests in `tests/*.tftest.hcl` follow the new names.
- **In tfvars (owner only; this container does not read them)**:
  - `resource_group_name`, `aks_cluster_name`, `kv_name`, `storage_images_account_name`, `storage_atest_account_name`;
  - the GitHub repo names: `gha_pr_env_app_repo` becomes `bjj-platform`, and the tests repo becomes `bjj-platform-tests`.

  [data-model.md](data-model.md) gives each target name. Before applying, check that every storage name is free with `az storage account check-name`.
- **Key Vault**: the 24-character limit rules out `kv-bjj-platform-<env>-sdc-01`, so the name is `kv-bjjplatform-<env>-sdc` (at most 23 characters). The old vault is soft-deleted under its old name and does not conflict. Terraform writes the secrets again (`main.app-secrets.tf`, `main.key-vault.tf`). Any secret set by hand must be listed and set again; `outputs.md` already names two.
- **Rationale**: Entra identities are shared across environments and slow to rebuild, so they move by address. Everything scoped to a cluster is rebuilt anyway.

## R4. Problems found during the survey

1. **The workload-identity subject does not match the deployment.** Terraform federates `system:serviceaccount:bjjeire:bjjeire-api`, but gitops deploys the service account `bjjeire-api` in namespace `bjjeire-app`. Token exchange for the API and the seeder therefore cannot work today. The rename sets both sides to `bjj-platform-app:bjj-platform-api` and `bjj-platform-app:bjj-platform-seeder`, and the dev check in [quickstart.md](quickstart.md) proves a token exchange.
2. **The tests repo's GitHub OIDC subject uses the old repo name.** The tests identity is federated with `repo:<org>/bjjeire-tests:…`. GitHub renamed the repo to `bjj-platform-tests`, and a name-only subject follows the new name, so that credential no longer matches. The app repo is unaffected, because it uses the immutable `…@<id>` subject. The tfvars change in R3 fixes the tests repo.
3. **The state backend is platform-named.** The account is `stbjjeiresharedswn01` in `rg-state-shared-swn-01`, it is created outside this stack, and SC-006 covers it. It moves last, after production (R9).

## R5. Gitops: one switch on `main`, old clusters left as they are

- **Decision**: one gitops pull request renames everything (folders, Flux objects, namespace, labels, image policies, databases, chart reference) and replaces `clusters/aks-bjjeire-*` with `clusters/aks-bjj-platform-*`. Once it merges, the existing clusters' Flux sync paths no longer exist. Flux on those clusters reports the path missing and stops reconciling. It neither applies nor prunes anything, so each old cluster keeps running as it was until its Terraform apply replaces it.
- **Rationale**: a rename that lasts for weeks across two folder trees would break the `#9180` search and duplicate every change. Nothing is live, so leaving staging and production unreconciled for a few days costs nothing.
- **Consequence**: previews on dev stop between the merge and the dev move. Merge the gitops pull request on the day of the dev move, right before the apply.
- **Image automation**: the setter markers change from `bjjeire-app:bjjeire-api:tag` to `bjj-platform-app:bjj-platform-api:tag`, and so on. The ImagePolicy names and namespace change with them, otherwise the automation stops writing tags without any error.
- **Labels**: `bjjeire.io/{ephemeral,sha-env,env-id,preview}` becomes `bjj-platform.io/…`. They are read only inside gitops (Kyverno policies, the preview ResourceSet and the sha-env manifests). No other repo reads them; checked with `rg`.

## R6. Deploy: the umbrella chart under a new name

- **Decision**:
  - Rename the folders: `bjj-eire/` becomes `bjj-platform/`, and `bjj-eire-{api,web,mongodb}/` becomes `bjj-platform-{api,web,mongodb}/`.
  - The umbrella `Chart.yaml` name becomes `bjj-platform`. The subcharts keep `bjj-api`, `bjj-frontend` and `bjj-mongodb`. Their `file://` paths follow the folders.
  - Update the release-please `packages` keys and the manifest keys, keeping the current versions. Keep the component tags (`umbrella-v`, `api-v`, …).
  - Update the path maps in `publish-chart.yml`, plus `ci.yml`, Dependabot, Renovate, CODEOWNERS and `scripts/lib/config.sh`, where the default namespace becomes `bjj-platform-app` and the release `bjj-platform`.
  - Release the first chart as `feat!:`. The published name changes, so the release is 0.3.0.
  - The gitops `OCIRepository` points at `oci://ghcr.io/ianoflynnautomation/bjj-platform` with that tag.
- **GHCR**: the first push creates a new package, `bjj-platform`. Its visibility and the read access of Flux's pull secret (`ghcr-pull-secret`) must match the old package. Check this before gitops pins it. The old `bjj-eire` package stays (spec edge case).

## R7. App: settings under the `bjj-platform` prefix

- **Decision**:
  - Spring's property prefix `bjjeire` becomes `bjj-platform`. This touches every `@ConfigurationProperties`, `@ConditionalOnProperty` and `@Value("${bjjeire.…}")`, plus `application*.yml`.
  - Environment names are Spring's relaxed-binding form of the property: `bjj-platform.organisation.slug` is set as `BJJPLATFORM_ORGANISATION_SLUG`. The placeholders that `application.yml` writes out by hand (`${BJJEIRE_ORGANISATION_SLUG:}`, `${BJJEIRE_TENANT:…}`, `${BJJ_EIRE_WRITER_SCOPE:…}`) use the same form, so each setting has exactly one environment name.
  - The full list is in [contracts/settings.md](contracts/settings.md).
- **Why not `BJJ_PLATFORM_*`**: Spring relaxed binding removes the hyphen, so `BJJ_PLATFORM_…` maps to `bjj.platform.…`, a different property tree. Hand-written placeholders could produce `BJJ_PLATFORM_*` for some keys, but the CORS origins (`BJJEIRE_CORS_ALLOWEDORIGINS_0`…) bind by index. Those would then be the only keys in another form.
- **Old names ignored**: nothing maps `BJJEIRE_*` any more. Outside the local profile, `OrganisationSettingsGuard` (#9142) already refuses to start when the organisation's name, slug, public URL or contact email is missing. `#9188` adds the old-names case to `OrganisationSettingsIT`.
- **Trace attribute**: `bjjeire.tenant` becomes `bjj_platform.tenant`. The log field and the metric tag are already called `tenant` and do not change, so dashboards and alerts that filter on `tenant=` keep working.
- **Code names stay** (Out of scope): `com.bjjeire`, `BjjEireProperties`, `src/bjjeire-*` and the `urn:bjjeire:*` problem types. The OpenAPI document does not change, so no contract gate fires.

## R8. Tests repo

- **Decision** (FR-012, FR-013):
  - **Platform names**:
    - `package.json`, README, AGENTS, `.devcontainer` and docs say "BJJ Platform";
    - `refresh-env.sh` reads the `bjj_platform_*` outputs;
    - the account domain `acceptance.bjjeire.test` becomes `acceptance.bjj-platform.test`. It changes in the tests repo and in the app's `seeder/data-test/**` and `SeederIT`, in the same release, because the seed creates those accounts.
  - **The feature name**:
    - `bjjEireCompetition*` page objects, services, schemas and files become `competition*`;
    - the `@bjjeire-competitions-on` tag becomes `@competitions-on`;
    - `BJJEIRE_COMPETITIONS_FLAG` becomes `COMPETITIONS_FLAG`, in `src/shared/config/{env,playwright,profile-defaults}.ts` and every place that sets it.
  - **Kept**: the copy assertions ("BJJ Éire"), `urn:bjjeire:*`, `bjjeire-java/…` paths and `bjjeire/requirements`.
- **Rationale**: the flag setting decides which competition specs run. If it is renamed in the code but not where CI sets it, the `@competitions-on` specs are skipped without failing. The dev run after the move (quickstart step 5) asserts their count is above zero.

## R9. State backend last

- **Decision**: after production has moved, create `stbjjplatformsharedswn01`, which is exactly 24 characters, in `rg-state-shared-swn-01`. Copy the `tfstate` container with `azcopy`. Point `environments/*/backend.hcl` at it and run `terraform init -migrate-state` once for each environment. Check that a `plan` shows no changes. Grant the `gha_terraform` identity the same role on the new account. Delete the old account only after every environment's plan is clean. If the flux-bootstrap repo keeps its state there, it moves in the same step.
- **Rationale**: moving the state while clusters are being replaced would mean two risky changes at once.

## R10. Guarding the rename

- **Decision**: add a `scripts/check-platform-name.sh` (gitops and deploy) or an `npm run check:platform-name` (tests). It searches case-insensitively for `bjj[-_ ]?[eé]ire` and fails on any match outside an allow list kept next to it, one pattern per keep-list reason. Each repo runs it as a CI job and adds that job to its required gate:
  - gitops: the YAML Lint workflow's family;
  - deploy: `ci.yml`;
  - tests: its PR gate.

  This proves `#9180` and keeps the rename from being undone.
- **Alternatives considered**: a one-off search during review. Rejected because the next copied snippet would bring the old name back.

## R11. A decision record

- **Decision**: add ADR-0028, "Infrastructure carries the platform name; organisation names are tenant data". Add its line to `docs/adr/README.md` and a row in the `AGENTS.md` table. ADRs and closed design records written before this one keep their text, because they are history like changelogs (FR-008). The constitution keeps its principles. Its mentions of `bjjeire-gitops` and `bjjeire-deploy` match the clone folder names, which stay.
- **Rationale**: an agent that sees "BJJ Éire" in the gitops values and `bjj-platform` everywhere else could "fix" one of them. The ADR says which is which.

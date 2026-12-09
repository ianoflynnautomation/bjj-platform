# Quickstart: validating the rename

**Spec**: [spec.md](spec.md) · **Plan**: [plan.md](plan.md) · **Names**: [data-model.md](data-model.md)

Run each step only after the previous one passes. Terraform, Flux bootstrap and chart installs are run by the owner, never from the dev container (AGENTS.md).

## 0. Before any merge

1. **Name check** (`#9180`, R10): in each of gitops, deploy and tests, the repo's `check-platform-name` passes. Every match left is on its allow list.
2. **References in other repos** (`#9185`): `rg -n 'bjj-eire|bjjeire-app\b|aks-bjjeire|bjjeire\.io/|BJJEIRE_[A-Z]' /workspaces/bjjeire-{java,tests,terraform-azurerm-aks}` finds only keep-list lines, history (ADRs, closed specs, changelogs) and the app's code names.
3. **App** (`#9188`): `mvn -pl src/bjjeire-api test -Dtest=OrganisationSettingsIT` passes both cases. Then run `mvn clean verify`. The OpenAPI and Pact gates report no change.
4. **Gitops** renders: `./scripts/validate.sh` and `flux-local test` pass on `kubernetes/clusters/aks-bjj-platform-dev-sdc-01`, and `yamllint` passes.
5. **Deploy**: `helm dependency build bjj-platform/artifact && helm lint bjj-platform/artifact`, `helm template … -f values-dev.yaml | kubeconform -strict`, and the chart unit tests all pass.
6. **Terraform**:
   - `terraform test` passes.
   - `make plan ENV=dev` shows the Entra app registrations **moved and updated in place, not replaced**.
   - It shows the resource group, AKS, Key Vault, storage, UAMIs and tunnel **replaced**.
   - It shows **no other changes**.

## 1. Chart

1. Merge the deploy repo's pull request. release-please opens `chore: release` for the umbrella. Merge it.
2. `oras manifest fetch ghcr.io/ianoflynnautomation/bjj-platform:0.3.0` succeeds with Flux's pull-secret credentials (`#9184`). The new GHCR package has the same visibility as `bjj-eire`.

## 2. Dev

1. Set the dev tfvars names from [data-model.md](data-model.md), and the repo names `bjj-platform` and `bjj-platform-tests`. Check that the storage names are free with `az storage account check-name`.
2. Update the flux-bootstrap repo: sync path `kubernetes/clusters/aks-bjj-platform-dev-sdc-01`, and new `cluster-config` and `workload-identity-config` values. The identity client-id outputs are now `bjj_platform_{api,seeder}_identity_client_id`.
3. On the same day, merge the gitops pull request, the app pull request (settings, CI workflows, seed account domain) and the tests pull request.
4. `make apply ENV=dev`, then run the Flux bootstrap.
5. **Checks** (`#9182`, `#9187`, R4):
   - `flux get all -A` shows every Kustomization and HelmRelease ready.
   - `kubectl get ns bjj-platform-app` exists.
   - In the API pod, the database is `bjj_platform_dev` and the seeder job completed.
   - The API pod's projected token exchanges for an Entra token, which proves the workload-identity subject (R4.1).
   - The ImageUpdateAutomation writes a tag change to the new setter markers.
   - The old stack is gone: `az group show -n rg-bjjeire-<env>-sdc-01` and `az aks show -g rg-bjjeire-<env>-sdc-01 -n aks-bjjeire-<env>-sdc-01` both return not found.
6. **Acceptance**: the tests repo's full dev run passes. The `@competitions-on` specs run, and their count is above zero (R8). The `#9186` scenario passes: the header, footer and title say BJJ Éire.
7. **Preview** (`#9183`): label a PR in `bjj-platform` `deploy-preview`. `pr-env-validation` waits on `helmrelease/bjj-platform` in `pr-<n>`, validates it, and `destroy-ephemeral-env` removes it.

## 3. Staging, then production

Repeat step 2.1, then 2.2, then 2.4 and 2.5 for `stg` and then `prod`. The gitops, app and tests changes are already merged.

## 4. State backend (R9)

1. Create `stbjjplatformsharedswn01` and copy the `tfstate` container with `azcopy copy --recursive`. Grant `gha_terraform` its role on the new account.
2. Point each `environments/*/backend.hcl` at it and run `terraform init -migrate-state -backend-config=…`. `make plan ENV=<env>` shows no changes for every environment.
3. Delete `stbjjeiresharedswn01`.

## 5. Done

- **SC-006**: `az resource list --query "[?contains(name,'bjjeire')].name"` returns nothing. Old resource groups and clusters are gone.
- **SC-001**: the name checks are required CI jobs in gitops, deploy and tests.

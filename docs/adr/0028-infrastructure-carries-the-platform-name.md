# ADR-0028: Infrastructure carries the platform name; organisation names are tenant data

- **Status:** Accepted
- **Date:** 2026-12-07
- **Applies to:**
  - `bjjeire-gitops`, `bjjeire-deploy` and `bjjeire-tests`, as a whole;
  - the platform-named resources in `bjjeire-terraform-azurerm-aks`;
  - the API's settings prefix in `src/bjjeire-api/src/main/resources/application*.yml` and `com.bjjeire.api.config`;
  - this repo's preview and teardown workflows;
  - `scripts/check-platform-name.sh` in each delivery repo.

## Context

The GitHub repositories and the images already carry the new name:

- the repositories are `bjj-platform`, `bjj-platform-gitops`, `bjj-platform-deploy`, `bjj-platform-tests` and `bjj-platform-terraform-azurerm-aks`;
- the images are `bjj-platform-api`, `bjj-platform-frontend` and `bjj-platform-seeder`.

Inside the delivery repos, the platform is still called `bjjeire`, `bjj-eire`, `BjjEire` and "BJJ Éire". This covers:

- the gitops folders `kubernetes/apps/base/bjj-eire` and `kubernetes/clusters/aks-bjjeire-<env>-sdc-01`;
- the deploy repo's umbrella chart `bjj-eire`;
- the namespace `bjjeire-app` and the databases `bjjeire_<env>`;
- the `bjjeire.io/` labels and the terraform module `bjjeire-app-registrations`;
- the API's `bjjeire` settings prefix (`BJJEIRE_ORGANISATION_*`).

On 2026-12-04 (spec 007, [ADR-0026](0026-runtime-spa-config-and-tenant-branding.md)) the owner decided that BJJ Éire is one ordinary organisation on the platform, not the platform itself. Its name, slug, domain and contact email are now tenant settings. That leaves two meanings for one word, and both appear in the same values files. An agent that sees `BJJ Éire` beside `bjj-platform` in the same file could "fix" either one. Renaming the organisation would change what visitors see on bjjeire.com and who sends its mail. Leaving a platform name as `bjjeire` would confuse the platform with one of its tenants ([ADR-0022](0022-namespace-and-database-per-organisation.md)).

Spec 009 ([specs/009-bjj-platform-rename/](../../specs/009-bjj-platform-rename/spec.md)) records the rename. Production has no live users yet (owner, 2026-12-03), so the clusters can be rebuilt and the data reseeded.

## Decision

**A name that means the software or its delivery is a platform name**, and it is `bjj-platform`. In prose it is "BJJ Platform". The full old → new map is [data-model.md](../../specs/009-bjj-platform-rename/data-model.md). Platform names are:

- repositories, images and Helm charts (the umbrella chart is `oci://ghcr.io/ianoflynnautomation/bjj-platform`);
- clusters and resource groups (`aks-bjj-platform-<env>-sdc-01`, `rg-bjj-platform-<env>-sdc-01`). Azure resources whose rules forbid hyphens or long names use `bjjplatform`;
- the namespace `bjj-platform-app` and the databases `bjj_platform_<env>`;
- Flux objects, ServiceAccounts, network and authorization policies, alerts and dashboards;
- label and annotation keys under `bjj-platform.io/`;
- the API's settings prefix `bjj-platform`. Its environment form is `BJJPLATFORM_*`, which is Spring's relaxed-binding form ([contracts/settings.md](../../specs/009-bjj-platform-rename/contracts/settings.md)). The API reads no old name, and it refuses to start outside the `local` profile without its organisation settings (`#9188`).

**A name that means one organisation is tenant data.** It stays as the organisation set it. BJJ Éire keeps:

- the name "BJJ Éire" and the slug `bjjeire`;
- `bjjeire.com` and its subdomains;
- its contact email and mail sender.

**The keep list.** These names may still say `bjjeire`, each for its reason:

- the BJJ Éire organisation's values, above;
- names owned by outside systems: the `MyBjjEire` GitHub team, the `bjjeire` GitHub App and its private-key file `bjjeire.private-key.pem` (until the owner renames the App on GitHub), the `bjjeire/requirements` GitLab project, the `bjjeire.com` DNS zone, and the Entra identifier URIs and audiences `api://bjjeire-*`. Changing those URIs changes the sign-in contract ([ADR-0012](0012-competitor-identity-second-issuer.md), [ADR-0023](0023-platform-athlete-identity.md)) and needs its own record. The app registrations' display names do become `bjj-platform-*`. In `bjjeire-terraform-azurerm-aks` the module builds the API audience from the API display name (`modules/bjjeire-app-registrations/main.tf`, `api_audience`), so the audience must first get a name of its own that stays `bjjeire-api`. A test there asserts that the URI is unchanged (spec 009 tasks T019, T023);
- repositories outside this rename, such as `bjjeire-terraform-gitops-bootstrap` (formerly `bjjeire-terraform-gitops-flux-bootstrap`), which the owner keeps and which the gitops docs link to by name;
- the local clone folders (`/workspaces/bjjeire-*`) and the `BJJ_EIRE_*_ROOT` variables;
- the app's code names: `com.bjjeire`, `BjjEire*` types, `src/bjjeire-*`, `urn:bjjeire:*` problem types and the `BjjEireCompetition*` collections. A later record covers them;
- release history: changelogs, released tags, git history, ADRs accepted before this one, and closed design records. They record what was true when they were written, and they are not rewritten.

Each delivery repo runs `scripts/check-platform-name.sh` (in the tests repo, `npm run check:platform-name`) as a required CI job. The script searches case-insensitively for `bjj[-_ ]?[eé]ire` and fails on any match that is not in the `check-platform-name.allow` file beside it. That file has one pattern per keep-list reason.

## Consequences

- A reader sees one name per meaning. `bjj-platform` is the software, and a tenant's own name is its data.
- The name check stops a copied snippet from bringing the old name back. A new legitimate exception goes into the allow file with its reason, and nowhere else.
- Each environment is rebuilt in place, in the order dev, staging, production. Its cluster, resource group, namespace and database are recreated, and the data is reseeded. The old and new stacks cannot run side by side, because they share the Entra apps, the Cloudflare DNS and the GitHub secrets (spec 009 research R2).
- Old chart versions stay in the registry under `bjj-eire`. Nothing deletes them.
- If someone renames the organisation's values to "BJJ Platform", bjjeire.com shows the wrong brand and its mail comes from the wrong sender (`#9186`).
- If someone restores a `BJJEIRE_*` setting name, the API ignores it and refuses to start without its organisation. If someone adds an alias from the old names, the two names drift apart and a typo passes silently.
- If someone renames the API display-name prefix without decoupling the audience, the identifier URI becomes `api://bjj-platform-api-<env>`. Tokens then carry an audience the API does not accept, and every organiser and account sign-in fails.
- If someone restores an old Flux path or namespace, the cluster stops reconciling, or the preview pipeline waits on a HelmRelease that no longer exists.

## Alternatives considered

- **Rename only folders and prose, and keep clusters, namespaces and databases.** This was rejected (owner, 2026-12-07, spec 009 Q1–Q2). Two names would stay in the places that are hardest to rename later, after there are users.
- **Keep reading the old setting names as an alias.** This was rejected. An alias hides a mistake in an environment, and the startup refusal is the safety net.
- **Rename the organisation as well.** This was rejected because it contradicts the 2026-12-04 decision that BJJ Éire is a tenant.
- **Review the rename once, with no CI check.** This was rejected (spec 009 research R10). The next copied snippet would bring the old name back.
- **Rename the app's code names in the same change.** This was deferred. That change touches every Java package and collection, and it is not needed to give the delivery repos one name. It becomes worthwhile when the code names are the last place the old platform name remains.

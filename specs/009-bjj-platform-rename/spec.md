# Feature Specification: Rename the platform's infrastructure to BJJ Platform

**Feature Branch**: `009-bjj-platform-rename`

**Created**: 2026-12-07

**Status**: Accepted. Slice 0 (records) is built: requirement ids in `specs/stc/platform/`, ADR-0028, and the naming rule in the living spec [specs/features/platform.md](../features/platform.md) (User Story 10). Slice 1 (deploy) is built and committed on its branch; slice 2 (terraform code) and slice 3 (gitops) are built, uncommitted; slice 4 (app settings, CI and seed) is committed; slice 5 (tests repo) is built, uncommitted, apart from `.env.dev.example`, which the owner edits. Slices 6–7 are open.

**Input**: User description: "we need to continue with regarding and I want to rename all bjjeire with bjj-platform, BjjEire comments with Bjj Platform etc. in all bjjeire-gitops and bjjeire-deploy repos. for example /workspaces/bjjeire-gitops/kubernetes/apps/base/bjj-eire should be /workspaces/bjjeire-gitops/kubernetes/apps/base/bjj-platform and /Users/ianoflynn/Sources/bjjeire-deploy/bjj-eire /Users/ianoflynn/Sources/bjjeire-deploy/bjj-platform"

## Clarifications

### Session 2026-12-07

- Q: Cluster and resource group names (`aks-bjjeire-<env>-sdc-01`, `rg-bjjeire-*`) and the folders named after them? → A: Rename them now. Terraform rebuilds every cluster under the new name, and Flux is bootstrapped again.
- Q: The namespace `bjjeire-app` and the databases `bjjeire_<env>`? → A: Rename them to `bjj-platform-app` and `bjj_platform_<env>`, and reseed the data. There are no live users yet.
- Q: Settings the app reads by name (`BJJEIRE_ORGANISATION_*`, `BJJEIRE_CORS_ALLOWEDORIGINS_*`)? → A: Rename them to the platform name, with a matching change in the app repo in the same release.
- Plan (2026-12-07): each environment is replaced in place, not built beside the old one, because the two would conflict on the shared Entra apps, Cloudflare DNS and GitHub secrets. Order is the safety net: dev, then staging, then production (research R2).

## Context

The rebrand is already under way. The GitHub repositories are `bjj-platform`, `bjj-platform-gitops`, `bjj-platform-deploy`, `bjj-platform-tests` and `bjj-platform-terraform-azurerm-aks`, and the images are `bjj-platform-api`, `bjj-platform-frontend` and `bjj-platform-seeder`. Inside the two delivery repos, the gitops repo and the deploy repo, the platform is still named `bjjeire`, `bjj-eire`, `BjjEire` and "BJJ Éire". That is about 700 lines in the gitops repo and 570 in the deploy repo. The name appears in folders, Flux objects, Helm chart names, labels, alert and dashboard names, docs and comments.

The owner decided on 2026-12-04 (spec 007) that BJJ Éire is an ordinary organisation on the platform, not the platform itself. This record renames what belongs to the platform. It keeps what belongs to the BJJ Éire organisation.

## User Scenarios & Testing *(mandatory)*

User stories are prioritized journeys. Each story is independently testable.

### User Story 1 - The platform has one name in its delivery repos (Priority: P1)

An operator or contributor opens the gitops, deploy or tests repo. Every folder, release, chart, label, alert, dashboard, doc and comment that means the platform says `bjj-platform` or "BJJ Platform". A path like `kubernetes/apps/base/bjj-eire` is now `kubernetes/apps/base/bjj-platform`, and the deploy repo's `bjj-eire/` chart folder is now `bjj-platform/`.

**Why this priority**: The repos already carry the new name on the outside and the old one inside. Two names for one thing cost every reader a translation step. They also invite a new tenant's name (ADR-0022) to be confused with the platform's.

**Independent Test**: Search the gitops, deploy and tests repos for `bjjeire`, `bjj-eire`, `BjjEire`, `BJJ Éire` and `BJJ Eire`, case-insensitive. Every hit is in the keep list (FR-006) or in release history (FR-008).

**Acceptance Scenarios** (one GitLab issue each, `#9180`, matching `specs/stc/platform/spec.md` when this record is accepted. The epic stays on that file's **Requirements** line. Ids are provisional; `bjjeire/requirements` does not have them yet):

1. **`#9180`**: **Given** the gitops, deploy and tests repos after the rename, **When** someone searches them for the old platform name in any spelling, **Then** every match is on the keep list or in release history
2. **`#9181`**: **Given** a folder, file, Flux object, chart, label, alert or dashboard whose name meant the platform, **When** the rename lands, **Then** it is named with `bjj-platform`, and prose that named the platform says "BJJ Platform"

---

### User Story 2 - Nothing breaks when the names change (Priority: P1)

Flux reconciles the dev, staging and production clusters after the rename. The site works as before. A pull request preview still comes up, passes its checks and is torn down. Charts still publish and release.

**Why this priority**: A rename is worth nothing if it takes a cluster down or silently stops a pipeline. A renamed folder or chart that something still points at is the expected failure.

**Independent Test**: After the rename, each cluster reports every Flux object ready. The site's smoke journey passes on dev. A labelled pull request in `bjj-platform` gets a preview, passes `pr-env-validation` and is destroyed. Each renamed chart publishes a release.

**Acceptance Scenarios**:

1. **`#9182`**: **Given** each cluster after the rename, **When** Flux reconciles, **Then** every Kustomization and HelmRelease is ready, and visitors, competitors and organisers notice no difference on the site
2. **`#9183`**: **Given** a pull request labelled for a preview, **When** the preview pipeline runs, **Then** the preview is created under its new names, validated and destroyed, with no step still waiting on an old name
3. **`#9184`**: **Given** the renamed charts, **When** a chart change merges in the deploy repo, **Then** release-please opens a release under the new name, the chart publishes, and the gitops repo pins and pulls it
4. **`#9185`**: **Given** any other repo that names a renamed object (the app repo's CI workflows, the tests repo, the terraform repo's docs), **When** the rename lands, **Then** those references change in step, so nothing waits on, pulls or links to the old name
5. **`#9187`**: **Given** an environment moved to its renamed cluster, namespace and database, **When** the move is complete, **Then** the site is served from `aks-bjj-platform-<env>-sdc-01`, namespace `bjj-platform-app` and database `bjj_platform_<env>`, filled by the seeder, and the old cluster and resource group are destroyed
6. **`#9188`**: **Given** the app configured only with the old `BJJEIRE_*` setting names, **When** it starts, **Then** it refuses to start and names the missing organisation settings. **Given** the new names, **Then** it starts and presents the configured organisation

---

### User Story 3 - BJJ Éire stays itself (Priority: P2)

BJJ Éire is one organisation on the platform. Its name, slug, web address and contact email are the organisation's data. They do not become "BJJ Platform".

**Why this priority**: Renaming the organisation would change the brand visitors see on bjjeire.com and the sender of its mail. That contradicts the owner's 2026-12-04 decision.

**Independent Test**: After the rename, the organisation settings in each environment still say "BJJ Éire", slug `bjjeire`, `https://bjjeire.com` and its own contact email. The site's header and mails still say BJJ Éire.

**Acceptance Scenarios**:

1. **`#9186`**: **Given** the BJJ Éire organisation's values in each environment, **When** the rename lands, **Then** its name, slug, domains and contact email are unchanged and the site still presents itself as BJJ Éire

---

### Edge Cases

- **A renamed published chart.** Old chart names stay in the registry with their history. Nothing deletes them. The gitops repo moves to the new name in the same change that renames the folder.
- **Renamed Flux objects.** Flux prunes objects that were renamed and creates them again under the new name. Anything that held state under the old name (a PVC, a Secret synced by an ExternalSecret, an image automation marker) must either be kept or be safe to recreate. This record lists each one before it lands.
- **Release history.** Changelogs and released tags record what was true when they were written. They are not rewritten.
- **A preview that is open during the cut-over.** Previews created under the old names are torn down before the cut-over or left to expire. They are not migrated.
- **Third-party names.** The GitHub team `MyBjjEire/infra-team` and the `bjjeire.com` DNS zone belong to outside systems. They change only if the owner renames them there first.
- **Azure name rules.** Some Azure names cannot hold a hyphen or run past 24 characters: storage accounts take lowercase letters and digits only, and Key Vaults take at most 24 characters. Those resources use the closest legal form, such as `bjjplatform`. The plan lists each one.
- **Rebuilding a cluster.** A renamed cluster is a new cluster, and it replaces the old one in the same step. Everything tied to the cluster must be created again and pointed at the new one:
  - its identities and their GitHub OIDC federated credentials;
  - Key Vault secrets and the ExternalSecrets that read them;
  - the Flux bootstrap;
  - DNS records and the Cloudflare tunnel;
  - TLS certificates.

  Dev goes first, then staging, then production. The site is unavailable while production moves, which is acceptable because there are no live users yet.
- **Reseeded data.** The renamed databases start empty and are filled by the seeder. Data in the old databases is not carried over. No environment holds anything that must be kept (owner, 2026-12-03).
- **Renamed settings.** The app reads only the new setting names. An environment left with only the old names would start without its organisation or allowed origins. The app must refuse to start in that case, so the mistake cannot pass silently.
- **Local clone folders.** `/workspaces/bjjeire-gitops`, `/workspaces/bjjeire-deploy` and the `BJJ_EIRE_*_ROOT` variables are where the dev container mounts the repos. They are not part of this rename, so only paths inside the repos change.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Every folder and file name in the gitops and deploy repos that names the platform MUST use `bjj-platform`. For example, `apps/base/bjj-eire` becomes `apps/base/bjj-platform`, `apps/base/bjj-eire-preview` becomes `apps/base/bjj-platform-preview`, `docs/bjj-eire.md` becomes `docs/bjj-platform.md`, and the deploy repo's `bjj-eire/`, `bjj-eire-api/`, `bjj-eire-web/`, `bjj-eire-mongodb/` and `manifests/bjj-eire-*` become `bjj-platform*`.
- **FR-002**: Every Kubernetes and Flux object name that names the platform MUST use `bjj-platform`. This covers Kustomizations, HelmReleases, OCIRepositories, ResourceSets and their input providers, image automation, receivers, network policies, authorization policies, Kyverno policies, PrometheusRules, Grafana dashboards and runner scale-set releases.
- **FR-003**: The umbrella chart MUST be published as `bjj-platform`. Its release-please package paths MUST follow the renamed folders, and the gitops repo MUST pull the umbrella chart under the new name. The subcharts `bjj-api`, `bjj-frontend` and `bjj-mongodb` already carry no old name and keep their names.
- **FR-004**: Custom label and annotation keys under `bjjeire.io/` MUST move to `bjj-platform.io/`, together with every selector, policy and pipeline that reads them.
- **FR-005**: Prose in docs, READMEs, agent instructions, ADRs and comments that names the platform MUST say "BJJ Platform". `BjjEire`, `BJJ Éire` and `BJJ Eire` become "BJJ Platform" wherever they mean the platform. Links that name a repo MUST use its current `bjj-platform-*` name.
- **FR-006**: The rename MUST keep, and the search in `#9180` MUST accept, names that belong to the BJJ Éire organisation or to an outside system:
  - the organisation's name, slug, domains (`bjjeire.com` and its subdomains) and contact email;
  - the `MyBjjEire` GitHub team, and the `bjjeire` GitHub App with its private-key file name, until the owner renames the App on GitHub;
  - repositories outside this rename, such as `bjjeire-terraform-gitops-bootstrap` (formerly `bjjeire-terraform-gitops-flux-bootstrap`; GitHub redirects the old name);
  - the hand-made Entra groups `grp-bjjeire-aks-admins` and `grp-bjjeire-internal-users`, until the owner renames them in Entra and in tfvars;
  - the app's code names (see Out of scope);
  - the local clone folder names and the `BJJ_EIRE_*_ROOT` variables;
  - in the tests repo:
    - copy the site shows for the organisation ("BJJ Éire" in assertions);
    - names the app still serves, such as the `urn:bjjeire:*` problem types;
    - paths into the app repo's clone (`bjjeire-java/…`, `src/bjjeire-app`);
    - the `bjjeire/requirements` GitLab project;
  - Entra app registration identifier URIs and token audiences, such as `api://bjjeire-athlete` (see Out of scope).
- **FR-007**: The rename MUST land in each repo that refers to a renamed name in the same release as the rename. This includes the app repo's preview and teardown workflows (`flux-helmrelease: bjj-eire`, `ResourceSetInputProvider bjj-eire-prs`), the tests repo, and the terraform repo's docs and descriptions.
- **FR-012**: The tests repo MUST be renamed the same way as the gitops and deploy repos. Its package name, descriptions, docs, agent instructions, workflows and comments that name the platform become `bjj-platform` or "BJJ Platform". Its test account domain `acceptance.bjjeire.test` becomes `acceptance.bjj-platform.test`. Its script that reads terraform outputs MUST follow any output that FR-009 renames, such as `bjjeire_tests_client_id`.
- **FR-013**: Test code in the tests repo that still uses the retired "BJJ Éire competitions" feature name MUST use the plain feature name `competition`, matching the app's spec 007 rename and ADR-0015. This covers page objects, services, schemas, file names, the `@bjjeire-competitions-on` tag and the `BJJEIRE_COMPETITIONS_FLAG` setting. Every workflow and environment that sets that setting MUST change with it, so no competition journey is skipped by mistake.
- **FR-008**: Changelogs, released tags and git history MUST NOT be rewritten.
- **FR-009**: Clusters, resource groups and the other Azure resources that terraform names after the platform MUST be renamed. For example, `aks-bjjeire-<env>-sdc-01` becomes `aks-bjj-platform-<env>-sdc-01` and `rg-bjjeire-<env>-sdc-01` becomes `rg-bjj-platform-<env>-sdc-01`. This also covers identities, Key Vaults and storage accounts. The gitops folders named after the clusters (`clusters/aks-bjjeire-*`, `overlays/aks-bjjeire-*`) MUST follow. Each environment is replaced under its new names in one step, which removes the old cluster and creates the new one. The order is dev, staging, production. An environment starts only after the one before it passes `#9182` and `#9187`. The old and new stacks cannot run side by side, because they share the Entra apps, the Cloudflare DNS and the GitHub secrets (plan research R2). The Entra apps keep their identity and are only renamed.
- **FR-010**: The app namespace `bjjeire-app` MUST become `bjj-platform-app`. The databases `bjjeire_dev`, `bjjeire_stg`, `bjjeire_prod` and `bjjeire_preview` MUST become `bjj_platform_dev`, `bjj_platform_stg`, `bjj_platform_prod` and `bjj_platform_preview`. Each environment's data is reseeded and nothing is migrated. Service addresses that contain the namespace, such as `bjj-api.bjjeire-app.svc.cluster.local`, MUST follow.
- **FR-011**: Settings the app reads by name MUST use the platform name, together with a matching change in the app repo in the same release. This covers `BJJEIRE_ORGANISATION_*` and `BJJEIRE_CORS_ALLOWEDORIGINS_*`, and every other environment setting under the app's `bjjeire` settings prefix. The app MUST stop reading the old names, and MUST refuse to start if its organisation settings are missing.

### Key Entities

- **Platform name**: what the software and its delivery are called. It becomes `bjj-platform` in names and "BJJ Platform" in prose.
- **Organisation name**: what one tenant is called. BJJ Éire keeps its own (spec 007, ADR-0026).
- **Keep list**: the names FR-006 allows to stay, each with its reason.
- **Environment**: dev, staging, production, and previews on dev. Each has one cluster, one app namespace and one database, and all three are renamed (FR-009, FR-010).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A case-insensitive search of the gitops, deploy and tests repos for the old platform name returns only lines on the keep list or in release history.
- **SC-002**: After the rename, every Flux object is ready on each cluster, and the site's smoke journey on dev passes with nothing missing.
- **SC-003**: The first preview after the rename is created, validated and destroyed with no manual step.
- **SC-004**: Each renamed chart has one published release under its new name, and that is the release the gitops repo pins.
- **SC-005**: Visitors see BJJ Éire exactly as before, with the same name, address and mail sender.
- **SC-006**: No Azure resource, namespace, database or app setting still carries the old platform name once production has moved, apart from the keep list, and the old clusters and resource groups are destroyed.

## Acceptance Coverage *(mandatory)*

Visitor-observable scenarios are proven at T6 by Playwright in `bjjeire-tests`.
Its `playwright-test-planner` reads this section and turns the listed requirement issues into
scenarios. Those issues are GitLab issues in `bjjeire/requirements`. CI stays on GitHub.

- **Acceptance spec**: `bjjeire-tests/specs/features/platform.md`
- **T6 (bjjeire-tests)**:
  - `#9182` and `#9187`: the existing smoke, competition and merch journeys, run against each environment after it moves.
  - `#9186`: one planned scenario that checks the organisation is still BJJ Éire.
  - `#9183`: the preview pipeline itself.
  - The same run proves that the competition journeys still run after the FR-013 tag and setting rename: none is skipped.
- **Lower tiers only**: `#9180` and `#9181` are a repo search and a review, run as a CI check in the gitops and deploy repos. `#9184` is the deploy repo's release pipeline. `#9185` is a cross-repo search, run before the pull requests merge. `#9187` is the terraform plan and the post-move check in each environment. `#9188` is T2: an app startup test with the old names and with the new ones.

## Assumptions

- "Regarding" in the request means the rebrand that started with the repo and image renames.
- "BJJ Platform" is a working name. Spec 007 says the platform's final name is undecided. If the name changes again, this record's keep list and search are reused.
- The rename covers the gitops, deploy and tests repos, the Azure resources the terraform repo names after the platform (FR-009), and the app's setting names (FR-011). Elsewhere, repos change only where they refer to a renamed object (FR-007).
- Production has no live users (owner, 2026-12-03). Rebuilding clusters, recreating objects and reseeding data are therefore acceptable.
- Order of work:
  1. The deploy repo publishes the renamed charts.
  2. Terraform creates the renamed dev cluster.
  3. The gitops and app repo changes land together, the app accepting the new setting names.
  4. The tests repo's rename (FR-012, FR-013) lands with the dev move, so the dev run uses the new tag, setting and account domain.
  5. Staging, then production, repeat steps 2–3.
  6. The old clusters are destroyed last.
- Deploy remains Flux / AKS / MongoDB unless an ADR says otherwise.

## Out of scope

- The app's code names (`com.bjjeire`, `src/bjjeire-app`, `src/bjjeire-api`, the `BjjEire…` collection names). They belong to a later record.
- Entra app registration identifier URIs and token audiences (`api://bjjeire-*`). Changing them changes the sign-in contract (ADR-0012, ADR-0023) and needs its own record. Their display names may follow the rename.
- The `bjjeire.com` domain and the BJJ Éire organisation's own values (FR-006).

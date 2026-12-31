# Spec-To-Check overlay

Machine-readable check catalogs for agentic TDD. Behavioural SSOT remains
[`specs/features/`](../features/). Database SSOT remains
[`specs/database-contracts/`](../database-contracts/).

Generic SDD docs call this tree `docs/specs/stc/`. In this repository it
lives here so it sits next to the living specs ([ADR-0010](../../docs/adr/0010-spec-driven-development-and-agentic-workflows.md))
and is not buried under `docs/` (CI `paths-ignore`).

Strategy: [docs/testing-strategy.md](../../docs/testing-strategy.md).
Template: [.specify/templates/stc-check.template.md](../../.specify/templates/stc-check.template.md).

```
specs/stc/<feature>/
├── spec.md            # GitLab issue ids, Gherkin, owning test tier
├── contract.yaml      # routes, auth, filters, write rules, API and UI invariants
└── traceability.md    # issue → test path → implementation path
```

`contract.yaml` does not repeat the stored document. Fields, enums, indexes and
stored-data rules (coordinate order, `isAvailable`, TTL) are in
`specs/database-contracts/<entity>.md`, which `pointers.database` links to. The
database contract links back for routes and write rules.

Requirement ids are GitLab issues in `bjjeire/requirements`. The numbers in these files are placeholders until the issues exist. Gyms are epic `&1` (`#1001`–`#1016`). Events are `&2` (`#2001`–`#2017`). Competitions are `&3` (`#3001`–`#3005`). Shop (the store directory, formerly Stores) is `&4` (`#4001`–`#4007`). BJJ Éire merch is a new epic (`#6001`–`#6028`, provisional). BJJ Éire competitions are `&11` (`#5001`–`#5042`). Accounts and order history is a new epic (`#7001`–`#7034`, provisional; `specs/004-accounts-order-history/`). The organiser's admin area is a new epic (`#8001`–`#8006`, provisional). The platform is a new epic (`#9001`–`#9016` for spec 006, provisional; spec 007 takes `#9101`–`#9163`, provisional; spec 008's draft reserves `#9170`–`#9172`; the umbrella spec 005's Story 2 reserves `#9173`–`#9178`; spec 009 takes `#9180`–`#9188`, provisional; the light and dark themes take `#9190`–`#9197`, provisional; spec 010, gym management and insights, reserves `#9200`–`#9339`, provisional). Spec 006 withdrew gyms (`#1001`–`#1016`), events (`#2001`–`#2017`), the competition directory (`#3001`–`#3005`) and the store directory (`#4001`–`#4004`, `#4006`, `#4007`), keeping their ids. CI stays on GitHub. The epic stays in the header. A row cites the issue.

If `spec.md` disagrees with `specs/features/<feature>.md`, the feature spec
wins and this overlay is updated in the same PR.

| Feature | Overlay |
|---|---|
| Gyms (withdrawn, spec 006) | [gyms/](gyms/) |
| Events (withdrawn, spec 006) | [events/](events/) |
| Competitions (BJJ Éire competitions; the directory is withdrawn; spec 007 slice 1 serves `/api/v1/competition` and flag `Competitions`) | [competitions/](competitions/) |
| Shop (BJJ Éire merch; the store directory is withdrawn) | [shop/](shop/) |
| Platform (closure page, navigation, home routing, academies; spec 006) | [platform/](platform/) |
| Accounts and order history | [accounts/](accounts/) |
| Admin (the organiser's one admin area) | [admin/](admin/) |
| Gym (spec 010, planned; nothing served until slice S2) | [gym/](gym/) |
| Insights (spec 010, planned; nothing served until slice S5) | [insights/](insights/) |

# Spec Kit configuration

Official home for [GitHub Spec Kit](https://github.com/github/spec-kit) in this
repository. The CLI reads **this directory** (`.specify/`), not `.spec-kit/`.

Initialised with the Claude integration (CLI 1.3.2):

```
specify init --here --force --integration claude --non-interactive --ignore-agent-tools
```

The Claude integration writes skills to `.claude/skills/speckit-*`. That path
is a symlink, so they land in `.agents/skills/` with every other skill. It does
not touch `AGENTS.md`, `CLAUDE.md`, or `memory/constitution.md`.

| Path | Owner | Role |
|---|---|---|
| `memory/constitution.md` | us | Non-negotiable principles (already true of the code) |
| `rules/` | us | Language digests for agents and gh-aw (long form remains `.claude/rules/`) |
| `templates/overrides/` | us | Project templates; the resolver uses these before the core ones |
| `templates/stc-check.template.md` | us | Spec-To-Check overlay template (`specs/stc/<feature>/`) |
| `templates/*-template.md` | CLI | Stock core templates; refreshed by `specify init` |
| `scripts/`, `workflows/`, `integrations/`, `integration.json`, `init-options.json` | CLI | Generated; do not hand-edit |
| `../.agents/skills/speckit-*` | CLI | Generated Claude skills; do not hand-edit |
| `../specs/` | us | Living specifications + `specs/stc/` check catalogs |

Change a project template in `templates/overrides/`, never in the core
`templates/*-template.md`. The CLI overwrites the core files, and
`scripts/bash/resolve-template.sh` reads the overrides first.

To upgrade, update the CLI and re-run the `init` command above. Then check
that `git diff` touches only CLI-owned paths.

The default flow is `/spec` → `/clear` → `/build-feature` (see `AGENTS.md`). Use
Spec Kit only to design a large change, to a new capability or to one that
already has a living file. Each change gets its own `specs/###-slug/` directory:

```
/speckit-specify …
/speckit-clarify        (optional)
/speckit-plan …
/speckit-tasks …
/speckit-analyze        (optional)
/clear
/build-feature specs/###-slug/spec.md
```

Do not use `/speckit-implement`, `/speckit-checklist`, `/speckit-converge`, or
`/speckit-constitution`. `/build-feature` keeps the failing-test-first order,
requirement issue traceability and the independent `spec-verifier` review. It then writes the
result back into the living spec. Checklist quality is the `/spec` interview. The constitution
changes through an ADR.

`specify init` restores stock skills and `workflows/`. Re-apply these pins before committing
an upgrade:

- Delete `.agents/skills/speckit-checklist/`, `speckit-converge/`, and `speckit-constitution/`.
- In `speckit-implement/SKILL.md`, set `user-invocable: false` and `disable-model-invocation: true`, set the description to say the skill is disabled, and keep the "This skill is disabled" line under the frontmatter.
- In `speckit-analyze/SKILL.md`, the next action after critical findings is `/clear` then `/build-feature`, not `/speckit-implement`.
- In `speckit-tasks/SKILL.md`, keep the project pin under the frontmatter and the "Tests are required" line. The stock skill marks tests optional and would drop Phase 2 of `templates/overrides/tasks-template.md`.
- `.specify/workflows/speckit/workflow.yml` stops after tasks on a handoff gate. The stock file's last step is `speckit.implement`. `workflow-registry.json` describes that stop.
- Remove the three deleted skills from `.specify/integrations/claude.manifest.json` if init puts them back.
- Do not restore `.spec-kit/`. The CLI reads `.specify/`.
- Do not restore the generic skills removed from `.agents/skills/`. `AGENTS.md` names the kept set.

Do not install the Spec2Cloud `verify`/`deploy` extension until it is
rewritten for Flux + Mongo. The constitution forbids generating `azure.yaml`
or Cosmos scaffolding. `templates/FEATURE_SPEC.template.md` and
`templates/ARCHITECTURE_SPEC.template.md` were that layout and are not part of this flow.

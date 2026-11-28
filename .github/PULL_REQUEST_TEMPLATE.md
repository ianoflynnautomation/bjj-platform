<!--
Agents write the code here; humans own the spec and the merge.
The agent that built the change fills this in from its /build-feature report. The reviewer reads
"Review focus" first, then checks the evidence. Delete sections that don't apply.
Title: Conventional Commits (`feat:`, `fix:`, `feat!:`, `chore:`, `docs:`).
-->

## Spec

<!-- No behaviour change without a spec (AGENTS.md, ADR-0010). -->

- **Spec:** `specs/features/<feature>.md` <!-- or the Spec Kit design: specs/###-slug/spec.md -->
- **Slice / story:** <!-- e.g. Slice 4, US7 -->
- **Kind:** <!-- feature · bug fix (names the requirement issue its failing test protects) · refactor (no behaviour change) · data · docs/tooling -->

## Summary

<!-- Two or three sentences: what a visitor, organiser or operator can now do, and why. -->

## Review focus

<!--
What the agent wants a human to decide or look at. Be specific.
- Decisions the agent made that the spec did not settle (and the option it chose)
- Anything that changes architecture, data shape or the public API
- Assumptions, and anything it could not verify
"Nothing beyond the evidence below" is a valid answer.
-->

## Requirement issues

<!-- One row per issue. One owning tier per issue, matching specs/stc/<feature>/traceability.md. -->

| Issue | Owning tier | Test | Result |
| ----- | ----------- | ---- | ------ |
| `#NNNN` | T? | `path/to/test` (`case name`) | PASS |

## Evidence

### Verification

<!-- The commands the agent ran in the dev container, with the tail of their output. No claim without output. -->

```text
npm run lint && npm run typecheck && npm test && npm run test:integration
mvn clean verify
```

### Independent checks

- **spec-verifier** (fresh context): <!-- PASS on all issues · rounds run · findings fixed -->
- **qa-subagent** (real browser, local stack): <!-- PASS / FAIL / NOT CHECKED per check, flags used, bugs found and fixed · or N/A: no visible change -->
- **Not verified:** <!-- what no tier or check covered, and why -->

## Contracts and decisions

- [ ] HTTP surface unchanged, or the contract was updated first and the SPA fixed in the same PR (ADR-0002)
- [ ] Document shape unchanged, or `specs/database-contracts/`, the seeder `_template.json` and the SPA types moved together
- [ ] ADRs touched or followed: <!-- e.g. ADR-0016 --> · new ADR: <!-- or none -->
- [ ] New CI job is in `pr_complete.needs` / `main_complete.needs` (ADR-0003), or no new job

## Living spec

- [ ] `specs/features/<feature>.md` describes what shipped
- [ ] `specs/stc/<feature>/spec.md` and `traceability.md` list every issue and its owning test
- [ ] Spec Kit spec status set to `Implemented — living spec: …` (or N/A)

## Acceptance coverage (`bjjeire-tests`)

<!-- Scenarios added to /workspaces/bjjeire-tests/specs/features/<feature>.md for /cover-feature, one line each,
     with the flags or seed they need. Or: none needed, because <lower tier owns it>. -->

## UI

<!-- Visible changes only: screenshots in light, dark and competition themes (ADR-0011), and at phone width. -->

---

## Data PRs (gyms, events, competitions, stores)

<!-- Delete for code PRs. -->

- [ ] Based on `seeder/data/<entity>/_template.json` (or `/add-gym`)
- [ ] Coordinates are GeoJSON `[longitude, latitude]`; `isAvailable` is `true` or `false`, never `null`
- [ ] Validated: `java -jar src/bjjeire-api/target/bjjeire-api-*.jar --spring.profiles.active=seeder --validate`
- [ ] Source: the entity's own public website or social media (link in the summary)
- [ ] **Affiliation disclosure**: I am not an owner or employee of the entity, or I have disclosed it in the summary

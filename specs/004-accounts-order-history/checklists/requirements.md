# Specification Quality Checklist: BJJ Éire Accounts and Order History

**Purpose**: Validate specification completeness and quality before proceeding to planning
**Created**: 2026-11-29
**Feature**: [spec.md](../spec.md)

## Content Quality

- [x] No implementation details (languages, frameworks, APIs)
- [x] Focused on user value and business needs
- [x] Written for non-technical stakeholders
- [x] All mandatory sections completed

## Requirement Completeness

- [x] No [NEEDS CLARIFICATION] markers remain
- [x] Requirements are testable and unambiguous
- [x] Success criteria are measurable
- [x] Success criteria are technology-agnostic (no implementation details)
- [x] All acceptance scenarios are defined
- [x] Edge cases are identified
- [x] Scope is clearly bounded
- [x] Dependencies and assumptions identified

## Feature Readiness

- [x] All functional requirements have clear acceptance criteria
- [x] User scenarios cover primary flows
- [x] Feature meets measurable outcomes defined in Success Criteria
- [x] No implementation details leak into specification

## Notes

- Validation iteration 1 passed every item.
- **Names of other systems.** The sign-in service (Microsoft Entra External ID) and the ADR numbers appear only under "Relationship to existing specs" and "Assumptions". They record existing decisions this feature amends, not implementation choices. Requirements and success criteria name no technology.
- **No clarification markers.** The two decisions with the largest impact were settled with the owner before this spec, as "modern best practice, no shortcuts" (2026-11-29):
  - guest orders link automatically by verified email;
  - deletion releases orders, keeps them for accounting and never re-links them.
- **Left for `/speckit-clarify`.** These are recorded as assumptions, because each has a reasonable default:
  - password sign-in stays for existing accounts only;
  - sign-in with Google or Apple is out;
  - the confirmation link is kept;
  - expired unpaid orders are shown as "Not paid".
- **Cross-spec changes.** `specs/features/competitions.md` (BE2) and `specs/features/shop.md` (FR-016) change when this ships. The plan needs a new ADR amending ADR-0012, ADR-0016 and ADR-0018.

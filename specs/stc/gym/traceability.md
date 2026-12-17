# Traceability: gym

Requirement issues are defined in [spec.md](spec.md). Narrative SSOT for slices S2 and S3: [specs/features/gym.md](../../features/gym.md).
Later slices stay in [specs/010-gym-management-insights/spec.md](../../010-gym-management-insights/spec.md).
A row's test path stays "—" until that slice writes the failing test.

| Issue | Layer | Test path | Implementation path |
| --- | --- | --- | --- |
| `#9210` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/membership/MemberManualPaymentIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/member/`, `src/bjjeire-api/src/main/java/com/bjjeire/api/membership/` |
| `#9210` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9211` | T2 (owner) | — (slice S6) | — (slice S6) |
| `#9211` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9212` | T2 (owner) | — (slice S6) | — (slice S6) |
| `#9212` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9213` | T2 (owner) | — (slice S6) | — (slice S6) |
| `#9213` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9214` | T2 (owner) | — (slice S6) | — (slice S6) |
| `#9215` | T2 (owner) | — (slice S6) | — (slice S6) |
| `#9220` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/attendance/CheckInIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/attendance/` |
| `#9220` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9221` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/attendance/CheckInIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/attendance/` |
| `#9221` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9222` | T2 (owner) | — (slice S7) | — (slice S7) |
| `#9223` | T4 (owner) | `src/bjjeire-app/src/pages/__tests__/kiosk-page.integration.test.tsx` | `src/bjjeire-app/src/features/kiosk/` |
| `#9230` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/BeltSystemIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/` |
| `#9230` | T4 | `src/bjjeire-app/src/pages/__tests__/admin-belts.integration.test.tsx` | `src/bjjeire-app/src/features/gym/` (belt components), `src/bjjeire-app/src/pages/AdminBelts*Page.tsx` |
| `#9230` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9231` | T1 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/ReadinessTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/Readiness.java` |
| `#9231` | T4 | `src/bjjeire-app/src/pages/__tests__/admin-belts.integration.test.tsx` | `src/bjjeire-app/src/features/gym/components/readiness-panel.tsx` |
| `#9231` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9232` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/PromotionIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/` |
| `#9232` | T4 | `src/bjjeire-app/src/pages/__tests__/admin-belts.integration.test.tsx` | `src/bjjeire-app/src/features/gym/components/readiness-panel.tsx`, `member-belts.tsx` |
| `#9232` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9233` | T4 (owner) | `src/bjjeire-app/src/pages/__tests__/member-progress-page.integration.test.tsx` | `src/bjjeire-app/src/pages/MemberProgressPage.tsx`, `src/bjjeire-app/src/features/gym/components/progress-panel.tsx` |
| `#9233` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9234` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/PromotionIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/` |
| `#9235` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/belt/PromotionIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/belt/` |
| `#9235` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9240` | T2 (owner) | — (slice S7) | — (slice S7) |
| `#9240` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9241` | T2 (owner) | — (slice S7) | — (slice S7) |
| `#9241` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9242` | T1 (owner) | — (slice S7) | — (slice S7) |
| `#9242` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9243` | T2 (owner) | — (slice S7) | — (slice S7) |
| `#9243` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9244` | T2 (owner) | — (slice S7) | — (slice S7) |
| `#9244` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9250` | T2 (owner) | — (slice S9) | — (slice S9) |
| `#9250` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9251` | T2 (owner) | — (slice S9) | — (slice S9) |
| `#9252` | T2 (owner) | — (slice S9) | — (slice S9) |
| `#9252` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9253` | T2 (owner) | — (slice S9) | — (slice S9) |
| `#9260` | T1 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/access/AccessRulesTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/access/AccessRules.java` |
| `#9260` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9261` | T1 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/access/AccessRulesTest.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/access/AccessRules.java` |
| `#9261` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9262` | T2 (owner) | `src/bjjeire-api/src/test/java/com/bjjeire/api/access/AccessLogIT.java` | `src/bjjeire-api/src/main/java/com/bjjeire/api/access/` |
| `#9270` | T4 (owner) | — (slice S8) | — (slice S8) |
| `#9270` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9271` | T2 (owner) | — (slice S8) | — (slice S8) |
| `#9272` | T2 (owner) | — (slice S8) | — (slice S8) |
| `#9273` | T4 (owner) | — (slice S8) | — (slice S8) |
| `#9273` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9330` | AI safety (owner) | — (slice S13) | — (slice S13) |
| `#9330` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9331` | AI safety (owner) | — (slice S13) | — (slice S13) |
| `#9331` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9332` | T2 (owner) | — (slice S13) | — (slice S13) |
| `#9332` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |
| `#9333` | T2 (owner) | — (slice S13) | — (slice S13) |
| `#9333` | T6 | `bjjeire-tests/specs/features/gym.md` (planned) | running images |

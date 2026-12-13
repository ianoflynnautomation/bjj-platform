# Database contract: featureSettings

One document per Gym or Insights feature the owner has switched (spec 010 slice S1, [ADR-0032](../../docs/adr/0032-per-organisation-feature-switches.md)). Entitlement is configuration (`BJJPLATFORM_ENTITLEMENTS`), not a field. A missing document is the same as `off` at version 0.

**Collection**: `featureSettings`
**Java**: `com.bjjeire.api.feature.FeatureSetting`
**Seeder**: test dataset only, `seeder/data-test/feature-settings/`. `essentials.json` is loaded: Gym, Attendance, BeltTracking and Dashboard, each `allLocations`, agent false, version 1, ids `a10000000000000000000001`–`04`. `_template.json` and `_complete-example.json` start with `_` and are not loaded. One organisation database holds one document per feature, so Complete cannot be loaded beside Essentials. There is no production seed: a cluster starts with every entitled feature switched off.
**API contract**: [../stc/platform/contract.yaml](../stc/platform/contract.yaml)
**Design record**: [../010-gym-management-insights/data-model.md](../010-gym-management-insights/data-model.md)

## Document

Members and Timetable are not stored. They follow Gym.

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | 24-character hex |
| `feature` | `feature` | string | Unique wire name: `Gym`, `Attendance`, `BeltTracking`, `Billing`, `Booking`, `PointOfSale`, `FacilityAccess`, `MemberApp`, `Dashboard`, `Reporting`, `AttendanceAnalytics`, `RevenueForecasting`, `MemberInsights` |
| `scope` | `scope` | enum | `off`, `allLocations` or `chosenLocations`. Insights features allow only `off` and `allLocations` |
| `locationIds` | `locationIds` | string[] | Present only for `chosenLocations`. Each must be an open location. Empty for `off` and `allLocations` |
| `agent` | `agent` | boolean | Default `false`. Presets do not turn it on |
| `readOnlyUntil` | `readOnlyUntil` | instant \| null | Set when the plan drops a feature that is not `off`. Writes are refused until this instant; after it the feature is treated as off and the document is kept |
| `updatedBy` | `updatedBy` | string | Staff subject, or `system` when a downgrade writes the window, or `seeder` |
| `updatedAt` | `updatedAt` | instant | When the switch last changed |
| `version` | `version` | long | 0 when no document exists. The first write stores 1. A missing version on a write is 400 and a stale one is 409 |

Switching a feature off does not delete the document and does not delete the feature's data.

## Indexes

`ux_feature_settings_feature` is unique on `feature`. Declared in `config/MongoIndexInitializer`.

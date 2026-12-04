# Database contract: Store

**Status**: **Withdrawn (spec 006, 2026-12-03).** The API no longer reads or writes `Store`, creates its indexes or seeds it. The collection stays until the operator archives it and, after a week with no reads, drops it ([docs/directory-archive.md](../../docs/directory-archive.md), [ADR-0020](../../docs/adr/0020-retire-the-irish-directory.md)). The rest of this file records the shape of the archived data; the Java class it names no longer exists.

**Collection**: `Store`
**Java**: `com.bjjeire.api.store.Store`
**Seeder template**: `seeder/data/stores/_template.json`
**API contract**: [../stc/shop/contract.yaml](../stc/shop/contract.yaml) (routes, filters, cache)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `name` | `name` | string | |
| `description` | `description` | string | |
| `websiteUrl` | `websiteUrl` | string | |
| `logoUrl` | `logoUrl` | string | |
| `isActive` | `isActive` | boolean | default `true` |
| audit | `createdAt` / `createdBy` / `updatedAt` / `updatedBy` | | |

Stores have no county, location, or status enum.

## Indexes

- `ix_store_isActive_name` on `(isActive, name)`

# Database contract: shedLock

**Collection**: `shedLock`
**Java**: none. ShedLock (`net.javacrumbs.shedlock.provider.mongo.MongoLockProvider`) owns the documents. Feature code never reads or writes the collection.
**Seeder**: not seeded. The library creates the collection on the first lock.
**API contract**: none. Spec 007 slice 3, `#9150`.
**Design record**: [../007-tenant-ready-app/data-model.md](../007-tenant-ready-app/data-model.md) § shedLock

The lock that keeps a scheduled job's body on one copy of the app. One document per job name.

| Field | Mongo | Type | Notes |
|---|---|---|---|
| lock name | `_id` | string | the `@SchedulerLock` name (`holdSweep`, `orderHoldSweep`, `financialRecordsSweep`, `accountInactivitySweep`, `eventPublicationSweep`) |
| `lockUntil` | `lockUntil` | date | the copy holds the lock until then. `lockAtMostFor` on the job is above its worst run, so a dead copy does not keep the lock forever |
| `lockedAt` | `lockedAt` | date | when this hold started |
| `lockedBy` | `lockedBy` | string | the host ShedLock records |

The library creates whatever index it needs. Do not declare one in `MongoIndexInitializer`, and do not query the collection from a feature. A test may drop it between cases so a lock from one case does not skip the next job.

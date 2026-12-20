# Database contract: push subscriptions

One phone registered for Web Push (spec 010 slice S8, `#9272`).

**Collection**: `pushSubscriptions`
**Java**: `com.bjjeire.api.memberapp.PushSubscription`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | ObjectId hex |
| `memberId` | `memberId` | string | The member this phone belongs to |
| `endpoint` | `endpoint` | string | The browser's push URL. Must be `https`. Unique across members |
| `keys` | `keys` | object | `p256dh` and `auth`, unpadded base64url, the form the browser's push subscription already uses |
| `kinds` | `kinds` | object | `booking`, `waitlist`, `payment`, `promotion`, each a boolean. A new phone starts with every kind on |
| `createdAt` | `createdAt` | date | When the phone was registered |
| `lastFailureAt` | `lastFailureAt` | date | When a push to this phone was last rejected. Absent until then |

## Indexes

| Name | Keys | Options |
|---|---|---|
| `ux_push_subscriptions_endpoint` | `endpoint` | unique |
| `ix_push_subscriptions_member` | `memberId` | |

The same endpoint again is refused and does not replace the keys. Deleting the phone and registering it again stores a new document.

# Database contract: notification preferences

Which member-app notices to send by email when no phone accepts a push (spec 010 slice S8, `#9272`).

**Collection**: `notificationPreferences`
**Java**: `com.bjjeire.api.memberapp.NotificationPreference`
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | string | ObjectId hex |
| `memberId` | `memberId` | string | One document per member |
| `booking` | `booking` | bool | Email when a booking is confirmed |
| `waitlist` | `waitlist` | bool | Email when a waitlist place opens |
| `payment` | `payment` | bool | Email when a payment fails |
| `promotion` | `promotion` | bool | Email when a promotion is recorded |

## Indexes

| Name | Keys | Options |
|---|---|---|
| `ux_notification_preferences_member` | `memberId` | unique |

No document means every kind is on for email. These switches do not stop the mail the booking, waitlist and promotion features already send.

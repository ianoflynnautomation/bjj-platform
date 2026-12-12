# Database contract: StaffCredential

A registered passkey of one staff login (spec 007 slice 5, research R9). Written through Spring Security's WebAuthn support (`spring-security-webauthn`, on WebAuthn4J), with this collection behind its `UserCredentialRepository`.

**Collection**: `StaffCredential`
**Java**: `com.bjjeire.api.staff.StaffCredential`
**Seeder**: none. A passkey is registered in the browser.

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | the id `DELETE /api/v1/staff/me/passkey/{id}` takes |
| `staffLoginId` | `staffLoginId` | ObjectId string | the owner of the passkey |
| `credentialId` | `credentialId` | base64url string | the authenticator's credential id. Unique (`ux_staff_credential_id`) |
| `userHandle` | `userHandle` | base64url string | the login's `userHandle` |
| `publicKey` | `publicKey` | base64url string | COSE public key |
| `signatureCount` | `signatureCount` | long | updated on each sign-in |
| `uvInitialized` | `uvInitialized` | boolean | |
| `backupEligible`, `backupState` | same | boolean | |
| `transports` | `transports` | string[] | `internal`, `hybrid`, `usb`, … |
| `attestationObject`, `attestationClientDataJson` | same | base64url string \| null | kept as registered |
| `label` | `label` | string | 1–60, the name the staff member gave the device |
| `createdAt` | `createdAt` | Instant | |
| `lastUsedAt` | `lastUsedAt` | Instant | |

Removing a device deletes its document. Removing the login keeps them, unused.

## Indexes

| Name | Keys | Notes |
|---|---|---|
| `ux_staff_credential_id` | `credentialId` | unique |
| `ix_staff_credential_login` | `staffLoginId` | |

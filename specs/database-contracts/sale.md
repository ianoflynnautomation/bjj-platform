# Database contract: sales

One front-desk sale (spec 010 slice S9, `#9250`–`#9252`). Its money is an invoice in the gym's ledger (`invoices`, runKey `sale|<saleId>`, ADR-0033). The sale holds what was sold and where the payment stands. Its merch is held on the product's size (`held`) from the start: completing commits the hold through the shop's order, and cancelling releases it.

**Collection**: `sales`
**Java**: `com.bjjeire.api.pos.Sale` (embedded `SaleLine`)
**Seeder**: none.
**API contract**: [../stc/gym/contract.yaml](../stc/gym/contract.yaml)

## Document

| Field | Mongo | Type | Notes |
|---|---|---|---|
| `id` | `_id` | ObjectId string | |
| `locationId` | `locationId` | ObjectId string | Where it was sold |
| `tillDayId` | `tillDayId` | ObjectId string | The location's till day it belongs to (`tillDays`) |
| `memberId` | `memberId` | ObjectId string? | Who it was sold to. Required when a line is a plan |
| `lines` | `lines` | `SaleLine[]` | 1–20 |
| `invoiceId` | `invoiceId` | ObjectId string | The ledger invoice, `draft` until paid |
| `paymentId` | `paymentId` | ObjectId string? | The latest payment tried: cash, or a reader payment |
| `readerId` | `readerId` | ObjectId string? | The paired reader of the latest card attempt (`posReaders`) |
| `method` | `method` | string? | `cash` or `terminal`, once paid |
| `state` | `state` | string | `open`, `awaitingReader`, `completed`, `cancelled` |
| `failureCode` | `failureCode` | string? | Why the last card attempt failed; the sale is `open` again |
| `taxTotal` | `taxTotal` | int | Minor units, from the invoice |
| `total` | `total` | int | Minor units, from the invoice |
| `currency` | `currency` | string | The location's |
| `soldBy` | `soldBy` | string? | Staff login id |
| `at` | `at` | instant | Started |
| `completedAt` | `completedAt` | instant? | Paid |
| `receiptSentAt` | `receiptSentAt` | instant? | Last receipt mailed |
| `stockHandedAt` | `stockHandedAt` | instant? | When its merch was handed to the shop; set with the one `StockSold` publication. Absent on a sale with no merch |
| `version` | `version` | long | Starts at 0 |

### `SaleLine`

| Field | Type | Notes |
|---|---|---|
| `kind` | string | `dropIn`, `classPack`, `membership` (a fixed-term plan), `product`, `other` |
| `refId` | ObjectId string | The plan, product or point-of-sale item |
| `sizeId` | string? | For `product`: `XS` … `XXL` |
| `description` | string | Copied when sold |
| `quantity` | int | 1–10; plans are always 1 |
| `unitPrice` | int | Minor units, copied when sold |
| `amount` | int | `unitPrice × quantity` |
| `taxRate` | int | Basis points |
| `taxAmount` | int | From the invoice line |
| `membershipId` | ObjectId string? | For a plan: the id the membership is opened with when the sale completes, so opening it twice opens one |

## State

`open` → `awaitingReader` (card sent to a reader) → `completed` on the processor's event, re-read by id; or back to `open` with `failureCode` when it fails. `open` → `completed` with cash. `open` → `cancelled`. `awaitingReader` → `cancelled` only when the processor cancels the payment first.

## Indexes

| Name | Keys | Notes |
|---|---|---|
| `ix_sale_till_day` | `tillDayId`, `at` | The till day's sales |
| `ix_sale_payment` | `paymentId` | The processor's event finds the sale |

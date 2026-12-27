# Architecture

One Android module keeps the listener and UI in the same process. Kotlin domain functions own financial decisions. The listener checks the exact package name before a bounded parser extracts fields. Room serializes writes and exposes changes to lifecycle-aware Compose views. Store integer paisa and epoch milliseconds. Derive calendar boundaries in Asia/Kathmandu.

Android owns listener binding. Recovery can only inspect still-active notifications. Permission, connection and a successful parse are separate facts. Confirmed entries alone contribute to totals. Keep fees separate from principal and never infer ownership from equal amounts.

## Application boundaries

- MainActivity sets the secure window flag and routes the picker result. KharchaModel owns the screen session, preferences, permission-independent capture state and ledger snapshot. No transaction object is placed in a navigation route.
- Hilt provides one Ledger and a lazily opened SQLCipher Room database. The activity and service share the same process. Each write validates invariants in a Room transaction. Versioned schemas and migrations live in app/schemas and Database.kt.
- The UI collects flows only while visible. Ledger snapshots include entries, detection timestamps and budgets. Calendar and group calculations run outside the main thread where possible. Grouped history uses lazy rows. The current implementation retains the full transaction list in memory.
- DataStore holds setup completion, theme and lock delay. A verified session lives in memory. The application never serializes unlocked state. See [SECURITY.md](SECURITY.md) for the database secret and the boundary between screen locking and capture.

## Notification lifecycle

The [eSewa listing](https://play.google.com/store/apps/details?id=com.f1soft.esewa) identifies com.f1soft.esewa. The [NIC ASIA listing](https://play.google.com/store/apps/details?id=com.f1soft.nicasiamobilebanking) identifies com.f1soft.nicasiamobilebanking. These validate identifiers only. Package-name filtering cannot prove who signed an installed app.

Android binds the [listener](https://developer.android.com/reference/android/service/notification/NotificationListenerService). Both callbacks pass through Capture.receive, which rejects every other package before inspecting content and ignores other profiles. A process-level coroutine scope decouples parsing from the binder lifecycle. The connection callback retries still-active entries after service restart. On disconnection a rebind is requested only while access is granted.

Parse a bounded title and body, screen the short preview separately, normalize whitespace and Devanagari digits, then distinguish explicit balance and fee labels from the principal. Unsupported or unsafe inputs produce no record. Review is a proposed interpretation, never a confirmed amount. Use Android post time as the observation timestamp. Provider posting delays can shift reporting dates.

## Persistence

Capture writes through Ledger, which opens the singleton Room instance on an IO dispatcher. One Room transaction owns both the unique receipt index and the financial entries, including separate charges and the latest successful post timestamp. Delete sets the receipt foreign key to null so active recovery cannot recreate the removed entry. A full data reset also removes receipts and category rules.

In the absence of a stable reference, a second same-source, same-direction, same-amount observation within 90 seconds with a compatible merchant enters review. Two different references or two different merchants remain separate. Ambiguous matches are intentionally visible. User edits compare the prior row to current storage inside the transaction before updating, protecting corrections from stale writers.

## Transfers and totals

Schema v2 links one outgoing and one incoming row. Match only opposite providers and directions with equal principal. Require a transfer cue and shared reference within ten minutes, or complementary cues on both legs within two minutes when references are unavailable. Reject conflicting references and require a single best partner from both perspectives. Preserve both entries for inspection. Changing the amount, date, type or status of one side, or deleting it, unlinks the pair and returns the other side to review.

Spending includes confirmed payments and charges less refunds. Cash withdrawals reduce tracked cash flow separately because subsequent cash spending is unknown. Transfers contribute neither income nor expense. Net cash flow equals recorded income minus net spending and withdrawals. Negative net spending means recorded refunds exceeded purchases in the period.

## Manual entries and selection

Schema v4 distinguishes manual entries from imports and detections. Cash can be entered by hand or imported from a CSV. The provider collection remains fixed to eSewa and NIC ASIA. Manual input never marks a notification as seen, never infers a transfer and has no provider identity. Equal manual payments remain independent. Balance observation time survives a corrected transaction date.

Long press or use Select. The selection stores the displayed rows in process memory. Select all uses the filtered results. A batch verifies every selected row against Room inside one transaction, in chunks of at most 500 IDs. A stale row aborts the entire action. Original provider and reference metadata cannot be overwritten by editing. The optional source change is available for manual records only. Bulk replacement requires a confirmation, with untouched fields preserved. Individual and selected deletions require confirmation.

## Documents

The Android [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files) returns a single document. The activity only records the result. The authenticated UI starts processing with the application resolver on an IO dispatcher. A view-model-owned state machine retains the request across the picker and screen lock, drops it on process death and prevents repeated taps. The preview and URI are never serialized.

StatementCsv validates the bounded UTF-8 format described in [STATEMENTS.md](STATEMENTS.md). Ledger compares source-scoped identities against stored receipts and the file in chunks. It repeats that comparison inside the transaction that inserts a batch. CSV export writes portable identifiers and attaches replay markers to the original entries. Statement imports do not advance detection health. The PDF uses the same confirmed-entry metrics and Nepal calendar as Analytics. Android [PdfDocument](https://developer.android.com/reference/android/graphics/pdf/PdfDocument) renders it on the device.

## Conflicting observations

Source-scoped provider references take precedence over the notification identity, with distinct credit, debit and fee legs. A conflicting amount on an unchanged record creates a review candidate once per identity and disputed amount. The original row and its reference stay intact. A reused reference is omitted from the candidate to keep references unambiguous on export. An explicitly corrected or deleted row cannot be overwritten by the replay path. A notification expansion can fill missing balance, merchant, reference and category fields on an untouched record. A new fee on a disputed payment is held for review.

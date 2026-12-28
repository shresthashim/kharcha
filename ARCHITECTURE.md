# Android architecture

Kharcha runs as one native Kotlin application with a Jetpack Compose interface. The activity and notification service share a process and a Hilt-provided ledger. All financial decisions, storage and reporting run on the device.

```mermaid
flowchart TD
    A["Android notification"] --> B{"Exact package and current profile?"}
    B -->|No| C["Return before reading content"]
    B -->|Direct provider| D["Screen and parse supported fields"]
    B -->|Approved messaging app| M{"Still the default app and exact NICA_ALERT sender?"}
    M -->|No| E
    M -->|Yes| D
    D -->|Unsafe or unsupported| E["Discard"]
    D -->|Recognized| F["Check receipts and transfer evidence"]
    G["Local Excel, MoBank PDF or CSV preview"] -->|Confirm| F
    H["Manual entry or correction"] --> I["Room transaction"]
    F --> I
    I --> J["SQLCipher ledger"]
    J --> K["Review and history"]
    J -->|Confirmed entries| L["Dashboard, analytics and PDF"]
```

## Where to make a change

| Responsibility | Source |
| --- | --- |
| Activity, session and navigation | [MainActivity](app/src/main/java/np/kharcha/MainActivity.kt) · [KharchaModel](app/src/main/java/np/kharcha/KharchaModel.kt) · [Navigation](app/src/main/java/np/kharcha/Navigation.kt) |
| Source checks and parsing | [Capture](app/src/main/java/np/kharcha/Capture.kt) · [Parser](app/src/main/java/np/kharcha/Parser.kt) · [Entry](app/src/main/java/np/kharcha/Entry.kt) |
| Encrypted data and migrations | [Vault](app/src/main/java/np/kharcha/Vault.kt) · [Database](app/src/main/java/np/kharcha/Database.kt) · [Room schemas](app/schemas) |
| Replay handling and accounting | [Ledger](app/src/main/java/np/kharcha/Ledger.kt) · [Transfers](app/src/main/java/np/kharcha/Transfers.kt) · [Totals](app/src/main/java/np/kharcha/Totals.kt) · [Insights](app/src/main/java/np/kharcha/Insights.kt) |
| Manual entries and batch actions | [Editor](app/src/main/java/np/kharcha/Correction.kt) · [History](app/src/main/java/np/kharcha/Browse.kt) · [BatchEdit](app/src/main/java/np/kharcha/BatchEdit.kt) |
| Documents | [DocumentModel](app/src/main/java/np/kharcha/DocumentModel.kt) · [Format detection](app/src/main/java/np/kharcha/StatementFile.kt) · [Reconciliation](app/src/main/java/np/kharcha/Statements.kt) · [PDF export](app/src/main/java/np/kharcha/Report.kt) |

## Application and session

The Kotlin namespace is `np.kharcha`. The release ID `np.kharcha.app` and debug ID `np.kharcha` give each installation separate app storage, notification grants and Keystore access. See [Decisions](DECISIONS.md) for the upgrade rationale.

MainActivity sets a secure window and receives document results. KharchaModel owns the screen session, preferences, capture status and dashboard. Compose collects flows while visible. Room opens on an IO dispatcher. Most calendar and grouping work runs off the main thread. History uses lazy rows, but the current implementation holds the entire ledger snapshot in memory.

DataStore holds setup status, theme and lock delay. A verified session lives in memory. A cold process must authenticate when locking is enabled. Routes carry entry IDs. Transaction objects stay in the ledger state. The [security guide](SECURITY.md) explains how background capture can continue while the interface is locked.

## Notification lifecycle

Android binds the [notification listener](https://developer.android.com/reference/android/service/notification/NotificationListenerService). New and still-active notifications pass through the same current-profile and exact-package checks. On Android 10 and later the posting package must also match. The direct sources are `com.f1soft.esewa` and `com.f1soft.nicasiamobilebanking`. Package matching does not verify an app's signing certificate.

The listener observes the bank choice in DataStore. The wallet path remains independent. If the owner opts in, the approved default messaging app replaces direct MoBank capture. [Capture](app/src/main/java/np/kharcha/Capture.kt) checks the stored package and Android default again before reading the notification and before recording. The [preview reader](app/src/main/java/np/kharcha/Previews.kt) checks for `NICA_ALERT` in the title before reading the body. A messaging conversation also needs a consistent sender on its messages. Group summaries and hidden or conflicting content are discarded.

[BankAlert](app/src/main/java/np/kharcha/BankAlert.kt) reads just the newest eligible preview. A stack in the expanded view must agree with the complete current alert. Masked account, direction, NPR amount, bank timestamp, remarks field and signature must fit the supported format. Only the structured movement reaches the ledger. The bank timestamp is interpreted in Nepal time. Text detection has a separate in-memory indicator so it cannot make MoBank look active.

For direct provider notifications the parser bounds the input, screens short and expanded views, normalizes whitespace and Devanagari digits and distinguishes explicit fees and balances from principal. Direct alerts generally use Android post time. A matching structured bank preview uses the printed timestamp. Unsafe and unsupported inputs are discarded.

When disconnected, the service requests a rebind if access is still granted. Reconnection only exposes notifications still available to Android. Permission, connection and a successful detection are independent signals.

## Identity and correction

Text alert identities use the bank second, amount and kind of movement, independent of an Android repost time. Separate opaque receipts link matching bank notifications and provider PDFs to that identity, including after a correction or deletion. This comparison does not apply to CSV identities or manual entries. A PDF with multiple distinct same-second balance rows keeps those separate and uses the normal possible-repeat check. Different source times can still require review.

One Room transaction writes the entry, charges, opaque replay markers and last detection time. A provider reference takes precedence over a notification identity. Debit, credit and fee receipts are distinct. Replaying an expanded notification can fill missing fields on an untouched entry. Conflicting amounts create a review candidate once per identity and disputed amount. An associated new fee also goes to Review.

If either reference is missing, another observation with the same source, direction, amount and compatible merchant within 90 seconds can enter Review. Different nonempty references stay independent. A deletion leaves the replay marker without a row reference. An explicit correction survives later replay.

Manual entries have no provider event identity, leave detection status unchanged and never pair automatically. A source change is available only on manual entries. Selection stores the displayed rows in memory. Before a batch edit or deletion, the ledger compares every row with its saved version in chunks of 500 IDs inside one transaction. Any stale selection aborts the operation. A category change can teach a local merchant rule when the user opts in.

## Financial rules

Store integer paisa and epoch milliseconds. Derive calendar boundaries in Asia/Kathmandu. A transfer needs opposite providers, opposite directions, equal principal and a unique best match from both sides. A shared reference and a transfer cue allow up to ten minutes. Without a shared reference, complementary cues must be within two minutes. Conflicting nonempty references prevent pairing.

Both legs remain in history. Changing one leg’s amount, date, type or status, or deleting it, unlinks the pair and returns the other leg to review. Only confirmed rows contribute to reports. Spending equals payments and charges less refunds. Net cash flow subtracts net spending and recorded cash withdrawals from income. Internal transfers contribute zero.

## Local documents

Android's [Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files) supplies up to four input URIs or one export destination. The authenticated UI validates every returned URI before opening any stream. An in-memory request survives a temporary lock and disappears on process death. The app never serializes the URIs or preview.

[StatementFile](app/src/main/java/np/kharcha/StatementFile.kt) reads one bounded input at a time on the I/O dispatcher. The signature selects the reader. Each reader must recognize the [documented layout](STATEMENTS.md).

- [eSewa](app/src/main/java/np/kharcha/EsewaStatement.kt) maps a single BIFF8 workbook or OOXML worksheet into named columns. It handles Excel date systems, checks completed references, totals and counts, and reports unsettled records separately.
- [MoBank](app/src/main/java/np/kharcha/MobankStatement.kt) reads literal text cells in PDF page order. It checks NPR, statement dates, continuous serial numbers and both opening and closing balances. The issuer requires user verification.
- Both readers compare debit and credit movements with the running balance in original or reversed order. They produce the same in-memory rows as [Kharcha CSV](app/src/main/java/np/kharcha/StatementCsv.kt). A malformed selection produces no partial preview or writes.

The preview compares identities across all rows and the ledger. Confirmation repeats the comparison inside one insertion transaction. Imports leave notification health unchanged. CSV export attaches portable identities to the original entries. Android [PdfDocument](https://developer.android.com/reference/android/graphics/pdf/PdfDocument) draws a local report using the same period and confirmed-entry metrics as Analytics.

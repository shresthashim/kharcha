# Import statements and export reports

**[Kharcha 0.1.4](https://github.com/shresthashim/kharcha/releases/tag/v0.1.4)** imports eSewa Excel, NIC ASIA MoBank PDF and [Kharcha CSV](#prepare-a-kharcha-csv). If you see only **Choose CSV file**, [download the update](https://github.com/shresthashim/kharcha/releases/download/v0.1.4/Kharcha-0.1.4.apk) and install it over the signed app. Keep Kharcha installed to preserve your ledger. Check your version in **Settings → About Kharcha**.

## Import from your phone

1. Save the original statements in **Downloads** on your phone. Keep the original filenames and extensions. You can import either provider on its own.
2. Open **Settings → Import and export → Choose statements**. On an empty Home screen, **Import a statement** opens the same page.
3. Tap one file or long-press to select several. You can mix up to **4 files**, each up to **2 MiB**, with **5,000 transactions in total**. Unsettled entries count toward the limit.
4. Check each source and scroll through the preview. **New debits** and **New credits** include transfers and exclude known matches. Confirm the PDF came from NIC ASIA MoBank. The layout alone cannot establish the issuer.
5. Tap **Import** to save all new entries together or **Cancel** to leave your ledger unchanged. Open **Transactions** and check **Review** for possible repeats and unmatched transfers.

<p align="center">
  <a href="docs/screenshots/documents.png"><img src="docs/screenshots/documents.png" width="31%" alt="Choose statements on a phone"></a>
  <a href="docs/screenshots/provider-statement.png"><img src="docs/screenshots/provider-statement.png" width="31%" alt="Combined wallet and bank preview with example debit and credit totals"></a>
  <a href="docs/screenshots/provider-statement-night.png"><img src="docs/screenshots/provider-statement-night.png" width="31%" alt="The same synthetic statement in dark mode"></a>
</p>

## Supported statements

| Source | What to choose | What Kharcha checks |
| --- | --- | --- |
| eSewa | **Statement Report** as the original Excel 97–2003 `.xls` or a single-sheet `.xlsx` with the same columns | Reference Code, Date Time, Description, Dr., Cr., Status, Balance (NPR), the totals and any reported transaction counts. Channel is optional. |
| NIC ASIA MoBank | The original **Electronic Account Statement** in NPR as an unlocked `.pdf` with selectable text | Transaction Date, Description, Withdraw, Deposit, Balance and sequential S.N values. The report must include both opening and closing balances. |
| Kharcha | A [UTF-8 CSV](#prepare-a-kharcha-csv) in the format below | Required columns, Nepal dates and times, valid payment types, positive amounts and record identities. |

Kharcha reads the file contents, so a second dot in a PDF filename is fine. The eSewa reader imports completed payments and shows how many pending, failed or otherwise unsettled rows it skipped. Unknown statuses stop the import. Both readers check running balances in statement order or its reverse. Balance rows never become payments.

**If a file fails**, the whole selection stays out of the ledger. Try one original file at a time. For a large report, request a shorter date range with its own totals. Avoid scans, screenshots, print-to-PDF copies, password-protected files, formulas and extra worksheets. Exported Kharcha spending PDFs are summaries and cannot be imported. Use [CSV](#prepare-a-kharcha-csv) or manual entry if a different layout cannot be read.

Kharcha accepts only supported Android on-device document providers. If a file is unavailable, save a local copy in Downloads first. No provider login or notification access is needed. Keep financial documents private and never upload a real statement to the repository.

## Move from the evaluation build

The signed app (`np.kharcha.app`) and the original debug app (`np.kharcha`) have separate storage. Installing one leaves the other in place. In the signed copy, **Settings → About Kharcha** shows the version and build number.

1. In the older copy, turn off notification access through **Settings → Tracking health**. Open **Settings → Import and export → Save transactions as CSV**. Save the file in a private local folder.
2. In the signed copy, select **Continue without access**, then open **Settings → Import and export**. Tap **Choose statements** (**Choose CSV file** in 0.1.0). Check the preview and confirm the import.
3. Compare transaction counts and totals for the same date range. Check **Review** before confirming any uncertain entry. Recreate budgets, preferences and category rules you still need.
4. Only enable notification access in the copy you want to keep using. Keep the original ledger until you have checked the transfer. Remove unneeded export files separately.

A CSV transfers entries and edits. It cannot restore every setting or relationship. [Export scope](#export-scope) lists the omissions.

## Prepare a Kharcha CSV

Use UTF-8, a single header row, commas and one transaction per record. Surround fields containing commas, quotes or line breaks with double quotes. Double embedded quotes. Omit account numbers, identity information, bank credentials and notification content.

The four synthetic records below show one bank-to-wallet top-up and two purchases.

```csv
date,time,source,type,amount_npr,merchant,reference,category,note
2025-01-10,11:56,NIC ASIA,FUND,5000,Wallet,DEMO1234,,
2025-01-10,11:57,eSewa,LOAD,5000,Deposit,DEMO1234,,
2025-01-10,12:00,eSewa,QR,1200,"Example, Cafe",DEMO5678,FOOD,Lunch
2025-01-10,16:10,Cash,PAYMENT,60,Demo Bus,,TRANSPORT,
```

In an empty ledger, the sample contributes **NPR 1,260** in spending on 10 January 2025. The matched NPR 5,000 top-up contributes zero.

All five required columns must be present. Column order can vary. Additional unknown columns are rejected to avoid silently importing sensitive or unrecognized fields.

| Required column | Value |
| --- | --- |
| date | Gregorian YYYY-MM-DD, in Nepal |
| time | HH:mm in 24-hour local time, with optional seconds and milliseconds |
| source | eSewa, NIC ASIA or Cash |
| type | A supported transaction code from the list below |
| amount_npr | Positive NPR amount with up to two fractional digits. The type determines direction. |

| Optional column | Value |
| --- | --- |
| merchant | Short name of the shop or counterparty, up to 100 characters |
| reference | Stable provider transaction ID, up to 64 characters. Leave blank for cash |
| category | A category name shown in the app, or its code. Empty allows local classification |
| note | Up to 500 characters |
| status | CONFIRMED, REVIEW or EXCLUDED. Empty defaults to confirmed except for transfers that need review |
| record_id | Opaque identifier supplied by Kharcha exports. Leave unchanged or omit for new records |

Use PAYMENT, QR, BANK_TRANSFER or WALLET_TRANSFER for outbound spending. Use INCOME for receipts, REFUND for refunds, CASH for bank withdrawals and FEE for charges. Put fees in their own records. FUND and LOAD describe the bank and wallet sides of a wallet top-up. REMIT and SETTLE describe the reverse transfer. MOVE_OUT and MOVE_IN mark internal transfers explicitly, so the app excludes them from income and spending.

## Review and reconcile

If the preview contains both new entries and known ones, tap **Show skipped matches** to inspect the matches. Repeated statements can overlap. A reference identifies a payment within its source and direction. Fees have their own identities. Conflicting amounts with the same reference need correction.

The MoBank layout has no transaction ID. Kharcha uses the timestamp, debit, credit and resulting balance to identify a bank entry even if its page or row number changes. It discards the balance after computing the identifier. Reference-free CSV rows use the time, amount, source, type, normalized merchant and occurrence count. A close match can enter Review. Compare manual entries and different file formats carefully, since they may lack a shared identifier.

If you use [NIC ASIA text alerts](README.md#optional-notification-tracking), a matching bank movement with the same second, amount and direction can appear under **Show skipped matches**. Different statement balances at that same instant retain separate identities. Compare the original report and your ledger if the times differ or several payments share an amount.

The app checks the preview again inside the database transaction. If the set of new records changes, preview again. Repeated imports do not update tracking health. A deleted entry keeps an opaque replay marker. Imported records can be corrected or deleted like detected records.

## Export scope

CSV includes entries and their current edits, including notes, exclusions and review status. The app protects formula-like text when exporting to spreadsheets. Keep record IDs intact to avoid duplicating rows in the exporting ledger. Files omit raw notifications, balances, learned rules, transfer links, detection health, budgets, preferences and device keys. Importing into a fresh ledger cannot restore all app state. Treat every exported document as sensitive.

## Save a copy

For a full CSV, choose **Save transactions as CSV** and a private local folder. The export contains every current entry. Split large exports by record with the same header before importing again if they exceed the import limits.

For a printable summary, choose a start and end date under **Spending report**, then **Save report as PDF**. Dates include both endpoints. The report covers confirmed records, spending by payment source and category, refunds, income and recorded cash withdrawals. **Both formats are unencrypted.** Erasing the app leaves both files in place.

If the app locks during file selection, unlock to continue. If Android ends the process before the operation completes, discard any incomplete output and choose the file again. Use Android's file manager to remove exports you no longer need.

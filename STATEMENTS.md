# Move entries and export reports

Kharcha uses a neutral CSV format. Only import settled transactions from files you control. The examples below are synthetic. No provider-specific spreadsheet layout has been validated.

## Move from the evaluation build

The signed app (`np.kharcha.app`) and the original debug app (`np.kharcha`) have separate storage. Installing one leaves the other in place. In the signed copy, **Settings → About Kharcha** shows the version and build number.

1. In the older copy, turn off notification access through **Settings → Tracking health**. Open **Settings → Import and export → Save transactions as CSV**. Save the file in a private local folder.
2. In the signed copy, select **Continue without access**, then **Settings → Import and export → Choose CSV file**. Check the preview and confirm the import.
3. Compare transaction counts and totals for the same date range. Check **Review** before confirming any uncertain entry. Recreate budgets, preferences and category rules you still need.
4. Only enable notification access in the copy you want to keep using. Keep the original ledger until you have checked the transfer. Remove unneeded export files separately.

A CSV transfers entries and edits. It cannot restore every setting or relationship. [Export scope](#export-scope) lists the omissions.

## Prepare the file

Use UTF-8, a single header row, commas and one transaction per record. Surround fields containing commas, quotes or line breaks with double quotes. Double embedded quotes. Files are limited to 2 MiB and 5,000 transactions. Import large files in smaller groups. Omit account numbers, identity information, bank credentials and notification content. Never upload a real statement to this repository.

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

The preview shows the new records and the identities already known to the ledger. Nothing is inserted until confirmation. A matching reference is scoped to the payment source and the direction or fee. Conflicting amounts with the same reference need correction. Reference-free payments use the time, amount, source, type, normalized merchant and occurrence count. A close match can enter Review to avoid counting the same payment twice. A provider notification and a cash payment are different sources.

The app checks the preview again inside the database transaction. If the set of new records changes, preview again. Repeated imports do not update tracking health. A deleted entry keeps an opaque replay marker. Imported records can be corrected or deleted like detected records.

## Export scope

CSV includes entries and their current edits, including notes, exclusions and review status. The app protects formula-like text when exporting to spreadsheets. Keep record IDs intact to avoid duplicating rows in the exporting ledger. Files omit raw notifications, balances, learned rules, transfer links, detection health, budgets, preferences and device keys. Importing into a fresh ledger cannot restore all app state. Treat every exported document as sensitive.

## Using the Android file picker

1. Open **Settings → Import and export → Choose CSV file**. Select a CSV in Downloads or a local folder. The picker is restricted to Android's built-in on-device document providers.
2. Review the counts, payment sources, amounts, categories and notes. Scroll through every line. Go back or cancel to discard the preview. Confirm **Import** to add the new records together.
3. Check **Transactions** and **Review**. Some records with similar time and amount or possible internal transfers need confirmation. A repeated import skips known identities.

For a full CSV, choose **Save transactions as CSV** and a private local folder. The export contains every current entry. Split large exports by record with the same header before importing again if they exceed the import limits.

For a printable summary, choose a start and end date under **Spending report**, then **Save report as PDF**. Dates include both endpoints. The report covers confirmed records, spending by payment source and category, refunds, income and recorded cash withdrawals. **Both formats are unencrypted.** Erasing the app leaves both files in place.

If the app locks during file selection, unlock to continue. If Android ends the process before the operation completes, discard any incomplete output and choose the file again. Use Android's file manager to remove exports you no longer need.

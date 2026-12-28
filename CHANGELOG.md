# Release notes

## [0.1.4](https://github.com/shresthashim/kharcha/releases/tag/v0.1.4) · Android prerelease

**Android 9 or newer** · Version code 6

[Download the signed APK](https://github.com/shresthashim/kharcha/releases/download/v0.1.4/Kharcha-0.1.4.apk) · [SHA-256 checksum](https://github.com/shresthashim/kharcha/releases/download/v0.1.4/Kharcha-0.1.4.apk.sha256) · [Verify the signer](SECURITY.md#verify-the-android-package)

- Kharcha recognizes the `NPR.` label on eSewa receipts and transfers. A receipt from another person counts as income. A transfer to another person counts as spending.
- Completed “Your transaction of … for …” notifications count as payments even when the merchant name is the title. A shortened preview with a conflicting amount is ignored.
- An eSewa receipt from NIC ASIA stays in **Review** while Kharcha looks for the other side of a top-up. A matched transfer leaves income and spending unchanged.
- Install over the existing signed app and choose **Update**. For payments visible only in eSewa’s history, [import a statement](STATEMENTS.md) or add an entry manually.

## 0.1.3 · Android 14 messaging app detection

- Fixed a case on Android 14 where **NIC ASIA text alerts** stayed disabled even with Messages selected as the default SMS app.
- **Tracking health** now separates missing notification access from an unavailable default app. Use **Check again** to retry or **Default apps** to review the Android setting.
- Kharcha checks the selected app and notification access again when you confirm. It still requires the exact `NICA_ALERT` sender and never opens the SMS inbox.
- Install over 0.1.2 and choose **Update** to keep your ledger. See the [setup and recovery steps](README.md#optional-notification-tracking).

## 0.1.2 · NIC ASIA text alerts and eSewa notifications

- Open **Settings → Tracking health → NIC ASIA text alerts** to use `NICA_ALERT` previews from your default messaging app. This optional setting switches the bank source from MoBank to Messages. No inbox permission is needed.
- Clear debits and credits enter the ledger automatically at the time printed by the bank. Exact repeats, including compatible bank statement rows, can be recognized after an edit or deletion.
- eSewa still uses its own app notifications. Kharcha checks short and expanded previews for conflicting amounts, directions and references. It handles common wallet transfers and completed purchases and skips reminders.
- Update an existing signed installation in place. The database format and signing identity stay the same. See [tracking setup](README.md#optional-notification-tracking) and [known limitations](KNOWN_LIMITATIONS.md).

## 0.1.1 · Statement imports

- Import original eSewa Excel statements and NIC ASIA MoBank text PDFs alongside [Kharcha CSV](STATEMENTS.md).
- Choose up to four files in one visit to Android's file picker. Preview new amounts and inspect skipped matches before confirming.
- Check status, record counts and running balances before saving. Reconcile overlapping reports and keep prior edits and deletions.
- Open the importer from an empty Home screen. Install over signed version 0.1.0 to keep your existing ledger.

## 0.1.0 · First Android prerelease

**Android 9 or newer** · NPR · English · Nepal time · Version code 2

The first shareable build introduced a signed universal APK for ARM and x86 devices.

### Record and correct payments

- Add expenses or income from Cash, eSewa or NIC ASIA MoBank. Choose the date, time, merchant, category and note.
- Search or filter transactions. Edit, exclude or delete a single entry. Select several to change common fields or remove them together after confirmation.
- Turn on optional notification tracking for the two supported providers. Inspect access, listener connection and the last successful detection separately. Review uncertain entries before they count.

### Understand spending

- Follow confirmed spending, income and net cash flow. Compare date ranges, inspect categories and set optional monthly limits.
- Keep matched bank and wallet transfers out of spending totals. Track fees, refunds and cash withdrawals separately.
- Choose light, dark or system appearance. The app includes a Himalayan wallet icon, the original provider logos and locally bundled typography.

### Protect and move data

- Keep the ledger on your phone with encrypted storage and an optional Android app lock.
- Preview and reconcile local UTF-8 CSV files. Save transactions as CSV or a spending summary as PDF. Exported documents are unencrypted.
- Install next to the earlier evaluation build. The signed app starts with separate storage. [Transfer entries](STATEMENTS.md#move-from-the-evaluation-build) before removing an older copy.

### What still needs checking

The [automated checks](PROGRESS.md) use synthetic data. Real provider notifications, physical biometric sensors and manufacturer file pickers remain unverified. Version 0.1.0 accepted only CSV imports. See [known limitations](KNOWN_LIMITATIONS.md) before relying on automatic capture.

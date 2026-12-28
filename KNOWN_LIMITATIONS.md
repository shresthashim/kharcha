# Known limitations

## Validation still needed

- No physical Android phone was available. The two Google Play listings identify package names and source artwork. They cannot establish notification wording, timing, app signatures or detection coverage. All automated examples are synthetic. See [issue #1](https://github.com/shresthashim/kharcha/issues/1).
- A disposable Android 9 emulator verified listener binding, reboot and revocation. Real background restrictions, grouped updates, app-specific redaction, OEM file pickers and physical biometric sensors still need testing.
- The [0.1.4 APK](https://github.com/shresthashim/kharcha/releases/tag/v0.1.4) is a prerelease. Behavior on individual manufacturers’ devices still needs verification.
- Android may restrict installation or notification access for apps from outside an app store. Manual entry works without notification access. Follow [Android’s restricted settings guidance](https://support.google.com/android/answer/12623953) and your device policy.
- Android must identify the current default SMS app in the same profile as Kharcha. If the lookup fails, NIC ASIA text alerts stay off or pause. The [tracking guide](README.md#optional-notification-tracking) covers retrying the check. The app never chooses a messaging app by its display name.
- The app targets API 36. Lint reports a target SDK notice and additional build and dependency updates for debug. Test target changes before adopting them.

## Recording and correction

- Android can only replay notifications that are still active and accessible. Dismissed or never-posted payments need manual entry or statement reconciliation. Structured NIC ASIA alerts use the printed Nepal time. Other detections use Android post time, so delays can shift reporting periods.
- NIC ASIA text alerts require an approved default messaging app, the exact visible sender `NICA_ALERT`, a masked account, a completed NPR debit or credit, a timestamp, remarks and the bank footer. Labels can be imitated. Redaction, renamed contacts, a new default app and some grouped layouts can prevent detection. Only the newest eligible preview is considered. There is no inbox scan.
- Two same-direction bank alerts with the exact same second, amount and transaction type can be indistinguishable. Check statements for simultaneous payments, differences in bank timestamps and potential repeats. Distinct PDF balance rows retain separate identities.
- eSewa detection requires a readable Android notification from the wallet app. The in-app history may use different wording. A completed merchant payment needs the amount, service or merchant, and completion in the same sentence. The [synthetic examples](app/src/sharedTest/java/np/kharcha/WalletFixture.kt) cover receipts, outgoing transfers and purchases. Delivery and exact preview wording on a physical phone remain unverified.
- The parser accepts a conservative subset of English and Nepali patterns. Unfamiliar formats may be rejected or placed in Review. Inspect both sides of ambiguous transfers, disputed amounts and near repeats. No-reference payments can lack enough information to identify duplicates across different dates or edited files.
- Manual entries are deliberate, independent transactions. Verify the ledger before entering an amount already captured by a notification. Use Edit to correct an existing record. Learned categories can survive deletion of an individual payment.
- Only NPR and Gregorian dates are available. The UI is English. Navigation, onboarding, entry, appearance and document text use Android resources in part. Remaining labels and a reviewed Nepali translation are future work.

## Storage and documents

- The signed app (`np.kharcha.app`) starts with an empty ledger separate from the earlier debug app (`np.kharcha`). Both may appear as Kharcha on a phone with an older build. Check the version under **Settings → About Kharcha**. Only enable notification access on the copy you intend to use. To move entries, export CSV from the older copy, preview it in the new one and verify totals before removing anything.
- No remote copy or password recovery exists. Losing access to the Keystore secret can make the database unreadable. Keep an Android authentication method enrolled if you enable the app lock. The lock covers the UI. The listener can continue recording in the background.
- Exported CSV and PDF files are unencrypted and survive a reset. CSV preserves the listed transactions and notes. It omits settings, learned rules, budgets, transfer links, provider balance metadata and encrypted replay history. It cannot restore the complete app state.
- Version 0.1.4 accepts UTF-8 CSV and the [documented eSewa Excel and MoBank PDF layouts](STATEMENTS.md). Select up to four files of 2 MiB each, with 5,000 records in total. Use Android Downloads or supported local storage. Some manufacturer file providers are excluded.
- Support is specific to single-sheet eSewa BIFF8 XLS and XLSX reports and original MoBank NPR text PDFs with conventional cross-reference tables and individual text cells. Scans, locked files, changed layouts, unsupported encodings, formulas and missing balances can prevent import. A matching layout cannot prove where a file came from. Check the source and amounts before confirming.
- Bank rows lack a transaction reference. Overlapping reports match by timestamp, amounts and resulting balance. Re-entered payments, different notification times and converted CSV files can lack a common identity. Inspect possible repeats and transfer matches in **Review**.
- Report generation and filtering use an in-memory snapshot of ledger entries. Large multi-year ledgers have not been performance-tested on low-memory hardware.

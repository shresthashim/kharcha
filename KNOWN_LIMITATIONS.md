# Known limitations in 0.1.0

## Validation still needed

- No physical Android phone was available. The two Google Play listings identify package names and source artwork. They cannot establish notification wording, timing, app signatures or detection coverage. All automated examples are synthetic. See [issue #1](https://github.com/shresthashim/kharcha/issues/1).
- A disposable Android 9 emulator verified listener binding, reboot and revocation. Real background restrictions, grouped updates, app-specific redaction, OEM file pickers and physical biometric sensors still need testing.
- The signed APK is a prerelease. A disposable Android 9 emulator verified offline installation and a same-version reinstall. Upgrades from an earlier public release and behavior on individual manufacturers’ devices remain untested.
- Android may restrict installation or notification access for apps from outside an app store. Manual entry works without notification access. Follow [Android’s restricted settings guidance](https://support.google.com/android/answer/12623953) and your device policy.
- The release targets API 36. Lint reports one target SDK notice for release and 16 additional build and dependency updates for debug. Test target changes before adopting them.

## Recording and correction

- Android can only replay notifications that are still active and accessible. Dismissed or never-posted payments need manual entry or statement reconciliation. Detection uses the Android post time. A delayed alert can move a payment into another reporting period.
- The parser accepts a conservative subset of English and Nepali patterns. Unfamiliar formats may be rejected or placed in Review. Inspect both sides of ambiguous transfers, disputed amounts and near repeats. No-reference payments can lack enough information to identify duplicates across different dates or edited files.
- Manual entries are deliberate, independent transactions. Verify the ledger before entering an amount already captured by a notification. Correct a record instead of adding an identical replacement. Learned categories can survive deletion of an individual payment.
- Only NPR and Gregorian dates are available. The UI is English. Navigation, onboarding, entry, appearance and document text use Android resources in part. Remaining labels and a reviewed Nepali translation are future work.

## Storage and documents

- The signed app (`np.kharcha.app`) starts with an empty ledger separate from the earlier debug app (`np.kharcha`). Both may appear as Kharcha on a phone with an older build. Check the version under **Settings → About Kharcha**. Only enable notification access on the copy you intend to use. To move entries, export CSV from the older copy, preview it in the new one and verify totals before removing anything.
- No remote copy or password recovery exists. Losing access to the Keystore secret can make the database unreadable. Keep an Android authentication method enrolled if you enable the app lock. The lock covers the UI. The listener can continue recording in the background.
- Exported CSV and PDF files are unencrypted and survive a reset. CSV preserves the listed transactions and notes. It omits settings, learned rules, budgets, transfer links, provider balance metadata and encrypted replay history. It cannot restore the complete app state.
- Imports require the [documented UTF-8 CSV format](STATEMENTS.md), up to 2 MiB and 5,000 rows per file. Excel and provider-specific layouts are unverified. Some device-specific file providers are intentionally excluded. Use Android Downloads or supported local storage.
- Report generation and filtering use an in-memory snapshot of ledger entries. Large multi-year ledgers have not been performance-tested on low-memory hardware.

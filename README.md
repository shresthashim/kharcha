<p align="center"><img src="docs/brand/kharcha.svg" alt="" width="84" height="84"></p>

# Kharcha

**Your money, automatically organized.**

Kharcha is an offline expense and income tracker for Android 9 and later. It records payments in Nepalese rupees, shows where the money went and keeps a local history you can correct. Use it by hand, or let it recognize supported notifications from eSewa and NIC ASIA MoBank.

## Evaluation build 0.1.0-dev

The working app is on the [evaluation branch](https://github.com/shresthashim/kharcha/tree/docs/evaluation-build) while the owner reviews the [stacked pull requests](ROADMAP.md). Automatic detection has been exercised with synthetic fixtures. [Real provider and device validation](https://github.com/shresthashim/kharcha/issues/1) remains open. Treat the ledger as a record of observed activity and check it against your statements.

| Light | Dark | Add an expense |
| --- | --- | --- |
| <img src="docs/screenshots/home.png" width="260" alt="Light dashboard with an emerald spending chart"> | <img src="docs/screenshots/home-dark.png" width="260" alt="Dark dashboard with the same data"> | <img src="docs/screenshots/expense-night.png" width="260" alt="One-tap source selection and expense editor"> |

All screenshots use made-up transactions in an isolated test activity. A new ledger starts empty. See the [screenshots](docs/screenshots) and [editable SVG](docs/brand/kharcha.svg).

## First steps

1. Launch Kharcha and choose **Continue without access** for a manual ledger. To try automatic detection, use **Open notification access**. Android grants broad visibility. Kharcha checks the source package and current profile before reading notification content.
2. Tap **Add entry** on Home or Transactions. Choose **Expense** or **Income**, enter an amount in NPR, choose Cash, eSewa or NIC ASIA, check the date and time, and tap **Save entry**. A merchant, category and note are optional.
3. Open **Transactions** to search or filter. Tap a row to inspect, edit, exclude or delete it. Long-press a row or tap **Select** to edit or delete one or more entries. **Select all** uses the current filtered results. A bulk edit only replaces fields you choose. Confirm the count before applying changes or deleting.
4. Use **Review** to resolve uncertain records and possible repeats before they affect totals. Excluded records stay in history. Check **Settings → Tracking health** for access, connection, installed apps, recent detections and background restrictions.
5. In **Settings**, choose System, Light or Dark. Optional **Monthly limits** show in-app warnings. **Privacy and security** lets you enable Android authentication, choose when to lock or erase local app data.

| Selected payments | Import preview | Settings |
| --- | --- | --- |
| <img src="docs/screenshots/selection.png" width="260" alt="Select, edit or delete the chosen entries"> | <img src="docs/screenshots/statement.png" width="260" alt="Statement preview identifying a repeated payment"> | <img src="docs/screenshots/settings-night.png" width="260" alt="Appearance, security and document controls"> |

## How totals work

Amounts use integer paisa. Reports use Gregorian dates in Asia/Kathmandu, with weeks starting on Sunday. Confirmed payments and fees increase spending. Refunds reduce spending. Cash withdrawals are shown separately. Internal transfers affect neither income nor spending.

For example, funding eSewa with NPR 5,000 from your bank and then paying NPR 1,200 at a shop leaves NPR 1,200 of spending before any fee. Matching the two funding entries requires a transfer cue and supporting evidence. Equal amounts alone are insufficient.

**Analytics** covers today, this week, this month, last month, this year and inclusive custom dates. A reported balance carries the time it appeared in a notification. A delayed or missing message can change the apparent date or leave a gap.

## Privacy and documents

- Kharcha requires no account, banking credentials, internet permission, SMS access or accessibility service. It includes no telemetry or cloud synchronization. Provider artwork and typefaces ship with the app.
- Notification access is optional. Disable it through **Settings → Tracking health → Manage notification access**. Reconnection can recover only notifications still available to Android.
- The database is encrypted with SQLCipher. A key stored in Android Keystore protects the database secret. Backups are disabled. The optional screen lock leaves background capture available.
- Use **Settings → Import and export** to preview a [local CSV](STATEMENTS.md) or save a CSV or [PDF summary](docs/screenshots/report.png). The CSV contains notes and references. Exported files are unencrypted, stay outside the app and must be removed separately. Proprietary Excel import awaits a verified format.
- Review the [security model](SECURITY.md) and [known limitations](KNOWN_LIMITATIONS.md) before testing. Keep real financial data out of debug environments and issue reports.

## Build and verify

Install JDK 21, Android SDK 36, Build Tools 36.0.0 and the Android command-line tools. Set ANDROID_HOME or set sdk.dir in your local.properties file. Initial dependency downloads require a network connection on the development computer. If you cloned the repository before the app branches were merged, check out the evaluation branch first.

```sh
git switch docs/evaluation-build
./gradlew assembleDebug testDebugUnitTest lintDebug
python3 scripts/audit_manifest.py
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. Use a disposable emulator without financial apps for verification. Select the intended emulator with ANDROID_SERIAL before installing or running tests.

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew connectedDebugAndroidTest
```

The [Android workflow](.github/workflows/android.yml) builds and checks feature branches. Pull requests also run Android 15 instrumentation and publish debug and test artifacts. Releases and merges require owner approval.

## Project guides

| Area | Documentation |
| --- | --- |
| Development | [Architecture](ARCHITECTURE.md) · [Decisions](DECISIONS.md) · [Design](DESIGN_SYSTEM.md) · [Artwork credits](docs/brand/README.md) |
| Verification | [Testing](TESTING.md) · [Progress](PROGRESS.md) · [Contributing](CONTRIBUTING.md) |
| Delivery | [Roadmap](ROADMAP.md) · [Changelog](CHANGELOG.md) · [Evaluation notes](RELEASE_NOTES.md) |

Kharcha is independent of eSewa and NIC ASIA. The provider marks identify payment sources and remain the property of their owners.

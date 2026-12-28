# ![Kharcha — Your money, automatically organized.](docs/brand/cover.svg)

<p align="center">
  <strong>Track cash, eSewa and NIC ASIA in one offline NPR ledger.</strong><br>
  Built for Nepal. No sign-up or ads.
</p>

<p align="center">
  <a href="https://github.com/shresthashim/kharcha/releases/download/v0.1.4/Kharcha-0.1.4.apk"><img src="docs/brand/download.svg" alt="Download Kharcha 0.1.4 APK" width="206" height="50"></a>
  <br>
  <strong>Android 9+</strong> · 11.8 MiB<br>
  <a href="https://github.com/shresthashim/kharcha/releases/tag/v0.1.4">0.1.4 prerelease</a> · <a href="https://github.com/shresthashim/kharcha/releases/download/v0.1.4/Kharcha-0.1.4.apk.sha256">SHA-256</a>
</p>

<details>
<summary>Scan to open on a phone</summary>

<p align="center">
  <a href="https://github.com/shresthashim/kharcha/releases/tag/v0.1.4"><img src="docs/brand/install.svg" width="205" height="205" alt="QR code for the Kharcha 0.1.4 GitHub prerelease"></a>
  <br>Choose <strong>Kharcha-0.1.4.apk</strong> under Assets.
</p>

</details>

<p align="center">
  <a href="docs/screenshots/home.png"><img src="docs/screenshots/home.png" width="31%" alt="Light Home showing monthly spending of NPR 5,261.50 and recent payments"></a>
  <a href="docs/screenshots/expense-night.png"><img src="docs/screenshots/expense-night.png" width="31%" alt="Dark manual expense form with eSewa selected and NPR 249.50 entered"></a>
  <a href="docs/screenshots/analytics.png"><img src="docs/screenshots/analytics.png" width="31%" alt="Analytics with daily spending and category totals"></a>
</p>

<p align="center"><sub>Synthetic examples · <a href="docs/screenshots">All screenshots</a></sub></p>

## Your first payment

1. **Install** the [signed APK](https://github.com/shresthashim/kharcha/releases/download/v0.1.4/Kharcha-0.1.4.apk) from GitHub Releases. Open it from Downloads and follow Android’s prompts. You can [verify the file and signing certificate](SECURITY.md#verify-the-android-package) before installing.
2. Choose **Continue without access**. Tap **Add entry**, select Expense or Income, enter an amount and choose Cash, eSewa or NIC ASIA. Check the Nepal date and time, then tap **Save entry**.
3. In **Transactions**, tap a row to edit, exclude or delete it. To change several entries, filter the list and long-press a row or tap **Select**. **Select all** applies to the filtered results. Choose the fields to replace and check the count before confirming.
4. Open **Analytics** to compare dates, categories and payment sources. In **Settings**, set optional monthly limits and choose System, Light or Dark.

**Already using a signed version of Kharcha?** Open the new APK and choose **Update**. Keep Kharcha installed to preserve your ledger. Check **Settings → About Kharcha** for version 0.1.4, build 6.

**Already using the evaluation APK?** The signed app installs separately and starts empty. Keep your old copy until you have [moved your entries](STATEMENTS.md#move-from-the-evaluation-build) and checked the totals.

<details>
<summary>See dark mode, multi-select and the CSV preview</summary>

<p align="center">
  <a href="docs/screenshots/home-dark.png"><img src="docs/screenshots/home-dark.png" width="31%" alt="Monthly activity in dark mode"></a>
  <a href="docs/screenshots/selection.png"><img src="docs/screenshots/selection.png" width="31%" alt="Two selected entries with Edit and Delete actions"></a>
  <a href="docs/screenshots/statement.png"><img src="docs/screenshots/statement.png" width="31%" alt="Statement preview showing which rows will be imported or skipped"></a>
</p>

</details>

## Import your statements

Save your **eSewa Statement Report** (`.xls` or `.xlsx`) and **NIC ASIA MoBank Electronic Account Statement** (text `.pdf`) in Downloads. Open **Settings → Import and export → Choose statements**. Select either file or long-press to choose both. No spreadsheet conversion or bank login is needed.

<p align="center">
  <a href="docs/screenshots/documents.png"><img src="docs/screenshots/documents.png" width="31%" alt="Choose statements for eSewa, NIC ASIA MoBank or Kharcha"></a>
  <a href="docs/screenshots/provider-statement.png"><img src="docs/screenshots/provider-statement.png" width="31%" alt="Light statement preview with five new entries and one unsettled entry"></a>
  <a href="docs/screenshots/provider-statement-night.png"><img src="docs/screenshots/provider-statement-night.png" width="31%" alt="Dark statement preview showing the same synthetic entries"></a>
</p>

Check the source, amounts and skipped matches before saving. Preview totals include transfers. Kharcha reconciles both sides when you import and sends uncertain matches to **Review**. See [supported layouts, limits and troubleshooting](STATEMENTS.md).

## How spending is counted

Moving **NPR 5,000** from your bank to your own eSewa wallet and spending **NPR 1,200** at a shop should show **NPR 1,200 spent**. Kharcha links the two sides of a top-up when the source, direction, timing and transfer details agree. A separate NPR 5 fee would bring spending to NPR 1,205.

| In the ledger | In your reports |
| --- | --- |
| Payments, fees and refunds | Payments and fees add to spending. Refunds reduce it. |
| Incoming payments and cash withdrawals | Income and withdrawals appear separately in cash flow. |
| Matched internal transfers | Both entries stay visible without increasing spending or income. |
| Uncertain or excluded entries | Only confirmed entries contribute to totals. Check **Review** for possible repeats and conflicts. |

Amounts use integer paisa. Dates use the Gregorian calendar in Nepal time. Weeks start on Sunday.

## Optional notification tracking

Open **Settings → Tracking health** and grant Android notification access to Kharcha. The screen shows whether Android connected the listener and when Kharcha last recognized a transaction.

| Where you receive alerts | How to set it up |
| --- | --- |
| **NIC ASIA in Messages** | Turn on **NIC ASIA text alerts** and confirm your default messaging app. Keep notifications and message previews enabled for `NICA_ALERT`. MoBank can be absent. |
| **eSewa** | Allow notifications in the eSewa app and Android settings. Tap the settings icon beside eSewa to check. Kharcha uses eSewa app notifications only. |
| **NIC ASIA MoBank** | Leave **NIC ASIA text alerts** off to use notifications from MoBank itself. Statement imports work with either choice. |

<p align="center">
  <img src="docs/screenshots/bank-alerts.png" width="36%" alt="Tracking health with eSewa and NIC ASIA text alerts in light mode">
  <img src="docs/screenshots/bank-alerts-night.png" width="36%" alt="Tracking health with a detected bank alert in dark mode">
</p>

### Reading eSewa transactions

Kharcha checks the wording in the Android notification. These examples show how it counts a completed transaction.

| eSewa wording | What Kharcha records |
| --- | --- |
| “You have received …” from another person | Incoming payment |
| “You have received …” from NIC ASIA | A possible wallet top-up. It stays in **Review** until matched or checked. |
| “You have transferred …” to another person | Money out of the wallet |
| “Your transaction of … for … has been successfully completed” | A payment to the named merchant or service |

Kharcha cannot read eSewa’s in-app history. If a payment appears only there or its Android notification was dismissed, [import the eSewa statement](STATEMENTS.md) or add it manually.

### NIC ASIA alerts

Clear bank debits and credits are recorded automatically. Kharcha uses the bank’s date and time. A possible repeat or a one-sided wallet transfer may still need **Review**. Check unexpected entries against your statement. A sender label alone cannot prove who sent a message.

Text alerts start off. Enabling them checks supported notifications still visible in Android, then listens for new ones. Kharcha checks the exact app, profile and sender before reading message text. It never opens the SMS inbox or saves message bodies. If you change default messaging apps, switch text alerts off and on to approve the new app.

<details>
<summary>NIC ASIA text alerts greyed out even with Messages selected?</summary>

Version 0.1.2 can miss the default SMS app on Android 14. [Update to 0.1.4](https://github.com/shresthashim/kharcha/releases/download/v0.1.4/Kharcha-0.1.4.apk) without uninstalling Kharcha.

1. In **Tracking health**, check that **Access** shows **Granted**.
2. If Kharcha cannot verify the messaging app, tap **Default apps** and check **SMS app**. Leave Messages selected if it already has the checkmark.
3. Return to Kharcha and tap **Check again** if needed. Turn on **NIC ASIA text alerts** and confirm the app. No inbox permission is needed.

<p align="center">
  <img src="docs/screenshots/messaging-default.png" width="36%" alt="Light theme showing the retry and default app controls">
  <img src="docs/screenshots/messaging-default-night.png" width="36%" alt="Dark theme showing the same recovery controls">
</p>

</details>

**Provider coverage is still being tested.** Emulator checks use synthetic examples. A connected listener cannot recover every missed payment. Dismissed, hidden or never-posted alerts may require a manual entry or [statement reconciliation](STATEMENTS.md). See [physical phone testing](https://github.com/shresthashim/kharcha/issues/1) and [known limitations](KNOWN_LIMITATIONS.md).

## Your data stays on the device

- The ledger is encrypted with SQLCipher. Android Keystore protects its database secret. Enable the optional app lock under **Settings → Privacy and security**.
- The app requests no internet, SMS or accessibility permission. It has no cloud backup or telemetry. You can use the manual ledger with notification access off.
- **Import and export** previews local statements and saves a transaction CSV or a [one-page PDF report](docs/screenshots/report.png). Exports are unencrypted, survive app deletion and need their own safe storage.

## Build from source

[![Android verification](https://github.com/shresthashim/kharcha/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/shresthashim/kharcha/actions/workflows/android.yml?query=branch%3Amain)

Use JDK 21, Android SDK 36, build tools 36.0.0 and Android command-line tools. Set `JAVA_HOME` and `ANDROID_HOME`.

```sh
git clone https://github.com/shresthashim/kharcha.git
cd kharcha
./gradlew assembleDebug testDebugUnitTest lintDebug
python3 scripts/audit_manifest.py
```

The development APK is `app/build/outputs/apk/debug/app-debug.apk`. It installs as **Kharcha Dev**. Follow the [verification guide](TESTING.md) for instrumentation, optimized builds and signing.

| Guide | Start here |
| --- | --- |
| Use the app | [Files and transfers](STATEMENTS.md) · [Security](SECURITY.md) · [Release notes](CHANGELOG.md) |
| Understand the code | [Architecture](ARCHITECTURE.md) · [Decisions](DECISIONS.md) · [Design and credits](DESIGN_SYSTEM.md) |
| Contribute | [Contributing](CONTRIBUTING.md) · [Test results](PROGRESS.md) · [Roadmap](ROADMAP.md) |

Kharcha is independent of eSewa and NIC ASIA. Their logos identify payment sources. The [Kharcha wallet mark](docs/brand/kharcha.svg) is original artwork.

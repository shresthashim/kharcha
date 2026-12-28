# Verification guide

Use synthetic records and a disposable emulator with no financial accounts. Test results and unresolved device checks are in [Progress](PROGRESS.md) and [issue #1](https://github.com/shresthashim/kharcha/issues/1).

## Build both variants

Install JDK 21, Android SDK platform 36, build tools 36.0.0 and the Android command-line tools. Set `JAVA_HOME` and `ANDROID_HOME`. Run from the repository root.

```sh
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/build-tools/36.0.0:$PATH"
./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug assembleRelease lintRelease
python3 scripts/audit_manifest.py
python3 scripts/audit_manifest.py --release app/build/outputs/apk/release/app-release-unsigned.apk
zipalign -c -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk
git diff --cached --check
```

The [Android workflow](.github/workflows/android.yml) runs both builds and manifest checks. Pull requests and pushes to `main` also run the Android 15 tests. The CI APK is **Kharcha Dev**. The release output remains unsigned until the maintainer signs it locally.

## Exercise the app

With one disposable device connected, run `./gradlew connectedDebugAndroidTest`. The first-launch test requires a fresh Kharcha Dev installation. Reinstalling the debug APK with `adb install -r` keeps the completed onboarding state. Use a fresh disposable test profile for another full run. On a clean Android 15 emulator, `bash scripts/emulator_checks.sh` also collects synthetic screenshots from the test host. The actual ledger activity uses a secure window. Never capture a real user's financial screen or publish device logs.

| Area | What to check |
| --- | --- |
| First launch | Start offline, skip notification access and verify the empty ledger. Stop the app, reopen it and check the saved setup choice. |
| Manual entries | Record NPR 120.25 of income, change the source to cash and edit the amount to NPR 75.50. Cancel a deletion, then confirm it. Repeat with the keyboard visible and a rapid double tap on Save. |
| Selection | Create three entries, including two equal amounts. Edit one. Filter to two, use **Select all**, change one field and delete the pair. Verify that the hidden row and its notes survived. |
| Accounting | Match both sides of a synthetic NPR 5,000 top-up and a separate fee. A subsequent NPR 1,200 purchase contributes just NPR 1,200 plus the fee. Unresolved repeats stay in Review. |
| Visuals | Inspect a 320 dp screen and a regular phone at normal and 160% text. Check light, dark and system appearance, the calendar, tab labels, untinted provider icons and keyboard clearance. |
| Local files | Preview the [sample CSV](STATEMENTS.md#prepare-a-kharcha-csv), cancel, import and reimport. Check the skipped count, a lock during file selection, an interrupted write and PDF dates. Remove exported test files. |
| Provider statements | Select synthetic XLS and PDF together, inspect the preview and confirm once. Reimport the same data as XLSX plus PDF. Check transfer matching, overlapping dates, edits and deletions. A malformed second file must leave the entire ledger unchanged. |
| Storage and lock | Exercise Room migrations, a missing or damaged wrapped key, authentication cancellation, lock delays, process death and reset in a disposable profile. Verify no automatic ledger replacement. |
| Notifications | Check source rejection before a payload read. Test grant, binding, reboot, reconnection and revocation on an empty emulator. Inspect only Kharcha's service state. |

A bound service confirms the Android connection. Real provider behavior requires separate device validation. Never dump active notifications or send provider data to GitHub.

## Notification checks

Use [the generated bank example](app/src/sharedTest/java/np/kharcha/AlertFixture.kt) and the isolated [callback tests](app/src/androidTest/java/np/kharcha/BankCaptureTest.kt). The test host creates synthetic Android notifications and an in-memory ledger. It needs no SMS access, financial accounts or provider login.

1. On a disposable Android 14 emulator, try a built-in messaging app, a separately installed test default and no default. Compare the package shown during consent with `adb shell cmd role get-role-holders --user 0 android.app.role.SMS`. The compiled manifest audit requires the `SMS_DELIVER` query and a `SENDTO` query scoped to `smsto`.
   - Tap **Check again** after a failed lookup. Granting access or discovering an app must leave alerts off.
   - Change the default or revoke access during confirmation. Verify Kharcha discards consent. After approval, change the default again and verify that capture pauses and opt-out still works. On the test emulator, confirm the previous app can still post synthetic notifications before testing rejection.
2. Exercise exact and near-match sender labels, wrong packages, a second profile, revocation, opt-out during processing, truncated previews, grouped updates and a hidden body. Require a complete supported bank movement. Check the last visible transaction in a stacked preview.
3. Post equal debits and credits at one instant. Confirm both once. Replay after editing and deletion. Import matching PDF rows in each order. Retain independent manual entries and distinct balance rows.
4. Use the [synthetic wallet previews](app/src/sharedTest/java/np/kharcha/WalletFixture.kt). A receipt of NPR 125.50 from a person, a payment of NPR 83 and a transfer of NPR 46 should produce NPR 125.50 in income and NPR 129 in spending. Repeat the notifications, then delete the entries and replay them. Also check QR payments, incomplete and failed purchases, scheduled events, conflicting short and expanded amounts, and one-time codes. Confirm that eSewa text in Messages cannot enter the wallet ledger.
5. Check a bank-to-wallet top-up before and after the wallet leg arrives. Verify the matched pair contributes neither spending nor income. Inspect consent and settings in both themes and with enlarged text.

## Import checks

[StatementFixtures](app/src/sharedTest/java/np/kharcha/StatementFixtures.kt) and [LegacyWorkbook](app/src/sharedTest/java/np/kharcha/LegacyWorkbook.kt) generate synthetic documents in memory. These sources are available only to tests. The combined example has five new entries, one unsettled row, NPR 695.25 in debits and NPR 700.00 in credits. Once the NPR 500 transfer matches, spending is NPR 195.25 and income is NPR 200.00. A repeat selection should show five matches and no enabled import action.

Use the system picker on a disposable phone as well. Try single selection, long-press selection from Downloads, generic MIME types and a PDF filename with two dots. Reject cloud authorities, more than four files, oversize files and more than 5,000 combined records. Check previews at large text sizes in both themes. Keep real statements off test devices, CI and public bug reports.

## Sign a mobile build

Keep the private key and password outside the checkout. Use the same signing identity for each `np.kharcha.app` update. The signing script reads an existing keystore. Its default alias is `kharcha`. Set `KHARCHA_KEY_ALIAS` if necessary. Leave `KHARCHA_PASSWORD_FILE` unset for an interactive prompt, or set it to the path of an owner-only password file. Never put the password in a command line or Gradle property.

```sh
export KHARCHA_KEYSTORE=/private/path/to/kharcha.p12
bash scripts/sign_release.sh
cd build/deliverables
sha256sum -c Kharcha-0.1.4.apk.sha256
apksigner verify --verbose --print-certs Kharcha-0.1.4.apk
```

The script verifies the manifest, signature, 16 KiB ZIP alignment and four CPU architectures. Compare the signer against [the published certificate fingerprint](SECURITY.md). Retain the R8 mapping privately with the build record.

Before distributing, install the exact APK on an empty test profile. Check cold launch and a restart with no default network. Test a matching-signer update and coexistence with `np.kharcha`. Compare the downloaded APK to the signed file and verify its checksum again. Record the commit, package, version, Android versions, test outcomes and remaining risks.

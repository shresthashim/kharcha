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

With one disposable device connected, run `./gradlew connectedDebugAndroidTest`. On a clean Android 15 emulator, `bash scripts/emulator_checks.sh` also collects synthetic screenshots from the test host. The actual ledger activity uses a secure window. Never capture a real user's financial screen or publish device logs.

| Area | What to check |
| --- | --- |
| First launch | Start offline, skip notification access and verify the empty ledger. Stop the app, reopen it and check the saved setup choice. |
| Manual entries | Record NPR 120.25 of income, change the source to cash and edit the amount to NPR 75.50. Cancel a deletion, then confirm it. Repeat with the keyboard visible and a rapid double tap on Save. |
| Selection | Create three entries, including two equal amounts. Edit one. Filter to two, use **Select all**, change one field and delete the pair. Verify that the hidden row and its notes survived. |
| Accounting | Match both sides of a synthetic NPR 5,000 top-up and a separate fee. A subsequent NPR 1,200 purchase contributes just NPR 1,200 plus the fee. Unresolved repeats stay in Review. |
| Visuals | Inspect a 320 dp screen and a regular phone at normal and 160% text. Check light, dark and system appearance, the calendar, tab labels, untinted provider icons and keyboard clearance. |
| Local files | Preview the [sample CSV](STATEMENTS.md), cancel, import and reimport. Check the skipped count, a lock during file selection, an interrupted write and PDF dates. Remove exported test files. |
| Storage and lock | Exercise Room migrations, a missing or damaged wrapped key, authentication cancellation, lock delays, process death and reset in a disposable profile. Verify no automatic ledger replacement. |
| Notifications | Check source rejection before a payload read. Test grant, binding, reboot, reconnection and revocation on an empty emulator. Inspect only Kharcha's service state. |

A bound service confirms the Android connection. Real provider behavior requires separate device validation. Never dump active notifications or send provider data to GitHub.

## Sign a mobile build

Keep the private key and password outside the checkout. Use the same signing identity for each `np.kharcha.app` update. The signing script reads an existing keystore. Its default alias is `kharcha`. Set `KHARCHA_KEY_ALIAS` if necessary. Leave `KHARCHA_PASSWORD_FILE` unset for an interactive prompt, or set it to the path of an owner-only password file. Never put the password in a command line or Gradle property.

```sh
export KHARCHA_KEYSTORE=/private/path/to/kharcha.p12
bash scripts/sign_release.sh
cd build/deliverables
sha256sum -c Kharcha-0.1.0.apk.sha256
apksigner verify --verbose --print-certs Kharcha-0.1.0.apk
```

The script verifies the manifest, signature, 16 KiB ZIP alignment and four CPU architectures. Compare the signer against [the published certificate fingerprint](SECURITY.md). Retain the R8 mapping privately with the build record.

Before distributing, install the exact APK on an empty test profile. Check cold launch and a restart with no default network. Test a matching-signer update and coexistence with `np.kharcha`. Compare the downloaded APK to the signed file and verify its checksum again. Record the commit, package, version, Android versions, test outcomes and remaining risks.

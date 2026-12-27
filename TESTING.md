# Verification

Set ANDROID_HOME or sdk.dir in local.properties. Use JDK 21 and Android SDK 36 with build tools 36.0.0.

    ./gradlew assembleDebug testDebugUnitTest lintDebug
    ./gradlew connectedDebugAndroidTest
    apkanalyzer manifest permissions app/build/outputs/apk/debug/app-debug.apk

Run instrumentation only on a dedicated test device. Check for an empty first launch, access denial, reconnection, reboot with an active notification, revoked access, offline mode, process death, large type and dark mode. Confirm unrelated sources cannot trigger content reads. Inspect logcat locally for accidental payload output. Do not upload device logs.

See PROGRESS.md for results and issue #1 for hardware validation.

Run `python3 scripts/audit_manifest.py` after packaging. This checks the APK permission set, package visibility, backup flag, cleartext policy and listener binding. CI uploads screenshots rendered in an isolated synthetic Compose host. The real activity uses FLAG_SECURE. Instrumentation is restricted to a disposable device.

## Manual entry regression checks

Use an empty disposable emulator with notification access off. Add synthetic income of NPR 120.25 from Home. Verify both the database insert and the return to Home. Edit it to NPR 75.50, cancel a delete and then confirm deletion. Repeat from Transactions with Select or long press. Select a single payment among equal amounts and confirm that the adjacent entry is unchanged. Filter to two of three entries before Select all, edit the matching pair, then delete the pair. The hidden row must survive.

The Android 9 test host writes opted-in fixture images only to private files. Copy them with adb run-as on the disposable debug emulator before uninstalling. Newer CI emulators publish the synthetic fixture directory in their test reports. Real user activity remains protected.

## Documents

Run DocumentTest and StatementDbTest for the Android intent contract, URI filtering, cancellation, synthetic lock transition, no-write preview, duplicate checks, portable identity, edit and deletion replay, invalid files, report dates and PDF rendering. Most tests use controlled streams. On a test device, repeat with Android Files and a private folder using the synthetic CSV in STATEMENTS.md. Verify cancel, review, repeated import, loss of access, lock during selection and an interrupted save. Remove exported test files afterward.

## Notification service lifecycle

On a disposable, empty test emulator, verify that access starts off. Enable access for Kharcha, confirm that Android binds CaptureService, reboot, unlock the emulator and verify a fresh binding. Revoke notification access and confirm that Android removes the service. Inspect only the Kharcha service state. Never dump active notification payloads or copy notification histories into test output. A binding says nothing about whether a provider posts a usable notification.

## Entry and appearance controls

Open Settings and select Light, Dark and System. Check the selected radio option, calendar contrast and readable status bar. Repeat with text at 160% and a portrait width of 320 dp. Open Add entry and verify that the two real provider marks are untinted in both themes. Select a bank, save a synthetic payment and change it to cash. In a pair of equal amounts, make sure only the selected source changes. Test editing with the keyboard visible, a failed save followed by retry, repeated taps during a delayed write and after success, and a 198 dp high editing area. A leap day selected in the calendar should survive confirmation unchanged.

## Packaging and review

From the repository root, run the following after configuring JDK 21 and Android SDK 36. Put the SDK's build-tools/36.0.0 directory on PATH for apksigner and zipalign. The unsigned variant is for inspection only.

    ./gradlew assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug assembleRelease lintRelease
    python3 scripts/audit_manifest.py
    python3 scripts/audit_manifest.py app/build/outputs/apk/release/app-release-unsigned.apk
    apksigner verify --verbose app/build/outputs/apk/debug/app-debug.apk
    zipalign -c -P 16 4 app/build/outputs/apk/debug/app-debug.apk
    zipalign -c -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk
    git diff --cached --check

On a clean Android 15 emulator with no financial accounts, run `bash scripts/emulator_checks.sh` to generate the same synthetic screenshots as CI. This script expects one disposable device and uses its Pictures folder. For Android 9, run the instrumented tests directly with the captureFixtures argument and copy the app-private fixture files before uninstalling. Never collect real-device notification or transaction screenshots.

Before sharing a test build, record the commit, variant, Android versions, test counts and unresolved checks. Verify that the APK contains the required source artwork, font and license assets. Launch it with no default network, restart it, and verify first-run behavior with notification access off. Test an upgrade only on a throwaway profile using matching signing keys.

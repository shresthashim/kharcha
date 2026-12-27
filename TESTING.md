# Verification

Set ANDROID_HOME or sdk.dir in local.properties. Use JDK 21 and Android SDK 36 with build tools 36.0.0.

    ./gradlew assembleDebug testDebugUnitTest lintDebug
    ./gradlew connectedDebugAndroidTest
    apkanalyzer manifest permissions app/build/outputs/apk/debug/app-debug.apk

Run instrumentation only on a dedicated test device. Check for an empty first launch, access denial, reconnection, reboot with an active notification, revoked access, offline mode, process death, large type and dark mode. Confirm unrelated sources cannot trigger content reads. Inspect logcat locally for accidental payload output. Do not upload device logs.

See PROGRESS.md for results and issue #1 for hardware validation.

Run `python3 scripts/audit_manifest.py` after packaging. This checks the APK permission set, package visibility, backup flag, cleartext policy and listener binding. CI uploads screenshots rendered in an isolated synthetic Compose host. The real activity uses FLAG_SECURE. Instrumentation is restricted to a disposable device.

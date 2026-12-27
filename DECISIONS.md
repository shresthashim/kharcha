# Engineering decisions

## Android and delivery

Kharcha is a single native Kotlin app for Android 9 and newer. Gradle 8.13, Android Gradle Plugin 8.13.2 and JDK 21 produce Java 17 bytecode for SDK 36. Keep the Gradle distribution digest pinned. Recheck [toolchain compatibility](https://developer.android.com/build/releases/about-agp) before upgrading.

The first evaluation APK used the application ID `np.kharcha` and a debug certificate. The optimized mobile build uses `np.kharcha.app` and a dedicated release certificate. This lets an evaluator install both, retain the original ledger and choose when to transfer entries. The Kotlin namespace remains `np.kharcha`. A debug build now displays **Kharcha Dev**. Android grants notification access per installation.

Use one APK containing ARM and x86 in 32-bit and 64-bit versions. R8 and resource shrinking keep the direct download small. Build and audit the unsigned release in CI. Sign and verify the final APK locally using [the release procedure](TESTING.md). Keep signing material out of Git and CI. Each update needs the same application ID and certificate and a higher version code.

## Capture and identity

Android binds the notification listener. Its connection callback can recheck active notifications. Polling cannot recover dismissed notifications, so there is no periodic WorkManager job. Check the exact package and Android user profile before accessing content.

The source list and category choices are fixed. Room persists enum names, so renaming an existing value requires a migration. Each notification event and provider reference produces a separate opaque receipt scoped to source and direction. Fees have their own identity. Near repeats without reliable references go to Review. Manual entries remain independent.

## Ledger and reports

Store positive integer paisa and use the transaction type to determine direction. Calculate civil dates in Asia/Kathmandu, starting weeks on Sunday. Compare the current month to date with the complete previous month. Daily averages include all elapsed calendar days in the selected period. Flag a spending peak only if it reaches three times the mean of at least six other positive-spending days.

Monthly limits are optional, recurring and local. Refunds offset spending in the category and month of the refund. The UI displays limit warnings without a notification-posting permission.

## Storage and authentication

SQLCipher protects the complete Room database, including reference and category metadata. Android Keystore protects the database secret. Do not recreate a ledger whose key is missing or invalid.

Lock the screen independently of the database. Background recording must work while the UI is locked. Requiring a biometric check on every database write would block that use case. The authenticated state lives in memory. See [the privacy model](SECURITY.md).

## Documents

Use a bounded, documented UTF-8 CSV with preview and a second identity check at commit time. Wait for verified provider layouts before adding spreadsheet readers. Restrict the Android file picker to local document providers. CSV preserves transaction details. The one-page A4 PDF shares aggregate figures without individual merchant names. See [the CSV specification](STATEMENTS.md).

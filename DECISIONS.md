# Engineering decisions

## Android and delivery

Kharcha is a single native Kotlin app for Android 9 and newer. Gradle 8.13, Android Gradle Plugin 8.13.2 and JDK 21 produce Java 17 bytecode for SDK 36. Keep the Gradle distribution digest pinned. Recheck [toolchain compatibility](https://developer.android.com/build/releases/about-agp) before upgrading.

The first evaluation APK used the application ID `np.kharcha` and a debug certificate. The optimized mobile build uses `np.kharcha.app` and a dedicated release certificate. This lets an evaluator install both, retain the original ledger and choose when to transfer entries. The Kotlin namespace remains `np.kharcha`. A debug build now displays **Kharcha Dev**. Android grants notification access per installation.

Use one APK containing ARM and x86 in 32-bit and 64-bit versions. R8 and resource shrinking keep the direct download small. Build and audit the unsigned release in CI. Sign and verify the final APK locally using [the release procedure](TESTING.md). Keep signing material out of Git and CI. Each update needs the same application ID and certificate and a higher version code.

## Capture and identity

Keep eSewa on its app notification path. For NIC ASIA, offer one notification source at a time. MoBank is the default. The owner can explicitly choose `NICA_ALERT` previews from the current default messaging app. Bind this choice to the package approved at setup so it cannot silently move to a new messaging app.

For eSewa, read “received” as incoming and “you have transferred” as outgoing. A “transaction of” amount counts as a purchase only with a payee and a completion clause in the same sentence. The title alone cannot prove a purchase. Allow the period after `NPR` in wallet previews. Keep NIC ASIA receipts eligible for transfer matching so moving money between the two accounts cannot inflate income.

Use `Telephony.Sms.getDefaultSmsPackage` as the authority. On Android 14 the protected `SMS_DELIVER` action alone can leave a separately installed default app invisible. Also declare visibility for the `SENDTO` activity with the `smsto` scheme that [Android checks for messaging apps](https://android.googlesource.com/platform/frameworks/base/+/android-14.0.0_r1/telephony/common/com/android/internal/telephony/SmsApplication.java#335). Never infer the default from a link handler, app label or hard-coded package list. No inbox permission, telephony receiver or SMS database is involved.

Use a narrow English bank format and a strict Nepal timestamp. The title and app checks limit accidental matches but do not authenticate a bank. Clear debits and credits can be confirmed immediately. Possible duplicates and unmatched wallet transfers keep their existing safeguards. Discard account digits and free-form remarks before persistence.

Android binds the notification listener. Its connection callback can recheck active notifications. Polling cannot recover dismissed notifications, so there is no periodic WorkManager job. Check the exact package and Android user profile before accessing content.

The source list and category choices are fixed. Room persists enum names, so renaming an existing value requires a migration. Each notification event and provider reference produces a separate opaque receipt scoped to source and direction. Fees have their own identity. Near repeats without reliable references go to Review. Manual entries remain independent.

## Ledger and reports

Store positive integer paisa and use the transaction type to determine direction. Calculate civil dates in Asia/Kathmandu, starting weeks on Sunday. Compare the current month to date with the complete previous month. Daily averages include all elapsed calendar days in the selected period. Flag a spending peak only if it reaches three times the mean of at least six other positive-spending days.

Monthly limits are optional, recurring and local. Refunds offset spending in the category and month of the refund. The UI displays limit warnings without a notification-posting permission.

## Storage and authentication

SQLCipher protects the complete Room database, including reference and category metadata. Android Keystore protects the database secret. Do not recreate a ledger whose key is missing or invalid.

Lock the screen independently of the database. Background recording must work while the UI is locked. Requiring a biometric check on every database write would block that use case. The authenticated state lives in memory. See [the privacy model](SECURITY.md).

## Documents

Accept the [documented formats](STATEMENTS.md) through the local Android file picker. Detect file types by their contents because some phone file managers supply generic MIME types. Keep the eSewa Excel and MoBank PDF readers specific to known statement structures. Validate totals and balances before showing the preview. The PDF title and columns alone cannot identify the issuer, so the preview asks the user to check the source.

Compare identities across all selected files and the ledger. Recheck them in a single database transaction on confirmation. MoBank statements lack a transaction reference. Include the ending balance of each posting in a digest so overlapping reports can match even after pagination and row numbers change. Keep raw account details and balances out of the imported entries.

CSV preserves transaction details. The one-page A4 PDF shares aggregate figures without individual merchant names.

# Privacy boundary

Use synthetic fixtures only. Never send real records to issues, PRs or CI. Report security problems privately to the maintainer.

Android grants broad notification access. Revoke it through Settings → Special app access → Notification access → Kharcha. Disable access before clearing app storage to prevent recovery from active notifications. Clearing storage deletes local app data. Files you explicitly export must be removed separately.

A debug build is for evaluation. A compromised OS or unlocked debug environment is outside the protection boundary. Verify the final merged APK before using financial information.

## Encrypted ledger

Room opens [SQLCipher for Android](https://github.com/sqlcipher/sqlcipher-android) with a random 32-byte database secret. An Android Keystore AES key wraps the secret with [AES-GCM](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec) and a fresh provider-generated nonce. The wrapped file is kept under noBackupFilesDir. Android backup and device transfer are disabled for financial stores. Missing or invalid key material must fail closed. No destructive migration fallback is configured.

The Keystore key is available to this app after device unlock so the background listener can record while the UI is closed. An app lock is an additional screen-access control. It cannot protect against process compromise. SQLCipher Java logging is disabled. The database and wrapped secret stay on the device.

## Screen access and deletion

From Settings → Privacy and security, choose when to lock after leaving the app. Android verifies changes through [BiometricPrompt](https://developer.android.com/identity/sign-in/biometric-auth). Android 9 and 10 require a compatible strong biometric. Android 11 and later can also use the system screen lock. Kharcha only receives the outcome. Keep a supported method enrolled. If all verification methods are lost, restore one in Android settings. Clearing app data to regain access destroys the ledger.

The app starts locked when enabled. Authentication survives configuration changes in the activity's ViewModel. Background periods use elapsed realtime. A cold process has no authenticated session. A lock hides unfinished forms and prevents UI access while notification capture can continue. The lock setting and display preferences live in app-private DataStore, outside the encrypted ledger.

To reset Kharcha, revoke notification access, return to Privacy and security and confirm Erase all data. If the app lock is enabled, Android verifies again. The app requests [Android's own application data reset](https://developer.android.com/reference/android/app/ActivityManager#clearApplicationUserData()). This closes the app and removes app-private records, settings, rules, limits and replay markers. A reset cannot erase copies exported to user-selected folders. Remove those separately. Individual deletion removes the selected rows, while learned rules and opaque notification identities can remain.

## Selected files

Only choose documents you control. Kharcha requests [local files](https://developer.android.com/reference/android/content/Intent#EXTRA_LOCAL_ONLY) and checks each returned content URI against the platform external storage, Downloads and media document authorities. Other providers, including some device-specific file managers, are rejected. There is no broad storage permission, persistent document grant, cloud upload or filename history in the app. The Android file picker may maintain its own list of recent files.

Incoming CSV is size-limited. Errors name fields and record numbers without quoting the input. Spreadsheet-sensitive text in outgoing CSV is quoted and prefixed. Treat all exports as confidential and unencrypted. CSV includes categories, merchants, notes, references and review states. PDF omits individual entries. After a failed export or interrupted file operation, remove incomplete files manually.

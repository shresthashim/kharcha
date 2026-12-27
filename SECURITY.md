# Privacy boundary

Use synthetic fixtures only. Never send real records to issues, PRs or CI. Report security problems privately to the maintainer.

Android grants broad notification access. Revoke it through Settings → Special app access → Notification access → Kharcha. Disable access before clearing app storage to prevent recovery from active notifications. Clearing storage deletes local app data. Files you explicitly export must be removed separately.

A debug build is for evaluation. A compromised OS or unlocked debug environment is outside the protection boundary. Verify the final merged APK before using financial information.

## Encrypted ledger

Room opens [SQLCipher for Android](https://github.com/sqlcipher/sqlcipher-android) with a random 32-byte database secret. An Android Keystore AES key wraps the secret with [AES-GCM](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec) and a fresh provider-generated nonce. The wrapped file is kept under noBackupFilesDir. Android backup and device transfer are disabled for financial stores. Missing or invalid key material must fail closed. No destructive migration fallback is configured.

The Keystore key is available to this app after device unlock so the background listener can record while the UI is closed. An app lock is an additional screen-access control. It cannot protect against process compromise. SQLCipher Java logging is disabled. The database and wrapped secret stay on the device.

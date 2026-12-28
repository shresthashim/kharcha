# Security and privacy

Use synthetic fixtures only. Never send real records to issues, PRs or CI. Report security problems privately to the maintainer.

Android grants broad notification access. Revoke it through Settings → Special app access → Notification access → Kharcha. Disable access before clearing app storage to prevent recovery from active notifications. Clearing storage deletes local app data. Files you explicitly export must be removed separately.

## Verify the Android package

The signed Kharcha prerelease is `np.kharcha.app`. Kharcha Dev uses `np.kharcha` and a separate debug certificate. Treat development builds as disposable. Neither variant requests internet, SMS or accessibility permissions.

The SHA-256 fingerprint of the **public signing certificate** is

```text
E1:28:59:77:9F:4B:70:44:58:C0:9D:BF:69:1F:A7:39:EC:41:42:C7:F3:E9:A5:81:FF:44:1C:10:30:BB:57:BA
```

With Android Build Tools installed, use `apksigner verify --print-certs Kharcha-0.1.3.apk` to check the signer. Ignore punctuation and case when comparing the certificate digest. Verify the file itself using the [0.1.3 checksum](https://github.com/shresthashim/kharcha/releases/download/v0.1.3/Kharcha-0.1.3.apk.sha256) on the [prerelease page](https://github.com/shresthashim/kharcha/releases/tag/v0.1.3). The checksum changes as the APK changes. The certificate identifies the signer across updates.

Keep the signing key and password private and backed up separately. Follow [Android’s signing guidance](https://developer.android.com/studio/publish/app-signing). No private key or password belongs in a source archive, workflow output or release asset. A compromised OS or unlocked debug environment is outside the protection boundary.

## Notification privacy

By default Kharcha accepts only the [eSewa app](https://play.google.com/store/apps/details?id=com.f1soft.esewa) and [NIC ASIA MoBank](https://play.google.com/store/apps/details?id=com.f1soft.nicasiamobilebanking) in the current Android profile. It rejects other packages before reading their notifications. On Android 10 and later the posting package must also match. Package names do not establish who signed an app.

**NIC ASIA text alerts** is off by default. Opting in replaces the MoBank notification source with the specific messaging app approved on this phone. Kharcha checks notification access and Android's [default SMS package](https://developer.android.com/reference/android/provider/Telephony.Sms#getDefaultSmsPackage(android.content.Context)) again when you confirm. It stores the approved package name in private settings. If the default changes or Android cannot verify it, bank alerts pause.

The manifest declares [package visibility](https://developer.android.com/training/package-visibility/declaring) for SMS delivery and apps that handle `smsto:` links. This helps Android identify the current default. Handling a link alone never qualifies an app for capture. Kharcha has no SMS receiver or inbox access and sends no messages.

For this source, Kharcha checks the notification title for the exact sender label `NICA_ALERT` before reading the preview. It skips group summaries, mixed senders, hidden content and unsupported formats. A label can be imitated. Confirm unexpected payments in your bank records. The ledger receives structured fields and opaque replay markers. It never receives account digits, remarks or message text from this path. The latest text alert time shown in Tracking health lives in memory.

To stop just this feature, turn off **Settings → Tracking health → NIC ASIA text alerts**. Direct app detection resumes for MoBank if available. Revoke Android notification access to stop all sources.

## Encrypted ledger

Room opens [SQLCipher for Android](https://github.com/sqlcipher/sqlcipher-android) with a random 32-byte database secret. An Android Keystore AES key wraps the secret with [AES-GCM](https://developer.android.com/reference/android/security/keystore/KeyGenParameterSpec) and a fresh provider-generated nonce. The wrapped file is kept under noBackupFilesDir. Android backup and device transfer are disabled for financial stores. Missing or invalid key material must fail closed. No destructive migration fallback is configured.

The Keystore key is available to this app after device unlock so the background listener can record while the UI is closed. An app lock is an additional screen-access control. It cannot protect against process compromise. SQLCipher Java logging is disabled. The database and wrapped secret stay on the device.

## Screen access and deletion

From Settings → Privacy and security, choose when to lock after leaving the app. Android verifies changes through [BiometricPrompt](https://developer.android.com/identity/sign-in/biometric-auth). Android 9 and 10 require a compatible strong biometric. Android 11 and later can also use the system screen lock. Kharcha only receives the outcome. Keep a supported method enrolled. If all verification methods are lost, restore one in Android settings. Clearing app data to regain access destroys the ledger.

The app starts locked when enabled. Authentication survives configuration changes in the activity's ViewModel. Background periods use elapsed realtime. A cold process has no authenticated session. A lock hides unfinished forms and prevents UI access while notification capture can continue. The lock setting and display preferences live in app-private DataStore, outside the encrypted ledger.

To reset Kharcha, revoke notification access, return to Privacy and security and confirm Erase all data. If the app lock is enabled, Android verifies again. The app requests [Android's own application data reset](https://developer.android.com/reference/android/app/ActivityManager#clearApplicationUserData()). This closes the app and removes app-private records, settings, rules, limits and replay markers. A reset cannot erase copies exported to user-selected folders. Remove those separately. Individual deletion removes the selected rows, while learned rules and opaque notification identities can remain.

## Selected files

Only choose documents you control. Kharcha requests [local files](https://developer.android.com/reference/android/content/Intent#EXTRA_LOCAL_ONLY) and checks each returned content URI against the platform external storage, Downloads and media document authorities. Other providers, including some device-specific file managers, are rejected. There is no broad storage permission, persistent document grant, cloud upload or filename history in the app. The Android file picker may maintain its own list of recent files.

Each [statement](STATEMENTS.md) is limited to 2 MiB. Kharcha checks the entire selection before writing. Excel and PDF readers limit decoded content and record counts. They never execute formulas or scripts, extract files to disk or fetch linked resources. Errors name fields and record numbers without quoting the input. A matching format cannot authenticate a document. Check the issuer and amounts before confirming.

Provider imports keep payment details such as the amount, time, source, type, recognized counterparty and eSewa reference. They discard statement headers, balances and free-form descriptions. The bank reader uses the resulting balance as one input to an opaque replay marker. The original files remain wherever you saved them.

Spreadsheet-sensitive text in outgoing CSV is quoted and prefixed. Treat all exports as confidential and unencrypted. CSV includes categories, merchants, notes, references and review states. The spending PDF omits individual entries. After a failed export or interrupted file operation, remove incomplete files manually.

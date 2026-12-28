# Project status

## Android 0.1.4 prerelease

[Kharcha 0.1.4](https://github.com/shresthashim/kharcha/releases/tag/v0.1.4) uses `np.kharcha.app`, version code 6 and Room schema 4. The [wallet guide](README.md#reading-esewa-transactions) describes which previews count as income, spending or a possible top-up. The notification sources, permissions and database schema are unchanged.

| Check | Result |
| --- | --- |
| Reproduction | Three synthetic tests failed on 0.1.3. A period after `NPR` prevented receipt and transfer detection, and the completed purchase wording could leave a payment unconfirmed or missing. |
| Regression | 65 JVM tests and 67 Android 14 tests passed. They cover conflicting previews, totals, deletion and replay, and both arrival orders for a bank-to-wallet transfer. |
| Android listener | A disposable sender posted eight synthetic notifications on an offline Android 14 emulator. Kharcha Dev saved four confirmed movements and one top-up for review. A failed payment, a conflicting preview and a one-time code produced no entries. Reconnecting with the same notifications still active left five rows in the encrypted ledger. |
| Totals | The four confirmed entries produced NPR 156.50 spent and NPR 125.50 received. The unmatched top-up contributed zero. Separate callback tests matched both sides of a top-up without increasing either total. |
| Build | Debug, instrumentation and optimized release builds passed. Both compiled manifests and release ZIP alignment passed. Offline lint reported one existing target SDK warning per variant. |
| Signed candidate | The 11.8 MiB universal APK matched the [published signing certificate](SECURITY.md#verify-the-android-package). Android 14 accepted the update over signed 0.1.3 and kept the UID, data directory, original install time and notification grant. A fresh installation also launched offline beside Kharcha Dev. The listener connected after restart in both cases. |
| Installation QR | The [QR code](docs/brand/install.svg) decoded to the 0.1.4 GitHub prerelease at 164, 205, 246 and 410 pixels. |

The emulator used only synthetic examples. A wallet’s in-app history does not establish what Android delivers. Physical phone verification remains open in [issue #1](https://github.com/shresthashim/kharcha/issues/1).

## Android 0.1.3 prerelease

[Kharcha 0.1.3](https://github.com/shresthashim/kharcha/releases/tag/v0.1.3) uses the existing application ID `np.kharcha.app`, version code 5 and Room schema 4. See [Tracking health](README.md#optional-notification-tracking) for the new retry controls.

On a disposable offline Android 14 emulator, the 0.1.2 lookup found the built-in Messages app but returned no package when a separately installed test app held the SMS role. Adding visibility for the `smsto` activity restored the same Android lookup. With no default it still returned no package. The [decision](DECISIONS.md#capture-and-identity) explains why a link handler alone cannot authorize capture.

The real consent screen accepted the selected test package. Two synthetic bank previews reached the encrypted ledger through the Android listener. Replaying both left two confirmed records. A different sender and a previously approved app that could still post after losing the default role produced no entries. Restarting the test process interrupted the listener during one run. Reconnecting recovered the active previews, and a separate run verified live delivery with a continuous connection.

| Check | Result |
| --- | --- |
| Regression | 60 JVM and 65 Android 14 tests passed. All 17 tracking and listener tests passed again at 320 dp, including recovery at 160% text. |
| Android 15 | The [merged build](https://github.com/shresthashim/kharcha/actions/runs/52294216935) passed 60 JVM and 65 Android tests with no failures or skips. |
| Recovery | The system default app settings opened on Android 14. Signed 0.1.2 reconnected after a forced stop and relaunch outside the test runner. |
| Build | Debug, instrumentation and optimized release builds passed. Both compiled manifests and release ZIP alignment passed. The audit rejected nine invalid variations. Offline lint reported the existing target SDK warning in both variants. |
| Signed update | An offline Android 14 emulator accepted 0.1.3 over 0.1.2. Android preserved the app’s UID, data directory, installation time and notification grant. The listener reconnected after restart. Android made the selected test messaging app visible to the new build. |
| Clean install | The signed APK launched and restarted offline alongside Kharcha Dev. The listener connected after access was granted. |
| Public download | The APK from [release commit `7edb14a`](https://github.com/shresthashim/kharcha/commit/7edb14a7a1ebf97169cf21540e0c855265678735) is 12,335,445 bytes (11.8 MiB). The public download matched the tested APK byte for byte, passed its checksum and had the same [signer](SECURITY.md#verify-the-android-package) as 0.1.2. |

The installation QR for this version decoded to the 0.1.3 prerelease page at 164, 205, 246 and 410 pixels. The [verification guide](TESTING.md#notification-checks) distinguishes these checks from [physical phone validation](https://github.com/shresthashim/kharcha/issues/1). No real provider or inbox was used. No database migration or new permission is needed.

## Android 0.1.2 prerelease

The [0.1.2 build](https://github.com/shresthashim/kharcha/releases/tag/v0.1.2) uses `np.kharcha.app`, version code 4 and the existing version 4 Room schema. [Tracking setup](README.md#optional-notification-tracking) explains how to choose NIC ASIA text alerts without installing MoBank. eSewa remains app-only.

| Check | Local result |
| --- | --- |
| Reproduction | A synthetic bank credit posted by a messaging app failed the previous direct-package gate. With the optional source enabled, clear credits and debits now save automatically. |
| Android 9 Messages | An offline test emulator with neither provider installed accepted two simulated bank alerts and ignored another sender. The first run missed the second payment because Messages stacked earlier alerts in the expanded view. After the fix, a fresh run verified both confirmed entries in the encrypted ledger. |
| eSewa path | A disposable test-only sender on the offline emulator exercised the exact wallet package filter. Repeated QR and incoming notifications produced one entry each. An offer and a one-time code produced none. The simulator was removed. |
| Regression tests | 60 JVM tests and 63 Android 9 tests passed. Fifteen notification and UI checks passed again at 320 dp, including 160% text. Eleven tall-screen checks passed with synthetic light and dark screenshots. |
| Build | Debug, instrumentation and optimized release builds passed. Both compiled manifest audits and release alignment passed. Offline lint reported zero errors, seven debug notices and one release target SDK notice. No new runtime permission, dependency or database migration was needed. |
| Downloads | The installation QR decoded to the 0.1.2 prerelease page at 164, 205, 246 and 410 pixels. Compare the public APK with its [checksum and signer](SECURITY.md#verify-the-android-package). |

The [Android workflow](https://github.com/shresthashim/kharcha/actions/workflows/android.yml) records per-commit builds and Android 15 checks. These synthetic results do not establish real-world coverage. Physical device delivery, redaction and the providers’ wording remain open in [issue #1](https://github.com/shresthashim/kharcha/issues/1). See [known limitations](KNOWN_LIMITATIONS.md).

## Android 0.1.1 prerelease

The 0.1.1 prerelease used `np.kharcha.app`, version code 3, and the existing ledger schema. [PR #20](https://github.com/shresthashim/kharcha/pull/20) covers provider imports, previews and verification.

The [import guide](STATEMENTS.md) covers direct eSewa XLS and XLSX and NIC ASIA MoBank text PDF imports alongside Kharcha CSV. The readers inspect the document signature, validate the layout and check balances before returning any rows. A selection of up to four documents shares one preview and one database transaction. No new dependency, permission or notification source was added.

| Check | Result |
| --- | --- |
| Android builds | Debug, instrumentation and optimized release builds passed, as did both manifest audits and 16 KiB release ZIP alignment. Local offline lint reported zero errors, seven version notices in debug and one target SDK notice in release. |
| Local unit tests | 49 passed. Synthetic inputs cover Excel date systems, compact workbooks, shared strings, compressed PDFs, repeated headings, malformed data and size limits. |
| Android 9 emulator | 50 passed offline on a fresh test installation. Seven document checks also passed at 320 dp with 160% text. Reusing a completed setup once caused the first-launch test to time out. The [test guide](TESTING.md) now explains how to repeat it. |
| Android 15 emulator | The [import workflow](https://github.com/shresthashim/kharcha/actions/runs/52243721921) passed 49 unit tests and 50 Android tests with no failures or skips. |
| Signed update | Android 9 accepted an offline upgrade over signed 0.1.0. The original synthetic payment exported identically before and after the upgrade. Selecting XLS and PDF together through Android Downloads added all seven new entries and matched the internal transfer. An overlapping XLSX added just the one new payment. |
| Import and reconciliation | Synthetic mixed imports checked the preview, atomic writes, transfer matching, repeated downloads, edited and deleted bank entries, and failure of a second file. Independently generated workbooks up to 4,750 rows and a compressed PDF also parsed locally. |
| Documentation | The README and statement guide fit 320, 390, 768 and 940 pixel viewports in a local Markdown rendering. The QR code decoded to the 0.1.1 release page at four sizes. Screenshots show only generated examples. |

The layouts are deliberately narrow. Physical phone pickers, other statement revisions and notification delivery remain open checks. See [known limitations](KNOWN_LIMITATIONS.md), [issue #1](https://github.com/shresthashim/kharcha/issues/1) and the [Android checks](https://github.com/shresthashim/kharcha/actions/workflows/android.yml).

## Project history

The original 15 pull requests reached `main` in dependency order, ending at [e89386f](https://github.com/shresthashim/kharcha/commit/e89386fd3d24b88dc4dc8db5cace155f562a897c). Each merge preserved the reviewed branch's file tree and commit history. The original README commit is [d50d4bc](https://github.com/shresthashim/kharcha/commit/d50d4bce3a6f2d875e6f2e455c4d1b32b5a36aa8).

## Implementation record

| Merged work | Pull requests |
| --- | --- |
| Android project, CI and notification filtering | [#2](https://github.com/shresthashim/kharcha/pull/2) · [#3](https://github.com/shresthashim/kharcha/pull/3) |
| Encrypted storage, transfer matching and analytics | [#4](https://github.com/shresthashim/kharcha/pull/4) · [#5](https://github.com/shresthashim/kharcha/pull/5) · [#6](https://github.com/shresthashim/kharcha/pull/6) |
| Dashboard, manual and selected transactions, monthly limits | [#7](https://github.com/shresthashim/kharcha/pull/7) · [#8](https://github.com/shresthashim/kharcha/pull/8) · [#9](https://github.com/shresthashim/kharcha/pull/9) |
| App lock, both themes and original app identity | [#10](https://github.com/shresthashim/kharcha/pull/10) · [#11](https://github.com/shresthashim/kharcha/pull/11) |
| CSV reconciliation, local storage picker and PDF reports | [#12](https://github.com/shresthashim/kharcha/pull/12) · [#13](https://github.com/shresthashim/kharcha/pull/13) |
| Detection confidence, payment controls and evaluation guide | [#14](https://github.com/shresthashim/kharcha/pull/14) · [#15](https://github.com/shresthashim/kharcha/pull/15) · [#16](https://github.com/shresthashim/kharcha/pull/16) |

## Android 0.1.0 prerelease

[PR #17](https://github.com/shresthashim/kharcha/pull/17) added the mobile package in [ac290ae](https://github.com/shresthashim/kharcha/commit/ac290ae05cdef8f11942c37694398b1673d6b632). The release build uses `np.kharcha.app`, version code 2. The original debug ID `np.kharcha` retains its own private data. R8 and resource shrinking reduce the size of the universal APK. The private signing identity stays outside the repository.

| Verification | Result |
| --- | --- |
| Local builds | Debug, instrumentation and optimized release builds passed. Both variants passed the manifest audit. |
| Unit tests | 38 passed with no skips. |
| Android 9 emulator | 46 passed, plus 19 repeated checks at 320 dp and 4 entry flows with the on-screen keyboard visible. |
| Android 15 emulator | [Main](https://github.com/shresthashim/kharcha/actions/runs/52132109957) and the [packaging PR](https://github.com/shresthashim/kharcha/actions/runs/52133627432) each passed 46 tests without skips. See [current CI results](https://github.com/shresthashim/kharcha/actions/workflows/android.yml?query=branch%3Amain) for later revisions. |
| Local lint | Zero errors. Debug has 17 version warnings. Release has one target SDK warning. |
| Signed APK | Signature, ZIP alignment, 64-bit native load alignment, launcher vectors, font, licenses and both provider logos verified. The decoded logos match the original pixels. |
| Offline installation | Installed beside the original evaluation build on Android 9, opened the manual editor, relaunched and reinstalled over the signed copy. The installed APK matched the local file. |
| Listener lifecycle | Verified Android 9 service binding, reconnection after reboot and removal after revocation without either provider installed. |

The [README](README.md) was rendered with GitHub Markdown and checked at widths of 320, 390, 768 and 940 pixels. The QR code decoded to the prerelease page at each width. The [release notes](CHANGELOG.md) and [design credits](DESIGN_SYSTEM.md) consolidate the earlier standalone guides.

All examples are synthetic. The 0.1.0 importer accepts CSV only. See [known limitations](KNOWN_LIMITATIONS.md) and [verification instructions](TESTING.md).

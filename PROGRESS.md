# Project status

The first 15 pull requests are on `main`. The original stack concluded at [e89386f](https://github.com/shresthashim/kharcha/commit/e89386fd3d24b88dc4dc8db5cace155f562a897c). Each merge preserved the reviewed branch's file tree and commit history. The original README commit is [d50d4bc](https://github.com/shresthashim/kharcha/commit/d50d4bce3a6f2d875e6f2e455c4d1b32b5a36aa8).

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

The release build uses `np.kharcha.app`, version code 2. The original debug ID `np.kharcha` retains its own private data. R8 and resource shrinking reduce the size of the universal APK. The private signing identity stays outside the repository.

| Verification | Result |
| --- | --- |
| Local builds | Debug, instrumentation and optimized release builds passed. Both variants passed the manifest audit. |
| Unit tests | 38 passed with no skips. |
| Android 9 emulator | 46 passed, plus 19 repeated checks at 320 dp and 4 entry flows with the on-screen keyboard visible. |
| Android 15 emulator | [The first full main run](https://github.com/shresthashim/kharcha/actions/runs/52132109957) passed 46 tests. See [current CI results](https://github.com/shresthashim/kharcha/actions/workflows/android.yml?query=branch%3Amain) for later revisions. |
| Local lint | Zero errors. Debug has 17 version warnings. Release has one target SDK warning. |
| Signed APK | Signature, ZIP alignment, 64-bit native load alignment, launcher vectors, font, licenses and both provider logos verified. The decoded logos match the original pixels. |
| Offline installation | Installed beside the original evaluation build on Android 9, opened the manual editor, relaunched and reinstalled over the signed copy. The installed APK matched the local file. |
| Listener lifecycle | Verified Android 9 service binding, reconnection after reboot and removal after revocation without either provider installed. |

All examples are synthetic. [Physical device coverage](https://github.com/shresthashim/kharcha/issues/1), biometric hardware, manufacturer file pickers and proprietary spreadsheets remain unverified. See [known limitations](KNOWN_LIMITATIONS.md) and [verification instructions](TESTING.md).

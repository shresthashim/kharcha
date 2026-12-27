# Roadmap

The [0.1.0 prerelease](CHANGELOG.md) brings together manual tracking, optional notification capture, reports and on-device storage. See [Progress](PROGRESS.md) for completed work.

## Before a stable release

1. **Check real delivery** in [issue #1](https://github.com/shresthashim/kharcha/issues/1). Record Android and provider versions, grouping, update timing, redaction, background restrictions, reboot recovery and access revocation. Report only synthetic reproductions.
2. **Check device behavior** on representative phones. Exercise biometric enrollment and fallback, app locking, local file selection, interrupted exports, reset and a signed upgrade. Verify that an existing ledger survives an update.
3. **Check compatibility** with current Android targets and dependency versions. Measure large-ledger search and report generation on lower-memory devices before changing query or pagination behavior.
4. **Review the release** with the owner. Recheck permissions, the public signing fingerprint, asset rights and the exact APK using the [verification guide](TESTING.md).

## Later improvements

- Complete string resource extraction. Review Nepali translations with native speakers before enabling the locale.
- Add spreadsheet mappings only when verified provider formats and safe synthetic fixtures are available. Check amounts, directions, dates, fees and duplicate handling before accepting a new format.

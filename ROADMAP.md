# Roadmap

The [0.1.2 prerelease](CHANGELOG.md) adds optional NIC ASIA text alert previews and improves eSewa app detection. It keeps the manual ledger, provider statement imports and local reports. See [Progress](PROGRESS.md) for completed work.

## Before a stable release

1. **Check real delivery** in [issue #1](https://github.com/shresthashim/kharcha/issues/1). Verify eSewa directly, MoBank directly and NIC ASIA through the default messaging app separately. Record Android and app versions, grouping, update timing, redaction, background restrictions, reboot recovery and access revocation. Report only synthetic reproductions.
2. **Check device behavior** on representative phones. Exercise biometric enrollment and fallback, app locking, local file selection, interrupted exports, reset and a signed upgrade. Verify that an existing ledger survives an update.
3. **Check compatibility** with current Android targets and dependency versions. Measure large-ledger search and report generation on lower-memory devices before changing query or pagination behavior.
4. **Review the release** with the owner. Recheck permissions, the public signing fingerprint, asset rights and the exact APK using the [verification guide](TESTING.md).

## Later improvements

- Complete string resource extraction. Review Nepali translations with native speakers before enabling the locale.
- Test [statement imports](STATEMENTS.md) across additional export versions and multi-page layouts. Reproduce each variation with synthetic fixtures and check balances, fees, dates and duplicates before widening support.

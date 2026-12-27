# Progress

The repository started empty. README commit d50d4bc is on main. Android SDK 36 and a Java 21 runtime were available. A matching JDK was unpacked outside the repository. No physical device or local emulator image was present. Hardware checks are tracked in issue #1.

Verified Gradle 8.13 distribution SHA-256 and wrapper launch on JDK 21. Foundation PR #2 passed its Android build and lint on GitHub Actions (run 52069978442). No test sources yet. The duplicate push job was cancelled by the PR run, so the two event types now have separate concurrency groups.

## Detection prototype

Both foundation checks passed after the workflow fix. Confirmed official Play package identifiers, built a debug APK and verified its signature and merged permissions. Nine synthetic parser tests passed. Instrumentation compiled and lint completed without errors. Two tracking UI tests await emulator execution. No real provider notifications were available.

## Encrypted ledger

Exported Room schema v1. Local debug packaging, manifest inspection, instrumentation compilation, lint and 12 unit tests passed. Runtime encryption, callback persistence and concurrent delivery tests are queued for the Android emulator. A reference-free near collision enters review without changing confirmed totals.

## Transfer reconciliation

Exported schema v2 and added a v1 migration test. Local debug build, lint, manifest audit, instrumentation compilation and 17 unit tests passed. The synthetic NPR 5,000 top-up plus NPR 1,200 payment reports only NPR 1,200 spent. The first two emulator tracking tests passed, but the screenshot export step failed. A corrected collection path is being verified.

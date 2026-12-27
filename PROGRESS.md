# Progress

The repository started empty. README commit d50d4bc is on main. Android SDK 36 and a Java 21 runtime were available. A matching JDK was unpacked outside the repository. No physical device or local emulator image was present. Hardware checks are tracked in issue #1.

Verified Gradle 8.13 distribution SHA-256 and wrapper launch on JDK 21. Foundation PR #2 passed its Android build and lint on GitHub Actions (run 52069978442). No test sources yet. The duplicate push job was cancelled by the PR run, so the two event types now have separate concurrency groups.

## Detection prototype

Both foundation checks passed after the workflow fix. Confirmed official Play package identifiers, built a debug APK and verified its signature and merged permissions. Nine synthetic parser tests passed. Instrumentation compiled and lint completed without errors. Two tracking UI tests await emulator execution. No real provider notifications were available.

## Encrypted ledger

Exported Room schema v1. Local debug packaging, manifest inspection, instrumentation compilation, lint and 12 unit tests passed. Runtime encryption, callback persistence and concurrent delivery tests are queued for the Android emulator. A reference-free near collision enters review without changing confirmed totals.

## Transfer reconciliation

Exported schema v2 and added a v1 migration test. Local debug build, lint, manifest audit, instrumentation compilation and 17 unit tests passed. The synthetic NPR 5,000 top-up plus NPR 1,200 payment reports only NPR 1,200 spent. The first two emulator tracking tests passed, but the screenshot export step failed. A corrected collection path is being verified.

## Local reporting

Detection PR #3 passed both Android 15 UI tests. Ledger PR #4 passed seven instrumentation tests, including SQLCipher reopening, missing keys, concurrent writes, duplicate treatment and replay after edits. Verified packaged permissions and inspected the narrow light and enlarged dark tracking screenshots. The next pass will shorten the Android labels and bring the synthetic host in line with activity insets.

Local reporting uses schema v3 for monthly limits. All 23 JVM tests passed. Reporting covers confirmed activity in Kathmandu time, remembers explicit merchant corrections, and keeps cash and refunds separate. Device coverage still requires #1.

## Dashboard and navigation

The four tabs, setup, searchable timeline, details, tracking and current-month report compile. The local debug APK, instrumentation compilation, lint, 23 JVM tests, signature and manifest checks passed. A screen-only synthetic host supplies fixture screenshots. First launch and restart use the actual activity on a disposable emulator. CI results and follow-up visual review are pending.

## Manual and selected transactions

PRs #5, #6 and #7 passed both checks, including 9, 11 and 15 Android tests respectively. The migration test now uses serialization core 1.8.1. Reviewed first launch, dashboard, history, details, analytics, tracking, dark mode and enlarged-text screenshots.

Local debug build, lint, APK signature and permission audit, 27 JVM tests and Android test compilation passed for manual input, filters, correction and single or batch selection. Added Android coverage for the v4 migration, deliberate duplicate amounts, stale selections, linked transfers and Compose-to-Room edits and deletions. Emulator validation is pending.

## Periods and limits

Analytics now supports today, this week, this month, last month, this year and custom inclusive ranges. Overall and category limits repeat monthly. Warnings appear in the app so budgeting needs no extra permissions. The debug build, lint, 27 unit tests, signature, manifest audit and instrumentation compilation passed. CI will exercise date selection and limit changes after edits and deletions.

## Manual navigation, limits and privacy controls

The first Android 15 entry run timed out despite a successful insert. Reproduced the error on a temporary Android 9 emulator. Moved UI completion onto the main thread and separated navigation from write errors. All 22 Android 9 tests passed, with all three entry flows repeated at 320 dp and 412 dp. The updated #8 checks passed on GitHub. The limit and period changes then passed all 24 Android 9 tests. Reviewed synthetic entry, selection, analytics and limit images.

The lock and reset branch passed 31 unit tests, 27 Android 9 tests, lint, a debug build, signature and merged manifest checks. Reviewed synthetic privacy and locked screens. Tested authenticated-session expiration, fail-closed UI, recreation and confirmation with a test reset callback. A real biometric sensor and actual provider behavior still need hardware checks.

## Interface and identity

PRs #8, #9 and #10 passed their GitHub Actions jobs with 22, 24 and 27 Android 15 tests. Replaced the flat text-only views with an emerald month summary, accessible cumulative trend, light and dark palettes, local Manrope typography, Lucide icons, category rows and responsive entry controls. First launch and empty states use original day and night Himalayan artwork.

The revised flow passed all 27 Android 9 tests before branding and all eight core navigation and editing checks at 320 and 412 dp. After adding the Kharcha wallet SVG, launcher variants and the two official Android app icons, 28 Android 9 tests passed. Inspected both home and welcome themes, entry, history, selection, settings, filter, detail, privacy and tracking screens. All images used synthetic data. The provider marks only identify the payment source.

After grouping the reports and monthly limits, all 30 Android 9 tests and 31 unit tests passed. Checked the launcher through Android's package manager, verified small-text contrast for the specified color pairs in both themes and reviewed the visual fixtures. Android lint had 0 errors with 17 version notices. Signature and packaged permission checks passed.

Repeated 11 navigation, editing and visual checks at 320 dp with the final artwork. All passed.

## Local statement reconciliation

Added the neutral CSV format in STATEMENTS.md. Previews compare current records and earlier rows in the file. The transaction rechecks the full preview on confirmation and rejects conflicting reference and record IDs. Export markers prevent undoing edits or deletions when a CSV is reimported. Cash imports stay outside provider detection health and transfer pairing.

All 36 JVM tests and 35 Android 9 tests passed with synthetic records. Built both debug APKs, passed lint, verified the signature and checked the packaged manifest. The picker and reporting interface follow in a separate branch. Excel and provider-specific statement layouts remain unverified.

## Android files and PDF reports

CI passed the PR #11 design checks on Android 15 with 30 tests and PR #12 statement checks with 35. Verified the provider artwork and dark dashboard in the CI fixtures.

Added Import and export under Settings. The local picker defers work until the authenticated ledger is visible. Reviewed the synthetic statement preview and dark export page at 320 and 412 dp. Rendered and extracted a sample A4 report with all 13 categories. The first version of the bundled variable type was too light in Android 9 PDF output. Kept the app and source marks with a platform print face.

The document branch passed 36 JVM tests, 39 Android 9 tests and 15 repeated Android checks at 320 dp. The signed debug build, manifest audit and lint passed with 17 version warnings. Tests simulate a picker result, controlled file streams and lock transition. Real manufacturer file pickers remain unverified.

## Notification confidence and replay

Tightened screening for mixed currencies, incomplete prices, verification labels, promotions, future transactions and balance-only content. Verified a merchant ending in Coffee does not trigger a fee. Added a single review candidate for a disputed amount and held its associated fee for review. Missing structured fields can be filled on expanded notifications without overriding a correction.

Using a dedicated Android 9 emulator with no payment apps, observed the service bind after access was granted, rebind on reboot and stop after revocation. This validates Android service state on that emulator only. No provider messages were used. All 38 JVM tests and 42 Android 9 tests passed, including the conflict and deletion replay cases. The build, lint, signature and packaged manifest checks passed. Physical delivery and wording remain open in issue #1.

## Source, calendar and appearance controls

PR #13 passed 39 Android 15 tests and PR #14 passed 42. Switched the manual editor to direct Cash, eSewa and NIC ASIA choices. Settings shows all three themes. The entry and bulk editor actions stay reachable with a soft keyboard, and the calendar follows the app palette. Guarded a closing editor against a second save and moved primary labels into Android resources.

Passed 38 JVM tests and 46 Android 9 tests, including retry, rapid taps, a leap date, 160% type, a short editing viewport and a source correction among equal-value entries. All 19 repeated interface checks passed at 320 dp. Inspected the light bank income and dark eSewa expense forms and theme controls at both widths. Verified that both PNGs in the APK match the downloaded artwork byte for byte. The build, APK signature, 16 KiB ZIP alignment and manifest checks passed. Lint reported 0 errors, one target SDK notice and 16 build or dependency version notices.

Reran the four database-backed entry flows with the software keyboard enabled. All four passed. A scoped check of the disposable app's log buffer found no selected synthetic fixture labels or fatal exceptions. No logs were retained or published.

## Evaluation package

The reviewed application commit is 5c414fd in [PR #15](https://github.com/shresthashim/kharcha/pull/15). Updated the installation guide, screenshots, architecture, release checklist, roadmap, privacy limits and contribution instructions. Kept the baseline on main for the owner's review. Each feature branch builds on the previous branch.

Installed the signed debug deliverable on a clean disposable API 28 emulator with no active default network. Android launched the activity, relaunched it after a force-stop and passed the offline first-run and lock test. The local debug APK targets API 36 with minimum API 28 and includes arm64-v8a, armeabi-v7a, x86 and x86_64. Signature, manifest, ZIP alignment, packaged icons and license assets were checked. A trial source archive matched 168 tracked files. Validated 44 local Markdown references and parsed all 56 XML and SVG resources.

The remaining hardware validation, proprietary spreadsheet formats and owner release decisions are listed in [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) and [RELEASE_NOTES.md](RELEASE_NOTES.md). No real provider behavior was validated and no production build was published.

The release build and release lint passed locally for inspection. Both packaged manifests passed the same permission audit. ZIP alignment and the 64-bit native load segments were checked for 16 KiB compatibility. Release lint has one target SDK warning. Debug lint has that warning and 16 version notices. The unsigned output is excluded from the user deliverables.

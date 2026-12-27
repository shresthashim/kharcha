# Roadmap

## Available for evaluation

| Milestone | Pull requests | Status |
| --- | --- | --- |
| Project setup and source filtering | [#2](https://github.com/shresthashim/kharcha/pull/2), [#3](https://github.com/shresthashim/kharcha/pull/3) | Android build, permission audit, provider allowlist and listener |
| Encrypted ledger and accounting | [#4](https://github.com/shresthashim/kharcha/pull/4), [#5](https://github.com/shresthashim/kharcha/pull/5), [#6](https://github.com/shresthashim/kharcha/pull/6) | Room migrations, replay protection, transfer matching and exact NPR totals |
| Daily use | [#7](https://github.com/shresthashim/kharcha/pull/7), [#8](https://github.com/shresthashim/kharcha/pull/8), [#9](https://github.com/shresthashim/kharcha/pull/9) | Navigation, manual and bulk changes, search, reports and limits |
| Privacy and design | [#10](https://github.com/shresthashim/kharcha/pull/10), [#11](https://github.com/shresthashim/kharcha/pull/11) | Optional app lock, reset, themes, source artwork and launcher |
| Statements and reports | [#12](https://github.com/shresthashim/kharcha/pull/12), [#13](https://github.com/shresthashim/kharcha/pull/13) | Local CSV reconciliation and PDF output |
| Verification and interaction improvements | [#14](https://github.com/shresthashim/kharcha/pull/14), [#15](https://github.com/shresthashim/kharcha/pull/15) | Disputed amounts, conservative detection, keyboard access and direct source and theme controls |

These branches build on one another. Review changes from the foundation upward. The project owner decides which branches to merge and when to release.

## Before release

1. Complete [physical-device verification](https://github.com/shresthashim/kharcha/issues/1) without exposing provider or personal data. Record supported Android and provider versions. Add synthetic regression cases where wording or behavior is different.
2. Confirm screen-lock enrollment changes, file selection, reset, signing, upgrade and uninstall behavior with throwaway data. Evaluate performance on low-memory devices with large ledgers.
3. Review dependency and target SDK notices, accessibility, provider artwork use and the final manifest. Run the verification suite against the proposed release commit.
4. Obtain owner approval before merging, distributing a signed production build or publishing release notes.

## Later work

- Complete resource extraction and validate a Nepali translation with native readers.
- Add spreadsheet mappings only after confirming provider formats and verifying amounts, directions and dates using safe synthetic equivalents.
- Consider query and paging changes if large-ledger measurements show a need. Keep accurate totals, stale-selection protection and the existing offline boundary.

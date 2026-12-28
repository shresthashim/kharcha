# Contributing to Kharcha

Start from the current `main`. Check [project status](PROGRESS.md), [known limitations](KNOWN_LIMITATIONS.md) and the [working agreement](AGENTS.md). Search open issues and pull requests for related changes.

## Prepare a change

1. Use a focused branch and describe the user-visible problem. Reproduce bugs with invented examples and add regression coverage.
2. Preserve the offline NPR ledger. Check the exact source package and Android profile before reading notification fields. Keep unrelated data out of logs, storage and fixtures.
   For the optional bank source, also check the selected default messaging package and exact sender before reading preview text. Follow the [notification checks](TESTING.md#notification-checks). Keep eSewa app-only.
3. For schema changes, commit the migration, exported Room schema and upgrade tests together. An unreadable database must remain intact.
4. Follow the [design guide](DESIGN_SYSTEM.md) for interface changes. Inspect both themes, large type, a narrow screen and the software keyboard.
5. Run the relevant [verification steps](TESTING.md), inspect the staged diff and check both packaged manifests. Review any new permissions or dependencies.

## Submit the pull request

Use a focused Conventional Commit. Summarize decisions, tests that actually ran, unresolved risks and relevant screenshots. Link the issue. Keep a PR in draft while its behavior is unverified. Make the difference between synthetic checks and real device evidence explicit.

Update the affected guides. The [changelog](CHANGELOG.md) records user-facing changes. [Decisions](DECISIONS.md) explains engineering trade-offs. The owner controls merging, signing and publication.

## Protect private information

Report security concerns privately to the maintainer. Follow the [privacy boundary](SECURITY.md). Keep real records, notifications, device logs, credentials, signing files and exported documents out of Git, issues and CI uploads.

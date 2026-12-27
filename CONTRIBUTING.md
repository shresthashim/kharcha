# Contributing to Kharcha

Read [AGENTS.md](AGENTS.md), [SECURITY.md](SECURITY.md), [PROGRESS.md](PROGRESS.md), [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) and [TESTING.md](TESTING.md) before making a change.

1. Check branch status, recent commits, open issues and the base of the related pull request. Use a focused branch. While the first series is stacked, base follow-ups on the branch containing the code being changed.
2. Keep all app behavior native, local and NPR-only. Preserve the exact eSewa and NIC ASIA MoBank source check before notification payload access. Avoid permissions that widen the privacy boundary.
3. Reproduce defects with synthetic data. Add a regression test. Update Room migrations, exported schemas and upgrade tests together. Never replace an unreadable database automatically.
4. Run the relevant [checks](TESTING.md). Review the staged diff, packaged manifest and generated APK contents. For UI changes, inspect both themes, large text and a narrow screen using synthetic fixtures.
5. Use a focused Conventional Commit and explain the reasoning in the pull request. Include verification results, security considerations, limitations and safe screenshots. Update progress, design notes and decisions where they changed.
6. Use a draft pull request for unverified behavior. Keep the distinction between synthetic tests and physical provider validation explicit. The owner controls merging, signing and release.

Report security concerns privately to the maintainer. Keep financial records, raw notifications, device logs, credentials, signing files and exported documents out of Git, issue reports and CI uploads.

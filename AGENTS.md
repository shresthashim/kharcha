# Working on Kharcha

Start with git status, recent commits, open issues and PRs, PROGRESS.md and KNOWN_LIMITATIONS.md. Work on a focused branch. Inspect the staged diff and run the relevant checks in TESTING.md before committing. Document results, decisions and remaining gaps. Open a draft PR for unverified changes. Preserve the owner's merge and release decisions.

Keep the app native, offline and NPR-only. Filter by exact source before touching payloads. Use synthetic examples in every test, screenshot and discussion. No raw messages, telemetry, banking credentials, SMS, accessibility automation or network permissions. Never equate synthetic tests with provider validation.

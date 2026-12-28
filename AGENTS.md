# Working on Kharcha

Start with `git status`, recent commits, open issues and pull requests. Read [Progress](PROGRESS.md) and [Known limitations](KNOWN_LIMITATIONS.md). Start a focused branch from the current `main`.

Before committing, inspect the staged diff and run the relevant checks in [Testing](TESTING.md). Record results, decisions and remaining gaps. Open a draft PR for unverified changes. Keep the owner's merge and release decisions separate. Keep private signing files out of Git, logs and CI.

Keep the app native, offline and NPR-only. Filter by exact source and Android profile before touching notification payloads. Use synthetic examples in every test, screenshot and discussion. No raw message storage, telemetry, banking credentials, SMS permissions, inbox access, accessibility automation or network permissions. Never equate synthetic tests with provider validation.

Keep eSewa app-only. The optional NIC ASIA text alert path replaces direct MoBank notifications only after consent. Require the approved default messaging package and exact `NICA_ALERT` sender before reading previews. See [notification privacy](SECURITY.md#notification-privacy).

# Decisions

- Android 9+ provides java.time, platform notification listener access checks and a consistent baseline for device security.
- Use JDK 21 with Java 17 bytecode, Gradle 8.13, AGP 8.13.2 and API 36. See [Android build compatibility](https://developer.android.com/build/releases/about-agp). Pin the distribution digest.
- No polling or scheduled maintenance yet. Android binds the listener and active recovery belongs in its connection callback. Adding WorkManager for idle polling would bring additional manifest permissions without restoring dismissed notifications.
- Keep feature branches stacked until the owner approves merges. Review and merge from the foundation upward.
- Model fixed sources and categories as Room enum columns. The allowlist and category options are part of the application and have no user-editable identity, so separate mutable lookup tables would duplicate those definitions. Renaming persisted enum constants requires migration.
- Give each provider event and reference a SHA-256 receipt scoped to its provider and cash-flow direction. Fees get a separate identity. A short reference-free collision stays visible for review. Database keys are independent of edited fields.
- Encrypt all finance tables together using SQLCipher. This preserves Room queries and foreign keys and protects metadata as well as amounts. The app keeps no plaintext fallback.
- Use Gregorian dates in Asia/Kathmandu, Sunday-start weeks and complete previous calendar months. Compare month-to-date against the explicitly labelled previous month. The daily average uses all elapsed calendar days in the interval. Display an unusual day only when it is at least three times the mean of six or more other positive-spending days.
- Monthly budgets are optional recurring caps. A refund reduces net spend in the category and month where the refund is recorded. The app reports a local warning when spending exceeds a cap. No notification-posting permission is needed.

## App lock

Use strong biometrics and, from Android 11, the device credential fallback supported with this authenticator combination. The opt-in lock protects the interface independently of ledger key management. Requiring user presence for every database write would prevent offline capture while the app is closed. Reject unusable lock preferences and withhold the ledger if settings cannot be read. Never serialize an unlocked session.

## Documents

Use a documented UTF-8 CSV. Require verified examples before adding provider-specific layouts. Revalidate at commit time to avoid stale imports. Restrict file selection to Android local document providers and warn before writing unencrypted output. Use one A4 page for an aggregate report without merchant data. See [STATEMENTS.md](STATEMENTS.md).

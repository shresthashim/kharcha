# Decisions

- Android 9+ provides java.time, platform notification listener access checks and a consistent baseline for device security.
- Use JDK 21 with Java 17 bytecode, Gradle 8.13, AGP 8.13.2 and API 36. See [Android build compatibility](https://developer.android.com/build/releases/about-agp). Pin the distribution digest.
- No polling or scheduled maintenance yet. Android binds the listener and active recovery belongs in its connection callback. Adding WorkManager for idle polling would bring additional manifest permissions without restoring dismissed notifications.
- Keep feature branches stacked until the owner approves merges. Review and merge from the foundation upward.

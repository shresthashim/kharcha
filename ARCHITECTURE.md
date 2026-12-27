# Architecture

One Android module keeps the listener and UI in the same process. Kotlin domain functions own financial decisions. The target flow is an exact package check, bounded provider parser, serialized write to encrypted Room and lifecycle-aware Compose views of the ledger. Store integer paisa and epoch milliseconds. Derive calendar boundaries in Asia/Kathmandu.

Android owns listener binding. Recovery can only inspect still-active notifications. Permission, connection and a successful parse are separate facts. Confirmed entries alone contribute to totals. Keep fees separate from principal and never infer ownership from equal amounts.

## Notification lifecycle

The [eSewa listing](https://play.google.com/store/apps/details?id=com.f1soft.esewa) identifies com.f1soft.esewa. The [NIC ASIA listing](https://play.google.com/store/apps/details?id=com.f1soft.nicasiamobilebanking) identifies com.f1soft.nicasiamobilebanking. These validate identifiers only. Package-name filtering cannot prove who signed an installed app.

Android binds the [listener](https://developer.android.com/reference/android/service/notification/NotificationListenerService). Both callbacks pass through Capture.receive, which rejects every other package before inspecting content and ignores other profiles. A process-level coroutine scope decouples parsing from the binder lifecycle. The connection callback retries still-active entries after service restart. On disconnection a rebind is requested only while access is granted.

Parse a bounded title and body, screen the short preview separately, normalize whitespace and Devanagari digits, then distinguish explicit balance and fee labels from the principal. Unsupported or unsafe inputs produce no record. Review is a proposed interpretation, never a confirmed amount. Use Android post time as the observation timestamp. Provider posting delays can shift reporting dates.

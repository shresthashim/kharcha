package np.kharcha

import android.app.Notification
import androidx.core.app.NotificationCompat

internal fun Notification.bankPreview(postedAt: Long): Detection? {
    if (flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
    val data = extras ?: return null
    if (data.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) ||
        data.containsKey(Notification.EXTRA_TEXT_LINES) ||
        !BankAlert.sender(data.getCharSequence(Notification.EXTRA_TITLE))
    ) return null
    // Only after the exact title check, verify any per-message senders. Never walk back
    // through a conversation looking for a transaction if the latest message isn't one.
    val latest = if (data.containsKey(Notification.EXTRA_MESSAGES)) {
        @Suppress("DEPRECATION")
        val count = data.getParcelableArray(Notification.EXTRA_MESSAGES)?.size ?: return null
        if (count !in 1..25) return null
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(this) ?: return null
        if (style.isGroupConversation || style.messages.size != count ||
            style.messages.any { !BankAlert.sender(it.person?.name) }
        ) return null
        style.messages.last().text ?: return null
    } else null
    val short = data.getCharSequence(Notification.EXTRA_TEXT) ?: ""
    val big = data.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ""
    if (short.length > 1000 || big.length > 4096 || (latest?.length ?: 0) > 1000) return null
    return BankAlert.fromPreviews(short.toString(), big.toString(), latest?.toString(), postedAt)
}

internal fun Notification.providerPreview(source: Source, postedAt: Long): Detection? {
    if (flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
    val data = extras ?: return null
    val title = data.getCharSequence(Notification.EXTRA_TITLE) ?: ""
    val short = data.getCharSequence(Notification.EXTRA_TEXT) ?: ""
    val big = data.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ""
    if (title.length + short.length + big.length > 2000) return null
    return providerPreview(source, postedAt, title.toString(), short.toString(), big.toString())
}

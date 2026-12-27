package np.kharcha

enum class LockDelay(val label: String, val millis: Long) {
    OFF("Off", -1),
    IMMEDIATE("As soon as I leave", 0),
    MINUTE("After 1 minute", 60_000),
    FIVE_MINUTES("After 5 minutes", 300_000);

    companion object {
        fun fromStored(name: String?): LockDelay = when (name) {
            null -> OFF
            else -> entries.firstOrNull { it.name == name } ?: IMMEDIATE
        }
    }
}

// Activity-scoped memory only. Never restore an authenticated session from saved state.
data class Session(private val authenticated: Boolean = false, private val leftAt: Long? = null) {
    fun canShow(delay: LockDelay) = delay == LockDelay.OFF || authenticated

    fun leave(delay: LockDelay, elapsed: Long) = when {
        !authenticated || delay == LockDelay.IMMEDIATE -> Session()
        else -> copy(leftAt = leftAt ?: elapsed)
    }

    fun resume(delay: LockDelay, elapsed: Long): Session {
        val start = leftAt ?: return this
        val expired = elapsed < start || elapsed - start >= delay.millis
        return if (expired) Session() else copy(leftAt = null)
    }

    companion object {
        fun verified() = Session(authenticated = true)
    }
}

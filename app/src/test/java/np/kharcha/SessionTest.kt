package np.kharcha

import org.junit.Assert.*
import org.junit.Test

class SessionTest {
    @Test fun coldOrUnknownSettingsFailClosed() {
        assertTrue(Session().canShow(LockDelay.fromStored(null)))
        assertFalse(Session().canShow(LockDelay.fromStored("new-version")))
        assertFalse(Session().canShow(LockDelay.MINUTE))
        assertFalse(Session().canShow(LockDelay.IMMEDIATE))
    }

    @Test fun immediateAndManualLockCannotBeUndoneByForegrounding() {
        val locked = Session.verified().leave(LockDelay.IMMEDIATE, 3)
        assertFalse(locked.resume(LockDelay.MINUTE, 4).canShow(LockDelay.MINUTE))
        assertFalse(Session().resume(LockDelay.MINUTE, 0).canShow(LockDelay.MINUTE))
    }

    @Test fun timedLockExpiresAtTheBoundaryAndOnClockReset() {
        val delay = LockDelay.MINUTE
        val active = Session.verified()
        val left = active.leave(delay, 10)
        assertTrue(left.resume(delay, 60_009).canShow(delay))
        assertFalse(left.resume(delay, 60_010).canShow(delay))
        assertFalse(left.leave(delay, 59_999).resume(delay, 60_010).canShow(delay))
        assertFalse(left.resume(delay, 0).canShow(delay))
        assertTrue(active.resume(delay, 9_000_000).canShow(delay))
    }
}

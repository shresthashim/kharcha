package np.kharcha

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ManualTest {
    private val day = LocalDate.of(2026, 6, 22)
    private val original = Entry(
        id = 7, source = Source.CASH, time = day.atTime(22, 12).atZone(kathmandu).toInstant().toEpochMilli(),
        value = 5007, kind = Kind.PAYMENT, state = State.CONFIRMED, manual = true, merchant = "Example"
    )

    @Test fun cashCannotTriggerNotificationParsing() {
        assertEquals(listOf(Source.WALLET, Source.BANK), Source.providers)
        assertNull(readApproved("", 1) { error("Unexpected access") })
        assertNull(Parser.parse(Source.CASH, 1, "Paid NPR 200"))
        assertThrows(IllegalArgumentException::class.java) { original.copy(manual = false) }
    }

    @Test fun batchPreservesFieldsUnlessExplicitlyReplaced() {
        val edit = Changes(category = Category.FOOD, note = "Lunch")
        assertEquals(original.copy(category = Category.FOOD, note = "Lunch"), edit.applyTo(original))
        assertEquals(original, Changes().applyTo(original))
        assertEquals("", Changes(merchant = "").applyTo(original).merchant)
    }

    @Test fun batchDatePreservesLocalTimeAndIdentity() {
        val changed = Changes(day = day.minusDays(2), amount = 7000).applyTo(original)
        assertEquals(original.time - 2 * 86400000L, changed.time)
        assertEquals(7000L, changed.value)
        assertEquals(original.id, changed.id)
        assertTrue(changed.manual)
    }

    @Test fun localMidnightBeforeTheEpochCanBeRejectedBeforeConstructingEntries() {
        val midnight = original.copy(time = day.atStartOfDay(kathmandu).toInstant().toEpochMilli())
        assertTrue(Changes(day = LocalDate.of(1970, 1, 1)).timeFor(midnight) < 1L)
    }

    @Test fun amountSourceAndStatusChangeTheRightTotals() {
        val change = Changes(amount = 1234, source = Source.WALLET, state = State.EXCLUDED)
        val edited = change.applyTo(original)
        assertEquals(Totals(), listOf(edited).totals())
        assertEquals(Source.WALLET, edited.source)
        assertEquals(1234L, edited.value)
        assertNull(parseDay("2026-02-29"))
    }
}

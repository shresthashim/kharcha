package np.kharcha

import org.junit.Assert.*
import org.junit.Test

class IdentityTest {
    private val row = Detection(Source.WALLET, 5, 6000, Kind.PAYMENT, State.CONFIRMED, "Test Tea", "DEMO-A")
    private val past = Entry(1, Source.WALLET, 4, 6000, Kind.PAYMENT, State.CONFIRMED, "Test Tea", "DEMO-B")

    @Test fun exactReplayHasStableKeys() {
        assertEquals(row.receipts("live"), row.receipts("live"))
        assertEquals(row.receipts("live").last(), row.copy(reference = "demo-a").receipts("statement").last())
        assertNotEquals(digest("a", "bc"), digest("ab", "c"))
    }

    @Test fun identitiesAreScopedByProviderAndLeg() {
        val keys = row.receipts("same")
        for (other in listOf(row.copy(source = Source.BANK), row.copy(kind = Kind.FEE), row.copy(kind = Kind.REFUND))) {
            assertTrue(keys.intersect(other.receipts("same").toSet()).isEmpty())
        }
    }

    @Test fun separateReferencesAndMerchantsStaySeparate() {
        assertFalse(row.mayRepeat(past))
        assertFalse(row.copy(reference = "", merchant = "Test Coffee").mayRepeat(past))
        assertFalse(row.copy(reference = "", kind = Kind.INCOME).mayRepeat(past))
        assertTrue(row.copy(reference = "").mayRepeat(past))
    }
}

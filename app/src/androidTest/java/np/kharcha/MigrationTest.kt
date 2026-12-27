package np.kharcha

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), LedgerDb::class.java)

    @Test fun v1LedgerRetainsRecordsAndReceipts() {
        val name = "migration-test"
        helper.createDatabase(name, 1).apply {
            execSQL("""
                INSERT INTO entries VALUES
                (1, 'BANK', 100, 8000, 'PAYMENT', 'CONFIRMED', 'Example', '', NULL, 'UNKNOWN', '', NULL, 0, 0)
            """)
            execSQL("INSERT INTO receipts VALUES ('demo', 1)")
            close()
        }
        helper.runMigrationsAndValidate(name, 2, true, transfersMigration).apply {
            query("SELECT value FROM entries JOIN receipts ON entries.id = receipts.entryId").use {
                assertTrue(it.moveToFirst())
                assertEquals(8000L, it.getLong(0))
            }
            query("SELECT COUNT(*) FROM transfers").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
            close()
        }
    }

    @Test fun v2UpgradeStartsWithNoSpendingLimits() {
        val name = "limits-upgrade"
        helper.createDatabase(name, 2).close()
        helper.runMigrationsAndValidate(name, 3, true, budgetsMigration).apply {
            query("SELECT COUNT(*) FROM budgets").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
            close()
        }
    }

    @Test fun existingRecordsKeepOriginAndObservedBalanceTime() {
        val name = "manual-upgrade"
        helper.createDatabase(name, 3).apply {
            execSQL("""
                INSERT INTO entries VALUES
                (1, 'BANK', 100, 8000, 'PAYMENT', 'CONFIRMED', 'Example', '', 500, 'UNKNOWN', '', NULL, 0, 0)
            """)
            close()
        }
        helper.runMigrationsAndValidate(name, 4, true, manualMigration).apply {
            query("SELECT manual, balanceTime, value FROM entries").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
                assertEquals(100L, it.getLong(1))
                assertEquals(8000L, it.getLong(2))
            }
            close()
        }
    }
}

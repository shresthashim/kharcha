package np.kharcha

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class Category(val label: String) {
    FOOD("Food and dining"), GROCERIES("Groceries"), TRANSPORT("Transportation"),
    SHOPPING("Shopping"), HEALTH("Health"), EDUCATION("Education"),
    ENTERTAINMENT("Entertainment"), INTERNET("Internet and communication"),
    TRAVEL("Travel"), FAMILY("Family and personal"), CHARGES("Financial charges"),
    OTHER("Other"), UNKNOWN("Uncategorized")
}

@Entity(tableName = "imports")
data class Batch(@PrimaryKey(autoGenerate = true) val id: Long = 0, val importedAt: Long)

@Entity(
    tableName = "entries",
    indices = [
        Index("time"), Index("source", "value", "time"), Index("state", "time"),
        Index("category", "time"), Index("batchId")
    ],
    foreignKeys = [
        ForeignKey(Batch::class, ["id"], ["batchId"], onDelete = ForeignKey.RESTRICT)
    ]
)
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: Source,
    val time: Long,
    val value: Long,
    val kind: Kind,
    val state: State,
    val merchant: String = "",
    val reference: String = "",
    val balance: Long? = null,
    val category: Category = Category.UNKNOWN,
    val note: String = "",
    val batchId: Long? = null,
    val possibleDuplicate: Boolean = false,
    val corrected: Boolean = false,
    @ColumnInfo(defaultValue = "0") val manual: Boolean = false,
    val balanceTime: Long? = null
) {
    init {
        require(value in 1L..9_999_999_999_999L && time > 0)
        require(balance == null || balance >= 0)
        require(source != Source.CASH || manual || batchId != null)
        require(!manual || (batchId == null && reference.isEmpty() && balance == null && balanceTime == null))
        require(merchant.length <= 100 && reference.length <= 64 && note.length <= 500)
    }
}

// A deleted record leaves only an opaque replay marker until the app is erased.
@Entity(
    tableName = "receipts",
    indices = [Index("entryId")],
    foreignKeys = [
        ForeignKey(Entry::class, ["id"], ["entryId"], onDelete = ForeignKey.SET_NULL)
    ]
)
data class Receipt(@PrimaryKey val digest: String, val entryId: Long?)

@Entity(tableName = "detections")
data class Stamp(@PrimaryKey val source: Source, val time: Long)

@Entity(tableName = "rules")
data class MerchantRule(@PrimaryKey val merchant: String, val category: Category)

@Dao
interface LedgerDao {
    @Query("SELECT * FROM entries ORDER BY time DESC, id DESC")
    fun observe(): Flow<List<Entry>>

    @Query("SELECT * FROM budgets ORDER BY scope")
    fun limits(): Flow<List<Budget>>

    @Upsert suspend fun limit(row: Budget)
    @Delete suspend fun forget(row: Budget)

    @Query("SELECT * FROM detections")
    fun lastSeen(): Flow<List<Stamp>>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun entry(id: Long): Entry?

    @Query("SELECT * FROM entries WHERE id IN (:ids)")
    suspend fun selected(ids: List<Long>): List<Entry>

    @Query("SELECT * FROM receipts WHERE digest IN (:keys)")
    suspend fun receipts(keys: List<String>): List<Receipt>

    @Query("""
        SELECT * FROM entries WHERE source = :source AND value = :value
        AND time BETWEEN :start AND :end ORDER BY time
    """)
    suspend fun near(source: Source, value: Long, start: Long, end: Long): List<Entry>

    @Query("SELECT category FROM rules WHERE merchant = :merchant")
    suspend fun rule(merchant: String): Category?

    @Query("SELECT time FROM detections WHERE source = :source")
    suspend fun detected(source: Source): Long?

    @Query("SELECT * FROM transfers WHERE outgoing = :id OR incoming = :id")
    suspend fun link(id: Long): Transfer?

    @Insert suspend fun pair(link: Transfer)
    @Delete suspend fun unpair(link: Transfer)
    @Insert suspend fun insert(row: Entry): Long
    @Insert suspend fun insert(batch: Batch): Long
    @Insert suspend fun remember(keys: List<Receipt>)
    @Upsert suspend fun learn(rule: MerchantRule)
    @Upsert suspend fun stamp(stamp: Stamp)
    @Update suspend fun update(row: Entry)
    @Delete suspend fun remove(row: Entry)
}

@Database(
    entities = [Entry::class, Receipt::class, Batch::class, Stamp::class, MerchantRule::class, Transfer::class, Budget::class],
    version = 4,
    exportSchema = true
)
abstract class LedgerDb : RoomDatabase() {
    abstract fun dao(): LedgerDao
}

val transfersMigration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE transfers (
                outgoing INTEGER NOT NULL PRIMARY KEY,
                incoming INTEGER NOT NULL,
                debitKind TEXT NOT NULL,
                creditKind TEXT NOT NULL,
                FOREIGN KEY(outgoing) REFERENCES entries(id) ON DELETE CASCADE,
                FOREIGN KEY(incoming) REFERENCES entries(id) ON DELETE CASCADE
            )"""
        )
        db.execSQL("CREATE UNIQUE INDEX index_transfers_incoming ON transfers(incoming)")
    }
}

val budgetsMigration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE budgets (scope TEXT NOT NULL PRIMARY KEY, `limit` INTEGER NOT NULL)")
    }
}

val manualMigration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE entries ADD COLUMN manual INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE entries ADD COLUMN balanceTime INTEGER")
        db.execSQL("UPDATE entries SET balanceTime = time WHERE balance IS NOT NULL")
    }
}

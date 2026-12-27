package np.kharcha

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.security.KeyStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class VaultTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "test-vault.db"
    private val envelope get() = File(context.noBackupFilesDir, "$name.key")

    @Before @After fun reset() {
        context.deleteDatabase(name)
        envelope.delete()
        KeyStore.getInstance("AndroidKeyStore").apply {
            load(null)
            deleteEntry("np.kharcha.$name")
        }
    }

    @Test fun encryptedFileReopensAndRejectsCorruptKey() = runBlocking {
        val row = Entry(
            source = Source.WALLET, time = 1, value = 1200, kind = Kind.PAYMENT,
            state = State.CONFIRMED, merchant = "Synthetic Juniper Cafe"
        )
        val first = Vault.openNamed(context, name)
        first.dao().insert(row)
        first.close()
        val file = context.getDatabasePath(name)
        val bytes = file.readBytes().toString(Charsets.ISO_8859_1)
        assertTrue(bytes.isNotEmpty())
        assertFalse(bytes.startsWith("SQLite format"))
        assertFalse(bytes.contains(row.merchant))
        val second = Vault.openNamed(context, name)
        assertEquals(row.merchant, second.dao().observe().first().single().merchant)
        second.close()
        val savedKey = envelope.readBytes()
        envelope.writeBytes(savedKey.copyOf(12))
        assertThrows(IllegalStateException::class.java) { Vault.openNamed(context, name) }
        assertTrue(file.exists())
        assertTrue(envelope.delete())
        assertThrows(IllegalStateException::class.java) { Vault.openNamed(context, name) }
        assertTrue(file.exists())
    }
}

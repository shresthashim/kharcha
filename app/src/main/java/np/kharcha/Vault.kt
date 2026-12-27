package np.kharcha

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Singleton
import net.zetetic.database.Logger
import net.zetetic.database.NoopTarget
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Module
@InstallIn(SingletonComponent::class)
object Vault {
    private const val store = "AndroidKeyStore"
    private const val transform = "AES/GCM/NoPadding"
    private const val nonceBytes = 12

    @Provides
    @Singleton
    fun open(@ApplicationContext context: Context): LedgerDb = openNamed(context, "ledger.db")

    @Synchronized
    fun openNamed(context: Context, name: String): LedgerDb {
        System.loadLibrary("sqlcipher")
        Logger.setTarget(NoopTarget())
        val passphrase = keyFor(context, name)
        return Room.databaseBuilder(context, LedgerDb::class.java, name)
            .addMigrations(transfersMigration, budgetsMigration, manualMigration)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .build()
    }

    // The listener must record while the UI is locked. Authentication gates the activity.
    private fun keyFor(context: Context, name: String): ByteArray {
        val keys = KeyStore.getInstance(store).apply { load(null) }
        val alias = "np.kharcha.$name"
        val envelope = AtomicFile(File(context.noBackupFilesDir, "$name.key"))
        val cipher = Cipher.getInstance(transform)
        if (envelope.baseFile.exists()) {
            val bytes = envelope.readFully()
            check(bytes.size == nonceBytes + 32 + 16)
            val wrappingKey = keys.getKey(alias, null) as SecretKey
            cipher.init(Cipher.DECRYPT_MODE, wrappingKey, GCMParameterSpec(128, bytes, 0, nonceBytes))
            return cipher.doFinal(bytes, nonceBytes, bytes.size - nonceBytes)
        }
        // Never replace inaccessible data with an empty database.
        check(!context.getDatabasePath(name).exists())
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, store)
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        cipher.init(Cipher.ENCRYPT_MODE, generator.generateKey())
        val secret = ByteArray(32).also(SecureRandom()::nextBytes)
        check(cipher.iv.size == nonceBytes)
        val encrypted = cipher.iv + cipher.doFinal(secret)
        val output = envelope.startWrite()
        try {
            output.write(encrypted)
            envelope.finishWrite(output)
        } catch (failure: Exception) {
            envelope.failWrite(output)
            throw failure
        }
        return secret
    }
}

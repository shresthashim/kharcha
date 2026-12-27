package np.kharcha

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

enum class ThemeChoice(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

data class Options(
    val onboarded: Boolean = false,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val failed: Boolean = false
)

private val Context.settings by preferencesDataStore("preferences")

@Singleton
class Preferences @Inject constructor(@ApplicationContext context: Context) {
    private val settings = context.settings
    private val onboarded = booleanPreferencesKey("onboarded")
    private val appearance = stringPreferencesKey("appearance")
    val options = settings.data.map { data ->
        Options(
            onboarded = data[onboarded] ?: false,
            theme = ThemeChoice.entries.firstOrNull { it.name == data[appearance] } ?: ThemeChoice.SYSTEM
        )
    }.catch { emit(Options(failed = true)) }

    suspend fun finishSetup() { settings.edit { it[onboarded] = true } }
    suspend fun theme(choice: ThemeChoice) { settings.edit { it[appearance] = choice.name } }
}

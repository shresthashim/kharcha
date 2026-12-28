package np.kharcha

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun Welcome(access: Access, finish: () -> Unit) {
    Page {
        EmeraldSurface {
            Column {
                Column(Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp)) {
                    Brand(inverted = true)
                    Spacer(Modifier.height(24.dp))
                    Text(stringResource(R.string.tagline), style = MaterialTheme.typography.headlineMedium,
                        color = Color.White)
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.welcome_intro),
                        style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD5F0E5))
                }
                Peaks(Modifier.fillMaxWidth().height(124.dp))
            }
        }
        Section(stringResource(R.string.automatic_tracking))
        SurfaceGroup {
            Source.providers.forEachIndexed { index, source ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SourceMark(source, 36.dp)
                    val optional = source == Source.BANK && source !in access.available && access.messagingApp != null
                    Text(if (source == Source.BANK && !optional) "NIC ASIA MoBank" else source.label,
                        Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(when {
                        optional -> stringResource(R.string.alert_optional)
                        source in access.available -> stringResource(R.string.installed)
                        else -> stringResource(R.string.unavailable)
                    },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (index == 0) HorizontalDivider(Modifier.padding(start = 60.dp), thickness = .5.dp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Caption(stringResource(R.string.access_scope))
        Spacer(Modifier.height(8.dp))
        Caption("You can turn access off in Android settings or enter payments by hand.")
        Spacer(Modifier.height(20.dp))
        if (access.granted) {
            Primary("View my ledger", action = finish)
        } else {
            AccessButton(false)
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Link("Continue without access", finish)
            }
        }
    }
}

@Composable
fun SettingsPage(options: Options, changeTheme: (ThemeChoice) -> Unit, navigate: (String) -> Unit) {
    Page {
        Title(stringResource(R.string.nav_settings))
        Section("Your ledger")
        SurfaceGroup {
            Shortcut(R.drawable.ic_activity, stringResource(R.string.tracking), "eSewa notifications and NIC ASIA alerts") { navigate("tracking") }
            HorizontalDivider(Modifier.padding(start = 50.dp))
            Shortcut(R.drawable.ic_target, "Monthly limits", "Overall spending and categories") { navigate("budgets") }
            HorizontalDivider(Modifier.padding(start = 50.dp))
            Shortcut(R.drawable.ic_file_down, stringResource(R.string.documents),
                stringResource(R.string.documents_summary)) { navigate("documents") }
            HorizontalDivider(Modifier.padding(start = 50.dp))
            Shortcut(R.drawable.ic_shield_check, "Privacy and security", "App lock and local data") { navigate("privacy") }
        }
        Section(stringResource(R.string.appearance))
        IconChoices(ThemeChoice.entries, options.theme, changeTheme, label = { option ->
            stringResource(when (option) {
                ThemeChoice.SYSTEM -> R.string.theme_system
                ThemeChoice.LIGHT -> R.string.theme_light
                ThemeChoice.DARK -> R.string.theme_dark
            })
        }) { option, color ->
            val icon = when (option) {
                ThemeChoice.SYSTEM -> R.drawable.ic_monitor_smartphone
                ThemeChoice.LIGHT -> R.drawable.ic_sun
                ThemeChoice.DARK -> R.drawable.ic_moon
            }
            Symbol(icon, 22.dp, color)
        }
        Section("About Kharcha")
        Caption(stringResource(R.string.app_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE))
        Spacer(Modifier.height(10.dp))
        Caption("Records are encrypted on this phone and excluded from Android backups.")
        Spacer(Modifier.height(10.dp))
        Caption("Reports use Nepal time and Gregorian dates. Weeks start on Sunday.")
        Spacer(Modifier.height(10.dp))
        Caption(stringResource(R.string.coverage))
    }
}

package np.kharcha

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
fun Welcome(access: Access, finish: () -> Unit) {
    Page {
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.app_name), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(24.dp))
        Title("Your money, automatically organized.")
        Spacer(Modifier.height(12.dp))
        Text("Track spending in NPR from completed payments on this phone.")
        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Source.providers.forEach { source ->
            Fact(source.label, if (source in access.available) "Installed" else "Unavailable")
        }
        HorizontalDivider()
        Section("Notification access")
        Caption(stringResource(R.string.access_scope))
        Spacer(Modifier.height(12.dp))
        Caption("Records are encrypted on this phone. No account or internet access is required. You can turn access off in Android Settings.")
        Spacer(Modifier.height(24.dp))
        if (access.granted) {
            Primary("View my ledger", action = finish)
        } else {
            AccessButton(false)
            Link("Continue without access", finish)
        }
    }
}

@Composable
fun SettingsPage(options: Options, changeTheme: (ThemeChoice) -> Unit, navigate: (String) -> Unit) {
    Page {
        Title("Settings")
        Section("Tracking")
        Link("Tracking health") { navigate("tracking") }
        Caption("Check access, provider availability and the last detected payment.")
        Section("Spending")
        Link("Monthly limits") { navigate("budgets") }
        Section("Appearance")
        Choice("Theme", options.theme, ThemeChoice.entries, { it.label }, changeTheme)
        Section("Privacy")
        Link("Privacy and security") { navigate("privacy") }
        Caption("Kharcha stores records in an encrypted database on this phone. Your ledger is excluded from Android backups.")
        Section("About")
        Caption("Reporting uses Nepal time and Gregorian dates. Weeks start on Sunday.")
        Spacer(Modifier.height(12.dp))
        Caption(stringResource(R.string.coverage))
    }
}

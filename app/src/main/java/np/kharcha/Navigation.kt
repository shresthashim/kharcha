package np.kharcha

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument

private val destinations = linkedMapOf(
    "home" to "Home", "history" to "Transactions", "analytics" to "Analytics", "settings" to "Settings"
)

@Composable
private fun Tabs(selected: String, navigate: (String) -> Unit) {
    val largeType = LocalDensity.current.fontScale > 1.15f
    Column {
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            destinations.forEach { (route, label) ->
                val active = selected == route
                val showLabel = !largeType || active
                val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                val width = when {
                    largeType && active -> 2.5f
                    largeType -> 1f
                    route == "history" -> 1.45f
                    route == "analytics" -> 1.15f
                    else -> 1f
                }
                Column(
                    Modifier.weight(width).selectable(active, role = Role.Tab, onClick = { navigate(route) })
                        .heightIn(min = 68.dp).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                ) {
                    val description = label.takeUnless { showLabel }
                    when (route) {
                        "home" -> Icon(Icons.Outlined.Home, description, tint = color)
                        "history" -> Icon(Icons.AutoMirrored.Outlined.List, description, tint = color)
                        "analytics" -> Icon(painterResource(R.drawable.chart), description, tint = color)
                        else -> Icon(Icons.Outlined.Settings, description, tint = color)
                    }
                    if (showLabel) Text(label, style = MaterialTheme.typography.labelMedium, color = color)
                }
            }
        }
    }
}

@Composable
fun LedgerApp(
    view: Dashboard,
    access: Access,
    status: Connection,
    options: Options,
    actions: LedgerActions,
    privacy: PrivacyActions,
    changeTheme: (ThemeChoice) -> Unit
) {
    val controller = rememberNavController()
    var historyFilters by remember { mutableStateOf(Filters()) }
    var reviewFilters by remember { mutableStateOf(Filters(state = State.REVIEW)) }
    val current by controller.currentBackStackEntryAsState()
    val screen = current?.destination?.route ?: "home"
    val navigate: (String) -> Unit = { route ->
        controller.navigate(route) {
            launchSingleTop = true
            if (route in destinations) {
                popUpTo("home") { saveState = true }
                restoreState = true
            }
        }
    }
    Scaffold(
        bottomBar = { if (screen in destinations) Tabs(screen, navigate) },
        topBar = {
            if (screen !in destinations) {
                IconButton(onClick = { controller.popBackStack() }, modifier = Modifier.statusBarsPadding().padding(start = 8.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            }
        }
    ) { padding ->
        NavHost(
            controller, startDestination = "home",
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(120)) }
        ) {
            composable("home") { Home(view, access, status, navigate) }
            composable("history") {
                History(view.data.rows, false, actions, historyFilters, { historyFilters = it }, { navigate("add") }) {
                    navigate("entry/" + it.id)
                }
            }
            composable("review") {
                History(view.data.rows, true, actions, reviewFilters, { reviewFilters = it }, { navigate("add") }) {
                    navigate("entry/" + it.id)
                }
            }
            composable("analytics") { Analytics(view) { navigate("budgets") } }
            composable("budgets") { Budgets(view, actions) }
            composable("settings") { SettingsPage(options, changeTheme, navigate) }
            composable("privacy") { Privacy(options, access, privacy) }
            composable("tracking") {
                Page {
                    Tracking(access, status)
                    Section("Ledger")
                    Fact("Recorded entries", view.data.rows.size.toString())
                    Fact("Awaiting review", view.summary.pending.toString())
                }
            }
            composable("add") { state ->
                EditEntry(null, actions) { if (controller.currentBackStackEntry == state) controller.popBackStack() }
            }
            composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { state ->
                val row = view.data.rows.find { it.id == state.arguments?.getLong("id") }
                if (row == null) Page { Empty("Entry unavailable", "This record is no longer in the ledger.") }
                else EditEntry(row, actions) { if (controller.currentBackStackEntry == state) controller.popBackStack() }
            }
            composable("entry/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { state ->
                val row = view.data.rows.find { it.id == state.arguments?.getLong("id") }
                // Room may remove the detail composable before the write coroutine resumes.
                val close = { if (controller.currentBackStackEntry == state) controller.popBackStack() }
                if (row == null) LaunchedEffect(state) { close() }
                else Details(row, actions, { navigate("edit/" + row.id) }, close)
            }
        }
    }
}

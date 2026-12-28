package np.kharcha

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument

private val destinations = linkedMapOf(
    "home" to R.string.nav_home, "history" to R.string.nav_history,
    "analytics" to R.string.nav_analytics, "settings" to R.string.nav_settings
)

@Composable
private fun Tabs(selected: String, navigate: (String) -> Unit) {
    val largeType = LocalDensity.current.fontScale > 1.15f
    Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
        HorizontalDivider(thickness = .5.dp)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            destinations.forEach { (route, title) ->
                val label = stringResource(title)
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
                    val fill by animateColorAsState(if (active) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent, tween(170), label = "Selected destination")
                    val icon = when (route) {
                        "home" -> R.drawable.ic_house
                        "history" -> R.drawable.ic_arrow_left_right
                        "analytics" -> R.drawable.ic_chart_no_axes_column
                        else -> R.drawable.ic_settings_2
                    }
                    Box(Modifier.width(48.dp).height(30.dp).background(fill, RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center) {
                        Symbol(icon, 21.dp, color, description)
                    }
                    if (showLabel) Text(label, style = MaterialTheme.typography.labelSmall, color = color)
                }
            }
        }
    }
}

@Composable
internal fun LedgerApp(
    view: Dashboard,
    access: Access,
    status: Connection,
    options: Options,
    actions: LedgerActions,
    privacy: PrivacyActions,
    documents: DocumentModel? = null,
    pick: (DocumentTask) -> Unit = {},
    changeBankAlerts: (String?) -> Unit = {},
    recheckAccess: () -> Access = { access },
    changeTheme: (ThemeChoice) -> Unit
) {
    val controller = rememberNavController()
    val back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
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
    val documentStep = documents?.step
    // The system picker can trigger immediate locking and replace the navigation host.
    val resumeDocument = documentStep is DocumentStep.Chosen || documentStep is DocumentStep.Message ||
        documentStep is DocumentStep.Preview
    LaunchedEffect(resumeDocument) {
        if (resumeDocument && screen != "documents") navigate("documents")
    }
    Scaffold(
        bottomBar = { if (screen in destinations) Tabs(screen, navigate) },
        topBar = {
            if (screen !in destinations) {
                IconButton(onClick = {
                    // Respect an editor's in-flight save and the current selection or document preview.
                    back?.onBackPressed() ?: controller.popBackStack()
                }, modifier = Modifier.statusBarsPadding().padding(start = 8.dp)) {
                    Symbol(R.drawable.ic_arrow_left, 24.dp, description = stringResource(R.string.back))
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
            composable("home") { Home(view, access, status, options.bankAlertApp, navigate) }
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
            composable("documents") {
                if (documents != null) Documents(view, documents, pick)
            }
            composable("privacy") { Privacy(options, access, privacy) }
            composable("tracking") {
                Page {
                    Tracking(access, status, options.bankAlertApp, recheckAccess, changeBankAlerts)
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

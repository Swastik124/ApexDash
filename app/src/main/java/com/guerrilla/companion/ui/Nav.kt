package com.guerrilla.companion.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import com.guerrilla.companion.MainViewModel

enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Home", Icons.Filled.Home), Ride("ride", "Ride", Icons.Filled.Place),
    Connect("connect", "Connect", Icons.Filled.Share), Customize("customize", "Customize", Icons.Filled.Create),
    Profile("profile", "Profile", Icons.Filled.Person)
}

/** Screens that are routed but not built yet. `phase` says which phase delivers them. */
enum class Planned(val route: String, val title: String, val phase: Int, val what: String) {
    Onboarding("onboarding", "Setup & permissions", 2, "Setup wizard for Bluetooth, notification access, battery and HyperOS autostart."),
    Pairing("pairing", "Motorcycle pairing", 2, "Scan and remember devices; experimental Tripper Wi-Fi link."),
    Live("live", "Dash link test (experimental)", 2, "Join the dash Wi-Fi, authenticate and keep the session alive."),
    Music("music", "Music control", 3, "MediaSession controls that keep working with the screen off."),
    Calls("calls", "Call & notification settings", 3, "Incoming-call card via supported Android APIs."),
    Navigation("navigation", "Navigation", 4, "Search, routes, GPX import/export."),
    History("history", "Ride history", 4, "Recorded rides with maps."),
    Stats("stats", "Ride statistics", 4, "Weekly and monthly statistics."),
    Health("health", "Motorcycle health", 5, "Maintenance status from manual entries."),
    Maintenance("maintenance", "Maintenance schedule", 5, "Full service schedule, history and receipts."),
    Fuel("fuel", "Fuel manager", 6, "Refuel log and mileage."),
    Wallpapers("wallpapers", "Wallpaper studio", 6, "Wallpaper collection."),
    Studio("studio", "Customization studio", 6, "Dashboard layout and bike colour visualiser."),
    Community("community", "Riding community", 6, "Groups and shared routes."),
    Emergency("emergency", "Emergency assistance", 6, "SOS, contacts and live location sharing.")
}

private val hubs = mapOf(
    Tab.Ride to listOf(Planned.Navigation, Planned.History, Planned.Stats, Planned.Fuel, Planned.Emergency),
    Tab.Connect to listOf(Planned.Onboarding, Planned.Pairing, Planned.Live, Planned.Music, Planned.Calls),
    Tab.Customize to listOf(Planned.Wallpapers, Planned.Studio, Planned.Community),
    Tab.Profile to listOf(Planned.Health, Planned.Maintenance)
)

@Composable
fun AppRoot(vm: MainViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination?.route
    Scaffold(bottomBar = {
        NavigationBar {
            Tab.entries.forEach { t ->
                NavigationBarItem(
                    selected = entry?.destination?.hierarchy?.any { it.route == t.route } == true,
                    onClick = { nav.navigate(t.route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                    icon = { Icon(t.icon, t.label) }, label = { Text(t.label) })
            }
        }
    }) { pad ->
        NavHost(nav, Tab.Home.route, Modifier.padding(pad)) {
            composable(Tab.Home.route) { HomeScreen(vm) { nav.navigate(Planned.Maintenance.route) } }
            composable(Tab.Profile.route) { ProfileScreen(vm, hubs[Tab.Profile]!!) { nav.navigate(it.route) } }
            listOf(Tab.Ride, Tab.Connect, Tab.Customize).forEach { t ->
                composable(t.route) { Hub(t.label, hubs[t]!!) { nav.navigate(it.route) } }
            }
            Planned.entries.forEach { p ->
                composable(p.route) {
                    when (p) {
                        Planned.Onboarding -> OnboardingScreen { nav.popBackStack() }
                        Planned.Pairing -> PairingScreen(vm) { nav.popBackStack() }
                        Planned.Live -> LinkScreen(vm) { nav.popBackStack() }
                        else -> PlannedScreen(p) { nav.popBackStack() }
                    }
                }
            }
        }
    }
}

@Composable
fun Hub(title: String, items: List<Planned>, header: @Composable () -> Unit = {}, open: (Planned) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text(title.uppercase(), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary); header() }
        items(items) { p ->
            Card(onClick = { open(p) }, Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(p.title, style = MaterialTheme.typography.titleMedium); Text("Planned · Phase ${p.phase}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Icon(Icons.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}

@Composable
fun PlannedScreen(p: Planned, back: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(back) { Icon(Icons.Filled.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text("Back") }
        Text(p.title, style = MaterialTheme.typography.headlineSmall)
        Text("Not built yet. Arrives in Phase ${p.phase}.", color = MaterialTheme.colorScheme.primary)
        Text(p.what, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

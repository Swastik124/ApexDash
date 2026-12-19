package com.guerrilla.companion.ui

import android.content.*
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.guerrilla.companion.MainViewModel
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(done: () -> Unit) {
    LaunchedEffect(Unit) { delay(1400); done() }
    Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BikeIllustration(Modifier.size(220.dp, 120.dp))
            Text("GUERRILLA 450", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Text("COMPANION", color = MaterialTheme.colorScheme.primary, letterSpacing = 8.sp)
        }
    }
}

/** Simple vector motorcycle drawing (stylised, not a 3D model). */
@Composable
fun BikeIllustration(m: Modifier) {
    val c = MaterialTheme.colorScheme.primary; val s = Silver
    Canvas(m) {
        val w = size.width; val h = size.height; val r = h * 0.28f
        val back = Offset(w * 0.2f, h * 0.72f); val front = Offset(w * 0.82f, h * 0.72f)
        val st = Stroke(width = 6f, cap = StrokeCap.Round)
        drawCircle(s, r, back, style = st); drawCircle(s, r, front, style = st)
        fun line(a: Offset, b: Offset, col: Color = s, wd: Float = 6f) = drawLine(col, a, b, wd, StrokeCap.Round)
        val seat = Offset(w * 0.34f, h * 0.38f); val tank = Offset(w * 0.6f, h * 0.36f); val head = Offset(w * 0.74f, h * 0.34f); val eng = Offset(w * 0.5f, h * 0.68f)
        line(back, seat); line(seat, tank, c, 14f); line(tank, head); line(head, front); line(eng, back); line(eng, tank)
        line(head, Offset(w * 0.7f, h * 0.18f)); line(Offset(w * 0.66f, h * 0.18f), Offset(w * 0.76f, h * 0.18f))
        drawRect(c.copy(alpha = 0.5f), Offset(w * 0.44f, h * 0.6f), Size(w * 0.12f, h * 0.14f))
    }
}

@Composable
fun rememberBattery(): State<Int> {
    val ctx = LocalContext.current
    val pct = remember { mutableIntStateOf(readPct(ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { pct.intValue = readPct(i) } }
        ContextCompat.registerReceiver(ctx, r, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { ctx.unregisterReceiver(r) }
    }
    return pct
}
private fun readPct(i: Intent?): Int {
    val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1; val s = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    return if (l < 0 || s <= 0) -1 else l * 100 / s
}

@Composable
private fun Section(title: String, tag: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(tag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            content()
        }
    }
}

@Composable
fun HomeScreen(vm: MainViewModel, openMaintenance: () -> Unit) {
    val battery by rememberBattery()
    val trips by vm.tripStats.collectAsState()
    val reminders by vm.reminders.collectAsState()
    var adding by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("GUERRILLA 450", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 16.dp)) }
        item { BikeIllustration(Modifier.fillMaxWidth().height(150.dp)) }
        item {
            Section("Motorcycle", "LIVE · UNAVAILABLE") {
                Text("Not connected", style = MaterialTheme.typography.titleLarge)
                Text("No bike link exists yet (Phase 2). Speed, odometer and other bike data are not shown because none is being received.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item { Section("Phone battery", "LIVE · PHONE") { Text(if (battery >= 0) "$battery %" else "Unavailable", style = MaterialTheme.typography.titleLarge) } }
        item {
            Section("Rides recorded by this app", "APP-RECORDED") {
                Text(if (trips.count == 0) "No rides yet. Ride recording arrives in Phase 4." else "${trips.count} rides · ${"%.1f".format(trips.km)} km", style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            Section("Service reminders", "MANUAL ENTRY") {
                if (reminders.isEmpty()) Text("None added.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                reminders.forEach { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text(r.title); Text("Due ${r.dueDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        IconButton({ vm.deleteReminder(r) }) { Icon(Icons.Filled.Delete, "Delete") }
                    }
                }
                Row { TextButton({ adding = true }) { Icon(Icons.Filled.Add, null); Text(" Add") }; TextButton(openMaintenance) { Text("Full schedule (Phase 5)") } }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
    if (adding) AddReminderDialog({ adding = false }) { t, d -> vm.addReminder(t, d); adding = false }
}

@Composable
private fun AddReminderDialog(dismiss: () -> Unit, save: (String, String) -> Unit) {
    var t by remember { mutableStateOf("") }; var d by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = dismiss, title = { Text("New reminder") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(t, { t = it }, label = { Text("What (e.g. Oil change)") }, singleLine = true)
            OutlinedTextField(d, { d = it }, label = { Text("Due date (YYYY-MM-DD)") }, singleLine = true) } },
        confirmButton = { TextButton({ save(t.trim(), d.trim()) }, enabled = t.isNotBlank() && Regex("""\d{4}-\d{2}-\d{2}""").matches(d.trim())) { Text("Save") } },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } })
}

@Composable
fun ProfileScreen(vm: MainViewModel, items: List<Planned>, open: (Planned) -> Unit) {
    val p by vm.prefs.collectAsState()
    Hub("Profile & settings", items, header = {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("System", "Dark", "Light").forEachIndexed { i, l -> FilterChip(p.themeMode == i, { vm.setMode(i) }, { Text(l) }) }
                }
                Text("Accent colour", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ACCENTS.forEach { a ->
                        Box(Modifier.size(36.dp).clip(CircleShape).background(Color(a)).clickable { vm.setAccent(a) }, Alignment.Center) {
                            if (p.accent == a) Icon(Icons.Filled.Check, "Selected", tint = Color.White)
                        }
                    }
                }
            }
        }
    }, open = open)
}

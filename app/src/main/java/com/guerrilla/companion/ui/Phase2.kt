package com.guerrilla.companion.ui

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.guerrilla.companion.MainViewModel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withTimeoutOrNull

data class Found(val name: String, val address: String, val rssi: Int)

class BleScanner(private val ctx: Context) {
    @SuppressLint("MissingPermission")
    fun scan(): Flow<List<Found>> = callbackFlow {
        val sc = ctx.getSystemService(BluetoothManager::class.java)?.adapter?.bluetoothLeScanner
        if (sc == null) { close(IllegalStateException("Bluetooth is off or unavailable")); return@callbackFlow }
        val found = LinkedHashMap<String, Found>()
        val cb = object : ScanCallback() {
            override fun onScanResult(type: Int, r: ScanResult) {
                val n = r.scanRecord?.deviceName ?: r.device.name ?: return
                found[r.device.address] = Found(n, r.device.address, r.rssi)
                trySend(found.values.sortedByDescending { it.rssi })
            }
            override fun onScanFailed(code: Int) { close(IllegalStateException("Scan failed (code $code)")) }
        }
        sc.startScan(cb)
        awaitClose { try { sc.stopScan(cb) } catch (e: Exception) { } }
    }
}

private val BT_PERMS = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
private fun hasBt(c: Context) = BT_PERMS.all { ContextCompat.checkSelfPermission(c, it) == PackageManager.PERMISSION_GRANTED }
private fun hasNotif(c: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
private fun appDetails(c: Context) = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}"))
private fun tryLaunch(c: Context, vararg intents: Intent): Boolean {
    for (i in intents) try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (e: Exception) { }
    return false
}

@Composable
private fun Step(title: String, desc: String, state: String, action: String, onAction: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(state, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(desc, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onAction) { Text(action) }
        }
    }
}

@Composable
fun OnboardingScreen(back: () -> Unit) {
    val c = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val btOk = remember(tick) { hasBt(c) }
    val nOk = remember(tick) { hasNotif(c) }
    val batOk = remember(tick) { c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName) }
    val xiaomi = Build.MANUFACTURER.lowercase() in listOf("xiaomi", "redmi", "poco")
    var autoDone by rememberSaveable { mutableStateOf(false) }
    var lockDone by rememberSaveable { mutableStateOf(false) }
    val btL = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    val nL = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TextButton(back) { Icon(Icons.Filled.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text("Back") }
            Text("Setup & permissions", style = MaterialTheme.typography.headlineSmall)
            Text(if (xiaomi) "Xiaomi/HyperOS detected: the last steps matter most for keeping the connection alive with the screen off."
                 else "Detected: ${Build.MANUFACTURER}. Steps 3-5 use standard Android screens; your phone may name them differently.",
                 color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { Step("1. Nearby devices (Bluetooth)", "Needed to find and remember your bike, helmet or headset.", if (btOk) "DONE" else "TO DO", if (btOk) "Granted" else "Grant") { btL.launch(BT_PERMS) } }
        item { Step("2. Notifications", "Needed for connection status and the persistent ride notification.", if (nOk) "DONE" else "TO DO", if (nOk) "Granted" else "Grant") { nL.launch(Manifest.permission.POST_NOTIFICATIONS) } }
        item {
            Step("3. Battery: no restrictions", "Stops the system putting the app to sleep. On HyperOS choose 'No restrictions' for this app.", if (batOk) "DONE" else "TO DO", "Open battery settings") {
                val pk = Intent().setComponent(ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"))
                    .putExtra("package_name", c.packageName).putExtra("package_label", "Guerrilla 450 Companion")
                val std = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                tryLaunch(c, *(if (xiaomi) arrayOf(pk, std, appDetails(c)) else arrayOf(std, appDetails(c))))
            }
        }
        item {
            Step("4. Autostart", "Lets the app restart after the phone reboots or the system closes it. Android can't tell us if this is on, so confirm it yourself.", if (autoDone) "CONFIRMED BY YOU" else "MANUAL", "Open autostart settings") {
                val a = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
                tryLaunch(c, *(if (xiaomi) arrayOf(a, appDetails(c)) else arrayOf(appDetails(c)))); autoDone = true
            }
        }
        item {
            Step("5. Lock in recent apps", "Open Recents, long-press or pull down on the app card and tap the lock icon so HyperOS doesn't clear it.", if (lockDone) "CONFIRMED BY YOU" else "MANUAL", if (lockDone) "Done" else "I've locked it") { lockDone = true }
        }
        item { Text("These settings raise the chance the connection survives in the background. Android and Xiaomi may still limit it; the app will report when that happens.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
fun PairingScreen(vm: MainViewModel, back: () -> Unit) {
    val c = LocalContext.current
    val saved by vm.devices.collectAsState()
    var scanning by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(emptyList<Found>()) }
    var error by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { if (hasBt(c)) scanning = true else error = "Bluetooth permission was denied." }
    val scanner = remember { BleScanner(c) }

    LaunchedEffect(scanning) {
        if (!scanning) return@LaunchedEffect
        error = null; results = emptyList()
        try { withTimeoutOrNull(15_000) { scanner.scan().collect { results = it } } }
        catch (e: Exception) { if (e !is kotlinx.coroutines.CancellationException) error = e.message }
        scanning = false
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TextButton(back) { Icon(Icons.Filled.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text("Back") }
            Text("Motorcycle pairing", style = MaterialTheme.typography.headlineSmall)
            Text("Devices you save are remembered by the app. The Tripper map link itself uses the dash's Wi-Fi and comes in Phase 2b; nothing here claims to control the dash.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Button({ if (hasBt(c)) scanning = !scanning else launcher.launch(BT_PERMS) }) { Text(if (scanning) "Stop scan" else "Scan for devices (15 s)") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        if (scanning || results.isNotEmpty()) item { Text("Nearby" + if (scanning) " (scanning…)" else "", style = MaterialTheme.typography.titleMedium) }
        items(results, key = { "f" + it.address }) { f ->
            val isSaved = saved.any { it.address == f.address }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(f.name); Text("${f.address} · signal ${f.rssi} dBm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    TextButton({ vm.saveDevice(f.name, f.address) }, enabled = !isSaved) { Text(if (isSaved) "Saved" else "Save") }
                }
            }
        }
        item { Text("Saved devices", style = MaterialTheme.typography.titleMedium) }
        if (saved.isEmpty()) item { Text("None yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(saved, key = { "s" + it.address }) { d ->
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(d.name); Text(d.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    IconButton({ vm.forgetDevice(d) }) { Icon(Icons.Filled.Delete, "Forget") }
                }
            }
        }
    }
}

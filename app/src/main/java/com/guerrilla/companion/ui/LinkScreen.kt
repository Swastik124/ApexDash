package com.guerrilla.companion.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.guerrilla.companion.MainViewModel
import com.guerrilla.companion.tripper.LinkState

@Composable
fun LinkScreen(vm: MainViewModel, back: () -> Unit) {
    val link = vm.link
    val st by link.state.collectAsState(); val log by link.log.collectAsState()
    var ssid by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("12345678") }
    var ip by rememberSaveable { mutableStateOf("192.168.1.1") }
    var port by rememberSaveable { mutableStateOf("2000") }
    val busy = st != LinkState.IDLE && st != LinkState.FAILED
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            TextButton(back) { Icon(Icons.Filled.ArrowBack, null); Spacer(Modifier.width(8.dp)); Text("Back") }
            Text("Dash link test", style = MaterialTheme.typography.headlineSmall)
            Text("EXPERIMENTAL. Unofficial protocol, untested on your firmware. Do this while parked, never while riding. Needs the dash in Digital mode with its Wi-Fi enabled. The Wi-Fi name appears in the dash menu (RE_…). The password and port are community-documented defaults.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(ssid, { ssid = it }, label = { Text("Dash Wi-Fi name (RE_…)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(pass, { pass = it }, label = { Text("Wi-Fi password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(ip, { ip = it }, label = { Text("Dash IP") }, singleLine = true, modifier = Modifier.weight(2f))
                OutlinedTextField(port, { port = it.filter(Char::isDigit) }, label = { Text("UDP port") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Button({ if (busy) link.disconnect() else link.connect(ssid.trim(), pass, ip.trim(), port.toIntOrNull() ?: 2000) },
                enabled = busy || ssid.isNotBlank()) { Text(if (busy) "Disconnect" else "Connect") }
            Text("Status: ${st.name.replace('_', ' ')}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        items(log) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
    }
}

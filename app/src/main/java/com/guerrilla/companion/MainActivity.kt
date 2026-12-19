package com.guerrilla.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.guerrilla.companion.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.prefs.collectAsState()
            GuerrillaTheme(prefs.themeMode, prefs.accent) {
                var splash by rememberSaveable { mutableStateOf(true) }
                if (splash) SplashScreen { splash = false } else AppRoot(vm)
            }
        }
    }
}

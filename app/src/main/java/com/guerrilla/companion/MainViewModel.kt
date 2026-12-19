package com.guerrilla.companion

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.guerrilla.companion.data.*
import com.guerrilla.companion.tripper.TripperLink
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDb.get(app)
    private val repo = SettingsRepo(app)
    private fun <T> Flow<T>.hot(init: T) = stateIn(viewModelScope, SharingStarted.Eagerly, init)

    val link = TripperLink(app)
    override fun onCleared() { link.disconnect() }
    val prefs = repo.flow.hot(Prefs(0, DEFAULT_ACCENT))
    val reminders = db.reminders().all().hot(emptyList())
    val devices = db.devices().all().hot(emptyList())
    val tripStats = db.trips().stats().hot(TripStats(0, 0.0))

    fun addReminder(title: String, due: String) = viewModelScope.launch { db.reminders().insert(ServiceReminder(title = title, dueDate = due)) }
    fun deleteReminder(r: ServiceReminder) = viewModelScope.launch { db.reminders().delete(r) }
    fun saveDevice(name: String, address: String) = viewModelScope.launch { db.devices().upsert(SavedDevice(address, name, System.currentTimeMillis())) }
    fun forgetDevice(d: SavedDevice) = viewModelScope.launch { db.devices().delete(d) }
    fun setMode(m: Int) = viewModelScope.launch { repo.setMode(m) }
    fun setAccent(a: Int) = viewModelScope.launch { repo.setAccent(a) }
}

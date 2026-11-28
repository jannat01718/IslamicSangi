package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** One "Alert for each prayer" row. */
data class AdhanPrayerRow(val key: String, val name: String, val on: Boolean)

/** Everything the Adhan page shows. Texts are already Bengali, like the HTML after applyLang(). */
data class AdhanUiState(
    val info: String = "",
    val sunrise: String = "—",
    val notify: Boolean = false,
    val remind: Boolean = false,
    val leadText: String = "",
    val vibrate: Boolean = true,
    val soundText: String = "",
    val sound: String = "default", // default | bell | custom | silent
    val playing: Boolean = false, // HTML `!au.paused`: the person's own file is playing -> show "Stop Adhan"
    val prayers: List<AdhanPrayerRow> = emptyList(),
)

object AdhanUi {
    private val SOUND = mapOf(
        "default" to "মৃদু ঘণ্টা", "bell" to "ঘণ্টা", "custom" to "আমার আযানের ফাইল", "silent" to "নীরব",
    )

    fun build(s: PrayerSettings, a: AlertPrefs, now: Long, playing: Boolean): AdhanUiState {
        val loc = s.location
        val today = PrayerCalc.calc(s, now, 0)
        val d = PrayerCalc.localDate(loc, now)
        return AdhanUiState(
            // HTML adhanInfo: "<short date> · <location> · <method short>" (all digits turned Bengali by the translator)
            info = PrayerUi.shortDate(d) + " · " + Bn.digits(PrayerUi.locationLabel(loc)) + " · " + PrayerUi.methodShort(s.method),
            sunrise = PrayerUi.prayerTime(loc, today.sunrise, "sunrise"),
            notify = s.notify,
            remind = a.remind,
            leadText = Bn.digits(a.lead) + " মিনিট",
            vibrate = a.vibrate,
            soundText = SOUND.getValue(a.sound),
            sound = a.sound,
            playing = playing,
            prayers = PRAYER_KEYS.map { AdhanPrayerRow(it, Bn.PRAYER_NAME.getValue(it), a.pray[it] != false) },
        )
    }
}

/**
 * Adhan page logic. Each function is the HTML `actions.*` of that row. The notification permission and the
 * toasts are handled by the screen (they need an Activity/Context); this class only stores the choices.
 */
class AdhanViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)

    private val prayer: StateFlow<PrayerSettings> =
        repo.prayer.stateIn(viewModelScope, SharingStarted.Eagerly, runBlocking { repo.prayer.first() })
    private val alerts: StateFlow<AlertPrefs> =
        repo.alerts.stateIn(viewModelScope, SharingStarted.Eagerly, runBlocking { repo.alerts.first() })

    val state: StateFlow<AdhanUiState> = combine(prayer, alerts, AdhanPlayer.playing) { s, a, playing ->
        AdhanUi.build(s, a, System.currentTimeMillis(), playing)
    }.stateIn(
        viewModelScope, SharingStarted.Eagerly,
        AdhanUi.build(prayer.value, alerts.value, System.currentTimeMillis(), AdhanPlayer.playing.value),
    )

    /** "Stop Adhan" button (HTML `stopSound()`). */
    fun stopSound() { AdhanPlayer.stop() }

    fun setNotify(on: Boolean) { viewModelScope.launch { repo.setNotify(on) } }

    fun toggleRemind() { viewModelScope.launch { repo.updateAlerts { it.copy(remind = !it.remind) } } }

    /** HTML lead action: 5, 10, 15, 20, 30 minutes, wrapping around. */
    fun cycleLead() {
        viewModelScope.launch { repo.updateAlerts { it.copy(lead = LEADS[(LEADS.indexOf(it.lead) + 1) % LEADS.size]) } }
    }

    fun toggleVibrate() { viewModelScope.launch { repo.updateAlerts { it.copy(vibrate = !it.vibrate) } } }

    fun togglePray(key: String) {
        viewModelScope.launch { repo.updateAlerts { it.copy(pray = it.pray + (key to (it.pray[key] == false))) } }
    }
}

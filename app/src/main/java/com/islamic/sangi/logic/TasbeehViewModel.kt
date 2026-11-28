package com.islamic.sangi.logic

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import java.util.Locale

/**
 * What #tasbeeh shows. [tick] goes up by one on every counted tap (the screen plays the bead pop and the ripple when it
 * changes); it is not saved.
 */
data class TasbeehUiState(
    val n: Int = 0,
    val goal: Int = Rosary.DEFAULT_GOAL,
    val dhikr: Int = Rosary.DEFAULT_DHIKR,
    val tick: Int = 0,
) {
    /** HTML `lit()`: how many beads are gold (1..33; the count wraps every 33). */
    val lit: Int get() = if (n == 0) 0 else ((n - 1) % Rosary.BEADS) + 1

    /** HTML `Math.min(100, Math.floor((n / goal) * 100))`, in doubles like JS (so 29 / 100 gives 28, as in the HTML). */
    val pct: Int get() = minOf(100.0, Math.floor(n.toDouble() / goal * 100)).toInt()

    private fun latin(v: Int) = String.format(Locale.US, "%,d", v)

    /** Length of the Latin text, which picks the HTML `.long` / `.xlong` font size (>= 4 / >= 6 characters). */
    val countLength: Int get() = latin(n).length

    val countText: String get() = Bn.digits(latin(n))
    val goalText: String get() = Bn.digits(latin(goal))
    val progText: String get() = countText + " / " + goalText
    val pctText: String get() = Bn.digits("$pct%")

    /** 0 = "Tap to begin", 1 = "Keep going", 2 = "Daily goal complete". */
    val message: Int get() = if (n == 0) 0 else if (n >= goal) 2 else 1
}

/** Logic of #tasbeeh (HTML js/06-tasbeeh.js: roll, count, the settings chips, Reset). */
class TasbeehViewModel(private val app: Application) : AndroidViewModel(app) {
    private val tick = MutableStateFlow(0)

    val state: StateFlow<TasbeehUiState> = combine(TasbeehStore.flow(app), tick) { r, t -> ui(r, t) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ui(TasbeehStore.flow(app).value, 0))

    /** HTML `key()`. */
    private fun today(): String {
        val c = Calendar.getInstance()
        return "${c.get(Calendar.YEAR)}-${c.get(Calendar.MONTH) + 1}-${c.get(Calendar.DAY_OF_MONTH)}"
    }

    /** HTML `roll()`: a new day starts at 0. */
    private fun rolled(r: RosaryState): RosaryState = if (r.day != today()) r.copy(day = today(), n = 0) else r

    private fun ui(r: RosaryState, t: Int): TasbeehUiState {
        // a stale day shows 0 even before anything rolls it (the HTML draw() rolls first)
        val n = if (r.day == today()) r.n else 0
        return TasbeehUiState(n, r.goal, r.dhikr, t)
    }

    private fun current() = rolled(TasbeehStore.flow(app).value)

    /** The page was opened: roll the day and save it (HTML `draw()` at load). */
    fun onShow() {
        val r = TasbeehStore.flow(app).value
        val x = rolled(r)
        if (x != r) TasbeehStore.save(app, x)
    }

    /** HTML `count`: n + 1, vibration; true when the daily goal was reached with this tap (the screen shows the toast). */
    fun count(): Boolean {
        val r = current().let { it.copy(n = it.n + 1) }
        TasbeehStore.save(app, r)
        tick.value = tick.value + 1
        val reached = r.n == r.goal
        when {
            reached -> vibrate(longArrayOf(0, 30, 60, 30))
            r.n % Rosary.BEADS == 0 -> vibrate(longArrayOf(0, 20, 40, 20))
            else -> vibrate(null)
        }
        return reached
    }

    /** HTML dhikr chip. */
    fun setDhikr(i: Int) {
        if (i in 0 until Rosary.DHIKR_COUNT) TasbeehStore.save(app, current().copy(dhikr = i))
    }

    /** HTML goal chip. */
    fun setGoal(goal: Int) {
        if (goal > 0) TasbeehStore.save(app, current().copy(goal = goal))
    }

    /** HTML Reset (second tap): `st.n = 0`. */
    fun reset() {
        TasbeehStore.save(app, current().copy(n = 0))
    }

    /** HTML `navigator.vibrate(15)` for a normal tap, or the given pattern (off, on, off, on...). */
    private fun vibrate(pattern: LongArray?) {
        runCatching {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
                (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION") app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            val effect = if (pattern == null) {
                VibrationEffect.createOneShot(15, VibrationEffect.DEFAULT_AMPLITUDE)
            } else {
                VibrationEffect.createWaveform(pattern, -1)
            }
            v?.vibrate(effect)
        }
    }
}

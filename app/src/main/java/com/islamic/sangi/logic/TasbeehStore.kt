package com.islamic.sangi.logic

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/** Constants of the HTML rosary counter (js/06-tasbeeh.js: BEADS, DHIKR, GOALS). */
object Rosary {
    const val BEADS = 33
    const val DHIKR_COUNT = 5
    val GOALS = listOf(100, 300, 500, 1000)
    const val DEFAULT_GOAL = 300
    const val DEFAULT_DHIKR = 1
}

/** HTML `localStorage["ic:rosary"]` = `{ day, n, goal, dhikr }`. [day] is `yyyy-M-d` (no zero padding, like the HTML `key()`). */
data class RosaryState(
    val day: String = "",
    val n: Int = 0,
    val goal: Int = Rosary.DEFAULT_GOAL,
    val dhikr: Int = Rosary.DEFAULT_DHIKR,
)

/** The saved rosary state (SharedPreferences "tasbeeh"). Bad values fall back like the HTML: goal <= 0 -> 300, dhikr out of range -> 1. */
object TasbeehStore {
    private const val FILE = "tasbeeh"
    private const val KEY = "rosary"

    private var state: MutableStateFlow<RosaryState>? = null

    @Synchronized
    private fun st(c: Context): MutableStateFlow<RosaryState> =
        state ?: MutableStateFlow(read(c.applicationContext)).also { state = it }

    fun flow(c: Context): StateFlow<RosaryState> = st(c)

    @Synchronized
    fun save(c: Context, r: RosaryState) {
        val o = JSONObject().put("day", r.day).put("n", r.n).put("goal", r.goal).put("dhikr", r.dhikr)
        c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).apply()
        st(c).value = r
    }

    private fun read(c: Context): RosaryState = try {
        val o = JSONObject(c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, "{}") ?: "{}")
        val goal = o.optInt("goal", Rosary.DEFAULT_GOAL).let { if (it > 0) it else Rosary.DEFAULT_GOAL }
        val dhikr = o.optInt("dhikr", Rosary.DEFAULT_DHIKR).let { if (it in 0 until Rosary.DHIKR_COUNT) it else Rosary.DEFAULT_DHIKR }
        RosaryState(o.optString("day", ""), o.optInt("n", 0).coerceAtLeast(0), goal, dhikr)
    } catch (e: Exception) {
        RosaryState()
    }
}

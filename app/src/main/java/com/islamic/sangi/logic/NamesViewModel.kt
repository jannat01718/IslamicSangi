package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer

/** One card of the grid: HTML `.nm` with the number, the Arabic name, the spelling and the meaning. */
data class NameCard(val i: Int, val num: String, val ar: String, val tr: String, val mean: String, val done: Boolean)

/** What the Names page shows. */
data class NamesUiState(
    val cards: List<NameCard> = emptyList(),
    /** HTML `chipF`: 0 all, 1 learned, 2 left. */
    val filter: Int = 0,
    /** "৫/৯৯ শেখা হয়েছে" (+ " · N টি দেখানো হচ্ছে" while searching). */
    val count: String = "",
    /** The Reset pill says "নিশ্চিত?" for 3 s after the first tap. */
    val confirmReset: Boolean = false,
)

/** Messages the page shows as a toast; [undo] is the "আনডু" button of the HTML toast (null = none). */
class NamesMessage(val text: String, val undo: (() -> Unit)? = null)

/** Logic of #names (HTML js/13-names-hijri-zakat.js, "99 Names": draw(), the grid / chip / reset handlers). */
class NamesViewModel(private val app: Application) : AndroidViewModel(app) {
    private val done = NamesStore.flow(app)
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(0)
    private val confirm = MutableStateFlow(false)
    private var confirmJob: Job? = null

    /** The text of the search box (kept while the user visits other pages, like the HTML input). */
    val input: StateFlow<String> get() = query

    val state: StateFlow<NamesUiState> = combine(done, query, filter, confirm) { d, q, f, c -> build(d, q, f, c) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, build(done.value, "", 0, false))

    /** One toast at a time; the screen shows it and calls [messageShown]. */
    val message = MutableStateFlow<NamesMessage?>(null)
    fun messageShown() { message.value = null }

    fun setQuery(q: String) { query.value = q }
    fun setFilter(f: Int) { filter.value = f }

    /** HTML grid click: toggle the name; the toast offers Undo. */
    fun toggle(i: Int) {
        val was = i in done.value
        NamesStore.set(app, i, !was)
        message.value = NamesMessage(if (was) "শেখার চিহ্ন সরানো হয়েছে" else "শেখা হিসেবে চিহ্নিত") { NamesStore.set(app, i, was) }
    }

    /** HTML #namesReset: nothing learned -> toast; first tap -> "নিশ্চিত?" for 3 s; second tap -> clear all. */
    fun reset() {
        if (done.value.isEmpty()) {
            message.value = NamesMessage("কোনো নাম শেখা হিসেবে চিহ্নিত নেই")
            return
        }
        if (!confirm.value) {
            confirm.value = true
            confirmJob = viewModelScope.launch {
                delay(3000)
                confirm.value = false
            }
            return
        }
        confirmJob?.cancel()
        confirm.value = false
        NamesStore.clear(app)
        message.value = NamesMessage("সব চিহ্ন মুছে ফেলা হয়েছে")
    }

    private fun build(done: Set<Int>, rawQuery: String, chip: Int, confirmReset: Boolean): NamesUiState {
        val q = bnQ(rawQuery.trim())
        val qb = bnN(q)
        val nm = NUM.matchEntire(q)?.groupValues?.get(1)?.toIntOrNull()
        val flt = if (chip != 0) chip else when {
            LEARNED.matches(q) -> 1
            LEFT.matches(q) -> 2
            else -> 0
        }
        val cards = ArrayList<NameCard>()
        NamesData.all.forEachIndexed { i, n ->
            val t = (n.tr + " " + n.mean + " " + n.ar).lowercase()
            val tb = bnN(n.trBn + n.meanBn)
            val match = when {
                flt != 0 -> {
                    if ((flt == 1) != (i in done)) false
                    else !(chip != 0 && q.isNotEmpty() && nm == null && !t.contains(q) && !tb.contains(qb))
                }
                nm != null -> nm == i + 1
                else -> !(q.isNotEmpty() && !t.contains(q) && !tb.contains(qb))
            }
            if (match) cards.add(NameCard(i, Bn.digits(i + 1), n.ar, n.trBn, n.meanBn, i in done))
        }
        val count = Bn.digits(done.size) + "/" + Bn.digits(99) + " শেখা হয়েছে" +
            (if (q.isNotEmpty()) " · " + Bn.digits(cards.size) + "টি দেখানো হচ্ছে" else "")
        return NamesUiState(cards, chip, count, confirmReset)
    }

    private companion object {
        val NUM = Regex("^(?:নাম\\s*)?(\\d+)$")
        val LEARNED = Regex("^(শেখা|learned)$")
        val LEFT = Regex("^(বাকি|অশেখা|শেখা হয়নি)$")
        val STRIP = Regex("['\\u2019\\u02BB\\u02BF`\\-\\u200c\\u200d\\s]")

        /** HTML bnQ: NFC, Bengali / Arabic-Indic / Persian digits to Latin, lower case. */
        fun bnQ(t: String): String = buildString {
            for (ch in Normalizer.normalize(t, Normalizer.Form.NFC)) {
                append(
                    when (ch) {
                        in '০'..'৯' -> '0' + (ch - '০')
                        in '٠'..'٩' -> '0' + (ch - '٠')
                        in '۰'..'۹' -> '0' + (ch - '۰')
                        else -> ch
                    },
                )
            }
        }.lowercase()

        /** HTML bnN: bnQ without apostrophes, hyphens and spaces. */
        fun bnN(t: String): String = bnQ(t).replace(STRIP, "")
    }
}

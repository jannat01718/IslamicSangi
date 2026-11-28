package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.chrono.HijrahChronology
import java.time.temporal.ChronoField

/** One row of "Upcoming Islamic Days": HTML `.item.hj-ev`. [days] 0 = today. */
data class HijriEvent(val name: String, val date: String, val days: Int, val daysText: String)

/** What the Hijri page shows (HTML paintHijri). */
data class HijriUiState(
    /** `#hjGreg`: the (shifted) civil date. */
    val greg: String = "",
    /** `#hjDay`: day of the month, "--" until it is known. */
    val day: String = "--",
    /** `#hjMonth`: "রমযান ১৪৪৮ হিজরি". */
    val month: String = "",
    /** `#hjAr`: the date in Arabic. */
    val arabic: String = "",
    /** hjSet.adj (-1, 0, +1) and hjSet.mag. */
    val adjust: Int = 0,
    val afterMaghrib: Boolean = false,
    val events: List<HijriEvent> = emptyList(),
)

/** Logic of #hijri (HTML js/13-names-hijri-zakat.js "Hijri": paintHijri, the `#hjCtl` handlers). */
class HijriViewModel(private val app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository.get(app)

    private val settings: StateFlow<PrayerSettings> =
        repo.prayer.stateIn(viewModelScope, SharingStarted.Eagerly, runBlocking { repo.prayer.first() })

    /** Every 15 s, so the date moves on at Maghrib / midnight while the page is open (HTML repaints on every show). */
    private val ticker = flow {
        while (true) {
            val n = System.currentTimeMillis()
            emit(n)
            delay(15_000 - n % 15_000)
        }
    }

    private var eventsKey: Pair<LocalDate, PrayerLocation>? = null
    private var eventsCache: List<HijriEvent> = emptyList()

    val state: StateFlow<HijriUiState> = combine(settings, ticker) { s, now -> build(s, now) }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), build(settings.value, System.currentTimeMillis()))

    /** HTML `[data-hjadj]`. */
    fun setAdjust(a: Int) { viewModelScope.launch { repo.updatePrayer { it.copy(hijriAdjust = a) } } }

    /** HTML `[data-hjmag]`. */
    fun toggleMaghrib() { viewModelScope.launch { repo.updatePrayer { it.copy(hijriAfterMaghrib = !it.hijriAfterMaghrib) } } }

    private fun build(s: PrayerSettings, now: Long): HijriUiState {
        val today = PrayerCalc.calc(s, now, 0)
        // HTML: shift = adj (+1 once Maghrib has passed, if that option is on); t0 = local civil date + shift
        val t0 = PrayerCalc.localDate(s.location, now).plusDays(PrayerCalc.hijriAdjust(s, today, now).toLong())
        val h = hijri(t0)
        val greg = Bn.WEEKDAY[t0.dayOfWeek.value - 1] + ", " + Bn.digits(t0.dayOfMonth) + " " +
            Bn.MONTH[t0.monthValue - 1] + " " + Bn.digits(t0.year)
        val key = t0 to s.location
        if (key != eventsKey) {
            eventsKey = key
            eventsCache = events(t0)
        }
        return HijriUiState(
            greg = greg,
            day = h?.let { Bn.digits(it.first) } ?: "--",
            month = h?.let { Bn.HIJRI_MONTH[it.second - 1] + " " + Bn.digits(it.third) + " হিজরি" }.orEmpty(),
            arabic = h?.let { arabicDigits(it.first) + " " + AR_MONTH[it.second - 1] + " " + arabicDigits(it.third) + " هـ" }.orEmpty(),
            adjust = s.hijriAdjust,
            afterMaghrib = s.hijriAfterMaghrib,
            events = eventsCache,
        )
    }

    /** (day, month, year) of the Umm al-Qura calendar, null if the date is outside the supported range. */
    private fun hijri(d: LocalDate): Triple<Int, Int, Int>? = try {
        val x = HijrahChronology.INSTANCE.date(d)
        Triple(x.get(ChronoField.DAY_OF_MONTH), x.get(ChronoField.MONTH_OF_YEAR), x.get(ChronoField.YEAR))
    } catch (e: Exception) {
        null
    }

    /** HTML `EV` scan: the next 400 days, the first day of each event, nearest first. */
    private fun events(t0: LocalDate): List<HijriEvent> {
        val found = ArrayList<HijriEvent>()
        val done = BooleanArray(EV.size)
        for (k in 0 until 400) {
            val d = t0.plusDays(k.toLong())
            val x = hijri(d) ?: continue
            EV.forEachIndexed { i, e ->
                if (!done[i] && x.second == e.month && x.first == e.day) {
                    done[i] = true
                    found.add(HijriEvent(e.name, PrayerUi.shortDate(d), k, Bn.digits(k)))
                }
            }
        }
        return found.sortedBy { it.days }
    }

    private fun arabicDigits(n: Int) = n.toString().map { '٠' + (it - '0') }.joinToString("")

    private companion object {
        class Ev(val name: String, val month: Int, val day: Int)

        val EV = listOf(
            Ev("হিজরি নববর্ষ", 1, 1),
            Ev("আশুরা", 1, 10),
            Ev("শবে বরাত (১৫ শা'বান)", 8, 15),
            Ev("রমযান শুরু", 9, 1),
            Ev("লাইলাতুল কদর (২৭ রমযান, সম্ভাব্য)", 9, 27),
            Ev("ঈদুল ফিতর", 10, 1),
            Ev("আরাফার দিন", 12, 9),
            Ev("ঈদুল আযহা", 12, 10),
        )
        val AR_MONTH = listOf(
            "محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
            "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة",
        )
    }
}

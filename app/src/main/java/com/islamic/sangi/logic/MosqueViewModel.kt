package com.islamic.sangi.logic

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One mosque from OpenStreetMap (HTML `items[]`). */
data class Mosque(
    val id: String,
    val lat: Double,
    val lng: Double,
    val name: String,
    val street: String,
    /** name + name:bn + name:en + mosque:type, used by the Jame / Eidgah filter. */
    val hay: String,
    val meters: Double,
)

/** One row of the list (HTML `.mq-item`). */
data class MosqueRow(val id: String, val name: String, val street: String, val distance: String)

/** A link shown after the status text ("গুগল ম্যাপে খুলুন"). */
data class MosqueStatus(val text: String = "", val link: String? = null)

/** What the map has to show. [version] changes on every repaint so the screen knows to push it to the WebView. */
data class MosqueMap(
    val version: Int = 0,
    val centerLat: Double = 0.0,
    val centerLng: Double = 0.0,
    val pins: List<Mosque> = emptyList(),
    /** HTML `map.setView([lat, lng], 15)` before the data arrives. */
    val recenter: Boolean = false,
)

data class MosqueUiState(
    val status: MosqueStatus = MosqueStatus(),
    val busy: Boolean = false,
    /** The "near me" button text changes while the location is looked up. */
    val locating: Boolean = false,
    /** Active chip query ("জামে মসজিদ" / "ঈদগাহ") or "". */
    val filter: String = "",
    /** null until the first search (list hidden, like `hidden`). */
    val rows: List<MosqueRow>? = null,
    val emptyText: String = "",
    val map: MosqueMap = MosqueMap(),
    /** Set when a list row was tapped: (id, nonce). */
    val focus: Pair<String, Int>? = null,
    val hasMap: Boolean = false,
)

/** One-shot messages shown as a toast. */
sealed interface MosqueEvent {
    data class Toast(val text: String) : MosqueEvent
    object NeedLocation : MosqueEvent
}

/** Logic of #mosque (HTML js/12-mosque.js): Nominatim (area name) + Overpass (mosques) + the list and the Leaflet map. */
class MosqueViewModel(app: Application) : AndroidViewModel(app) {
    private val _state = MutableStateFlow(MosqueUiState())
    val state: StateFlow<MosqueUiState> = _state.asStateFlow()

    private val _input = MutableStateFlow("")
    val input: StateFlow<String> = _input.asStateFlow()

    private val _event = MutableStateFlow<MosqueEvent?>(null)
    val event: StateFlow<MosqueEvent?> = _event.asStateFlow()

    private var items: List<Mosque> = emptyList()
    private var center: Pair<Double, Double>? = null
    private var mapVersion = 0
    private var focusNonce = 0
    private var job: Job? = null

    fun setInput(s: String) { _input.value = s }
    fun eventShown() { _event.value = null }

    private fun say(text: String, link: String? = null) = _state.update { it.copy(status = MosqueStatus(text, link)) }

    /** The "near me" button: the screen asks for the permission and then calls [locate]. */
    fun nearTapped(hasPermission: Boolean) {
        if (_state.value.busy || _state.value.locating) return
        if (!hasPermission) _event.value = MosqueEvent.NeedLocation else locate()
    }

    /** Permission answer from the screen when it was denied (HTML geolocation error code 1). */
    fun permissionDenied() {
        say("লোকেশনের অনুমতি দেওয়া হয়নি। এলাকার নাম লিখে খুঁজুন।", "https://www.google.com/maps/search/mosque+near+me")
    }

    fun locate() {
        if (_state.value.busy || _state.value.locating) return
        _state.update { it.copy(locating = true) }
        viewModelScope.launch {
            val fix = LocationFinder.find(getApplication(), 15_000, 60_000)
            _state.update { it.copy(locating = false) }
            if (fix == null) {
                say("লোকেশন পাওয়া যায়নি। GPS চালু আছে কিনা দেখুন।", "https://www.google.com/maps/search/mosque+near+me")
            } else {
                runAt(fix.latitude, fix.longitude)
            }
        }
    }

    /** HTML `search()`: geocode the text (Bangladesh first), then run the mosque search around the first hit. */
    fun search() {
        val q = _input.value.trim()
        if (q.isEmpty()) { _event.value = MosqueEvent.Toast("মসজিদের নাম বা এলাকা লিখুন"); return }
        if (_state.value.busy) return
        say("এলাকা খোঁজা হচ্ছে…")
        viewModelScope.launch {
            val link = "https://www.google.com/maps/search/" + URLEncoder.encode("$q mosque", "UTF-8")
            try {
                val hit = withContext(Dispatchers.IO) { geocode(q, true) ?: geocode(q, false) }
                if (hit == null) say("এই নামে কোনো জায়গা পাওয়া যায়নি।", link) else runAt(hit.first, hit.second)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                say("এলাকা খোঁজা যায়নি। ইন্টারনেট চেক করুন।", link)
            }
        }
    }

    /** HTML chip click: tap again to clear; with no search yet a chip starts the "near me" search. */
    fun toggleFilter(q: String, hasPermission: Boolean) {
        val next = if (_state.value.filter == q) "" else q
        _state.update { it.copy(filter = next) }
        if (center != null && items.isNotEmpty()) render() else if (center == null) nearTapped(hasPermission)
    }

    /** The Leaflet script could not be loaded (HTML `loadLeaflet` rejected). */
    fun mapFailed() {
        val c = center
        say(
            "ম্যাপ বা মসজিদের তথ্য আনা যায়নি। ইন্টারনেট চেক করে আবার চেষ্টা করুন।",
            if (c != null) "https://www.google.com/maps/search/mosque/@${c.first},${c.second},15z" else "https://www.google.com/maps/search/mosque+near+me",
        )
    }

    fun rowTapped(id: String) {
        _state.update { it.copy(focus = id to ++focusNonce) }
    }

    private fun runAt(lat: Double, lng: Double) {
        job?.cancel()
        job = viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            center = lat to lng
            say("মসজিদ খোঁজা হচ্ছে…")
            mapVersion++
            _state.update { it.copy(hasMap = true, map = MosqueMap(mapVersion, lat, lng, emptyList(), recenter = true)) }
            try {
                val r = withContext(Dispatchers.IO) {
                    val near = overpass(lat, lng, 2000)
                    if (near.size >= 3) near else overpass(lat, lng, 6000)
                }
                items = r
                render()
            } catch (e: CancellationException) {
                throw e // a newer search cancelled this one: do not show an error or clear its busy flag
            } catch (e: Exception) {
                say(
                    "ম্যাপ বা মসজিদের তথ্য আনা যায়নি। ইন্টারনেট চেক করে আবার চেষ্টা করুন।",
                    "https://www.google.com/maps/search/mosque/@$lat,$lng,15z",
                )
            }
            _state.update { it.copy(busy = false) }
        }
    }

    private fun render() {
        val (lat, lng) = center ?: return
        val f = _state.value.filter
        val re = FILT[f]
        val list = if (re != null) items.filter { re.containsMatchIn(it.hay) } else items
        mapVersion++
        val rows = list.map { MosqueRow(it.id, it.name, it.street, fmt(it.meters)) }
        _state.update {
            it.copy(
                rows = rows,
                emptyText = if (f.isNotEmpty()) "এই ধরনের মসজিদ পাওয়া যায়নি।" else "কাছে কোনো মসজিদ পাওয়া যায়নি।",
                map = MosqueMap(mapVersion, lat, lng, list, recenter = false),
                status = MosqueStatus(if (list.isNotEmpty()) Bn.digits(list.size) + "টি মসজিদ পাওয়া গেছে" else ""),
            )
        }
    }

    // ---------- network (HTML geocode / overpass) ----------

    private fun http(url: String, post: String? = null): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000
            c.readTimeout = 25_000
            // Nominatim / Overpass ask for an identifying User-Agent
            c.setRequestProperty("User-Agent", "IslamicSangi/0.1 (Android)")
            if (post != null) {
                c.requestMethod = "POST"
                c.doOutput = true
                c.outputStream.use { it.write(post.toByteArray()) }
            }
            if (c.responseCode !in 200..299) error("http ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    private fun geocode(q: String, bd: Boolean): Pair<Double, Double>? {
        val url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&accept-language=bn" +
            (if (bd) "&countrycodes=bd" else "") + "&q=" + URLEncoder.encode(q, "UTF-8")
        val arr = org.json.JSONArray(http(url))
        if (arr.length() == 0) return null
        val o = arr.getJSONObject(0)
        return o.getString("lat").toDouble() to o.getString("lon").toDouble()
    }

    private fun overpass(lat: Double, lng: Double, r: Int): List<Mosque> {
        val q = "[out:json][timeout:25];(nwr[\"amenity\"=\"place_of_worship\"][\"religion\"=\"muslim\"](around:$r,$lat,$lng);" +
            "nwr[\"building\"=\"mosque\"](around:$r,$lat,$lng););out tags center 100;"
        var last: Exception? = null
        for (server in OVP) {
            try {
                val json = JSONObject(http(server, "data=" + URLEncoder.encode(q, "UTF-8")))
                val els = json.optJSONArray("elements") ?: return emptyList()
                val seen = HashSet<String>()
                val out = ArrayList<Mosque>()
                for (i in 0 until els.length()) {
                    val e = els.getJSONObject(i)
                    val center = e.optJSONObject("center")
                    val la = if (e.has("lat")) e.getDouble("lat") else center?.optDouble("lat") ?: continue
                    val lo = if (e.has("lon")) e.getDouble("lon") else center?.optDouble("lon") ?: continue
                    val t = e.optJSONObject("tags") ?: JSONObject()
                    fun tag(k: String) = t.optString(k, "")
                    val id = e.optString("type") + e.optLong("id")
                    if (!seen.add(id)) continue
                    out += Mosque(
                        id = id, lat = la, lng = lo,
                        name = tag("name:bn").ifEmpty { tag("name") }.ifEmpty { tag("name:en") }.ifEmpty { "নামবিহীন মসজিদ" },
                        street = tag("addr:street").ifEmpty { tag("addr:suburb") },
                        hay = listOf(tag("name"), tag("name:bn"), tag("name:en"), tag("mosque:type")).joinToString(" "),
                        meters = distance(lat, lng, la, lo),
                    )
                }
                return out.sortedBy { it.meters }
            } catch (ex: Exception) {
                last = ex
            }
        }
        throw last ?: IllegalStateException("overpass")
    }

    companion object {
        private val OVP = listOf("https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter")
        private val FILT = mapOf(
            "জামে মসজিদ" to Regex("জামে|jame|jamia|jamae", RegexOption.IGNORE_CASE),
            "ঈদগাহ" to Regex("ঈদগাহ|ঈদগা|eidgah|idgah|eid ?gah", RegexOption.IGNORE_CASE),
        )

        /** HTML `dm`: haversine, metres. */
        fun distance(a: Double, b: Double, c: Double, d: Double): Double {
            val r = PI / 180
            val x = (c - a) * r
            val y = (d - b) * r
            val h = sin(x / 2) * sin(x / 2) + cos(a * r) * cos(c * r) * sin(y / 2) * sin(y / 2)
            return 12742000 * asin(sqrt(h))
        }

        /** HTML `fmt`: "৩৫০ মি" under 1 km, else "১.২ কিমি". */
        fun fmt(d: Double): String =
            Bn.digits(if (d < 1000) "${d.roundToInt()} মি" else String.format(java.util.Locale.US, "%.1f", d / 1000) + " কিমি")
    }
}

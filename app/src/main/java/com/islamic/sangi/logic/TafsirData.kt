package com.islamic.sangi.logic

import android.content.Context
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * The short tafsir (HTML `TAFSIR_GZ` + tfLoad): assets/tafsir/<surah>.bin = gzip of a JSON array, one string per ayah.
 * Exported from the HTML (tools/export_tafsir.py), never hand-edit: regenerate. The files are not named ".gz" because
 * the Android build tools unpack and rename assets with that ending.
 * Each surah is read once, on a background thread, and cached.
 */
object TafsirData {
    private val cache = ConcurrentHashMap<Int, List<String>>()

    /** Tafsir of surah [s] (index 0 = ayah 1). Throws if the file is missing or does not match [QuranIndex]. */
    suspend fun load(c: Context, s: Int): List<String> = cache[s] ?: withContext(Dispatchers.IO) {
        val text = GZIPInputStream(c.applicationContext.assets.open("tafsir/$s.bin"))
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
        val a = JSONArray(text)
        check(a.length() == QuranIndex.AYAHS[s - 1]) { "tafsir/$s.bin: ${a.length()} entries" }
        List(a.length()) { a.getString(it) }.also { cache[s] = it }
    }
}

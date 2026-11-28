package com.islamic.sangi.logic

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.islamic.sangi.R

/** HTML voice-search `candidates(q)`: filler words, Arabic prefixes / aliases and progressive trimming of a spoken query. */
object VoiceQuery {
    private val FILL: Set<String> = ("কোথায় আছে কি কী কিভাবে কীভাবে পড়ো পড়ুন পড় পড়ে শোনাও শোনান শুনাও দেখাও দেখান দেখি খুঁজো খুঁজুন খোঁজো " +
        "খুঁজে খুজে দাও দিন চাই চালাও করো করুন বলো বলুন সম্পর্কে নিয়ে বিষয়ে এর একটা একটি আমাকে আমার আমি প্লিজ সার্চ ওপেন").split(" ").toSet()

    private val AR_PRE = setOf("سوره", "اية", "ايه")
    private val AR_ALIAS = mapOf(
        "اية الكرسي" to "আয়াতুল কুরসি", "ايه الكرسي" to "আয়াতুল কুরসি", "الكرسي" to "আয়াতুল কুরসি", "كرسي" to "আয়াতুল কুরসি",
        "الصلاه" to "সালাত", "صلاه" to "সালাত", "الصلوه" to "সালাত",
        "الزكاه" to "যাকাত", "زكاه" to "যাকাত",
    )

    private val arMarks = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val arAlef = Regex("[\\u0622\\u0623\\u0625\\u0671]")
    private val punct = Regex("[।?!,.;:\"'\u201C\u201D\u2018\u2019]")
    private val spaces = Regex("\\s+")
    private val arabic = Regex("[\\u0600-\\u06FF]")

    /** HTML arN: Arabic letters without marks, alef and ta-marbuta / alef-maqsura folded. */
    private fun arN(t: String): String = t.replace(arMarks, "").replace(arAlef, "\u0627").replace('\u0629', '\u0647').replace('\u0649', '\u064A')

    fun candidates(q: String): List<String> {
        val out = ArrayList<String>()
        val seen = HashSet<String>()
        fun add(c: String) {
            val s = c.replace(spaces, " ").trim()
            if (s.isNotEmpty() && seen.add(s) && out.size < 9) out += s
        }
        val base = q.replace(punct, " ").replace(spaces, " ").trim()
        var words = base.split(" ")
        if (arabic.containsMatchIn(base)) {
            add(q.trim())
            AR_ALIAS[arN(base)]?.let(::add)
            words = words.filter { arN(it) !in AR_PRE }
            AR_ALIAS[arN(words.joinToString(" "))]?.let(::add)
        } else {
            words = words.filter { it !in FILL }
            add(words.joinToString(" "))
            add(q.trim())
        }
        add(words.joinToString(" "))
        for (i in 1 until words.size) add(words.take(words.size - i).joinToString(" "))
        for (i in 1 until words.size) add(words.drop(i).joinToString(" "))
        return out
    }
}

enum class VoiceMode { Idle, Live, Searching, Error }

/**
 * HTML voice sheet engine (`start` / `stop` / onresult / onerror). Android [SpeechRecognizer] instead of the browser one.
 * Needs the RECORD_AUDIO permission (the sheet asks for it). [onSubmit] gets the spoken text 450 ms after the final result.
 */
class VoiceController(private val ctx: Context, private val onSubmit: (String) -> Unit) {
    var mode by mutableStateOf(VoiceMode.Idle)
        private set
    @StringRes
    var message by mutableStateOf(R.string.vs_idle)
        private set
    /** What was heard (also what the text field shows). */
    var text by mutableStateOf("")

    var lang: String = prefs().getString("lang", "bn-BD").let { if (it == "ar-SA") "ar-SA" else "bn-BD" }
        private set

    val supported: Boolean = SpeechRecognizer.isRecognitionAvailable(ctx)

    private var rec: SpeechRecognizer? = null
    private var sent = false
    private var lastDenied = false
    private val main = Handler(Looper.getMainLooper())

    private fun prefs() = ctx.getSharedPreferences("voice_search", Context.MODE_PRIVATE)

    fun setLang(l: String) {
        lang = l
        prefs().edit().putString("lang", l).apply()
    }

    private fun set(m: VoiceMode, @StringRes msg: Int) {
        mode = m
        message = msg
    }

    fun reset() {
        stop()
        text = ""
        lastDenied = false
        if (supported) set(VoiceMode.Idle, R.string.vs_idle) else set(VoiceMode.Error, R.string.vs_nosup)
    }

    fun denied() {
        lastDenied = true
        set(VoiceMode.Error, R.string.vs_denied)
    }

    /** The person typed in the box: stop listening, keep the text. */
    fun typed() {
        if (rec != null) {
            stop()
            if (!lastDenied) set(VoiceMode.Idle, R.string.vs_idle)
        }
    }

    fun toggle() {
        if (mode == VoiceMode.Live && rec != null) rec?.stopListening() else start()
    }

    fun start() {
        if (!supported) {
            set(VoiceMode.Error, R.string.vs_nosup)
            return
        }
        stop()
        sent = false
        lastDenied = false
        val me = try { SpeechRecognizer.createSpeechRecognizer(ctx) } catch (_: Throwable) { null }
        if (me == null) {
            set(VoiceMode.Error, R.string.vs_fail)
            return
        }
        rec = me
        me.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (rec !== me) return
                text = ""
                set(VoiceMode.Live, R.string.vs_listen)
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {
                if (rec !== me) return
                val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (t.isNotEmpty()) text = t
            }

            override fun onResults(results: Bundle?) {
                if (rec !== me) return
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                if (t.isEmpty()) {
                    set(VoiceMode.Error, R.string.vs_nospeech)
                    return
                }
                text = t
                if (!sent) {
                    sent = true
                    set(VoiceMode.Searching, R.string.vs_search)
                    main.postDelayed({ if (rec === me) onSubmit(t) }, 450)
                }
            }

            override fun onError(error: Int) {
                if (rec !== me) return
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> R.string.vs_nospeech
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { lastDenied = true; R.string.vs_denied }
                    SpeechRecognizer.ERROR_AUDIO -> R.string.vs_audio
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> R.string.vs_network
                    12, 13 -> R.string.vs_lang // ERROR_LANGUAGE_NOT_SUPPORTED / ERROR_LANGUAGE_UNAVAILABLE (API 31)
                    SpeechRecognizer.ERROR_CLIENT -> return // our own cancel
                    else -> R.string.vs_fail
                }
                set(VoiceMode.Error, msg)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        try {
            me.startListening(intent)
        } catch (_: Throwable) {
            set(VoiceMode.Error, R.string.vs_fail)
        }
    }

    /** HTML stop(): abort and forget the recognizer (late callbacks of the old one are ignored). */
    fun stop() {
        val r = rec
        rec = null
        main.removeCallbacksAndMessages(null)
        if (r != null) {
            try { r.cancel() } catch (_: Throwable) {}
            try { r.destroy() } catch (_: Throwable) {}
        }
        if (mode == VoiceMode.Live || mode == VoiceMode.Searching) mode = VoiceMode.Idle
    }
}

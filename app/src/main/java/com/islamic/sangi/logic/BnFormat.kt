package com.islamic.sangi.logic

/** Bengali formatting helpers, ported from the HTML (bnD, bnT, BNWD, BNGM, BNMON). */
object Bn {
    private const val DIGITS = "০১২৩৪৫৬৭৮৯"

    /** bnD(): Latin digits to Bengali digits. */
    fun digits(s: String): String = buildString { s.forEach { append(if (it in '0'..'9') DIGITS[it - '0'] else it) } }
    fun digits(n: Int) = digits(n.toString())

    /** Day-period word from a 24h hour (bnT). */
    fun period(h24: Int): String = when {
        h24 < 4 -> "রাত"
        h24 < 6 -> "ভোর"
        h24 < 12 -> "সকাল"
        h24 < 15 -> "দুপুর"
        h24 < 18 -> "বিকাল"
        h24 < 20 -> "সন্ধ্যা"
        else -> "রাত"
    }

    /** bnT(h, m, AM/PM): e.g. 5:00 AM -> "ভোর ৫:০০". */
    fun clock(h24: Int, m: Int): String {
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return period(h24) + " " + digits("$h12:${m.toString().padStart(2, '0')}")
    }

    /** Fixed per-prayer words used on the prayer-times row (PRD). */
    val PRD = mapOf("fajr" to "ভোর", "dhuhr" to "দুপুর", "asr" to "বিকাল", "maghrib" to "সন্ধ্যা", "isha" to "রাত", "sunrise" to "সকাল")
    val PRAYER_NAME = mapOf("fajr" to "ফজর", "dhuhr" to "যোহর", "asr" to "আসর", "maghrib" to "মাগরিব", "isha" to "ইশা")

    /** java.time DayOfWeek.value 1 = Monday. */
    val WEEKDAY = listOf("সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার", "রবিবার")
    val MONTH = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর",
    )
    /** Short forms the Adhan page date line uses (BNWD / BNGM of the HTML), Monday first / January first. */
    val WEEKDAY_SHORT = listOf("সোম", "মঙ্গল", "বুধ", "বৃহস্পতি", "শুক্র", "শনি", "রবি")
    val MONTH_SHORT = listOf(
        "জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে",
    )
    val HIJRI_MONTH = listOf(
        "মুহাররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি", "জমাদিউল আউয়াল", "জমাদিউস সানি",
        "রজব", "শা'বান", "রমযান", "শাওয়াল", "জিলকদ", "জিলহজ",
    )
}

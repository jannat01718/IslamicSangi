package com.islamic.sangi.logic

import java.math.BigDecimal

/**
 * Pure Zakat maths of the HTML (js/13-names-hijri-zakat.js, "Zakat" block): the categories, the constants, parse / format
 * helpers, `readItems`, `calc` and `report`. No Android, no state: [ZakatViewModel] holds the form and calls [ZakatCalc.calc].
 */

/** HTML `CAT` entry: [kind] m money, g gold, s silver, d debt, p prices. */
data class ZakatCat(val key: String, val title: String, val kind: Char, val hint: String)

/** One gold item (HTML `.zk-itm[data-kind=gold]`): [unit] "g" or "b" (bhori), [karat] "24" / "22" / "21" / "18" / "c" (custom: [kc]). Texts are raw field text. */
data class GoldItem(val desc: String = "", val w: String = "", val unit: String = "b", val karat: String = "22", val kc: String = "")

/** One silver item (HTML `.zk-itm[data-kind=silver]`): [pc] is the purity percent text ("" = 100). */
data class SilverItem(val w: String = "", val unit: String = "b", val pc: String = "")

/** Everything the user typed on #zakat. [money] is keyed by the `m` / `d` category keys (cash, bank, stock, owed, shares, crypto, other, debt). */
data class ZakatForm(
    val money: Map<String, String> = emptyMap(),
    val gold: List<GoldItem> = listOf(GoldItem()),
    val silver: List<SilverItem> = listOf(SilverItem()),
    /** HTML `ST.pu`: "b" price per bhori, "g" price per gram. */
    val pu: String = "b",
    /** HTML `ST.std`: "" none, "gold", "silver". */
    val std: String = "",
    /** HTML `ST.gp` / `ST.sp`: raw price text. */
    val gp: String = "",
    val sp: String = "",
)

/** Per-item output of `readItems`: [pureText] is the small line under the item ("" when the pure weight is 0). */
data class ZakatItemOut(val pure: Double, val pureText: String)

/** Output of `readItems`: total pure grams, the report rows ([txt] / [desc]) and one [ZakatItemOut] per form item. */
data class ZakatItems(val pure: Double, val rows: List<ZakatItemRow>, val items: List<ZakatItemOut>)

data class ZakatItemRow(val txt: String, val desc: String)

/** HTML `calc()` result `r`. Texts are ready to show. [rowValue] = HTML `[data-v=key]` text of each category row. */
data class ZakatResult(
    val line: Map<String, Double>,
    val assets: Double,
    val debts: Double,
    val net: Double,
    val nis: Double,
    val nG: Double,
    val nS: Double,
    val sd: String,
    val gp: Double,
    val sp: Double,
    val pu: String,
    val gold: ZakatItems,
    val silver: ZakatItems,
    val rowValue: Map<String, String>,
    val assetsText: String,
    val debtsText: String,
    val netText: String,
    val nisabTop: String,
    val nisabSub: String,
)

/** One row of the report's "হিসাবের বিবরণ" list (HTML `.item` with number, title, optional `.zk-sub`, value). */
data class ZakatReportRow(val num: String, val title: String, val sub: String, val value: String)

/** HTML `cur` (report data): [saved] is HTML `cur.saved`. */
data class ZakatReport(
    val due: Double,
    val r: ZakatResult,
    val date: String,
    val saved: Boolean = false,
) {
    /** HTML: `ok = r.nis > 0`. */
    val ok: Boolean get() = r.nis > 0
    val diff: Double get() = r.net - r.nis

    /** HTML `pct` of `.zk-bar span` (0..100). */
    val barPct: Double get() = if (ok) minOf(100.0, r.net / (r.nis * 2) * 100) else 0.0

    val dueText: String get() = ZakatCalc.fm(due)

    /** Second line of the green banner. */
    val bannerSub: String
        get() = if (due > 0) "২.৫% × " + ZakatCalc.fm(r.net)
        else if (r.net > 0) "নিট সম্পদ নিসাবের নিচে, তাই যাকাত ফরজ নয়"
        else "ঋণ বাদ দিয়ে কোনো যাকাতযোগ্য সম্পদ নেই"

    /** The line under the bar: "নিসাবের চেয়ে X বেশি।" / "কম।". */
    val diffText: String get() = "নিসাবের চেয়ে " + ZakatCalc.fm(Math.abs(diff)) + (if (diff >= 0) " বেশি।" else " কম।")

    /** Shown when the nisab could not be checked and the net is > 0; "" otherwise. */
    val unverifiedNote: String
        get() = if (!ok && r.net > 0) "নিসাব যাচাই করা হয়নি। স্বর্ণ বা রূপার মানদণ্ড ও দাম দিলে নিসাবের সাথে মিলিয়ে দেখা হবে; এখানে নিট সম্পদের ২.৫% দেখানো হয়েছে।" else ""

    val nisabRowTitle: String get() = "নিসাব · " + ZakatCalc.stdName(r.sd) + " মানদণ্ড"

    /** Rows of "হিসাবের বিবরণ": every asset category with a value > 0. */
    val rows: List<ZakatReportRow>
        get() {
            var n = 0
            return ZakatCalc.CAT.filter { it.kind != 'd' && it.kind != 'p' && (r.line[it.key] ?: 0.0) > 0 }.map { c ->
                val set = if (c.kind == 'g') r.gold else if (c.kind == 's') r.silver else null
                val sub = set?.let {
                    it.rows.joinToString(" + ") { x -> (if (x.desc.isNotEmpty()) x.desc + " · " else "") + x.txt } +
                        " = " + ZakatCalc.gm(it.pure) + " খাঁটি"
                } ?: ""
                ZakatReportRow(Bn.digits(++n), c.title, sub, ZakatCalc.fm(r.line.getValue(c.key)))
            }
        }

    /** The "ব্যবহৃত দাম" card footer line. */
    val priceFooter: String
        get() = "মানদণ্ড: " + (if (r.sd == "gold") "স্বর্ণ" else if (r.sd == "silver") "রূপা" else "বাছাই করা হয়নি") + " · হার ২.৫% · বর্তমান বাজারমূল্য"

    /** HTML for the PDF button: the HTML prints the result page black on white (`@media print`); this is the same content as a small page for Android's print / save-as-PDF. */
    val printHtml: String
        get() {
            fun e(t: String) = t.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            fun row(t: String, v: String) = "<div class=\"row\"><span>" + e(t) + "</span><b>" + e(v) + "</b></div>"
            val sb = StringBuilder()
            sb.append("<html><head><meta charset=\"utf-8\"><style>")
            sb.append("body{font-family:sans-serif;color:#000;background:#fff;margin:20px}h1{font-size:18px;margin:0}h3{font-size:16px;margin:0 0 6px}")
            sb.append(".due{font-size:32px;font-weight:700;margin:6px 0}.box{border:1px solid #000;border-radius:8px;padding:12px;margin:12px 0;break-inside:avoid}")
            sb.append(".row{display:flex;justify-content:space-between;gap:12px;padding:4px 0}.tot{border-top:1px solid #000;margin-top:6px;padding-top:8px;font-weight:700}")
            sb.append("small{display:block;font-size:12px;margin-top:4px}</style></head><body>")
            sb.append("<div class=\"box\"><h1>প্রদেয় যাকাত</h1><div class=\"due\">").append(e(dueText)).append("</div><small>")
            sb.append(e(bannerSub)).append("</small><small>").append(e(date)).append("</small></div>")
            sb.append("<div class=\"box\">").append(row("আপনার নিট সম্পদ", ZakatCalc.fm(r.net)))
            if (ok) sb.append(row(nisabRowTitle, ZakatCalc.fm(r.nis))).append("<small>").append(e(diffText)).append("</small>")
            else if (unverifiedNote.isNotEmpty()) sb.append("<small>").append(e(unverifiedNote)).append("</small>")
            sb.append("</div><div class=\"box\"><h3>হিসাবের বিবরণ</h3>")
            rows.forEach { x ->
                sb.append(row(x.num + ". " + x.title, x.value))
                if (x.sub.isNotEmpty()) sb.append("<small>").append(e(x.sub)).append("</small>")
            }
            sb.append(row("মোট সম্পদ", ZakatCalc.fm(r.assets))).append(row("বাদ: ঋণ", "− " + ZakatCalc.fm(r.debts)))
            sb.append("<div class=\"row tot\"><span>নিট যাকাতযোগ্য সম্পদ</span><b>").append(e(ZakatCalc.fm(r.net))).append("</b></div></div>")
            sb.append("<div class=\"box\"><h3>ব্যবহৃত দাম</h3>")
            sb.append(row("স্বর্ণ (২৪ক) প্রতি ভরি", ZakatCalc.priceText(r.gp))).append(row("রূপা প্রতি ভরি", ZakatCalc.priceText(r.sp)))
            if (r.nG != 0.0) sb.append(row("স্বর্ণের নিসাব (৭.৫ ভরি)", ZakatCalc.fm(r.nG)))
            if (r.nS != 0.0) sb.append(row("রূপার নিসাব (৫২.৫ ভরি)", ZakatCalc.fm(r.nS)))
            sb.append("<small>").append(e(priceFooter)).append("</small></div></body></html>")
            return sb.toString()
        }

    /** HTML share text. */
    val shareText: String
        get() = "যাকাত হিসাব · " + date + "\nপ্রদেয় যাকাত: " + ZakatCalc.fm(due) + "\nনিট সম্পদ: " + ZakatCalc.fm(r.net) +
            (if (r.nis > 0) "\nনিসাব: " + ZakatCalc.fm(r.nis) else "")
}

object ZakatCalc {
    val CAT = listOf(
        ZakatCat("cash", "নগদ টাকা", 'm', "হাতে, ওয়ালেটে বা অন্যের কাছে রাখা নগদ টাকা।"),
        ZakatCat("bank", "ব্যাংক ব্যালেন্স", 'm', "সঞ্চয়, চলতি ও এফডিআর হিসাবের মোট জমা।"),
        ZakatCat("gold", "স্বর্ণ", 'g', "গয়না, কয়েন ও বার। ওজন ও ক্যারেট দিন — খাঁটি স্বর্ণ আমরা হিসাব করব।"),
        ZakatCat("silver", "রূপা", 's', "রূপার গয়না, কয়েন, বাসনপত্র ও বার।"),
        ZakatCat("stock", "ব্যবসার পণ্য", 'm', "বিক্রির জন্য রাখা পণ্যের বর্তমান বাজারমূল্য।"),
        ZakatCat("owed", "পাওনা টাকা", 'm', "যে ঋণ ফেরত পাওয়ার আশা আছে।"),
        ZakatCat("shares", "শেয়ার ও ফান্ড", 'm', "শেয়ার ও মিউচুয়াল ফান্ডের বর্তমান মূল্য।"),
        ZakatCat("crypto", "ক্রিপ্টো", 'm', "ক্রিপ্টোকারেন্সির বর্তমান বাজারমূল্য।"),
        ZakatCat("other", "অন্যান্য সম্পদ", 'm', "যাকাতযোগ্য অন্য কোনো সম্পদ।"),
        ZakatCat("debt", "ঋণ ও বিল", 'd', "এখনই পরিশোধযোগ্য ঋণ ও বিল।"),
        ZakatCat("price", "দাম ও নিসাব", 'p', "স্বর্ণ ও রূপার আজকের দাম দিন। একবার দিলে মনে থাকবে।"),
    )

    const val TOLA = 11.664 // 1 bhori = 11.664 g
    const val NS = 612.36 // 52.5 bhori of silver
    const val NG = 87.48 // 7.5 bhori of gold
    const val RATE = 0.025

    /** HTML `r2`: JS `Math.round(v * 100) / 100` (half rounds up). */
    fun r2(v: Double): Double = Math.floor(v * 100 + 0.5) / 100

    /** JS number to text without exponent: 11.5 -> "11.5", 5.0 -> "5". */
    private fun plain(d: Double): String = BigDecimal.valueOf(d).stripTrailingZeros().toPlainString()

    /** JS `toLocaleString("en-IN", { maximumFractionDigits: 2 })` of an already rounded value (Indian grouping 12,34,567). */
    private fun inr(v: Double): String {
        val s = plain(r2(v))
        val neg = s.startsWith("-")
        val u = if (neg) s.substring(1) else s
        val dot = u.indexOf('.')
        val ip = if (dot < 0) u else u.substring(0, dot)
        val fp = if (dot < 0) "" else u.substring(dot)
        val g = if (ip.length <= 3) ip else {
            val head = ip.substring(0, ip.length - 3)
            val tail = ip.substring(ip.length - 3)
            head.reversed().chunked(2).joinToString(",").reversed() + "," + tail
        }
        return (if (neg) "-" else "") + g + fp
    }

    /** HTML `FM`: "১,২৩,৪৫৬.৭৮ টাকা". */
    fun fm(v: Double): String = Bn.digits(inr(v)) + " টাকা"

    /** HTML `GM`. */
    fun gm(v: Double): String = Bn.digits(inr(v)) + " গ্রাম"

    /** HTML `bnD(r2(x))`. */
    private fun bn2(v: Double): String = Bn.digits(plain(r2(v)))

    /** HTML `std()`. */
    fun stdName(b: String): String = if (b == "gold") "স্বর্ণের" else "রূপার"

    private val FLOAT = Regex("^\\s*[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?")

    /** HTML `parse`: Bengali digits and commas allowed, JS `parseFloat` rules (leading number), never below 0, NaN gives 0. */
    fun parse(v: String): Double {
        val t = buildString {
            v.forEach { c ->
                val i = "০১২৩৪৫৬৭৮৯".indexOf(c)
                if (i >= 0) append(('0' + i)) else if (c != ',' && c != '،') append(c)
            }
        }
        val m = FLOAT.find(t) ?: return 0.0
        val d = m.value.trim().toDoubleOrNull() ?: return 0.0
        return if (d.isNaN() || d.isInfinite()) 0.0 else maxOf(0.0, d)
    }

    private fun pureLine(pure: Double, kind: String) =
        if (pure != 0.0) gm(pure) + " খাঁটি " + kind + " (" + bn2(pure / TOLA) + " ভরি)" else ""

    private fun grams(w: Double, unit: String) = w * (if (unit == "b") TOLA else 1.0)

    private fun unitText(unit: String) = if (unit == "b") " ভরি" else " গ্রাম"

    fun readGold(items: List<GoldItem>): ZakatItems {
        var total = 0.0
        val rows = ArrayList<ZakatItemRow>()
        val outs = items.map { it0 ->
            val w = parse(it0.w)
            val g = grams(w, it0.unit)
            val k = if (it0.karat == "c") minOf(24.0, parse(it0.kc)) else it0.karat.toDoubleOrNull() ?: 0.0
            val pure = g * (k / 24)
            total += pure
            if (w > 0) rows.add(ZakatItemRow(bn2(w) + unitText(it0.unit) + " · " + bn2(k) + " ক্যারেট", it0.desc.trim()))
            ZakatItemOut(pure, pureLine(pure, "স্বর্ণ"))
        }
        return ZakatItems(total, rows, outs)
    }

    fun readSilver(items: List<SilverItem>): ZakatItems {
        var total = 0.0
        val rows = ArrayList<ZakatItemRow>()
        val outs = items.map { it0 ->
            val w = parse(it0.w)
            val g = grams(w, it0.unit)
            val raw = it0.pc.trim()
            val pc = if (raw == "") 100.0 else minOf(100.0, parse(raw))
            val pure = g * (pc / 100)
            total += pure
            if (w > 0) rows.add(ZakatItemRow(bn2(w) + unitText(it0.unit) + " · " + bn2(pc) + "%", ""))
            ZakatItemOut(pure, pureLine(pure, "রূপা"))
        }
        return ZakatItems(total, rows, outs)
    }

    /** HTML `calc()`. */
    fun calc(f: ZakatForm): ZakatResult {
        val pu = if (f.pu == "") "b" else f.pu
        val sd = f.std
        val div = if (pu == "b") TOLA else 1.0
        val gp = parse(f.gp) / div
        val sp = parse(f.sp) / div
        val gold = readGold(f.gold)
        val silver = readSilver(f.silver)
        val line = LinkedHashMap<String, Double>()
        val shownText = LinkedHashMap<String, String>()
        var assets = 0.0
        for (c in CAT) {
            if (c.kind == 'p') continue
            val v = when (c.kind) {
                'g' -> gold.pure * gp
                's' -> silver.pure * sp
                else -> parse(f.money[c.key].orEmpty())
            }
            line[c.key] = v
            if (c.kind != 'd') assets += v
            val shown = when (c.kind) { 'g' -> gold.pure; 's' -> silver.pure; else -> 0.0 }
            shownText[c.key] = if (v != 0.0) fm(v) else if (shown != 0.0) gm(shown) else ""
        }
        val debts = line["debt"] ?: 0.0
        val net = maxOf(assets - debts, 0.0)
        val nG = if (gp > 0) NG * gp else 0.0
        val nS = if (sp > 0) NS * sp else 0.0
        val nis = if (sd == "gold") nG else if (sd == "silver") nS else 0.0
        val sub = if (sd != "") {
            stdName(sd) + " মানদণ্ড (" + (if (sd == "gold") "৭.৫ ভরি" else "৫২.৫ ভরি") + ")" + (if (nis != 0.0) "" else " · নিসাব জানতে দাম লিখুন")
        } else "নিসাব মিলিয়ে দেখতে মানদণ্ড বেছে নিন"
        return ZakatResult(
            line, assets, debts, net, nis, nG, nS, sd, gp, sp, pu, gold, silver, shownText,
            fm(assets), fm(debts), fm(net),
            "নিসাব: " + (if (nis != 0.0) fm(nis) else "—"), sub,
        )
    }

    /** HTML `report(r)`: the due amount and the report. [date] is the Hijri date line (HTML `hijri()`). */
    fun report(r: ZakatResult, date: String): ZakatReport {
        val ok = r.nis > 0
        val due = if (!ok || r.net >= r.nis) r.net * RATE else 0.0
        return ZakatReport(due, r, date)
    }

    /** HTML price-row texts of the report's "ব্যবহৃত দাম" card (bhori price, 0 gives "—"). */
    fun priceText(perGram: Double): String = if (perGram != 0.0) fm(perGram * TOLA) else "—"
}

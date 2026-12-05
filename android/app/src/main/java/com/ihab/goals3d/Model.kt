package com.ihab.goals3d

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

data class Entry(val id: String, val date: String, val amount: Double, val note: String) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("date", date).put("amount", amount).put("note", note)

    companion object {
        fun from(o: JSONObject) = Entry(
            id = o.optString("id"),
            date = o.optString("date"),
            amount = o.optDouble("amount", 0.0).let { if (it.isNaN()) 0.0 else it },
            note = o.optString("note", "")
        )
    }
}

data class Settings(
    val mon: Double = 3000.0,
    val saved0: Double = 26000.0,
    val wed: Double = 59000.0,
    val house: Double = 90000.0,
    val shopEGP: Double = 700000.0,
    val rate: Double = 14.8,
    val pct: Double = 0.0,
    val day: Int = 1,
    val hr: Int = 10,
    val remOn: Boolean = false,
    val api: String = ""
) {
    /** Settings shared with the Google Sheet (same keys as the web version). */
    fun sharedJson(): JSONObject = JSONObject()
        .put("mon", mon).put("saved0", saved0).put("wed", wed).put("house", house)
        .put("shopEGP", shopEGP).put("rate", rate).put("pct", pct).put("day", day).put("hr", hr)

    fun toJson(): JSONObject = sharedJson().put("remOn", remOn).put("api", api)

    /** Merge values from a JSON object (sheet, backup or old app), keeping anything missing. */
    fun merge(o: JSONObject, keepLocal: Boolean = false): Settings {
        fun d(k: String, v: Double) = if (o.has(k)) o.optDouble(k, v).let { if (it.isNaN()) v else it } else v
        fun i(k: String, v: Int) = if (o.has(k)) o.optDouble(k, v.toDouble()).toInt() else v
        return copy(
            mon = d("mon", mon), saved0 = d("saved0", saved0), wed = d("wed", wed), house = d("house", house),
            shopEGP = d("shopEGP", shopEGP), rate = d("rate", rate).coerceAtLeast(0.1), pct = d("pct", pct),
            day = i("day", day).coerceIn(1, 31), hr = i("hr", hr).coerceIn(0, 23),
            remOn = if (keepLocal) remOn else o.optBoolean("remOn", remOn),
            api = if (keepLocal) api else o.optString("api", api)
        )
    }
}

data class Pending(val action: String, val entry: Entry) {
    fun toJson(): JSONObject = JSONObject().put("action", action).put("entry", entry.toJson())

    companion object {
        fun from(o: JSONObject) = Pending(o.optString("action"), Entry.from(o.optJSONObject("entry") ?: JSONObject()))
    }
}

data class AppState(
    val set: Settings = Settings(),
    val entries: List<Entry> = emptyList(),
    val queue: List<Pending> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject()
        .put("set", set.toJson())
        .put("entries", JSONArray().apply { entries.forEach { put(it.toJson()) } })
        .put("queue", JSONArray().apply { queue.forEach { put(it.toJson()) } })

    companion object {
        fun from(o: JSONObject): AppState {
            val set = Settings().merge(o.optJSONObject("set") ?: JSONObject())
            val es = o.optJSONArray("entries") ?: JSONArray()
            val qs = o.optJSONArray("queue") ?: JSONArray()
            return AppState(
                set,
                (0 until es.length()).mapNotNull { es.optJSONObject(it)?.let(Entry::from) }.filter { it.id.isNotEmpty() },
                (0 until qs.length()).mapNotNull { qs.optJSONObject(it)?.let(Pending::from) }
            )
        }
    }
}

// ---------------- Goals math (same rules as the web version) ----------------

data class Goal(val emoji: String, val name: String)

val GOALS = listOf(Goal("💍", "الجواز"), Goal("🏠", "البيت"), Goal("👓", "المحل"))

val STAGES = listOf(
    listOf(0.0 to "لسه بنبدأ", 0.3 to "بنجمع للشبكة", 0.7 to "قربنا جداً", 1.0 to "💍 الخاتم جاهز!"),
    listOf(0.0 to "الأرض فاضية", 0.05 to "🧱 الأساس", 0.25 to "الدور الأرضي", 0.45 to "الدور التاني", 0.65 to "السقف", 0.85 to "شبابيك وأبواب", 1.0 to "🎉 البيت جاهز للسكن!"),
    listOf(0.0 to "لسه بنبدأ", 0.05 to "الأرضية", 0.2 to "الحيطة", 0.35 to "الواجهة", 0.5 to "الرفوف", 0.7 to "الماكينة والكاونتر", 0.9 to "اليافطة", 1.0 to "🎉 المحل جاهز للافتتاح!")
)

fun stageText(goal: Int, p: Double): String = STAGES[goal].lastOrNull { p >= it.first }?.second ?: ""

object Calc {
    fun costs(s: Settings) = doubleArrayOf(s.wed, s.house, s.shopEGP / s.rate)

    private fun pour(fill: DoubleArray, c: DoubleArray, amount: Double) {
        var amt = amount
        for (i in 0 until 3) {
            if (amt <= 0) break
            val t = minOf(maxOf(0.0, c[i] - fill[i]), amt)
            fill[i] += t; amt -= t
        }
        if (amt > 0) fill[2] += amt
    }

    private fun shopShare(fill: DoubleArray, c: DoubleArray, amount: Double, pct: Double) =
        if (fill[0] >= c[0] && fill[1] >= c[1]) 0.0 else amount * pct / 100.0

    fun sorted(st: AppState) = st.entries.sortedBy { it.date }

    fun alloc(st: AppState): DoubleArray {
        val c = costs(st.set)
        val fill = DoubleArray(3)
        pour(fill, c, st.set.saved0)
        for (e in sorted(st)) {
            val sp = shopShare(fill, c, e.amount, st.set.pct)
            fill[2] += sp
            pour(fill, c, e.amount - sp)
        }
        return fill
    }

    /** Months from now until each goal is reached (0 = done, null = never / not computed). */
    fun eta(st: AppState): Array<Int?> {
        val c = costs(st.set)
        val f = alloc(st)
        val eta = arrayOfNulls<Int>(3)
        for (i in 0 until 3) if (f[i] >= c[i]) eta[i] = 0
        val m = st.set.mon
        if (m <= 0) return eta
        val sim = f.copyOf()
        var k = 1
        while (k <= 360 && eta.any { it == null }) {
            val sp = shopShare(sim, c, m, st.set.pct)
            sim[2] += sp
            pour(sim, c, m - sp)
            for (i in 0 until 3) if (eta[i] == null && sim[i] >= c[i]) eta[i] = k
            k++
        }
        return eta
    }

    fun current(st: AppState): Int {
        val c = costs(st.set)
        val f = alloc(st)
        for (i in 0 until 3) if (f[i] < c[i]) return i
        return 2
    }

    fun total(st: AppState) = st.set.saved0 + st.entries.sumOf { it.amount }
}

// ---------------- Arabic formatting ----------------

private const val AR = "٠١٢٣٤٥٦٧٨٩"
val MONTHS = listOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

fun ar(s: Any): String = s.toString().map { if (it in '0'..'9') AR[it - '0'] else it }.joinToString("")

fun fmt(n: Double): String = ar(String.format(Locale.US, "%,d", Math.round(n)))

fun monName(c: Calendar) = MONTHS[c.get(Calendar.MONTH)] + " " + ar(c.get(Calendar.YEAR))

fun etaText(k: Int?): String = when (k) {
    null -> "مش محسوب"
    0 -> "✅ خلص"
    else -> monName(Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, k) })
}

fun todayIso(): String {
    val c = Calendar.getInstance()
    return String.format(Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

fun monthOf(iso: String): String {
    val p = iso.split("-")
    val m = p.getOrNull(1)?.toIntOrNull() ?: return ""
    return MONTHS.getOrElse(m - 1) { "" } + " " + ar(p[0])
}

/** "2026-11-27" -> "٢٧ نوفمبر ٢٠٢٦" */
fun dayText(iso: String): String {
    val p = iso.split("-")
    val d = p.getOrNull(2)?.toIntOrNull() ?: return ar(iso)
    val m = p.getOrNull(1)?.toIntOrNull() ?: return ar(iso)
    return ar(d) + " " + MONTHS.getOrElse(m - 1) { "" } + " " + ar(p[0])
}

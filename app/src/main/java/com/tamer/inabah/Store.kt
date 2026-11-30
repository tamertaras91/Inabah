package com.tamer.inabah

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

/** Settings and the daily log, kept on the phone. */
class Store(ctx: Context) {
    private val s = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val l = ctx.getSharedPreferences("log", Context.MODE_PRIVATE)

    var lat: Double
        get() = s.getFloat("lat", 54.5973f).toDouble()
        set(v) { s.edit().putFloat("lat", v.toFloat()).commit() }

    var lng: Double
        get() = s.getFloat("lng", -5.9301f).toDouble()
        set(v) { s.edit().putFloat("lng", v.toFloat()).commit() }

    var dhikrStart: Int
        get() = s.getInt("dstart", 9)
        set(v) { s.edit().putInt("dstart", v).commit() }

    var dhikrEnd: Int
        get() = s.getInt("dend", 22)
        set(v) { s.edit().putInt("dend", v).commit() }

    /** A time the user typed for this reminder ("HH:mm"), or null for automatic. */
    fun manual(id: String): String? = s.getString("t_$id", null)?.takeIf { it.isNotBlank() }

    fun setManual(id: String, v: String?) {
        val e = s.edit()
        if (v.isNullOrBlank()) e.remove("t_$id") else e.putString("t_$id", v.trim())
        e.commit()
    }

    /** Rotates through a list (dhikr / dua) one step each call. */
    fun nextIndex(key: String, size: Int): Int {
        val i = s.getInt("idx_$key", 0) % size
        s.edit().putInt("idx_$key", (i + 1) % size).commit()
        return i
    }

    fun day(date: LocalDate): JSONObject =
        try { JSONObject(l.getString(date.toString(), "{}") ?: "{}") } catch (e: Exception) { JSONObject() }

    private fun save(date: LocalDate, o: JSONObject) {
        l.edit().putString(date.toString(), o.toString()).commit()
    }

    /** "done", "skip" or null. */
    fun status(date: LocalDate, id: String): String? = day(date).optString(id, "").ifEmpty { null }

    fun setStatus(date: LocalDate, id: String, st: String?) {
        val o = day(date)
        if (st == null) o.remove(id) else o.put(id, st)
        save(date, o)
    }

    fun incr(date: LocalDate, key: String) {
        val o = day(date)
        o.put(key, o.optInt(key, 0) + 1)
        save(date, o)
    }

    fun count(date: LocalDate, key: String) = day(date).optInt(key, 0)

    fun allDays(): Map<String, String> = l.all.mapValues { it.value.toString() }.toSortedMap()
}

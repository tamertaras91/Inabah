package com.tamer.inabah

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/**
 * Prayer times worked out on the phone (no internet), using the standard
 * astronomical formulas: Fajr 18°, Isha 17°, Asr (Shafi'i), and the
 * "angle-based" rule for high latitudes like the UK in summer.
 * Any time can be overridden by hand in Settings.
 */
object PrayerCalc {
    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI
    private fun dsin(d: Double) = sin(rad(d))
    private fun dcos(d: Double) = cos(rad(d))
    private fun dtan(d: Double) = tan(rad(d))
    private fun dasin(x: Double) = deg(asin(x))
    private fun dacos(x: Double) = if (x < -1.0 || x > 1.0) Double.NaN else deg(acos(x))
    private fun datan2(y: Double, x: Double) = deg(atan2(y, x))
    private fun dacot(x: Double) = deg(atan(1.0 / x))
    private fun fix(a: Double, b: Double): Double {
        val x = a - b * floor(a / b)
        return if (x < 0) x + b else x
    }

    private fun julian(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) { y -= 1; m += 12 }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    fun times(date: LocalDate, lat: Double, lng: Double, zone: ZoneId = ZoneId.systemDefault()): Map<String, LocalTime> {
        val jd0 = julian(date.year, date.monthValue, date.dayOfMonth) - lng / (15.0 * 24.0)

        fun sun(jd: Double): Pair<Double, Double> {
            val d = jd - 2451545.0
            val g = fix(357.529 + 0.98560028 * d, 360.0)
            val q = fix(280.459 + 0.98564736 * d, 360.0)
            val l = fix(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g), 360.0)
            val e = 23.439 - 0.00000036 * d
            val ra = datan2(dcos(e) * dsin(l), dcos(l)) / 15.0
            val eqt = q / 15.0 - fix(ra, 24.0)
            val decl = dasin(dsin(e) * dsin(l))
            return Pair(decl, eqt)
        }

        fun midDay(t: Double) = fix(12 - sun(jd0 + t).second, 24.0)

        fun angleTime(angle: Double, t: Double, ccw: Boolean): Double {
            val decl = sun(jd0 + t).first
            val noon = midDay(t)
            val x = (-dsin(angle) - dsin(decl) * dsin(lat)) / (dcos(decl) * dcos(lat))
            val tt = dacos(x) / 15.0
            return noon + if (ccw) -tt else tt
        }

        fun asrTime(factor: Double, t: Double): Double {
            val decl = sun(jd0 + t).first
            val angle = -dacot(factor + dtan(abs(lat - decl)))
            return angleTime(angle, t, false)
        }

        val dflt = doubleArrayOf(5.0, 6.0, 12.0, 13.0, 18.0, 18.0)
        var t = dflt.copyOf()
        repeat(2) {
            val p = DoubleArray(6) { i -> (if (t[i].isNaN()) dflt[i] else t[i]) / 24.0 }
            t = doubleArrayOf(
                angleTime(18.0, p[0], true),   // fajr
                angleTime(0.833, p[1], true),  // sunrise
                midDay(p[2]),                  // dhuhr
                asrTime(1.0, p[3]),            // asr
                angleTime(0.833, p[4], false), // maghrib (sunset)
                angleTime(17.0, p[5], false),  // isha
            )
        }

        val tz = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        for (i in t.indices) t[i] += tz - lng / 15.0

        val night = fix(t[1] - t[4], 24.0)
        val fajrPortion = 18.0 / 60.0 * night
        if (t[0].isNaN() || fix(t[1] - t[0], 24.0) > fajrPortion) t[0] = t[1] - fajrPortion
        val ishaPortion = 17.0 / 60.0 * night
        if (t[5].isNaN() || fix(t[5] - t[4], 24.0) > ishaPortion) t[5] = t[4] + ishaPortion

        fun toTime(h: Double): LocalTime {
            val m = ceil(fix(h, 24.0) * 60.0).toInt() % 1440
            return LocalTime.of(m / 60, m % 60)
        }

        val keys = listOf("fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha")
        return keys.indices.associate { keys[it] to toTime(t[it]) }
    }
}

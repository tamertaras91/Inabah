package com.tamer.inabah

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object Scheduler {
    private val hm = Regex("""^\s*(\d{1,2}):(\d{2})\s*$""")

    fun parseHm(s: String?): LocalTime? {
        val m = hm.matchEntire(s ?: return null) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].toInt()
        if (h > 23 || min > 59) return null
        return LocalTime.of(h, min)
    }

    /** The time of [a] on [d]. A time typed by hand wins over the automatic one. */
    fun anchorTime(store: Store, a: Anchor, d: LocalDate, useManual: Boolean = true): LocalDateTime {
        if (useManual) parseHm(store.manual(a.id))?.let { return d.atTime(it) }
        return when (val r = a.rule) {
            is Rule.Fixed -> d.atTime(r.h, r.m)
            is Rule.Prayer -> {
                // If the prayer itself was set by hand, follow that (e.g. "1 hour before Fajr").
                val base = parseHm(store.manual(r.key))
                    ?: PrayerCalc.times(d, store.lat, store.lng).getValue(r.key)
                d.atTime(base).plusMinutes(r.offsetMin.toLong())
            }
        }
    }

    private fun nextSlot(now: LocalDateTime, start: Int, end: Int, step: Int): LocalDateTime? {
        for (dayOff in 0L..1L) {
            val d = now.toLocalDate().plusDays(dayOff)
            var h = start
            while (h <= end && h <= 23) {
                val t = d.atTime(h, 0)
                if (t.isAfter(now)) return t
                h += step
            }
        }
        return null
    }

    fun scheduleAll(ctx: Context) {
        val store = Store(ctx)
        val now = LocalDateTime.now()
        val today = LocalDate.now()

        Plan.anchors.forEachIndexed { i, a ->
            var d = today
            var t = anchorTime(store, a, d)
            if (!t.isAfter(now)) {
                d = today.plusDays(1)
                t = anchorTime(store, a, d)
            }
            set(
                ctx, 100 + i, t,
                Intent(ctx, AlarmReceiver::class.java)
                    .putExtra("type", "anchor")
                    .putExtra("anchor", a.id)
                    .putExtra("date", d.toString())
            )
        }

        nextSlot(now, store.dhikrStart, store.dhikrEnd, 1)?.let {
            set(ctx, 300, it, Intent(ctx, AlarmReceiver::class.java).putExtra("type", "dhikr"))
        }
        nextSlot(now, store.dhikrStart, store.dhikrEnd, 3)?.let {
            set(ctx, 301, it, Intent(ctx, AlarmReceiver::class.java).putExtra("type", "dua"))
        }
        set(ctx, 302, today.plusDays(1).atTime(0, 5), Intent(ctx, AlarmReceiver::class.java).putExtra("type", "resched"))
    }

    fun set(ctx: Context, code: Int, t: LocalDateTime, intent: Intent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            ctx, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val ms = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
}

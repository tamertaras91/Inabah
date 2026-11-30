package com.tamer.inabah

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate
import java.time.LocalDateTime

/** Fires at each reminder time. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val store = Store(ctx)
        when (val type = i.getStringExtra("type")) {
            "anchor", "item" -> {
                val anchor = i.getStringExtra("anchor") ?: return
                val date = LocalDate.parse(i.getStringExtra("date") ?: return)
                Notifier.showNext(ctx, anchor, date)
                if (type == "anchor") Scheduler.scheduleAll(ctx)
            }
            "dhikr", "dua" -> {
                val list = if (type == "dhikr") Plan.dhikr else Plan.dua
                Notifier.showDhikr(ctx, type, list[store.nextIndex(type, list.size)])
                Scheduler.scheduleAll(ctx)
            }
            "again" -> {
                val kind = i.getStringExtra("kind") ?: return
                Notifier.showDhikr(ctx, kind, i.getStringExtra("text") ?: "")
            }
            "resched" -> Scheduler.scheduleAll(ctx)
        }
    }
}

/** Handles the three buttons on a notification. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val store = Store(ctx)
        val act = i.getStringExtra("act") ?: return
        val kind = i.getStringExtra("kind") ?: return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val later = LocalDateTime.now().plusMinutes(10)

        if (kind == "item") {
            val anchor = i.getStringExtra("anchor") ?: return
            val item = i.getStringExtra("item") ?: return
            val date = LocalDate.parse(i.getStringExtra("date") ?: return)
            when (act) {
                "done", "skip" -> {
                    store.setStatus(date, item, act)
                    Notifier.showNext(ctx, anchor, date)
                }
                "snooze" -> {
                    store.incr(date, "snooze_$item")
                    val nid = Notifier.anchorNotifId(anchor)
                    nm.cancel(nid)
                    Scheduler.set(
                        ctx, 400 + nid - 1000, later,
                        Intent(ctx, AlarmReceiver::class.java)
                            .putExtra("type", "item")
                            .putExtra("anchor", anchor)
                            .putExtra("date", date.toString())
                    )
                }
            }
        } else {
            val text = i.getStringExtra("text") ?: ""
            val today = LocalDate.now()
            val nid = Notifier.dhikrNotifId(kind)
            when (act) {
                "done" -> { store.incr(today, "${kind}_done"); nm.cancel(nid) }
                "skip" -> { store.incr(today, "${kind}_skip"); nm.cancel(nid) }
                "snooze" -> {
                    nm.cancel(nid)
                    Scheduler.set(
                        ctx, if (kind == "dhikr") 450 else 451, later,
                        Intent(ctx, AlarmReceiver::class.java)
                            .putExtra("type", "again")
                            .putExtra("kind", kind)
                            .putExtra("text", text)
                    )
                }
            }
        }
    }
}

/** Alarms are lost on restart or time change; set them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        Scheduler.scheduleAll(ctx)
    }
}

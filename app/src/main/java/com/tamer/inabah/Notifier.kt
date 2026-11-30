package com.tamer.inabah

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import java.time.LocalDate

object Notifier {
    private const val CHANNEL = "ibada"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CHANNEL, "تنبيهات العبادة", NotificationManager.IMPORTANCE_HIGH)
        ch.description = "تنبيهات الصلاة والقراءة والذكر"
        nm.createNotificationChannel(ch)
    }

    fun anchorNotifId(anchorId: String) = 1000 + Plan.anchors.indexOfFirst { it.id == anchorId }
    fun dhikrNotifId(kind: String) = if (kind == "dhikr") 2000 else 2001

    /** Shows the first item of [anchorId] not yet marked on [date]; clears it when all are done. */
    fun showNext(ctx: Context, anchorId: String, date: LocalDate) {
        val store = Store(ctx)
        val a = Plan.anchor(anchorId)
        val items = Plan.itemsFor(a, date)
        val next = items.firstOrNull { store.status(date, it.id) == null }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (next == null) {
            nm.cancel(anchorNotifId(anchorId))
            return
        }
        val pos = items.indexOf(next) + 1
        val text = if (items.size > 1) "${a.name} • ${pos} من ${items.size}" else a.name
        post(ctx, anchorNotifId(a.id), next.title, text) { act ->
            Intent(ctx, ActionReceiver::class.java)
                .putExtra("kind", "item")
                .putExtra("act", act)
                .putExtra("anchor", a.id)
                .putExtra("item", next.id)
                .putExtra("date", date.toString())
        }
    }

    /** After a change in the app, update the notification if it is showing. */
    fun refreshIfShowing(ctx: Context, anchorId: String, date: LocalDate) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val id = anchorNotifId(anchorId)
        if (nm.activeNotifications.any { it.id == id }) showNext(ctx, anchorId, date)
    }

    fun showDhikr(ctx: Context, kind: String, text: String) {
        val title = if (kind == "dhikr") "تذكير بالذكر" else "تذكير بالدعاء"
        val body = if (kind == "dua") "$text\nثم ادعُ بما في قلبك" else text
        post(ctx, dhikrNotifId(kind), title, body) { act ->
            Intent(ctx, ActionReceiver::class.java)
                .putExtra("kind", kind)
                .putExtra("act", act)
                .putExtra("text", text)
        }
    }

    private fun post(ctx: Context, id: Int, title: String, text: String, mk: (String) -> Intent) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(ctx)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        fun pi(act: String, n: Int) = PendingIntent.getBroadcast(ctx, id * 10 + n, mk(act), flags)
        val open = PendingIntent.getActivity(ctx, id, Intent(ctx, MainActivity::class.java), flags)
        val noIcon: Icon? = null

        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(0xFF1F4D3A.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(false)
            .addAction(Notification.Action.Builder(noIcon, "تم ✓", pi("done", 1)).build())
            .addAction(Notification.Action.Builder(noIcon, "بعد 10 دقائق", pi("snooze", 2)).build())
            .addAction(Notification.Action.Builder(noIcon, "تخطي", pi("skip", 3)).build())
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(id, n)
    }
}

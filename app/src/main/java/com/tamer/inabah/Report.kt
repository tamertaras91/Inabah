package com.tamer.inabah

import org.json.JSONObject
import java.time.LocalDate

object Report {
    data class Line(val title: String, val done: Int, val skip: Int, val possible: Int)

    fun lines(store: Store, days: List<LocalDate>): List<Line> =
        Plan.anchors.flatMap { a ->
            a.items.map { item ->
                val ds = days.filter { !item.fastingOnly || Plan.isFastingDay(it) }
                Line(
                    item.title,
                    ds.count { store.status(it, item.id) == "done" },
                    ds.count { store.status(it, item.id) == "skip" },
                    ds.size,
                )
            }
        }.filter { it.possible > 0 }

    fun percent(done: Int, total: Int) = if (total == 0) 0 else done * 100 / total

    fun dayPercent(store: Store, d: LocalDate): Int {
        val items = Plan.anchors.flatMap { Plan.itemsFor(it, d) }
        return percent(items.count { store.status(d, it.id) == "done" }, items.size)
    }

    fun label(d: LocalDate) = "${Plan.dayNames[d.dayOfWeek]} $d"

    fun text(store: Store, days: List<LocalDate>): String {
        val ls = lines(store, days)
        val done = ls.sumOf { it.done }
        val total = ls.sumOf { it.possible }
        val sb = StringBuilder()
        sb.appendLine(if (days.size == 1) "تقرير يوم ${label(days[0])}" else "تقرير الأسبوع من ${days.first()} إلى ${days.last()}")
        sb.appendLine("الالتزام: ${percent(done, total)}% (تم $done من $total، تخطي ${ls.sumOf { it.skip }})")
        if (days.size > 1) {
            sb.appendLine()
            days.forEach { sb.appendLine("${label(it)}: ${dayPercent(store, it)}%") }
        }
        sb.appendLine()
        ls.forEach { sb.appendLine("${it.title}: ${it.done}/${it.possible}" + if (it.skip > 0) " (تخطي ${it.skip})" else "") }
        sb.appendLine()
        val dz = days.sumOf { store.count(it, "dhikr_done") }
        val dzs = days.sumOf { store.count(it, "dhikr_skip") }
        val du = days.sumOf { store.count(it, "dua_done") }
        val dus = days.sumOf { store.count(it, "dua_skip") }
        sb.appendLine("الذكر: تم $dz، تخطي $dzs")
        sb.appendLine("الدعاء: تم $du، تخطي $dus")
        return sb.toString()
    }

    fun exportJson(store: Store): String {
        val o = JSONObject()
        store.allDays().forEach { (k, v) ->
            o.put(k, try { JSONObject(v) } catch (e: Exception) { JSONObject() })
        }
        return o.toString(2)
    }
}

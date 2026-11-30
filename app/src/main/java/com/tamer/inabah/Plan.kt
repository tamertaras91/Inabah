package com.tamer.inabah

import java.time.DayOfWeek
import java.time.LocalDate

data class Item(val id: String, val title: String, val fastingOnly: Boolean = false)

sealed class Rule {
    /** A time tied to a prayer (or sunrise), shifted by [offsetMin] minutes. */
    data class Prayer(val key: String, val offsetMin: Int = 0) : Rule()

    /** A fixed clock time. */
    data class Fixed(val h: Int, val m: Int) : Rule()
}

/** One reminder time; its items are shown one after another. */
data class Anchor(val id: String, val name: String, val rule: Rule, val items: List<Item>)

object Plan {
    val anchors = listOf(
        Anchor(
            "pre_fajr", "قبل الفجر", Rule.Prayer("fajr", -60), listOf(
                Item("qiyam_prefajr", "صلاة جزء قيام ليل قبل الفجر"),
                Item("fasting", "الصيام: السحور ونية الصيام", fastingOnly = true),
            )
        ),
        Anchor(
            "fajr", "الفجر", Rule.Prayer("fajr"), listOf(
                Item("fajr", "صلاة الفجر"),
                Item("sunnah_fajr", "سنة الفجر"),
                Item("read_fajr", "قراءة ربعين بعد الفجر"),
                Item("hifz", "حفظ ربعين"),
            )
        ),
        Anchor(
            "duha", "الضحى", Rule.Prayer("sunrise", 20), listOf(
                Item("duha", "صلاة الضحى"),
                Item("adhkar_am", "أذكار الصباح"),
            )
        ),
        Anchor(
            "before_work", "قبل الخروج للعمل", Rule.Fixed(8, 0), listOf(
                Item("read_before_work", "قراءة ربعين قبل الخروج للعمل"),
            )
        ),
        Anchor(
            "at_work", "الوصول للعمل", Rule.Fixed(9, 0), listOf(
                Item("read_at_work", "قراءة ربعين عند الوصول للعمل"),
            )
        ),
        Anchor(
            "parents", "بر الوالدين", Rule.Fixed(10, 0), listOf(
                Item("parents", "الاتصال بالوالدين"),
            )
        ),
        Anchor(
            "dhuhr", "الظهر", Rule.Prayer("dhuhr"), listOf(
                Item("dhuhr", "صلاة الظهر"),
                Item("sunnah_dhuhr", "سنة الظهر"),
            )
        ),
        Anchor(
            "asr", "العصر", Rule.Prayer("asr"), listOf(
                Item("asr", "صلاة العصر"),
                Item("read_asr", "قراءة ربعين بعد العصر"),
            )
        ),
        Anchor(
            "maghrib", "المغرب", Rule.Prayer("maghrib"), listOf(
                Item("maghrib", "صلاة المغرب"),
                Item("sunnah_maghrib", "سنة المغرب"),
                Item("adhkar_pm", "أذكار المساء"),
                Item("qiyam_maghrib", "صلاة جزء قيام ليل"),
            )
        ),
        Anchor(
            "isha", "العشاء", Rule.Prayer("isha"), listOf(
                Item("isha", "صلاة العشاء"),
                Item("sunnah_isha", "سنة العشاء"),
                Item("qiyam_isha", "صلاة نصف جزء قيام ليل بعد العشاء (في المسجد)"),
            )
        ),
        Anchor(
            "before_sleep", "قبل النوم", Rule.Fixed(22, 30), listOf(
                Item("qiyam_sleep", "صلاة نصف جزء قيام ليل قبل النوم"),
            )
        ),
    )

    private val fastingDays = setOf(DayOfWeek.SATURDAY, DayOfWeek.MONDAY, DayOfWeek.THURSDAY)

    fun isFastingDay(d: LocalDate) = d.dayOfWeek in fastingDays

    fun itemsFor(a: Anchor, d: LocalDate) = a.items.filter { !it.fastingOnly || isFastingDay(d) }

    fun anchor(id: String) = anchors.first { it.id == id }

    val dhikr = listOf(
        "سبحان الله وبحمده، سبحان الله العظيم",
        "لا إله إلا الله وحده لا شريك له، له الملك وله الحمد وهو على كل شيء قدير",
        "أستغفر الله وأتوب إليه",
        "اللهم صلّ وسلم على نبينا محمد",
        "لا حول ولا قوة إلا بالله",
        "سبحان الله، والحمد لله، ولا إله إلا الله، والله أكبر",
    )

    val dua = listOf(
        "ربنا آتنا في الدنيا حسنة وفي الآخرة حسنة وقنا عذاب النار",
        "رب زدني علمًا",
        "اللهم إني أسألك العفو والعافية في الدنيا والآخرة",
        "يا مقلب القلوب ثبت قلبي على دينك",
        "اللهم أعني على ذكرك وشكرك وحسن عبادتك",
        "رب ارحمهما كما ربياني صغيرًا",
    )

    val dayNames = mapOf(
        DayOfWeek.MONDAY to "الاثنين",
        DayOfWeek.TUESDAY to "الثلاثاء",
        DayOfWeek.WEDNESDAY to "الأربعاء",
        DayOfWeek.THURSDAY to "الخميس",
        DayOfWeek.FRIDAY to "الجمعة",
        DayOfWeek.SATURDAY to "السبت",
        DayOfWeek.SUNDAY to "الأحد",
    )
}

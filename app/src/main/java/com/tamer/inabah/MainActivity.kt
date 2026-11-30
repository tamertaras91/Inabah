package com.tamer.inabah

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime

val Green = Color(0xFF1F4D3A)
val Soft = Color(0xFFF1F6F3)
val DoneBg = Color(0xFFDCEFE3)
val SkipBg = Color(0xFFF3E3D3)

fun fmt(t: LocalTime?) = if (t == null) "--:--" else "%02d:%02d".format(t.hour, t.minute)

class MainActivity : ComponentActivity() {
    private val resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.ensureChannel(this)
        Scheduler.scheduleAll(this)
        setContent { App(resumeTick.intValue) }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }
}

@Composable
fun App(resume: Int) {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        Scheduler.scheduleAll(ctx)
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    var tab by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }

    MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondary = Color(0xFF8FA79A))) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = Color.White) {
                Column(Modifier.fillMaxSize()) {
                    TabRow(selectedTabIndex = tab) {
                        listOf("اليوم", "التقرير", "الإعدادات").forEachIndexed { i, t ->
                            Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, fontSize = 16.sp) })
                        }
                    }
                    key(tick, resume, tab) {
                        when (tab) {
                            0 -> TodayScreen { tick++ }
                            1 -> ReportScreen()
                            else -> SettingsScreen { tick++ }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TodayScreen(onChange: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val today = LocalDate.now()

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 14.dp),
        contentPadding = PaddingValues(vertical = 14.dp)
    ) {
        item {
            Text(Report.label(today), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Green)
            val p = Report.dayPercent(store, today)
            Text("الالتزام اليوم: $p%", fontSize = 15.sp, color = Color.DarkGray)
            if (Plan.isFastingDay(today)) Text("اليوم يوم صيام", fontSize = 15.sp, color = Green, fontWeight = FontWeight.SemiBold)
        }
        Plan.anchors.forEach { a ->
            val t = Scheduler.anchorTime(store, a, today)
            item(key = "h_" + a.id) {
                Text(
                    "${a.name}  •  ${fmt(t.toLocalTime())}",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Green,
                    modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                )
            }
            items(Plan.itemsFor(a, today), key = { a.id + "_" + it.id }) { item ->
                val st = store.status(today, item.id)
                ItemRow(item.title, st) {
                    val next = when (st) { null -> "done"; "done" -> "skip"; else -> null }
                    store.setStatus(today, item.id, next)
                    Notifier.refreshIfShowing(ctx, a.id, today)
                    onChange()
                }
            }
        }
        item {
            Spacer(Modifier.height(18.dp))
            Text("الذكر والدعاء", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Green)
            Text("الذكر: تم ${store.count(today, "dhikr_done")}، تخطي ${store.count(today, "dhikr_skip")}")
            Text("الدعاء: تم ${store.count(today, "dua_done")}، تخطي ${store.count(today, "dua_skip")}")
            Spacer(Modifier.height(10.dp))
            Text("اضغط على أي عبادة لتغيير حالتها: تم ← تخطي ← لم تُسجل", fontSize = 13.sp, color = Color.Gray)
        }
    }
}

@Composable
fun ItemRow(title: String, status: String?, onClick: () -> Unit) {
    val bg = when (status) { "done" -> DoneBg; "skip" -> SkipBg; else -> Soft }
    val label = when (status) { "done" -> "تم ✓"; "skip" -> "تخطي"; else -> "" }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp)
            .clip(RoundedCornerShape(10.dp)).background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), fontSize = 16.sp)
        Text(label, fontWeight = FontWeight.Bold, color = Green)
    }
}

fun share(ctx: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(i, "مشاركة"))
}

@Composable
fun ReportScreen() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var weekly by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val days = if (weekly) (6 downTo 0).map { today.minusDays(it.toLong()) } else listOf(today)
    val lines = Report.lines(store, days)
    val done = lines.sumOf { it.done }
    val total = lines.sumOf { it.possible }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!weekly) Button(onClick = {}) { Text("يومي") } else OutlinedButton(onClick = { weekly = false }) { Text("يومي") }
            if (weekly) Button(onClick = {}) { Text("أسبوعي") } else OutlinedButton(onClick = { weekly = true }) { Text("آخر 7 أيام") }
        }
        Spacer(Modifier.height(14.dp))
        Text("الالتزام: ${Report.percent(done, total)}%", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Green)
        Text("تم $done من $total • تخطي ${lines.sumOf { it.skip }}", color = Color.DarkGray)

        if (weekly) {
            Spacer(Modifier.height(16.dp))
            Text("كل يوم", fontWeight = FontWeight.Bold, color = Green)
            days.forEach { d ->
                val p = Report.dayPercent(store, d)
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(Plan.dayNames[d.dayOfWeek] ?: "", Modifier.width(80.dp))
                    LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.weight(1f).height(8.dp))
                    Text("  $p%", Modifier.width(56.dp))
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("كل عبادة", fontWeight = FontWeight.Bold, color = Green)
        lines.forEach { l ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(l.title, Modifier.weight(1f), fontSize = 14.sp)
                Text("${l.done}/${l.possible}", fontWeight = FontWeight.SemiBold, color = if (l.done == l.possible) Green else Color.DarkGray)
            }
        }

        Spacer(Modifier.height(16.dp))
        Text("الذكر: تم ${days.sumOf { store.count(it, "dhikr_done") }}، تخطي ${days.sumOf { store.count(it, "dhikr_skip") }}")
        Text("الدعاء: تم ${days.sumOf { store.count(it, "dua_done") }}، تخطي ${days.sumOf { store.count(it, "dua_skip") }}")

        Spacer(Modifier.height(20.dp))
        Button(onClick = { share(ctx, Report.text(store, days)) }, modifier = Modifier.fillMaxWidth()) {
            Text("مشاركة التقرير")
        }
        OutlinedButton(onClick = { share(ctx, Report.exportJson(store)) }, modifier = Modifier.fillMaxWidth()) {
            Text("تصدير كل البيانات (لإرسالها إلى Claude)")
        }
    }
}

@Composable
fun SettingsScreen(onSaved: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    val today = LocalDate.now()
    val fields = remember {
        mutableStateMapOf<String, String>().apply { Plan.anchors.forEach { put(it.id, store.manual(it.id) ?: "") } }
    }
    var lat by remember { mutableStateOf(store.lat.toString()) }
    var lng by remember { mutableStateOf(store.lng.toString()) }
    var dStart by remember { mutableStateOf(store.dhikrStart.toString()) }
    var dEnd by remember { mutableStateOf(store.dhikrEnd.toString()) }
    val pt = PrayerCalc.times(today, store.lat, store.lng)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("مواعيد الصلاة المحسوبة اليوم", fontWeight = FontWeight.Bold, color = Green)
        Text(
            "الفجر ${fmt(pt["fajr"])} • الشروق ${fmt(pt["sunrise"])} • الظهر ${fmt(pt["dhuhr"])}\n" +
                "العصر ${fmt(pt["asr"])} • المغرب ${fmt(pt["maghrib"])} • العشاء ${fmt(pt["isha"])}",
            fontSize = 14.sp
        )
        Spacer(Modifier.height(14.dp))
        Text("مواعيد التنبيهات", fontWeight = FontWeight.Bold, color = Green)
        Text(
            "سيبها فاضية عشان تتحسب لوحدها، أو اكتب الوقت بنظام 24 ساعة زي 06:45. الوقت اللي تكتبه بيفضل ثابت لحد ما تمسحه.",
            fontSize = 13.sp, color = Color.DarkGray
        )
        Plan.anchors.forEach { a ->
            val auto = Scheduler.anchorTime(store, a, today, useManual = false).toLocalTime()
            OutlinedTextField(
                value = fields[a.id] ?: "",
                onValueChange = { fields[a.id] = it },
                label = { Text(a.name) },
                placeholder = { Text("تلقائي: ${fmt(auto)}") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            )
        }

        Spacer(Modifier.height(14.dp))
        Text("الذكر (كل ساعة) والدعاء (كل 3 ساعات)", fontWeight = FontWeight.Bold, color = Green)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(dStart, { dStart = it }, label = { Text("من الساعة") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            OutlinedTextField(dEnd, { dEnd = it }, label = { Text("إلى الساعة") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(14.dp))
        Text("الموقع (لحساب مواعيد الصلاة)", fontWeight = FontWeight.Bold, color = Green)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(lat, { lat = it }, label = { Text("خط العرض") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(lng, { lng = it }, label = { Text("خط الطول") }, singleLine = true, modifier = Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))
        Button(modifier = Modifier.fillMaxWidth(), onClick = {
            val bad = Plan.anchors.firstOrNull { a ->
                val v = fields[a.id] ?: ""
                v.isNotBlank() && Scheduler.parseHm(v) == null
            }
            val s = dStart.trim().toIntOrNull()
            val e = dEnd.trim().toIntOrNull()
            val la = lat.trim().toDoubleOrNull()
            val lo = lng.trim().toDoubleOrNull()
            when {
                bad != null -> Toast.makeText(ctx, "الوقت في \"${bad.name}\" مش مظبوط. اكتبه زي 06:45", Toast.LENGTH_LONG).show()
                s == null || e == null || s !in 0..23 || e !in 0..23 || s > e ->
                    Toast.makeText(ctx, "ساعات الذكر لازم تكون من 0 لـ 23", Toast.LENGTH_LONG).show()
                la == null || lo == null -> Toast.makeText(ctx, "الموقع مش مظبوط", Toast.LENGTH_LONG).show()
                else -> {
                    Plan.anchors.forEach { store.setManual(it.id, fields[it.id]) }
                    store.dhikrStart = s
                    store.dhikrEnd = e
                    store.lat = la
                    store.lng = lo
                    Scheduler.scheduleAll(ctx)
                    Toast.makeText(ctx, "اتحفظ واتظبطت التنبيهات", Toast.LENGTH_SHORT).show()
                    onSaved()
                }
            }
        }) { Text("حفظ") }

        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            Notifier.showDhikr(ctx, "dhikr", Plan.dhikr[0])
        }) { Text("تجربة إشعار") }

        if (!Scheduler.canExact(ctx) && Build.VERSION.SDK_INT >= 31) {
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            }) { Text("السماح بالتنبيهات في وقتها بالظبط") }
        }

        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }) { Text("إعدادات البطارية (عشان التنبيهات متتأخرش)") }

        Spacer(Modifier.height(24.dp))
    }
}

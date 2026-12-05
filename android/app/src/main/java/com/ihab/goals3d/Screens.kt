package com.ihab.goals3d

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

enum class Screen { HOME, ADD, PLAN, LOG, GOALS, SET }

class Nav {
    val stack = mutableStateListOf(Screen.HOME)
    val top: Screen get() = stack.last()
    fun go(s: Screen) { if (top != s) stack.add(s) }
    fun back(): Boolean = if (stack.size > 1) { stack.removeAt(stack.lastIndex); true } else false
    fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex) }
}

@Composable
fun App(vm: AppViewModel, onReminder: (Settings) -> Unit) {
    val st by vm.state.collectAsState()
    val sync by vm.sync.collectAsState()
    val update by vm.update.collectAsState()
    val nav = remember { Nav() }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var ask by remember { mutableStateOf<NumberAsk?>(null) }
    var goalSel by remember { mutableIntStateOf(Calc.current(st)) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var showUpdate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.toasts.collect { snack.showSnackbar(it) } }
    BackHandler(enabled = nav.stack.size > 1) { nav.back() }

    Scaffold(
        containerColor = C.bg,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(snack, Modifier.navigationBarsPadding()) { d ->
                Snackbar(d, containerColor = C.lime, contentColor = C.limeInk, actionColor = C.limeInk, shape = RoundedCornerShape(14.dp))
            }
        },
        topBar = { Column {
            Row(
                Modifier.fillMaxWidth().background(C.bg).statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🎯 أهدافي", style = androidx.compose.material3.MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Dot(when (sync) { SyncState.OK -> C.lime; SyncState.WAIT -> C.gold; SyncState.OFF -> C.red; SyncState.IDLE -> C.soft })
                HGap()
                BadgedBox(badge = { if (update != null) Badge(containerColor = C.red) { Text("١") } }) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(C.card)
                            .border(1.dp, C.line, RoundedCornerShape(12.dp))
                            .clickable { if (update != null) showUpdate = true else vm.checkUpdate(true) },
                        contentAlignment = Alignment.Center
                    ) { Text("⟳", fontSize = 20.sp) }
                }
            }
            HorizontalDivider(color = C.line)
        } }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            AnimatedContent(
                targetState = nav.top,
                transitionSpec = {
                    val fwd = targetState != Screen.HOME
                    (slideInHorizontally(tween(260)) { if (fwd) -it / 4 else it / 4 } + fadeIn(tween(260))) togetherWith
                        (slideOutHorizontally(tween(200)) { if (fwd) it / 4 else -it / 4 } + fadeOut(tween(200)))
                },
                label = "nav",
                modifier = Modifier.widthIn(max = 720.dp)
            ) { screen ->
                when (screen) {
                    Screen.HOME -> HomeScreen(st, goalSel, { goalSel = it }) { s -> if (s == Screen.ADD) editing = null; nav.go(s) }
                    Screen.ADD -> AddScreen(st, editing, { ask = it }, onBack = { nav.back() }) { amount, date, note ->
                        val msg = vm.saveEntry(editing?.id, amount, date, note)
                        editing = null
                        goalSel = Calc.current(vm.state.value)
                        nav.home()
                        vm.toast(msg)
                    }
                    Screen.PLAN -> PlanScreen(st) { nav.back() }
                    Screen.LOG -> LogScreen(st, onBack = { nav.back() }, onEdit = { editing = it; nav.go(Screen.ADD) }) { e ->
                        vm.deleteEntry(e)
                        scope.launch {
                            val r = snack.showSnackbar("اتمسح ${fmt(e.amount)} ريال", actionLabel = "تراجع", duration = SnackbarDuration.Short)
                            if (r == SnackbarResult.ActionPerformed) vm.restoreEntry(e)
                        }
                    }
                    Screen.GOALS -> GoalsScreen(st, { ask = it }, { vm.updateSettings(it) }) { nav.back() }
                    Screen.SET -> SettingsScreen(st, vm, { ask = it }, onReminder) { nav.back() }
                }
            }
        }
    }

    ask?.let { NumberSheet(it) { ask = null } }

    val up = update
    if (showUpdate && up != null) {
        val ctx = LocalContext.current
        AlertDialog(
            onDismissRequest = { showUpdate = false },
            containerColor = C.card,
            title = { Text("🆕 فيه تحديث جديد") },
            text = { Text(up.notes.ifBlank { up.name }, color = C.soft) },
            confirmButton = {
                TextButton({
                    showUpdate = false
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(up.apkUrl)))
                }) { Text("حمّل التحديث", color = C.lime, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton({ showUpdate = false }) { Text("بعدين", color = C.soft) } }
        )
    }
}

@Composable
private fun Page(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("→ رجوع", color = C.lime, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack).padding(vertical = 8.dp, horizontal = 4.dp))
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        content()
    }
}

// ---------------- Home ----------------

@Composable
fun HomeScreen(st: AppState, goal: Int, onGoal: (Int) -> Unit, go: (Screen) -> Unit) {
    val c = Calc.costs(st.set)
    val f = Calc.alloc(st)
    val eta = Calc.eta(st)
    val p = (f[goal] / c[goal]).coerceIn(0.0, 1.0)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Panel {
            Stage3D(goal, p)
            Gap()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GOALS.forEachIndexed { i, g ->
                    val on = i == goal
                    Box(
                        Modifier.weight(1f).heightIn(min = 50.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (on) C.lime else C.card2)
                            .border(1.dp, if (on) C.lime else C.line, RoundedCornerShape(14.dp))
                            .clickable { onGoal(i) },
                        contentAlignment = Alignment.Center
                    ) { Text("${g.emoji} ${g.name}", color = if (on) C.limeInk else C.ink, fontWeight = FontWeight.ExtraBold) }
                }
            }
            Gap()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Big(ar((p * 100).toInt()) + "٪")
                    Note("${fmt(minOf(f[goal], c[goal]))} من ${fmt(c[goal])} ريال")
                }
                Column(horizontalAlignment = Alignment.End) {
                    Note("الميعاد المتوقع")
                    Text(etaText(eta[goal]), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                }
            }
            Gap(6)
            ProgressBar(p.toFloat())
            Gap(6)
            Note("المرحلة: " + stageText(goal, p))
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(18.dp)).background(C.lime).clickable { go(Screen.ADD) },
            contentAlignment = Alignment.Center
        ) { Text("➕  سجّل ادخار الشهر", color = C.limeInk, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp) }
        val tiles = listOf(Triple("📈", "التقدم", Screen.PLAN), Triple("📜", "السجل", Screen.LOG), Triple("🎯", "الأهداف", Screen.GOALS), Triple("⚙️", "الإعدادات", Screen.SET))
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (em, label, s) ->
                    Column(
                        Modifier.weight(1f).heightIn(min = 100.dp).clip(RoundedCornerShape(18.dp)).background(C.card)
                            .border(1.dp, C.line, RoundedCornerShape(18.dp)).clickable { go(s) }.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                    ) {
                        Text(em, fontSize = 30.sp)
                        Text(label, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    }
                }
            }
        }
    }
}

// ---------------- Add / edit ----------------

private fun isoFromMillis(ms: Long): String {
    val c = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = ms }
    return String.format(java.util.Locale.US, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

private fun millisFromIso(iso: String): Long? {
    val p = iso.split("-").mapNotNull { it.toIntOrNull() }
    if (p.size != 3) return null
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(p[0], p[1] - 1, p[2]) }.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScreen(st: AppState, edit: Entry?, ask: (NumberAsk) -> Unit, onBack: () -> Unit, onSave: (Double, String, String) -> Unit) {
    var amount by remember(edit) { mutableStateOf(edit?.amount ?: st.set.mon) }
    var date by remember(edit) { mutableStateOf(edit?.date ?: todayIso()) }
    var note by remember(edit) { mutableStateOf(edit?.note ?: "") }
    var picking by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    Page(if (edit != null) "تعديل الادخار ✏️" else "سجّل ادخار الشهر 💰", onBack) {
        Note("المبلغ بيروح لوحده للهدف اللي عليه الدور، ونسبة المحل لو حاططها.")
        ValueCell("المبلغ (ريال)", fmt(amount) + " ريال", Modifier.fillMaxWidth(), big = true) {
            ask(NumberAsk("المبلغ (ريال)", amount, 100.0, 0.0, 1_000_000.0, suffix = "ريال",
                presets = listOf(1000.0, 2000.0, 3000.0, 5000.0)) { amount = it; err = false })
        }
        if (err) Note("اختار المبلغ الأول", color = C.red)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp)).background(C.card2)
                .border(1.dp, C.line, RoundedCornerShape(14.dp)).clickable { picking = true }.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📅", fontSize = 20.sp); HGap()
            Text(dayText(date), modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
            Note(if (date == todayIso()) "النهارده" else "غيّر التاريخ")
        }
        AppField(note, { note = it }, "ملاحظة (اختياري)")
        PrimaryButton("✓ احفظ") {
            if (amount <= 0) { err = true; return@PrimaryButton }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onSave(amount, date, note.trim())
        }
        if (edit != null) GhostButton("إلغاء التعديل", onClick = onBack)
    }
    if (picking) {
        val ds = rememberDatePickerState(initialSelectedDateMillis = millisFromIso(date))
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton({ ds.selectedDateMillis?.let { date = isoFromMillis(it) }; picking = false }) { Text("تمام", color = C.lime) } },
            dismissButton = { TextButton({ picking = false }) { Text("إلغاء", color = C.soft) } }
        ) { DatePicker(ds) }
    }
}

// ---------------- Progress ----------------

@Composable
fun PlanScreen(st: AppState, onBack: () -> Unit) {
    val c = Calc.costs(st.set)
    val f = Calc.alloc(st)
    val eta = Calc.eta(st)
    val total = Calc.total(st)
    Page("التقدم 📈", onBack) {
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Note("إجمالي اللي ادخرته"); Big(fmt(total)) }
                Column(horizontalAlignment = Alignment.End) {
                    Note("فاضل للأهداف كلها")
                    Text(fmt(maxOf(0.0, c.sum() - total)) + " ريال", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                }
            }
        }
        Panel {
            Text("🗓️ الخط الزمني المتوقع", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            Gap()
            val rows = listOf(Triple("📍 النهارده", monName(Calendar.getInstance()), true)) +
                GOALS.mapIndexed { i, g -> Triple("${g.emoji} ${g.name}", etaText(eta[i]), f[i] >= c[i]) }
            rows.forEachIndexed { idx, (t, d, ok) ->
                Row {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(end = 12.dp)) {
                        Box(Modifier.size(14.dp).clip(RoundedCornerShape(7.dp)).background(if (ok) C.lime else C.card2).border(2.dp, C.lime, RoundedCornerShape(7.dp)))
                        if (idx < rows.lastIndex) Box(Modifier.size(2.dp, 44.dp).background(C.line))
                    }
                    Column { Text(t, fontWeight = FontWeight.Bold); Note(d) }
                }
            }
            Note(
                if (st.set.mon > 0) "الحسبة على ادخار ${fmt(st.set.mon)} ريال في الشهر" + (if (st.set.pct > 0) " و${ar(st.set.pct.toInt())}٪ للمحل" else "") + "."
                else "حط الادخار الشهري من الإعدادات عشان المواعيد تتحسب."
            )
        }
        Panel {
            Text("📊 ادخارك شهر بشهر", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            Gap()
            MonthChart(st)
        }
    }
}

@Composable
private fun MonthChart(st: AppState) {
    val by = st.entries.groupBy { it.date.take(7) }.mapValues { e -> e.value.sumOf { it.amount } }
    val keys = by.keys.sorted().takeLast(12)
    if (keys.isEmpty()) {
        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { Note("أول ما تسجّل ادخار هيظهر هنا") }
        return
    }
    val tm = rememberTextMeasurer()
    val target = st.set.mon
    val mx = (keys.maxOf { by[it] ?: 0.0 }.coerceAtLeast(target)) * 1.15
    Canvas(Modifier.fillMaxWidth().height(200.dp)) {
        val bottom = size.height - 24.dp.toPx()
        val usable = bottom - 8.dp.toPx()
        val bw = minOf(56.dp.toPx(), (size.width - 20.dp.toPx()) / keys.size)
        if (target > 0) {
            val y = bottom - (target / mx * usable).toFloat()
            drawLine(C.gold, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
        }
        keys.forEachIndexed { i, k ->
            val v = by[k] ?: 0.0
            val h = (v / mx * usable).toFloat()
            // RTL: newest month on the left, like the web version
            val x = size.width - 10.dp.toPx() - (i + 1) * bw + bw * 0.18f
            drawRoundRect(if (v >= target) C.lime else Color(0xFF65A30D), Offset(x, bottom - h), Size(bw * 0.64f, h), CornerRadius(6f, 6f))
            val label = tm.measure(AnnotatedString(ar(k.drop(5).toInt())), TextStyle(color = C.soft, fontSize = 11.sp))
            drawText(label, topLeft = Offset(x + bw * 0.32f - label.size.width / 2f, bottom + 4.dp.toPx()))
        }
    }
    val avg = keys.sumOf { by[it] ?: 0.0 } / keys.size
    Note("متوسطك ${fmt(avg)} ريال في الشهر · الخط الأصفر هدفك الشهري")
}

// ---------------- Log ----------------

@Composable
fun LogScreen(st: AppState, onBack: () -> Unit, onEdit: (Entry) -> Unit, onDelete: (Entry) -> Unit) {
    var q by remember { mutableStateOf("") }
    val list = Calc.sorted(st).reversed().filter { e ->
        q.isBlank() || listOf(fmt(e.amount), ar(e.amount.toLong()), e.amount.toLong().toString(), e.note, e.date, ar(e.date), dayText(e.date)).any { it.contains(q.trim()) }
    }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("→ رجوع", color = C.lime, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onBack).padding(vertical = 8.dp, horizontal = 4.dp))
        Text("السجل 📜", style = androidx.compose.material3.MaterialTheme.typography.headlineMedium)
        AppField(q, { q = it }, "🔍 دوّر بالمبلغ أو الملاحظة أو الشهر")
        if (list.isEmpty()) {
            Panel { Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { Note(if (st.entries.isEmpty()) "لسه مفيش ادخار متسجل" else "مفيش نتايج") } }
        } else {
            LazyColumn(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(C.card).border(1.dp, C.line, RoundedCornerShape(20.dp)),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 4.dp)
            ) {
                items(list, key = { it.id }) { e ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(fmt(e.amount), color = C.lime, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp); HGap(6); Note("ريال")
                            }
                            Note(dayText(e.date) + (if (e.note.isNotBlank()) " · ${e.note}" else ""))
                        }
                        SmallIcon("✏️") { onEdit(e) }
                        HGap(8)
                        SmallIcon("🗑️") { onDelete(e) }
                    }
                    HorizontalDivider(color = C.line)
                }
            }
        }
    }
}

@Composable
private fun SmallIcon(t: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(C.card2).border(1.dp, C.line, RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(t, fontSize = 18.sp) }
}

// ---------------- Goals ----------------

@Composable
fun GoalsScreen(st: AppState, ask: (NumberAsk) -> Unit, update: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val c = Calc.costs(st.set)
    val f = Calc.alloc(st)
    val eta = Calc.eta(st)
    val cur = Calc.current(st)
    val s = st.set
    Page("الأهداف 🎯", onBack) {
        Panel {
            GOALS.forEachIndexed { i, g ->
                val p = (f[i] / c[i]).coerceIn(0.0, 1.0)
                Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    EmojiCircle(g.emoji, if (p >= 1) C.lime else if (i == cur) C.gold else C.line)
                    HGap(12)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(g.name, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                            Note(etaText(eta[i]))
                        }
                        Gap(4); ProgressBar(p.toFloat()); Gap(2)
                        Note("${fmt(minOf(f[i], c[i]))} / ${fmt(c[i])} ريال · ${ar((p * 100).toInt())}٪")
                    }
                }
                if (i < 2) HorizontalDivider(color = C.line)
            }
        }
        Panel {
            Text("✏️ تكلفة الأهداف", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            Note("اكتب الأرقام الحقيقية، والمواعيد هتتحسب من جديد.")
            Gap(10)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ValueCell("💍 الجواز (ريال)", fmt(s.wed), Modifier.weight(1f)) {
                    ask(NumberAsk("تكلفة الجواز (ريال)", s.wed, 1000.0, 0.0, 5_000_000.0, suffix = "ريال") { v -> update { it.copy(wed = v) } })
                }
                ValueCell("🏠 البيت (ريال)", fmt(s.house), Modifier.weight(1f)) {
                    ask(NumberAsk("تكلفة البيت (ريال)", s.house, 1000.0, 0.0, 10_000_000.0, suffix = "ريال") { v -> update { it.copy(house = v) } })
                }
                ValueCell("👓 المحل (جنيه)", fmt(s.shopEGP), Modifier.weight(1f)) {
                    ask(NumberAsk("ميزانية المحل (جنيه)", s.shopEGP, 25000.0, 0.0, 50_000_000.0, suffix = "جنيه") { v -> update { it.copy(shopEGP = v) } })
                }
            }
            Gap(10)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ValueCell("سعر الريال (جنيه)", ar(String.format(java.util.Locale.US, "%.1f", s.rate)), Modifier.weight(1f)) {
                    ask(NumberAsk("سعر الريال (جنيه)", s.rate, 0.1, 1.0, 100.0, decimals = true, suffix = "جنيه") { v -> update { it.copy(rate = v) } })
                }
                ValueCell("نسبة للمحل كل شهر", ar(s.pct.toInt()) + "٪", Modifier.weight(1f)) {
                    ask(NumberAsk("نسبة للمحل كل شهر", s.pct, 5.0, 0.0, 100.0, suffix = "٪", presets = listOf(0.0, 10.0, 20.0, 30.0)) { v -> update { it.copy(pct = v) } })
                }
                ValueCell("المدخر قبل التطبيق", fmt(s.saved0), Modifier.weight(1f)) {
                    ask(NumberAsk("المدخر قبل التطبيق (ريال)", s.saved0, 500.0, 0.0, 10_000_000.0, suffix = "ريال") { v -> update { it.copy(saved0 = v) } })
                }
            }
        }
    }
}

// ---------------- Settings ----------------

@Composable
fun SettingsScreen(st: AppState, vm: AppViewModel, ask: (NumberAsk) -> Unit, onReminder: (Settings) -> Unit, onBack: () -> Unit) {
    val s = st.set
    val clip = LocalClipboardManager.current
    var apiIn by remember { mutableStateOf(s.api) }
    var bk by remember { mutableStateOf("") }
    fun change(block: (Settings) -> Settings) {
        vm.updateSettings(block)
        onReminder(vm.state.value.set)
    }
    Page("الإعدادات ⚙️", onBack) {
        Panel {
            Text("💵 الادخار الشهري", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            Gap(10)
            ValueCell("المبلغ اللي ناوي تدّخره كل شهر (ريال)", fmt(s.mon) + " ريال", Modifier.fillMaxWidth()) {
                ask(NumberAsk("الادخار الشهري (ريال)", s.mon, 100.0, 0.0, 1_000_000.0, suffix = "ريال", presets = listOf(2000.0, 3000.0, 4000.0, 5000.0)) { v -> vm.updateSettings { it.copy(mon = v) } })
            }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("🔔 تذكير يوم القبض", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    Note(if (s.remOn) "هفكرك يوم ${ar(s.day)} من كل شهر الساعة ${ar(s.hr)}:٠٠" else "التذكير مقفول")
                }
                Switch(
                    checked = s.remOn, onCheckedChange = { on -> change { it.copy(remOn = on) }; vm.toast(if (on) "🔔 هفكرك يوم ${ar(s.day)} من كل شهر" else "اتقفل التذكير") },
                    colors = SwitchDefaults.colors(checkedTrackColor = C.lime, checkedThumbColor = C.limeInk, uncheckedTrackColor = C.card2, uncheckedBorderColor = C.line)
                )
            }
            Gap(10)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ValueCell("يوم القبض", "يوم " + ar(s.day), Modifier.weight(1f)) {
                    ask(NumberAsk("يوم القبض", s.day.toDouble(), 1.0, 1.0, 31.0, presets = listOf(1.0, 25.0, 27.0, 28.0)) { v -> change { it.copy(day = v.toInt()) } })
                }
                ValueCell("الساعة", ar(s.hr) + ":٠٠", Modifier.weight(1f)) {
                    ask(NumberAsk("الساعة (٠ – ٢٣)", s.hr.toDouble(), 1.0, 0.0, 23.0, presets = listOf(9.0, 13.0, 18.0, 21.0)) { v -> change { it.copy(hr = v.toInt()) } })
                }
            }
        }
        Panel {
            Text("📊 ربط جوجل شيت", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            val err by vm.syncErr.collectAsState()
            val sy by vm.sync.collectAsState()
            if (err.isNotEmpty()) Note("⚠️ آخر محاولة: $err", color = C.red)
            else if (sy == SyncState.OK) Note("✅ متوصل بالشيت، وأي ادخار بتسجله بيتحفظ هناك.")
            else Note("⏳ لسه بيتصل بالشيت… بياناتك محفوظة على الموبايل.")
            Gap(8)
            AppField(apiIn, { apiIn = it }, "رابط Web App (سيبه فاضي للرابط الأساسي)", ltr = true)
            Gap(8)
            GhostButton("احفظ الرابط وجرّب") {
                val u = apiIn.trim()
                if (u.isNotEmpty() && !u.startsWith("https://script.google.com/")) vm.toast("الرابط لازم يبدأ بـ script.google.com")
                else vm.setApi(u)
            }
            Gap(8)
            GhostButton("⬇️ اسحب البيانات من الشيت") { vm.pull(false) }
        }
        Panel {
            Text("💾 نسخة احتياطية", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            Note("انسخ الكود واحفظه، ولو غيّرت الموبايل الصقه هنا.")
            Gap(8)
            GhostButton("انسخ الكود") { clip.setText(AnnotatedString(vm.backupCode())); vm.toast("✅ اتنسخ الكود") }
            Gap(8)
            AppField(bk, { bk = it }, "الصق الكود هنا", singleLine = false)
            Gap(8)
            GhostButton("استرجع") {
                if (vm.restoreBackup(bk)) { bk = ""; vm.toast("✅ رجعت بياناتك") } else vm.toast("الكود مش صحيح")
            }
        }
        Note("الإصدار ${ar(BuildConfig.VERSION_NAME)}", Modifier.fillMaxWidth().padding(bottom = 12.dp), C.soft)
    }
}

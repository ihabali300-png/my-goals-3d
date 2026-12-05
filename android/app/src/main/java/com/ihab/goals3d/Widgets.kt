package com.ihab.goals3d

import android.annotation.SuppressLint
import android.graphics.Color as AColor
import android.view.MotionEvent
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(C.card)
            .border(1.dp, C.line, RoundedCornerShape(20.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier, color: Color = C.soft) =
    Text(text, modifier = modifier, color = color, fontSize = 14.sp, lineHeight = 21.sp)

@Composable
fun Big(text: String, color: Color = C.lime) =
    Text(text, color = color, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp)

@Composable
fun ProgressBar(p: Float, modifier: Modifier = Modifier, color: Color = C.lime) {
    val anim by androidx.compose.animation.core.animateFloatAsState(p.coerceIn(0f, 1f), androidx.compose.animation.core.tween(600), label = "bar")
    Box(modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(C.card2)) {
        Box(Modifier.fillMaxWidth(anim).height(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
    }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Button(
        onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = C.lime, contentColor = C.limeInk)
    ) { Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }

@Composable
fun GhostButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    OutlinedButton(
        onClick, modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, C.line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = C.card2, contentColor = C.ink)
    ) { Text(text, fontWeight = FontWeight.Bold) }

/** A big tappable value cell that opens the number sheet. */
@Composable
fun ValueCell(label: String, value: String, modifier: Modifier = Modifier, big: Boolean = false, onClick: () -> Unit) {
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(C.card2)
            .border(1.dp, C.line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .heightIn(min = if (big) 92.dp else 74.dp)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(label, color = C.soft, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 16.sp)
        Text(value, color = C.ink, fontSize = if (big) 30.sp else 19.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun AppField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, singleLine: Boolean = true, ltr: Boolean = false) {
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, color = C.soft) },
        singleLine = singleLine,
        shape = RoundedCornerShape(14.dp),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 16.sp, color = C.ink, textAlign = if (ltr) TextAlign.Left else TextAlign.Start),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = C.card2, unfocusedContainerColor = C.card2,
            focusedBorderColor = C.lime, unfocusedBorderColor = C.line, cursorColor = C.lime
        )
    )
}

@Composable
fun EmojiCircle(emoji: String, ring: Color) {
    Box(
        Modifier.size(50.dp).clip(CircleShape).background(C.card2).border(2.dp, ring, CircleShape),
        contentAlignment = Alignment.Center
    ) { Text(emoji, fontSize = 24.sp) }
}

// ---------------- number sheet ----------------

data class NumberAsk(
    val title: String,
    val value: Double,
    val step: Double,
    val min: Double,
    val max: Double,
    val decimals: Boolean = false,
    val suffix: String = "",
    val presets: List<Double> = emptyList(),
    val onDone: (Double) -> Unit
)

private fun plain(v: Double, decimals: Boolean): String =
    if (decimals) String.format(java.util.Locale.US, "%.1f", v) else Math.round(v).toString()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NumberSheet(ask: NumberAsk, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var text by remember(ask) { mutableStateOf(plain(ask.value, ask.decimals)) }
    fun parsed(): Double {
        val norm = text.map { ch -> if (ch in '٠'..'٩') ('0' + (ch - '٠')) else if (ch == '٫') '.' else ch }
            .joinToString("").replace(",", "")
        return (norm.toDoubleOrNull() ?: ask.value).coerceIn(ask.min, ask.max)
    }
    fun bump(d: Double) { text = plain((parsed() + d).coerceIn(ask.min, ask.max), ask.decimals) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, containerColor = C.card, dragHandle = null) {
        Column(Modifier.padding(16.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(ask.title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StepButton("＋") { bump(ask.step) }
                OutlinedTextField(
                    text, { text = it }, Modifier.weight(1f),
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = C.lime, textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(keyboardType = if (ask.decimals) KeyboardType.Decimal else KeyboardType.Number),
                    suffix = ask.suffix.takeIf { it.isNotEmpty() }?.let { s -> @Composable { Text(s, color = C.soft) } },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = C.bg, unfocusedContainerColor = C.bg,
                        focusedBorderColor = C.lime, unfocusedBorderColor = C.line, cursorColor = C.lime
                    )
                )
                StepButton("－") { bump(-ask.step) }
            }
            if (ask.presets.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ask.presets.take(4).forEach { v ->
                        FilledTonalButton(
                            onClick = { text = plain(v, ask.decimals) },
                            modifier = Modifier.weight(1f).heightIn(min = 46.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = C.card2, contentColor = C.ink)
                        ) { Text(if (ask.decimals) ar(plain(v, true)) else fmt(v), fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1) }
                    }
                }
            }
            PrimaryButton("✓ تم") { ask.onDone(parsed()); onDismiss() }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(58.dp).clip(RoundedCornerShape(16.dp)).background(C.card2)
            .border(1.dp, C.line, RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 26.sp, color = C.lime, fontWeight = FontWeight.Bold) }
}

// ---------------- 3D stage ----------------

@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
fun Stage3D(goal: Int, progress: Double, modifier: Modifier = Modifier) {
    // Latest values, read by the page once it has loaded.
    val latest = remember { doubleArrayOf(0.0, 0.0, 0.0) } // goal, progress, ready
    latest[0] = goal.toDouble(); latest[1] = progress
    Box(modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp)).background(C.bg)) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(AColor.parseColor("#0b1410"))
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = true
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    overScrollMode = WebView.OVER_SCROLL_NEVER
                    setOnTouchListener { v, e ->
                        if (e.action == MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true)
                        false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            latest[2] = 1.0
                            view.evaluateJavascript("show(${latest[0].toInt()},${latest[1]})", null)
                        }
                    }
                    loadUrl("file:///android_asset/stage.html")
                }
            },
            update = { web -> if (latest[2] > 0) web.evaluateJavascript("show($goal,$progress)", null) },
            modifier = Modifier.matchParentSizeCompat()
        )
        Text(
            "👆 اسحب عشان تلف المجسم", color = C.soft, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp)
        )
    }
}

private fun Modifier.matchParentSizeCompat(): Modifier = this.fillMaxWidth().height(300.dp)

@Composable
fun Dot(color: Color) = Box(Modifier.size(10.dp).clip(CircleShape).background(color))

@Composable
fun Gap(h: Int = 12) = Spacer(Modifier.height(h.dp))

@Composable
fun HGap(w: Int = 10) = Spacer(Modifier.width(w.dp))

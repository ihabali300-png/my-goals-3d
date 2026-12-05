package com.ihab.goals3d

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// ---------------- tiny 3D engine (painter's algorithm, flat shading) ----------------

data class V3(val x: Double, val y: Double, val z: Double) {
    operator fun plus(o: V3) = V3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: V3) = V3(x - o.x, y - o.y, z - o.z)
    operator fun times(k: Double) = V3(x * k, y * k, z * k)
    infix fun dot(o: V3) = x * o.x + y * o.y + z * o.z
    infix fun cross(o: V3) = V3(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
    fun len() = sqrt(this dot this)
    fun norm(): V3 { val l = len(); return if (l < 1e-9) this else this * (1 / l) }
    fun rotX(a: Double) = V3(x, y * cos(a) - z * sin(a), y * sin(a) + z * cos(a))
    fun rotY(a: Double) = V3(x * cos(a) + z * sin(a), y, -x * sin(a) + z * cos(a))
    fun rotZ(a: Double) = V3(x * cos(a) - y * sin(a), x * sin(a) + y * cos(a), z)
}

enum class Mat { MATTE, METAL, GLASS, GHOST, GLOW }

class Face(val pts: List<V3>, val color: Color, val mat: Mat = Mat.MATTE, val alpha: Float = 1f)

private fun c(hex: Long) = Color(0xFF000000 or hex)
private val GHOST = Color(0xFF3A5C46)

private fun quad(a: V3, b: V3, cc: V3, d: V3, col: Color, m: Mat, al: Float = 1f) = Face(listOf(a, b, cc, d), col, m, al)

fun box(w: Double, h: Double, d: Double, x: Double, y: Double, z: Double, col: Color, m: Mat = Mat.MATTE, al: Float = 1f): List<Face> {
    val a = w / 2; val b = h / 2; val e = d / 2
    fun p(i: Double, j: Double, k: Double) = V3(x + i * a, y + j * b, z + k * e)
    return listOf(
        quad(p(-1.0, -1.0, 1.0), p(1.0, -1.0, 1.0), p(1.0, 1.0, 1.0), p(-1.0, 1.0, 1.0), col, m, al),
        quad(p(-1.0, -1.0, -1.0), p(-1.0, 1.0, -1.0), p(1.0, 1.0, -1.0), p(1.0, -1.0, -1.0), col, m, al),
        quad(p(-1.0, 1.0, -1.0), p(-1.0, 1.0, 1.0), p(1.0, 1.0, 1.0), p(1.0, 1.0, -1.0), col, m, al),
        quad(p(-1.0, -1.0, -1.0), p(1.0, -1.0, -1.0), p(1.0, -1.0, 1.0), p(-1.0, -1.0, 1.0), col, m, al),
        quad(p(1.0, -1.0, -1.0), p(1.0, 1.0, -1.0), p(1.0, 1.0, 1.0), p(1.0, -1.0, 1.0), col, m, al),
        quad(p(-1.0, -1.0, -1.0), p(-1.0, -1.0, 1.0), p(-1.0, 1.0, 1.0), p(-1.0, 1.0, -1.0), col, m, al)
    )
}

fun ghostBox(w: Double, h: Double, d: Double, x: Double, y: Double, z: Double) = box(w, h, d, x, y, z, GHOST, Mat.GHOST, .35f)

/** Torus in the XY plane; [arc] radians of the ring are built. */
fun torus(R: Double, r: Double, seg: Int, tube: Int, arc: Double, col: Color, m: Mat, center: V3 = V3(0.0, 0.0, 0.0), al: Float = 1f): List<Face> {
    val out = ArrayList<Face>()
    fun pt(u: Double, v: Double) = center + V3((R + r * cos(v)) * cos(u), (R + r * cos(v)) * sin(u), r * sin(v))
    for (i in 0 until seg) {
        val u0 = arc * i / seg; val u1 = arc * (i + 1) / seg
        for (j in 0 until tube) {
            val v0 = 2 * PI * j / tube; val v1 = 2 * PI * (j + 1) / tube
            out += quad(pt(u0, v0), pt(u1, v0), pt(u1, v1), pt(u0, v1), col, m, al)
        }
    }
    return out
}

fun sphere(r: Double, cx: Double, cy: Double, cz: Double, col: Color, m: Mat = Mat.MATTE, lat: Int = 7, lon: Int = 10): List<Face> {
    val out = ArrayList<Face>()
    fun pt(i: Int, j: Int): V3 {
        val t = PI * i / lat; val f = 2 * PI * j / lon
        return V3(cx + r * sin(t) * cos(f), cy + r * cos(t), cz + r * sin(t) * sin(f))
    }
    for (i in 0 until lat) for (j in 0 until lon) out += quad(pt(i, j), pt(i + 1, j), pt(i + 1, j + 1), pt(i, j + 1), col, m)
    return out
}

fun cylinder(rTop: Double, rBot: Double, h: Double, cx: Double, cy: Double, cz: Double, col: Color, m: Mat, n: Int = 14): List<Face> {
    val out = ArrayList<Face>()
    fun top(k: Int) = V3(cx + rTop * cos(2 * PI * k / n), cy + h / 2, cz + rTop * sin(2 * PI * k / n))
    fun bot(k: Int) = V3(cx + rBot * cos(2 * PI * k / n), cy - h / 2, cz + rBot * sin(2 * PI * k / n))
    for (k in 0 until n) out += quad(bot(k), bot(k + 1), top(k + 1), top(k), col, m)
    out += Face((0 until n).map { top(it) }, col, m)
    return out
}

/** 4-sided pyramid roof (three.js ConeGeometry(r,h,4) rotated 45° and squashed on z). */
fun roof(r: Double, h: Double, y: Double, zScale: Double, col: Color, m: Mat, al: Float = 1f): List<Face> {
    val apex = V3(0.0, y + h / 2, 0.0)
    val q = r / sqrt(2.0)
    val base = listOf(V3(q, y - h / 2, q * zScale), V3(-q, y - h / 2, q * zScale), V3(-q, y - h / 2, -q * zScale), V3(q, y - h / 2, -q * zScale))
    return (0 until 4).map { Face(listOf(base[it], base[(it + 1) % 4], apex), col, m, al) } + Face(base, col, m, al)
}

fun octa(r: Double, cy: Double, sy: Double, col: Color, m: Mat): List<Face> {
    val t = V3(0.0, cy + r * sy, 0.0); val b = V3(0.0, cy - r * sy, 0.0)
    val ring = listOf(V3(r, cy, 0.0), V3(0.0, cy, r), V3(-r, cy, 0.0), V3(0.0, cy, -r))
    return (0 until 4).flatMap { listOf(Face(listOf(ring[it], ring[(it + 1) % 4], t), col, m), Face(listOf(ring[it], b, ring[(it + 1) % 4]), col, m)) }
}

// ---------------- models (same stages as the web version) ----------------

class Model(val faces: List<Face>, val place: (V3, Double) -> V3, val sign: V3? = null)

fun buildRing(p: Double): Model {
    val f = ArrayList<Face>()
    f += torus(1.0, .12, 40, 6, 2 * PI, GHOST, Mat.GHOST, al = .45f).map { Face(it.pts.map { v -> v.rotZ(PI / 2) }, it.color, it.mat, it.alpha) }
    if (p > 0.005) f += torus(1.0, .14, 56, 10, 2 * PI * min(1.0, p), c(0xF5C542), Mat.METAL).map { Face(it.pts.map { v -> v.rotZ(PI / 2) }, it.color, it.mat) }
    if (p >= 1) {
        f += octa(.32, 1.32, 1.2, c(0xE0FBFF), Mat.GLOW)
        f += cylinder(.16, .22, .18, 0.0, 1.08, 0.0, c(0xF5C542), Mat.METAL)
    }
    return Model(f, { v, ry -> v.rotY(ry).rotX(.12) * .8 + V3(0.0, 1.05, 0.0) })
}

fun buildHouse(p: Double): Model {
    val f = ArrayList<Face>()
    val warm = if (p >= 1) c(0xE9D8B4) else c(0xB9BFBB)
    f += if (p >= .05) box(2.6, .15, 2.0, 0.0, .075, 0.0, c(0x6B7280)) else ghostBox(2.6, .15, 2.0, 0.0, .075, 0.0)
    f += if (p >= .25) box(2.4, 1.0, 1.8, 0.0, .65, 0.0, warm) else ghostBox(2.4, 1.0, 1.8, 0.0, .65, 0.0)
    f += if (p >= .45) box(2.4, .9, 1.8, 0.0, 1.6, 0.0, warm) else ghostBox(2.4, .9, 1.8, 0.0, 1.6, 0.0)
    f += if (p >= .65) roof(1.9, .9, 2.5, .8, c(0xB45309), Mat.MATTE) else roof(1.9, .9, 2.5, .8, GHOST, Mat.GHOST, .35f)
    if (p >= .85) {
        listOf(-.7 to .7, .7 to .7, -.7 to 1.6, 0.0 to 1.6, .7 to 1.6).forEach { (x, y) -> f += box(.42, .38, .05, x, y, .92, c(0x7DD3FC), Mat.GLASS) }
        f += box(.42, .7, .06, 0.0, .5, .92, c(0x7C4A1E))
    }
    if (p >= 1) {
        f += sphere(.38, 1.7, .75, .6, c(0x4D7C0F))
        f += box(.08, .5, .08, 1.7, .3, .6, c(0x7C4A1E))
    }
    return Model(f, { v, ry -> (v * .78).rotY(ry) })
}

fun buildShop(p: Double): Model {
    val f = ArrayList<Face>()
    val wall = c(0xD6D3D1)
    val W = 2.6; val D = 1.8; val H = 1.5
    f += if (p >= .05) box(W, .08, D, 0.0, .04, 0.0, c(0x57534E)) else ghostBox(W, .08, D, 0.0, .04, 0.0)
    f += if (p >= .2) box(W, H, .08, 0.0, H / 2 + .08, -D / 2, wall) else ghostBox(W, H, .08, 0.0, H / 2 + .08, -D / 2)
    if (p >= .35) {
        f += box(.08, H, D, -W / 2, H / 2 + .08, 0.0, wall)
        f += box(.08, H, D, W / 2, H / 2 + .08, 0.0, wall)
        f += Face(listOf(V3(-W / 2, .08, D / 2), V3(W / 2, .08, D / 2), V3(W / 2, H + .08, D / 2), V3(-W / 2, H + .08, D / 2)), c(0x9BD5FF), Mat.GLASS, .16f)
    } else {
        f += ghostBox(.08, H, D, -W / 2, H / 2 + .08, 0.0)
        f += ghostBox(.08, H, D, W / 2, H / 2 + .08, 0.0)
    }
    if (p >= .5) for (s in 0 until 3) {
        val y = .5 + s * .42
        f += box(1.8, .05, .32, 0.0, y, -D / 2 + .22, c(0xFAFAF9))
        for (k in 0 until 5) {
            val col = if (k % 2 == 1) c(0xF5C542) else c(0x111827)
            for (dx in listOf(-.07, .07)) f += torus(.05, .014, 8, 3, 2 * PI, col, Mat.METAL, V3(-.7 + k * .35 + dx, y + .08, -D / 2 + .26))
        }
    }
    if (p >= .7) {
        f += box(1.1, .55, .45, .4, .36, .35, c(0x1A2B22))
        f += box(.34, .3, .3, .65, .79, .35, c(0xE5E7EB))
        f += box(.22, .12, .02, .65, .86, .51, c(0x22D3EE), Mat.GLOW)
    }
    var sign: V3? = null
    if (p >= .9) {
        f += box(1.6, .38, .06, 0.0, H + .35, D / 2 + .02, c(0xA3E635), Mat.GLOW)
        sign = V3(0.0, H + .35, D / 2 + .06)
    }
    if (p >= 1) for (k in -1..1) f += sphere(.07, k * .8, H + .02, 0.0, c(0xFFF7C2), Mat.GLOW, 4, 6)
    return Model(f, { v, ry -> v.rotY(ry) }, sign)
}

// ---------------- renderer ----------------

private val EYE = V3(0.0, 2.6, 6.2)
private val TARGET = V3(0.0, 0.6, 0.0)
private val FWD = (TARGET - EYE).norm()
private val RIGHT = (FWD cross V3(0.0, 1.0, 0.0)).norm()
private val UP = RIGHT cross FWD
private val LIGHT = V3(3.0, 6.0, 4.0).norm()

private fun shade(col: Color, k: Double, spec: Double): Color {
    fun ch(v: Float) = (v * k + spec).coerceIn(0.0, 1.0).toFloat()
    return Color(ch(col.red), ch(col.green), ch(col.blue))
}

private class Drawn(val path: Path, val depth: Double, val color: Color, val alpha: Float, val ghost: Boolean)

fun DrawScope.drawModel(m: Model, ry: Double) {
    val fpx = (size.height / 2) / tan(Math.toRadians(19.0))
    val cx = size.width / 2; val cy = size.height / 2
    fun cam(v: V3) = V3((v - EYE) dot RIGHT, (v - EYE) dot UP, (v - EYE) dot FWD)
    fun scr(cv: V3) = Offset((cx + cv.x / cv.z * fpx).toFloat(), (cy - cv.y / cv.z * fpx).toFloat())

    // ground disc
    val ground = Path()
    for (i in 0..48) {
        val a = 2 * PI * i / 48
        val o = scr(cam(V3(2.6 * cos(a), 0.0, 2.6 * sin(a))))
        if (i == 0) ground.moveTo(o.x, o.y) else ground.lineTo(o.x, o.y)
    }
    ground.close()
    drawPath(ground, Color(0xFF14241B))

    val list = ArrayList<Drawn>(m.faces.size)
    for (face in m.faces) {
        val w = face.pts.map { m.place(it, ry) }
        val cv = w.map(::cam)
        if (cv.any { it.z < .1 }) continue
        var n = ((w[1] - w[0]) cross (w[2] - w[0])).norm()
        val center = w.reduce { a, b -> a + b } * (1.0 / w.size)
        if ((n dot (EYE - center)) < 0) n = n * -1.0
        val path = Path()
        cv.forEachIndexed { i, v -> val o = scr(v); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
        path.close()
        val diff = max(0.0, n dot LIGHT)
        val color = when (face.mat) {
            Mat.MATTE -> shade(face.color, .55 + .75 * diff, 0.0)
            Mat.METAL -> {
                val h = (LIGHT + (EYE - center).norm()).norm()
                shade(face.color, .45 + .7 * diff, .55 * max(0.0, n dot h).pow(18))
            }
            Mat.GLASS -> shade(face.color, .7 + .4 * diff, .25 * max(0.0, n dot LIGHT).pow(8))
            Mat.GLOW -> shade(face.color, .85 + .3 * diff, .05)
            Mat.GHOST -> face.color
        }
        list += Drawn(path, cam(center).z, color, face.alpha, face.mat == Mat.GHOST)
    }
    list.sortByDescending { it.depth }
    val stroke = Stroke(width = 1.2.dp.toPx())
    for (d in list) {
        if (d.ghost) drawPath(d.path, d.color.copy(alpha = d.alpha), style = stroke)
        else {
            drawPath(d.path, d.color, alpha = d.alpha)
            if (d.alpha >= 1f) drawPath(d.path, Color.Black.copy(alpha = .10f), style = Stroke(width = .6f))
        }
    }
}

@Composable
fun Stage3D(goal: Int, progress: Double, modifier: Modifier = Modifier) {
    val rot = remember { Animatable(0.6f) }
    val scope = rememberCoroutineScope()
    val model = remember(goal, progress) { listOf(::buildRing, ::buildHouse, ::buildShop)[goal](progress) }
    val tm = rememberTextMeasurer()
    val last = remember { intArrayOf(-1) }
    LaunchedEffect(goal, progress) {
        val target = rot.value
        rot.snapTo(target - if (last[0] != goal) 1.2f else .5f)
        last[0] = goal
        rot.animateTo(target, tween(900, easing = FastOutSlowInEasing))
    }
    Box(
        modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp))
            .background(Brush.radialGradient(listOf(Color(0xFF1D3326), C.bg), radius = 700f))
    ) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                val vt = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = { vt.resetTracking(); scope.launch { rot.stop() } },
                    onDragEnd = {
                        val v = vt.calculateVelocity().x * 0.012f
                        scope.launch { rot.animateDecay(v, exponentialDecay(frictionMultiplier = 1.6f)) }
                    }
                ) { change, dx ->
                    change.consume()
                    vt.addPosition(change.uptimeMillis, change.position)
                    scope.launch { rot.snapTo(rot.value + dx * 0.012f) }
                }
            }
        ) {
            val ry = rot.value.toDouble()
            drawModel(model, ry)
            model.sign?.let { s ->
                val world = model.place(s, ry)
                val facing = V3(0.0, 0.0, 1.0).rotY(ry)
                if ((facing dot (EYE - world).norm()) > .25) {
                    val fpx = (size.height / 2) / tan(Math.toRadians(19.0))
                    val cv = V3((world - EYE) dot RIGHT, (world - EYE) dot UP, (world - EYE) dot FWD)
                    val o = Offset((size.width / 2 + cv.x / cv.z * fpx).toFloat(), (size.height / 2 - cv.y / cv.z * fpx).toFloat())
                    val px = (0.26 / cv.z * fpx).toFloat()
                    val t = tm.measure("المحل", TextStyle(color = C.limeInk, fontSize = (px / density).sp, fontWeight = FontWeight.ExtraBold))
                    drawText(t, topLeft = Offset(o.x - t.size.width / 2f, o.y - t.size.height / 2f))
                }
            }
        }
        Text("👆 اسحب عشان تلف المجسم", color = C.soft, fontSize = 12.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
    }
}

@Suppress("unused")
private fun unusedAbs(x: Double) = abs(x)

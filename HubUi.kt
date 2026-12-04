package com.example.chartmesi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

// شش نقطه کانال: سه تا روی خط بالا (چپ، وسط، راست) و سه تا روی خط پایین
// نقطه وسط روی بخشی از خط است که روی صفحه دیده می‌شود
fun hubHandles(g: HubGeo, w: Float): List<Offset> {
    val a = maxOf(g.xL, 0f)
    val b = minOf(g.xR, w)
    val mx = (a + b) / 2f
    val k = if (g.xR != g.xL) (mx - g.xL) / (g.xR - g.xL) else 0.5f
    val um = g.uL + (g.uR - g.uL) * k
    val lm = g.lL + (g.lR - g.lL) * k
    return listOf(
        Offset(g.xL, g.uL), Offset(mx, um), Offset(g.xR, g.uR),
        Offset(g.xL, g.lL), Offset(mx, lm), Offset(g.xR, g.lR)
    )
}

// کشیدن همه کانال‌های همین تایم‌فریم، هر کدام با رنگ خودش
// کانال انتخاب‌شده ضخیم‌تر است و شش نقطه دارد
fun drawHub(scope: DrawScope, hub: ChannelHub, tfSec: Long) {
    val v = hub.view ?: return
    scope.clipRect(0f, 0f, v.w, v.h) {
        for (c in hub.list) {
            if (c.tfSec != tfSec) continue
            val g = hub.geoOf(c, v) ?: continue
            val col = Color(c.color)
            val sel = c.id == hub.selId
            val path = Path()
            path.moveTo(g.xL, g.uL)
            path.lineTo(g.xR, g.uR)
            path.lineTo(g.xR, g.lR)
            path.lineTo(g.xL, g.lL)
            path.close()
            drawPath(path, col.copy(alpha = 0.14f))
            val sw = if (sel) 4f else 2.5f
            drawLine(col, Offset(g.xL, g.uL), Offset(g.xR, g.uR), sw)
            drawLine(col, Offset(g.xL, g.lL), Offset(g.xR, g.lR), sw)
            if (sel) {
                val r = 7.dp.toPx()
                for (p in hubHandles(g, v.w)) {
                    drawCircle(Color.White, r, p)
                    drawCircle(col, r, p, style = Stroke(3f))
                }
            }
        }
        // نقطه‌هایی که در حالت دستی تا الان لمس شده‌اند
        for (pt in hub.pts) {
            val x = v.w - (v.endIdx - pt.first + 0.5f) * v.cw
            drawCircle(Color(hub.color), 5.dp.toPx(), Offset(x, hub.yAt(v, pt.second)))
        }
    }
}

// کدام کانال زیر انگشت است؟ شماره کانال را می‌دهد، یا ۱- اگر هیچ‌کدام
fun hubPick(hub: ChannelHub, v: ChartView, tfSec: Long, x: Float, y: Float, pad: Float): Int {
    for (c in hub.list.reversed()) {
        if (c.tfSec != tfSec) continue
        val g = hub.geoOf(c, v) ?: continue
        if (x < g.xL - pad || x > g.xR + pad) continue
        val f = if (g.xR != g.xL) (x - g.xL) / (g.xR - g.xL) else 0f
        val uy = g.uL + (g.uR - g.uL) * f
        val ly = g.lL + (g.lR - g.lL) * f
        if (y >= minOf(uy, ly) - pad && y <= maxOf(uy, ly) + pad) return c.id
    }
    return -1
}

// آیا انگشت روی یکی از شش نقطه کانال انتخاب‌شده است؟
fun hubGrab(hub: ChannelHub, v: ChartView, tfSec: Long, p: Offset, r: Float): HubGrab? {
    val sel = hub.list.firstOrNull { it.id == hub.selId && it.tfSec == tfSec } ?: return null
    val g = hub.geoOf(sel, v) ?: return null
    val hs = hubHandles(g, v.w)
    var best = -1
    var bd = r
    for (i in hs.indices) {
        val d = (hs[i] - p).getDistance()
        if (d < bd) {
            bd = d
            best = i
        }
    }
    if (best < 0) return null
    val pL = barPos(v.candles, sel.tL, v.tfSec)
    val pR = barPos(v.candles, sel.tR, v.tfSec)
    val hp = when (best) {
        2, 5 -> pR
        1, 4 -> (pL + pR) / 2
        else -> pL
    }
    val hv = if (best == 2) sel.uR else sel.uL
    return HubGrab(sel, best, pL, pR, hp, hv, p.x, p.y)
}
// کشیدن یکی از شش نقطه: کانال را از روی کانال اولِ شروع کشیدن دوباره می‌سازد
fun hubApply(hub: ChannelHub, v: ChartView, g: HubGrab, dx: Float, dy: Float) {
    val o = g.orig
    val dBar = dx.toDouble() / v.cw
    val dPrice = -dy.toDouble() / v.h * v.span
    val a0 = g.pL
    val b0 = g.pR
    val slope = if (b0 > a0) (o.uR - o.uL) / (b0 - a0) else 0.0
    val minGap = v.span * 0.01
    val n: HubChan = when (g.kind) {
        0 -> {
            val l = minOf((a0 + dBar).roundToInt(), (b0 - 2).roundToInt())
            o.copy(tL = timeAt(v.candles, l, v.tfSec), uL = o.uL + dPrice)
        }
        2 -> {
            val r = maxOf((b0 + dBar).roundToInt(), (a0 + 2).roundToInt())
            o.copy(tR = timeAt(v.candles, r, v.tfSec), uR = o.uR + dPrice)
        }
        3 -> {
            val l = minOf((a0 + dBar).roundToInt(), (b0 - 2).roundToInt())
            o.copy(
                tL = timeAt(v.candles, l, v.tfSec),
                uL = o.uL + slope * (l - a0),
                gap = maxOf(o.gap - dPrice, minGap)
            )
        }
        5 -> {
            val r = maxOf((b0 + dBar).roundToInt(), (a0 + 2).roundToInt())
            o.copy(
                tR = timeAt(v.candles, r, v.tfSec),
                uR = o.uR + slope * (r - b0),
                gap = maxOf(o.gap - dPrice, minGap)
            )
        }
        else -> {
            val s = dBar.roundToInt()
            o.copy(
                tL = timeAt(v.candles, a0.roundToInt() + s, v.tfSec),
                tR = timeAt(v.candles, b0.roundToInt() + s, v.tfSec),
                uL = o.uL + dPrice,
                uR = o.uR + dPrice
            )
        }
    }
    hub.list = hub.list.map { if (it.id == o.id) n else it }
}

// لمس ساده: انتخاب کانال، یا گذاشتن نقطه در حالت دستی
fun hubTap(hub: ChannelHub, v: ChartView, tfSec: Long, p: Offset, pad: Float) {
    if (v.candles.isEmpty() || p.x > v.w || p.y > v.h) return
    if (!hub.manual) {
        hub.selId = hubPick(hub, v, tfSec, p.x, p.y, pad)
        hub.msg = ""
        return
    }
    val k = (v.endIdx + 0.5f - (v.w - p.x) / v.cw).roundToInt()
    val price = v.lo + (v.h - p.y) / v.h * v.span
    hub.pts = hub.pts + Pair(k, price)
    if (hub.pts.size < 3) return
    val (k1, p1) = hub.pts[0]
    val (k2, p2) = hub.pts[1]
    val (k3, p3) = hub.pts[2]
    val s = if (k2 != k1) (p2 - p1) / (k2 - k1) else 0.0
    val other = p3 - s * (k3 - k1)
    val left = minOf(k1, k2, k3)
    var right = maxOf(k1, k2, k3)
    if (right - left < 2) right = left + 2
    val l1 = p1 + s * (left - k1)
    val o1 = other + s * (left - k1)
    val uL = maxOf(l1, o1)
    val uR = uL + s * (right - left)
    val gap = maxOf(abs(l1 - o1), v.span * 0.01)
    hub.addChan(
        HubChan(
            hub.newId(), tfSec,
            timeAt(v.candles, left, v.tfSec), timeAt(v.candles, right, v.tfSec),
            uL, uR, gap, tfColor(tfSec)
        )
    )
    hub.manual = false
    hub.pts = emptyList()
    hub.msg = ""
}

// وقتی انگشت روی یک نقطه است: تا برداشتن انگشت دنبالش می‌کند
private suspend fun AwaitPointerEventScope.hubDragLoop(
    hub: ChannelHub,
    v: ChartView,
    g: HubGrab,
    down: PointerInputChange
) {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val c = event.changes.firstOrNull { it.id == down.id } ?: return
        if (!c.pressed) {
            c.consume()
            return
        }
        hubApply(hub, v, g, c.position.x - g.offX, c.position.y - g.offY)
        c.consume()
    }
}

// وقتی انگشت روی نقطه نیست: اگر لمس ساده بود، انتخاب یا نقطه‌گذاری
private suspend fun AwaitPointerEventScope.hubTapLoop(
    hub: ChannelHub,
    v: ChartView,
    tfSec: Long,
    down: PointerInputChange
) {
    var moved = false
    val slop = viewConfiguration.touchSlop
    val pad = 16.dp.toPx()
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        if (event.changes.size > 1) moved = true
        val c = event.changes.firstOrNull { it.id == down.id } ?: return
        if ((c.position - down.position).getDistance() > slop) moved = true
        if (!c.pressed) {
            if (!moved) hubTap(hub, v, tfSec, down.position, pad)
            return
        }
    }
}

// این را به چارت وصل می‌کنیم: لمس و کشیدن نقطه‌ها
fun Modifier.hubTouch(hub: ChannelHub?, tfSec: Long): Modifier {
    if (hub == null) return this
    return pointerInput(hub, tfSec) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val v = hub.view
            if (v == null || v.candles.isEmpty() || down.position.x > v.w || LineGate.hit) return@awaitEachGesture
            val g = if (hub.manual) null else hubGrab(hub, v, tfSec, down.position, 22.dp.toPx())
            if (g != null) {
                down.consume()
                hubDragLoop(hub, v, g, down)
            } else {
                hubTapLoop(hub, v, tfSec, down)
            }
        }
    }
}
package com.example.chartmesi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

// گرفتن نقطه یا خط کانال انتخاب‌شده
// اول شش نقطه (با ناحیه لمس بزرگ)، بعد خود خط‌های کانال برای جابه‌جایی کل کانال (kind = 6)
fun hubGrab2(
    hub: ChannelHub,
    v: ChartView,
    tfSec: Long,
    p: Offset,
    r: Float,
    pad: Float
): HubGrab? {
    val h = hubGrab(hub, v, tfSec, p, r)
    if (h != null) return h
    val sel = hub.list.firstOrNull { it.id == hub.selId && it.tfSec == tfSec } ?: return null
    val g = hub.geoOf(sel, v) ?: return null
    if (p.x < g.xL - pad || p.x > g.xR + pad) return null
    val f = if (g.xR != g.xL) (p.x - g.xL) / (g.xR - g.xL) else 0f
    val uy = g.uL + (g.uR - g.uL) * f
    val ly = g.lL + (g.lR - g.lL) * f
    if (abs(p.y - uy) > pad && abs(p.y - ly) > pad) return null
    val pL = barPos(v.candles, sel.tL, v.tfSec)
    val pR = barPos(v.candles, sel.tR, v.tfSec)
    return HubGrab(sel, 6, pL, pR, pL, sel.uL, p.x, p.y)
}

// کشیدن: دایره وسط خط بالا فقط خط بالا را می‌برد، دایره وسط خط پایین فقط خط پایین را
// بقیه حالت‌ها (شش نقطه و خط کانال) همان hubApply قبلی است
fun hubApply2(hub: ChannelHub, v: ChartView, g: HubGrab, dx: Float, dy: Float) {
    if (g.kind != 1 && g.kind != 4) {
        hubApply(hub, v, g, dx, dy)
        return
    }
    val o = g.orig
    val dPrice = -dy.toDouble() / v.h * v.span
    val minGap = v.span * 0.01
    val ng = if (g.kind == 1) maxOf(o.gap + dPrice, minGap) else maxOf(o.gap - dPrice, minGap)
    val n = if (g.kind == 1) {
        val sh = ng - o.gap
        o.copy(uL = o.uL + sh, uR = o.uR + sh, gap = ng)
    } else {
        o.copy(gap = ng)
    }
    hub.list = hub.list.map { if (it.id == o.id) n else it }
}

// وقتی انگشت روی نقطه یا خط است: تا برداشتن انگشت دنبالش می‌کند
private suspend fun AwaitPointerEventScope.hubDragLoop2(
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
        hubApply2(hub, v, g, c.position.x - g.offX, c.position.y - g.offY)
        c.consume()
    }
}

// وقتی انگشت روی نقطه یا خط نیست: اگر لمس ساده بود، انتخاب یا نقطه‌گذاری
private suspend fun AwaitPointerEventScope.hubTapLoop2(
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

// جای hubTouch قبلی: ناحیه لمس نقطه‌ها ۳۶ و ناحیه لمس خط ۱۸ (واحد dp)
fun Modifier.hubTouch2(hub: ChannelHub?, tfSec: Long): Modifier {
    if (hub == null) return this
    return pointerInput(hub, tfSec) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val v = hub.view
            if (v == null || v.candles.isEmpty() || down.position.x > v.w || LineGate.hit) return@awaitEachGesture
            val g = if (hub.manual) null else hubGrab2(hub, v, tfSec, down.position, 36.dp.toPx(), 18.dp.toPx())
            if (g != null) {
                down.consume()
                hubDragLoop2(hub, v, g, down)
            } else {
                hubTapLoop2(hub, v, tfSec, down)
            }
        }
    }
}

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
import kotlin.math.roundToInt

// کشیدن یکی از نقطه‌های خط: خط را از روی خطِ اولِ شروع کشیدن دوباره می‌سازد
fun lineApply(hub: LineHub, v: ChartView, g: LineGrab, dx: Float, dy: Float, edge: Float) {
    val o = g.orig
    val hs = lineHandles(v, o, edge)
    val i = g.which.coerceIn(0, hs.size - 1)
    val x = hs[i].x + dx
    val y = hs[i].y + dy
    val k = (v.endIdx + 0.5f - (v.w - x) / v.cw).roundToInt()
    val price = v.lo + (v.h - y) / v.h * v.span
    val t = timeAt(v.candles, k, v.tfSec)
    val n: LineItem = when {
        o.kind == 1 -> o.copy(t1 = t, t2 = t, p1 = price, p2 = price)
        i == 0 -> o.copy(t1 = t, p1 = price)
        else -> o.copy(t2 = t, p2 = price)
    }
    hub.list = hub.list.map { if (it.id == o.id) n else it }
}

// لمس ساده: گذاشتن خط (اگر در حالت گذاشتن هستیم) یا انتخاب خط
fun lineTap(
    lines: LineHub,
    hub: ChannelHub?,
    v: ChartView,
    tfSec: Long,
    p: Offset,
    pad: Float
) {
    if (v.candles.isEmpty() || p.x > v.w || p.y > v.h) return
    if (lines.mode != 0) {
        lines.place(v, tfSec, p.x, p.y)
        return
    }
    val id = linePick(lines, v, tfSec, p.x, p.y, pad)
    lines.selId = id
    lines.msg = ""
    if (id != -1) hub?.selId = -1
}

// وقتی انگشت روی یک نقطه است: تا برداشتن انگشت دنبالش می‌کند
private suspend fun AwaitPointerEventScope.lineDragLoop(
    lines: LineHub,
    g: LineGrab,
    down: PointerInputChange,
    edge: Float
) {
    while (true) {
        val event = awaitPointerEvent(PointerEventPass.Initial)
        val c = event.changes.firstOrNull { it.id == down.id } ?: return
        if (!c.pressed) {
            c.consume()
            return
        }
        val v = lines.view
        if (v != null && v.candles.isNotEmpty()) {
            lineApply(lines, v, g, c.position.x - g.offX, c.position.y - g.offY, edge)
        }
        c.consume()
    }
}

// وقتی انگشت روی نقطه نیست: اگر لمس ساده بود، انتخاب یا گذاشتن خط
private suspend fun AwaitPointerEventScope.lineTapLoop(
    lines: LineHub,
    hub: ChannelHub?,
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
            if (!moved) lineTap(lines, hub, v, tfSec, down.position, pad)
            return
        }
    }
}

// این را به چارت وصل می‌کنیم: لمس و کشیدن خط‌ها
// باید قبل از hubTouch بیاید تا اول لمس را ببیند
fun Modifier.lineTouch(lines: LineHub?, hub: ChannelHub?, tfSec: Long): Modifier {
    if (lines == null) return this
    return pointerInput(lines, hub, tfSec) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            LineGate.hit = false
            val v = lines.view
            if (v == null || v.candles.isEmpty()) return@awaitEachGesture
            if (down.position.x > v.w || down.position.y > v.h) return@awaitEachGesture
            if (hub != null && hub.manual) {
                if (lines.mode != 0) lines.cancelMode()
                return@awaitEachGesture
            }
            val edge = 24.dp.toPx()
            if (lines.mode != 0) {
                LineGate.hit = true
                lineTapLoop(lines, hub, v, tfSec, down)
                return@awaitEachGesture
            }
            val g = lineGrab(lines, v, tfSec, down.position, 22.dp.toPx(), edge)
            if (g != null) {
                LineGate.hit = true
                down.consume()
                lineDragLoop(lines, g, down, edge)
                return@awaitEachGesture
            }
            val id = linePick(lines, v, tfSec, down.position.x, down.position.y, 16.dp.toPx())
            if (id != -1) LineGate.hit = true
            lineTapLoop(lines, hub, v, tfSec, down)
        }
    }
}

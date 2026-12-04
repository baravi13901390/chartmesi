package com.example.chartmesi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import kotlin.math.abs

// جای افقی یک زمان روی چارت (به پیکسل)
fun lineX(v: ChartView, t: Long): Float {
    val pos = barPos(v.candles, t, v.tfSec)
    return (v.w - (v.endIdx + 0.5 - pos) * v.cw).toFloat()
}

// جای عمودی یک قیمت روی چارت (به پیکسل)
fun lineY(v: ChartView, p: Double): Float {
    return (v.h - (p - v.lo) / v.span * v.h).toFloat()
}

// دو سر یک خط روی صفحه. در خط افقی هر دو سر هم‌ارتفاع‌اند
fun linePts(v: ChartView, ln: LineItem): Pair<Offset, Offset> {
    val a = Offset(lineX(v, ln.t1), lineY(v, ln.p1))
    val b = Offset(lineX(v, ln.t2), lineY(v, ln.p2))
    return Pair(a, b)
}

// نقطه‌هایی که می‌شود گرفت و کشید
// خط دو نقطه‌ای دو تا دارد. خط افقی یکی دارد که همیشه داخل صفحه می‌ماند
fun lineHandles(v: ChartView, ln: LineItem, edge: Float): List<Offset> {
    val (a, b) = linePts(v, ln)
    if (ln.kind == 1) {
        val hi = maxOf(v.w - edge, edge)
        return listOf(Offset(a.x.coerceIn(edge, hi), a.y))
    }
    return listOf(a, b)
}

// کشیدن همه خط‌های همین تایم‌فریم، هر کدام با رنگ خودش
// خط انتخاب‌شده ضخیم‌تر است و نقطه‌هایش دیده می‌شود
fun drawLineItems(scope: DrawScope, hub: LineHub, tfSec: Long) {
    val v = hub.view ?: return
    if (v.candles.isEmpty()) return
    scope.clipRect(0f, 0f, v.w, v.h) {
        val r = 7.dp.toPx()
        val edge = 24.dp.toPx()
        for (ln in hub.list) {
            if (ln.tfSec != tfSec) continue
            val col = Color(ln.color)
            val sel = ln.id == hub.selId
            val sw = if (sel) 4f else 2.5f
            val (a, b) = linePts(v, ln)
            if (ln.kind == 1) {
                drawLine(col, Offset(0f, a.y), Offset(v.w, a.y), sw)
            } else {
                drawLine(col, a, b, sw)
            }
            if (sel) {
                for (p in lineHandles(v, ln, edge)) {
                    drawCircle(Color.White, r, p)
                    drawCircle(col, r, p, style = Stroke(3f))
                }
            }
        }
        // نقطه اولِ خطی که هنوز تمام نشده
        val f = hub.first
        if (f != null) {
            val x = v.w - (v.endIdx - f.first + 0.5f) * v.cw
            drawCircle(Color(hub.color), 5.dp.toPx(), Offset(x, lineY(v, f.second)))
        }
    }
}

// فاصله یک نقطه تا پاره‌خط ab
private fun lineSegDist(x: Float, y: Float, a: Offset, b: Offset): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len2 = dx * dx + dy * dy
    var t = if (len2 > 0f) ((x - a.x) * dx + (y - a.y) * dy) / len2 else 0f
    t = t.coerceIn(0f, 1f)
    return Offset(x - (a.x + t * dx), y - (a.y + t * dy)).getDistance()
}

// کدام خط زیر انگشت است؟ شماره خط را می‌دهد، یا ۱- اگر هیچ‌کدام
fun linePick(hub: LineHub, v: ChartView, tfSec: Long, x: Float, y: Float, pad: Float): Int {
    if (v.candles.isEmpty()) return -1
    for (ln in hub.list.reversed()) {
        if (ln.tfSec != tfSec) continue
        val (a, b) = linePts(v, ln)
        val d = if (ln.kind == 1) abs(y - a.y) else lineSegDist(x, y, a, b)
        if (d <= pad) return ln.id
    }
    return -1
}

// آیا انگشت روی یکی از نقطه‌های خط انتخاب‌شده است؟
fun lineGrab(
    hub: LineHub,
    v: ChartView,
    tfSec: Long,
    p: Offset,
    r: Float,
    edge: Float
): LineGrab? {
    if (v.candles.isEmpty()) return null
    val sel = hub.list.firstOrNull { it.id == hub.selId && it.tfSec == tfSec } ?: return null
    val hs = lineHandles(v, sel, edge)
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
    return LineGrab(sel, best, p.x, p.y)
}

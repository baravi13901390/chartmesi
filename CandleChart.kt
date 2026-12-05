package com.example.chartmesi
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val UpColor = Color(0xFF089981)
private val DownColor = Color(0xFFF23645)
private val GridColor = Color(0xFFE6E8EB)

@Composable
fun CandleChart(candles: List<Candle>, tfSeconds: Long, modifier: Modifier = Modifier, ch: ChannelState? = null, hub: ChannelHub? = null, lines: LineHub? = null) {
    var visible by remember { mutableStateOf(80f) }
    var shift by remember { mutableStateOf(-12f) }; var yZoom by remember { mutableStateOf(1f) }; var yShift by remember { mutableStateOf(0.0) }; val spanRef = remember { doubleArrayOf(1.0) }; val axisFlag = remember { BooleanArray(1) }; val lockRef = remember(tfSeconds) { doubleArrayOf(0.0, 0.0, 0.0) }
    val count by rememberUpdatedState(candles.size); androidx.compose.runtime.LaunchedEffect(ChartReset.n) { visible = 80f; shift = -12f; yZoom = 1f; yShift = 0.0; lockRef[0] = 0.0 }
    val paint = remember { Paint().apply { isAntiAlias = true } }
    val fmt = remember(tfSeconds) {
        SimpleDateFormat(if (tfSeconds >= 86400) "MM/dd" else "HH:mm", Locale.US)
    }
    Canvas(
        modifier = modifier.fingerCount().lineTouch(lines, hub, tfSeconds).hubTouch2(hub, tfSeconds).channelTaps(ch).axisDrag(axisFlag, { dy -> yZoom = (yZoom * kotlin.math.exp(-dy * 0.004f)).coerceIn(0.1f, 20f) }, { yZoom = 1f; yShift = 0.0; lockRef[0] = 0.0 }).pointerInput(Unit) {
            detectTransformGestures { centroid, pan, zoom, _ -> if (axisFlag[0]) return@detectTransformGestures
                val cw = (size.width - 74.dp.toPx()) / visible
                val wd = size.width - 74.dp.toPx(); val idxC = (count - 1 - shift) + 0.5f - (wd - centroid.x) / cw; visible = (visible / zoom).coerceIn(15f, 400f); val endNew = idxC - 0.5f + (wd - centroid.x) / (wd / visible); shift = (count - 1) - endNew; yShift += (if (Fingers.n < 2) pan.y.also { lockRef[0] = 1.0 } else 0f) / size.height * spanRef[0]
                val maxShift = (count - 10).coerceAtLeast(0).toFloat()
                shift = (shift + pan.x / (wd / visible)).coerceIn(-30f, maxShift)
            }
        }
    ) {
        val axisW = 74.dp.toPx()
        val bottomH = 22.dp.toPx()
        val w = size.width - axisW
        val h = size.height - bottomH
        if (candles.isEmpty() || w <= 0f || h <= 0f) return@Canvas
        val maxShift = (candles.size - 10).coerceAtLeast(0).toFloat()
        val sh = shift.coerceIn(-30f, maxShift).roundToInt()
        val cw = w / visible
        val endIdx = candles.size - 1 - sh
        val last = endIdx.coerceAtMost(candles.size - 1)
        val first = (endIdx - visible.toInt()).coerceAtLeast(0)
        if (first > last) return@Canvas
        var lo = Double.MAX_VALUE
        var hi = -Double.MAX_VALUE
        for (k in first..last) {
            if (candles[k].low < lo) lo = candles[k].low
            if (candles[k].high > hi) hi = candles[k].high
        }
        val pad = (hi - lo) * 0.08 + 0.000001
        lo -= pad
        hi += pad; if (lockRef[0] == 0.0 || hi < lockRef[1] || lo > lockRef[2]) { lockRef[0] = 0.0; lockRef[1] = lo; lockRef[2] = hi } else { lo = lockRef[1]; hi = lockRef[2] }; val mid = (lo + hi) / 2 + yShift; val half = (hi - lo) / 2 / yZoom; lo = mid - half; hi = mid + half; spanRef[0] = hi - lo
        val span = hi - lo; ch?.view = ChartView(w, h, cw, endIdx, lo, span, candles, tfSeconds)
        fun yOf(p: Double): Float = (h - (p - lo) / span * h).toFloat()
        val native = drawContext.canvas.nativeCanvas; drawContext.canvas.save(); drawContext.canvas.clipRect(0f, 0f, size.width, h)
        paint.textSize = 10.sp.toPx()
        paint.color = android.graphics.Color.DKGRAY
        for (g in niceTicks(lo, hi)) {
            val price = g
            val y = yOf(price)
            drawLine(GridColor, Offset(0f, y), Offset(w, y), 1f)
            native.drawText(money(price), w + 6.dp.toPx(), y + 4.dp.toPx(), paint)
        }
        for (k in first..last) {
            val c = candles[k]
            val x = w - (endIdx - k + 0.5f) * cw
            val col = if (c.close >= c.open) UpColor else DownColor
            drawLine(col, Offset(x, yOf(c.high)), Offset(x, yOf(c.low)), 1.5f)
            val top = yOf(maxOf(c.open, c.close))
            val bot = yOf(minOf(c.open, c.close))
            drawRect(col, Offset(x - cw * 0.35f, top), Size(cw * 0.7f, maxOf(bot - top, 1.5f)))
        }
        drawContext.canvas.restore(); paint.color = android.graphics.Color.GRAY
        val step = (visible / 5f).toInt().coerceAtLeast(1)
        var t = last
        while (t >= first) {
            val x = w - (endIdx - t + 0.5f) * cw
            native.drawText(fmt.format(Date(candles[t].time * 1000)), x - 14.dp.toPx(), size.height - 6.dp.toPx(), paint)
            t -= step
        }
        hub?.let { it.view = ChartView(w, h, cw, endIdx, lo, span, candles, tfSeconds); drawHubAll(this, it, tfSeconds); lines?.let { l -> l.view = ChartView(w, h, cw, endIdx, lo, span, candles, tfSeconds); drawLineItems(this, l, tfSeconds) } }; ch?.let { drawChannel(this, it, candles, tfSeconds, endIdx, w, h, cw) { p -> yOf(p) } }; if (last == candles.size - 1 && candles[last].close in lo..hi) {
            val lc = candles[last]
            val ly = yOf(lc.close)
            val col = if (lc.close >= lc.open) UpColor else DownColor
            drawLine(col, Offset(0f, ly), Offset(w, ly), 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            drawRect(col, Offset(w, ly - 9.dp.toPx()), Size(axisW, 18.dp.toPx()))
            paint.color = android.graphics.Color.WHITE
            native.drawText(money(lc.close), w + 6.dp.toPx(), ly + 4.dp.toPx(), paint)
        }
    }
}

package com.example.chartmesi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

// خط‌های قیمت با فاصله گرد: ۱ و ۲ و ۵ ضرب در ۱۰ به توان هر عدد
fun niceTicks(lo: Double, hi: Double): List<Double> {
    val span = hi - lo
    if (span <= 0.0) return emptyList()
    val raw = span / 10.0
    val mag = 10.0.pow(floor(log10(raw)))
    val f = raw / mag
    val m = if (f <= 1.0) 1.0 else if (f <= 2.0) 2.0 else if (f <= 5.0) 5.0 else 10.0
    val step = m * mag
    val first = ceil(lo / step)
    val out = ArrayList<Double>()
    var i = 0
    while (first + i <= hi / step && i < 40) {
        out.add((first + i) * step)
        i++
    }
    return out
}

// کشیدن انگشت روی اعداد قیمت: بزرگ و کوچک کردن عمودی
// دو بار لمس سریع روی اعداد: برگشت به حالت خودکار
fun Modifier.axisDrag(
    flag: BooleanArray,
    onDrag: (Float) -> Unit,
    onReset: () -> Unit
): Modifier = pointerInput(Unit) {
    var lastTap = 0L
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.position.x < size.width - 74.dp.toPx()) {
            flag[0] = false
            return@awaitEachGesture
        }
        flag[0] = true
        var moved = false
        var prev = down.position.y
        while (true) {
            val event = awaitPointerEvent()
            val c = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!c.pressed) break
            val dy = c.position.y - prev
            if (dy != 0f) {
                moved = true
                onDrag(dy)
                c.consume()
            }
            prev = c.position.y
        }
        flag[0] = false
        if (!moved) {
            val now = System.currentTimeMillis()
            if (now - lastTap < 400) onReset()
            lastTap = now
        }
    }
}

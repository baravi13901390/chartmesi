package com.example.chartmesi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.sp

// لمس چارت برای کشیدن کانال دستی
fun Modifier.channelTaps(ch: ChannelState?): Modifier =
    pointerInput(ch) { detectTapGestures { o -> ch?.tap(o.x, o.y) } }

// کشیدن کانال روی چارت: دو خط و فضای زرد بین آن‌ها
fun drawChannel(
    scope: DrawScope,
    st: ChannelState,
    candles: List<Candle>,
    tfSec: Long,
    endIdx: Int,
    w: Float,
    h: Float,
    cw: Float,
    yOf: (Double) -> Float
) {
    val c = st.chan ?: return
    if (candles.isEmpty()) return
    val p0 = barPos(candles, c.t0, tfSec)
    val xStart = maxOf((w - (endIdx - p0 + 0.5) * cw).toFloat(), 0f)
    val posS = endIdx + 0.5 - (w - xStart) / cw
    val posE = endIdx + 0.5
    val uS = yOf(c.upper0 + c.slope * (posS - p0))
    val uE = yOf(c.upper0 + c.slope * (posE - p0))
    val lS = yOf(c.lower0 + c.slope * (posS - p0))
    val lE = yOf(c.lower0 + c.slope * (posE - p0))
    scope.clipRect(0f, 0f, w, h) {
        val path = Path()
        path.moveTo(xStart, uS)
        path.lineTo(w, uE)
        path.lineTo(w, lE)
        path.lineTo(xStart, lS)
        path.close()
        drawPath(path, Color(0x33FFC107))
        drawLine(Color(0xFFFFA000), Offset(xStart, uS), Offset(w, uE), 3f)
        drawLine(Color(0xFFFFA000), Offset(xStart, lS), Offset(w, lE), 3f)
    }
}

// ردیف دکمه‌های کانال و متن وضعیت
@Composable
fun ChannelBar(state: ChartState, ch: ChannelState) {
    LaunchedEffect(state.mithqal, state.bubble, state.tf) { ch.clear() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        Pill("کانال خودکار", false) { ch.auto(state.shown) }
        Pill("۱۰", ch.len == 10) { ch.len = 10 }
        Pill("۱۵", ch.len == 15) { ch.len = 15 }
        Pill("دستی", ch.manual) { ch.startManual() }
        Pill("پاک", false) { ch.clear() }
    }
    Text(
        ch.statusText(state.shown, state.tf.seconds),
        fontSize = 12.sp,
        color = Color.DarkGray
    )
}

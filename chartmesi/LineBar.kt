package com.example.chartmesi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val lineColors = listOf(
    0xFF2962FF, 0xFFF23645, 0xFF089981, 0xFFFFA000,
    0xFF9C27B0, 0xFF00BCD4, 0xFFE91E63, 0xFF424242
)

// نوار خط: دکمه‌ها، رنگ‌ها و متن راهنما
@Composable
fun LineBar(state: ChartState, lines: LineHub, hub: ChannelHub) {
    // اگر گرم یا مثقال یا حباب عوض شود، قیمت‌ها عوض می‌شوند و خط‌ها بی‌معنی می‌شوند
    LaunchedEffect(state.mithqal, state.bubble) { lines.clearAll() }
    // اگر تایم‌فریم عوض شود، گذاشتن نیمه‌کاره خط لغو می‌شود
    LaunchedEffect(state.tf) { lines.cancelMode() }
    val tfSec = state.tf.seconds
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        Pill("خط", lines.mode == 1) {
            if (lines.mode == 1) {
                lines.cancelMode()
            } else {
                hub.manual = false
                hub.pts = emptyList()
                hub.selId = -1
                lines.startLine()
            }
        }
        Pill("افقی", lines.mode == 2) {
            if (lines.mode == 2) {
                lines.cancelMode()
            } else {
                hub.manual = false
                hub.pts = emptyList()
                hub.selId = -1
                lines.startHoriz()
            }
        }
        Pill("پاک خط", false) { lines.clearSel(tfSec) }
        Pill("پاک همه خط", false) { lines.clearTf(tfSec) }
        Pill("حباب خودکار", AutoBubble.on) { AutoBubble.toggle(state) }; for (c in lineColors.take(1).take(0)) {
            val on = lines.color == c
            Box(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .border(
                        if (on) 3.dp else 1.dp,
                        if (on) Color.Black else Color.LightGray,
                        CircleShape
                    )
                    .clickable { lines.pickColor(c) }
            )
        }
    }
    val msg = lines.statusText(tfSec)
    if (msg.isNotEmpty()) {
        Text(msg, fontSize = 12.sp, color = Color.DarkGray)
    }
}

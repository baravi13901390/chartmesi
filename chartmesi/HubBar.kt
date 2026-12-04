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

// رنگ‌هایی که برای کانال می‌شود انتخاب کرد
private val hubColors = listOf(
    0xFFFFA000, 0xFF2962FF, 0xFF9C27B0, 0xFF089981,
    0xFFF23645, 0xFF00BCD4, 0xFFE91E63, 0xFF424242
)

// نوار کانال: دکمه‌ها، ردیف رنگ و متن وضعیت
@Composable
fun HubBar(state: ChartState, hub: ChannelHub, lines: LineHub) {
    // اگر واحد (گرم یا مثقال) یا حباب عوض شود، قیمت‌ها عوض می‌شوند و کانال‌ها بی‌معنی می‌شوند
    LaunchedEffect(state.mithqal, state.bubble) { hub.clearAll() }
    // اگر تایم‌فریم عوض شود، حالت دستی نیمه‌کاره لغو می‌شود
    LaunchedEffect(state.tf) {
        hub.manual = false
        hub.pts = emptyList()
        hub.msg = ""
    }
    val tfSec = state.tf.seconds
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        Pill("کانال خودکار", false) { hub.auto(state.shown, tfSec) }
        Pill("۱۰", hub.len == 10) { hub.len = 10 }
        Pill("۱۵", hub.len == 15) { hub.len = 15 }
        Pill("دستی", hub.manual) { hub.startManual() }
        Pill("پاک", false) { hub.clearSel(tfSec) }
        Pill("پاک همه", false) { hub.clearAll(); lines.clearAll(); AnalysisHub.hide() }; Pill("تحلیل", false) { AnalysisHub.start(state, hub) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "رنگ:",
            fontSize = 12.sp,
            color = Color.DarkGray,
            modifier = Modifier.padding(end = 6.dp)
        )
        for (c in hubColors) {
            val on = hub.color == c
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(26.dp)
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
    Text(
        hub.statusText(state.shown, tfSec),
        fontSize = 12.sp,
        color = Color.DarkGray
    )
}

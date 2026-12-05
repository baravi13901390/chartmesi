package com.example.chartmesi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// کارت تحلیل بالای چارت: ۱۰ ثانیه می‌ماند و بعد می‌رود. با لمس هم بسته می‌شود
@Composable
fun AnalysisCard() {
    val stamp = AnalysisHub.stamp
    LaunchedEffect(stamp) {
        if (stamp != 0L) {
            delay(86400000L)
            AnalysisHub.hide()
        }
    }
    val t = AnalysisHub.text
    if (t.isEmpty()) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
            .background(Color(0xEE222222), RoundedCornerShape(10.dp))
            .clickable { AnalysisHub.hide() }
            .padding(10.dp)
    ) {
        androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth()) {
    Text(t, color = Color.White, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
    Text("✕", color = Color.White, fontSize = 22.sp, modifier = Modifier.clickable { AnalysisHub.hide() }.padding(horizontal = 12.dp, vertical = 4.dp))
}
    }
}

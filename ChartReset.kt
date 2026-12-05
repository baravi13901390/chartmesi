package com.example.chartmesi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// هر بار n زیاد شود، چارت به اندازه و جای اول برمی‌گردد
object ChartReset {
    var n by mutableStateOf(0)
}

// دکمه ریفرش وسط پایین چارت (بالای ردیف ساعت‌ها)
@Composable
fun ChartResetButton(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .padding(bottom = 30.dp)
            .clip(RoundedCornerShape(50))
            .background(Color(0xCC263238))
            .clickable { ChartReset.n += 1 }
            .padding(horizontal = 16.dp, vertical = 7.dp)
    ) {
        Text("↻ ریفرش", color = Color.White, fontSize = 12.sp)
    }
}

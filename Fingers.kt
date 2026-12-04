package com.example.chartmesi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

// تعداد انگشت‌هایی که همین الان روی چارت هستند
object Fingers {
    var n = 0
}

// فقط انگشت‌ها را می‌شمارد و هیچ لمسی را برنمی‌دارد
fun Modifier.fingerCount(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            Fingers.n = e.changes.count { it.pressed }
        }
    }
}

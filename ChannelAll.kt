package com.example.chartmesi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp

// رنگ خودکار هر تایم‌فریم
fun tfColor(tfSec: Long): Long = when (tfSec) {
    60L -> 0xFF9E9E9E
    120L -> 0xFF795548
    300L -> 0xFF2962FF
    600L -> 0xFF00BCD4
    900L -> 0xFF9C27B0
    1800L -> 0xFFE91E63
    3600L -> 0xFFFFA000
    7200L -> 0xFF8BC34A
    14400L -> 0xFF673AB7
    21600L -> 0xFF009688
    43200L -> 0xFFFF5722
    86400L -> 0xFF424242
    604800L -> 0xFF607D8B
    else -> 0xFF000000
}

// کشیدن کانال‌های همه تایم‌فریم‌ها روی همین چارت
// کانال تایم‌فریم فعلی پررنگ و روی بقیه است، بقیه کم‌رنگ‌اند
fun drawHubAll(scope: DrawScope, hub: ChannelHub, tfSec: Long) {
    val v = hub.view ?: return
    scope.clipRect(0f, 0f, v.w, v.h) {
        val order = hub.list.sortedBy { if (it.tfSec == tfSec) 1 else 0 }
        for (c in order) {
            val g = hub.geoOf(c, v) ?: continue
            val cur = c.tfSec == tfSec
            val col = Color(c.color)
            val sel = cur && c.id == hub.selId
            val path = Path()
            path.moveTo(g.xL, g.uL)
            path.lineTo(g.xR, g.uR)
            path.lineTo(g.xR, g.lR)
            path.lineTo(g.xL, g.lL)
            path.close()
            drawPath(path, col.copy(alpha = if (cur) 0.14f else 0.07f))
            val a = if (cur) 1f else 0.45f
            val sw = if (sel) 4f else (if (cur) 2.5f else 1.5f)
drawLine(
    col.copy(alpha = if (cur) 0.9f else 0.4f),
    Offset(g.xL, (g.uL + g.lL) / 2f),
    Offset(g.xR, (g.uR + g.lR) / 2f),
    1.5f,
    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
)
            drawLine(col.copy(alpha = a), Offset(g.xL, g.uL), Offset(g.xR, g.uR), sw)
            drawLine(col.copy(alpha = a), Offset(g.xL, g.lL), Offset(g.xR, g.lR), sw)
            if (sel) {
                val r = 11.dp.toPx()
                for (p in hubHandles(g, v.w)) {
                    drawCircle(Color.White, r, p)
                    drawCircle(col, r, p, style = Stroke(3f))
                }
            }
        }
        // نقطه‌هایی که در حالت دستی تا الان لمس شده‌اند
        for (pt in hub.pts) {
            val x = v.w - (v.endIdx - pt.first + 0.5f) * v.cw
            drawCircle(Color(hub.color), 5.dp.toPx(), Offset(x, hub.yAt(v, pt.second)))
        }
    }
}

package com.example.chartmesi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

// خط دو نقطه‌ای (kind = 0) یا خط افقی (kind = 1)
// قیمت‌ها به همان واحد نمایش (تومان گرم یا مثقال) ذخیره می‌شوند
data class LineItem(
    val id: Int,
    val tfSec: Long,
    val kind: Int,
    val t1: Long,
    val p1: Double,
    val t2: Long,
    val p2: Double,
    val color: Long
)

// نقطه‌ای که انگشت گرفته است: کدام خط، کدام نقطه، و جای اول انگشت
class LineGrab(val orig: LineItem, val which: Int, val offX: Float, val offY: Float)

// هماهنگی بین لمس خط و لمس کانال
object LineGate {
    var hit = false
    var busy = false
}

class LineHub {
    var list by mutableStateOf<List<LineItem>>(emptyList())
    var selId by mutableStateOf(-1)
    var color by mutableStateOf(0xFF2962FF)
    var mode by mutableStateOf(0)
    var first by mutableStateOf<Pair<Int, Double>?>(null)
    var msg by mutableStateOf("")
    var view: ChartView? = null
    private var lastId = 100

    private fun newId(): Int {
        lastId += 1
        return lastId
    }

    private fun applyMode(m: Int, text: String) {
        mode = m
        first = null
        msg = text
        LineGate.busy = m != 0
    }

    fun startLine() {
        selId = -1
        applyMode(1, "نقطه اول خط را لمس کن")
    }

    fun startHoriz() {
        selId = -1
        applyMode(2, "جای خط افقی را لمس کن")
    }

    fun cancelMode() {
        applyMode(0, "")
    }

    private fun add(item: LineItem) {
        list = list + item
        selId = item.id
    }

    // لمس چارت در حالت گذاشتن خط
    fun place(v: ChartView, tfSec: Long, x: Float, y: Float) {
        val k = (v.endIdx + 0.5f - (v.w - x) / v.cw).roundToInt()
        val price = v.lo + (v.h - y) / v.h * v.span
        if (mode == 2) {
            val t = timeAt(v.candles, k, v.tfSec)
            add(LineItem(newId(), tfSec, 1, t, price, t, price, color))
            applyMode(0, "")
            return
        }
        val f = first
        if (f == null) {
            first = Pair(k, price)
            msg = "نقطه دوم خط را لمس کن"
            return
        }
        var k1 = f.first
        var p1 = f.second
        var k2 = k
        var p2 = price
        if (k2 < k1) {
            val tk = k1
            k1 = k2
            k2 = tk
            val tp = p1
            p1 = p2
            p2 = tp
        }
        if (k2 == k1) k2 = k1 + 1
        val t1 = timeAt(v.candles, k1, v.tfSec)
        val t2 = timeAt(v.candles, k2, v.tfSec)
        add(LineItem(newId(), tfSec, 0, t1, p1, t2, p2, color))
        applyMode(0, "")
    }

    fun clearSel(tfSec: Long) {
        list = list.filter { !(it.id == selId && it.tfSec == tfSec) }
        selId = -1
    }

    fun clearTf(tfSec: Long) {
        list = list.filter { it.tfSec != tfSec }
        selId = -1
    }

    fun clearAll() {
        list = emptyList()
        selId = -1
        applyMode(0, "")
    }

    // رنگ را انتخاب می‌کند و اگر خطی انتخاب شده باشد رنگ همان را هم عوض می‌کند
    fun pickColor(c: Long) {
        color = c
        list = list.map { if (it.id == selId) it.copy(color = c) else it }
    }

    fun statusText(tfSec: Long): String {
        if (msg.isNotEmpty()) return msg
        val n = list.count { it.tfSec == tfSec }
        return if (n == 0) "" else "تعداد خط‌ها در این تایم‌فریم: " + n
    }
}

package com.example.chartmesi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset

// یک کانال: دو خط موازی از زمان tL تا زمان tR
// uL و uR قیمت خط بالا در دو سر هستند و gap فاصله خط پایین از خط بالا است
data class HubChan(
    val id: Int,
    val tfSec: Long,
    val tL: Long,
    val tR: Long,
    val uL: Double,
    val uR: Double,
    val gap: Double,
    val color: Long
)

// جای کانال روی صفحه، به پیکسل
class HubGeo(
    val xL: Float,
    val xR: Float,
    val uL: Float,
    val uR: Float,
    val lL: Float,
    val lR: Float
)

// نقطه‌ای که با انگشت گرفته شده
class HubGrab(
    val orig: HubChan,
    val kind: Int,
    val pL: Double,
    val pR: Double,
    val hPos: Double,
    val hPrice: Double,
    val offX: Float,
    val offY: Float
)

class ChannelHub {
    var list by mutableStateOf<List<HubChan>>(emptyList())
    var selId by mutableStateOf(-1)
    var color by mutableStateOf(0xFFFFA000)
    var len by mutableStateOf(15)
    var manual by mutableStateOf(false)
    var pts by mutableStateOf<List<Pair<Int, Double>>>(emptyList())
    var msg by mutableStateOf("")
    var view: ChartView? = null
    var lastId = 0

    fun newId(): Int {
        lastId += 1
        return lastId
    }

    fun addChan(c: HubChan) {
        list = list + c
        selId = c.id
    }

    fun yAt(v: ChartView, p: Double): Float = (v.h - (p - v.lo) / v.span * v.h).toFloat()

    // جای کانال روی صفحه
    fun geoOf(c: HubChan, v: ChartView): HubGeo? {
        if (v.candles.isEmpty()) return null
        val pL = barPos(v.candles, c.tL, v.tfSec)
        val pR = barPos(v.candles, c.tR, v.tfSec)
        val xL = (v.w - (v.endIdx - pL + 0.5) * v.cw).toFloat()
        val xR = (v.w - (v.endIdx - pR + 0.5) * v.cw).toFloat()
        return HubGeo(
            xL, xR,
            yAt(v, c.uL), yAt(v, c.uR),
            yAt(v, c.uL - c.gap), yAt(v, c.uR - c.gap)
        )
    }

    // شش نقطه: سه تا روی خط بالا (چپ، وسط، راست) و سه تا روی خط پایین
    fun handles(g: HubGeo): List<Offset> {
        val mx = (g.xL + g.xR) / 2f
        return listOf(
            Offset(g.xL, g.uL), Offset(mx, (g.uL + g.uR) / 2f), Offset(g.xR, g.uR),
            Offset(g.xL, g.lL), Offset(mx, (g.lL + g.lR) / 2f), Offset(g.xR, g.lR)
        )
    }

    // کانال خودکار: کانال جدید اضافه می‌شود و قبلی‌ها می‌مانند
    fun auto(c: List<Candle>, tfSec: Long) {
        manual = false
        pts = emptyList()
        val tmp = ChannelState()
        tmp.len = len
        tmp.auto(c)
        val pc = tmp.chan
        if (pc == null) {
            msg = tmp.msg
            return
        }
        val gap = maxOf(pc.upper0 - pc.lower0, 0.000001)
        val uR = pc.upper0 + pc.slope * (len - 1)
        addChan(HubChan(newId(), tfSec, pc.t0, c[c.size - 1].time, pc.upper0, uR, gap, tfColor(tfSec)))
        msg = ""
    }

    fun startManual() {
        manual = true
        pts = emptyList()
        msg = ""
    }

    // پاک کردن فقط کانال انتخاب‌شده
    fun clearSel(tfSec: Long) {
        if (manual) {
            manual = false
            pts = emptyList()
            msg = ""
            return
        }
        val has = list.any { it.id == selId && it.tfSec == tfSec }
        if (!has) {
            msg = "اول یک کانال را لمس کن تا انتخاب شود"
            return
        }
        list = list.filter { it.id != selId }
        selId = -1
        msg = ""
    }

    // پاک کردن همه کانال‌های همین تایم‌فریم
    fun clearTf(tfSec: Long) {
        manual = false
        pts = emptyList()
        list = list.filter { it.tfSec != tfSec }
        selId = -1
        msg = ""
    }

    fun clearAll() {
        list = emptyList()
        selId = -1
        manual = false
        pts = emptyList()
        msg = ""
    }

    // رنگ کانال انتخاب‌شده و کانال‌های بعدی
    fun pickColor(c: Long) {
        color = c
        list = list.map { if (it.id == selId) it.copy(color = c) else it }
    }

    fun statusText(c: List<Candle>, tfSec: Long): String {
        if (manual) return "نقطه " + (pts.size + 1) + " از ۳ را روی چارت لمس کن"
        if (msg.isNotEmpty()) return msg
        val n = list.count { it.tfSec == tfSec }
        val s = list.firstOrNull { it.id == selId && it.tfSec == tfSec }
        if (s == null || c.isEmpty()) {
            return if (n == 0) "کانالی کشیده نشده"
            else n.toString() + " کانال در این تایم‌فریم. برای انتخاب، روی کانال بزن"
        }
        val pL = barPos(c, s.tL, tfSec)
        val pR = barPos(c, s.tR, tfSec)
        val slope = if (pR > pL) (s.uR - s.uL) / (pR - pL) else 0.0
        val pos = (c.size - 1).toDouble()
        val up = s.uL + slope * (pos - pL)
        val down = up - s.gap
        val close = c[c.size - 1].close
        return if (close > up) "کانال انتخاب‌شده شکسته شد: بالا (صعودی)"
        else if (close < down) "کانال انتخاب‌شده شکسته شد: پایین (نزولی)"
        else "قیمت داخل کانال انتخاب‌شده است"
    }
}

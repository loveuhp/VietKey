package com.vikey.keyboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.widget.Button

/**
 * Logo ngân hàng vẽ sẵn: mọi logo cùng một khung vuông bo góc, cùng cỡ chữ cân theo độ rộng,
 * khác nhau ở màu thương hiệu và tên viết tắt. Muốn dùng logo thật, chép ảnh PNG vào res/drawable
 * với tên bank_<mã>.png (ví dụ bank_vcb.png): ảnh sẽ được đặt vừa khít vào cùng khung, cùng kích thước.
 */
object BankLogo {
    class Style(val label: String, val color: Int)

    /** Mã ngân hàng (trùng mã trong BankPay) -> chữ trên logo + màu thương hiệu (xấp xỉ). */
    private val table: Map<String, Style> = linkedMapOf(
        "vcb" to Style("VCB", 0xFF0B8E4B.toInt()),
        "icb" to Style("CTG", 0xFF0D5CA8.toInt()),
        "bidv" to Style("BIDV", 0xFF1B6E7F.toInt()),
        "vba" to Style("AGR", 0xFFAE1C3F.toInt()),
        "tcb" to Style("TCB", 0xFFE3262E.toInt()),
        "mb" to Style("MB", 0xFF1D3F94.toInt()),
        "acb" to Style("ACB", 0xFF1F5FAF.toInt()),
        "vpb" to Style("VPB", 0xFF0C8A3D.toInt()),
        "tpb" to Style("TPB", 0xFF6F2B8F.toInt()),
        "stb" to Style("STB", 0xFF0E5DAA.toInt()),
        "hdb" to Style("HDB", 0xFFD0202E.toInt()),
        "vib" to Style("VIB", 0xFF1566B4.toInt()),
        "shb" to Style("SHB", 0xFFE8731A.toInt()),
        "ocb" to Style("OCB", 0xFF1B9A57.toInt()),
        "msb" to Style("MSB", 0xFFE4252B.toInt()),
        "eib" to Style("EIB", 0xFF0A5AA6.toInt()),
        "scb" to Style("SCB", 0xFF1F4F9A.toInt()),
        "seab" to Style("SeA", 0xFFD62027.toInt()),
        "vccb" to Style("VCCB", 0xFF0B7A66.toInt()),
        "lpb" to Style("LPB", 0xFF0B8A4A.toInt()),
        "klb" to Style("KLB", 0xFF0F6FB5.toInt()),
        "ncb" to Style("NCB", 0xFFF28B1C.toInt()),
        "abb" to Style("ABB", 0xFF0A8E5B.toInt()),
        "vab" to Style("VAB", 0xFFC8202F.toInt()),
        "pvcb" to Style("PVcom", 0xFF1A4F9C.toInt()),
        "bvb" to Style("BVB", 0xFFB5121B.toInt()),
        "vietbank" to Style("VBB", 0xFF0F7E3B.toInt()),
        "pgb" to Style("PGB", 0xFFE46A1B.toInt()),
        "bab" to Style("BAB", 0xFFC8202F.toInt()),
        "sgicb" to Style("SGB", 0xFF0F6EB4.toInt()),
        "dob" to Style("DAB", 0xFF1E6FB8.toInt()),
        "nab" to Style("NAB", 0xFF0E8A4D.toInt()),
        "cimb" to Style("CIMB", 0xFF7A1018.toInt()),
        "timo" to Style("Timo", 0xFF6A3BC4.toInt()),
        "cake" to Style("CAKE", 0xFFE2417F.toInt()),
        "ubank" to Style("Ubank", 0xFF18A058.toInt()),
        "vtlmoney" to Style("Viettel", 0xFFE4002B.toInt()),
        "vnptmoney" to Style("VNPT", 0xFF0D6EBA.toInt()),
        "hsbc" to Style("HSBC", 0xFFDB0011.toInt()),
        "dbs" to Style("DBS", 0xFFE5242B.toInt()),
        "uob" to Style("UOB", 0xFF0B3C7D.toInt()),
        "wvn" to Style("Woori", 0xFF1169B0.toInt()),
        "momo" to Style("MoMo", 0xFFAE2070.toInt()),
        "zalopay" to Style("Zalo", 0xFF0068FF.toInt())
    )

    // khớp mã dài trước để "vietbank" không bị nhầm với "vib"...
    private val ordered: List<Map.Entry<String, Style>> = table.entries.sortedByDescending { it.key.length }

    /** [key]: mã ngân hàng hoặc mã app (không phân biệt hoa thường). Không có trong bảng thì sinh màu cố định theo chữ. */
    fun style(key: String): Style {
        val k = key.lowercase().trim()
        table[k]?.let { return it }
        for (e in ordered) if (k.startsWith(e.key)) return e.value
        for (e in ordered) if (e.key.length >= 3 && k.contains(e.key)) return e.value
        val letters = k.filter { it.isLetterOrDigit() }.ifEmpty { "?" }
        val hsv = floatArrayOf((letters.hashCode().toLong() and 0x7FFFFFFF).rem(360).toFloat(), 0.62f, 0.62f)
        return Style(letters.uppercase().take(4), Color.HSVToColor(hsv))
    }

    /** Ô logo vuông, mọi nơi trong màn hình QR đều dùng cùng một lớp này nên kích thước, bo góc, viền luôn đồng bộ. */
    class LogoView(ctx: Context, private val sizePx: Int) : View(ctx) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        private val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD }
        private val rect = RectF()
        private var look: Style = Style("?", 0xFF607D8B.toInt())
        private var image: Bitmap? = null

        /** Gán ngân hàng theo [key] (mã hoặc mã app). */
        fun set(key: String): LogoView {
            look = BankLogo.style(key)
            image = null
            val code = key.lowercase().filter { it.isLetterOrDigit() }
            if (code.isNotEmpty()) {
                // logo thật do người dùng chép vào res/drawable: bank_<mã>
                var id = resources.getIdentifier("bank_$code", "drawable", context.packageName)
                if (id == 0) for (e in ordered) if (code.startsWith(e.key)) {
                    id = resources.getIdentifier("bank_${e.key}", "drawable", context.packageName)
                    if (id != 0) break
                }
                if (id != 0) image = try { BitmapFactory.decodeResource(resources, id) } catch (e: Throwable) { null }
            }
            invalidate()
            return this
        }

        override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(sizePx, sizePx)

        override fun onDraw(cv: Canvas) {
            val s = sizePx.toFloat()
            val r = s * 0.24f
            val edge = resources.displayMetrics.density
            rect.set(edge, edge, s - edge, s - edge)
            val img = image
            if (img != null) {
                fill.color = Color.WHITE
                cv.drawRoundRect(rect, r, r, fill)
                line.color = 0xFFD9DDE3.toInt(); line.strokeWidth = edge
                cv.drawRoundRect(rect, r, r, line)
                // đặt vừa khít trong khung với lề 14%, giữ nguyên tỉ lệ ảnh
                val box = s * 0.72f
                val k = minOf(box / img.width, box / img.height)
                val w = img.width * k; val h = img.height * k
                cv.drawBitmap(img, null, RectF((s - w) / 2, (s - h) / 2, (s + w) / 2, (s + h) / 2), fill)
                return
            }
            fill.color = look.color
            cv.drawRoundRect(rect, r, r, fill)
            txt.color = Color.WHITE
            val maxW = s * 0.78f
            txt.textSize = s * 0.34f
            val m = txt.measureText(look.label)
            if (m > maxW) txt.textSize = txt.textSize * maxW / m
            val fm = txt.fontMetrics
            cv.drawText(look.label, s / 2f, s / 2f - (fm.ascent + fm.descent) / 2f, txt)
        }
    }

    // ---------- nút bấm bo tròn dùng chung ----------
    const val BLUE = 0xFF007AFF.toInt()
    const val BLUE_SOFT = 0xFFE6F0FF.toInt()
    const val INK = 0xFF1C1C1E.toInt()
    const val MUTED = 0xFF6B7280.toInt()

    private fun shape(fill: Int, radiusPx: Float, stroke: Int = 0, strokePx: Int = 0) = GradientDrawable().apply {
        setColor(fill); cornerRadius = radiusPx
        if (stroke != 0) setStroke(strokePx, stroke)
    }

    /** Nút bo tròn có hiệu ứng nhấn; [fill] nền, [fg] màu chữ, [stroke] viền (0 = không viền). */
    fun button(ctx: Context, label: String, fill: Int, fg: Int, stroke: Int = 0): Button {
        val d = ctx.resources.displayMetrics.density
        return Button(ctx).apply {
            text = label; isAllCaps = false; textSize = 15f
            setTextColor(fg); typeface = Typeface.DEFAULT_BOLD
            stateListAnimator = null
            minHeight = 0; minimumHeight = (48 * d).toInt()
            setPadding((16 * d).toInt(), 0, (16 * d).toInt(), 0)
            background = RippleDrawable(ColorStateList.valueOf(0x22000000), shape(fill, 14 * d, stroke, d.toInt().coerceAtLeast(1)), null)
        }
    }

    /** Khối nền bo tròn cho một nhóm (thẻ thông tin, hàng chọn...). */
    fun card(ctx: Context, fill: Int, radiusDp: Int = 16, stroke: Int = 0): GradientDrawable {
        val d = ctx.resources.displayMetrics.density
        return shape(fill, radiusDp * d, stroke, d.toInt().coerceAtLeast(1))
    }
}

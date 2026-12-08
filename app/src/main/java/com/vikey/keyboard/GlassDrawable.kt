package com.vikey.keyboard

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

/**
 * Nền "Liquid Glass" vẽ bằng mã: lớp kính mờ trong suốt (nội dung phía sau lộ ra nhẹ),
 * vệt sáng phản chiếu ở mép trên, viền sáng chéo (sáng ở góc trên trái và dưới phải, tối ở giữa)
 * và một đường viền mảnh bên ngoài để kính vẫn nổi trên nền sáng.
 *
 * kind: [BAR] = thanh tab, [LENS] = "thấu kính" trượt dưới tab đang chọn.
 */
class GlassDrawable(
    private val dark: Boolean,
    private val radiusPx: Float,
    private val rimPx: Float,
    private val kind: Int = BAR
) : Drawable() {

    companion object {
        const val BAR = 0
        const val LENS = 1
    }

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = rimPx }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = rimPx * 0.8f }
    private val rf = RectF()
    private val rf2 = RectF()
    private var a = 255

    override fun onBoundsChange(b: Rect) {
        super.onBoundsChange(b)
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val t = b.top.toFloat()
        val l = b.left.toFloat()

        val fTop: Int; val fBot: Int; val sh0: Int; val r0: Int; val r1: Int; val r2: Int; val ed: Int
        if (kind == BAR) {
            if (dark) {
                fTop = 0x8C3A3A3C.toInt(); fBot = 0x66222224
                sh0 = 0x3DFFFFFF
                r0 = 0x99FFFFFF.toInt(); r1 = 0x12FFFFFF; r2 = 0x59FFFFFF
                ed = 0x66000000
            } else {
                fTop = 0xB8FFFFFF.toInt(); fBot = 0x8CF3F6FC.toInt()
                sh0 = 0x80FFFFFF.toInt()
                r0 = 0xF5FFFFFF.toInt(); r1 = 0x40FFFFFF; r2 = 0xB3FFFFFF.toInt()
                ed = 0x1A000000
            }
        } else {
            if (dark) {
                fTop = 0x47FFFFFF; fBot = 0x1AFFFFFF
                sh0 = 0x40FFFFFF
                r0 = 0xB3FFFFFF.toInt(); r1 = 0x14FFFFFF; r2 = 0x66FFFFFF
                ed = 0x33000000
            } else {
                fTop = 0x4D0A7CFF; fBot = 0x1F0A7CFF
                sh0 = 0x99FFFFFF.toInt()
                r0 = 0xFFFFFFFF.toInt(); r1 = 0x33FFFFFF; r2 = 0xCCFFFFFF.toInt()
                ed = 0x140A5FD0
            }
        }
        fill.shader = LinearGradient(0f, t, 0f, t + h, fTop, fBot, Shader.TileMode.CLAMP)
        // vệt sáng phản chiếu: đậm ở mép trên, tan dần trước giữa thanh
        sheen.shader = LinearGradient(0f, t, 0f, t + h * 0.55f, sh0, sh0 and 0x00FFFFFF, Shader.TileMode.CLAMP)
        // viền sáng chéo
        rim.shader = LinearGradient(l, t, l + w, t + h, intArrayOf(r0, r1, r2), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        edge.color = ed
    }

    override fun draw(c: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        rf.set(b)
        // đường viền mảnh ngoài cùng
        rf.inset(edge.strokeWidth / 2f, edge.strokeWidth / 2f)
        c.drawRoundRect(rf, radiusPx, radiusPx, edge)
        // thân kính
        rf2.set(b)
        rf2.inset(edge.strokeWidth, edge.strokeWidth)
        val r2 = (radiusPx - edge.strokeWidth).coerceAtLeast(0f)
        c.drawRoundRect(rf2, r2, r2, fill)
        c.drawRoundRect(rf2, r2, r2, sheen)
        // viền sáng phản chiếu bên trong
        rf2.inset(rim.strokeWidth / 2f, rim.strokeWidth / 2f)
        val r3 = (r2 - rim.strokeWidth / 2f).coerceAtLeast(0f)
        c.drawRoundRect(rf2, r3, r3, rim)
    }

    override fun getOutline(outline: Outline) {
        outline.setRoundRect(bounds, radiusPx)
        // kính trong suốt nên bóng đổ cũng nhạt đi, không bị đục bên trong
        outline.setAlpha(0.55f)
    }

    override fun setAlpha(alpha: Int) { a = alpha; fill.alpha = alpha; sheen.alpha = alpha; rim.alpha = alpha; edge.alpha = alpha; invalidateSelf() }
    override fun setColorFilter(cf: ColorFilter?) { fill.colorFilter = cf; sheen.colorFilter = cf; rim.colorFilter = cf; edge.colorFilter = cf; invalidateSelf() }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

package com.vikey.keyboard

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator

/**
 * Biểu tượng nét mảnh, đầu bo tròn cho thanh tab (vẽ bằng mã, không cần file ảnh).
 * kind: 0 = bàn phím (Gõ chữ), 1 = thanh trượt (Giao diện), 2 = micro (Tiện ích), 3 = bánh răng (Hệ thống).
 * Lưới vẽ 24 x 24, tự co giãn theo kích thước view.
 *
 * play() chạy hoạt cảnh riêng của từng biểu tượng khi tab được chọn:
 *  - bàn phím: các phím nảy lên lần lượt như đang gõ;
 *  - thanh trượt: ba nút gạt lắc qua lại rồi về chỗ;
 *  - micro: micro nở nhẹ, sóng âm lan ra hai bên;
 *  - bánh răng: xoay 90° có đà, hơi lố rồi chốt lại.
 */
class TabIcon(ctx: Context, private val kind: Int) : View(ctx) {
    var color: Int = 0xFF8E8E93.toInt()
        set(v) { field = v; invalidate() }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val r = RectF()

    // tiến độ hoạt cảnh 0..1 (1 = đứng yên ở dạng gốc)
    private var t = 1f
    private var anim: ValueAnimator? = null

    fun play() {
        anim?.cancel()
        val ms = when (kind) { 0 -> 700L; 1 -> 650L; 2 -> 750L; else -> 650L }
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ms
            interpolator = LinearInterpolator()
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) { t = 1f; invalidate() }
                override fun onAnimationCancel(a: android.animation.Animator) { t = 1f }
            })
            start()
        }
    }

    override fun onDetachedFromWindow() {
        anim?.cancel(); anim = null; t = 1f
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val u = minOf(width, height) / 24f
        p.color = color
        p.strokeWidth = 1.7f * u
        p.style = Paint.Style.STROKE
        when (kind) {
            0 -> keyboard(c, u)
            1 -> sliders(c, u)
            2 -> mic(c, u)
            else -> gear(c, u)
        }
    }

    private fun keyboard(c: Canvas, u: Float) {
        val pi = Math.PI.toFloat()
        // thân phím nhún nhẹ khi bắt đầu
        val body = 1f + 0.06f * Math.sin((t * pi).toDouble()).toFloat()
        c.save()
        c.scale(body, body, 12f * u, 12f * u)
        r.set(2.5f * u, 6f * u, 21.5f * u, 18f * u)
        c.drawRoundRect(r, 3f * u, 3f * u, p)
        c.restore()
        val w0 = p.strokeWidth
        // mỗi phím nảy lên lần lượt (trễ 0.08 mỗi phím), nảy cao ~2.2 đơn vị
        fun hop(idx: Int): Float {
            val ph = ((t - idx * 0.08f) / 0.34f).coerceIn(0f, 1f)
            return Math.sin((ph * pi).toDouble()).toFloat()
        }
        var n = 0
        for (x in floatArrayOf(6.8f, 10.3f, 13.8f, 17.2f)) {
            val h = hop(n++)
            p.strokeWidth = w0 * (1f + 0.45f * h)
            c.drawPoint(x * u, (9.6f - 2.2f * h) * u, p)
        }
        for (x in floatArrayOf(8.5f, 12f, 15.5f)) {
            val h = hop(n++)
            p.strokeWidth = w0 * (1f + 0.45f * h)
            c.drawPoint(x * u, (12.4f - 2.2f * h) * u, p)
        }
        p.strokeWidth = w0
        val hs = hop(n)
        c.drawLine(8f * u, (15.2f - 1.6f * hs) * u, 16f * u, (15.2f - 1.6f * hs) * u, p)
    }

    private fun sliders(c: Canvas, u: Float) {
        val pi = Math.PI.toFloat()
        val ys = floatArrayOf(6.5f, 12f, 17.5f)
        val ks = floatArrayOf(8f, 16f, 11f)
        val amp = floatArrayOf(5f, -5f, 5f)           // hướng lắc của từng nút
        val kr = 2.3f
        // dao động tắt dần, về đúng chỗ ở t = 1
        val d = Math.sin((t * 2f * pi).toDouble()).toFloat() * (1f - t)
        for (i in 0..2) {
            val y = ys[i] * u
            val kx = (ks[i] + amp[i] * d).coerceIn(3f + kr, 21f - kr)
            c.drawLine(3f * u, y, (kx - kr) * u, y, p)
            c.drawLine((kx + kr) * u, y, 21f * u, y, p)
            c.drawCircle(kx * u, y, kr * u, p)
        }
    }

    private fun mic(c: Canvas, u: Float) {
        val pi = Math.PI.toFloat()
        // micro nở rồi co lại
        val s = 1f + 0.14f * Math.sin((t * pi).toDouble()).toFloat()
        c.save()
        c.scale(s, s, 12f * u, 12f * u)
        r.set(9f * u, 2.8f * u, 15f * u, 13.2f * u)
        c.drawRoundRect(r, 3f * u, 3f * u, p)
        r.set(5.6f * u, 5f * u, 18.4f * u, 17.6f * u)
        c.drawArc(r, 0f, 180f, false, p)
        c.drawLine(12f * u, 17.6f * u, 12f * u, 21f * u, p)
        c.drawLine(8.6f * u, 21f * u, 15.4f * u, 21f * u, p)
        c.restore()
        // hai đợt sóng âm lan ra hai bên rồi mờ dần
        if (t < 1f) {
            val a0 = p.alpha
            val w0 = p.strokeWidth
            for (k in 0..1) {
                val ph = ((t - k * 0.22f) / 0.6f).coerceIn(0f, 1f)
                if (ph <= 0f || ph >= 1f) continue
                val rad = (7.4f + 3.6f * ph) * u
                p.alpha = (a0 * (1f - ph) * 0.9f).toInt()
                p.strokeWidth = w0 * 0.8f
                r.set(12f * u - rad, 8f * u - rad, 12f * u + rad, 8f * u + rad)
                c.drawArc(r, -42f, 84f, false, p)      // bên phải
                c.drawArc(r, 138f, 84f, false, p)      // bên trái
            }
            p.alpha = a0; p.strokeWidth = w0
        }
    }

    private fun gear(c: Canvas, u: Float) {
        val cx = 12f * u
        val cy = 12f * u
        // xoay 90° có đà, hơi lố rồi chốt (8 răng đối xứng 45° nên dừng ở 90° liền mạch)
        val rot = 90f * OvershootInterpolator(1.6f).getInterpolation(t)
        c.save()
        c.rotate(rot, cx, cy)
        c.drawCircle(cx, cy, 3.1f * u, p)
        c.drawCircle(cx, cy, 6.7f * u, p)
        // 8 răng
        val old = p.strokeWidth
        p.strokeWidth = 2.7f * u
        for (k in 0 until 8) {
            val a = Math.toRadians(k * 45.0)
            val ca = Math.cos(a).toFloat()
            val sa = Math.sin(a).toFloat()
            c.drawLine(cx + ca * 8.1f * u, cy + sa * 8.1f * u, cx + ca * 9.7f * u, cy + sa * 9.7f * u, p)
        }
        p.strokeWidth = old
        c.restore()
    }
}

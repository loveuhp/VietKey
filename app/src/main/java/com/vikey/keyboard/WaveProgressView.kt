package com.vikey.keyboard

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Thanh tiến trình hình sóng âm: hàng thanh đứng bo tròn như bộ cân bằng âm thanh.
 * Phần đã tải (từ trái tới đúng x = % × chiều rộng) có màu xanh và nhấp nhô chạy sóng;
 * phần chưa tải là các thanh xám đứng yên. Ranh giới cắt ngang chính xác theo %, kể cả giữa một thanh.
 */
class WaveProgressView(ctx: Context) : View(ctx) {
    private val d = resources.displayMetrics.density
    private val on = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF007AFF.toInt() }
    private val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD1D1D6.toInt() }
    private val rect = RectF()

    private var target = 0f   // 0..1 theo % tải thật
    private var shown = 0f    // giá trị đang vẽ, trượt mượt về target
    private var phase = 0f
    private var anim: ValueAnimator? = null

    /** [pct] 0..100: tỉ lệ đã tải. */
    fun setProgress(pct: Int) {
        target = pct.coerceIn(0, 100) / 100f
        if (anim == null && isShown) start()
        invalidate()
    }

    /** Về 0% ngay (bắt đầu một lượt tải mới). */
    fun reset() { target = 0f; shown = 0f; invalidate() }

    private fun start() {
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, (2 * Math.PI).toFloat()).apply {
            duration = 1100; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                val diff = target - shown
                shown = if (abs(diff) < 0.002f) target else shown + diff * 0.3f
                invalidate()
            }
            start()
        }
    }

    private fun stop() { anim?.cancel(); anim = null }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (isShown) start() }
    override fun onDetachedFromWindow() { stop(); super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE && isAttachedToWindow) start() else stop()
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (44 * d).toInt())
    }

    /** Hình dáng "giọng nói" cố định của từng thanh, 0.3..1. */
    private fun env(i: Int): Float = 0.3f + 0.7f * abs(sin(i * 0.37f) * cos(i * 0.11f + 1f))

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val bar = 3f * d; val gap = 2.5f * d; val step = bar + gap
        val n = ((w + gap) / step).toInt().coerceAtLeast(1)
        val left = (w - (n * step - gap)) / 2f
        val px = (shown * w).coerceIn(0f, w)

        // phần đã tải: xanh, nhấp nhô chạy sóng sang phải
        c.save(); c.clipRect(0f, 0f, px, h)
        for (i in 0 until n) {
            val a = 0.5f + 0.5f * sin(phase - i * 0.45f)
            drawBar(c, left + i * step, bar, h * (0.16f + 0.84f * env(i) * (0.35f + 0.65f * a)), h, on)
        }
        c.restore()
        // phần chưa tải: xám, đứng yên
        c.save(); c.clipRect(px, 0f, w, h)
        for (i in 0 until n) drawBar(c, left + i * step, bar, h * (0.12f + 0.3f * env(i)), h, off)
        c.restore()
    }

    private fun drawBar(c: Canvas, x: Float, bw: Float, bh: Float, h: Float, p: Paint) {
        rect.set(x, (h - bh) / 2f, x + bw, (h + bh) / 2f)
        c.drawRoundRect(rect, bw / 2f, bw / 2f, p)
    }
}

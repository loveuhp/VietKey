package com.vikey.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * Biểu tượng nét mảnh, đầu bo tròn cho thanh tab (vẽ bằng mã, không cần file ảnh).
 * kind: 0 = bàn phím (Gõ chữ), 1 = thanh trượt (Giao diện), 2 = micro (Tiện ích), 3 = bánh răng (Hệ thống).
 * Lưới vẽ 24 x 24, tự co giãn theo kích thước view.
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
        r.set(2.5f * u, 6f * u, 21.5f * u, 18f * u)
        c.drawRoundRect(r, 3f * u, 3f * u, p)
        // hai hàng phím (chấm) và thanh cách
        for (x in floatArrayOf(6.8f, 10.3f, 13.8f, 17.2f)) c.drawPoint(x * u, 9.6f * u, p)
        for (x in floatArrayOf(8.5f, 12f, 15.5f)) c.drawPoint(x * u, 12.4f * u, p)
        c.drawLine(8f * u, 15.2f * u, 16f * u, 15.2f * u, p)
    }

    private fun sliders(c: Canvas, u: Float) {
        val ys = floatArrayOf(6.5f, 12f, 17.5f)
        val ks = floatArrayOf(8f, 16f, 11f)
        val kr = 2.3f
        for (i in 0..2) {
            val y = ys[i] * u
            c.drawLine(3f * u, y, (ks[i] - kr) * u, y, p)
            c.drawLine((ks[i] + kr) * u, y, 21f * u, y, p)
            c.drawCircle(ks[i] * u, y, kr * u, p)
        }
    }

    private fun mic(c: Canvas, u: Float) {
        r.set(9f * u, 2.8f * u, 15f * u, 13.2f * u)
        c.drawRoundRect(r, 3f * u, 3f * u, p)
        r.set(5.6f * u, 5f * u, 18.4f * u, 17.6f * u)
        c.drawArc(r, 0f, 180f, false, p)
        c.drawLine(12f * u, 17.6f * u, 12f * u, 21f * u, p)
        c.drawLine(8.6f * u, 21f * u, 15.4f * u, 21f * u, p)
    }

    private fun gear(c: Canvas, u: Float) {
        val cx = 12f * u
        val cy = 12f * u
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
    }
}

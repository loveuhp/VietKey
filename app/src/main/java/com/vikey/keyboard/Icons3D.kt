package com.vikey.keyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.CornerPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface

/**
 * Bộ biểu tượng thanh công cụ: đa sắc, có đổ bóng + bóng sáng để nổi khối 3D.
 * Mọi biểu tượng đều vẽ trong cùng một khung vuông 100x100 rồi co về cùng kích thước,
 * nên các nút luôn bằng nhau.
 */
object Icons3D {
    const val CLIP = 0
    const val CLIP_ON = 1
    const val MIC = 2
    const val MIC_REC = 3
    const val TRANS = 4
    const val FACE = 5
    const val GEAR = 6
    const val LOAN = 7
    const val GOOGLE = 8
    const val QR = 9
    const val SHIFT_OFF = 10
    const val SHIFT_ON = 11
    const val SHIFT_LOCK = 12
    const val DELETE = 13
    const val NUM123 = 14
    const val ENTER = 15
    const val ABC = 16
    const val HUB = 17

    fun render(kind: Int, px: Int): Bitmap {
        val size = px.coerceAtLeast(16)
        val bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bm)
        c.scale(size / 100f, size / 100f)
        when (kind) {
            CLIP -> clip(c, false)
            CLIP_ON -> clip(c, true)
            MIC -> mic(c, false)
            MIC_REC -> mic(c, true)
            TRANS -> translate(c)
            FACE -> face(c)
            GEAR -> gear(c)
            LOAN -> loan(c)
            GOOGLE -> google(c)
            QR -> qr(c)
            SHIFT_OFF -> shiftKey(c, 0)
            SHIFT_ON -> shiftKey(c, 1)
            SHIFT_LOCK -> shiftKey(c, 2)
            DELETE -> deleteKey(c)
            NUM123 -> num123(c)
            ENTER -> enterKey(c)
            ABC -> num123(c, "ABC", 46f, 66.5f)
            HUB -> hub(c)
        }
        return bm
    }

    // ---------- tiện ích vẽ ----------
    private fun h(s: String): Int = Color.parseColor(s)

    private fun p(): Paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun lin(x0: Float, y0: Float, x1: Float, y1: Float, vararg cols: Int): Shader =
        LinearGradient(x0, y0, x1, y1, cols, null, Shader.TileMode.CLAMP)

    private fun rr(l: Float, t: Float, r: Float, b: Float, rad: Float): Path {
        val path = Path()
        path.addRoundRect(RectF(l, t, r, b), rad, rad, Path.Direction.CW)
        return path
    }

    private fun fillPath(c: Canvas, path: Path, shader: Shader) {
        val q = p()
        q.shader = shader
        c.drawPath(path, q)
    }

    /** Bóng đổ mềm phía dưới hình. */
    private fun shade(c: Canvas, path: Path, dy: Float = 3f, alpha: Int = 0x55) {
        val q = p()
        q.color = Color.argb(alpha, 0, 0, 0)
        c.save()
        c.translate(0f, dy)
        c.drawPath(path, q)
        c.restore()
    }

    /** Dải bóng sáng ở nửa trên, tạo cảm giác bề mặt bóng. */
    private fun gloss(c: Canvas, r: RectF, rad: Float) {
        val q = p()
        q.shader = lin(0f, r.top, 0f, r.bottom, h("#B3FFFFFF"), h("#00FFFFFF"))
        c.drawRoundRect(r, rad, rad, q)
    }

    private fun rim(c: Canvas, path: Path, color: Int, w: Float = 1.6f) {
        val q = p()
        q.style = Paint.Style.STROKE
        q.strokeWidth = w
        q.color = color
        c.drawPath(path, q)
    }

    private fun glyph(c: Canvas, s: String, cx: Float, cy: Float, size: Float) {
        val t = p()
        t.textAlign = Paint.Align.CENTER
        t.textSize = size
        t.typeface = Typeface.DEFAULT_BOLD
        val fm = t.fontMetrics
        val y = cy - (fm.ascent + fm.descent) / 2f
        t.color = Color.argb(70, 0, 0, 0)
        c.drawText(s, cx, y + 1.8f, t)
        t.color = Color.WHITE
        c.drawText(s, cx, y, t)
    }

    // ---------- phím Shift / Xoá: cùng phong cách 3D với các biểu tượng thanh công cụ ----------
    private fun softFill(c: Canvas, path: Path, top: String, bottom: String, rimCol: String, rad: Float) {
        val fx = CornerPathEffect(rad)
        val sh = p(); sh.pathEffect = fx; sh.color = Color.argb(0x60, 0, 0, 0)
        c.save(); c.translate(0f, 3.5f); c.drawPath(path, sh); c.restore()
        val f = p(); f.pathEffect = fx
        f.shader = lin(0f, 8f, 0f, 92f, h(top), h(bottom))
        c.drawPath(path, f)
        c.save(); c.clipPath(path)
        val g = p(); g.shader = lin(0f, 8f, 0f, 55f, h("#B3FFFFFF"), h("#00FFFFFF"))
        c.drawRect(0f, 0f, 100f, 55f, g)
        c.restore()
        val r = p(); r.pathEffect = fx; r.style = Paint.Style.STROKE; r.strokeWidth = 2f; r.color = h(rimCol)
        c.drawPath(path, r)
    }

    /** state: 0 tắt (xanh), 1 viết hoa một lần (cam), 2 caps lock (cam + gạch dưới). */
    private fun shiftKey(c: Canvas, state: Int) {
        val path = Path().apply {
            moveTo(50f, 8f); lineTo(92f, 50f); lineTo(69f, 50f); lineTo(69f, if (state == 2) 74f else 84f)
            lineTo(31f, if (state == 2) 74f else 84f); lineTo(31f, 50f); lineTo(8f, 50f); close()
        }
        if (state == 0) softFill(c, path, "#8CC4FF", "#1F6FFF", "#164FB8", 7f)
        else softFill(c, path, "#FFD36E", "#FF8A00", "#B85F00", 7f)
        if (state == 2) {
            val bar = rr(31f, 80f, 69f, 92f, 5f)
            shade(c, bar, 2.5f)
            fillPath(c, bar, lin(0f, 80f, 0f, 92f, h("#FFD36E"), h("#FF8A00")))
            rim(c, bar, h("#B85F00"), 1.6f)
        }
    }

    /** Phím 123: ba chữ số nổi khối, mỗi số một màu (đỏ, xanh lá, xanh dương). */
    private fun num123(c: Canvas, chars: String = "123", size: Float = 56f, base: Float = 69f) {
        val cols = arrayOf(
            arrayOf("#FF8F85", "#E02D22", "#A31A12"),
            arrayOf("#8CE59A", "#1FA84A", "#117A33"),
            arrayOf("#8CC4FF", "#1F6FFF", "#164FB8")
        )
        val xs = floatArrayOf(18.5f, 50f, 81.5f)
        for (i in 0..2) {
            val t = p()
            t.textAlign = Paint.Align.CENTER; t.textSize = size; t.typeface = Typeface.DEFAULT_BOLD
            val path = Path()
            t.getTextPath(chars, i, i + 1, xs[i], base, path)
            shade(c, path, 3f, 0x66)
            fillPath(c, path, lin(0f, base - size * 0.72f, 0f, base + 3f, h(cols[i][0]), h(cols[i][1])))
            rim(c, path, h(cols[i][2]), 1.8f)
        }
    }

    /** Phím xuống dòng: mũi tên Enter (⏎) xanh như phím Shift. */
    private fun enterKey(c: Canvas) {
        val path = Path().apply {
            moveTo(68f, 16f); lineTo(84f, 16f); lineTo(84f, 70f); lineTo(40f, 70f); lineTo(40f, 86f)
            lineTo(10f, 62f); lineTo(40f, 38f); lineTo(40f, 54f); lineTo(68f, 54f); close()
        }
        softFill(c, path, "#8CC4FF", "#1F6FFF", "#164FB8", 5f)
    }

    /** Nút gom tiện ích: lưới 2x2 như biểu tượng "ứng dụng", mỗi ô một màu nổi khối. */
    private fun hub(c: Canvas) {
        val cells = arrayOf(
            floatArrayOf(8f, 8f), floatArrayOf(54f, 8f), floatArrayOf(8f, 54f), floatArrayOf(54f, 54f)
        )
        val cols = arrayOf(
            arrayOf("#8CC4FF", "#1F6FFF", "#164FB8"),
            arrayOf("#FF9A8F", "#E02D22", "#A31A12"),
            arrayOf("#8CE59A", "#1FA84A", "#117A33"),
            arrayOf("#FFD36E", "#FF9500", "#B86B00")
        )
        for (i in 0..3) {
            val x = cells[i][0]; val y = cells[i][1]
            val path = rr(x, y, x + 38f, y + 38f, 11f)
            shade(c, path, 2.5f, 0x55)
            fillPath(c, path, lin(0f, y, 0f, y + 38f, h(cols[i][0]), h(cols[i][1])))
            gloss(c, RectF(x, y, x + 38f, y + 22f), 11f)
            rim(c, path, h(cols[i][2]), 1.6f)
        }
    }

    private fun deleteKey(c: Canvas) {
        val path = Path().apply {
            moveTo(6f, 50f); lineTo(32f, 20f); lineTo(92f, 20f); lineTo(92f, 80f); lineTo(32f, 80f); close()
        }
        softFill(c, path, "#FF9A8F", "#E02D22", "#A31A12", 7f)
        val x = p(); x.style = Paint.Style.STROKE; x.strokeWidth = 8f; x.strokeCap = Paint.Cap.ROUND
        x.color = Color.argb(80, 0, 0, 0)
        c.drawLine(51f, 39f, 75f, 63f, x); c.drawLine(75f, 39f, 51f, 63f, x)
        x.color = Color.WHITE
        c.drawLine(51f, 37f, 75f, 61f, x); c.drawLine(75f, 37f, 51f, 61f, x)
    }

    // ---------- bảng ghi tạm: tấm bảng cam, giấy trắng, kẹp bạc ----------
    private fun clip(c: Canvas, on: Boolean) {
        val a = if (on) h("#7CC0FF") else h("#FFC76E")
        val b = if (on) h("#2E86F6") else h("#FF9F1C")
        val d = if (on) h("#1352C9") else h("#E06400")
        val board = rr(14f, 12f, 86f, 94f, 13f)
        shade(c, board)
        fillPath(c, board, lin(0f, 12f, 0f, 94f, a, b, d))
        rim(c, board, 0x40000000)
        gloss(c, RectF(17f, 14f, 83f, 46f), 11f)

        val paper = rr(24f, 27f, 76f, 87f, 6f)
        shade(c, paper, 1.8f, 0x38)
        fillPath(c, paper, lin(0f, 27f, 0f, 87f, h("#FFFFFF"), h("#D9E3F1")))

        val ln = p()
        ln.style = Paint.Style.STROKE
        ln.strokeCap = Paint.Cap.ROUND
        ln.strokeWidth = 6f
        ln.color = h("#3D7BFF"); c.drawLine(34f, 43f, 66f, 43f, ln)
        ln.color = h("#34C759"); c.drawLine(34f, 56f, 66f, 56f, ln)
        ln.color = h("#FF9500"); c.drawLine(34f, 69f, 54f, 69f, ln)

        val cl = rr(32f, 4f, 68f, 25f, 8f)
        shade(c, cl, 2f, 0x50)
        fillPath(c, cl, lin(32f, 4f, 68f, 25f, h("#F6F8FC"), h("#A3AFC2"), h("#D5DCE8")))
        rim(c, cl, 0x55000000, 1.4f)
        val hole = rr(42f, 9f, 58f, 17f, 4f)
        fillPath(c, hole, lin(0f, 9f, 0f, 17f, h("#4A5568"), h("#8693A8")))
    }

    // ---------- micro: thân hình trụ xanh (đỏ khi ghi âm), giá đỡ kim loại ----------
    private fun mic(c: Canvas, rec: Boolean) {
        val l = if (rec) h("#FFB3AD") else h("#9CCBFF")
        val m = if (rec) h("#FF3B30") else h("#2F7BFF")
        val d = if (rec) h("#9E1710") else h("#1B3FA6")

        val metal = lin(0f, 28f, 0f, 96f, h("#EEF2F8"), h("#8793A8"))
        val hp = p()
        hp.style = Paint.Style.STROKE
        hp.strokeCap = Paint.Cap.ROUND
        hp.strokeWidth = 7f
        val hs = p()
        hs.style = Paint.Style.STROKE
        hs.strokeCap = Paint.Cap.ROUND
        hs.strokeWidth = 7f
        hs.color = Color.argb(0x50, 0, 0, 0)
        c.save()
        c.translate(0f, 2.5f)
        holder(c, hs)
        c.restore()
        hp.shader = metal
        holder(c, hp)

        val cap = rr(33f, 5f, 67f, 61f, 17f)
        shade(c, cap, 3f, 0x55)
        fillPath(c, cap, lin(33f, 0f, 67f, 0f, l, m, d))
        rim(c, cap, 0x40000000)

        val g = p()
        g.style = Paint.Style.STROKE
        g.strokeCap = Paint.Cap.ROUND
        g.strokeWidth = 3f
        g.color = Color.argb(110, 255, 255, 255)
        c.drawLine(41f, 30f, 59f, 30f, g)
        c.drawLine(41f, 38f, 59f, 38f, g)
        c.drawLine(41f, 46f, 59f, 46f, g)

        val sp = p()
        sp.style = Paint.Style.STROKE
        sp.strokeCap = Paint.Cap.ROUND
        sp.strokeWidth = 4.5f
        sp.color = Color.argb(160, 255, 255, 255)
        c.drawLine(40f, 13f, 40f, 23f, sp)
    }

    private fun holder(c: Canvas, q: Paint) {
        c.drawArc(RectF(21f, 28f, 79f, 76f), 0f, 180f, false, q)
        c.drawLine(50f, 76f, 50f, 90f, q)
        c.drawLine(33f, 92f, 67f, 92f, q)
    }

    // ---------- mặt cười tươi kiểu iOS 😀 (nút gói emoji): mặt vàng, mắt nâu, miệng há có răng + lưỡi ----------
    private fun face(c: Canvas) {
        val circle = Path()
        circle.addCircle(50f, 50f, 44f, Path.Direction.CW)
        shade(c, circle, 3f, 0x55)
        val q = p()
        q.shader = RadialGradient(
            40f, 30f, 82f,
            intArrayOf(h("#FFEB8A"), h("#FFD23F"), h("#F5A21B")),
            floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
        )
        c.drawPath(circle, q)
        rim(c, circle, 0x40B8650A)
        gloss(c, RectF(22f, 8f, 78f, 44f), 22f)

        // mắt: hai bầu dục nâu đậm, có điểm sáng nhỏ
        val eye = p()
        eye.shader = lin(0f, 28f, 0f, 52f, h("#7A4210"), h("#3B1D05"))
        c.drawOval(RectF(30f, 28f, 43f, 52f), eye)
        c.drawOval(RectF(57f, 28f, 70f, 52f), eye)
        val sp = p()
        sp.color = Color.argb(200, 255, 255, 255)
        c.drawCircle(35.5f, 34f, 2.6f, sp)
        c.drawCircle(62.5f, 34f, 2.6f, sp)

        // miệng há rộng hình chữ D
        val mouth = Path()
        mouth.moveTo(21f, 55f)
        mouth.quadTo(50f, 63f, 79f, 55f)
        mouth.cubicTo(77f, 80f, 63f, 87f, 50f, 87f)
        mouth.cubicTo(37f, 87f, 23f, 80f, 21f, 55f)
        mouth.close()
        val mp = p()
        mp.shader = lin(0f, 55f, 0f, 87f, h("#6A3208"), h("#3A1704"))
        c.drawPath(mouth, mp)
        c.save()
        c.clipPath(mouth)
        // hàm răng trên
        val teeth = p()
        teeth.shader = lin(0f, 52f, 0f, 69f, h("#FFFFFF"), h("#E9E4DA"))
        c.drawRect(RectF(16f, 50f, 84f, 68f), teeth)
        // lưỡi
        val tg = p()
        tg.shader = lin(0f, 72f, 0f, 92f, h("#FF8A8A"), h("#D93A55"))
        c.drawOval(RectF(33f, 73f, 67f, 98f), tg)
        c.restore()
        val ol = p()
        ol.style = Paint.Style.STROKE
        ol.strokeWidth = 1.4f
        ol.color = Color.argb(150, 70, 30, 5)
        c.drawPath(mouth, ol)
    }

    // ---------- trả góp: máy tính xanh lá, màn hình sáng, dấu % nổi ----------
    private fun loan(c: Canvas) {
        val body = rr(13f, 5f, 87f, 94f, 15f)
        shade(c, body, 3f, 0x55)
        fillPath(c, body, lin(0f, 5f, 0f, 94f, h("#8BEFA6"), h("#2DBE57"), h("#0F7A34")))
        rim(c, body, 0x40000000)
        gloss(c, RectF(16f, 7f, 84f, 45f), 13f)

        val screen = rr(23f, 14f, 77f, 33f, 5f)
        shade(c, screen, 1.8f, 0x45)
        fillPath(c, screen, lin(0f, 14f, 0f, 33f, h("#FFFFFF"), h("#CFE0F5")))
        val ln = p()
        ln.style = Paint.Style.STROKE
        ln.strokeCap = Paint.Cap.ROUND
        ln.strokeWidth = 5f
        ln.color = h("#2B4C7E")
        c.drawLine(52f, 24f, 68f, 24f, ln)

        glyph(c, "%", 50f, 63f, 54f)
    }

    // ---------- bánh răng kim loại ----------
    private fun gear(c: Canvas) {
        val path = Path()
        path.addCircle(50f, 50f, 31f, Path.Direction.CW)
        for (i in 0 until 8) {
            val t = Path()
            t.addRoundRect(RectF(41f, 5f, 59f, 31f), 5f, 5f, Path.Direction.CW)
            val mx = Matrix()
            mx.setRotate(i * 45f, 50f, 50f)
            t.transform(mx)
            path.op(t, Path.Op.UNION)
        }
        shade(c, path, 3f, 0x55)
        fillPath(c, path, lin(16f, 8f, 84f, 92f, h("#F8FAFD"), h("#B2BBCB"), h("#5E687A")))
        rim(c, path, 0x40000000, 1.4f)

        c.save()
        c.clipPath(path)
        val g = p()
        g.shader = lin(0f, 8f, 0f, 52f, h("#99FFFFFF"), h("#00FFFFFF"))
        c.drawRect(0f, 0f, 100f, 52f, g)
        c.restore()

        val ring = p()
        ring.style = Paint.Style.STROKE
        ring.strokeWidth = 2.4f
        ring.color = 0x30000000
        c.drawCircle(50f, 50f, 21f, ring)

        val hole = Path()
        hole.addCircle(50f, 50f, 12.5f, Path.Direction.CW)
        fillPath(c, hole, lin(0f, 37f, 0f, 63f, h("#2B313C"), h("#8190A6")))
        val hr = p()
        hr.style = Paint.Style.STROKE
        hr.strokeWidth = 1.6f
        hr.color = Color.argb(120, 255, 255, 255)
        c.drawArc(RectF(37.5f, 37.5f, 62.5f, 62.5f), 20f, 140f, false, hr)
    }

    // ---------- Google: ô vuông trắng bo góc, chữ G bốn màu ----------
    private fun google(c: Canvas) {
        val tile = rr(8f, 5f, 92f, 95f, 22f)
        shade(c, tile, 3f, 0x50)
        fillPath(c, tile, lin(0f, 5f, 0f, 95f, h("#FFFFFF"), h("#F1F3F4")))
        rim(c, tile, 0x40000000, 1.4f)
        val oval = RectF(24f, 24f, 76f, 76f)
        val q = p()
        q.style = Paint.Style.STROKE
        q.strokeWidth = 15f
        q.strokeCap = Paint.Cap.BUTT
        q.color = h("#EA4335"); c.drawArc(oval, 225f, 90f, false, q)
        q.color = h("#FBBC05"); c.drawArc(oval, 135f, 90f, false, q)
        q.color = h("#34A853"); c.drawArc(oval, 45f, 90f, false, q)
        q.color = h("#4285F4"); c.drawArc(oval, 0f, 45f, false, q)
        val bar = p()
        bar.color = h("#4285F4")
        c.drawRect(RectF(50f, 42.5f, 83.5f, 57.5f), bar)
        c.save(); c.clipPath(tile)
        gloss(c, RectF(10f, 7f, 90f, 40f), 14f)
        c.restore()
    }

    // ---------- quét QR: ô trắng, ba ô định vị chàm - tím, tia quét đỏ ----------
    private fun qr(c: Canvas) {
        val tile = rr(7f, 5f, 93f, 95f, 18f)
        shade(c, tile, 3f, 0x55)
        fillPath(c, tile, lin(0f, 5f, 0f, 95f, h("#FFFFFF"), h("#DCE3F0")))
        rim(c, tile, 0x40000000, 1.4f)
        val ink = lin(16f, 14f, 84f, 86f, h("#5B6CFF"), h("#2A1E8F"))
        val ring = p()
        ring.style = Paint.Style.STROKE
        ring.strokeWidth = 7f
        ring.shader = ink
        for ((x, y) in listOf(19f to 17f, 57f to 17f, 19f to 59f)) {
            c.drawRoundRect(RectF(x, y, x + 24f, y + 24f), 5f, 5f, ring)
            fillPath(c, rr(x + 8f, y + 8f, x + 16f, y + 16f, 2f), ink)
        }
        for ((x, y) in listOf(55f to 55f, 72f to 55f, 63f to 65f, 55f to 74f, 72f to 74f)) fillPath(c, rr(x, y, x + 10f, y + 10f, 2f), ink)
        val beam = rr(3f, 46f, 97f, 53f, 3.5f)
        shade(c, beam, 2f, 0x40)
        fillPath(c, beam, lin(0f, 46f, 0f, 53f, h("#FF8A80"), h("#E5261B")))
    }

    // ---------- dịch: hai bong bóng chữ (xanh "A" và cam "文") ----------
    private fun translate(c: Canvas) {
        val back = Path()
        back.addRoundRect(RectF(5f, 6f, 63f, 54f), 13f, 13f, Path.Direction.CW)
        val tailB = Path()
        tailB.moveTo(15f, 50f); tailB.lineTo(11f, 68f); tailB.lineTo(32f, 52f); tailB.close()
        back.op(tailB, Path.Op.UNION)
        shade(c, back, 3f, 0x50)
        fillPath(c, back, lin(0f, 6f, 0f, 54f, h("#86C1FF"), h("#2F7BFF"), h("#1B4FD2")))
        rim(c, back, 0x40000000, 1.4f)
        gloss(c, RectF(8f, 8f, 60f, 32f), 11f)
        glyph(c, "A", 34f, 31f, 30f)

        val front = Path()
        front.addRoundRect(RectF(37f, 40f, 95f, 88f), 13f, 13f, Path.Direction.CW)
        val tailF = Path()
        tailF.moveTo(82f, 84f); tailF.lineTo(88f, 98f); tailF.lineTo(66f, 86f); tailF.close()
        front.op(tailF, Path.Op.UNION)
        shade(c, front, 3f, 0x50)
        fillPath(c, front, lin(0f, 40f, 0f, 88f, h("#FFCB7A"), h("#FF9500"), h("#DE5F0A")))
        rim(c, front, 0x40000000, 1.4f)
        gloss(c, RectF(40f, 42f, 92f, 66f), 11f)
        glyph(c, "文", 66f, 65f, 28f)
    }
}

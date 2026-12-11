package com.vikey.keyboard

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface

/** Bảng tính trả góp vẽ đè lên bàn phím, có bàn phím số riêng. */
class LoanPanel(private val dp: Float) {
    var open = false
    private val values = arrayOf("", "30", "", "60")
    private var rate = ""
    private var reducing = true
    private var focus = 0
    private var pressedAt = -1
    private val labels = arrayOf("Giá xe", "Trả trước", "Lãi %/năm", "Số tháng")
    private val keys = listOf("1", "2", "3", "⌫", "4", "5", "6", "Xoá", "7", "8", "9", "Tiếp", ",", "0", "000", "Chèn")
    private val keyR = List(16) { RectF() }
    private val fieldR = List(4) { RectF() }
    private val methodR = RectF()
    private val closeR = RectF()
    private val toggleR = RectF()

    // ===== Máy tính cơ bản =====
    var calc = false
    private val calcKeys = listOf("C", "⌫", "%", "÷", "7", "8", "9", "×", "4", "5", "6", "−", "1", "2", "3", "+", "000", "0", ",", "=")
    private val calcR = List(20) { RectF() }
    private val dispR = RectF()
    private val insertR = RectF()
    private var cCur = ""
    private var cAcc: Double? = null
    private var cOp: Char? = null
    private var cExpr = ""
    private var cDone = false
    private var cErr = false
    private var cChain = ""          // cả dãy phép tính đang làm, ví dụ "1.000.000 + 350.000 −"
    private var cTok: String? = null // cách hiển thị toán hạng đang nhập nếu vừa bấm % (ví dụ "10%")

    // Lịch sử phép tính (chỉ giữ trong bộ nhớ, tối đa 100 dòng)
    private class Hist(val expr: String, val result: String, val raw: String)
    private val hist = ArrayList<Hist>()
    private var histOpen = false
    private var histScroll = 0f
    private val histR = RectF()
    private val clearR = RectF()
    private val tmpR = RectF()
    private var listTop = 0f
    private var listBottom = 0f
    private var downY = 0f
    private var lastY = 0f
    private var dragging = false
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG)
    private var resultTop = 0f
    private var w = 0f
    private var h = 0f

    init { values[2] = "" }

    private fun layout(width: Float, height: Float) {
        w = width; h = height
        val titleH = 30 * dp
        val resultH = 54 * dp
        resultTop = h - resultH
        closeR.set(w - 44 * dp, 0f, w, titleH)
        toggleR.set(closeR.left - 104 * dp, 3 * dp, closeR.left - 4 * dp, titleH - 3 * dp)
        histR.set(toggleR.left - 70 * dp, 3 * dp, toggleR.left - 4 * dp, titleH - 3 * dp)
        listTop = titleH
        listBottom = h - 40 * dp
        clearR.set(6 * dp, h - 36 * dp, w - 6 * dp, h - 4 * dp)
        val dispH = maxOf(36 * dp, minOf(50 * dp, (h - titleH) * 0.22f))
        dispR.set(6 * dp, titleH + 2 * dp, w - 78 * dp, titleH + dispH - 2 * dp)
        insertR.set(w - 72 * dp, titleH + 2 * dp, w - 6 * dp, titleH + dispH - 2 * dp)
        val ckw = w / 4
        val ckh = (h - titleH - dispH) / 5
        for (i in 0..19) {
            val x = (i % 4) * ckw
            val y = titleH + dispH + (i / 4) * ckh
            calcR[i].set(x + 2 * dp, y + 2 * dp, x + ckw - 2 * dp, y + ckh - 2 * dp)
        }
        val leftW = w * 0.54f
        val rowH = (resultTop - titleH) / 5
        for (i in 0..3) fieldR[i].set(6 * dp, titleH + i * rowH + 2 * dp, leftW - 4 * dp, titleH + (i + 1) * rowH - 2 * dp)
        methodR.set(6 * dp, titleH + 4 * rowH + 2 * dp, leftW - 4 * dp, resultTop - 2 * dp)
        val kw = (w - leftW - 4 * dp) / 4
        val kh = (resultTop - titleH) / 4
        for (i in 0..15) {
            val x = leftW + (i % 4) * kw
            val y = titleH + (i / 4) * kh
            keyR[i].set(x + 2 * dp, y + 2 * dp, x + kw - 2 * dp, y + kh - 2 * dp)
        }
    }

    private fun price() = Loan.money(values[0])
    private fun months() = values[3].toIntOrNull() ?: 0
    private fun result(): Loan.Result? {
        val p = price()
        val r = values[2].replace(',', '.').toDoubleOrNull() ?: return null
        return Loan.calc(p, Loan.down(values[1], p), r, months(), reducing)
    }

    private fun shown(i: Int): String {
        val v = values[i]
        if (v.isEmpty()) return when (i) { 0 -> "vd: 850 (triệu)"; 1 -> "% hoặc triệu"; 2 -> "vd: 8,5"; else -> "vd: 60" }
        return when (i) {
            0 -> Loan.fmt(price())
            1 -> if ((v.replace(',', '.').toDoubleOrNull() ?: 0.0) <= 100) "$v%" else Loan.fmt(Loan.money(v))
            2 -> "$v%"
            else -> "$v tháng"
        }
    }

    private fun fitted(cv: Canvas, s: String, x: Float, cy: Float, size: Float, max: Float) {
        text.textSize = size
        val tw = text.measureText(s)
        if (tw > max) text.textSize = size * max / tw
        val fm = text.fontMetrics
        cv.drawText(s, x, cy - (fm.ascent + fm.descent) / 2, text)
    }

    fun draw(cv: Canvas, width: Float, height: Float, bg: Int, keyColor: Int, special: Int, textColor: Int, hint: Int, blue: Int) {
        layout(width, height)
        fill.color = bg or 0xFF000000.toInt(); cv.drawRect(0f, 0f, width, height, fill)
        text.typeface = Typeface.DEFAULT_BOLD; text.color = textColor; text.textAlign = Paint.Align.LEFT
        val title = if (calc && histOpen) "Lịch sử" else if (calc) "Máy tính" else "Tính trả góp"
        fitted(cv, title, 10 * dp, closeR.centerY(), 15 * dp, (if (calc) histR.left else toggleR.left) - 14 * dp)
        text.textAlign = Paint.Align.CENTER
        fitted(cv, "✕", closeR.centerX(), closeR.centerY(), 18 * dp, closeR.width())
        fill.color = special; cv.drawRoundRect(toggleR, 7 * dp, 7 * dp, fill)
        text.color = textColor
        fitted(cv, if (calc) "Trả góp ⇄" else "Máy tính ⇄", toggleR.centerX(), toggleR.centerY(), 12 * dp, toggleR.width() - 8 * dp)
        text.typeface = Typeface.DEFAULT
        if (calc) {
            fill.color = special; cv.drawRoundRect(histR, 7 * dp, 7 * dp, fill)
            text.color = textColor; text.typeface = Typeface.DEFAULT_BOLD
            fitted(cv, if (histOpen) "Quay lại" else "Lịch sử", histR.centerX(), histR.centerY(), 12 * dp, histR.width() - 8 * dp)
            text.typeface = Typeface.DEFAULT
            if (histOpen) drawHist(cv, keyColor, special, textColor, hint) else drawCalc(cv, keyColor, special, textColor, hint, blue)
            return
        }
        for (i in 0..3) {
            val r = fieldR[i]
            fill.color = keyColor; cv.drawRoundRect(r, 7 * dp, 7 * dp, fill)
            if (i == focus) { fill.color = (blue and 0x00FFFFFF) or 0x33000000; cv.drawRoundRect(r, 7 * dp, 7 * dp, fill) }
            text.textAlign = Paint.Align.LEFT; text.color = hint
            fitted(cv, labels[i], r.left + 7 * dp, r.centerY(), 12 * dp, r.width() * 0.34f)
            text.textAlign = Paint.Align.RIGHT; text.color = if (values[i].isEmpty()) hint else textColor
            fitted(cv, shown(i), r.right - 7 * dp, r.centerY(), 14 * dp, r.width() * 0.62f)
        }
        text.textAlign = Paint.Align.CENTER
        fill.color = special; cv.drawRoundRect(methodR, 7 * dp, 7 * dp, fill)
        text.color = textColor
        fitted(cv, if (reducing) "Dư nợ giảm dần ⇄" else "Trả đều hằng tháng ⇄", methodR.centerX(), methodR.centerY(), 13 * dp, methodR.width() - 10 * dp)
        for ((i, k) in keys.withIndex()) {
            val r = keyR[i]
            val accent = k == "Chèn"
            fill.color = if (accent) blue else if (i % 4 == 3 || pressedAt == i) special else keyColor
            cv.drawRoundRect(r, 6 * dp, 6 * dp, fill)
            text.color = if (accent) 0xFFFFFFFF.toInt() else textColor
            fitted(cv, k, r.centerX(), r.centerY(), 18 * dp, r.width() - 6 * dp)
        }
        val res = result()
        val line = h - resultTop
        text.color = if (res == null) hint else textColor
        if (res == null) fitted(cv, "Nhập giá xe, trả trước, lãi suất, số tháng", w / 2, resultTop + line / 2, 13 * dp, w - 16 * dp)
        else {
            text.typeface = Typeface.DEFAULT_BOLD
            fitted(cv, (if (reducing) "Tháng đầu: " else "Mỗi tháng: ") + Loan.fmt(res.first), w / 2, resultTop + line * 0.3f, 17 * dp, w - 16 * dp)
            text.typeface = Typeface.DEFAULT; text.color = hint
            fitted(cv, "Vay ${Loan.fmt(res.loan)}  ·  Tổng lãi ${Loan.fmt(res.interest)}", w / 2, resultTop + line * 0.72f, 12 * dp, w - 16 * dp)
        }
    }

    fun press(x: Float, y: Float) {
        downY = y; lastY = y; dragging = false
        if (calc && histOpen) { pressedAt = -1; return }
        pressedAt = if (calc) calcR.indexOfFirst { it.contains(x, y) } else keyR.indexOfFirst { it.contains(x, y) }
    }
    fun cancel() { pressedAt = -1; dragging = false }

    /** Kéo ngón tay để cuộn danh sách lịch sử. */
    fun move(y: Float) {
        if (!(calc && histOpen)) return
        if (!dragging && kotlin.math.abs(y - downY) > 8 * dp) dragging = true
        if (dragging) histScroll = (histScroll + (lastY - y)).coerceIn(0f, histMax())
        lastY = y
    }

    /** Xử lý khi nhấc tay. Trả về nội dung cần chèn vào tin nhắn, hoặc null. */
    fun release(x: Float, y: Float): String? {
        pressedAt = -1
        val wasDrag = dragging
        dragging = false
        if (closeR.contains(x, y)) { open = false; histOpen = false; return null }
        if (toggleR.contains(x, y)) { calc = !calc; histOpen = false; return null }
        if (calc && histR.contains(x, y)) { histOpen = !histOpen; histScroll = 0f; return null }
        if (calc && histOpen) {
            if (wasDrag) return null
            if (clearR.contains(x, y)) { hist.clear(); histScroll = 0f; return null }
            if (y >= listTop && y < listBottom) {
                val item = histAt(y)
                if (item != null) { calcReset(); cCur = item.raw; histOpen = false }
            }
            return null
        }
        if (calc) {
            if (insertR.contains(x, y)) return calcInsert()
            val ci = calcR.indexOfFirst { it.contains(x, y) }
            if (ci >= 0) calcKey(calcKeys[ci])
            return null
        }
        for (i in 0..3) if (fieldR[i].contains(x, y)) { focus = i; return null }
        if (methodR.contains(x, y)) { reducing = !reducing; return null }
        val i = keyR.indexOfFirst { it.contains(x, y) }
        if (i < 0) return null
        val v = values[focus]
        when (val k = keys[i]) {
            "⌫" -> values[focus] = v.dropLast(1)
            "Xoá" -> values[focus] = ""
            "Tiếp" -> focus = (focus + 1) % 4
            "Chèn" -> {
                val res = result() ?: return null
                val p = price()
                rate = values[2]
                open = false
                return Loan.message(p, Loan.down(values[1], p), rate, months(), reducing, res)
            }
            "," -> if (focus != 3 && v.isNotEmpty() && ',' !in v) values[focus] = "$v,"
            else -> if (v.length + k.length <= (if (focus == 3) 3 else 13)) values[focus] = v + k
        }
        return null
    }

    // ---------- Máy tính cơ bản ----------
    private fun group(i: String) = i.reversed().chunked(3).joinToString(".").reversed()

    /** "-1234,5" -> "-1.234,5" */
    private fun fmtText(s: String): String {
        val neg = s.startsWith("-")
        val b = s.removePrefix("-")
        val i = b.substringBefore(',').ifEmpty { "0" }
        val f = if (',' in b) "," + b.substringAfter(',') else ""
        return (if (neg) "-" else "") + group(i) + f
    }

    private fun num(d: Double): String {
        var s = java.math.BigDecimal(d).setScale(8, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
        if (s == "-0") s = "0"
        return s.replace('.', ',')
    }

    private fun fmtD(d: Double) = fmtText(num(d))
    private fun curVal() = cCur.replace(',', '.').toDoubleOrNull() ?: 0.0
    private fun bad(r: Double) = r.isNaN() || r.isInfinite() || kotlin.math.abs(r) >= 1e15
    private fun compute(a: Double, op: Char, b: Double) = when (op) {
        '+' -> a + b
        '−' -> a - b
        '×' -> a * b
        else -> if (b == 0.0) Double.NaN else a / b
    }

    private fun calcReset() { cCur = ""; cAcc = null; cOp = null; cExpr = ""; cChain = ""; cTok = null; cDone = false; cErr = false }
    private fun calcFail() { calcReset(); cErr = true; cDone = true }

    private fun calcShown(): String = when {
        cErr -> "Lỗi"
        cCur.isNotEmpty() -> fmtText(cCur)
        cAcc != null -> fmtD(cAcc!!)
        else -> "0"
    }

    private fun calcKey(k: String) {
        if (cErr && k != "C") {
            if (k == "000" || k == "," || (k.length == 1 && k[0].isDigit())) cErr = false else return
        }
        when (k) {
            "C" -> calcReset()
            "⌫" -> if (!cDone && cCur.isNotEmpty()) { cCur = cCur.dropLast(1); cTok = null }
            "%" -> if (cCur.isNotEmpty() && cTok == null) {
                val tok = fmtText(cCur) + "%"
                val v = curVal()
                val a = cAcc
                cCur = num(if (a != null && (cOp == '+' || cOp == '−')) a * v / 100 else v / 100)
                cTok = tok
            }
            "+", "−", "×", "÷" -> {
                val op = k[0]
                if (cCur.isNotEmpty()) {
                    val a = cAcc
                    val o = cOp
                    val token = cTok ?: fmtText(cCur)
                    val r = if (a != null && o != null) compute(a, o, curVal()) else curVal()
                    if (bad(r)) { calcFail(); return }
                    cChain = if (a != null && o != null) "$cChain $token $op" else "$token $op"
                    cAcc = r; cCur = ""; cTok = null
                } else if (cAcc == null) return
                else {
                    // đổi dấu phép tính đang chờ, hoặc nối tiếp từ kết quả vừa tính
                    cChain = if (cOp != null && cChain.isNotEmpty()) cChain.dropLast(1) + op else fmtD(cAcc!!) + " " + op
                }
                cOp = op; cDone = false
                cExpr = cChain
            }
            "=" -> {
                val a = cAcc
                val o = cOp
                if (a != null && o != null && cCur.isNotEmpty()) {
                    val r = compute(a, o, curVal())
                    if (bad(r)) { calcFail(); return }
                    val full = "$cChain ${cTok ?: fmtText(cCur)} ="
                    cExpr = full
                    record(full, r)
                    cAcc = r; cCur = ""; cOp = null; cDone = true; cChain = ""; cTok = null
                }
            }
            else -> {
                if (cDone) { cCur = ""; cAcc = null; cOp = null; cExpr = ""; cChain = ""; cDone = false }
                cTok = null
                when {
                    k == "," -> if (',' !in cCur) cCur = cCur.ifEmpty { "0" } + ","
                    k == "000" -> if (cCur.isNotEmpty() && cCur != "0" && cCur.length + 3 <= 15) cCur += "000"
                    cCur == "0" -> cCur = k
                    cCur.length < 15 -> cCur += k
                }
            }
        }
    }

    /** Chèn kết quả (tự bấm "=" nếu đang dở phép tính) vào ô đang gõ. */
    private fun calcInsert(): String? {
        if (cErr) return null
        if (cOp != null && cAcc != null && cCur.isNotEmpty()) calcKey("=")
        if (cErr) return null
        val s = if (cCur.isNotEmpty()) fmtText(cCur) else cAcc?.let { fmtD(it) } ?: return null
        open = false
        return s
    }

    private fun record(expr: String, r: Double) {
        hist.add(Hist(expr, fmtD(r), num(r)))
        if (hist.size > 100) hist.removeAt(0)
    }

    /** Ngắt dòng phép tính dài theo từng toán hạng/dấu để xem được trọn cả dãy. */
    private fun wrap(s: String, size: Float, max: Float): List<String> {
        text.textSize = size; text.typeface = Typeface.DEFAULT
        val out = ArrayList<String>()
        var line = ""
        for (word in s.split(' ')) {
            val cand = if (line.isEmpty()) word else "$line $word"
            if (line.isNotEmpty() && text.measureText(cand) > max) { out.add(line); line = word } else line = cand
        }
        if (line.isNotEmpty()) out.add(line)
        return out
    }

    private fun histLines(item: Hist) = wrap(item.expr, 11 * dp, w - 28 * dp)
    private fun rowH(lines: Int) = (lines * 14 + 32) * dp

    private fun histMax(): Float {
        var total = 0f
        for (item in hist) total += rowH(histLines(item).size)
        return (total - (listBottom - listTop)).coerceAtLeast(0f)
    }

    /** Dòng lịch sử nằm ở toạ độ y (mới nhất ở trên cùng). */
    private fun histAt(y: Float): Hist? {
        var yy = listTop - histScroll
        for (idx in hist.indices.reversed()) {
            val h = rowH(histLines(hist[idx]).size)
            if (y >= yy && y < yy + h) return hist[idx]
            yy += h
        }
        return null
    }

    private fun drawHist(cv: Canvas, keyColor: Int, special: Int, textColor: Int, hint: Int) {
        histScroll = histScroll.coerceIn(0f, histMax())
        cv.save()
        cv.clipRect(0f, listTop, w, listBottom)
        if (hist.isEmpty()) {
            text.textAlign = Paint.Align.CENTER; text.typeface = Typeface.DEFAULT; text.color = hint
            fitted(cv, "Chưa có phép tính nào", w / 2, (listTop + listBottom) / 2, 14 * dp, w - 16 * dp)
        }
        var y = listTop - histScroll
        for (idx in hist.indices.reversed()) {
            val item = hist[idx]
            val lines = histLines(item)
            val h = rowH(lines.size)
            if (y + h >= listTop && y <= listBottom) {
                tmpR.set(6 * dp, y + 2 * dp, w - 6 * dp, y + h - 2 * dp)
                fill.color = keyColor; cv.drawRoundRect(tmpR, 8 * dp, 8 * dp, fill)
                text.textAlign = Paint.Align.RIGHT
                text.typeface = Typeface.DEFAULT; text.color = hint
                for ((j, ln) in lines.withIndex())
                    fitted(cv, ln, tmpR.right - 8 * dp, y + 14 * dp + j * 14 * dp, 11 * dp, tmpR.width() - 16 * dp)
                text.typeface = Typeface.DEFAULT_BOLD; text.color = textColor
                fitted(cv, item.result, tmpR.right - 8 * dp, y + 14 * dp + lines.size * 14 * dp + 4 * dp, 17 * dp, tmpR.width() - 16 * dp)
            }
            y += h
        }
        cv.restore()
        fill.color = special; cv.drawRoundRect(clearR, 8 * dp, 8 * dp, fill)
        text.textAlign = Paint.Align.CENTER; text.typeface = Typeface.DEFAULT_BOLD; text.color = textColor
        fitted(cv, "Xoá lịch sử", clearR.centerX(), clearR.centerY(), 14 * dp, clearR.width() - 8 * dp)
        text.typeface = Typeface.DEFAULT
    }

    /** Cắt bớt phần đầu nếu dãy phép tính quá dài, giữ phần mới nhập. */
    private fun tail(s: String, size: Float, max: Float): String {
        text.textSize = size
        if (text.measureText(s) <= max) return s
        var t = s
        while (t.length > 1 && text.measureText("…$t") > max) t = t.drop(1)
        return "…$t"
    }

    private fun drawCalc(cv: Canvas, keyColor: Int, special: Int, textColor: Int, hint: Int, blue: Int) {
        fill.color = keyColor; cv.drawRoundRect(dispR, 8 * dp, 8 * dp, fill)
        text.textAlign = Paint.Align.RIGHT
        text.typeface = Typeface.DEFAULT; text.color = hint
        fitted(cv, tail(cExpr, 11 * dp, dispR.width() - 12 * dp), dispR.right - 8 * dp, dispR.top + dispR.height() * 0.26f, 11 * dp, dispR.width() - 12 * dp)
        text.typeface = Typeface.DEFAULT_BOLD; text.color = if (cErr) hint else textColor
        fitted(cv, calcShown(), dispR.right - 8 * dp, dispR.top + dispR.height() * 0.68f, 22 * dp, dispR.width() - 12 * dp)
        text.textAlign = Paint.Align.CENTER
        fill.color = blue; cv.drawRoundRect(insertR, 8 * dp, 8 * dp, fill)
        text.color = 0xFFFFFFFF.toInt()
        fitted(cv, "Chèn", insertR.centerX(), insertR.centerY(), 15 * dp, insertR.width() - 8 * dp)
        text.typeface = Typeface.DEFAULT
        for ((i, k) in calcKeys.withIndex()) {
            val r = calcR[i]
            val accent = k == "="
            val fn = i % 4 == 3 || k == "C" || k == "⌫" || k == "%"
            fill.color = if (accent) blue else if (fn || pressedAt == i) special else keyColor
            cv.drawRoundRect(r, 6 * dp, 6 * dp, fill)
            text.color = if (accent) 0xFFFFFFFF.toInt() else textColor
            fitted(cv, k, r.centerX(), r.centerY(), 20 * dp, r.width() - 6 * dp)
        }
    }
}

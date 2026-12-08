package com.vikey.keyboard

import java.text.Normalizer

/** Bộ gõ Telex / VNI. Mỗi từ được giữ dạng (chữ gốc + dấu mũ/móc/trăng + thanh) rồi dựng lại Unicode. */
class VietEngine {
    var telex = true
    var plain = false // chế độ tiếng Anh: giữ nguyên chữ gõ
    var newTone = true // true: hoà, hoẻ, thuý (dấu ở nguyên âm sau); false: hòa, hỏe, thúy (kiểu cũ)

    private class L(var ch: Char, var upper: Boolean, var mark: Int = 0) { // mark: 1 ^, 2 ˘, 3 móc, 4 gạch đ
        var viaW = false // ư tạo ra bởi phím w đứng một mình: bấm w lần nữa sẽ trả về chữ w
    }
    private val w = ArrayList<L>()
    private var tone = 0 // 1 sắc, 2 huyền, 3 hỏi, 4 ngã, 5 nặng

    private val raw = StringBuilder() // các phím đã bấm của từ hiện tại
    private var edited = false        // đã xoá giữa chừng: không còn khớp với phím đã bấm
    private var undone = false        // đã lặp phím để bỏ dấu

    fun isEmpty() = w.isEmpty()

    /** Các phím đã bấm của từ đang gõ (để so với từ English dù Telex đã đổi chữ); nếu đã sửa giữa chừng thì dùng chữ hiện có. */
    fun rawText(): String = if (edited || plain || !telex || raw.isEmpty()) text() else raw.toString()
    fun reset() { w.clear(); tone = 0; raw.setLength(0); edited = false; undone = false }

    /** Chữ gốc nên trả lại khi từ vừa gõ không phải tiếng Việt, hoặc null. */
    fun englishRestore(): String? =
        if (plain || !telex || edited || w.isEmpty()) null else VietCheck.restore(raw.toString(), text(), undone)

    /**
     * Nạp lại một từ đã có sẵn trong ô (đã chốt bằng dấu cách, hoặc vừa xoá lùi tới nó) để gõ tiếp dấu / sửa dấu.
     * Trả về false nếu chuỗi không phải một từ chữ cái thích hợp (khi đó engine giữ nguyên trạng thái rỗng).
     */
    fun load(word: String): Boolean {
        if (plain || word.isEmpty() || word.length > 10) return false
        val nl = ArrayList<L>()
        var t = 0
        for (ch in word) {
            val d = Normalizer.normalize(ch.toString(), Normalizer.Form.NFD)
            val base = d[0]
            val lower = base.lowercaseChar()
            var mark = 0
            if (ch == '\u0111' || ch == '\u0110') {
                nl.add(L('d', ch == '\u0110', 4)); continue
            }
            if (lower !in 'a'..'z') return false
            for (k in 1 until d.length) {
                when (d[k]) {
                    '\u0302' -> mark = 1
                    '\u0306' -> mark = 2
                    '\u031B' -> mark = 3
                    '\u0301' -> if (t != 0) return false else t = 1
                    '\u0300' -> if (t != 0) return false else t = 2
                    '\u0309' -> if (t != 0) return false else t = 3
                    '\u0303' -> if (t != 0) return false else t = 4
                    '\u0323' -> if (t != 0) return false else t = 5
                    else -> return false
                }
            }
            nl.add(L(lower, base.isUpperCase(), mark))
        }
        if (nl.none { isVowelBase(it.ch) }) return false
        reset()
        w.addAll(nl)
        tone = t
        edited = true // không còn khớp với phím đã bấm: không tự trả về chữ tiếng Anh
        return true
    }

    fun backspace() {
        if (w.isNotEmpty()) w.removeAt(w.size - 1)
        if (w.none { isVowelBase(it.ch) }) tone = 0
        edited = true
        if (w.isEmpty()) reset()
    }

    /** true = đã xử lý trong từ đang gõ; false = ký tự này phải được chèn thẳng (sau khi chốt từ). */
    fun push(c: Char): Boolean {
        val used = pushKey(c)
        if (used) raw.append(c)
        return used
    }

    private fun pushKey(c: Char): Boolean {
        val lower = c.lowercaseChar()
        val upper = c.isUpperCase()
        if (plain) {
            if (!(c.isLetter() || c == '\'')) return false
            w.add(L(lower, upper)); return true
        }
        if (telex) {
            if (!c.isLetter()) return false
            when (lower) {
                's', 'f', 'r', 'x', 'j' -> if (setTone("sfrxj".indexOf(lower) + 1)) return true
                'z' -> if (tone != 0) { tone = 0; return true }
                'w' -> {
                    val lastL = w.lastOrNull()
                    if (lastL != null && lastL.viaW && lastL.ch == 'u' && lastL.mark == 3) {
                        w[w.size - 1] = L('w', lastL.upper) // w, w -> w
                        undone = true
                        return true
                    }
                    val r = applyW()
                    if (r == 1) return true
                    if (r == 2) undone = true
                    if (r == 0 && (w.isEmpty() || !isVowelBase(w.last().ch))) {
                        val nl = L('u', upper, 3)
                        nl.viaW = true
                        w.add(nl); return true
                    }
                }
                'a', 'e', 'o' -> {
                    val r = applyMark(1, lower.toString())
                    if (r == 1) return true
                    if (r == 2) undone = true
                }
                'd' -> if (strokeD(true)) return true
            }
            w.add(L(lower, upper))
            return true
        }
        // VNI
        if (c.isLetter()) { w.add(L(lower, upper)); return true }
        if (!c.isDigit()) return false
        return when (c) {
            '1', '2', '3', '4', '5' -> setTone(c - '0')
            '0' -> if (tone != 0) { tone = 0; true } else false
            '6' -> applyMark(1, "aeo") == 1
            '7' -> applyMark(3, "ou") == 1
            '8' -> applyMark(2, "a") == 1
            '9' -> strokeD(false)
            else -> false
        }
    }

    private fun isVowelBase(c: Char) = c in "aeiouy"

    private fun lastVowelIndex(): Int {
        var i = w.size - 1
        while (i >= 0 && !isVowelBase(w[i].ch) && w[i].ch in "cghmnpt") i--
        return if (i >= 0 && isVowelBase(w[i].ch)) i else -1
    }

    private fun setTone(t: Int): Boolean {
        if (w.none { isVowelBase(it.ch) }) return false
        if (tone == t) { tone = 0; undone = true; return false }
        tone = t
        return true
    }

    private fun strokeD(onlySingle: Boolean): Boolean {
        if (w.isEmpty() || w[0].ch != 'd') return false
        if (onlySingle && w.size != 1) return false
        val l = w[0]
        return when (l.mark) {
            0 -> { l.mark = 4; true }
            4 -> { l.mark = 0; undone = true; false }
            else -> false
        }
    }

    /**
     * Phím w gõ ở bất kỳ đâu sau cụm nguyên âm (kể cả cuối từ): tự tìm đúng chữ để thêm móc / trăng.
     * guiw -> gửi, muaw -> mưa, hoawc -> hoăc, toiw -> tơi, muoiw -> mươi, luuw -> lưu.
     * Kết quả trả về giống applyMark.
     */
    private fun applyW(): Int {
        val end = lastVowelIndex()
        if (end < 0) return 0
        var start = end
        while (start > 0 && isVowelBase(w[start - 1].ch)) start--
        // u trong "qu", i trong "gi" thuộc phụ âm đầu
        if (start == 1 && start < end && ((w[0].ch == 'q' && w[1].ch == 'u') || (w[0].ch == 'g' && w[1].ch == 'i'))) start = 2
        val s = (start..end).map { w[it].ch }.joinToString("")

        val uo = s.indexOf("uo")
        if (uo >= 0) {
            val u = w[start + uo]; val o = w[start + uo + 1]
            if (o.mark == 3) { o.mark = 0; u.mark = 0; return 2 }
            if (o.mark != 0) return 0
            o.mark = 3
            if (u.mark == 0) u.mark = 3
            return 1
        }
        val kind: Int
        val at: Int
        when {
            s.contains("oa") -> { at = start + s.indexOf("oa") + 1; kind = 2 }   // oă
            s.startsWith("ua") -> { at = start; kind = 3 }                       // ưa
            s.startsWith("ui") || s.startsWith("uu") -> { at = start; kind = 3 } // ưi, ưu
            s.startsWith("oi") -> { at = start; kind = 3 }                       // ơi
            w[end].ch == 'a' -> { at = end; kind = 2 }
            w[end].ch == 'o' || w[end].ch == 'u' -> { at = end; kind = 3 }
            else -> return 0
        }
        val l = w[at]
        if (l.mark == kind) { l.mark = 0; return 2 }
        if (l.mark != 0) return 0
        l.mark = kind
        return 1
    }

    /** 1 = áp dụng, 2 = hoàn tác (ký tự phải chèn thẳng), 0 = không áp dụng được */
    private fun applyMark(kind: Int, only: String): Int {
        val j = lastVowelIndex()
        if (j < 0) return 0
        val l = w[j]
        if (l.ch !in only) return 0
        val prevU = j > 0 && w[j - 1].ch == 'u' && !(j > 1 && w[j - 2].ch == 'q')
        if (l.mark == kind) {
            l.mark = 0
            if (kind == 3 && l.ch == 'o' && prevU && w[j - 1].mark == 3) w[j - 1].mark = 0
            return 2
        }
        if (l.mark != 0) return 0
        l.mark = kind
        if (kind == 3 && l.ch == 'o' && prevU && w[j - 1].mark == 0) w[j - 1].mark = 3
        return 1
    }

    private fun isV(i: Int): Boolean {
        val l = w[i]
        if (!isVowelBase(l.ch)) return false
        if (l.ch == 'u' && l.mark == 0 && i > 0 && w[i - 1].ch == 'q') return false
        if (l.ch == 'i' && i == 1 && w[0].ch == 'g' && w.size > 2 && isVowelBase(w[2].ch)) return false
        return true
    }

    private fun toneIndex(): Int {
        if (tone == 0) return -1
        val vs = w.indices.filter { isV(it) }
        if (vs.isEmpty()) return -1
        val marked = vs.filter { w[it].mark in 1..3 }
        if (marked.isNotEmpty()) return marked.last()
        if (vs.size == 1) return vs[0]
        if (vs.size == 2) {
            if (vs[1] < w.size - 1) return vs[1]
            val p = "" + w[vs[0]].ch + w[vs[1]].ch
            return if (newTone && (p == "oa" || p == "oe" || p == "uy")) vs[1] else vs[0]
        }
        return vs[1]
    }

    fun text(): String {
        if (w.isEmpty()) return ""
        val ti = toneIndex()
        val sb = StringBuilder()
        for ((i, l) in w.withIndex()) {
            var s: String
            if (l.ch == 'd' && l.mark == 4) {
                s = "đ"
            } else {
                val d = StringBuilder().append(l.ch)
                // riêng chữ "thuở": u không có móc
                val thuo = i == 2 && tone == 3 && w.size == 4 && w[0].ch == 't' && w[1].ch == 'h' && l.ch == 'u' && w[3].ch == 'o' && w[3].mark == 3
                if (!thuo) when (l.mark) { 1 -> d.append('\u0302'); 2 -> d.append('\u0306'); 3 -> d.append('\u031B') }
                if (i == ti) d.append(TONES[tone - 1])
                s = Normalizer.normalize(d, Normalizer.Form.NFC)
            }
            if (l.upper) s = s.uppercase()
            sb.append(s)
        }
        return sb.toString()
    }

    companion object {
        private val TONES = charArrayOf('\u0301', '\u0300', '\u0309', '\u0303', '\u0323')
    }
}

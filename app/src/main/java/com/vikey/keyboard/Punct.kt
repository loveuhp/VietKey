package com.vikey.keyboard

/**
 * Chuyển lời nói đã nhận diện thành văn bản có dấu câu:
 *  - lệnh đọc dấu: "chấm", "phẩy", "chấm hỏi", "chấm than", "hai chấm", "xuống dòng", "mở/đóng ngoặc"...
 *  - tự thêm dấu phẩy trước từ nối (nhưng, tuy nhiên, vì vậy...), dấu chấm / chấm hỏi cuối câu theo ngữ cảnh,
 *    và viết hoa sau dấu chấm. Là luật đoán theo từ khoá, không phải mô hình ngôn ngữ nên có thể sót hoặc nhầm.
 */
object Punct {
    private enum class K { WORD, ATTACH, OPEN, CLOSE, NL }
    private class P(val t: String, val k: K)
    private class C(val words: List<String>, val sym: String, val k: K)

    private fun c(phrase: String, sym: String, k: K = K.ATTACH) = C(phrase.split(' '), sym, k)

    private val VI = listOf(
        c("dấu chấm hỏi", "?"), c("chấm hỏi", "?"),
        c("dấu chấm than", "!"), c("chấm than", "!"), c("dấu chấm cảm", "!"), c("chấm cảm", "!"),
        c("dấu chấm phẩy", ";"), c("chấm phẩy", ";"),
        c("dấu hai chấm", ":"), c("hai chấm", ":"),
        c("dấu ba chấm", "…"), c("ba chấm", "…"), c("chấm lửng", "…"),
        c("dấu chấm", "."), c("dấu phẩy", ","), c("phẩy", ","),
        c("xuống dòng", "\n", K.NL), c("xuống hàng", "\n", K.NL),
        c("mở ngoặc kép", "“", K.OPEN), c("đóng ngoặc kép", "”", K.CLOSE),
        c("mở ngoặc", "(", K.OPEN), c("đóng ngoặc", ")", K.CLOSE)
    ).sortedByDescending { it.words.size }

    private val EN = listOf(
        c("question mark", "?"), c("exclamation mark", "!"), c("exclamation point", "!"),
        c("semicolon", ";"), c("colon", ":"), c("comma", ","), c("full stop", "."), c("ellipsis", "…"),
        c("new paragraph", "\n", K.NL), c("new line", "\n", K.NL), c("newline", "\n", K.NL),
        c("open parenthesis", "(", K.OPEN), c("close parenthesis", ")", K.CLOSE),
        c("open bracket", "(", K.OPEN), c("close bracket", ")", K.CLOSE)
    ).sortedByDescending { it.words.size }

    // "chấm" / "period" đứng một mình vừa là lệnh vừa là từ thường: chỉ đổi khi không đi với các từ này
    private val CHAM_NOUN = setOf("điểm", "công", "bài", "thi", "sóc", "dứt", "phá", "xanh", "đỏ", "đen", "tròn", "nhỏ", "bi", "câu", "hết")

    private val CONN_VI = listOf("bên cạnh đó", "tuy nhiên", "tuy vậy", "vì vậy", "vì thế", "do đó", "cho nên", "ngoài ra",
        "hơn nữa", "mặc dù", "dù vậy", "dù sao", "nhưng").map { it.split(' ') }
    private val INIT_VI = setOf("bên cạnh đó", "tuy nhiên", "tuy vậy", "vì vậy", "vì thế", "do đó", "cho nên", "ngoài ra", "hơn nữa", "dù vậy", "dù sao")
    private val CONN_EN = listOf("however", "therefore", "although", "but").map { it.split(' ') }
    private val INIT_EN = setOf("however", "therefore")

    private val NEG = setOf("không", "chẳng", "chả", "chưa", "đừng", "khỏi", "don't", "didn't", "never", "no")
    private val Q_END1 = setOf("không", "chưa", "nhỉ", "hả", "hở", "à", "chăng", "hông")
    private val Q_END_NEG = setOf("gì", "ai", "nào", "sao", "đâu")           // chỉ là câu hỏi nếu câu không có từ phủ định
    private val Q_END2 = setOf("bao nhiêu", "khi nào", "lúc nào", "mấy giờ", "thế nào", "ra sao", "sao vậy", "thế à", "hay sao", "hay không")
    private val Q_START = listOf("tại sao", "vì sao", "làm sao", "làm thế nào", "có phải", "bao giờ", "khi nào", "lúc nào", "mấy giờ",
        "bao nhiêu", "liệu", "sao lại", "sao không", "ở đâu", "cái gì", "cái nào", "là ai", "là gì")
    private val Q_EN = setOf("who", "what", "where", "when", "why", "how", "which", "is", "are", "am", "do", "does", "did", "can", "could",
        "will", "would", "should", "shall", "have", "has", "was", "were")

    private fun low(w: String) = w.lowercase().trimEnd('.', ',', '?', '!', ';', ':')

    fun process(text: String, en: Boolean, cmd: Boolean, auto: Boolean, isFinal: Boolean): String {
        val toks = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (toks.isEmpty()) return text
        val n = toks.size
        val pieces = ArrayList<P>()
        var usedCmd = false
        var i = 0
        while (i < n) {
            if (cmd) {
                var hit: C? = null
                for (cc in (if (en) EN else VI)) {
                    if (i + cc.words.size <= n && cc.words.indices.all { low(toks[i + it]) == cc.words[it] }) { hit = cc; break }
                }
                if (hit != null) { pieces.add(P(hit.sym, hit.k)); usedCmd = true; i += hit.words.size; continue }
                val w = low(toks[i])
                val bare = if (en) w == "period" else w == "chấm"
                if (bare && i > 0) {
                    val last = i == n - 1
                    val nextOk = !last && !(!en && low(toks[i + 1]) in CHAM_NOUN)
                    if (last || nextOk) { pieces.add(P(".", K.ATTACH)); usedCmd = true; i++; continue }
                }
            }
            pieces.add(P(toks[i], K.WORD)); i++
        }

        val hasPunct = Regex("[.,;:?!…]").containsMatchIn(text)
        var out: List<P> = pieces
        if (auto && !hasPunct && !usedCmd) out = addCommas(pieces, en)
        if (auto && isFinal) out = addEnd(out, en, text)
        return assemble(out)
    }

    private fun addCommas(src: List<P>, en: Boolean): List<P> {
        val words = src.map { it.t }
        val lw = words.map { low(it) }
        val conns = if (en) CONN_EN else CONN_VI
        val init = if (en) INIT_EN else INIT_VI
        val out = ArrayList<P>()
        var i = 0
        val n = words.size
        while (i < n) {
            val m = conns.firstOrNull { cw -> i + cw.size <= n && cw.indices.all { lw[i + it] == cw[it] } }
            if (m != null) {
                if (i >= 2) out.add(P(",", K.ATTACH))
                for (j in m.indices) out.add(P(words[i + j], K.WORD))
                i += m.size
                if (i - m.size == 0 && m.joinToString(" ") in init && i < n) out.add(P(",", K.ATTACH))
                continue
            }
            out.add(P(words[i], K.WORD))
            if (i == 0 && n > 1 && !en && (lw[0] == "dạ" || lw[0] == "vâng") && lw[1] != "dày") out.add(P(",", K.ATTACH))
            i++
        }
        return out
    }

    private fun addEnd(src: List<P>, en: Boolean, original: String): List<P> {
        if (src.isEmpty() || src.last().k != K.WORD) return src
        val lc = original.trimEnd().lastOrNull()
        if (lc != null && lc in setOf('.', '?', '!', '…')) return src
        val idx = src.indexOfLast { it.k == K.NL || (it.k == K.ATTACH && it.t in setOf(".", "?", "!")) }
        val sent = src.drop(idx + 1).filter { it.k == K.WORD }.map { low(it.t) }
        val total = src.count { it.k == K.WORD }
        val q = isQuestion(sent, en)
        val mark = when {
            q && total >= 2 -> "?"
            total >= 3 -> "."
            else -> return src
        }
        return src + P(mark, K.ATTACH)
    }

    private fun isQuestion(w: List<String>, en: Boolean): Boolean {
        if (w.isEmpty()) return false
        if (en) return w[0] in Q_EN
        val s1 = w[0]; val s2 = if (w.size > 1) "${w[0]} ${w[1]}" else ""
        if (Q_START.any { it == s1 || it == s2 }) return true
        if (w.size >= 3 && s2 + " " + w[2] in Q_START) return true
        val e1 = w.last(); val e2 = if (w.size > 1) "${w[w.size - 2]} ${w.last()}" else ""
        if (e2 in Q_END2) return true
        if (w.size >= 2 && e1 in Q_END1) return true
        if (w.size >= 2 && e1 in Q_END_NEG && w.none { it in NEG }) return true
        if (e1 == "đâu" && w.size >= 2 && w[w.size - 2] in setOf("ở", "đi", "là", "tới", "đến")) return true
        return false
    }

    private fun assemble(ps: List<P>): String {
        val sb = StringBuilder()
        var cap = false
        var prev: K? = null
        for (p in ps) {
            when (p.k) {
                K.WORD -> {
                    if (sb.isNotEmpty() && prev != K.OPEN && prev != K.NL) sb.append(' ')
                    sb.append(if (cap) p.t.replaceFirstChar { it.uppercaseChar() } else p.t)
                    cap = false
                }
                K.ATTACH -> { sb.append(p.t); cap = p.t == "." || p.t == "?" || p.t == "!" }
                K.CLOSE -> sb.append(p.t)
                K.OPEN -> { if (sb.isNotEmpty() && prev != K.NL && prev != K.OPEN) sb.append(' '); sb.append(p.t) }
                K.NL -> { sb.append('\n'); cap = true }
            }
            prev = p.k
        }
        return sb.toString()
    }
}

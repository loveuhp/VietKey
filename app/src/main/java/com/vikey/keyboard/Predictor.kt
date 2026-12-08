package com.vikey.keyboard

import java.io.File

/**
 * Gợi ý theo ngữ cảnh: đếm cặp / bộ ba từ (n-gram) từ kho câu mẫu và từ chính nội dung người dùng gõ.
 * Từ người dùng gõ được tính nặng hơn. Mọi dữ liệu chỉ nằm trên máy.
 */
class Predictor(private val vi: Boolean = true) {
    private val base = HashMap<String, HashMap<String, Int>>() // "" | "a" | "a b" | "a b c" | "<s>" (đầu câu) -> từ tiếp theo -> số lần
    private val user = HashMap<String, HashMap<String, Int>>()
    private val vocab = HashSet<String>()                 // mọi từ có trong kho câu mẫu / từ điển: chắc chắn đúng chính tả
    private val seen = HashMap<String, Int>()             // từ lạ (chưa có trong kho) đã gặp bao nhiêu lần trong phiên này
    private val seenMix = HashMap<String, Int>()          // từ English gặp khi đang gõ tiếng Việt: phải gõ 2 lần mới học
    @Volatile private var dirty = 0
    // bộ nhớ đệm: bỏ dấu một từ và xếp hạng từ theo khoá chỉ tính một lần (mỗi phím gõ đều tra lại, không được tính lại cả kho)
    private val plainCache = HashMap<String, String>()
    private fun pl(w: String): String {
        if (plainCache.size > 40000) plainCache.clear()
        return plainCache.getOrPut(w) { Dict.strip(w).lowercase() }
    }
    private val sortedCache = HashMap<String, List<Pair<String, Int>>>()   // xếp hạng đã gộp phần người dùng học: chỉ bỏ đúng khoá vừa đổi
    private val baseSorted = HashMap<String, List<Pair<String, Int>>>()    // xếp hạng của kho mẫu: không đổi sau khi nạp, không sắp xếp lại mỗi lần học từ mới
    // lần học gần nhất, để gỡ lại nếu người dùng xoá lùi sửa ngay từ đó (thường là gõ nhầm)
    private var lastWord = ""
    private var lastKeys: List<String> = emptyList()
    private var lastStart = false
    private val rankCmp = compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first }

    fun loadCorpus(lines: Sequence<String>) {
        for (l in lines) {
            val t = tokens(l)
            vocab.addAll(t)
            for (i in t.indices) for (k in keys(t.subList(0, i))) bump(base, k, t[i], 1)
        }
    }

    /** Thêm một từ đơn lẻ / cụm trong từ điển (độ ưu tiên thấp). */
    fun addWord(w: String) {
        val t = tokens(w)
        vocab.addAll(t)
        for (i in t.indices) for (k in keys(t.subList(0, i))) bump(base, k, t[i], 1)
    }

    /** Tên riêng / địa danh / hãng xe: có trong kho từ, nối được cả cụm (Thái Nguyên, Kia Morning...). */
    fun addProper(name: String) {
        val t = tokens(name)
        if (t.isEmpty()) return
        vocab.addAll(t)
        for (i in t.indices) for (k in keys(t.subList(0, i))) bump(base, k, t[i], if (k.isEmpty()) 1 else 3)
    }

    private fun bump(m: HashMap<String, HashMap<String, Int>>, key: String, w: String, n: Int) {
        if (m === base) { if (baseSorted.isNotEmpty()) baseSorted.clear(); if (sortedCache.isNotEmpty()) sortedCache.clear() }
        else sortedCache.remove(key)
        val h = m.getOrPut(key) { HashMap() }
        val now = (h[w] ?: 0) + n
        h[w] = now
        // từ lạ vừa đủ 2 lần: bắt đầu được gợi ý ở mọi ngữ cảnh
        if (m === user && key.isEmpty() && now == TRUST_MIN && w !in vocab) sortedCache.clear()
    }

    /** Bớt một lần học của [w] ở khoá [key]. */
    private fun drop(key: String, w: String) {
        val h = user[key] ?: return
        val cur = h[w] ?: return
        if (cur <= 1) h.remove(w) else h[w] = cur - 1
        if (h.isEmpty()) user.remove(key)
        sortedCache.remove(key)
        if (key.isEmpty() && cur - 1 < TRUST_MIN && w !in vocab) sortedCache.clear()
    }

    /** Từ [w] vừa được học ở lần gõ gần nhất. */
    fun lastLearned(): String = lastWord

    /** Người dùng xoá lùi sửa lại từ vừa chốt: gỡ lần học đó (từ gõ nhầm không được ở lại trong gợi ý). */
    fun forgetLast(word: String): Boolean {
        if (lastWord.isEmpty() || lastWord != word) return false
        lastWord = ""
        for (k in lastKeys) drop(k, word)
        if (lastStart) drop(START, word)
        dirty++
        return true
    }

    /** Từ này đã đủ tin cậy để đưa vào gợi ý chưa: có trong kho mẫu, là tên riêng, hoặc chính bạn đã gõ từ 2 lần. */
    private fun trusted(w: String): Boolean =
        w in vocab || (user[""]?.get(w) ?: 0) >= TRUST_MIN || PersonalStore.isProper(w)

    private fun keys(before: List<String>): List<String> {
        val out = arrayListOf("")
        if (before.isNotEmpty()) out.add(before.last())
        if (before.size >= 2) out.add(before[before.size - 2] + " " + before.last())
        if (before.size >= 3) out.add(before.takeLast(3).joinToString(" "))
        return out
    }

    /**
     * Từ này có đáng để học không? Từ sai chính tả / gõ lỗi thì không học, để gợi ý không đưa chúng lại.
     * - Từ đã có trong kho câu mẫu: đúng.
     * - Tiếng Việt: phải là âm tiết hợp lệ (VietCheck); tiếng Anh: không nằm trong danh sách lỗi hay gặp (EnFix).
     * - Quá dài, lặp một chữ từ 3 lần trở lên ("quáaaa", "hellooo"), tiếng Anh không có nguyên âm: bỏ.
     */
    private fun wellFormed(w: String): Boolean {
        if (w.isEmpty() || w.length > 14 || w.any { !it.isLetter() }) return false
        if (w in vocab) return true
        if (hasRun(w)) return false
        // tiếng Việt: đúng âm tiết và đúng chính tả (có dấu sắc / nặng với c, ch, p, t; k / gh / ngh...)
        if (vi) return VietCheck.isStrict(w)
        // tiếng Anh: không nằm trong danh sách lỗi, có nguyên âm, không phải gõ bừa trên hàng phím, không phải hai chữ liền kề bị đảo của một từ quen
        return !EnFix.isTypo(w) && w.any { it in VOWELS } && !mash(w) && !swapOfKnown(w)
    }

    /** Gõ bừa: quá nhiều phụ âm liền nhau, hoặc một chuỗi phím liền kề trên cùng hàng bàn phím (asdf, hjkl, qwert...). */
    private fun mash(w: String): Boolean {
        var cons = 0
        for (ch in w) { if (ch in VOWELS) cons = 0 else if (++cons >= 6) return true }
        for (r in MASH) if (r in w) return true
        return false
    }

    /** Hai chữ liền kề bị đảo chỗ của một từ đã biết (recieve, wiht, taht...): gõ nhầm, không học. */
    private fun swapOfKnown(w: String): Boolean {
        if (w.length < 4) return false
        val c = w.toCharArray()
        for (i in 0 until c.size - 1) {
            if (c[i] == c[i + 1]) continue
            val t = c[i]; c[i] = c[i + 1]; c[i + 1] = t
            val hit = String(c) in vocab
            c[i + 1] = c[i]; c[i] = t
            if (hit) return true
        }
        return false
    }

    /** Từ lạ nhưng hình dạng không có lỗi rõ ràng (tên riêng, thương hiệu...): chỉ học khi gõ đủ nhiều lần. */
    private fun plausibleUnknown(w: String): Boolean {
        if (w.isEmpty() || w.length < 2 || w.length > 24 || w.any { !it.isLetter() }) return false
        if (hasRun(w) || EnFix.isTypo(w)) return false
        return Dict.strip(w).lowercase().any { it in VOWELS }
    }

    private fun hasRun(w: String): Boolean {
        var run = 1
        for (i in 1 until w.length) {
            run = if (w[i] == w[i - 1]) run + 1 else 1
            if (run >= 3) return true
        }
        return false
    }

    /** Từ có được học ở lần gõ này không (đếm số lần gặp với từ lạ). */
    private fun admit(w: String): Boolean {
        if (wellFormed(w)) return true
        if (!plausibleUnknown(w)) return false
        val n = (seen[w] ?: 0) + 1
        seen[w] = n
        if (seen.size > 500) seen.clear()
        // tên riêng / địa danh / thương hiệu (hay viết hoa giữa câu) chỉ cần gặp 2 lần
        return n >= (if (PersonalStore.isProper(w)) 2 else UNKNOWN_MIN)
    }

    /** Ghi nhớ: [context] là các từ đứng trước, [word] là từ vừa gõ xong. */
    fun learn(context: List<String>, word: String, twice: Boolean = false, raw: String? = null, mid: Boolean = false) {
        lastWord = ""
        if (raw != null) PersonalStore.noteCase(word, raw, mid)
        if (twice && word !in vocab) {
            val n = (seenMix[word] ?: 0) + 1
            if (seenMix.size > 500) seenMix.clear()
            seenMix[word] = n
            if (n < 2) return
        }
        if (!admit(word)) return
        // chỉ giữ đoạn ngữ cảnh liền trước gồm toàn từ đúng: từ lỗi đứng trước không được kéo theo
        var from = context.size
        while (from > 0 && (context[from - 1] in vocab || wellFormed(context[from - 1]) || PersonalStore.isProper(context[from - 1]))) from--
        val ctx = context.subList(from, context.size).takeLast(3)
        val ks = keys(ctx)
        for (k in ks) bump(user, k, word, 1)
        val atStart = ctx.isEmpty() && context.isEmpty()
        if (atStart) bump(user, START, word, 1) // thói quen mở đầu câu
        lastWord = word; lastKeys = ks; lastStart = atStart
        dirty++
    }

    /**
     * Dùng cho bộ English khi đang gõ tiếng Việt: chỉ lấy từ chính người dùng đã viết (không lấy kho mẫu), đã gặp từ 2 lần trở lên,
     * tối đa [max] từ, mỗi từ đặt trên một phím chữ chưa bị từ tiếng Việt chiếm ([taken]). Chưa gõ chữ nào thì chỉ gợi ý theo ngữ cảnh.
     */
    fun flickUser(context: List<String>, typed: String, taken: Set<Char>, max: Int = 2): Map<Char, String> {
        val t = typed.lowercase()
        val out = LinkedHashMap<Char, String>()
        for (key in lookup(context, false)) {
            if (out.size >= max) break
            if (key.isEmpty() && t.isEmpty()) continue
            val h = user[key] ?: continue
            // chỉ lọc những từ khớp rồi mới xếp (trước đây xếp cả kho mỗi phím gõ)
            val cand = ArrayList<Map.Entry<String, Int>>()
            for (e in h.entries) if (e.value >= 2 && e.key != t && e.key.startsWith(t)) cand.add(e)
            if (cand.isEmpty()) continue
            cand.sortWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            for ((w, n) in cand) {
                if (out.size >= max) break
                if (n < 2 || w == t || !w.startsWith(t) || out.containsValue(w)) continue
                val c = w.getOrNull(t.length) ?: continue
                if (c in 'a'..'z' && c !in taken && c !in out) out[c] = w
            }
        }
        return out
    }

    /** Bỏ những mảnh của email / tên đăng nhập (ví dụ "tranquochuy" từ "tranquochuy1") đã lỡ học thành từ thường. */
    fun purgePersonal() {
        val words = PersonalStore.fragments().filter { it !in vocab && !wellFormed(it) }.toSet()
        if (words.isEmpty()) return
        sortedCache.clear()
        lastWord = ""
        val it1 = user.entries.iterator()
        while (it1.hasNext()) {
            val e = it1.next()
            if (e.key.split(' ').any { it in words }) { it1.remove(); dirty++; continue }
            if (e.value.keys.removeAll(words)) { dirty++; if (e.value.isEmpty()) it1.remove() }
        }
    }

    /** Số từ mới học chưa ghi xuống máy. */
    val pending: Int get() = dirty

    private fun counts(key: String): HashMap<String, Int> {
        val out = HashMap<String, Int>()
        base[key]?.forEach { (w, n) -> out[w] = n }
        // từ lạ chỉ được gợi ý khi bạn đã gõ từ 2 lần: từ gõ nhầm một lần không bao giờ hiện lại
        user[key]?.forEach { (w, n) -> if (trusted(w)) out[w] = (out[w] ?: 0) + n * 4 }
        return out
    }

    private fun sortedCounts(key: String): List<Pair<String, Int>> = sortedCache.getOrPut(key) {
        try { buildSorted(key) } catch (e: Exception) {   // phòng hờ: lỗi xếp hạng không bao giờ được làm sập bàn phím
            counts(key).entries.map { it.key to it.value }.sortedWith(rankCmp)
        }
    }

    /**
     * Xếp hạng của một khoá = kho mẫu (xếp sẵn một lần) trộn với các từ bạn đã gõ (ít hơn nhiều, chỉ xếp phần này).
     * Học thêm một từ không còn phải xếp lại cả nghìn từ của kho mẫu như trước.
     */
    private fun buildSorted(key: String): List<Pair<String, Int>> {
        val b = baseSorted.getOrPut(key) { (base[key]?.entries?.map { it.key to it.value } ?: emptyList()).sortedWith(rankCmp) }
        val u = user[key]
        if (u == null || u.isEmpty()) return b
        val bm = base[key]
        val boosted = ArrayList<Pair<String, Int>>()
        for ((w, n) in u) if (trusted(w)) boosted.add(w to ((bm?.get(w) ?: 0) + n * 4))
        if (boosted.isEmpty()) return b
        boosted.sortWith(rankCmp)
        val skip = HashSet<String>(boosted.size * 2)
        for (x in boosted) skip.add(x.first)
        val out = ArrayList<Pair<String, Int>>(b.size + boosted.size)
        var i = 0; var j = 0
        while (i < b.size || j < boosted.size) {
            while (i < b.size && b[i].first in skip) i++
            if (i >= b.size && j >= boosted.size) break   // hết cả hai danh sách (đuôi kho mẫu toàn từ đã gộp): không lấy thêm
            if (i >= b.size) { out.add(boosted[j++]); continue }
            if (j >= boosted.size) { out.add(b[i++]); continue }
            if (rankCmp.compare(b[i], boosted[j]) <= 0) out.add(b[i++]) else out.add(boosted[j++])
        }
        return out
    }

    /** Các từ xếp theo độ hợp ngữ cảnh: bộ ba > cặp > (tuỳ chọn) tần suất chung. */
    private fun ranked(context: List<String>, general: Boolean, accept: (String) -> Boolean): List<String> {
        val out = LinkedHashSet<String>()
        val ks = lookup(context, !general)
        for (k in ks) {
            if (k.isEmpty() && !general) continue
            for ((w, _) in sortedCounts(k)) {
                if (accept(w)) out.add(w)
                if (out.size >= 12) break
            }
            if (out.size >= 6) break
        }
        return out.toList()
    }

    /** Các khoá tra cứu, từ sát ngữ cảnh nhất đến chung nhất; đầu câu thì ưu tiên các từ hay mở lời. */
    private fun lookup(context: List<String>, start: Boolean): List<String> {
        val ks = keys(context.takeLast(3)).asReversed().toMutableList()
        if (start && context.isEmpty()) ks.add(0, START)
        return ks
    }

    /** Nối thêm tối đa 3 từ khi chúng gần như luôn đi sau [word]. */
    private fun extend(context: List<String>, word: String): String {
        val ctx = ArrayList(context.takeLast(2)); ctx.add(word)
        val phrase = StringBuilder(word)
        for (step in 0..2) {
            val long = if (ctx.size >= 3) ctx.takeLast(3).joinToString(" ") else null
            val key = if (long != null && counts(long).isNotEmpty()) long
                else if (ctx.size >= 2) ctx[ctx.size - 2] + " " + ctx.last() else ctx.last()
            val c = counts(key)
            val best = c.maxByOrNull { it.value } ?: break
            // câu mẫu chỉ có một cách nối thì vẫn ghép thêm 1 từ
            if (best.value < 2 && (step > 0 || c.size > 1)) break
            if (best.value * 10 < c.values.sum() * 6) break
            // từ thứ tư chỉ nối khi chính bạn đã viết như vậy ít nhất 2 lần
            if (step == 2 && (user[key]?.get(best.key) ?: 0) < 2) break
            phrase.append(' ').append(best.key); ctx.add(best.key)
        }
        return phrase.toString()
    }

    /** Gợi ý khi chưa gõ chữ nào của từ tiếp theo. */
    fun next(context: List<String>, n: Int = 3): List<String> {
        val words = ranked(context, false) { true }.take(n).toMutableList()
        if (words.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        // ô đầu: từ đơn hợp nhất; các ô sau ưu tiên cụm nếu có
        out.add(words[0])
        val p = extend(context, words[0])
        if (p != words[0]) out.add(p)
        for (w in words.drop(1)) out.add(extend(context, w))
        for (w in ranked(context, true) { true }) { if (out.size >= n) break; out.add(w) }
        return out.take(n)
    }

    /** Gợi ý hoàn thành từ đang gõ dở. */
    fun complete(context: List<String>, typed: String, n: Int = 2): List<String> {
        val t = typed.lowercase()
        val plain = pl(t)
        val hasMarks = plain != t
        val match: (String) -> Boolean = { w -> if (hasMarks) w.startsWith(t) else pl(w).startsWith(plain) }
        // ưu tiên: đúng ngữ cảnh, sau đó mới đến tần suất chung
        val found = LinkedHashSet<String>()
        ranked(context, false, match).forEach { found.add(it) }
        ranked(emptyList(), true, match).forEach { found.add(it) }
        if (found.isEmpty() && hasMarks) ranked(context, true) { pl(it).startsWith(plain) }.forEach { found.add(it) }
        found.remove(t)
        val out = LinkedHashSet<String>()
        for (w in found) {
            if (out.size >= n) break
            out.add(w)
            if (out.size < n && out.size == 1) {
                val p = extend(context, w)
                if (p != w) out.add(p)
            }
        }
        return out.toList()
    }

    /**
     * Vuốt lên chọn từ (kiểu BlackBerry 10): trả về "chữ cái trên phím -> từ", tối đa [max] từ, mỗi phím một từ.
     * Từ nằm trên phím của chữ sẽ gõ tiếp theo (xét không dấu); chưa gõ gì thì theo chữ đầu của từ.
     */
    fun flick(context: List<String>, typed: String, max: Int = 5): Map<Char, String> {
        val t = typed.lowercase()
        val plain = pl(t)
        val hasMarks = plain != t
        val out = LinkedHashMap<Char, String>()
        val used = HashSet<String>()
        fun fill(match: (String) -> Boolean) {
            for (key in lookup(context, true)) {
                if (out.size >= max) return
                for ((w, _) in sortedCounts(key)) {
                    if (out.size >= max) return
                    if (w == t || w in used || !match(w)) continue
                    val p = pl(w)
                    // từ chỉ khác dấu với phần đã gõ: đặt trên phím chữ cuối
                    val c = p.getOrNull(plain.length) ?: if (p.length == plain.length) plain.lastOrNull() else null
                    if (c != null && c in 'a'..'z' && c !in out) { out[c] = w; used.add(w) }
                }
            }
        }
        if (t.isEmpty()) fill { true }
        else {
            fill { if (hasMarks) it.startsWith(t) else pl(it).startsWith(plain) }
            if (out.isEmpty() && hasMarks) fill { pl(it).startsWith(plain) }
        }
        // không chỉ từ đơn: nối thêm các từ gần như luôn đi liền sau (cụm quen dùng, tên địa danh, tên hãng xe...)
        for ((c, w) in out.entries.toList()) out[c] = phrase(context, w)
        return out
    }

    /** Từ [w] kèm các từ hay đi liền sau, gọn trong [FLICK_CHARS] ký tự. */
    private fun phrase(context: List<String>, w: String): String {
        var p = extend(context, w)
        while (p.length > FLICK_CHARS && ' ' in p) p = p.substringBeforeLast(' ')
        return p
    }

    // ---------- lưu phần đã học ----------
    fun loadUser(f: File) {
        user.clear(); sortedCache.clear()
        if (!f.exists()) return
        var dropped = 0
        try {
            f.forEachLine { l ->
                val p = l.split('\t')
                if (p.size != 3) return@forEachLine
                val n = p[2].toIntOrNull() ?: return@forEachLine
                // dọn luôn những từ lỗi đã lỡ học từ các phiên bản trước
                val keyOk = p[0].isEmpty() || p[0] == START || p[0].split(' ').all { it in vocab || wellFormed(it) || PersonalStore.isProper(it) || (n >= UNKNOWN_MIN && plausibleUnknown(it)) }
                val wordOk = p[1] in vocab || wellFormed(p[1]) || PersonalStore.isProper(p[1]) || (n >= UNKNOWN_MIN && plausibleUnknown(p[1]))
                if (keyOk && wordOk) bump(user, p[0], p[1], n) else dropped++
            }
        } catch (e: Exception) { }
        purgePersonal()
        if (dropped > 0) dirty += dropped // để lần lưu tới ghi lại bản đã dọn sạch
    }

    /**
     * Lưu phần đã học. Chỉ chụp lại dữ liệu trên luồng gọi; việc xếp, nối chuỗi và ghi file chạy ở luồng nền
     * (trước đây ghi thẳng trên luồng giao diện nên cứ vài từ lại khựng một nhịp). [sync]: ghi ngay (lúc tắt dịch vụ).
     */
    fun save(f: File, sync: Boolean = false) {
        if (dirty == 0) return
        val rows = ArrayList<Triple<String, String, Int>>()
        user.forEach { (k, h) -> h.forEach { (w, n) -> rows.add(Triple(k, w, n)) } }
        val saved = dirty
        dirty = 0
        BgIo.run(sync) {
            try {
                // giới hạn dung lượng: giữ các mục dùng nhiều nhất
                val keep = if (rows.size > 30000) rows.sortedByDescending { it.third }.take(30000) else rows
                // ghi ra file tạm rồi đổi tên: máy tắt giữa chừng cũng không mất dữ liệu cũ
                val tmp = File(f.path + ".tmp")
                val sb = StringBuilder(keep.size * 24)
                for (r in keep) { if (sb.isNotEmpty()) sb.append('\n'); sb.append(r.first).append('\t').append(r.second).append('\t').append(r.third) }
                tmp.writeText(sb.toString())
                if (!tmp.renameTo(f)) dirty += saved
            } catch (e: Exception) { dirty += saved }
        }
    }

    companion object {
        private const val START = "<s>"
        private const val UNKNOWN_MIN = 3   // từ lạ phải gõ ít nhất 3 lần mới được học
        private const val TRUST_MIN = 2     // từ chưa có trong kho mẫu phải do chính bạn gõ từ 2 lần mới được đưa vào gợi ý
        // chuỗi phím liền kề trên bàn phím (gõ bừa): hàng giữa / hàng dưới 4 phím, hàng trên 5 phím, cả chiều ngược
        private val MASH = listOf("asdf", "sdfg", "dfgh", "fghj", "ghjk", "hjkl", "zxcv", "xcvb", "cvbn", "vbnm",
            "fdsa", "gfds", "hgfd", "jhgf", "kjhg", "lkjh", "vcxz", "bvcx", "nbvc", "mnbv",
            "qwert", "werty", "ertyu", "rtyui", "tyuio", "yuiop", "trewq", "ytrew", "uytre", "iuytr", "oiuyt", "poiuy")
        private const val VOWELS = "aeiouy"
        private val split = Regex("[^\\p{L}\\p{M}]+")
        fun tokens(s: String): List<String> =
            java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFC).lowercase().split(split).filter { it.isNotEmpty() }

        /** Các từ của câu đang viết (dừng ở dấu câu, xuống dòng, chữ số). */
        fun context(before: String): List<String> {
            val cut = before.indexOfLast { it in ".!?\n,;:()\"" || it.isDigit() }
            return tokens(before.substring(cut + 1))
        }

        const val FLICK_CHARS = 28   // nhãn vuốt lên dài tối đa chừng này ký tự (cả cụm)
        private val properMap = HashMap<String, String>()   // "thái nguyên" -> "Thái Nguyên"
        private var properMax = 1
        init { registerProper(listOf("Thái Nguyên", "Hà Nội", "Việt Nam", "THACO AUTO", "THACO", "HOWO", "SITRAK")) }

        /** Danh sách tên riêng để viết hoa đúng cách khi gợi ý. */
        fun registerProper(names: List<String>) {
            for (n in names) {
                val d = java.text.Normalizer.normalize(n.trim(), java.text.Normalizer.Form.NFC)
                if (d.isEmpty()) continue
                val k = d.lowercase().split(' ').filter { it.isNotEmpty() }
                if (k.isEmpty()) continue
                properMap[k.joinToString(" ")] = d
                if (k.size > properMax) properMax = k.size
            }
        }

        /** Viết hoa lại tên riêng quen thuộc (cụm dài nhất trước). */
        fun pretty(s: String): String {
            if (s.isEmpty()) return s
            val ws = s.split(' ')
            val sb = StringBuilder()
            var i = 0
            while (i < ws.size) {
                var done = false
                for (len in minOf(properMax, ws.size - i) downTo 1) {
                    val key = ws.subList(i, i + len).joinToString(" ")
                    if (key != key.lowercase()) continue   // đã có chữ hoa: giữ như bạn viết
                    val d = properMap[java.text.Normalizer.normalize(key, java.text.Normalizer.Form.NFC)] ?: continue
                    sb.append(d); i += len; done = true
                    break
                }
                if (!done) {
                    val w = ws[i]
                    // tên riêng / địa danh / thương hiệu bạn hay viết hoa (Đà Nẵng, Toyota...)
                    sb.append(if (w.isNotEmpty() && w == w.lowercase()) (PersonalStore.caseOf(w) ?: w) else w)
                    i++
                }
                if (i < ws.size) sb.append(' ')
            }
            return sb.toString()
        }
    }
}

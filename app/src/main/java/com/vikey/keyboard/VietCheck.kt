package com.vikey.keyboard

import java.text.Normalizer

/** Kiểm tra một chuỗi có phải âm tiết tiếng Việt hợp lệ không. */
object VietCheck {
    private val onsets = listOf("", "b", "c", "ch", "d", "đ", "g", "gh", "gi", "h", "k", "kh", "l", "m", "n", "ng",
        "ngh", "nh", "p", "ph", "qu", "r", "s", "t", "th", "tr", "v", "x")
    private val rimes = ("a ac ach ai am an ang anh ao ap at au ay " +
        "ăc ăk ăm ăn ăng ăp ăt âc âm ân âng âp ât âu ây " +
        "e ec em en eng eo ep et ê êch êm ên ênh êp êt êu " +
        "i ia ich im in inh ip it iu iêc iêm iên iêng iêp iêt iêu " +
        "o oa oac oach oai oam oan oang oanh oao oap oat oay oc oe oen oeo oet oi om on ong ooc oong op ot " +
        "oăc oăm oăn oăng oăt ô ôc ôi ôm ôn ông ôp ôt ơ ơi ơm ơn ơp ơt " +
        "u ua uc ui um un ung up ut uy uya uych uyn uynh uyt uyu uyên uyêt " +
        "uân uâng uât uây uê uêch uênh uôc uôi uôm uôn uông uôt uơ " +
        "ư ưa ưc ưi ưm ưn ưng ưt ưu ươc ươi ươm ươn ương ươp ươt ươu " +
        "y yêm yên yêng yêt yêu ynh yt").split(" ").toHashSet()
    private const val TONES = "̣́̀̉̃"

    fun isValid(word: String): Boolean {
        val d = Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)
        val tones = d.filter { it in TONES }
        if (tones.length > 1) return false
        val s = Normalizer.normalize(d.filter { it !in TONES }, Normalizer.Form.NFC)
        if (s.isEmpty()) return false
        // âm tiết kết thúc bằng c, ch, p, t chỉ mang dấu sắc hoặc nặng
        if (tones.isNotEmpty() && (s.endsWith("c") || s.endsWith("ch") || s.endsWith("p") || s.endsWith("t")) &&
            tones[0] != '́' && tones[0] != '̣') return false
        if ((s == "gi" || s.startsWith("gi")) && s.substring(1) in rimes) return true // gì, gin
        return onsets.any { s.startsWith(it) && s.substring(it.length) in rimes }
    }


    /**
     * Chặt hơn [isValid], chỉ dùng để quyết định có HỌC một chữ mới hay không (không dùng để tự trả lại tiếng Anh):
     * - âm tiết kết thúc bằng c, ch, p, t bắt buộc có dấu sắc hoặc nặng ("đươc", "hoc", "dôc" là gõ thiếu dấu, không phải từ);
     * - đúng quy tắc chính tả: c / g / ng đứng trước e, ê, i phải viết k / gh / ngh, và ngược lại k / gh / ngh chỉ đứng trước e, ê, i.
     */
    fun isStrict(word: String): Boolean {
        if (!isValid(word)) return false
        val d = Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)
        val hasTone = d.any { it in TONES }
        val s = Normalizer.normalize(d.filter { it !in TONES }, Normalizer.Form.NFC)
        if (!hasTone && (s.endsWith("c") || s.endsWith("ch") || s.endsWith("p") || s.endsWith("t"))) return false
        fun front(rest: String, withY: Boolean) = rest.isNotEmpty() && (rest[0] == 'e' || rest[0] == 'ê' || rest[0] == 'i' || (withY && rest[0] == 'y'))
        return when {
            s.startsWith("ngh") -> front(s.substring(3), false)
            s.startsWith("ng") -> !front(s.substring(2), false)
            s.startsWith("gh") -> front(s.substring(2), false)
            s.startsWith("gi") -> true
            s.startsWith("g") -> !front(s.substring(1), false)
            s.startsWith("kh") -> true
            s.startsWith("k") -> front(s.substring(1), true)
            s.startsWith("ch") -> true
            s.startsWith("c") -> !front(s.substring(1), true)
            else -> true
        }
    }

    // từ tiếng Anh hay dùng mà Telex biến thành chữ trông giống tiếng Việt, hoặc người gõ đã lặp phím
    private val english = ("wifi off box post class boss pass miss less press staff office sale size file " +
        "user news web view show new now how law saw few " +
        "office offer coffee effect effort affect stuff order error sorry mirror current carry marry arrow tomorrow " +
        "borrow different difficult message password process success address access business express glass grass " +
        "cross loss kiss mass assist issue session mission discuss dress guess fitness").split(" ").toHashSet()

    /**
     * Trả về chữ gốc đã gõ nếu nên trả lại tiếng Anh, ngược lại null.
     * [raw] là các phím đã bấm, [text] là kết quả Telex, [undone] = người dùng đã chủ động lặp phím để bỏ dấu.
     */
    fun restore(raw: String, text: String, undone: Boolean): String? {
        if (raw.length < 2 || raw == text) return null
        if (raw.lowercase() in english) return raw
        val low = text.lowercase()
        // người dùng lặp phím để bỏ dấu và kết quả đã là chữ không dấu: giữ theo ý họ
        if (undone && low.all { it.code < 128 }) return null
        // viết tắt chỉ gồm phụ âm có chữ đ: đc, đt, đk...
        if ('đ' in low && Normalizer.normalize(low, Normalizer.Form.NFD).none { it in "aeiouy" }) return null
        // kéo dài chữ cuối cho biểu cảm: "quáaaa", "khônggg"
        var core = low
        while (core.length > 1 && core[core.length - 1] == core[core.length - 2]) core = core.dropLast(1)
        if (low.length - core.length >= 2 && isValid(core)) return null
        return if (isValid(low)) null else raw
    }
}

package com.vikey.keyboard

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Dịch trực tiếp Việt <-> ngôn ngữ phổ thông bằng dịch vụ Google Translate (không cần khoá, cần mạng).
 * Tự nhận ngôn ngữ nguồn: nếu không phải tiếng Việt thì dịch sang tiếng Việt,
 * nếu là tiếng Việt thì dịch sang ngoại ngữ người dùng chọn.
 * Chạy trong luồng nền; ném Exception khi lỗi mạng hoặc bị giới hạn.
 */
object Translator {
    class Lang(val code: String, val name: String)
    class Result(val text: String, val src: String, val dst: String)

    val langs = listOf(
        Lang("en", "English"), Lang("zh-CN", "中文"), Lang("ja", "日本語"),
        Lang("ko", "한국어"), Lang("fr", "Français"), Lang("de", "Deutsch"),
        Lang("es", "Español"), Lang("ru", "Русский"), Lang("th", "ไทย"),
        Lang("id", "Indonesia"), Lang("pt", "Português"), Lang("it", "Italiano"),
        Lang("ar", "العربية"), Lang("hi", "हिन्दी"),
        Lang("lo", "ລາວ"), Lang("km", "ខ្មែរ"), Lang("ms", "Melayu"), Lang("tl", "Filipino"), Lang("my", "မြန်မာ")
    )

    /** Mã ngắn để hiện trên nút: "zh-CN" -> "ZH". */
    fun code(c: String): String = c.substringBefore('-').uppercase()

    /** Chiều dịch. */
    const val MODE_AUTO = 0    // tiếng Việt <-> ngoại ngữ, tự nhận
    const val MODE_TO_VI = 1   // ngoại ngữ -> tiếng Việt
    const val MODE_FROM_VI = 2 // tiếng Việt -> ngoại ngữ
    val modeNames = listOf("Tự động", "→ Tiếng Việt", "Việt →")

    fun nameOf(code: String): String = if (code == "auto") "Tự nhận diện" else
        langs.firstOrNull { it.code.equals(code, true) }?.name ?: code.uppercase()

    /** Cắt văn bản dài thành các đoạn <= max ký tự, ưu tiên cắt ở cuối câu. */
    private fun chunks(t: String, max: Int = 500): List<String> {
        val out = ArrayList<String>()
        var s = t
        while (s.length > max) {
            var cut = s.lastIndexOfAny(charArrayOf('.', '!', '?', '\n', '。'), max)
            if (cut < max / 3) cut = s.lastIndexOf(' ', max)
            if (cut < max / 3) cut = max - 1
            out.add(s.substring(0, cut + 1))
            s = s.substring(cut + 1)
        }
        if (s.isNotEmpty()) out.add(s)
        return out
    }

    private fun call(text: String, tl: String, sl: String = "auto"): Result {
        val u = "https://translate.googleapis.com/translate_a/single?client=gtx&dt=t&sl=" + URLEncoder.encode(sl, "UTF-8") + "&tl=" +
            URLEncoder.encode(tl, "UTF-8") + "&q=" + URLEncoder.encode(text, "UTF-8")
        val c = URL(u).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8000
            c.readTimeout = 12000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) VietKey")
            val code = c.responseCode
            if (code == 429) throw Exception("Google tạm giới hạn lượt dịch, thử lại sau ít phút.")
            if (code != 200) throw Exception("Dịch lỗi (mã $code).")
            val raw = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONArray(raw)
            val segs = root.getJSONArray(0)
            val sb = StringBuilder()
            for (i in 0 until segs.length()) {
                val s = segs.optJSONArray(i) ?: continue
                sb.append(s.optString(0, ""))
            }
            val src = if (root.length() > 2 && !root.isNull(2)) root.optString(2, "") else ""
            return Result(sb.toString(), src, tl)
        } finally {
            c.disconnect()
        }
    }

    /** Dịch theo một chiều cố định. [from] có thể là "auto". */
    private fun oneWay(parts: List<String>, from: String, to: String): Result {
        val out = StringBuilder()
        var src = from
        for ((i, part) in parts.withIndex()) {
            val r = call(part, to, from)
            if (i == 0 && from == "auto" && r.src.isNotEmpty()) src = r.src
            if (out.isNotEmpty()) out.append(' ')
            out.append(r.text.trim())
        }
        return Result(out.toString(), src, to)
    }

    fun translate(text: String, other: String, mode: Int, from: String): Result {
        val parts = chunks(text.take(1500))
        if (parts.isEmpty()) return Result("", "", "vi")
        return when (mode) {
            MODE_TO_VI -> oneWay(parts, from, "vi")
            MODE_FROM_VI -> oneWay(parts, "vi", other)
            else -> translate(text, other)
        }
    }

    /** [other] = mã ngoại ngữ người dùng chọn (en, ja, ko, ...). */
    fun translate(text: String, other: String): Result {
        val parts = chunks(text.take(1500))
        if (parts.isEmpty()) return Result("", "", "vi")
        val first = call(parts[0], "vi")
        val toVi = !first.src.equals("vi", true)
        val tl = if (toVi) "vi" else other
        val out = StringBuilder()
        for ((i, part) in parts.withIndex()) {
            val r = if (i == 0 && toVi) first else call(part, tl)
            if (out.isNotEmpty()) out.append(' ')
            out.append(r.text.trim())
        }
        return Result(out.toString(), if (first.src.isEmpty()) "auto" else first.src, tl)
    }
}

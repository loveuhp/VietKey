package com.vikey.keyboard

import android.content.Context
import java.io.File

/**
 * Từ viết tắt do người dùng tự tạo: gõ "tn" rồi bấm dấu cách / xuống dòng thì tự thành "Thái Nguyên".
 * Lưu trên máy (noBackupFilesDir/abbrev.txt), mỗi dòng "viết tắt TAB nội dung" (xuống dòng trong nội dung ghi là \n).
 * Có trong file sao lưu. Cài đặt và bộ gõ chạy cùng tiến trình nhưng file cũng có thể bị đổi do khôi phục sao lưu,
 * nên bộ nhớ đệm được nạp lại khi file đổi.
 */
object Abbrev {
    const val FILE = "abbrev.txt"
    const val MAX_ITEMS = 500
    const val MAX_KEY = 20
    const val MAX_VALUE = 500

    private val map = LinkedHashMap<String, String>()   // viết tắt (chữ thường) -> nội dung
    private val shown = HashMap<String, String>()        // viết tắt (chữ thường) -> cách người dùng viết
    private var stamp = -1L
    private var stampLen = -1L

    private fun file(ctx: Context) = File(ctx.noBackupFilesDir, FILE)

    @Synchronized
    private fun ensure(ctx: Context) {
        val f = file(ctx)
        val t = if (f.exists()) f.lastModified() else 0L
        val n = if (f.exists()) f.length() else 0L
        if (t == stamp && n == stampLen) return
        stamp = t; stampLen = n
        map.clear(); shown.clear()
        try {
            if (f.exists()) f.forEachLine { l ->
                val i = l.indexOf('\t')
                if (i <= 0) return@forEachLine
                val k = l.substring(0, i)
                val v = l.substring(i + 1).replace("\\n", "\n")
                if (validKey(k) && v.isNotEmpty()) { map[k.lowercase()] = v; shown[k.lowercase()] = k }
            }
        } catch (e: Exception) { }
    }

    /** Viết tắt hợp lệ: 1-20 ký tự, chỉ chữ và số (không khoảng trắng, không dấu câu). */
    fun validKey(k: String) = k.length in 1..MAX_KEY && k.all { it.isLetterOrDigit() }

    /** Danh sách (viết tắt, nội dung) theo thứ tự abc. */
    fun list(ctx: Context): List<Pair<String, String>> {
        ensure(ctx)
        return synchronized(this) { map.keys.sorted().map { (shown[it] ?: it) to map[it]!! } }
    }

    fun count(ctx: Context): Int { ensure(ctx); return synchronized(this) { map.size } }

    /** Nội dung của [key] (không phân biệt hoa thường), hoặc null. */
    fun find(ctx: Context, key: String): String? {
        if (key.isEmpty() || key.length > MAX_KEY) return null
        ensure(ctx)
        return synchronized(this) { map[key.lowercase()] }
    }

    /**
     * Thêm hoặc sửa. [old]: viết tắt cũ khi sửa (đổi tên thì xoá tên cũ). Trả về null nếu thành công, ngược lại là lời báo lỗi.
     */
    fun put(ctx: Context, old: String?, key: String, value: String): String? {
        val k = key.trim()
        val v = value.trim()
        if (!validKey(k)) return "Viết tắt chỉ gồm chữ và số, tối đa $MAX_KEY ký tự, không có khoảng trắng."
        if (v.isEmpty()) return "Hãy nhập nội dung đầy đủ."
        if (v.length > MAX_VALUE) return "Nội dung tối đa $MAX_VALUE ký tự."
        ensure(ctx)
        synchronized(this) {
            val lk = k.lowercase()
            val lo = old?.lowercase()
            if (lk != lo && map.containsKey(lk)) return "Viết tắt \"$k\" đã có rồi."
            if (lo == null && map.size >= MAX_ITEMS) return "Tối đa $MAX_ITEMS từ viết tắt."
            if (lo != null) { map.remove(lo); shown.remove(lo) }
            map[lk] = v; shown[lk] = k
            save(ctx)
        }
        return null
    }

    fun remove(ctx: Context, key: String) {
        ensure(ctx)
        synchronized(this) {
            map.remove(key.lowercase()); shown.remove(key.lowercase())
            save(ctx)
        }
    }

    private fun save(ctx: Context) {
        try {
            val f = file(ctx)
            val tmp = File(f.parentFile, "$FILE.tmp")
            tmp.writeText(map.keys.joinToString("\n") { "${shown[it] ?: it}\t${map[it]!!.replace("\n", "\\n")}" })
            if (tmp.renameTo(f)) { stamp = f.lastModified(); stampLen = f.length() }
        } catch (e: Exception) { }
    }
}

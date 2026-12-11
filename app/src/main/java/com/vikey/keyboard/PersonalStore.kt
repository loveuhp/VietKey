package com.vikey.keyboard

import android.content.Context
import java.io.File

/**
 * Kho nhỏ nằm trên máy (noBackupFilesDir): email, số điện thoại, tên đăng nhập bạn hay gõ,
 * và cách viết hoa của tên riêng / địa danh / thương hiệu (Đà Nẵng, Toyota, VinFast...).
 * Không bao giờ lưu mật khẩu hay dãy số dài (số tài khoản, số thẻ): số điện thoại chỉ nhận đúng định dạng di động Việt Nam.
 */
object PersonalStore {
    const val EMAIL = 'e'
    const val USER = 'u'
    const val PHONE = 'p'

    class Item(val kind: Char, val value: String, var count: Int, var last: Long)
    private class Case(var display: String, var cap: Int, var low: Int)

    private val items = ArrayList<Item>()
    private val cased = HashMap<String, Case>()
    private var dir: File? = null
    private var loaded = false
    @Volatile private var dirtyItems = false
    @Volatile private var dirtyCase = false

    private const val MAX_ITEMS = 150
    private const val MAX_CASE = 3000

    private val emailRe = Regex("^[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$")
    private val phoneRe = Regex("^(0|\\+84)[35789][0-9]{8}$")
    private val userRe = Regex("^[A-Za-z0-9._-]{4,32}$")

    fun isEmail(s: String) = emailRe.matches(s)
    fun isPhone(s: String) = phoneRe.matches(s)
    /** Tên đăng nhập: phải có chữ (không chỉ toàn số), không phải email. */
    fun isUser(s: String) = userRe.matches(s) && s.any { it.isLetter() }

    fun init(ctx: Context) {
        if (loaded) return
        dir = ctx.noBackupFilesDir
        loaded = true
        items.clear(); cased.clear()
        try {
            File(dir, "personal.txt").takeIf { it.exists() }?.forEachLine { l ->
                val p = l.split('\t')
                if (p.size != 4) return@forEachLine
                val kind = p[0].singleOrNull() ?: return@forEachLine
                val n = p[2].toIntOrNull() ?: return@forEachLine
                val t = p[3].toLongOrNull() ?: return@forEachLine
                val ok = when (kind) { EMAIL -> isEmail(p[1]); PHONE -> isPhone(p[1]); USER -> isUser(p[1]); else -> false }
                if (ok) items.add(Item(kind, p[1], n, t))
            }
            File(dir, "cased.txt").takeIf { it.exists() }?.forEachLine { l ->
                val p = l.split('\t')
                if (p.size != 4) return@forEachLine
                val cap = p[2].toIntOrNull() ?: return@forEachLine
                val low = p[3].toIntOrNull() ?: return@forEachLine
                cased[p[0]] = Case(p[1], cap, low)
            }
        } catch (e: Exception) { }
    }

    /** Nạp lại từ file (sau khi khôi phục sao lưu). */
    fun reload(ctx: Context) { loaded = false; init(ctx) }

    // ---------- email / số điện thoại / tên đăng nhập ----------

    /** Ghi nhớ một lần dùng. Trả về true nếu là mục mới. */
    fun learn(kind: Char, value: String): Boolean {
        val now = System.currentTimeMillis()
        val e = items.firstOrNull { it.kind == kind && it.value.equals(value, ignoreCase = true) }
        if (e != null) {
            e.count++; e.last = now
            dirtyItems = true; save()
            return false
        }
        items.add(Item(kind, value, 1, now))
        if (items.size > MAX_ITEMS) {
            val drop = items.minWithOrNull(compareBy<Item> { it.count }.thenBy { it.last })
            if (drop != null) items.remove(drop)
        }
        dirtyItems = true; save()
        return true
    }

    /** [value] có đúng là một email / số / tên đăng nhập đã lưu không (không phân biệt hoa thường). */
    fun has(value: String): Boolean = items.any { it.value.equals(value, ignoreCase = true) }

    /** Chọn một gợi ý đã lưu cũng tính là một lần dùng. */
    fun touch(value: String) {
        val e = items.firstOrNull { it.value.equals(value, ignoreCase = true) } ?: return
        e.count++; e.last = System.currentTimeMillis()
        dirtyItems = true; save()
    }

    /** Các cụm chữ (từ 3 chữ cái) nằm trong email / tên đăng nhập đã lưu: không phải từ thường nên không được học như từ. */
    fun fragments(): Set<String> {
        val out = HashSet<String>()
        val re = Regex("[A-Za-z]{3,}")
        for (it in items) if (it.kind == EMAIL || it.kind == USER) re.findAll(it.value).forEach { m -> out.add(m.value.lowercase()) }
        return out
    }

    /** Các mục có [kinds] bắt đầu bằng [token] (không phân biệt hoa thường), dùng nhiều và gần đây trước. [userMin]: số lần tối thiểu của tên đăng nhập. */
    fun match(token: String, kinds: String, max: Int, userMin: Int = 1): List<Item> =
        items.filter {
            it.kind in kinds && it.count >= (if (it.kind == USER) userMin else 1) &&
                it.value.length > token.length && it.value.startsWith(token, ignoreCase = true)
        }.sortedWith(compareByDescending<Item> { it.count }.thenByDescending { it.last }).take(max)

    // ---------- cách viết hoa của tên riêng ----------

    /**
     * Ghi nhận cách viết của một từ (chỉ khi nó nằm giữa câu): viết hoa giữa câu nhiều lần thì coi là tên riêng.
     * Từ viết hoa đầu câu không nói lên điều gì nên không tính.
     */
    fun noteCase(lower: String, raw: String, mid: Boolean) {
        if (!mid || raw.length < 2) return
        val e = cased[lower]
        if (e == null) {
            if (raw == lower || raw.none { it.isUpperCase() }) return
            if (cased.size >= MAX_CASE) {
                val drop = cased.entries.minByOrNull { it.value.cap }?.key
                if (drop != null) cased.remove(drop)
            }
            cased[lower] = Case(raw, 1, 0)
        } else if (raw == e.display) e.cap++
        else if (raw == lower) e.low++
        else return
        dirtyCase = true
    }

    /** Cách viết đã học (chỉ khi viết hoa từ 2 lần và nhiều hơn viết thường), hoặc null. */
    fun caseOf(lower: String): String? {
        val e = cased[lower] ?: return null
        return if (e.cap >= 2 && e.cap > e.low) e.display else null
    }

    fun isProper(lower: String) = caseOf(lower) != null

    /** Chụp nội dung trên luồng gọi (nhỏ), ghi file ở luồng nền để không làm khựng bàn phím. [sync]: ghi ngay (lúc tắt dịch vụ). */
    fun save(sync: Boolean = false) {
        val d = dir ?: return
        var itemsText: String? = null
        var caseText: String? = null
        if (dirtyItems) { itemsText = items.joinToString("\n") { "${it.kind}\t${it.value}\t${it.count}\t${it.last}" }; dirtyItems = false }
        if (dirtyCase) { caseText = cased.entries.joinToString("\n") { "${it.key}\t${it.value.display}\t${it.value.cap}\t${it.value.low}" }; dirtyCase = false }
        if (itemsText == null && caseText == null) return
        BgIo.run(sync) {
            try {
                if (itemsText != null) {
                    val tmp = File(d, "personal.txt.tmp")
                    tmp.writeText(itemsText)
                    if (!tmp.renameTo(File(d, "personal.txt"))) dirtyItems = true
                }
                if (caseText != null) {
                    val tmp = File(d, "cased.txt.tmp")
                    tmp.writeText(caseText)
                    if (!tmp.renameTo(File(d, "cased.txt"))) dirtyCase = true
                }
            } catch (e: Exception) { if (itemsText != null) dirtyItems = true; if (caseText != null) dirtyCase = true }
        }
    }
}

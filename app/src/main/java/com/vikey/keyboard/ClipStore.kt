package com.vikey.keyboard

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.security.MessageDigest

/** Bảng ghi tạm: lưu văn bản và hình ảnh đã sao chép. Không tự xoá; chỉ xoá khi người dùng xoá từng mục hoặc "Xoá hết". */
object ClipStore {
    class Item(
        val id: Long, val type: String, val text: String, val file: String,
        val thumb: String, val mime: String, val hash: String, var pinned: Boolean
    )

    private val items = ArrayList<Item>()
    private var loaded = false

    /** Id của mục vừa thêm gần nhất (0 nếu lần thêm cuối không lưu được). Dùng cho nút dán nhanh. */
    @Volatile var lastId = 0L

    fun dir(ctx: Context): File = File(ctx.filesDir, "clips").also { it.mkdirs() }
    private fun index(ctx: Context) = File(dir(ctx), "index.json")

    private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val a = JSONArray(index(ctx).readText())
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                items.add(Item(
                    o.getLong("id"), o.getString("type"), o.optString("text"), o.optString("file"),
                    o.optString("thumb"), o.optString("mime"), o.optString("hash"), o.optBoolean("pinned")
                ))
            }
        } catch (e: Exception) { }
    }

    private fun save(ctx: Context) {
        val a = JSONArray()
        for (it in items) a.put(JSONObject()
            .put("id", it.id).put("type", it.type).put("text", it.text).put("file", it.file)
            .put("thumb", it.thumb).put("mime", it.mime).put("hash", it.hash).put("pinned", it.pinned))
        try { index(ctx).writeText(a.toString()) } catch (e: Exception) { }
    }

    /** Thay toàn bộ bảng ghi tạm bằng dữ liệu từ file sao lưu. */
    @Synchronized fun restore(ctx: Context, indexBytes: ByteArray, files: Map<String, ByteArray>) {
        val safe = Regex("[0-9]+(_t)?\\.(png|jpg|gif|webp)")
        val src = JSONArray(String(indexBytes))
        val kept = JSONArray()
        for (i in 0 until src.length()) {
            val o = src.getJSONObject(i)
            // tên file lạ trong danh mục bị bỏ qua
            if (listOf(o.optString("file"), o.optString("thumb")).any { it.isNotEmpty() && !safe.matches(it) }) continue
            kept.put(o)
        }
        dir(ctx).listFiles()?.forEach { it.delete() }
        for ((n, b) in files) if (n.startsWith("clips/") && safe.matches(n.removePrefix("clips/")))
            File(dir(ctx), n.removePrefix("clips/")).writeBytes(b)
        index(ctx).writeText(kept.toString())
        items.clear(); loaded = false
    }

    private fun sha1(b: ByteArray) = MessageDigest.getInstance("SHA-1").digest(b).joinToString("") { "%02x".format(it) }

    private fun drop(ctx: Context, it: Item) {
        items.remove(it)
        if (it.file.isNotEmpty()) File(dir(ctx), it.file).delete()
        if (it.thumb.isNotEmpty()) File(dir(ctx), it.thumb).delete()
    }

    @Synchronized fun list(ctx: Context): List<Item> {
        load(ctx)
        return items.sortedWith(compareByDescending<Item> { it.pinned }.thenByDescending { it.id })
    }

    @Synchronized fun find(ctx: Context, id: Long): Item? { load(ctx); return items.firstOrNull { it.id == id } }

    @Synchronized fun addText(ctx: Context, t: String) {
        load(ctx)
        val h = sha1(t.toByteArray())
        val ex = items.firstOrNull { it.type == "t" && it.hash == h }
        val pin = ex?.pinned ?: false
        if (ex != null) drop(ctx, ex)
        var id = System.currentTimeMillis()
        while (items.any { it.id == id }) id++
        items.add(Item(id, "t", t.take(5000), "", "", "", h, pin))
        lastId = id
        save(ctx)
    }

    /**
     * Trả về false nếu ảnh chưa ghi xong / không đọc được (để thử lại sau).
     * Đọc ảnh đúng 1 lần vào bộ nhớ, giải mã thumbnail trực tiếp từ bộ nhớ (không đọc lại file),
     * rồi gọi [onReady] NGAY khi mục đã sẵn sàng để hiện nút dán nhanh; phần ghi danh mục (index.json) làm sau cùng.
     */
    @Synchronized fun addImage(ctx: Context, ins: InputStream, mime: String, onReady: ((Long) -> Unit)? = null): Boolean {
        load(ctx)
        lastId = 0L
        val ext = when { mime.contains("png") -> "png"; mime.contains("gif") -> "gif"; mime.contains("webp") -> "webp"; else -> "jpg" }
        val bos = java.io.ByteArrayOutputStream(768 * 1024)
        val buf = ByteArray(64 * 1024)
        var total = 0
        while (true) {
            val n = ins.read(buf)
            if (n < 0) break
            total += n
            if (total > 15 * 1024 * 1024) return true // quá lớn: bỏ qua
            bos.write(buf, 0, n)
        }
        if (total == 0) return false
        val data = bos.toByteArray()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        val h = sha1(data)
        val ex = items.firstOrNull { it.type == "i" && it.hash == h }
        // cùng một ảnh vừa được lưu (ví dụ vừa tự lưu ảnh chụp, rồi hệ thống báo sao chép): giữ nguyên mục cũ,
        // tránh làm nút dán nhanh chớp tắt
        if (ex != null && System.currentTimeMillis() - ex.id < 10_000) { lastId = ex.id; onReady?.invoke(ex.id); return true }
        // thumbnail: giải mã thu nhỏ trực tiếp từ bộ nhớ. Không giải mã được = ảnh còn ghi dở -> thử lại sau
        var sample = 1
        while (bounds.outWidth / sample > 480 || bounds.outHeight / sample > 480) sample *= 2
        val bm = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return false
        val pin = ex?.pinned ?: false
        if (ex != null) drop(ctx, ex)
        var id = System.currentTimeMillis()
        while (items.any { it.id == id }) id++
        val f = File(dir(ctx), "$id.$ext")
        f.writeBytes(data)
        var thumb = "${id}_t.jpg"
        try {
            File(dir(ctx), thumb).outputStream().use { bm.compress(Bitmap.CompressFormat.JPEG, 80, it) }
        } catch (e: Exception) { thumb = "" }
        bm.recycle()
        items.add(Item(id, "i", "", f.name, thumb, mime, h, pin))
        lastId = id
        onReady?.invoke(id) // hiện nút dán nhanh ngay, chưa chờ ghi danh mục
        save(ctx)
        return true
    }

    @Synchronized fun remove(ctx: Context, id: Long) {
        load(ctx); items.firstOrNull { it.id == id }?.let { drop(ctx, it) }; save(ctx)
    }

    @Synchronized fun togglePin(ctx: Context, id: Long) {
        load(ctx); items.firstOrNull { it.id == id }?.let { it.pinned = !it.pinned }; save(ctx)
    }

    /** Xoá các mục (trừ mục đã ghim) được thêm từ [maxAgeMs] trở lên. Trả về true nếu có mục bị xoá. */
    @Synchronized fun purgeExpired(ctx: Context, maxAgeMs: Long): Boolean {
        load(ctx)
        val now = System.currentTimeMillis()
        val old = items.filter { !it.pinned && now - it.id >= maxAgeMs }
        if (old.isEmpty()) return false
        for (it in old) drop(ctx, it)
        save(ctx)
        return true
    }

    /** Xoá hết, trừ các mục đã ghim. */
    @Synchronized fun clear(ctx: Context) {
        load(ctx)
        for (it in items.filter { !it.pinned }) drop(ctx, it)
        save(ctx)
    }
}

/** Cho phép ứng dụng khác đọc ảnh trong bảng ghi tạm khi dán (quyền tạm thời do hệ thống cấp). */
class ClipProvider : ContentProvider() {
    override fun onCreate() = true

    private fun file(uri: Uri): File? {
        val n = uri.lastPathSegment ?: return null
        if (n.contains("/") || n.contains("..")) return null
        val f = File(ClipStore.dir(context ?: return null), n)
        return if (f.exists()) f else null
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        val f = file(uri) ?: return null
        val c = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
        c.addRow(arrayOf<Any>(f.name, f.length()))
        return c
    }

    override fun getType(uri: Uri): String? {
        val n = uri.lastPathSegment ?: return null
        return when {
            n.endsWith(".png") -> "image/png"
            n.endsWith(".gif") -> "image/gif"
            n.endsWith(".webp") -> "image/webp"
            else -> "image/jpeg"
        }
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val f = file(uri) ?: throw FileNotFoundException()
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        const val AUTH = "com.vikey.keyboard.clips"
        fun uriFor(name: String): Uri = Uri.parse("content://$AUTH/$name")
    }
}

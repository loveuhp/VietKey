package com.vikey.keyboard

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Sao lưu / khôi phục dữ liệu bàn phím ra một file zip (không mã hoá). */
object Backup {
    // cấu hình nguồn cập nhật không đưa vào file và không nhận từ file (tránh lộ khoá, tránh bị đổi nguồn cài đặt)
    private val skipPrefs = setOf("updRepo", "updToken", "autoUpd", "restored", "learnClear", "gmApiKey")
    private val learned = listOf("learned_vi.txt", "learned_en.txt", "personal.txt", "cased.txt", Abbrev.FILE)
    private val clipName = Regex("[0-9]+(_t)?\\.(png|jpg|gif|webp)")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("vikey", Context.MODE_PRIVATE)

    fun write(ctx: Context, uri: Uri, withClips: Boolean) {
        val out = ctx.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException("Không mở được file")
        ZipOutputStream(out.buffered()).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry()
            }
            put("manifest.json", JSONObject().put("app", "vikey").put("format", 1).toString().toByteArray())
            val arr = JSONArray()
            for ((k, v) in prefs(ctx).all) {
                if (k in skipPrefs || v == null) continue
                val type = when (v) { is Boolean -> "b"; is Int -> "i"; is Long -> "l"; is Float -> "f"; is String -> "s"; else -> continue }
                arr.put(JSONObject().put("k", k).put("t", type).put("v", v))
            }
            put("prefs.json", arr.toString().toByteArray())
            for (n in learned) File(ctx.noBackupFilesDir, n).takeIf { it.exists() }?.let { put(n, it.readBytes()) }
            if (withClips) ClipStore.dir(ctx).listFiles()?.forEach {
                if (it.name == "index.json" || clipName.matches(it.name)) put("clips/${it.name}", it.readBytes())
            }
        }
    }

    /** Đọc hết file và kiểm tra trước, chỉ ghi đè khi file hợp lệ. */
    fun read(ctx: Context, uri: Uri) {
        val files = HashMap<String, ByteArray>()
        var total = 0L
        val ins = ctx.contentResolver.openInputStream(uri) ?: throw java.io.IOException("Không mở được file")
        ZipInputStream(ins.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                val n = e.name
                val known = n == "manifest.json" || n == "prefs.json" || n in learned || n == "clips/index.json" ||
                    (n.startsWith("clips/") && clipName.matches(n.removePrefix("clips/")))
                if (!known) continue
                val buf = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(16 * 1024)
                while (true) {
                    val len = zip.read(chunk)
                    if (len < 0) break
                    buf.write(chunk, 0, len); total += len
                    if (total > 200L * 1024 * 1024) throw java.io.IOException("File quá lớn")
                }
                files[n] = buf.toByteArray()
            }
        }
        val manifest = files["manifest.json"]?.let { JSONObject(String(it)) }
        if (manifest?.optString("app") != "vikey") throw java.io.IOException("Đây không phải file sao lưu VietKey")
        val arr = JSONArray(String(files["prefs.json"] ?: throw java.io.IOException("File thiếu cài đặt")))

        val ed = prefs(ctx).edit()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val k = o.getString("k")
            if (k in skipPrefs) continue
            when (o.getString("t")) {
                "b" -> ed.putBoolean(k, o.getBoolean("v"))
                "i" -> ed.putInt(k, o.getInt("v"))
                "l" -> ed.putLong(k, o.getLong("v"))
                "f" -> ed.putFloat(k, o.getDouble("v").toFloat())
                "s" -> ed.putString(k, o.getString("v"))
            }
        }
        for (n in learned) files[n]?.let { File(ctx.noBackupFilesDir, n).writeBytes(it) }
        files["clips/index.json"]?.let { ClipStore.restore(ctx, it, files) }
        ed.putBoolean("restored", true).commit()
    }
}

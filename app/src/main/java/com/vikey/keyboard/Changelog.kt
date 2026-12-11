package com.vikey.keyboard

import android.content.Context

/**
 * Lịch sử thay đổi nằm ngay trong APK (assets/changelog.txt, do tools/release.py sinh từ các mục
 * "## Mới trong X.YY" của README.md). Nhờ vậy changelog của bản đang cài luôn hiện được trong mục Cập nhật,
 * kể cả khi offline hoặc sau khi vừa cập nhật xong; không phụ thuộc vào ghi chú trên GitHub.
 */
object Changelog {
    class Section(val version: String, val body: String)

    private const val HEADER = "## Mới trong "

    fun load(ctx: Context): List<Section> {
        val raw = try {
            ctx.assets.open("changelog.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) { return emptyList() }
        val out = ArrayList<Section>()
        var ver: String? = null
        val buf = StringBuilder()
        fun flush() {
            val v = ver ?: return
            val body = Updater.tidyNotes(buf.toString())
            if (body.isNotEmpty()) out.add(Section(v, body))
        }
        for (line in raw.replace("\r", "").lines()) {
            if (line.startsWith(HEADER)) {
                flush(); buf.setLength(0)
                ver = line.removePrefix(HEADER).trim()
            } else if (ver != null) buf.append(line).append('\n')
        }
        flush()
        return out
    }

    /** Toàn bộ lịch sử, bản mới nhất ở trên cùng. */
    fun full(sections: List<Section>): String =
        sections.joinToString("\n\n") { "Phiên bản ${it.version}\n${it.body}" }
}

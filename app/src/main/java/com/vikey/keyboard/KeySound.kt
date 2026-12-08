package com.vikey.keyboard

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

/**
 * Âm gõ phím mô phỏng kiểu iPhone (không phải file gốc của Apple). File WAV nằm trong assets/sounds.
 * 3 kiểu âm, mỗi kiểu có 3 loại như iOS: phím thường, xoá, phím chức năng.
 * Âm lượng chỉnh riêng 0..100%, nhân thêm với âm lượng "âm thanh hệ thống" của máy.
 */
object KeySound {
    const val NORMAL = 0
    const val DELETE = 1
    const val MODIFIER = 2

    val styleNames = listOf("Mềm", "Giòn", "Trầm")
    private val styleFiles = listOf("soft", "crisp", "deep")
    private val kindFiles = listOf("key", "del", "mod")

    /** Kiểu âm đang chọn (0..2). */
    var style = 0

    private var pool: SoundPool? = null
    private val ids = IntArray(9)
    private val ready = BooleanArray(9)

    @Synchronized
    private fun init(ctx: Context) {
        if (pool != null) return
        val sp = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            ).build()
        sp.setOnLoadCompleteListener { _, sid, status ->
            if (status == 0) for (i in ids.indices) if (ids[i] == sid) ready[i] = true
        }
        pool = sp
        try {
            for (st in 0..2) for (k in 0..2) {
                ctx.assets.openFd("sounds/${styleFiles[st]}_${kindFiles[k]}.wav").use { ids[st * 3 + k] = sp.load(it, 1) }
            }
        } catch (e: Exception) { }
    }

    /** Gọi khi bàn phím hiện lên để nạp sẵn âm (tránh trễ ở lần chạm đầu tiên). */
    fun warm(ctx: Context) = init(ctx.applicationContext)

    /** volume: 0..100 (%). */
    fun play(ctx: Context, kind: Int, volume: Int) {
        if (volume <= 0) return
        init(ctx.applicationContext)
        val i = style.coerceIn(0, 2) * 3 + kind.coerceIn(0, 2)
        if (!ready[i]) return
        // đường cong bình phương cho cảm giác âm lượng đều hơn khi kéo thanh trượt
        val v = (volume / 100f).let { it * it }.coerceIn(0f, 1f)
        pool?.play(ids[i], v, v, 1, 0, 1f)
    }

    fun release() {
        synchronized(this) {
            pool?.release(); pool = null
            ready.fill(false)
        }
    }
}

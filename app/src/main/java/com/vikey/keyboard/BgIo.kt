package com.vikey.keyboard

import java.util.concurrent.Executors

/**
 * Một luồng nền duy nhất cho việc ghi file nhỏ (từ đã học, kho cá nhân): ghi file trên luồng giao diện là nguyên nhân
 * khựng nhẹ mỗi khi bộ gõ lưu từ mới. Chỉ một luồng nên các lần ghi nối tiếp nhau đúng thứ tự, không ghi chồng.
 */
object BgIo {
    private val ex = Executors.newSingleThreadExecutor { r ->
        Thread(r, "vikey-io").also { it.priority = Thread.MIN_PRIORITY; it.isDaemon = true }
    }

    /** [sync] = true: ghi ngay trên luồng gọi (dùng lúc dịch vụ sắp tắt để không mất dữ liệu). */
    fun run(sync: Boolean = false, job: () -> Unit) {
        if (sync) { try { job() } catch (e: Exception) { } ; return }
        try { ex.execute { try { job() } catch (e: Exception) { } } } catch (e: Exception) { try { job() } catch (e2: Exception) { } }
    }
}

package com.vikey.keyboard

/**
 * Thứ tự các nút chức năng trên thanh công cụ (trừ bánh răng cài đặt, luôn nằm cố định ở góc phải).
 * Lưu trong SharedPreferences "vikey" khoá [PREF] dạng "clip,mic,trans,..." nên tự được sao lưu / khôi phục.
 * Nút mới thêm ở bản sau (chưa có trong chuỗi đã lưu) tự nối vào cuối, nút không còn tồn tại thì bị bỏ.
 */
object ToolOrder {
    const val PREF = "toolOrder"

    const val CLIP = "clip"
    const val MIC = "mic"
    const val TRANS = "trans"
    const val GEMINI = "gemini"
    const val LOAN = "loan"
    const val QR = "qr"

    val DEFAULT: List<String> = listOf(CLIP, MIC, TRANS, GEMINI, LOAN, QR)

    fun nameOf(id: String): String = when (id) {
        CLIP -> "Bảng ghi tạm"
        MIC -> "Micro (ghi âm giọng nói)"
        TRANS -> "Dịch"
        GEMINI -> "Tìm kiếm Google"
        LOAN -> "Tính trả góp / máy tính"
        QR -> "Quét mã QR"
        else -> id
    }

    /** Biểu tượng 3D (Icons3D) của nút, dùng để vẽ trong màn sắp xếp. */
    fun iconOf(id: String): Int = when (id) {
        CLIP -> Icons3D.CLIP
        MIC -> Icons3D.MIC
        TRANS -> Icons3D.TRANS
        GEMINI -> Icons3D.GOOGLE
        LOAN -> Icons3D.LOAN
        QR -> Icons3D.QR
        else -> Icons3D.CLIP
    }

    /** Đọc chuỗi đã lưu; luôn trả về đủ mọi nút, mỗi nút đúng một lần. */
    fun parse(s: String?): List<String> {
        val out = ArrayList<String>()
        if (!s.isNullOrBlank()) {
            for (p in s.split(',')) {
                val id = p.trim()
                if (id in DEFAULT && id !in out) out.add(id)
            }
        }
        for (id in DEFAULT) if (id !in out) out.add(id)
        return out
    }

    fun encode(list: List<String>): String = list.joinToString(",")
}

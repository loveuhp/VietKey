package com.vikey.keyboard

import kotlin.math.roundToLong

/**
 * Đọc mã QR chuyển khoản VietQR (chuẩn NAPAS / EMVCo) ngay trên máy: nhận ra ngân hàng qua mã BIN,
 * lấy số tài khoản (hoặc số thẻ), tên người nhận, số tiền, nội dung và kiểm tra mã CRC.
 */
object VietQr {
    class Info(
        val bank: String,
        val bin: String,
        val account: String,
        val toCard: Boolean,
        val name: String,
        val amount: Long,
        val content: String,
        val crcOk: Boolean
    ) {
        /** Các dòng hiển thị: (nhãn, giá trị). */
        fun lines(): List<Pair<String, String>> = buildList {
            add("Ngân hàng" to bank)
            add((if (toCard) "Số thẻ" else "Số tài khoản") to account)
            if (name.isNotEmpty()) add("Người nhận" to name)
            if (amount > 0) add("Số tiền" to Loan.fmt(amount))
            if (content.isNotEmpty()) add("Nội dung" to content)
        }

        fun full(): String = lines().joinToString("\n") { "${it.first}: ${it.second}" }

        /** Một dòng: Ngân hàng - số tài khoản - tên. */
        fun short(): String = listOf(bank, account, name).filter { it.isNotEmpty() }.joinToString(" - ")
    }

    /** Trả về null nếu không phải mã VietQR chuyển khoản. Đọc "mềm": QR tĩnh (không có số tiền) hay có dấu tiếng Việt vẫn đọc được. */
    fun parse(raw: String): Info? {
        val s0 = raw.replace("\u0000", "").trim()
        val st = s0.indexOf("000201")
        if (st < 0) return null
        val s = s0.substring(st)
        if (s.length < 30) return null
        val top = tlv(s) ?: return null

        // Thông tin người thụ hưởng nằm ở thẻ 26..51. Ưu tiên thẻ mang GUID A000000727 của NAPAS,
        // sau đó chấp nhận thẻ khác có cùng cấu trúc (mã BIN 6 số + số tài khoản/thẻ).
        var bin = ""; var account = ""; var toCard = false
        search@ for (pass in 0..1) {
            for (id in 26..51) {
                val v = top["%02d".format(id)] ?: continue
                val t = tlv(v) ?: continue
                if (pass == 0 && !t["00"].equals("A000000727", true)) continue
                val ben = t["01"]?.let { tlv(it) } ?: continue
                val b = ben["00"]?.trim() ?: continue
                val a = ben["01"]?.replace(" ", "")?.trim() ?: continue
                if (b.length != 6 || !b.all { it.isDigit() } || a.isEmpty()) continue
                bin = b; account = a
                toCard = t["02"].equals("QRIBFTTC", true)
                break@search
            }
        }
        if (bin.isEmpty() || account.isEmpty()) return null

        val amount = top["54"]?.trim()?.replace(",", "")?.toDoubleOrNull()?.let { if (it > 0 && it < 1e13) it.roundToLong() else 0L } ?: 0L
        val content = top["62"]?.let { tlv(it) }?.get("08")?.trim() ?: ""
        return Info(
            bank = banks[bin] ?: "Ngân hàng (BIN $bin)",
            bin = bin,
            account = account,
            toCard = toCard,
            name = top["59"]?.trim() ?: "",
            amount = amount,
            content = content,
            crcOk = crcOk(s)
        )
    }

    /** CRC-16/CCITT-FALSE tính trên toàn bộ chuỗi trừ 4 ký tự cuối (đã gồm "6304"). */
    private fun crcOk(s: String): Boolean {
        if (s.length < 8 || !s.regionMatches(s.length - 8, "6304", 0, 4)) return false
        val want = s.substring(s.length - 4).toIntOrNull(16) ?: return false
        return crc16(s.substring(0, s.length - 4).toByteArray(Charsets.UTF_8)) == want
    }

    private fun crc16(b: ByteArray): Int {
        var crc = 0xFFFF
        for (x in b) {
            crc = crc xor ((x.toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) (crc shl 1) xor 0x1021 else crc shl 1
                crc = crc and 0xFFFF
            }
        }
        return crc
    }

    /**
     * Đọc chuỗi TLV: 2 ký tự mã, 2 ký tự độ dài, rồi giá trị. Một số nơi tạo QR tính độ dài theo ký tự,
     * số khác theo byte (khác nhau khi có dấu tiếng Việt) nên thử cả hai; nếu phần đuôi hỏng thì vẫn giữ
     * các thẻ đã đọc được (thẻ ngân hàng nằm ở đầu mã).
     */
    private fun tlv(str: String): Map<String, String>? {
        val a = tlvChars(str)
        if (a.second) return a.first.ifEmpty { null }
        val b = tlvBytes(str.toByteArray(Charsets.UTF_8))
        if (b.second) return b.first.ifEmpty { null }
        val best = if (b.first.size > a.first.size) b.first else a.first
        return best.ifEmpty { null }
    }

    private fun tlvChars(s: String): Pair<Map<String, String>, Boolean> {
        val m = LinkedHashMap<String, String>()
        var i = 0
        while (i < s.length) {
            if (i + 4 > s.length) return m to false
            val id = s.substring(i, i + 2)
            val len = s.substring(i + 2, i + 4).toIntOrNull() ?: return m to false
            if (len < 0 || i + 4 + len > s.length) return m to false
            m[id] = s.substring(i + 4, i + 4 + len)
            i += 4 + len
        }
        return m to true
    }

    private fun tlvBytes(b: ByteArray): Pair<Map<String, String>, Boolean> {
        val m = LinkedHashMap<String, String>()
        var i = 0
        while (i < b.size) {
            if (i + 4 > b.size) return m to false
            val id = String(b, i, 2, Charsets.UTF_8)
            val len = String(b, i + 2, 2, Charsets.UTF_8).toIntOrNull() ?: return m to false
            if (len < 0 || i + 4 + len > b.size) return m to false
            m[id] = String(b, i + 4, len, Charsets.UTF_8)
            i += 4 + len
        }
        return m to true
    }

    /** Mã BIN (NAPAS) -> tên ngân hàng. BIN lạ vẫn đọc được, chỉ hiện "Ngân hàng (BIN xxxxxx)". */
    private val banks: Map<String, String> = mapOf(
        "970436" to "Vietcombank", "970415" to "VietinBank", "970418" to "BIDV", "970405" to "Agribank",
        "970407" to "Techcombank", "970422" to "MB Bank", "970416" to "ACB", "970432" to "VPBank",
        "970423" to "TPBank", "970403" to "Sacombank", "970437" to "HDBank", "970441" to "VIB",
        "970443" to "SHB", "970448" to "OCB", "970426" to "MSB", "970431" to "Eximbank",
        "970429" to "SCB", "970440" to "SeABank", "970454" to "BVBank (Bản Việt)", "970449" to "LPBank (LienVietPostBank)",
        "970452" to "KienlongBank", "970419" to "NCB", "970425" to "ABBank", "970427" to "VietABank",
        "970412" to "PVcomBank", "970414" to "MBV (Oceanbank)", "970438" to "BaoViet Bank", "970439" to "Public Bank Việt Nam",
        "970442" to "Hong Leong Bank", "970446" to "Co-opBank", "970430" to "PGBank", "970433" to "VietBank",
        "970434" to "Indovina Bank", "970444" to "CBBank", "970408" to "GPBank", "970409" to "BacABank",
        "970424" to "Shinhan Bank", "970421" to "VRB", "970428" to "Nam A Bank", "970400" to "SaigonBank",
        "970406" to "DongA Bank", "970410" to "Standard Chartered", "970457" to "Woori Bank", "970458" to "UOB",
        "970455" to "IBK Hà Nội", "970456" to "IBK TP.HCM", "970462" to "Kookmin Hà Nội", "970463" to "Kookmin TP.HCM",
        "970466" to "KEB Hana Hà Nội", "970467" to "KEB Hana TP.HCM", "801011" to "Nonghyup Hà Nội", "422589" to "CIMB Việt Nam",
        "963388" to "Timo", "546034" to "CAKE by VPBank", "546035" to "Ubank by VPBank",
        "971005" to "Viettel Money", "971011" to "VNPT Money",
        "458761" to "HSBC Việt Nam", "796500" to "DBS Bank"
    )
}

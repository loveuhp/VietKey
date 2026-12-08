package com.vikey.keyboard

import kotlin.math.pow
import kotlin.math.roundToLong

/** Tính trả góp. Tiền tính bằng đồng. */
object Loan {
    class Result(val loan: Long, val first: Long, val last: Long, val interest: Long)

    /** [reducing] = true: gốc đều, lãi trên dư nợ giảm dần. false: mỗi tháng trả một số bằng nhau (niên kim). */
    fun calc(price: Long, down: Long, yearRate: Double, months: Int, reducing: Boolean): Result? {
        val loan = price - down
        if (price <= 0 || down < 0 || loan <= 0 || months !in 1..360 || yearRate < 0 || yearRate > 100) return null
        val r = yearRate / 100.0 / 12.0
        return if (reducing) {
            val principal = loan.toDouble() / months
            Result(loan, (principal + loan * r).roundToLong(), (principal + principal * r).roundToLong(),
                (loan * r * (months + 1) / 2).roundToLong())
        } else {
            val pay = if (r == 0.0) loan.toDouble() / months else loan * r / (1 - (1 + r).pow(-months))
            Result(loan, pay.roundToLong(), pay.roundToLong(), (pay * months - loan).roundToLong().coerceAtLeast(0))
        }
    }

    /** Số nhỏ hơn 100.000 được hiểu là "triệu" (850 -> 850 triệu). */
    fun money(s: String): Long {
        val v = s.replace(',', '.').toDoubleOrNull() ?: return 0
        if (v <= 0 || v > 1e13) return 0
        return if (v < 100_000) (v * 1_000_000).roundToLong() else v.roundToLong()
    }

    /** Trả trước: từ 100 trở xuống là phần trăm giá xe, còn lại là số tiền. */
    fun down(s: String, price: Long): Long {
        val v = s.replace(',', '.').toDoubleOrNull() ?: return 0
        return if (v <= 100) (price * v / 100).roundToLong() else money(s)
    }

    fun fmt(v: Long): String = v.toString().reversed().chunked(3).joinToString(".").reversed() + " đ"

    fun message(price: Long, down: Long, rate: String, months: Int, reducing: Boolean, r: Result): String {
        val pct = (down * 1000.0 / price).roundToLong() / 10.0
        val pctText = if (pct == pct.toLong().toDouble()) pct.toLong().toString() else pct.toString().replace('.', ',')
        val pay = if (reducing)
            "- Tháng đầu: ${fmt(r.first)} (gốc + lãi), giảm dần đến ${fmt(r.last)} ở tháng cuối"
        else "- Mỗi tháng trả: ${fmt(r.first)}"
        return "BẢNG TẠM TÍNH TRẢ GÓP\n" +
            "- Giá xe: ${fmt(price)}\n" +
            "- Trả trước: ${fmt(down)} ($pctText%)\n" +
            "- Số tiền vay: ${fmt(r.loan)}\n" +
            "- Lãi suất: ${rate.replace('.', ',')}%/năm, thời hạn $months tháng\n" +
            pay + "\n" +
            "- Tổng lãi: ${fmt(r.interest)}\n" +
            "(Số liệu tham khảo; lãi suất và điều kiện vay theo ngân hàng tại thời điểm ký.)"
    }
}

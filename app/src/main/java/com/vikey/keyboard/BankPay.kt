package com.vikey.keyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Mở thẳng app ngân hàng của người dùng với thông tin chuyển khoản điền sẵn,
 * qua dịch vụ deeplink công khai của VietQR (dl.vietqr.io). Cần mạng khi bấm.
 */
object BankPay {
    class App(val id: String, val name: String)

    /** Mã BIN -> mã ngân hàng (chữ thường) dùng trong tham số ba của deeplink. */
    private val codes = mapOf(
        "970436" to "vcb", "970415" to "icb", "970418" to "bidv", "970405" to "vba",
        "970407" to "tcb", "970422" to "mb", "970416" to "acb", "970432" to "vpb",
        "970423" to "tpb", "970403" to "stb", "970437" to "hdb", "970441" to "vib",
        "970443" to "shb", "970448" to "ocb", "970426" to "msb", "970431" to "eib",
        "970429" to "scb", "970440" to "seab", "970454" to "vccb", "970449" to "lpb",
        "970452" to "klb", "970419" to "ncb", "970425" to "abb", "970427" to "vab",
        "970412" to "pvcb", "970438" to "bvb", "970433" to "vietbank", "970430" to "pgb",
        "970409" to "bab", "970400" to "sgicb", "970406" to "dob", "970428" to "nab",
        "970439" to "pbvn", "970442" to "hlbvn", "970446" to "coopbank", "970434" to "ivb",
        "970444" to "cbb", "970408" to "gpb", "970424" to "shbvn", "970421" to "vrb",
        "970410" to "scvn", "970457" to "wvn", "970458" to "uob", "970455" to "ibkhn",
        "970456" to "ibkhcm", "970462" to "kbhn", "970463" to "kbhcm", "801011" to "nhb",
        "422589" to "cimb", "963388" to "timo", "546034" to "cake", "546035" to "ubank",
        "971005" to "vtlmoney", "971011" to "vnptmoney", "796500" to "dbs", "458761" to "hsbc",
        "970414" to "oceanbank"
    )

    fun codeFor(bin: String): String? = codes[bin]

    /**
     * Gọi trên luồng nền. Mã BIN chưa có trong bảng sẵn thì tra danh sách ngân hàng của VietQR
     * (api.vietqr.io/v2/banks), lưu lại để lần sau dùng không cần mạng.
     */
    fun resolveCode(ctx: Context, bin: String): String? {
        codes[bin]?.let { return it }
        val p = ctx.getSharedPreferences("vikey", Context.MODE_PRIVATE)
        fun lookup(json: String): String? = try {
            val o = JSONObject(json)
            if (o.has(bin)) o.getString(bin).lowercase().ifEmpty { null } else null
        } catch (e: Exception) { null }
        lookup(p.getString("bankCodes", "{}") ?: "{}")?.let { return it }
        return try {
            val c = URL("https://api.vietqr.io/v2/banks").openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000
            try {
                val arr = JSONObject(c.inputStream.bufferedReader().use { it.readText() }).optJSONArray("data") ?: return null
                val map = JSONObject()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val b = o.optString("bin"); val code = o.optString("code")
                    if (b.isNotEmpty() && code.isNotEmpty()) map.put(b, code)
                }
                if (map.length() > 0) p.edit().putString("bankCodes", map.toString()).apply()
                lookup(map.toString())
            } finally { c.disconnect() }
        } catch (e: Exception) { null }
    }

    /** Tên app ngân hàng đang chọn: tên đã lưu lúc chọn, hoặc tra trong danh sách đã tải lần trước. */
    fun appName(ctx: Context, id: String): String {
        val p = ctx.getSharedPreferences("vikey", Context.MODE_PRIVATE)
        if (p.getString("payApp", null) == id) p.getString("payAppName", null)?.let { if (it.isNotEmpty()) return it }
        return try {
            val arr = JSONArray(p.getString("payApps", "[]"))
            var name: String? = null
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("id") == id) { name = o.optString("name"); break }
            }
            if (name.isNullOrEmpty()) id else name
        } catch (e: Exception) { id }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    /** Nội dung/đường dẫn mặc định khi QR không có: tài liệu VietQR ghi am, tn, url là tham số cần có để app tự điền. */
    const val DEFAULT_CONTENT = "Chuyen khoan"
    const val DEFAULT_AMOUNT = 2000L
    private const val RETURN_URL = "https://www.vietqr.io/deeplink"

    /**
     * Link mở app ngân hàng có điền sẵn. Luôn gửi đủ ba, am, tn, url (theo tài liệu VietQR);
     * QR không có số tiền/nội dung thì dùng giá trị người dùng nhập hoặc mặc định. Giữ nguyên ký tự @ trong ba.
     */
    fun url(appId: String, info: VietQr.Info, code: String, amount: Long = info.amount, content: String = info.content): String {
        val am = if (amount > 0) amount else DEFAULT_AMOUNT
        val tn = content.ifEmpty { DEFAULT_CONTENT }
        // đúng thứ tự và cách mã hoá như ví dụ BIDV/MB/VietinBank trong tài liệu VietQR: app, ba, am, tn, bn, url (dấu cách = %20)
        val sb = StringBuilder("https://dl.vietqr.io/pay?app=").append(enc(appId))
        sb.append("&ba=").append(enc(info.account)).append('@').append(code)
        sb.append("&am=").append(am)
        sb.append("&tn=").append(enc(tn).replace("+", "%20"))
        if (info.name.isNotEmpty()) sb.append("&bn=").append(enc(info.name).replace("+", "%20"))
        sb.append("&url=").append(RETURN_URL)
        return sb.toString()
    }

    /** Gọi trên luồng nền. Lấy danh sách app tự điền được; mất mạng thì dùng bản đã lưu lần trước. */
    fun apps(ctx: Context): List<App> {
        val p = ctx.getSharedPreferences("vikey", Context.MODE_PRIVATE)
        val fresh = try { fetch() } catch (e: Exception) { emptyList() }
        if (fresh.isNotEmpty()) {
            val arr = JSONArray()
            for (a in fresh) arr.put(JSONObject().put("id", a.id).put("name", a.name))
            p.edit().putString("payApps", arr.toString()).apply()
            return fresh
        }
        return try {
            val arr = JSONArray(p.getString("payApps", "[]"))
            (0 until arr.length()).map { App(arr.getJSONObject(it).getString("id"), arr.getJSONObject(it).getString("name")) }
        } catch (e: Exception) { emptyList() }
    }

    private fun fetch(): List<App> {
        val c = URL("https://api.vietqr.io/v2/android-app-deeplinks").openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 8000
        try {
            val body = c.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(body).optJSONArray("apps") ?: return emptyList()
            val all = ArrayList<App>()
            val auto = ArrayList<App>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("appId")
                if (id.isEmpty()) continue
                val app = App(id, o.optString("appName").ifEmpty { id })
                all.add(app)
                val af = o.opt("autofill")?.toString()
                if (af == "1" || af == "true") auto.add(app)
            }
            // chỉ liệt kê app tự điền được; nếu API không có trường này thì liệt kê tất cả
            return if (auto.isNotEmpty()) auto else all
        } finally { c.disconnect() }
    }
}

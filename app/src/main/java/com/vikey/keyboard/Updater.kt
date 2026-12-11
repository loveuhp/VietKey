package com.vikey.keyboard

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import android.widget.Toast
import java.io.File
import java.security.MessageDigest
import java.net.HttpURLConnection
import java.net.URL

/** Cập nhật OTA: đọc bản phát hành mới nhất trên GitHub Releases, tải APK và cài đè (cùng chữ ký nên không cần gỡ app). */
object Updater {
    class Info(val build: Int, val name: String, val assetId: Long, val size: Long, val notes: String = "")

    /** Lý do cài đè không được; [signature] = do khác chữ ký (chỉ cách gỡ rồi cài lại). */
    class Problem(val msg: String, val signature: Boolean)

    private fun hex(b: ByteArray): String = b.joinToString("") { "%02X".format(it) }

    @Suppress("DEPRECATION")
    private fun certs(pi: PackageInfo?): Set<String> {
        if (pi == null) return emptySet()
        val arr: Array<Signature>? = if (Build.VERSION.SDK_INT >= 28) {
            val si = pi.signingInfo
            when {
                si == null -> null
                si.hasMultipleSigners() -> si.apkContentsSigners
                else -> si.signingCertificateHistory
            }
        } else pi.signatures
        if (arr == null) return emptySet()
        val out = LinkedHashSet<String>()
        for (sg in arr) out.add(hex(MessageDigest.getInstance("SHA-256").digest(sg.toByteArray())))
        return out
    }

    @Suppress("DEPRECATION")
    private fun sigFlag(): Int =
        if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES

    private fun installedInfo(ctx: Context): PackageInfo? =
        try { ctx.packageManager.getPackageInfo(ctx.packageName, sigFlag()) } catch (e: Exception) { null }

    /** 8 ký tự đầu của dấu vân tay chữ ký bản đang cài, để so sánh giữa các bản build. */
    fun certShort(ctx: Context): String = certs(installedInfo(ctx)).lastOrNull()?.take(8) ?: "?"

    /** Kiểm tra APK vừa tải trước khi cài: đúng app, không hạ cấp, cùng chữ ký. null = ổn. */
    @Suppress("DEPRECATION")
    fun precheck(ctx: Context, f: File): Problem? {
        val apk: PackageInfo = (try { ctx.packageManager.getPackageArchiveInfo(f.path, sigFlag()) } catch (e: Exception) { null })
            ?: return Problem("Không đọc được file APK vừa tải (có thể bị hỏng). Hãy thử tải lại.", false)
        if (apk.packageName != ctx.packageName) return Problem("File APK thuộc ứng dụng khác (${apk.packageName}).", false)
        val cur = currentBuild(ctx)
        val code = if (Build.VERSION.SDK_INT >= 28) apk.longVersionCode.toInt() else apk.versionCode
        if (code < cur) return Problem(
            "Bản tải về có mã phiên bản $code, thấp hơn bản đang cài ($cur) nên Android coi là hạ cấp và từ chối cài đè. " +
                "Hãy build với mã cao hơn (ví dụ -PverCode=${cur + 1}) hoặc phát hành bản có số build lớn hơn.", false
        )
        val a = certs(installedInfo(ctx))
        val b = certs(apk)
        if (a.isNotEmpty() && b.isNotEmpty() && a.intersect(b).isEmpty()) return Problem(
            "Bản đang cài (chữ ký ${a.last().take(8)}) và bản mới (chữ ký ${b.last().take(8)}) được ký bằng hai khoá khác nhau " +
                "nên Android không cho cài đè. Cách xử lý: gỡ VietKey một lần rồi cài bản mới. " +
                "Từ đó trở đi mọi bản build dùng đúng một khoá nên cài đè bình thường.", true
        )
        return null
    }

    fun currentBuild(ctx: Context): Int {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        @Suppress("DEPRECATION")
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else pi.versionCode
    }

    private fun open(url: String, token: String, accept: String): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("Accept", accept)
        c.setRequestProperty("User-Agent", "VietKey")
        if (token.isNotBlank()) c.setRequestProperty("Authorization", "Bearer ${token.trim()}")
        return c
    }

    /** Chấp nhận "chủ/kho", "github.com/chủ/kho", "https://github.com/chủ/kho.git"... */
    fun normRepo(r: String): String =
        r.trim().removePrefix("https://").removePrefix("http://").removePrefix("www.")
            .removePrefix("github.com/").removeSuffix("/").removeSuffix(".git").trim('/')

    private fun buildOf(vararg names: String): Int {
        for (n in names) {
            Regex("build[-_ ]?(\\d+)", RegexOption.IGNORE_CASE).find(n)?.let { return it.groupValues[1].toInt() }
        }
        for (n in names) Regex("\\d+").findAll(n).lastOrNull()?.let { return it.value.toInt() }
        return 0
    }

    /** Chạy trong luồng nền. Ném Exception kèm thông báo tiếng Việt nếu lỗi. */
    fun fetchLatest(repoIn: String, token: String, curBuild: Int = Int.MAX_VALUE): Info {
        val repo = normRepo(repoIn)
        if (!Regex("[\\w.-]+/[\\w.-]+").matches(repo)) throw Exception("Tên kho chưa đúng. Nhập dạng: chủ/tên kho (ví dụ loveuhp/VietKey).")
        val c = open("https://api.github.com/repos/$repo/releases?per_page=30", token, "application/vnd.github+json")
        val code = try { c.responseCode } catch (e: java.io.IOException) { throw Exception("Không kết nối được GitHub. Kiểm tra mạng.") }
        if (code == 404) throw Exception("Không tìm thấy kho \"$repo\". Kiểm tra tên kho; nếu kho riêng tư cần nhập token.")
        if (code == 401) throw Exception("GitHub từ chối token (mã 401). Kiểm tra token.")
        if (code == 403 || code == 429) throw Exception("GitHub tạm giới hạn lượt kiểm tra (mã $code). Thử lại sau ít phút hoặc nhập token.")
        if (code != 200) throw Exception("GitHub trả về mã $code")
        val arr = org.json.JSONArray(c.inputStream.bufferedReader().readText())
        var best: Info? = null
        val newer = ArrayList<Pair<Int, String>>()   // (build, ghi chú) của các bản mới hơn bản đang cài
        for (i in 0 until arr.length()) {
            val j = arr.getJSONObject(i)
            if (j.optBoolean("draft")) continue
            val assets = j.optJSONArray("assets") ?: continue
            for (k in 0 until assets.length()) {
                val a = assets.getJSONObject(k)
                val an = a.getString("name")
                if (!an.endsWith(".apk")) continue
                val build = buildOf(j.optString("tag_name"), j.optString("name"), an)
                if (best == null || build > best.build) best = Info(build, an, a.getLong("id"), a.getLong("size"))
                if (build > curBuild) newer.add(build to tidyNotes(j.optString("body", "")))
                break
            }
        }
        val b = best ?: throw Exception("Chưa có bản phát hành nào kèm file APK")
        val sorted = newer.sortedByDescending { it.first }.take(5)
        val notes = sorted.joinToString("\n\n") { (bd, n) ->
            (if (sorted.size > 1) "Build $bd\n" else "") + n.ifEmpty { "Chưa có ghi chú cho bản này." }
        }.take(2500)
        return Info(b.build, b.name, b.assetId, b.size, notes)
    }

    /** Ghi chú phát hành (Markdown) rút gọn thành văn bản thường để hiện trong hộp thoại. */
    fun tidyNotes(md: String): String = md.replace("\r", "").lines().joinToString("\n") { l0 ->
        var l = l0.trimEnd()
        l = l.replace(Regex("^\\s*#{1,6}\\s*"), "")
        l = l.replace(Regex("^\\s*[-*+]\\s+"), "• ")
        l = l.replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1")
        l.replace("**", "").replace("__", "").replace("`", "")
    }.replace(Regex("\n{3,}"), "\n\n").trim()

    fun download(ctx: Context, repo: String, token: String, info: Info, progress: (Int) -> Unit): File {
        var c = open("https://api.github.com/repos/${normRepo(repo)}/releases/assets/${info.assetId}", token, "application/octet-stream")
        var hops = 0
        while (c.responseCode in 301..308) {
            val loc = c.getHeaderField("Location") ?: throw Exception("Chuyển hướng không hợp lệ")
            c.disconnect()
            if (++hops > 5) throw Exception("Quá nhiều lần chuyển hướng")
            c = open(loc, "", "application/octet-stream") // máy chủ lưu file không nhận token
        }
        if (c.responseCode != 200) throw Exception("Tải APK lỗi (mã ${c.responseCode})")
        val total = if (info.size > 0) info.size else c.contentLengthLong
        val f = File(ctx.cacheDir, "update.apk")
        f.delete()
        c.inputStream.use { ins ->
            f.outputStream().use { out ->
                val buf = ByteArray(32 * 1024)
                var done = 0L; var last = -1
                while (true) {
                    val n = ins.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n); done += n
                    if (total > 0) {
                        val pct = (done * 100 / total).toInt()
                        if (pct != last) { last = pct; progress(pct) }
                    }
                }
            }
        }
        if (info.size > 0 && f.length() != info.size) { f.delete(); throw Exception("Tải APK chưa đủ dung lượng, hãy thử lại") }
        return f
    }

    fun install(ctx: Context, f: File) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setSize(f.length())
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            f.inputStream().use { ins ->
                s.openWrite("update.apk", 0, f.length()).use { out ->
                    ins.copyTo(out); s.fsync(out)
                }
            }
            val intent = Intent(ctx, InstallReceiver::class.java).setAction("com.vikey.keyboard.INSTALL_RESULT")
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(PendingIntent.getBroadcast(ctx, id, intent, flags).intentSender)
        }
    }
}

class InstallReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val i = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                i?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (i != null) ctx.startActivity(i)
            }
            PackageInstaller.STATUS_SUCCESS -> {}
            else -> {
                val st = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
                val m = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
                val msg = when {
                    m.contains("DOWNGRADE", true) ->
                        "Android từ chối vì bản này có mã phiên bản thấp hơn bản đang cài (hạ cấp). Hãy build với verCode cao hơn."
                    m.contains("UPDATE_INCOMPATIBLE", true) || m.contains("signature", true) ||
                        st == PackageInstaller.STATUS_FAILURE_CONFLICT ->
                        "Bản đang cài được ký bằng khoá khác nên không cài đè được. Hãy gỡ VietKey một lần rồi cài bản mới; từ bản này trở đi cập nhật sẽ cài đè bình thường."
                    else -> "Cài đặt không thành công: $m"
                }
                Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            }
        }
    }
}

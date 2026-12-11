package com.vikey.keyboard

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.animation.LinearInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Trang "Về ứng dụng & Thiết bị" (mở từ tab Hệ thống), thiết kế gọn để hiện đủ nội dung trên một màn hình.
 * Nút "Kiểm tra bản cập nhật": nếu có bản mới thì tự tải về và cài đè ngay, không hỏi thêm.
 * Màu sáng / tối theo "Giao diện màn Cài đặt" của MainActivity.
 */
class AboutActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("vikey", MODE_PRIVATE) }
    private val d by lazy { resources.displayMetrics.density }
    /** Hệ số co theo chiều cao màn hình (đo bằng dp, không phụ thuộc cỡ chữ hệ thống) để nội dung luôn vừa một màn hình. */
    private val u: Float by lazy {
        val availDp = resources.displayMetrics.heightPixels / d - 80f   // trừ thanh trạng thái + điều hướng
        (availDp / 700f).coerceIn(0.68f, 1f)
    }
    private fun px(v: Int) = (v * d * u).toInt()
    private fun TextView.sz(v: Float) { setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, v * u) }

    private val blue = 0xFF007AFF.toInt()
    private val green = 0xFF34C759.toInt()
    private val gray = 0xFF8E8E93.toInt()
    private val dark: Boolean get() = when (prefs.getInt("appTheme", 0)) {
        1 -> false
        2 -> true
        else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }
    private val bg: Int get() = if (dark) 0xFF000000.toInt() else 0xFFF2F2F7.toInt()
    private val cardBg: Int get() = if (dark) 0xFF1C1C1E.toInt() else Color.WHITE
    private val tx: Int get() = if (dark) Color.WHITE else Color.BLACK
    private val sep: Int get() = if (dark) 0xFF38383A.toInt() else 0xFFE5E5EA.toInt()
    private val accent: Int get() = if (dark) 0xFF64B0FF.toInt() else 0xFF0A5FD0.toInt()
    private val okText: Int get() = if (dark) 0xFF6EE08C.toInt() else 0xFF1E7A38.toInt()

    @Volatile private var busy = false
    @Volatile private var installing = false
    private var spin: ObjectAnimator? = null
    private lateinit var btnCheckText: TextView
    private lateinit var btnCheckIcon: LineIcon
    private lateinit var checkResult: TextView
    private lateinit var progress: ProgressBar
    private var kbValue: TextView? = null
    private var sizeValue: TextView? = null

    private fun rounded(color: Int, r: Int, strokeDp: Int = 0, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = r * d
        if (strokeDp > 0) setStroke(px(strokeDp), stroke)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(if (dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        window.statusBarColor = bg
        window.navigationBarColor = bg
        if (!dark) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(px(12), px(4), px(12), px(8))
            clipChildren = false; clipToPadding = false   // để bóng đổ của thẻ không bị cắt
        }

        // ===== tiêu đề =====
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(px(2), px(2), 0, px(6))
        }
        val back = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cardBg) }
            elevation = px(2).toFloat()
            isClickable = true
            setOnClickListener { finish() }
        }
        back.addView(LineIcon(this, LineIcon.BACK).apply { color = tx },
            FrameLayout.LayoutParams(px(20), px(20), Gravity.CENTER))
        head.addView(back, LinearLayout.LayoutParams(px(38), px(38)))
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), 0, 0, 0) }
        titles.addView(TextView(this).apply {
            text = "THÔNG TIN HỆ THỐNG"; sz(10.5f); setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.1f; setTextColor(accent); includeFontPadding = false
        })
        titles.addView(TextView(this).apply {
            text = "Về ứng dụng & Thiết bị"; sz(18.5f); setTypeface(null, Typeface.BOLD); setTextColor(tx)
            includeFontPadding = false; setPadding(0, px(2), 0, 0)
        })
        head.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        page.addView(head)

        // ===== thẻ chính =====
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 24)
            elevation = px(3).toFloat()
            setPadding(px(16), px(12), px(16), px(6))
        }

        // logo: nền xanh nhạt bo góc + biểu tượng VietKey
        val logoBox = FrameLayout(this).apply {
            background = rounded(if (dark) 0xFF0A2A4A.toInt() else 0xFFE4EFFD.toInt(), 22)
        }
        val logo = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = px(14).toFloat(); setColor(0xFF0A5FE0.toInt()) }
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            for (res in intArrayOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
                addView(ImageView(this@AboutActivity).apply {
                    setImageDrawable(resources.getDrawable(res, theme))
                    scaleType = ImageView.ScaleType.FIT_XY
                    scaleX = 1.5f; scaleY = 1.5f
                }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
        }
        logoBox.addView(logo, FrameLayout.LayoutParams(px(40), px(40), Gravity.CENTER))
        card.addView(logoBox, LinearLayout.LayoutParams(px(56), px(56)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        card.addView(TextView(this).apply {
            text = "VietKey"; sz(21f); setTypeface(null, Typeface.BOLD); setTextColor(tx)
            gravity = Gravity.CENTER; includeFontPadding = false
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(5) })
        card.addView(TextView(this).apply {
            text = "Bàn phím tiếng Việt · Telex / VNI"; sz(12.5f); setTextColor(accent)
            gravity = Gravity.CENTER
        })

        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        chips.addView(chip("v${ver.substringBefore(" ")}", if (dark) 0x3334C759 else 0x2634C759, okText))
        chips.addView(chip("Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}", if (dark) 0x33007AFF else 0x1F007AFF, accent),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = px(8) })
        card.addView(chips, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(6) })

        // nút kiểm tra cập nhật (viền xanh lá)
        val btn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = rounded(if (dark) 0x1F34C759 else 0x1A34C759, 14, 2, 0x6634C759)
            setPadding(px(18), px(6), px(18), px(6))
            isClickable = true
            setOnClickListener { if (!busy) startCheck() }
        }
        btnCheckIcon = LineIcon(this, LineIcon.REFRESH).apply { color = okText }
        btn.addView(btnCheckIcon, LinearLayout.LayoutParams(px(17), px(17)))
        btnCheckText = TextView(this).apply {
            text = "Kiểm tra bản cập nhật"; sz(13.5f); setTypeface(null, Typeface.BOLD)
            setTextColor(okText); setPadding(px(8), 0, 0, 0)
        }
        btn.addView(btnCheckText)
        card.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = px(8) })
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; visibility = View.GONE
            progressTintList = android.content.res.ColorStateList.valueOf(green)
        }
        card.addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(5)).apply { topMargin = px(6) })
        checkResult = TextView(this).apply {
            sz(12f); setTextColor(gray); gravity = Gravity.CENTER; visibility = View.GONE
            setPadding(0, px(4), 0, 0)
        }
        card.addView(checkResult)

        card.addView(View(this).apply { setBackgroundColor(sep) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { topMargin = px(8); bottomMargin = px(0) })

        // ===== các dòng thông tin (gọn, mỗi dòng 1-2 dòng chữ) =====
        val mk = Build.MANUFACTURER.uppercase()
        val model = Build.MODEL
        val device = if (model.uppercase().startsWith(mk)) model else "$mk $model"
        val repo = MainActivity.repoOf(prefs)
        val auto = if (prefs.getBoolean("autoUpd", true)) "đang bật" else "đang tắt"

        card.addView(infoRow(LineIcon.KEYBOARD, "Kiểu gõ", "Telex / VNI, gợi ý từ, vuốt lên chọn từ"))
        card.addView(infoRow(LineIcon.SHIELDCHECK, "Trạng thái bàn phím", "…").also { kbValue = it.tag as TextView })
        card.addView(infoRow(LineIcon.LOCK, "Bảo mật dữ liệu",
            "Từ đã học chỉ lưu trên máy, không học ở ô mật khẩu, tab ẩn danh, app ngân hàng. Không dùng Trợ năng, không cần Root"))
        card.addView(infoRow(LineIcon.PHONE, "Thiết bị nhận diện", "$device — Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"))
        card.addView(infoRow(LineIcon.DB, "Dung lượng dữ liệu của VietKey", "Đang tính…").also { sizeValue = it.tag as TextView })
        card.addView(infoRow(LineIcon.REFRESH, "Nguồn cập nhật", "GitHub Releases ($repo), tự kiểm tra $auto"))
        val history = Changelog.load(this)
        card.addView(infoRow(LineIcon.LIST, "Lịch sử thay đổi", "Xem thay đổi của từng phiên bản") {
            if (history.isEmpty()) Toast.makeText(this, "Chưa có dữ liệu lịch sử thay đổi.", Toast.LENGTH_SHORT).show()
            else android.app.AlertDialog.Builder(this).setTitle("Lịch sử thay đổi")
                .setMessage(Changelog.full(history)).setPositiveButton("Đóng", null).show()
        })
        page.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // ===== bản quyền & tác giả =====
        val about = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 24)
            elevation = px(3).toFloat()
            setPadding(px(16), px(10), px(16), px(10))
        }
        about.addView(TextView(this).apply {
            text = "Bản quyền & Tác giả"; sz(15f); setTypeface(null, Typeface.BOLD); setTextColor(tx)
        })
        about.addView(TextView(this).apply {
            text = "Phát triển bởi Trần Huy (HuyArs 098 2324 000). Gõ tiếng Việt nhanh, gợi ý đúng thói quen, dữ liệu gõ phím ở lại trên máy.\nBuild ${buildCode()} · chữ ký ${Updater.certShort(this@AboutActivity)}"
            sz(12f); setTextColor(gray); setLineSpacing(0f, 1.05f)
            setPadding(0, px(4), 0, 0)
        })
        page.addView(about, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = px(8) })

        val sv = ScrollView(this).apply {
            setBackgroundColor(bg); isFillViewport = true; clipChildren = false; clipToPadding = false
            addView(page)
            // tránh bị lẹm dưới thanh trạng thái / thanh điều hướng khi hệ thống vẽ tràn viền
            setOnApplyWindowInsetsListener { v, ins ->
                var t = 0; var b = 0
                if (Build.VERSION.SDK_INT >= 30) {
                    val i = ins.getInsets(WindowInsets.Type.systemBars()); t = i.top; b = i.bottom
                } else {
                    t = ins.systemWindowInsetTop
                    b = ins.systemWindowInsetBottom
                }
                v.setPadding(0, t, 0, b)
                ins
            }
        }
        setContentView(sv)

        Thread {
            val n = dirSize(File(applicationInfo.dataDir))
            val txt = if (n >= 1024L * 1024) String.format(java.util.Locale.US, "%.1f MB", n / 1048576.0)
            else String.format(java.util.Locale.US, "%.0f KB", n / 1024.0)
            runOnUiThread { if (!isFinishing && !isDestroyed) sizeValue?.text = txt }
        }.start()
    }

    private fun dirSize(f: File?): Long {
        if (f == null || !f.exists()) return 0
        if (f.isFile) return f.length()
        var s = 0L
        f.listFiles()?.forEach { s += dirSize(it) }
        return s
    }

    override fun onResume() {
        super.onResume()
        if (installing) {   // quay lại từ hộp thoại cài đặt của Android (có thể đã bấm Huỷ)
            installing = false; busy = false
            resetBtn()
        }
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val cur = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        val selected = cur != null && cur.startsWith(packageName)
        kbValue?.apply {
            text = when {
                enabled && selected -> "Đã bật · Đang dùng để gõ"
                enabled -> "Đã bật · Chưa chọn để gõ"
                else -> "Chưa bật"
            }
            setTextColor(if (enabled && selected) okText else if (enabled) tx else 0xFFFF9500.toInt())
        }
    }

    override fun onDestroy() {
        spin?.cancel(); spin = null
        super.onDestroy()
    }

    private fun buildCode(): Int = try { Updater.currentBuild(this) } catch (e: Exception) { 0 }

    private fun chip(t: String, bgc: Int, fg: Int) = TextView(this).apply {
        text = t; sz(12.5f); setTypeface(null, Typeface.BOLD); setTextColor(fg)
        background = rounded(bgc, 16)
        setPadding(px(12), px(3), px(12), px(3))
    }

    /** Một dòng thông tin: biểu tượng nét mảnh bên trái, nhãn nhỏ xám ở trên, nội dung đậm ở dưới. tag = TextView nội dung. */
    private fun infoRow(kind: Int, label: String, value: String, onClick: (() -> Unit)? = null): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, px(4), 0, px(4))
        }
        r.addView(LineIcon(this, kind).apply { color = accent },
            LinearLayout.LayoutParams(px(20), px(20)).apply { topMargin = px(9); rightMargin = px(12); leftMargin = px(2) })
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply { text = label; sz(11.5f); setTextColor(gray) })
        val v = TextView(this).apply {
            text = value; sz(14f); setTypeface(null, Typeface.BOLD); setTextColor(tx)
            setLineSpacing(0f, 1.0f)
        }
        col.addView(v)
        r.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        r.tag = v
        if (onClick != null) { r.isClickable = true; r.setOnClickListener { onClick() } }
        return r
    }

    // ===== kiểm tra → tự tải → tự cài =====

    private fun spinIcon(on: Boolean) {
        spin?.cancel(); spin = null
        btnCheckIcon.rotation = 0f
        if (on) spin = ObjectAnimator.ofFloat(btnCheckIcon, "rotation", 0f, 360f).apply {
            duration = 900; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator(); start()
        }
    }

    private fun resetBtn() {
        spinIcon(false)
        btnCheckText.text = "Kiểm tra bản cập nhật"
        progress.visibility = View.GONE
    }

    private fun showResult(t: String?, color: Int = gray) {
        if (t == null) { checkResult.visibility = View.GONE; return }
        checkResult.text = t; checkResult.setTextColor(color); checkResult.visibility = View.VISIBLE
    }

    private fun startCheck() {
        busy = true
        btnCheckText.text = "Đang kiểm tra…"
        showResult(null)
        spinIcon(true)
        val repo = MainActivity.repoOf(prefs)
        val token = prefs.getString("updToken", "") ?: ""
        Thread {
            try {
                val cur = Updater.currentBuild(this)
                val info = Updater.fetchLatest(repo, token, cur)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (info.build > cur) beginDownload(info, repo, token)
                    else {
                        busy = false; resetBtn()
                        showResult("Bạn đang dùng phiên bản mới nhất.", okText)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    busy = false; resetBtn()
                    showResult(e.message ?: "Không kiểm tra được bản cập nhật", 0xFFFF3B30.toInt())
                }
            }
        }.start()
    }

    /** Có bản mới: tự tải APK, kiểm tra rồi cài đè ngay. */
    private fun beginDownload(info: Updater.Info, repo: String, token: String) {
        if (!packageManager.canRequestPackageInstalls()) {
            busy = false; resetBtn()
            showResult("Có bản mới (build ${info.build}). Hãy cho phép VietKey cài ứng dụng, rồi chạm nút kiểm tra lại.", blue)
            Toast.makeText(this, "Hãy cho phép VietKey cài ứng dụng, rồi chạm Kiểm tra lại.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        spinIcon(false)
        btnCheckText.text = "Đang tải… 0%"
        progress.progress = 0; progress.visibility = View.VISIBLE
        showResult("Có bản mới (build ${info.build}), đang tự động tải về…", blue)
        Thread {
            try {
                val f = Updater.download(this, repo, token, info) { p ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        btnCheckText.text = "Đang tải… $p%"; progress.progress = p
                    }
                }
                val problem = Updater.precheck(this, f)
                if (problem != null) {
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        busy = false; resetBtn()
                        showResult("Chưa cài đè được bản mới.", 0xFFFF3B30.toInt())
                        android.app.AlertDialog.Builder(this).setTitle("Chưa cài đè được")
                            .setMessage(problem.msg).setPositiveButton("Đóng", null).show()
                    }
                    return@Thread
                }
                installing = true
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    btnCheckText.text = "Đang cài đặt…"; progress.progress = 100
                    showResult("Đã tải xong, đang cài đặt bản mới…", blue)
                }
                Updater.install(this, f)
            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    busy = false; installing = false; resetBtn()
                    showResult(e.message ?: "Lỗi tải bản cập nhật", 0xFFFF3B30.toInt())
                }
            }
        }.start()
    }
}

/** Biểu tượng nét mảnh, đầu bo tròn, vẽ trên lưới 24 x 24 (cùng phong cách thanh tab). */
class LineIcon(ctx: Context, private val kind: Int) : View(ctx) {
    companion object {
        const val BACK = 0; const val REFRESH = 1; const val KEYBOARD = 2; const val CHIP = 3
        const val BOLT = 4; const val SHIELD = 5; const val CODE = 6; const val PHONE = 7; const val LIST = 8
        const val DB = 9; const val LOCK = 10; const val SHIELDCHECK = 11
    }

    var color: Int = 0xFF8E8E93.toInt()
        set(v) { field = v; invalidate() }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val r = RectF()

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height) / 24f
        c.save()
        c.translate((width - 24f * s) / 2f, (height - 24f * s) / 2f)
        c.scale(s, s)
        p.color = color; p.strokeWidth = 2f; p.style = Paint.Style.STROKE
        when (kind) {
            BACK -> {
                c.drawLine(20f, 12f, 5f, 12f, p)
                val a = Path().apply { moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f) }
                c.drawPath(a, p)
            }
            REFRESH -> {
                r.set(5f, 5f, 19f, 19f)
                c.drawArc(r, -60f, 300f, false, p)
                // đầu mũi tên ở cuối cung (chiều kim đồng hồ)
                val th = Math.toRadians(240.0)
                val ex = (12 + 7 * Math.cos(th)).toFloat(); val ey = (12 + 7 * Math.sin(th)).toFloat()
                val tx = (-Math.sin(th)).toFloat(); val ty = Math.cos(th).toFloat()   // hướng đi
                val nx = -ty; val ny = tx                                              // pháp tuyến
                val L = 4f
                c.drawLine(ex, ey, ex - tx * L + nx * L * 0.8f, ey - ty * L + ny * L * 0.8f, p)
                c.drawLine(ex, ey, ex - tx * L - nx * L * 0.8f, ey - ty * L - ny * L * 0.8f, p)
            }
            KEYBOARD -> {
                r.set(2.5f, 6f, 21.5f, 18f); c.drawRoundRect(r, 3f, 3f, p)
                p.style = Paint.Style.FILL
                for (x in floatArrayOf(7f, 12f, 17f)) c.drawCircle(x, 10f, 1f, p)
                c.drawRect(8f, 13.6f, 16f, 15f, p)
            }
            CHIP -> {
                r.set(6f, 6f, 18f, 18f); c.drawRoundRect(r, 2.5f, 2.5f, p)
                r.set(9.5f, 9.5f, 14.5f, 14.5f); c.drawRoundRect(r, 1f, 1f, p)
                for (v in floatArrayOf(9.5f, 14.5f)) {
                    c.drawLine(v, 2.5f, v, 6f, p); c.drawLine(v, 18f, v, 21.5f, p)
                    c.drawLine(2.5f, v, 6f, v, p); c.drawLine(18f, v, 21.5f, v, p)
                }
            }
            BOLT -> {
                val a = Path().apply {
                    moveTo(13f, 2.5f); lineTo(6f, 13f); lineTo(11.5f, 13f)
                    lineTo(10.5f, 21.5f); lineTo(18f, 10.5f); lineTo(12.5f, 10.5f); close()
                }
                p.style = Paint.Style.FILL; c.drawPath(a, p)
            }
            SHIELD -> {
                val a = Path().apply {
                    moveTo(12f, 2.8f); lineTo(19.5f, 5.8f); lineTo(19.5f, 11.5f)
                    cubicTo(19.5f, 16.3f, 16f, 19.8f, 12f, 21.4f)
                    cubicTo(8f, 19.8f, 4.5f, 16.3f, 4.5f, 11.5f); lineTo(4.5f, 5.8f); close()
                }
                c.drawPath(a, p)
                val half = Path().apply {
                    moveTo(12f, 2.8f); lineTo(4.5f, 5.8f); lineTo(4.5f, 11.5f)
                    cubicTo(4.5f, 16.3f, 8f, 19.8f, 12f, 21.4f); close()
                }
                p.style = Paint.Style.FILL; c.drawPath(half, p)
            }
            CODE -> {
                c.drawPath(Path().apply { moveTo(8f, 6.5f); lineTo(2.5f, 12f); lineTo(8f, 17.5f) }, p)
                c.drawPath(Path().apply { moveTo(16f, 6.5f); lineTo(21.5f, 12f); lineTo(16f, 17.5f) }, p)
            }
            PHONE -> {
                r.set(6.5f, 2.5f, 17.5f, 21.5f); c.drawRoundRect(r, 3f, 3f, p)
                c.drawLine(10.5f, 18.5f, 13.5f, 18.5f, p)
            }
            DB -> {
                r.set(5f, 3f, 19f, 8.5f); c.drawOval(r, p)
                c.drawLine(5f, 5.75f, 5f, 18.25f, p); c.drawLine(19f, 5.75f, 19f, 18.25f, p)
                r.set(5f, 7f, 19f, 12.5f); c.drawArc(r, 0f, 180f, false, p)
                r.set(5f, 12f, 19f, 17.5f); c.drawArc(r, 0f, 180f, false, p)
                r.set(5f, 15.5f, 19f, 21f); c.drawArc(r, 0f, 180f, false, p)
            }
            LOCK -> {
                r.set(5f, 10.5f, 19f, 20.5f); c.drawRoundRect(r, 2.5f, 2.5f, p)
                val a = Path().apply {
                    moveTo(8.5f, 10.5f); lineTo(8.5f, 8f)
                    arcTo(RectF(8.5f, 4.5f, 15.5f, 11.5f), 180f, 180f); lineTo(15.5f, 10.5f)
                }
                c.drawPath(a, p)
            }
            SHIELDCHECK -> {
                val a = Path().apply {
                    moveTo(12f, 2.8f); lineTo(19.5f, 5.8f); lineTo(19.5f, 11.5f)
                    cubicTo(19.5f, 16.3f, 16f, 19.8f, 12f, 21.4f)
                    cubicTo(8f, 19.8f, 4.5f, 16.3f, 4.5f, 11.5f); lineTo(4.5f, 5.8f); close()
                }
                c.drawPath(a, p)
                c.drawPath(Path().apply { moveTo(8.5f, 12f); lineTo(11f, 14.5f); lineTo(15.5f, 9.5f) }, p)
            }
            LIST -> {
                p.style = Paint.Style.FILL
                for (y in floatArrayOf(4f, 10.5f, 17f)) {
                    r.set(3f, y, 21f, y + 3.2f); c.drawRoundRect(r, 1.6f, 1.6f, p)
                }
            }
        }
        c.restore()
    }
}

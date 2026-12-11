package com.vikey.keyboard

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
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Trang "Về ứng dụng & Thiết bị" (mở từ tab Hệ thống): logo, tên, phiên bản, nút kiểm tra cập nhật,
 * các dòng thông tin kèm biểu tượng nét mảnh, thiết bị đang dùng và khung bản quyền.
 * Màu sáng / tối theo cùng lựa chọn "Giao diện màn Cài đặt" của MainActivity.
 */
class AboutActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("vikey", MODE_PRIVATE) }
    private val d by lazy { resources.displayMetrics.density }
    private fun px(v: Int) = (v * d).toInt()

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

    private var checking = false
    private lateinit var btnCheckText: TextView
    private lateinit var btnCheckIcon: LineIcon
    private lateinit var checkResult: TextView

    private fun rounded(color: Int, r: Int, strokeDp: Int = 0, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color); cornerRadius = r * d
        if (strokeDp > 0) setStroke(px(strokeDp), stroke)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(if (dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        window.statusBarColor = bg
        if (!dark) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(px(16), px(12), px(16), px(28))
        }

        // ===== tiêu đề: nút quay lại tròn + 2 dòng chữ =====
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, px(4), 0, px(16))
        }
        val back = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(cardBg) }
            elevation = px(2).toFloat()
            isClickable = true
            setOnClickListener { finish() }
        }
        back.addView(LineIcon(this, LineIcon.BACK).apply { color = tx },
            FrameLayout.LayoutParams(px(24), px(24), Gravity.CENTER))
        head.addView(back, LinearLayout.LayoutParams(px(46), px(46)))
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(14), 0, 0, 0) }
        titles.addView(TextView(this).apply {
            text = "THÔNG TIN HỆ THỐNG"; textSize = 12.5f; setTypeface(null, Typeface.BOLD)
            letterSpacing = 0.12f; setTextColor(accent)
        })
        titles.addView(TextView(this).apply {
            text = "Về ứng dụng & Thiết bị"; textSize = 23f; setTypeface(null, Typeface.BOLD); setTextColor(tx)
        })
        head.addView(titles, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        page.addView(head)

        // ===== thẻ chính =====
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 26, 1, sep)
            setPadding(px(20), px(22), px(20), px(20))
        }

        // logo vuông bo góc giống ngoài launcher
        val logo = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = px(22).toFloat(); setColor(0xFF0A5FE0.toInt()) }
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = px(4).toFloat()
            for (res in intArrayOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
                addView(ImageView(this@AboutActivity).apply {
                    setImageDrawable(resources.getDrawable(res, theme))
                    scaleType = ImageView.ScaleType.FIT_XY
                    scaleX = 1.5f; scaleY = 1.5f
                }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
        }
        card.addView(logo, LinearLayout.LayoutParams(px(84), px(84)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        card.addView(TextView(this).apply {
            text = "VietKey"; textSize = 27f; setTypeface(null, Typeface.BOLD); setTextColor(tx)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(14) })
        card.addView(TextView(this).apply {
            text = "Bàn phím tiếng Việt · Telex / VNI"; textSize = 15f; setTextColor(accent)
            gravity = Gravity.CENTER
        })

        // chip phiên bản + nền tảng
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" }
        val shortVer = ver.substringBefore(" ")
        val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        chips.addView(chip("v$shortVer", if (dark) 0x3334C759 else 0x2634C759, if (dark) 0xFF6EE08C.toInt() else 0xFF1E7A38.toInt()))
        chips.addView(chip("Android ${Build.VERSION.RELEASE}", if (dark) 0x33007AFF else 0x1F007AFF, accent),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = px(8) })
        card.addView(chips, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = px(14) })

        // nút kiểm tra cập nhật (viền xanh lá)
        val btn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            background = rounded(if (dark) 0x1F34C759 else 0x1A34C759, 14, 2, if (dark) 0x6634C759 else 0x6634C759)
            setPadding(px(22), px(11), px(22), px(11))
            isClickable = true
            setOnClickListener { checkUpdate() }
        }
        val btnCol = if (dark) 0xFF6EE08C.toInt() else 0xFF1E7A38.toInt()
        btnCheckIcon = LineIcon(this, LineIcon.REFRESH).apply { color = btnCol }
        btn.addView(btnCheckIcon, LinearLayout.LayoutParams(px(20), px(20)))
        btnCheckText = TextView(this).apply {
            text = "Kiểm tra bản cập nhật"; textSize = 16f; setTypeface(null, Typeface.BOLD)
            setTextColor(btnCol); setPadding(px(8), 0, 0, 0)
        }
        btn.addView(btnCheckText)
        card.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = px(16) })
        checkResult = TextView(this).apply {
            textSize = 14f; setTextColor(gray); gravity = Gravity.CENTER; visibility = View.GONE
            setPadding(0, px(10), 0, 0)
        }
        card.addView(checkResult)

        card.addView(View(this).apply { setBackgroundColor(sep) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { topMargin = px(18); bottomMargin = px(6) })

        // ===== các dòng thông tin =====
        val maker = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
        val model = Build.MODEL
        val device = if (model.startsWith(Build.MANUFACTURER, ignoreCase = true)) model else "$maker $model"
        val sdk = Build.VERSION.SDK_INT
        card.addView(infoRow(LineIcon.KEYBOARD, "Kiểu gõ", "Telex / VNI, dải gợi ý từ và vuốt lên chọn từ"))
        card.addView(infoRow(LineIcon.CHIP, "Lõi xử lý", "VietEngine + bộ tiên đoán từ / câu (Predictor), chạy ngay trên máy"))
        card.addView(infoRow(LineIcon.BOLT, "Gợi ý thông minh", "Tự học từ, cụm từ, email, tên riêng và địa danh bạn hay gõ"))
        card.addView(infoRow(LineIcon.SHIELD, "Bảo mật dữ liệu", "Từ đã học chỉ lưu trên máy; không học ở ô mật khẩu, tab ẩn danh, app ngân hàng"))
        card.addView(infoRow(LineIcon.CODE, "Quyền hệ thống", "Không dùng dịch vụ Trợ năng, không yêu cầu Root"))
        card.addView(infoRow(LineIcon.PHONE, "Thiết bị nhận diện", "$device (${Build.DEVICE}) — Android ${Build.VERSION.RELEASE} • API $sdk"))
        card.addView(infoRow(LineIcon.LIST, "Gói & chữ ký", "$packageName • build ${buildCode()} • chữ ký ${Updater.certShort(this)}"))

        // nút phụ (viền xanh dương): lịch sử thay đổi
        val history = Changelog.load(this)
        val btn2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(if (dark) 0x1F007AFF else 0x1A007AFF, 14, 2, if (dark) 0x66007AFF else 0x6632B5E5)
            setPadding(px(18), px(11), px(20), px(11))
            isClickable = true
            setOnClickListener {
                if (history.isEmpty()) Toast.makeText(this@AboutActivity, "Chưa có dữ liệu lịch sử thay đổi.", Toast.LENGTH_SHORT).show()
                else android.app.AlertDialog.Builder(this@AboutActivity).setTitle("Lịch sử thay đổi")
                    .setMessage(Changelog.full(history)).setPositiveButton("Đóng", null).show()
            }
        }
        btn2.addView(LineIcon(this, LineIcon.LIST).apply { color = accent }, LinearLayout.LayoutParams(px(20), px(20)))
        btn2.addView(TextView(this).apply {
            text = "Lịch sử thay đổi"; textSize = 16f; setTypeface(null, Typeface.BOLD)
            setTextColor(accent); setPadding(px(8), 0, 0, 0)
        })
        card.addView(btn2, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = px(14) })
        page.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // ===== bản quyền & tác giả =====
        val about = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 26, 1, sep)
            setPadding(px(20), px(20), px(20), px(20))
        }
        about.addView(TextView(this).apply {
            text = "Bản quyền & Tác giả"; textSize = 19f; setTypeface(null, Typeface.BOLD); setTextColor(tx)
        })
        about.addView(TextView(this).apply {
            text = "Phát triển bởi Trần Huy (HuyArs 098 2324 000). VietKey được xây dựng để gõ tiếng Việt nhanh, " +
                "gợi ý đúng thói quen của bạn và giữ dữ liệu gõ phím ở lại trên máy."
            textSize = 15.5f; setTextColor(gray); setLineSpacing(0f, 1.15f)
            setPadding(0, px(10), 0, 0)
        })
        page.addView(about, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = px(16) })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg); isFillViewport = true; addView(page)
        })
    }

    private fun buildCode(): Int = try { Updater.currentBuild(this) } catch (e: Exception) { 0 }

    private fun chip(t: String, bgc: Int, fg: Int) = TextView(this).apply {
        text = t; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(fg)
        background = rounded(bgc, 16)
        setPadding(px(16), px(7), px(16), px(7))
    }

    /** Một dòng thông tin: biểu tượng nét mảnh bên trái, nhãn nhỏ xám ở trên, nội dung đậm ở dưới. */
    private fun infoRow(kind: Int, label: String, value: String): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, px(10), 0, px(10))
        }
        r.addView(LineIcon(this, kind).apply { color = accent },
            LinearLayout.LayoutParams(px(24), px(24)).apply { topMargin = px(14); rightMargin = px(14) })
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply { text = label; textSize = 14.5f; setTextColor(gray) })
        col.addView(TextView(this).apply {
            text = value; textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(tx)
            setLineSpacing(0f, 1.05f)
        })
        r.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        return r
    }

    private fun checkUpdate() {
        if (checking) return
        checking = true
        btnCheckText.text = "Đang kiểm tra…"
        checkResult.visibility = View.GONE
        btnCheckIcon.animate().rotationBy(720f).setDuration(900).start()
        val repo = prefs.getString("updRepo", MainActivity.DEFAULT_REPO) ?: MainActivity.DEFAULT_REPO
        val token = prefs.getString("updToken", "") ?: ""
        Thread {
            try {
                val cur = Updater.currentBuild(this)
                val info = Updater.fetchLatest(repo, token, cur)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    checking = false
                    if (info.build > cur) {
                        btnCheckText.text = "Cập nhật ngay"
                        checkResult.text = "Có bản mới (build ${info.build}). Chạm nút để mở màn Cài đặt và cập nhật."
                        checkResult.setTextColor(blue)
                        // chạm lại: về màn Cài đặt (tự kiểm tra và hiện nút cập nhật)
                        btnCheckText.parent.let { (it as View).setOnClickListener { goUpdate() } }
                    } else {
                        btnCheckText.text = "Kiểm tra bản cập nhật"
                        checkResult.text = "Bạn đang dùng phiên bản mới nhất."
                        checkResult.setTextColor(green)
                    }
                    checkResult.visibility = View.VISIBLE
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    checking = false
                    btnCheckText.text = "Kiểm tra bản cập nhật"
                    checkResult.text = e.message ?: "Không kiểm tra được bản cập nhật"
                    checkResult.setTextColor(0xFFFF3B30.toInt())
                    checkResult.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun goUpdate() {
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(UpdateRemind.EXTRA_FROM_NOTIF, true))
        finish()
    }
}

/** Biểu tượng nét mảnh, đầu bo tròn, vẽ trên lưới 24 x 24 (cùng phong cách thanh tab). */
class LineIcon(ctx: Context, private val kind: Int) : View(ctx) {
    companion object {
        const val BACK = 0; const val REFRESH = 1; const val KEYBOARD = 2; const val CHIP = 3
        const val BOLT = 4; const val SHIELD = 5; const val CODE = 6; const val PHONE = 7; const val LIST = 8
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

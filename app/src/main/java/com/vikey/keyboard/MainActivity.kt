package com.vikey.keyboard

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.widget.SeekBar
import android.widget.Toast
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/** Màn hình cài đặt dạng iOS Settings: nhóm bo góc, hàng phân cách, công tắc. */
class MainActivity : Activity() {

    private val blue = 0xFF007AFF.toInt()
    private val green = 0xFF34C759.toInt()
    private val gray = 0xFF8E8E93.toInt()
    /** Giao diện tối của màn Cài đặt: 0 theo hệ thống, 1 luôn sáng, 2 luôn tối. */
    private val dark: Boolean get() = when (prefs.getInt("appTheme", 0)) {
        1 -> false
        2 -> true
        else -> (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }
    private val bg: Int get() = if (dark) 0xFF000000.toInt() else 0xFFF2F2F7.toInt()
    private val cardBg: Int get() = if (dark) 0xFF1C1C1E.toInt() else Color.WHITE
    private val tx: Int get() = if (dark) Color.WHITE else Color.BLACK
    private val sep: Int get() = if (dark) 0xFF38383A.toInt() else 0xFFE5E5EA.toInt()
    private val segBg: Int get() = if (dark) 0xFF2C2C2E.toInt() else 0xFFE9E9EB.toInt()
    private val segSel: Int get() = if (dark) 0xFF636366.toInt() else Color.WHITE
    private val chev: Int get() = if (dark) 0xFF48484A.toInt() else 0xFFC7C7CC.toInt()

    private lateinit var stEnable: TextView
    private lateinit var stSelect: TextView
    private lateinit var stUpdate: TextView
    private lateinit var stNotes: TextView
    private lateinit var stWave: WaveProgressView
    private lateinit var stMic: TextView
    private lateinit var stVoice: TextView
    private lateinit var stOffline: TextView
    private lateinit var stTrMode: TextView
    private lateinit var stTr: TextView
    private lateinit var stAbbrev: TextView
    private var pending: Updater.Info? = null
    private val prefs by lazy { getSharedPreferences("vikey", MODE_PRIVATE) }
    private val d by lazy { resources.displayMetrics.density }
    private fun px(v: Int) = (v * d).toInt()

    private fun rounded(color: Int, r: Int) = GradientDrawable().apply {
        setColor(color); cornerRadius = r * d
    }

    /** Tiêu đề mục: thanh màu bên trái + chữ đậm màu xanh trên nền nhạt, dễ nhận ra khi cuộn nhanh. */
    private fun label(t: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { setMargins(px(16), px(26), px(16), px(8)) }
        background = rounded(if (dark) 0xFF0A2A4A.toInt() else 0xFFDCEBFF.toInt(), 10)
        setPadding(0, 0, px(12), 0)
        addView(View(this@MainActivity).apply { background = rounded(blue, 3) },
            LinearLayout.LayoutParams(px(5), px(22)).apply { leftMargin = px(10); rightMargin = px(10) })
        addView(TextView(this@MainActivity).apply {
            text = t; textSize = 15f; setTypeface(null, Typeface.BOLD); letterSpacing = 0.03f
            setTextColor(if (dark) 0xFF64B0FF.toInt() else 0xFF0A5FD0.toInt())
            setPadding(0, px(9), 0, px(9))
        })
    }

    /** Các dòng chú thích / giải thích dưới mỗi mục: chạm logo VietKey để ẩn hoặc hiện tất cả. */
    private val notes = ArrayList<TextView>()
    private val notesOn: Boolean get() = prefs.getBoolean("notesOn", true)

    private fun footer(t: String, keep: Boolean = false) = TextView(this).apply {
        text = t; textSize = 13f; setTextColor(gray)
        setPadding(px(32), px(7), px(32), px(4))
        if (!keep) { notes.add(this); if (!notesOn) visibility = View.GONE }
    }

    private fun card(vararg rows: View): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 12)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(px(16), 0, px(16), 0) }
        }
        rows.forEachIndexed { i, r ->
            if (i > 0) c.addView(View(this).apply {
                setBackgroundColor(sep)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
                    .apply { leftMargin = px(16) }
            })
            c.addView(r)
        }
        return c
    }

    /** Nhóm cài đặt thu gọn được: trả về (thanh tiêu đề, khung chứa). Chạm tiêu đề để mở / đóng, trạng thái được nhớ. */
    private fun group(title: String, key: String, defOpen: Boolean): Pair<View, LinearLayout> {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        var isOpen = prefs.getBoolean("grp_$key", defOpen)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(px(16), px(22), px(16), px(2)) }
            background = rounded(blue, 12)
            setPadding(px(16), px(13), px(16), px(13))
            isClickable = true
        }
        head.addView(TextView(this).apply {
            text = title; textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(0xFFFFFFFF.toInt())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val arrow = TextView(this).apply { textSize = 18f; setTextColor(0xFFFFFFFF.toInt()) }
        head.addView(arrow)
        fun show() { arrow.text = if (isOpen) "▾" else "▸"; box.visibility = if (isOpen) View.VISIBLE else View.GONE }
        show()
        head.setOnClickListener {
            isOpen = !isOpen
            prefs.edit().putBoolean("grp_$key", isOpen).apply()
            show()
        }
        return Pair(head, box)
    }

    private fun row(title: String, status: TextView? = null, onClick: (() -> Unit)? = null): LinearLayout {
        val r = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = px(48)
            setPadding(px(16), 0, px(12), 0)
        }
        r.addView(TextView(this).apply {
            text = title; textSize = 17f; setTextColor(tx)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (status != null) r.addView(status)
        if (onClick != null) {
            r.addView(TextView(this).apply {
                text = "›"; textSize = 22f; setTextColor(chev); setPadding(px(8), 0, 0, 0)
            })
            r.isClickable = true
            r.setOnClickListener { onClick() }
        }
        return r
    }

    private fun status() = TextView(this).apply { textSize = 15f; setTextColor(gray) }

    private fun switchRow(title: String, on: Boolean, sub: String? = null, change: (Boolean) -> Unit): LinearLayout {
        val r = row(title)
        r.setPadding(px(16), 0, px(16), 0)
        if (sub != null) {
            // tên ngắn ở trên, giải thích nhỏ ở dưới (luôn hiện; chạm logo chỉ ẩn / hiện chú thích dưới mỗi nhóm)
            val tv = r.getChildAt(0) as TextView
            r.removeViewAt(0)
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(0, px(8), px(8), px(8))
            }
            tv.layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            col.addView(tv)
            col.addView(TextView(this).apply {
                text = sub; textSize = 13f; setTextColor(gray)
            })
            r.addView(col, 0)
        }
        r.addView(Switch(this).apply {
            isChecked = on
            setOnCheckedChangeListener { _, c -> change(c) }
        })
        return r
    }

    /** Thanh chọn 2 mục kiểu UISegmentedControl. */
    private fun segmented(items: List<String>, selected: Int, change: (Int) -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(segBg, 9)
            setPadding(px(2), px(2), px(2), px(2))
        }
        val views = ArrayList<TextView>()
        fun paint(sel: Int) {
            views.forEachIndexed { i, v ->
                v.background = if (i == sel) rounded(segSel, 7) else null
                v.setTypeface(null, if (i == sel) Typeface.BOLD else Typeface.NORMAL)
            }
        }
        items.forEachIndexed { i, t ->
            val v = TextView(this).apply {
                text = t; textSize = 15f; gravity = Gravity.CENTER; setTextColor(tx)
                layoutParams = LinearLayout.LayoutParams(0, px(34), 1f)
                setOnClickListener { paint(i); change(i) }
            }
            views.add(v); box.addView(v)
        }
        paint(selected)
        val wrap = LinearLayout(this).apply { setPadding(px(12), px(10), px(12), px(10)) }
        wrap.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return wrap
    }


    private fun sliderRow(title: String, key: String, min: Int, max: Int, def: Int, unit: String = "%", after: ((Int) -> Unit)? = null): LinearLayout {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(10), px(16), px(10)) }
        val head = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(TextView(this).apply {
            text = title; textSize = 17f; setTextColor(tx)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val v = status()
        val cur = prefs.getInt(key, def).coerceIn(min, max)
        v.text = "$cur$unit"
        head.addView(v)
        box.addView(head)
        box.addView(SeekBar(this).apply {
            this.max = max - min; progress = cur - min
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { v.text = "${p + min}$unit" }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {
                    val nv = (s?.progress ?: 0) + min
                    prefs.edit().putInt(key, nv).apply()
                    after?.invoke(nv)
                }
            })
        })
        return box
    }


    /** Chọn sẵn kiểu giao diện; iOS 28 đặt luôn các giá trị mặc định rồi người dùng chỉnh tiếp bo góc / bóng / độ trong suốt. */
    private fun applyUiStyle(i: Int) {
        val e = prefs.edit().putInt("uiStyle", i)
        // dọn các màu tuỳ chỉnh cũ (đã bỏ khỏi cài đặt) để bàn phím luôn theo màu của kiểu giao diện
        e.remove("bgColor").remove("keyColor").remove("specColor").remove("txtColor")
        if (i == 1) e.putInt("keyRad", 9).putBoolean("keyShadow", false)
        else e.putInt("keyRad", 5).putBoolean("keyShadow", true)
        e.apply()
        recreate()
    }

    private fun hasMicPerm() =
        checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED

    private fun updateMicStatus() {
        stMic.text = if (hasMicPerm()) "Đã cấp" else "Chưa cấp · chạm để cấp"
        stMic.setTextColor(if (hasMicPerm()) green else gray)
    }

    /** Văn bản có dòng đầu in đậm. */
    private fun withTitle(title: String, body: String): CharSequence {
        val sp = android.text.SpannableString("$title\n$body")
        sp.setSpan(android.text.style.StyleSpan(Typeface.BOLD), 0, title.length, android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        return sp
    }

    private fun askNotifPermission() {
        if (!UpdateRemind.hasNotifPermission(this)) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 79)
    }

    private fun checkUpdate(auto: Boolean) {
        if (downloading || checking) return
        checking = true; checkErr = false
        refreshTopUpdate()
        stUpdate.text = "Đang kiểm tra…"; stUpdate.setTextColor(gray)
        val repo = prefs.getString("updRepo", DEFAULT_REPO) ?: DEFAULT_REPO
        val token = prefs.getString("updToken", "") ?: ""
        Thread {
            try {
                val cur = Updater.currentBuild(this)
                val info = Updater.fetchLatest(repo, token, cur)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    checking = false
                    if (downloading) { refreshTopUpdate(); return@runOnUiThread }
                    if (info.build > cur) {
                        pending = info
                        stNotes.text = withTitle("Có gì mới · build ${info.build}", info.notes.ifEmpty { "Bản phát hành này chưa có ghi chú thay đổi." })
                        stNotes.visibility = View.VISIBLE
                        stUpdate.text = "Có bản mới (build ${info.build}) · chạm để cập nhật"; stUpdate.setTextColor(blue)
                        refreshTopUpdate()
                    } else {
                        pending = null
                        stNotes.visibility = View.GONE
                        stUpdate.text = "Đã là bản mới nhất"; stUpdate.setTextColor(green)
                        refreshTopUpdate()
                        if (!auto) Toast.makeText(this, "Bạn đang dùng phiên bản mới nhất", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    checking = false; checkErr = true
                    stUpdate.text = e.message ?: "Lỗi kiểm tra"; stUpdate.setTextColor(0xFFFF3B30.toInt())
                    refreshTopUpdate()
                    if (!auto) Toast.makeText(this, e.message ?: "Không kiểm tra được bản cập nhật", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    /** Hộp thoại sắp xếp vị trí các nút trên thanh công cụ bàn phím (trừ bánh răng): giữ ≡ rồi kéo lên xuống, lưu ngay khi thả. */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    private fun showToolOrder() {
        val order = ArrayList(ToolOrder.parse(prefs.getString(ToolOrder.PREF, null)))
        val rowH = px(52)
        val area = FrameLayout(this)
        val views = HashMap<String, View>()
        fun save() { prefs.edit().putString(ToolOrder.PREF, ToolOrder.encode(order)).apply() }
        fun slotY(i: Int): Float = (i * rowH).toFloat()
        // đưa các hàng (trừ hàng đang kéo) về đúng ô của chúng, có hiệu ứng trượt
        fun settle(skip: String?) {
            order.forEachIndexed { i, id ->
                if (id != skip) views[id]?.animate()?.translationY(slotY(i))?.setDuration(140)?.start()
            }
        }
        for ((i, id) in order.toList().withIndex()) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(px(10), 0, 0, 0)
                background = rounded(bg, 10)
                translationY = slotY(i)
            }
            row.addView(ImageView(this).apply { setImageBitmap(Icons3D.render(ToolOrder.iconOf(id), px(28))) },
                LinearLayout.LayoutParams(px(28), px(28)))
            row.addView(TextView(this).apply {
                text = ToolOrder.nameOf(id); textSize = 16f; setTextColor(tx)
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = px(12) })
            val handle = TextView(this).apply {
                text = "≡"; textSize = 28f; gravity = Gravity.CENTER; setTextColor(gray)
            }
            row.addView(handle, LinearLayout.LayoutParams(px(60), ViewGroup.LayoutParams.MATCH_PARENT))
            var startRaw = 0f
            var startY = 0f
            handle.setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        startRaw = ev.rawY; startY = row.translationY
                        row.animate().cancel()
                        row.bringToFront()
                        row.translationZ = px(8).toFloat()
                        row.alpha = 0.92f
                        area.parent?.requestDisallowInterceptTouchEvent(true)   // không cho hộp thoại cuộn khi đang kéo
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val y = (startY + ev.rawY - startRaw).coerceIn(0f, slotY(order.size - 1))
                        row.translationY = y
                        val target = ((y + rowH / 2f) / rowH).toInt().coerceIn(0, order.size - 1)
                        val cur = order.indexOf(id)
                        if (target != cur) { order.removeAt(cur); order.add(target, id); settle(id) }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        row.animate().translationY(slotY(order.indexOf(id))).setDuration(140).start()
                        row.translationZ = 0f
                        row.alpha = 1f
                        save()
                        true
                    }
                    else -> false
                }
            }
            area.addView(row, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowH - px(6)))
            views[id] = row
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(8), px(16), px(0)) }
        box.addView(TextView(this).apply {
            text = "Giữ biểu tượng ≡ rồi kéo lên xuống để đổi vị trí. Nút bánh răng cài đặt luôn cố định ở góc phải."
            textSize = 13f; setTextColor(gray); setPadding(px(4), 0, px(4), px(10))
        })
        box.addView(area, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowH * order.size))
        val dlg = android.app.AlertDialog.Builder(this)
            .setTitle("Sắp xếp thanh công cụ")
            .setView(ScrollView(this).apply { addView(box) })
            .setNeutralButton("Mặc định", null)
            .setPositiveButton("Xong", null)
            .show()
        // gắn sau show() để nút "Mặc định" không tự đóng hộp thoại
        dlg.getButton(android.app.AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            order.clear(); order.addAll(ToolOrder.DEFAULT); settle(null); save()
        }
    }

    private fun abbrevCountText() = Abbrev.count(this).let { if (it == 0) "Chưa có" else "$it từ" }

    /** Hộp thoại danh sách từ viết tắt: chạm một mục để sửa / xoá, nút Thêm ở dưới. */
    private fun showAbbrevList() {
        val items = Abbrev.list(this)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(8), px(20), 0) }
        if (items.isEmpty()) box.addView(TextView(this).apply {
            text = "Chưa có từ viết tắt nào. Chạm Thêm để tạo, ví dụ: tn → Thái Nguyên."
            textSize = 15f; setTextColor(gray); setPadding(0, px(8), 0, px(8))
        })
        for ((k, v) in items) {
            val r = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, px(10), 0, px(10))
                setOnClickListener { showAbbrevEdit(k) }
            }
            r.addView(TextView(this).apply { text = k; textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(blue) })
            r.addView(TextView(this).apply {
                text = v.replace("\n", " ⏎ "); textSize = 15f; setTextColor(tx); maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            box.addView(r)
            box.addView(View(this).apply {
                setBackgroundColor(sep)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1)
            })
        }
        val sv = ScrollView(this).apply { addView(box) }
        android.app.AlertDialog.Builder(this)
            .setTitle("Từ viết tắt (${items.size})")
            .setView(sv)
            .setPositiveButton("Thêm") { _, _ -> showAbbrevEdit(null) }
            .setNegativeButton("Đóng", null)
            .show()
    }

    /** Thêm ([old] = null) hoặc sửa / xoá một từ viết tắt. */
    private fun showAbbrevEdit(old: String?) {
        val oldVal = old?.let { Abbrev.find(this, it) } ?: ""
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(22), px(10), px(22), 0) }
        val etKey = EditText(this).apply {
            hint = "Viết tắt (ví dụ: tn)"; setText(old ?: ""); setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            filters = arrayOf(android.text.InputFilter.LengthFilter(Abbrev.MAX_KEY))
        }
        val etVal = EditText(this).apply {
            hint = "Nội dung đầy đủ (ví dụ: Thái Nguyên)"; setText(oldVal)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2; maxLines = 6
            filters = arrayOf(android.text.InputFilter.LengthFilter(Abbrev.MAX_VALUE))
        }
        box.addView(etKey); box.addView(etVal)
        val b = android.app.AlertDialog.Builder(this)
            .setTitle(if (old == null) "Thêm từ viết tắt" else "Sửa từ viết tắt")
            .setView(box)
            .setPositiveButton("Lưu", null)
            .setNegativeButton("Huỷ") { _, _ -> showAbbrevList() }
        if (old != null) b.setNeutralButton("Xoá") { _, _ ->
            Abbrev.remove(this, old); stAbbrev.text = abbrevCountText(); showAbbrevList()
        }
        val dlg = b.create()
        dlg.setOnCancelListener { showAbbrevList() }
        dlg.show()
        // giữ hộp thoại khi nhập sai để người dùng sửa tiếp
        dlg.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val err = Abbrev.put(this, old, etKey.text.toString(), etVal.text.toString())
            if (err != null) Toast.makeText(this, err, Toast.LENGTH_LONG).show()
            else { stAbbrev.text = abbrevCountText(); dlg.dismiss(); showAbbrevList() }
        }
    }

    private fun pickTrMode() {
        val cur = prefs.getInt("trMode", 0).coerceIn(0, 2)
        android.app.AlertDialog.Builder(this)
            .setTitle("Chiều dịch")
            .setSingleChoiceItems(arrayOf("Tự động (Việt ⇄ ngoại ngữ)", "Ngôn ngữ khác → Tiếng Việt", "Tiếng Việt → ngoại ngữ"), cur) { dlg, i ->
                prefs.edit().putInt("trMode", i).apply()
                stTrMode.text = Translator.modeNames[i]
                dlg.dismiss()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun pickVoiceSource() {
        val list = VoiceSources.list(this)
        val cur = list.indexOfFirst { it.id == VoiceSources.selected(this) }.coerceAtLeast(0)
        android.app.AlertDialog.Builder(this)
            .setTitle("Nguồn nhận diện giọng nói")
            .setSingleChoiceItems(list.map { it.name }.toTypedArray(), cur) { dlg, i ->
                prefs.edit().putString("voiceSrc", list[i].id).apply()
                stVoice.text = list[i].name
                dlg.dismiss()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun downloadOffline() {
        val tags = arrayOf("vi-VN", "en-US")
        android.app.AlertDialog.Builder(this)
            .setTitle("Tải gói nhận diện ngoại tuyến")
            .setItems(arrayOf("Tiếng Việt", "English (US)", "Mở cài đặt giọng nói của máy")) { _, i ->
                if (i == 2) openVoiceSettings()
                else if (!hasMicPerm()) {
                    Toast.makeText(this, "Hãy cấp quyền micro rồi chạm lại.", Toast.LENGTH_LONG).show()
                    requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 78)
                } else VoiceSources.download(this, tags[i], { msg -> stOffline.text = msg }) { openVoiceSettings() }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun openVoiceSettings() {
        val tries = listOf(
            Intent().setClassName("com.google.android.googlequicksearchbox", "com.google.android.voicesearch.greco3.languagepack.InstallActivity"),
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (t in tries) try { startActivity(t); return } catch (e: Exception) { }
    }

    private fun pickTrLang() {
        val names = Translator.langs.map { it.name }.toTypedArray()
        val curCode = prefs.getString("trLang", "en") ?: "en"
        val cur = Translator.langs.indexOfFirst { it.code == curCode }.coerceAtLeast(0)
        android.app.AlertDialog.Builder(this)
            .setTitle("Dịch Việt ⇄ …")
            .setSingleChoiceItems(names, cur) { dlg, i ->
                prefs.edit().putString("trLang", Translator.langs[i].code).apply()
                stTr.text = Translator.langs[i].name
                dlg.dismiss()
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun showInstallProblem(p: Updater.Problem, f: File) {
        val b = android.app.AlertDialog.Builder(this).setTitle("Chưa cài đè được").setMessage(p.msg)
        if (p.signature) {
            b.setPositiveButton("Lưu APK, rồi mở thông tin app") { _, _ ->
                if (saveApk(f)) try {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                } catch (e: Exception) { }
            }
            b.setNeutralButton("Chỉ lưu APK") { _, _ -> saveApk(f) }
        }
        b.setNegativeButton("Đóng", null).show()
    }

    /** Lưu APK vào Tải xuống để còn file cài sau khi gỡ app (gỡ app sẽ xoá bộ nhớ đệm). */
    private fun saveApk(f: File, name: String = "VietKey-update.apk"): Boolean {
        if (Build.VERSION.SDK_INT < 29) {
            Toast.makeText(this, "Android cũ: hãy tải file APK từ trang phát hành GitHub để cài sau khi gỡ.", Toast.LENGTH_LONG).show()
            return true
        }
        return try {
            val v = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)
            if (uri == null) throw Exception("insert")
            contentResolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } }
            Toast.makeText(this, "Đã lưu $name vào Tải xuống. Gỡ app xong, mở file đó để cài.", Toast.LENGTH_LONG).show()
            true
        } catch (e: Exception) {
            Toast.makeText(this, "Không lưu được APK.", Toast.LENGTH_LONG).show()
            false
        }
    }

    @Volatile private var downloading = false
    @Volatile private var installing = false
    private var dlPct = -1

    // ===== Chip trạng thái phiên bản ở góc phải thanh tiêu đề =====
    // Luôn hiện chữ "Phiên bản mới nhất": MỜ khi không có bản cập nhật; sáng lên thành viên thuốc xanh khi có bản mới.
    // Chạm: kiểm tra cập nhật (nếu đã có bản mới thì tải và cài ngay).
    private var topUpd: LinearLayout? = null
    private lateinit var topUpdIcon: TextView
    private lateinit var topUpdTitle: TextView
    private var pulse: android.animation.ObjectAnimator? = null
    private var spin: android.animation.ObjectAnimator? = null
    @Volatile private var checking = false
    private var checkErr = false

    private fun buildUpdatePill(): LinearLayout {
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(px(4), px(4), px(11), px(4))
            background = chipIdleBg()
            isClickable = true
            // phóng to khi nhấp nhô: lấy mép phải làm tâm để chip nở sang trái, không bị lẹm ra ngoài màn hình
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> v.pivotX = v.width.toFloat(); v.pivotY = v.height / 2f }
            setOnClickListener {
                val p = pending
                when {
                    downloading || installing || checking -> {}
                    p != null -> doUpdate(p)
                    else -> checkUpdate(false)
                }
            }
        }
        topUpdIcon = TextView(this).apply {
            text = "✓"; textSize = 13f; setTypeface(null, Typeface.BOLD); setTextColor(gray)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (dark) 0x26FFFFFF else 0x14000000) }
        }
        pill.addView(topUpdIcon, LinearLayout.LayoutParams(px(26), px(26)))
        topUpdTitle = TextView(this).apply {
            text = "Phiên bản\nmới nhất"; textSize = 10.5f; setTypeface(null, Typeface.BOLD); setTextColor(gray)
            includeFontPadding = false; maxLines = 2
            setLineSpacing(0f, 0.95f)
            setPadding(px(7), 0, 0, 0)
        }
        pill.addView(topUpdTitle)
        topUpd = pill
        return pill
    }

    private fun chipIdleBg() = rounded(if (dark) 0x14FFFFFF else 0x0D000000, 18)

    private fun chipBlueBg() = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(0xFF38A1FF.toInt(), 0xFF0062E0.toInt()))
        .apply { cornerRadius = px(18).toFloat() }

    private fun setPulse(on: Boolean) {
        val b = topUpd ?: return
        if (on) {
            if (pulse == null) pulse = android.animation.ObjectAnimator.ofPropertyValuesHolder(
                b,
                android.animation.PropertyValuesHolder.ofFloat("scaleX", 1f, 1.04f),
                android.animation.PropertyValuesHolder.ofFloat("scaleY", 1f, 1.04f)
            ).apply {
                duration = 900; repeatCount = android.animation.ValueAnimator.INFINITE
                repeatMode = android.animation.ValueAnimator.REVERSE; start()
            }
        } else {
            pulse?.cancel(); pulse = null
            b.scaleX = 1f; b.scaleY = 1f
        }
    }

    /** Biểu tượng xoay khi đang kiểm tra cập nhật. */
    private fun setSpin(on: Boolean) {
        if (on) {
            if (spin == null) spin = android.animation.ObjectAnimator.ofFloat(topUpdIcon, "rotation", 0f, 360f).apply {
                duration = 900; repeatCount = android.animation.ValueAnimator.INFINITE
                interpolator = android.view.animation.LinearInterpolator(); start()
            }
        } else {
            spin?.cancel(); spin = null
            topUpdIcon.rotation = 0f
        }
    }

    /** Đổi hình dạng chip theo trạng thái: mới nhất (mờ) / đang kiểm tra / có bản mới / đang tải / đang cài. */
    private fun refreshTopUpdate() {
        val b = topUpd ?: return
        val p = pending
        sysDot?.visibility = if (p != null) View.VISIBLE else View.GONE
        fun lit(icon: String, t: String, a: Float = 1f) {
            b.background = chipBlueBg(); b.alpha = a
            topUpdIcon.text = icon; topUpdIcon.setTextColor(Color.WHITE)
            topUpdIcon.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x33FFFFFF) }
            topUpdTitle.text = t; topUpdTitle.setTextColor(Color.WHITE)
        }
        fun dim(icon: String, t: String, a: Float) {
            b.background = chipIdleBg(); b.alpha = a
            topUpdIcon.text = icon; topUpdIcon.setTextColor(gray)
            topUpdIcon.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (dark) 0x26FFFFFF else 0x14000000) }
            topUpdTitle.text = t; topUpdTitle.setTextColor(gray)
        }
        b.visibility = View.VISIBLE
        setSpin(checking && !downloading && !installing)
        when {
            installing -> { lit("…", "Đang cài\nchờ chút", 0.9f); setPulse(false) }
            downloading -> { lit("↓", "Đang tải\n" + (if (dlPct >= 0) "$dlPct%" else "…"), 0.9f); setPulse(false) }
            p != null -> { lit("↑", "Phiên bản\nmới nhất"); setPulse(true) }
            checking -> { dim("↻", "Đang kiểm\ntra…", 0.75f); setPulse(false) }
            checkErr -> { dim("↻", "Không kiểm\ntra được", 0.6f); setPulse(false) }
            else -> { dim("✓", "Phiên bản\nmới nhất", 0.45f); setPulse(false) }   // mờ: đang là bản mới nhất
        }
    }

    private fun doUpdate(info: Updater.Info) {
        if (!packageManager.canRequestPackageInstalls()) {
            Toast.makeText(this, "Hãy cho phép VietKey cài ứng dụng, rồi chạm Cập nhật lại.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        val repo = prefs.getString("updRepo", DEFAULT_REPO) ?: DEFAULT_REPO
        val token = prefs.getString("updToken", "") ?: ""
        if (downloading) return
        downloading = true; dlPct = 0
        stUpdate.setTextColor(gray)
        stUpdate.text = "Đang tải… 0%"
        stWave.reset(); stWave.visibility = View.VISIBLE; stWave.setProgress(0)
        refreshTopUpdate()
        Thread {
            try {
                val f = Updater.download(this, repo, token, info) { p ->
                    runOnUiThread { dlPct = p; stUpdate.text = "Đang tải… $p%"; stWave.setProgress(p); refreshTopUpdate() }
                }
                val problem = Updater.precheck(this, f)
                if (problem != null) {
                    runOnUiThread {
                        downloading = false; dlPct = -1
                        stWave.visibility = View.GONE
                        stUpdate.text = "Chưa cài đè được"; stUpdate.setTextColor(0xFFFF3B30.toInt())
                        refreshTopUpdate()
                        showInstallProblem(problem, f)
                    }
                    return@Thread
                }
                installing = true
                runOnUiThread { stWave.setProgress(100); stUpdate.text = "Đang cài đặt…"; refreshTopUpdate() }
                Updater.install(this, f)
            } catch (e: Exception) {
                runOnUiThread {
                    downloading = false; installing = false; dlPct = -1
                    stWave.visibility = View.GONE
                    stUpdate.text = e.message ?: "Lỗi tải bản cập nhật"; stUpdate.setTextColor(0xFFFF3B30.toInt())
                    refreshTopUpdate()
                }
            }
        }.start()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // giao diện tối / sáng của màn Cài đặt (cả hộp thoại): đặt trước khi dựng màn hình
        setTheme(if (dark) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar)
        super.onCreate(savedInstanceState)
        actionBar?.hide()
        window.statusBarColor = cardBg
        if (!dark) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        // Bản cũ để mặc định kho sai (loveuhp/VietKBoard) nên OTA không tìm thấy bản phát hành.
        if (prefs.getString("updRepo", null)?.trim().equals("loveuhp/VietKBoard", ignoreCase = true)) {
            prefs.edit().remove("updRepo").apply()
        }

        if (savedInstanceState == null && UpdateRemind.enabled(this) && !prefs.getBoolean("askedNotif", false)) {
            prefs.edit().putBoolean("askedNotif", true).apply()
            askNotifPermission()
        }

        // 4 trang tương ứng 4 tab; "root" luôn trỏ tới trang đang được dựng
        fun newPage() = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(0, px(14), 0, px(104))   // chừa chỗ cho thanh tab nổi ở đáy
        }
        val pages = List(4) { newPage() }
        var root: LinearLayout = pages[0]

        // thanh tiêu đề CỐ ĐỊNH (không cuộn): logo + tên app + nút Cập nhật khi có bản mới
        val barRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(px(16), px(10), px(18), px(4))
        }
        // logo vuông bo góc như ngoài launcher: tự vẽ nền + biểu tượng (không dùng mặt nạ của máy, nên máy nào cũng giống nhau)
        val logo = FrameLayout(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.RECTANGLE; cornerRadius = px(11).toFloat(); setColor(0xFF0A5FE0.toInt()) }
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            clipToOutline = true
            elevation = px(3).toFloat()
            // canvas biểu tượng 108dp chỉ hiện vùng giữa 72dp -> phóng 1,5 lần cho khớp launcher
            for (res in intArrayOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
                addView(ImageView(this@MainActivity).apply {
                    setImageDrawable(resources.getDrawable(res, theme))
                    scaleType = ImageView.ScaleType.FIT_XY
                    scaleX = 1.5f; scaleY = 1.5f
                }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
            setOnClickListener {
                val on = !notesOn
                prefs.edit().putBoolean("notesOn", on).apply()
                for (n in notes) n.visibility = if (on) View.VISIBLE else View.GONE
                Toast.makeText(this@MainActivity, if (on) "Đã hiện chú thích" else "Đã ẩn chú thích (chạm logo để hiện lại)", Toast.LENGTH_SHORT).show()
            }
        }
        barRow.addView(logo, LinearLayout.LayoutParams(px(46), px(46)))
        val ht = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(12), 0, px(8), 0) }
        ht.addView(TextView(this).apply {
            text = "VietKey by HuyArs"; textSize = 17.5f; setTypeface(null, Typeface.BOLD); setTextColor(tx)
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        })
        ht.addView(TextView(this).apply {
            text = "Bàn phím tiếng Việt · Telex / VNI"; textSize = 12.5f; setTextColor(gray)
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        })
        barRow.addView(ht, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        barRow.addView(buildUpdatePill(), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(cardBg, 0)
            elevation = px(3).toFloat()
        }
        bar.addView(barRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        // tên tác giả: cố định ngay dưới logo, không cuộn theo nội dung
        bar.addView(TextView(this).apply {
            text = "Tác giả: Trần Huy (HuyArs 098 2324 000)"
            textSize = 13.5f; setTypeface(null, Typeface.BOLD); setTextColor(gray)
            setPadding(px(18), px(2), px(16), px(10))
        })

        // thiết lập
        stEnable = status(); stSelect = status()
        root.addView(label("THIẾT LẬP"))
        root.addView(card(
            row("Bật bàn phím VietKey", stEnable) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) },
            row("Chọn VietKey để gõ", stSelect) {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }
        ))
        root.addView(footer("Bước 1: bật VietKey trong danh sách. Bước 2: chọn VietKey làm bàn phím đang dùng."))

        // ===== các nhóm thu gọn được: chạm thanh xanh để mở / đóng =====
        var tgt: LinearLayout = root
        fun openGroup(title: String, key: String, defOpen: Boolean) {
            val (_, b) = group(title, key, true)
            b.visibility = View.VISIBLE   // mỗi nhóm nay là một tab: luôn mở, không còn thanh xanh thu gọn
            root.addView(b); tgt = b
        }
        openGroup("Gõ chữ", "typing", true)

        // ngôn ngữ
        tgt.addView(label("NGÔN NGỮ BÀN PHÍM"))
        tgt.addView(card(segmented(listOf("Tiếng Việt", "English (US)"), if (prefs.getString("lang", "vi") == "vi") 0 else 1) {
            prefs.edit().putString("lang", if (it == 0) "vi" else "en").apply()
        }))
        tgt.addView(footer("Cũng có thể đổi nhanh trong menu bàn phím (bánh răng hoặc giữ quả địa cầu)."))

        // kiểu gõ
        tgt.addView(label("KIỂU GÕ TIẾNG VIỆT"))
        tgt.addView(card(
            segmented(listOf("Telex", "VNI"), if (prefs.getString("method", "telex") == "telex") 0 else 1) {
                prefs.edit().putString("method", if (it == 0) "telex" else "vni").apply()
            },
            switchRow("Telex mới: đặt dấu kiểu mới (hoà, thuý)", prefs.getBoolean("toneNew", true)) { prefs.edit().putBoolean("toneNew", it).apply() },
            switchRow("Gõ tiếng Việt ở mọi ô", prefs.getBoolean("viAnyField", false), "Bật nếu một app (như ô tìm kiếm Shopee) không gõ được dấu") { prefs.edit().putBoolean("viAnyField", it).apply() }
        ))
        tgt.addView(footer("Telex: aa â, aw ă, ow ơ, dd đ, s f r x j dấu; w đứng một mình ra ư, bấm w lần nữa ra w. VNI: dùng phím số 1-9. Dấu gõ ở cuối từ vẫn tự đặt đúng nguyên âm. Tắt tuỳ chọn mới thì đặt dấu kiểu cũ (hòa, thúy)."))

        // tự sửa lỗi gõ nhầm
        tgt.addView(label("TỰ SỬA LỖI GÕ NHẦM"))
        tgt.addView(card(
            switchRow("Trả lại chữ gốc khi gõ nhầm", prefs.getBoolean("fixVi", true), "Ví dụ từ tiếng Anh gõ bằng Telex") { prefs.edit().putBoolean("fixVi", it).apply() },
            switchRow("English: tự sửa lỗi chính tả", prefs.getBoolean("fixEn", true), "Ví dụ teh thành the, dont thành don't") { prefs.edit().putBoolean("fixEn", it).apply() }
        ))
        tgt.addView(footer("Tiếng Việt: khi bấm dấu cách mà chữ vừa gõ không phải âm tiết tiếng Việt (ví dụ gõ từ tiếng Anh bằng Telex), bàn phím trả lại đúng chữ đã gõ. English: chỉ sửa danh sách lỗi gõ sai phổ biến, không đoán chữ khác. Tắt công tắc nếu bạn muốn giữ nguyên mọi thứ mình gõ."))

        // gợi ý từ
        tgt.addView(label("GỢI Ý TỪ"))
        tgt.addView(card(
            switchRow("Gợi ý tiếng Việt", prefs.getBoolean("predVi", true)) { prefs.edit().putBoolean("predVi", it).apply() },
            switchRow("Gợi ý English", prefs.getBoolean("predEn", true)) { prefs.edit().putBoolean("predEn", it).apply() },
            switchRow("Vuốt lên phím để chọn từ", prefs.getBoolean("flick", true), "Kiểu BlackBerry") { prefs.edit().putBoolean("flick", it).apply() },
            switchRow("Gợi ý English khi gõ tiếng Việt", prefs.getBoolean("mixEn", true), "Vài từ English bạn hay viết, vuốt lên để chọn") { prefs.edit().putBoolean("mixEn", it).apply() },
            switchRow("Gợi ý email, SĐT, tên đăng nhập", prefs.getBoolean("predPersonal", true), "Chỉ gợi ý những mục bạn hay gõ") { prefs.edit().putBoolean("predPersonal", it).apply() }
        ))
        tgt.addView(footer("Bàn phím luôn học các từ và câu bạn hay dùng, chỉ lưu trên máy, không học ở ô mật khẩu, email, địa chỉ web và tab ẩn danh. Email, số điện thoại di động, tên đăng nhập và tên riêng / địa danh / thương hiệu bạn hay gõ cũng được tự nhớ để gợi ý (hiện đủ nội dung trên dải gợi ý); không bao giờ nhớ mật khẩu hay dãy số dài như số tài khoản, số thẻ, và không nhớ ở ô mật khẩu, tab ẩn danh, app ngân hàng. Vuốt lên chọn từ: tối đa 6 từ tiên đoán hiện trên phím chữ sẽ gõ tiếp theo, vuốt phím đó lên để chèn cả từ kèm dấu cách. Tắt gợi ý từ thì dải gợi ý phía trên bàn phím cũng tự ẩn, bật lại thì dải hiện ra (làm được cả trong menu bánh răng)."))

        // từ viết tắt
        stAbbrev = status().apply { text = abbrevCountText() }
        tgt.addView(label("TỪ VIẾT TẮT"))
        tgt.addView(card(
            switchRow("Tự thay từ viết tắt", prefs.getBoolean("abbrevOn", true), "Thay khi bấm dấu cách hoặc xuống dòng") { prefs.edit().putBoolean("abbrevOn", it).apply() },
            row("Tạo và quản lý từ viết tắt", stAbbrev) { showAbbrevList() }
        ))
        tgt.addView(footer("Tự tạo từ viết tắt của riêng bạn, ví dụ \"tn\" thành \"Thái Nguyên\", \"stk\" thành số tài khoản hay dùng, \"cx\" thành cả câu chào. Gõ từ viết tắt rồi bấm dấu cách (hoặc xuống dòng) là bàn phím thay bằng nội dung đầy đủ. Không phân biệt hoa thường; gõ viết hoa chữ đầu thì nội dung cũng viết hoa chữ đầu. Từ viết tắt chỉ gồm chữ và số, không khoảng trắng. Không thay ở ô mật khẩu, email, địa chỉ web. Có trong file sao lưu; lưu trên máy, không gửi đi đâu."))

        root = pages[1]
        openGroup("Giao diện bàn phím", "look", false)

        // giao diện bàn phím
        tgt.addView(label("GIAO DIỆN BÀN PHÍM"))
        tgt.addView(card(
            switchRow("Hiện phím emoji", prefs.getBoolean("emojiKey", true)) { prefs.edit().putBoolean("emojiKey", it).apply() },
            switchRow("Hiện biểu tượng cài đặt (bánh răng)", prefs.getBoolean("gear", true)) { prefs.edit().putBoolean("gear", it).apply() },
            switchRow("Hiện hàng phím số riêng", prefs.getBoolean("numRow", false)) { prefs.edit().putBoolean("numRow", it).apply() },
            switchRow("Hiện dấu , và . cạnh phím cách", prefs.getBoolean("punct", false)) { prefs.edit().putBoolean("punct", it).apply() },
            switchRow("Vuốt phím cách để đổi ngôn ngữ", prefs.getBoolean("swipeLang", false), "Khi hiện dấu , và . thì ẩn phím địa cầu") { prefs.edit().putBoolean("swipeLang", it).apply() },
            sliderRow("Chiều cao phím", "keyScale", 80, 130, 100),
            sliderRow("Tốc độ hiệu ứng phím nổi", "popSpeed", 0, 100, 70),
            switchRow("Chống chạm nhầm phím", prefs.getBoolean("touchAssist", true), "Bù lệch ngón cái; phím chỉ đổi khi ngón ra hẳn khỏi phím") { prefs.edit().putBoolean("touchAssist", it).apply() },
            switchRow("Giữ phím chữ ra ký tự phụ", prefs.getBoolean("altKeys", true)) { prefs.edit().putBoolean("altKeys", it).apply() },
            switchRow("Vuốt trái để xoá chữ", prefs.getBoolean("swipeDel", true), "Vuốt từ bất kỳ đâu trên phím") { prefs.edit().putBoolean("swipeDel", it).apply() },
            switchRow("Vuốt xuống để hạ bàn phím", prefs.getBoolean("swipeDown", true), "Vuốt từ bất kỳ đâu trên phím") { prefs.edit().putBoolean("swipeDown", it).apply() }
        ))
        tgt.addView(footer("Tốc độ hiệu ứng phím nổi: 0% là hiện và tắt ngay, không hiệu ứng; từ 1% trở lên, số càng lớn bong bóng phóng to và thu lại càng nhanh."))
        tgt.addView(label("CHẾ ĐỘ MỘT TAY"))
        tgt.addView(card(segmented(listOf("Tắt", "Sát trái", "Sát phải"), prefs.getInt("oneHand", 0).coerceIn(0, 2)) {
            prefs.edit().putInt("oneHand", it).apply()
        }))
        tgt.addView(footer("Thu hẹp phím về một bên khi cầm dọc. Trên bàn phím: nút mũi tên để đổi bên, nút hai mũi tên để mở rộng lại; bật nhanh trong menu bánh răng. Tìm emoji tiếng Việt: mở bảng emoji rồi chạm 🔍 ở hàng dưới."))
        tgt.addView(label("VỊ TRÍ BÀN PHÍM"))
        tgt.addView(card(
            sliderRow("Nâng bàn phím lên", "lift", 0, 100, 0)
        ))
        tgt.addView(footer("Dành cho người ngón cái ngắn: nâng cả bàn phím lên cao, chừa một dải trống bên dưới (0% = sát đáy màn hình, 100% = nâng cao nhất). Cũng chỉnh nhanh được ngay trên bàn phím: chạm bánh răng (hoặc giữ quả địa cầu) rồi chạm nút ▲ để nâng, ▼ để hạ. Không áp dụng khi xoay ngang."))
        tgt.addView(footer("Phím quả địa cầu (cạnh phím 123) đổi nhanh Việt/English. Giữ quả địa cầu để mở menu cài đặt, kể cả khi đã ẩn bánh răng."))

        // bàn phím tách đôi
        tgt.addView(label("BÀN PHÍM TÁCH ĐÔI"))
        tgt.addView(card(
            segmented(listOf("Tắt", "Tự động", "Luôn bật"), prefs.getInt("splitMode", 1).coerceIn(0, 2)) {
                prefs.edit().putInt("splitMode", it).apply()
            },
            switchRow("Lặp lại phím ở xa (như iPad)", prefs.getBoolean("splitDup2", false)) { prefs.edit().putBoolean("splitDup2", it).apply() },
            sliderRow("Độ rộng mỗi nửa", "splitW", 30, 48, 40)
        ))
        tgt.addView(footer("Tự động: tách đôi khi xoay ngang hoặc khi dùng điện thoại gập ở màn hình lớn (mở ra). Mỗi nửa là một khối phím đều nằm sát một cạnh (trái: qwert, asdfg, zxcv; phải: yuiop, hjkl, bnm); phím cách tách làm hai. \"Lặp lại phím ở xa\" hiện thêm một phím mờ sát giữa (nửa trái và nửa phải có thêm phím sát giữa của nửa kia), mặc định tắt vì làm phím nhỏ đi để không phải với ngón qua bên kia. Chạm vào khoảng trống giữa hai nửa sẽ không gõ gì. Bảng emoji và bảng ghi tạm vẫn rộng toàn màn hình."))

        // lề hai bên khi xoay ngang / tách đôi
        tgt.addView(label("LỀ HAI BÊN (XOAY NGANG / TÁCH ĐÔI)"))
        tgt.addView(card(
            sliderRow("Lề trái", "edgeL", 0, 60, 0, " dp"),
            sliderRow("Lề phải", "edgeR", 0, 60, 0, " dp")
        ))
        tgt.addView(footer("Chừa thêm khoảng trống ở mép trái / phải bàn phím khi xoay ngang hoặc khi tách đôi, để các phím sát mép không bị cấn viền cong, ngón tay cầm máy hay thanh cử chỉ. Chỉnh riêng từng bên (ví dụ chỉ tăng bên tay hay cầm máy). 0 là sát mép như cũ. Khi tách đôi, mỗi nửa bàn phím dịch vào theo lề đã chọn và phím thu nhỏ vừa đủ. Thanh trượt áp dụng ở lần mở bàn phím kế tiếp."))

        // kiểu giao diện phím (gồm độ trong suốt nền phím)
        tgt.addView(label("KIỂU GIAO DIỆN PHÍM"))
        tgt.addView(card(
            segmented(listOf("Cổ điển", "iOS 28"), prefs.getInt("uiStyle", 0).coerceIn(0, 1)) { applyUiStyle(it) },
            sliderRow("Độ trong suốt nền phím", "bgTrans", 0, 80, 0),
            sliderRow("Độ bo góc phím", "keyRad", 0, 20, 5, " dp"),
            switchRow("Viền bóng dưới phím", prefs.getBoolean("keyShadow", true)) { prefs.edit().putBoolean("keyShadow", it).apply() }
        ))
        tgt.addView(footer("iOS 28: nền xám nhạt, mọi phím (cả shift, xoá, 123, return) cùng màu trắng, góc phím bo lớn, gần như không bóng. Màu bàn phím tự đổi sáng/tối theo máy. Nền trong suốt sẽ lộ ứng dụng phía sau, mức hiển thị tuỳ máy."))

        tgt.addView(footer("Bảng emoji dùng bộ emoji có sẵn của máy, có đủ 8 nhóm kể cả nhóm CỜ. Emoji quá mới mà máy chưa vẽ được sẽ tự ẩn; cập nhật Android để có thêm emoji."))

        root = pages[2]
        openGroup("Giọng nói, tiện ích & ghi tạm", "tools", false)

        // giọng nói
        stMic = status()
        stVoice = status().apply { maxWidth = px(180); gravity = Gravity.END; text = VoiceSources.nameOf(this@MainActivity, VoiceSources.selected(this@MainActivity)) }
        stOffline = status().apply { maxWidth = px(140); gravity = Gravity.END }
        tgt.addView(label("NHẬN DIỆN GIỌNG NÓI"))
        tgt.addView(card(
            switchRow("Phím Mic ở bàn phím", prefs.getBoolean("micRow", true), "Giữ phím để gõ dấu ,") { prefs.edit().putBoolean("micRow", it).apply() },
            switchRow("Hiện nút micro trên thanh công cụ", prefs.getBoolean("micOn", true)) { prefs.edit().putBoolean("micOn", it).apply() },
            switchRow("Tự thêm dấu chấm, phẩy khi nói", prefs.getBoolean("voiceAuto", true), "Theo ngữ cảnh câu nói") { prefs.edit().putBoolean("voiceAuto", it).apply() },
            switchRow("Nút Gửi khi ghi âm", prefs.getBoolean("voiceSendBtn", true), "Tắt thì nút Sửa thế vào chỗ nút Gửi") { prefs.edit().putBoolean("voiceSendBtn", it).apply() },
            row("Nguồn nhận diện", stVoice) { pickVoiceSource() },
            row("Tải gói Google ngoại tuyến", stOffline) { downloadOffline() },
            row("Quyền micro", stMic) {
                if (!hasMicPerm()) requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO), 78)
            }
        ))
        tgt.addView(footer("Chạm phím Mic ở hàng dưới hoặc biểu tượng micro trên thanh công cụ rồi nói. Giữ phím Mic hàng dưới để nổi dấu , và nhả tay để gõ. Trên màn ghi âm: nút tròn ở giữa để tạm dừng rồi nói tiếp, nút Gửi để chèn chữ và gửi ngay, dấu X để tắt, nút Sửa để dừng ghi âm và về bàn phím sửa chữ. Dấu câu: bàn phím tự thêm phẩy trước các từ nối (nhưng, tuy nhiên, vì vậy...), chấm hoặc chấm hỏi cuối câu. Gửi tin: Zalo, Messenger... có thể không nhận phím gửi của bàn phím; khi đó hãy bật \"nhấn Enter để gửi\" trong app chat nếu có, nút Gửi sẽ gửi phím Enter. Sóng âm chỉ chạy khi đang nói. Nút Xóa (bên phải nút micro) xoá hết chữ trong ô nhập rồi tạm dừng, bấm nút micro để ghi âm lại. Nguồn nhận diện: mặc định của máy, Google ngoại tuyến (Android 12 trở lên, không cần mạng sau khi tải gói) hoặc dịch vụ giọng nói khác đã cài. Tải gói trong app cần Android 13 trở lên; máy cũ hơn sẽ mở phần cài đặt giọng nói để tải tay. Tiếng Việt ngoại tuyến có hay không tuỳ máy và phiên bản dịch vụ Google. Ngôn ngữ nhận diện theo ngôn ngữ bàn phím Việt/English."))

        // dịch trực tiếp
        stTr = status()
        stTrMode = status().apply { text = Translator.modeNames[prefs.getInt("trMode", 0).coerceIn(0, 2)] }
        stTr.text = Translator.nameOf(prefs.getString("trLang", "en") ?: "en")
        tgt.addView(label("TIỆN ÍCH BỔ SUNG"))
        tgt.addView(card(
            switchRow("Gom tiện ích vào nút ⊞", prefs.getBoolean("toolHub", true), "Chỉ để Bảng ghi tạm và Micro ngoài thanh") { prefs.edit().putBoolean("toolHub", it).apply() },
            row("Sắp xếp thanh công cụ") { showToolOrder() },
            switchRow("Nút quét mã QR", prefs.getBoolean("qrKey", true), "Trên thanh công cụ") { prefs.edit().putBoolean("qrKey", it).apply() },
            switchRow("Tự nhận QR trong ảnh chụp màn hình", prefs.getBoolean("qrShot", true), "Hiện nút Quét QR khi có mã") { prefs.edit().putBoolean("qrShot", it).apply() },
            switchRow("Nút mở app ngân hàng sau khi quét QR", prefs.getBoolean("qrPay", true), "Dùng dịch vụ deeplink dl.vietqr.io, cần mạng") { prefs.edit().putBoolean("qrPay", it).apply() },
            switchRow("Nút tính trả góp", prefs.getBoolean("loanKey", true), "Trên thanh công cụ") { prefs.edit().putBoolean("loanKey", it).apply() },
            switchRow("Nút tìm kiếm Google (G)", prefs.getBoolean("gmKey", true), "Trên thanh công cụ") { prefs.edit().putBoolean("gmKey", it).apply() },
            switchRow("Tự chuyển sang bàn số", prefs.getBoolean("autoNum", true), "Theo gợi ý của ô: ngày sinh, OTP, số tiền...") { prefs.edit().putBoolean("autoNum", it).apply() },
            switchRow("Bàn số riêng cho ô PIN", prefs.getBoolean("pinPad", true), "Phím lớn 1-9, 0, xoá, Xong cho PIN / mã số") { prefs.edit().putBoolean("pinPad", it).apply() }
        ))
        tgt.addView(footer("Sắp xếp thanh công cụ: giữ biểu tượng ≡ rồi kéo lên xuống để đổi vị trí các nút (ghi tạm, micro, dịch, Google, trả góp, QR); nút bánh răng cài đặt luôn nằm cố định ở góc phải. Thứ tự được lưu ngay và có trong file sao lưu.\n\nTự nhận QR trong ảnh chụp: khi bạn chụp màn hình (ví dụ mã QR nhận được qua Zalo), bàn phím kiểm tra ảnh ngay trên máy; nếu có mã QR thì hiện nút \"Quét QR\" trên thanh công cụ, chạm vào là ra thông tin chuyển khoản hoặc nội dung mã, không cần mở máy ảnh. Tính năng này dùng chung với \"Tự lưu ảnh chụp màn hình vào bảng ghi tạm\" nên cần bật mục đó và cấp quyền ảnh. Ảnh không gửi đi đâu.\n\nQuét QR chuyển khoản (VietQR): hiện ngân hàng, số tài khoản, tên, số tiền, nội dung. Nút \"Mở app ngân hàng để chuyển khoản\" mở app ngân hàng bạn chọn (lần đầu chọn một lần) và điền sẵn thông tin qua dịch vụ deeplink của VietQR; cần mạng và chỉ một số app hỗ trợ tự điền. Tắt công tắc trên nếu không muốn gửi thông tin qua dịch vụ này.\n\nTrả góp: chạm biểu tượng máy tính % trên thanh công cụ, nhập giá xe, trả trước, lãi suất, số tháng rồi bấm Chèn để đưa kết quả vào tin nhắn. Nút \"Máy tính ⇄\" chuyển sang máy tính cơ bản; nút Lịch sử xem lại các phép tính để đối soát (chạm một dòng để dùng lại kết quả). Lịch sử chỉ lưu tạm trong bộ nhớ, không lưu lâu dài.\n\nTìm kiếm Google: chạm biểu tượng chữ G trên thanh công cụ, gõ từ khoá vào ô tìm (có gợi ý Google ngay bên dưới, chạm gợi ý là tìm luôn). Chạm chip bên trái ô nhập để đổi công cụ: app Google, Chrome, YouTube hoặc Google Maps. Máy chưa cài app thì tự mở bằng trình duyệt. Không cần khoá API.\n\nBàn số tự động: ô số, điện thoại và ngày giờ luôn mở bàn số. Với ô chữ thường, bàn phím đọc gợi ý của ô (ví dụ \"Ngày sinh\", \"Mã OTP\", \"Số tiền\", \"CCCD\") và mở bàn số nếu thấy chỉ cần nhập số; ô nhiều dòng, mật khẩu, email hoặc gợi ý có chữ như \"nội dung\", \"ghi chú\" thì giữ bàn chữ. Chạm ABC để về bàn chữ bất cứ lúc nào; công tắc trên chỉ tắt phần đoán theo gợi ý.\n\nBàn số riêng cho PIN: ô chỉ nhập số nguyên (thường là ô PIN, mã OTP, CCCD) hiện bàn số lớn gồm 1-9, 0, nút xoá và nút Xong; nút #+= bên dưới mở trang số có ký hiệu, ABC về bàn chữ. Ô số thập phân, điện thoại và ngày giờ vẫn dùng trang số có ký hiệu. Tắt công tắc để mọi ô số dùng trang số như trước."))
        tgt.addView(label("DỊCH TRỰC TIẾP VIỆT ⇄ NGOẠI NGỮ"))
        tgt.addView(card(
            switchRow("Hiện nút dịch trên thanh công cụ", prefs.getBoolean("trKey", true)) { prefs.edit().putBoolean("trKey", it).apply() },
            row("Chiều dịch", stTrMode) { pickTrMode() },
            row("Ngoại ngữ dịch chính", stTr) { pickTrLang() }
        ))
        tgt.addView(footer("Chạm nút dịch (hai bong bóng) trên thanh công cụ rồi gõ hoặc bôi đen văn bản. Bàn phím tự nhận ngôn ngữ: tiếng Việt thì dịch sang ngoại ngữ đã chọn, ngôn ngữ khác thì dịch sang tiếng Việt. Chạm kết quả để thay văn bản trong ô, giữ để chèn thêm; chạm nút bên trái để đổi ngoại ngữ. Chiều \"→ Tiếng Việt\": chọn ngôn ngữ nguồn (hoặc Tự nhận diện) trên bàn phím; khi ô nhập trống, bàn phím dịch luôn nội dung bạn vừa sao chép, chạm để xem đầy đủ, giữ để chèn. Văn bản được gửi tới Google Translate (cần mạng), kể cả nội dung vừa sao chép ở chiều này. Dịch tự tắt khi đổi ô nhập và không chạy ở ô mật khẩu, email, địa chỉ web."))

        // viết hoa + bảng ghi tạm
        tgt.addView(label("VIẾT HOA & BẢNG GHI TẠM"))
        tgt.addView(card(
            switchRow("Tự động viết hoa đầu câu", prefs.getBoolean("autoCap", true)) { prefs.edit().putBoolean("autoCap", it).apply() },
            switchRow("Chạm hai lần dấu cách thành dấu chấm", prefs.getBoolean("dblSpace", true)) { prefs.edit().putBoolean("dblSpace", it).apply() },
            switchRow("Bảng ghi tạm (văn bản và hình ảnh)", prefs.getBoolean("clipOn", true)) { prefs.edit().putBoolean("clipOn", it).apply() },
            switchRow("Nút dán nhanh cho nội dung vừa sao chép", prefs.getBoolean("quickPaste", true)) { prefs.edit().putBoolean("quickPaste", it).apply() },
            switchRow("Tự lưu ảnh chụp màn hình vào bảng ghi tạm", prefs.getBoolean("shotClip", false)) { on ->
                if (!on) prefs.edit().putBoolean("shotClip", false).apply()
                else if (hasImagePerm()) prefs.edit().putBoolean("shotClip", true).apply()
                else requestPermissions(arrayOf(imagePerm()), 77)
            },
            switchRow("Tự xoá bảng ghi tạm sau 24 giờ", prefs.getBoolean("clipAutoClear", false), "Giữ lại mục đã ghim") { on ->
                prefs.edit().putBoolean("clipAutoClear", on).apply()
                if (on) ClipStore.purgeExpired(this, 24L * 60 * 60 * 1000)
            }
        ))
        tgt.addView(footer("Ảnh chụp màn hình cần quyền truy cập ảnh (chọn \"Cho phép tất cả\"). Ảnh được bắt khi bàn phím VietKey đang chạy. Biểu tượng bảng ghi tạm nằm ở góc trái thanh công cụ phía trên bàn phím. Chạm một mục để dán, giữ để ghim. Nút dán nhanh: khi bạn vừa sao chép văn bản hoặc ảnh, nội dung đó hiện một lần trên thanh công cụ, chạm để dán ngay (chạm × để bỏ qua); sau đó nó chỉ còn trong bảng ghi tạm. Không hiện ở ô mật khẩu. Nội dung trong bảng ghi tạm chỉ mất khi bạn xoá từng mục, bấm Xoá hết ở cuối danh sách trong bảng ghi tạm, hoặc khi bật tự động xoá sau 24 giờ (mục đã ghim luôn được giữ)."))

        root = pages[1]
        openGroup("Phản hồi khi gõ", "feedback", false)

        // phản hồi
        KeySound.style = prefs.getInt("soundStyle", 0)
        KeySound.warm(this)
        tgt.addView(label("PHẢN HỒI KHI GÕ"))
        tgt.addView(card(
            switchRow("Rung", prefs.getBoolean("haptic", true)) { prefs.edit().putBoolean("haptic", it).apply() },
            switchRow("Âm thanh phím (kiểu iPhone)", prefs.getBoolean("sound", false)) { prefs.edit().putBoolean("sound", it).apply() },
            segmented(KeySound.styleNames, prefs.getInt("soundStyle", 0).coerceIn(0, 2)) {
                prefs.edit().putInt("soundStyle", it).apply()
                KeySound.style = it
                KeySound.play(this, KeySound.NORMAL, prefs.getInt("soundVol", 60))
            },
            sliderRow("Âm lượng tiếng gõ", "soundVol", 0, 100, 60) { KeySound.play(this, KeySound.NORMAL, it) }
        ))
        tgt.addView(footer("Chọn 1 trong 3 kiểu âm Mềm / Giòn / Trầm (mô phỏng iPhone), chạm để nghe thử. Mỗi kiểu có 3 loại như iPhone: phím thường, phím xoá, phím chức năng (dấu cách, xuống dòng, shift). Thả thanh trượt để nghe thử. Âm lượng này nhân với âm lượng \"âm thanh hệ thống\" của máy; máy đang ở chế độ im lặng thì không kêu."))

        root = pages[3]
        openGroup("Hệ thống: giao diện, sao lưu & cập nhật", "system", false)
        // giao diện tối của màn Cài đặt
        tgt.addView(label("GIAO DIỆN MÀN CÀI ĐẶT"))
        tgt.addView(card(segmented(listOf("Tự động", "Sáng", "Tối"), prefs.getInt("appTheme", 0).coerceIn(0, 2)) {
            prefs.edit().putInt("appTheme", it).apply()
            recreate()
        }))
        tgt.addView(footer("Tự động: màn hình Cài đặt này đổi sáng / tối theo chế độ tối của máy. Chỉ áp dụng cho màn Cài đặt, màu bàn phím chỉnh ở mục Kiểu giao diện phím."))

        // cập nhật
        stUpdate = status().apply { maxWidth = px(220); gravity = Gravity.END }
        stNotes = TextView(this).apply {
            textSize = 14f; setTextColor(tx); visibility = View.GONE
            setPadding(px(16), px(10), px(16), px(12))
        }
        stWave = WaveProgressView(this).apply {
            visibility = View.GONE
            setPadding(px(16), 0, px(16), 0)
        }
        // changelog của bản đang cài: luôn hiện trong mục Cập nhật (lấy từ file đóng gói trong APK, không mất khi offline / sau khi cập nhật)
        val history = Changelog.load(this)
        val stCur = TextView(this).apply {
            textSize = 14f; setTextColor(tx)
            setPadding(px(16), px(10), px(16), px(12))
            if (history.isEmpty()) visibility = View.GONE
            else text = withTitle("Thay đổi trong bản đang cài · ${history[0].version}", history[0].body)
        }
        tgt.addView(label("SAO LƯU & KHÔI PHỤC"))
        tgt.addView(card(
            row("Sao lưu vào điện thoại hoặc Google Drive") { askBackup() },
            row("Khôi phục từ file sao lưu") { askRestore() }
        ))
        tgt.addView(footer("Lưu cài đặt, từ đã học và (tuỳ chọn) bảng ghi tạm vào một file zip. Trong cửa sổ hiện ra, chọn thư mục Tải xuống để lưu trên máy, hoặc mở menu ☰ rồi chọn Drive để lưu lên Google Drive. File không được mã hoá, đừng chia sẻ cho người khác."))
        tgt.addView(label("CẬP NHẬT"))
        tgt.addView(card(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(row("Kiểm tra cập nhật", stUpdate) { val p = pending; if (p != null) doUpdate(p) else checkUpdate(false) })
                addView(stWave, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                addView(stNotes)
                addView(stCur)
            },
            row("Lịch sử thay đổi") {
                if (history.isEmpty()) Toast.makeText(this, "Chưa có dữ liệu lịch sử thay đổi.", Toast.LENGTH_SHORT).show()
                else android.app.AlertDialog.Builder(this).setTitle("Lịch sử thay đổi")
                    .setMessage(Changelog.full(history)).setPositiveButton("Đóng", null).show()
            },
            switchRow("Tự kiểm tra khi mở app", prefs.getBoolean("autoUpd", true)) { prefs.edit().putBoolean("autoUpd", it).apply() },
            switchRow("Nhắc khi có bản mới (thông báo)", prefs.getBoolean(UpdateRemind.PREF, true)) { on ->
                prefs.edit().putBoolean(UpdateRemind.PREF, on).apply()
                UpdateRemind.schedule(this)
                if (on) askNotifPermission()
            }
        ))
        tgt.addView(footer("Bản mới được cài đè lên app hiện tại, không cần gỡ app cũ. Nhắc cập nhật: VietKey tự kiểm tra ngầm vài giờ một lần và báo bằng thông báo khi có bản mới (mỗi bản chỉ báo một lần); chạm thông báo để mở mục này. Android 13 trở lên cần cho phép thông báo. Phần \"Thay đổi trong bản đang cài\" luôn được giữ lại ở đây."))

        tgt = root
        root = pages[0]

        // gõ thử
        root.addView(label("GÕ THỬ"))
        val field = EditText(this).apply {
            hint = "Chạm vào đây để gõ thử…"; textSize = 17f
            background = null
            setPadding(px(16), px(14), px(16), px(14))
            minLines = 3; gravity = Gravity.TOP
        }
        root.addView(card(field))
        root.addView(footer("Mẹo: giữ dấu cách rồi trượt ngang để di chuyển con trỏ. Giữ biểu tượng quả địa cầu để đổi bàn phím."))

        root = pages[3]
        val ver = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "?" }
        // mục mở trang "Về ứng dụng & Thiết bị"
        val stAbout = status().apply { text = "v${ver?.substringBefore(" ")}" }
        root.addView(label("THÔNG TIN"))
        root.addView(card(row("Về ứng dụng & Thiết bị", stAbout) { startActivity(Intent(this, AboutActivity::class.java)) }))
        root.addView(footer("Phiên bản, thiết bị đang dùng, chữ ký, lịch sử thay đổi và thông tin tác giả."))
        root.addView(footer(keep = true, t = "VietKey phiên bản $ver · chữ ký ${Updater.certShort(this)} (hai bản build phải trùng mã này mới cài đè được) · Trên bàn phím: chạm biểu tượng bánh răng (góc phải dưới) hoặc giữ quả địa cầu để mở menu cài đặt nhanh. Chạm logo VietKey ở đầu trang để ẩn / hiện các dòng chú thích dưới mỗi mục."))

        // ===== 4 tab: Gõ chữ · Giao diện · Tiện ích · Hệ thống =====
        curTab = (savedInstanceState?.getInt("tab") ?: 0).coerceIn(0, 3)
        scrolls.clear()
        for ((i, pg) in pages.withIndex()) {
            scrolls.add(ScrollView(this).apply {
                setBackgroundColor(bg); isFillViewport = true; addView(pg)
                visibility = if (i == curTab) View.VISIBLE else View.GONE
            })
        }
        pager = FrameLayout(this).apply { setBackgroundColor(bg) }
        for (sv in scrolls) pager.addView(sv, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        pager.addView(buildTabBar(listOf("Gõ chữ", "Giao diện", "Tiện ích", "Hệ thống")),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
                .apply { setMargins(px(16), 0, px(16), px(20)) })

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setBackgroundColor(bg)
            addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(View(this@MainActivity).apply { setBackgroundColor(sep) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1))
            addView(pager, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        })
        refreshTopUpdate()
    }

    // ===== Thanh tab nổi + hiệu ứng chuyển tab =====
    private var curTab = 0
    private val scrolls = ArrayList<ScrollView>()
    private lateinit var pager: FrameLayout
    private val tabIcons = ArrayList<TabIcon>()
    private val tabLabels = ArrayList<TextView>()
    private var tabIndicator: View? = null
    private var sysDot: View? = null
    private var tabItemW = 0

    private fun buildTabBar(names: List<String>): FrameLayout {
        val box = FrameLayout(this).apply {
            // thanh tab nổi bo tròn, nền đặc
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE; cornerRadius = px(32).toFloat(); setColor(cardBg)
                if (dark) setStroke(px(1).coerceAtLeast(1), 0x33FFFFFF)   // viền sáng mảnh để nổi trên nền đen
            }
            elevation = px(26).toFloat()
            if (Build.VERSION.SDK_INT >= 28) {
                outlineSpotShadowColor = if (dark) 0xFF000000.toInt() else 0xCC1B2B55.toInt()
                outlineAmbientShadowColor = if (dark) 0xFF000000.toInt() else 0x661B2B55
            }
            setPadding(px(6), px(6), px(6), px(6))
        }
        // viên thuốc xanh nhạt trượt theo tab đang chọn
        val ind = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE; cornerRadius = px(28).toFloat()
                setColor(if (dark) 0x33007AFF else 0x1F007AFF)
            }
        }
        tabIndicator = ind
        box.addView(ind, FrameLayout.LayoutParams(0, px(60)))
        val items = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        tabIcons.clear(); tabLabels.clear(); sysDot = null
        for (i in names.indices) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                isClickable = true
                setOnClickListener { if (i == curTab) tabIcons[i].play() else selectTab(i) }
            }
            val holder = FrameLayout(this)
            val ic = TabIcon(this, i)
            tabIcons.add(ic)
            holder.addView(ic, FrameLayout.LayoutParams(px(26), px(26), Gravity.CENTER))
            if (i == names.size - 1) {   // chấm đỏ trên tab Hệ thống khi có bản cập nhật mới
                val dot = View(this).apply {
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFFFF3B30.toInt()); setStroke(px(2), cardBg) }
                    visibility = if (pending != null) View.VISIBLE else View.GONE
                }
                sysDot = dot
                holder.addView(dot, FrameLayout.LayoutParams(px(12), px(12), Gravity.TOP or Gravity.END))
            }
            item.addView(holder, LinearLayout.LayoutParams(px(36), px(28)))
            val lb = TextView(this).apply {
                text = names[i]; textSize = 11f; gravity = Gravity.CENTER; maxLines = 1
                setPadding(0, px(2), 0, 0)
            }
            tabLabels.add(lb)
            item.addView(lb)
            items.addView(item, LinearLayout.LayoutParams(0, px(60), 1f))
        }
        box.addView(items, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(60)))
        items.addOnLayoutChangeListener { _, l, _, r, _, _, _, _, _ ->
            val w = (r - l) / names.size
            if (w > 0 && w != tabItemW) {
                tabItemW = w
                ind.layoutParams = (ind.layoutParams as FrameLayout.LayoutParams).apply { width = w }
                ind.translationX = (curTab * w).toFloat()
            }
        }
        styleTabs(false)
        return box
    }

    /** Tô màu biểu tượng / chữ theo tab đang chọn; biểu tượng được chọn nở nhẹ. */
    private fun styleTabs(animate: Boolean) {
        for (i in tabIcons.indices) {
            val sel = i == curTab
            val col = if (sel) blue else gray
            tabIcons[i].color = col
            tabLabels[i].setTextColor(col)
            tabLabels[i].setTypeface(null, if (sel) Typeface.BOLD else Typeface.NORMAL)
            val sc = if (sel) 1.12f else 1f
            if (animate) {
                tabIcons[i].animate().cancel()
                tabIcons[i].animate().scaleX(sc).scaleY(sc).setDuration(if (sel) 380 else 220)
                    .setInterpolator(if (sel) android.view.animation.OvershootInterpolator(2.2f) else android.view.animation.DecelerateInterpolator()).start()
                if (sel) tabIcons[i].play()
            } else { tabIcons[i].scaleX = sc; tabIcons[i].scaleY = sc }
        }
    }

    /** Chuyển tab: trang cũ trượt ra và mờ dần, trang mới trượt vào theo đúng hướng, viên thuốc xanh trượt sang tab mới. */
    private fun selectTab(i: Int) {
        if (i == curTab || i !in scrolls.indices) return
        val fromIdx = curTab
        val from = scrolls[fromIdx]
        val to = scrolls[i]
        curTab = i
        val dir = if (i > fromIdx) 1 else -1
        val shift = pager.width * 0.22f
        for ((k, sv) in scrolls.withIndex()) if (k != i && k != fromIdx) { sv.animate().cancel(); sv.visibility = View.GONE }
        to.animate().cancel(); from.animate().cancel()
        to.visibility = View.VISIBLE
        to.translationX = dir * shift; to.alpha = 0f
        to.animate().translationX(0f).alpha(1f).setDuration(280)
            .setInterpolator(android.view.animation.DecelerateInterpolator(1.6f)).start()
        from.animate().translationX(-dir * shift).alpha(0f).setDuration(200)
            .setInterpolator(android.view.animation.AccelerateInterpolator(1.2f))
            .withEndAction {
                if (curTab != fromIdx) { from.visibility = View.GONE }
                from.translationX = 0f; from.alpha = 1f
            }.start()
        tabIndicator?.let { ind ->
            ind.animate().translationX((i * tabItemW).toFloat()).setDuration(380)
                .setInterpolator(android.view.animation.OvershootInterpolator(0.9f)).start()
        }
        styleTabs(true)
    }

    // ===== Vuốt ngang để đổi tab (bỏ qua khi chạm vào thanh trượt) =====
    private var swipeOk = false
    private val swipe by lazy {
        android.view.GestureDetector(this, object : android.view.GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (!swipeOk || e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (Math.abs(dx) > px(80) && Math.abs(dx) > Math.abs(dy) * 1.8f && Math.abs(vx) > px(300)) {
                    selectTab(curTab + if (dx < 0) 1 else -1)
                    return true
                }
                return false
            }
        })
    }

    private fun hitsSeek(v: View, x: Int, y: Int): Boolean {
        if (v.visibility != View.VISIBLE) return false
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        if (x < loc[0] || y < loc[1] || x > loc[0] + v.width || y > loc[1] + v.height) return false
        if (v is SeekBar) return true
        if (v is ViewGroup) for (k in 0 until v.childCount) if (hitsSeek(v.getChildAt(k), x, y)) return true
        return false
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            swipeOk = ::pager.isInitialized && !hitsSeek(pager, ev.rawX.toInt(), ev.rawY.toInt())
        }
        if (swipeOk) swipe.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", curTab)
    }

    private var backupClips = true

    private fun askBackup() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Sao lưu dữ liệu bàn phím")
            .setMessage("Bảng ghi tạm có thể chứa nội dung riêng tư (mật khẩu, mã OTP, tin của khách). Có đưa vào file sao lưu không?")
            .setPositiveButton("Sao lưu tất cả") { _, _ -> pickBackupFile(true) }
            .setNegativeButton("Bỏ bảng ghi tạm") { _, _ -> pickBackupFile(false) }
            .setNeutralButton("Đóng", null)
            .show()
    }

    private fun pickBackupFile(withClips: Boolean) {
        backupClips = withClips
        prefs.edit().putBoolean("backupClips", withClips).apply()
        val name = "VietKey-saoluu-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) + ".zip"
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/zip").putExtra(Intent.EXTRA_TITLE, name)
        try { startActivityForResult(i, 301) }
        catch (e: Exception) { Toast.makeText(this, "Máy không mở được trình chọn file", Toast.LENGTH_LONG).show() }
    }

    private fun askRestore() {
        android.app.AlertDialog.Builder(this)
            .setTitle("Khôi phục dữ liệu")
            .setMessage("Cài đặt, từ đã học và bảng ghi tạm hiện tại sẽ bị thay bằng dữ liệu trong file. Chỉ chọn file do chính bạn sao lưu.")
            .setPositiveButton("Chọn file") { _, _ ->
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                try { startActivityForResult(i, 302) }
                catch (e: Exception) { Toast.makeText(this, "Máy không mở được trình chọn file", Toast.LENGTH_LONG).show() }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK || (requestCode != 301 && requestCode != 302)) return
        val saving = requestCode == 301
        val withClips = prefs.getBoolean("backupClips", backupClips)
        Toast.makeText(this, if (saving) "Đang sao lưu…" else "Đang khôi phục…", Toast.LENGTH_SHORT).show()
        Thread {
            val error = try {
                if (saving) Backup.write(applicationContext, uri, withClips) else Backup.read(applicationContext, uri)
                null
            } catch (e: Exception) { e.message ?: "Lỗi không rõ" }
            runOnUiThread {
                val msg = when {
                    error != null -> (if (saving) "Sao lưu lỗi: " else "Khôi phục lỗi: ") + error
                    saving -> "Đã sao lưu xong"
                    else -> "Đã khôi phục xong"
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                if (error == null && !saving) recreate()
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val cur = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        val selected = cur != null && cur.startsWith(packageName)
        stEnable.text = if (enabled) "Đã bật" else "Chưa bật"
        stEnable.setTextColor(if (enabled) green else gray)
        stSelect.text = if (selected) "Đang dùng" else "Chưa chọn"
        stSelect.setTextColor(if (selected) green else gray)
        updateMicStatus()
        if (::stAbbrev.isInitialized) stAbbrev.text = abbrevCountText()
    }

    private fun imagePerm() =
        if (android.os.Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_IMAGES
        else android.Manifest.permission.READ_EXTERNAL_STORAGE

    private fun hasImagePerm() =
        checkSelfPermission(imagePerm()) == android.content.pm.PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        if (code == 78) { updateMicStatus(); return }
        if (code == 79) return
        if (code == 77) {
            val ok = res.isNotEmpty() && res[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
            prefs.edit().putBoolean("shotClip", ok).apply()
            if (!ok) Toast.makeText(this, "Chưa được cấp quyền truy cập ảnh", Toast.LENGTH_LONG).show()
            recreate()
        }
    }

    override fun onDestroy() {
        pulse?.cancel(); pulse = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)   // để onStart đọc được cờ "mở từ trang Về ứng dụng / thông báo cập nhật"
    }

    override fun onStart() {
        super.onStart()
        if (installing) {   // quay lại từ hộp thoại cài đặt của Android (có thể đã bấm Huỷ)
            installing = false; downloading = false; dlPct = -1
            stWave.visibility = View.GONE
            val pd = pending
            stUpdate.text = if (pd != null) "Có bản mới (build ${pd.build}) · chạm để cập nhật" else ""
            stUpdate.setTextColor(blue)
            refreshTopUpdate()
        }
        UpdateRemind.cancelNotification(this)
        UpdateRemind.schedule(this)
        if (prefs.getBoolean("autoUpd", true) || intent?.getBooleanExtra(UpdateRemind.EXTRA_FROM_NOTIF, false) == true) checkUpdate(true)
        else if (!downloading) stUpdate.text = ""
    }

    companion object {
        const val DEFAULT_REPO = "loveuhp/VietKey"
        fun repoOf(p: android.content.SharedPreferences): String = p.getString("updRepo", DEFAULT_REPO) ?: DEFAULT_REPO
    }
}

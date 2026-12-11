@file:Suppress("DEPRECATION")

package com.vikey.keyboard

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.hardware.Camera
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.text.InputType
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors

/** Màn hình quét mã QR: xử lý ngay trên máy (ZXing), không gửi ảnh đi đâu, không lưu ảnh. */
class QrActivity : Activity(), SurfaceHolder.Callback {
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var root: FrameLayout
    private lateinit var surface: SurfaceView
    private lateinit var torchBtn: Button
    private var camera: Camera? = null
    private var surfaceReady = false
    private var resumed = false
    private var showing = false     // đang hiện kết quả thì ngừng quét
    private var torch = false
    private var direct: String? = null   // nội dung QR đã đọc sẵn từ ảnh chụp màn hình: hiện kết quả luôn, không mở máy ảnh

    private val next = Runnable { requestFrame() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        surface = SurfaceView(this)
        surface.holder.addCallback(this)
        root.addView(surface, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        root.addView(Frame(this), FrameLayout.LayoutParams(-1, -1))

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(px(14), 0, px(14), 0)
        }
        fun chip(label: String, action: () -> Unit): Button =
            BankLogo.button(this, label, 0x66000000, Color.WHITE, 0x88FFFFFF.toInt()).apply { setOnClickListener { action() } }
        torchBtn = chip("Bật đèn") { toggleTorch() }
        val gallery = chip("Chọn ảnh") { pickImage() }
        val close = chip("Đóng") { finish() }
        for (b in listOf(torchBtn, gallery, close))
            bar.addView(b, LinearLayout.LayoutParams(0, px(48), 1f).apply { setMargins(px(5), 0, px(5), 0) })
        root.addView(bar, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = px(40) })
        setContentView(root)

        direct = intent.getStringExtra(EXTRA_TEXT)
        val d = direct
        if (d != null) {
            bar.visibility = View.GONE
            ui.post { if (!isFinishing) showResult(d) }
            return
        }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 79)
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        if (res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED) start()
        else {
            Toast.makeText(this, "Chưa được cấp quyền máy ảnh nên không quét được.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    /** Chọn ảnh trong máy (ảnh chụp màn hình, ảnh QR được gửi tới...) để đọc mã QR. Không cần quyền truy cập ảnh. */
    private fun pickImage() {
        try {
            val i = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
            startActivityForResult(Intent.createChooser(i, "Chọn ảnh có mã QR"), REQ_IMAGE)
        } catch (e: Exception) {
            Toast.makeText(this, "Không mở được thư viện ảnh.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_IMAGE || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        Toast.makeText(this, "Đang đọc ảnh...", Toast.LENGTH_SHORT).show()
        worker.execute {
            val found = loadBitmap(uri)?.let { decodeBitmap(it) }
            ui.post {
                if (isFinishing) return@post
                if (found != null) showResult(found)
                else Toast.makeText(this, "Không tìm thấy mã QR trong ảnh này.", Toast.LENGTH_LONG).show()
            }
        }
    }

    /** Đọc ảnh, thu nhỏ nếu quá lớn (tối đa khoảng 2400 điểm ảnh mỗi chiều). */
    private fun loadBitmap(uri: Uri): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 2400) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    } catch (e: Throwable) { null }

    private fun decodeBitmap(bmp: Bitmap): String? = QrDecode.decodeBitmap(bmp)

    override fun onResume() { super.onResume(); resumed = true; start() }
    override fun onPause() { resumed = false; stop(); super.onPause() }
    override fun onDestroy() { worker.shutdown(); super.onDestroy() }

    override fun surfaceCreated(h: SurfaceHolder) { surfaceReady = true; start() }
    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, ht: Int) {}
    override fun surfaceDestroyed(h: SurfaceHolder) { surfaceReady = false; stop() }

    private fun start() {
        if (direct != null) return
        if (camera != null || !resumed || !surfaceReady) return
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        try {
            val info = Camera.CameraInfo()
            var id = 0
            for (i in 0 until Camera.getNumberOfCameras()) {
                Camera.getCameraInfo(i, info)
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break }
            }
            Camera.getCameraInfo(id, info)
            val cam = Camera.open(id) ?: throw RuntimeException("no camera")
            camera = cam
            cam.setDisplayOrientation(info.orientation)
            val p = cam.parameters
            val size = p.supportedPreviewSizes.filter { it.width * it.height <= 1920 * 1080 }
                .maxByOrNull { it.width * it.height } ?: p.previewSize
            p.setPreviewSize(size.width, size.height)
            if (p.supportedFocusModes?.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE) == true)
                p.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            cam.parameters = p
            fit(size.width, size.height, info.orientation)
            cam.setPreviewDisplay(surface.holder)
            cam.startPreview()
            torchBtn.visibility = if (p.supportedFlashModes?.contains(Camera.Parameters.FLASH_MODE_TORCH) == true) View.VISIBLE else View.GONE
            ui.removeCallbacks(next); ui.postDelayed(next, 200)
        } catch (e: Exception) {
            stop()
            Toast.makeText(this, "Không mở được máy ảnh.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    /** Phóng khung xem trước cho kín màn hình mà không méo hình. */
    private fun fit(pw: Int, ph: Int, rotation: Int) {
        val turned = rotation % 180 != 0
        val w = if (turned) ph else pw
        val h = if (turned) pw else ph
        root.post {
            if (root.width == 0) return@post
            val s = maxOf(root.width / w.toFloat(), root.height / h.toFloat())
            surface.layoutParams = FrameLayout.LayoutParams((w * s).toInt(), (h * s).toInt(), Gravity.CENTER)
        }
    }

    private fun stop() {
        ui.removeCallbacks(next)
        torch = false
        if (::torchBtn.isInitialized) torchBtn.text = "Bật đèn"
        camera?.let {
            try { it.setOneShotPreviewCallback(null); it.stopPreview() } catch (e: Exception) { }
            it.release()
        }
        camera = null
    }

    private fun toggleTorch() {
        val cam = camera ?: return
        try {
            val p = cam.parameters
            torch = !torch
            p.flashMode = if (torch) Camera.Parameters.FLASH_MODE_TORCH else Camera.Parameters.FLASH_MODE_OFF
            cam.parameters = p
            torchBtn.text = if (torch) "Tắt đèn" else "Bật đèn"
        } catch (e: Exception) { }
    }

    private fun requestFrame() {
        val cam = camera ?: return
        if (showing) return
        try {
            val size = cam.parameters.previewSize
            cam.setOneShotPreviewCallback { data, _ ->
                if (data == null || worker.isShutdown) return@setOneShotPreviewCallback
                worker.execute {
                    val found = decode(data, size.width, size.height)
                    ui.post {
                        if (camera == null || showing) return@post
                        if (found != null) showResult(found) else ui.postDelayed(next, 60)
                    }
                }
            }
        } catch (e: Exception) { }
    }

    private fun decode(data: ByteArray, w: Int, h: Int): String? {
        val src = PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false)
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        // QR in/dán tĩnh thường nhỏ và tương phản kém: thử thêm kiểu nhị phân hoá toàn cục khi kiểu thường không đọc được
        for (b in listOf(BinaryBitmap(HybridBinarizer(src)), BinaryBitmap(GlobalHistogramBinarizer(src)))) {
            try { return QRCodeReader().decode(b, hints).text } catch (e: Exception) { }
        }
        return null
    }

    private fun px(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun lp(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(top) }

    private fun label(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    /** Thẻ trắng bo góc, nền trong suốt xung quanh: giao diện giống nhau dù máy đang để nền sáng hay tối. */
    private fun cardBox(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(px(20), px(20), px(20), px(12))
        background = BankLogo.card(this@QrActivity, Color.WHITE, 24)
    }

    private fun cardDialog(content: View, scroll: Boolean = true): AlertDialog {
        val view: View = if (scroll) ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(content) } else content
        val d = AlertDialog.Builder(this).setView(view).create()
        d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        return d
    }

    private fun showResult(result: String) {
        showing = true
        root.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
        val bank = VietQr.parse(result)
        val box = cardBox()
        lateinit var dialog: AlertDialog
        box.addView(label(if (bank != null) "Mã QR chuyển khoản" else "Nội dung mã QR", 18f, BankLogo.INK, true))
        if (bank != null && !bank.crcOk) box.addView(label(
            "Mã kiểm tra (CRC) của QR không khớp: mã có thể bị chỉnh sửa hoặc in lỗi. Hãy kiểm tra kỹ tên người nhận trước khi chuyển tiền.",
            13f, 0xFFB3261E.toInt()
        ).apply {
            setPadding(px(12), px(10), px(12), px(10))
            background = BankLogo.card(this@QrActivity, 0xFFFDECEA.toInt(), 12)
        }, lp(12))

        fun button(text: String, primary: Boolean = false, action: () -> Unit) {
            val b = if (primary) BankLogo.button(this, text, BankLogo.BLUE, Color.WHITE)
                    else BankLogo.button(this, text, BankLogo.BLUE_SOFT, BankLogo.BLUE)
            b.setOnClickListener { action() }
            box.addView(b, lp(8))
        }
        fun insert(t: String) {
            pendingText = t
            pendingPkg = intent.getStringExtra(EXTRA_PKG) ?: ""
            pendingAt = SystemClock.elapsedRealtime()
            dialog.dismiss(); finish()
        }
        fun copy(t: String) {
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("QR", t))
            Toast.makeText(this, "Đã sao chép", Toast.LENGTH_SHORT).show()
        }

        if (bank != null) {
            // thẻ người nhận: logo ngân hàng nhận tiền + số tài khoản + tên
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(px(14), px(14), px(14), px(14))
                background = BankLogo.card(this@QrActivity, 0xFFF4F6FA.toInt(), 16)
            }
            row.addView(BankLogo.LogoView(this, px(52)).set(BankPay.codeFor(bank.bin) ?: bank.bank))
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(label(bank.bank, 16f, BankLogo.INK, true))
            col.addView(label((if (bank.toCard) "Số thẻ " else "STK ") + bank.account, 15f, BankLogo.INK).apply { setTextIsSelectable(true) })
            if (bank.name.isNotEmpty()) col.addView(label(bank.name, 13f, BankLogo.MUTED))
            if (bank.amount > 0) col.addView(label(Loan.fmt(bank.amount), 15f, BankLogo.BLUE, true))
            if (bank.content.isNotEmpty()) col.addView(label(bank.content, 13f, BankLogo.MUTED))
            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = px(14) })
            box.addView(row, lp(12))

            val prefs = getSharedPreferences("vikey", MODE_PRIVATE)
            val close = { dialog.dismiss(); finish() }
            if (prefs.getBoolean("qrPay", true)) {
                val appId = prefs.getString("payApp", null)
                if (appId != null) {
                    // ngân hàng / app đang được chọn để chuyển khoản
                    val sel = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                        setPadding(px(12), px(10), px(12), px(10))
                        background = BankLogo.card(this@QrActivity, BankLogo.BLUE_SOFT, 14, 0xFF9CC2FF.toInt())
                    }
                    sel.addView(BankLogo.LogoView(this, px(40)).set(appId))
                    val c2 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    c2.addView(label("Đang chọn để chuyển khoản", 12f, BankLogo.MUTED))
                    c2.addView(label(BankPay.appName(this, appId), 15f, BankLogo.INK, true))
                    sel.addView(c2, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = px(12) })
                    sel.addView(label("Đổi", 14f, BankLogo.BLUE, true).apply {
                        setPadding(px(14), px(8), px(14), px(8))
                        background = BankLogo.card(this@QrActivity, Color.WHITE, 14)
                        setOnClickListener { pay(bank, close, true) }
                    })
                    box.addView(sel, lp(10))
                    button("Chuyển khoản qua ${BankPay.appName(this, appId)}", true) { pay(bank, close, false) }
                } else {
                    button("Chọn app ngân hàng để chuyển khoản", true) { pay(bank, close, false) }
                }
                box.addView(label(
                    "Mở qua liên kết VietQR (dl.vietqr.io), cần mạng. Một số app tự điền sẵn; số tài khoản cũng được sao chép sẵn để bạn dán nếu app không tự điền.",
                    11.5f, BankLogo.MUTED
                ), lp(6))
            }
            button("Chèn thông tin chuyển khoản") { insert(bank.full()) }
            button("Chèn gọn: ngân hàng - số TK - tên") { insert(bank.short()) }
            button(if (bank.toCard) "Sao chép số thẻ" else "Sao chép số tài khoản") { copy(bank.account) }
        } else {
            box.addView(label(result, 15f, BankLogo.INK).apply {
                setTextIsSelectable(true)
                setPadding(px(14), px(12), px(14), px(12))
                background = BankLogo.card(this@QrActivity, 0xFFF4F6FA.toInt(), 14)
            }, lp(12))
            button("Chèn vào ô đang gõ", true) { insert(result) }
            button("Sao chép") { copy(result) }
            // chỉ mở liên kết web, và chỉ khi người dùng bấm
            if (result.startsWith("http://", true) || result.startsWith("https://", true)) button("Mở liên kết") {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    dialog.dismiss(); finish()
                } catch (e: Exception) { Toast.makeText(this, "Không có ứng dụng mở liên kết này.", Toast.LENGTH_SHORT).show() }
            }
        }
        val again = BankLogo.button(this, if (direct != null) "Đóng" else "Quét mã khác", 0, BankLogo.MUTED)
        again.setOnClickListener { dialog.dismiss() }
        box.addView(again, lp(4))
        dialog = cardDialog(box)
        dialog.setOnDismissListener {
            showing = false
            if (direct != null) { finish(); return@setOnDismissListener }   // kết quả từ ảnh chụp màn hình: xong thì đóng
            ui.removeCallbacks(next); ui.postDelayed(next, 600)
        }
        dialog.show()
    }

    /** Mở app ngân hàng của người dùng với thông tin chuyển khoản điền sẵn. Lần đầu (hoặc khi đổi) hỏi dùng app nào. */
    private fun pay(bank: VietQr.Info, close: () -> Unit, forcePick: Boolean) {
        if (bank.toCard) {
            Toast.makeText(this, "QR số thẻ chưa hỗ trợ mở app tự điền. Hãy dùng nút sao chép số thẻ.", Toast.LENGTH_LONG).show()
            return
        }
        // QR có đủ số tiền: điền đủ ngay. QR tĩnh (không có số tiền): hỏi nhanh số tiền/nội dung rồi mới mở app,
        // vì app ngân hàng chỉ tự điền khi link có đủ số tiền và nội dung
        if (bank.amount > 0L) { pay2(bank, bank.amount, bank.content, close, forcePick); return }
        val box = cardBox()
        lateinit var dlg: AlertDialog
        box.addView(label("Số tiền chuyển", 18f, BankLogo.INK, true))
        box.addView(label(
            "QR này không có số tiền. Nhập số tiền để app ngân hàng tự điền cả ngân hàng, số tài khoản và số tiền. Bỏ trống thì điền tạm 2.000đ, hãy sửa lại trong app.",
            13f, BankLogo.MUTED
        ), lp(6))
        fun field(hintText: String, type: Int) = EditText(this).apply {
            this.hint = hintText; inputType = type; textSize = 16f
            setTextColor(BankLogo.INK); setHintTextColor(0xFF9AA0A6.toInt())
            setPadding(px(14), px(12), px(14), px(12))
            background = BankLogo.card(this@QrActivity, 0xFFF4F6FA.toInt(), 12)
        }
        val amt = field("Số tiền (đồng)", InputType.TYPE_CLASS_NUMBER)
        val tn = field("Nội dung chuyển khoản", InputType.TYPE_CLASS_TEXT).apply {
            setText(bank.content.ifEmpty { BankPay.DEFAULT_CONTENT })
        }
        box.addView(amt, lp(14)); box.addView(tn, lp(8))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cancel = BankLogo.button(this, "Huỷ", 0, BankLogo.MUTED).apply { setOnClickListener { dlg.dismiss() } }
        val go = BankLogo.button(this, "Mở app", BankLogo.BLUE, Color.WHITE).apply {
            setOnClickListener {
                val a = amt.text.toString().filter { it.isDigit() }.take(12).toLongOrNull() ?: 0L
                val note = tn.text.toString().trim()
                dlg.dismiss()
                pay2(bank, a, note, close, forcePick)
            }
        }
        actions.addView(cancel, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(go, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = px(8) })
        box.addView(actions, lp(12))
        dlg = cardDialog(box)
        dlg.show()
    }

    /** Danh sách app ngân hàng: mỗi dòng một logo cùng cỡ, app đang chọn được tô nổi bật và có dấu tích. */
    private fun pickApp(apps: List<BankPay.App>, current: String?, onPick: (BankPay.App) -> Unit) {
        val box = cardBox()
        lateinit var dlg: AlertDialog
        box.addView(label("Chọn app ngân hàng của bạn", 18f, BankLogo.INK, true))
        box.addView(label("Chạm vào ngân hàng bạn đang dùng", 13f, BankLogo.MUTED), lp(2))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (a in apps) {
            val sel = a.id == current
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(px(12), px(9), px(12), px(9))
                if (sel) background = BankLogo.card(this@QrActivity, BankLogo.BLUE_SOFT, 14, 0xFF9CC2FF.toInt())
                setOnClickListener { dlg.dismiss(); onPick(a) }
            }
            row.addView(BankLogo.LogoView(this, px(40)).set(a.id))
            row.addView(label(a.name, 16f, BankLogo.INK, sel), LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = px(14) })
            if (sel) row.addView(label("✓", 18f, BankLogo.BLUE, true))
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(4) })
        }
        val sv = ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(list) }
        box.addView(sv, LinearLayout.LayoutParams(-1, if (apps.size > 6) px(360) else -2).apply { topMargin = px(10) })
        val cancel = BankLogo.button(this, "Huỷ", 0, BankLogo.MUTED).apply { setOnClickListener { dlg.dismiss() } }
        box.addView(cancel, lp(6))
        dlg = cardDialog(box, false)
        dlg.show()
    }

    private fun pay2(bank: VietQr.Info, amount: Long, tn: String, close: () -> Unit, forcePick: Boolean) {
        val known = BankPay.codeFor(bank.bin)
        if (known != null) { payWith(bank, known, amount, tn, close, forcePick); return }
        // BIN chưa có trong bảng: tra danh sách ngân hàng của VietQR (cần mạng lần đầu)
        Toast.makeText(this, "Đang tìm ngân hàng...", Toast.LENGTH_SHORT).show()
        worker.execute {
            val code = BankPay.resolveCode(this, bank.bin)
            ui.post {
                if (isFinishing) return@post
                if (code == null) Toast.makeText(this, "Chưa nhận ra ngân hàng để mở app tự điền (cần mạng). Hãy dùng nút sao chép số tài khoản.", Toast.LENGTH_LONG).show()
                else payWith(bank, code, amount, tn, close, forcePick)
            }
        }
    }

    private fun payWith(bank: VietQr.Info, code: String, amount: Long, tn: String, close: () -> Unit, forcePick: Boolean) {
        val p = getSharedPreferences("vikey", MODE_PRIVATE)
        val saved = p.getString("payApp", null)
        if (saved != null && !forcePick) { openPay(saved, bank, code, amount, tn, close); return }
        Toast.makeText(this, "Đang tải danh sách app ngân hàng...", Toast.LENGTH_SHORT).show()
        worker.execute {
            val apps = BankPay.apps(this)
            ui.post {
                if (isFinishing) return@post
                if (apps.isEmpty()) {
                    Toast.makeText(this, "Không tải được danh sách app. Hãy kiểm tra kết nối mạng.", Toast.LENGTH_LONG).show()
                    return@post
                }
                pickApp(apps, saved) { app ->
                    p.edit().putString("payApp", app.id).putString("payAppName", app.name).apply()
                    openPay(app.id, bank, code, amount, tn, close)
                }
            }
        }
    }

    private fun openPay(appId: String, bank: VietQr.Info, code: String, amount: Long, tn: String, close: () -> Unit) {
        try {
            // sao chép sẵn số tài khoản: nếu app ngân hàng không tự điền thì chỉ cần dán
            (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("QR", bank.account))
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BankPay.url(appId, bank, code, amount, tn))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            close()
        } catch (e: Exception) {
            Toast.makeText(this, "Không mở được liên kết.", Toast.LENGTH_SHORT).show()
        }
    }

    /** Khung ngắm vuông và dòng hướng dẫn. */
    private class Frame(ctx: Context) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(cv: Canvas) {
            val dp = resources.displayMetrics.density
            val s = minOf(width, height) * 0.68f
            val r = RectF((width - s) / 2, (height - s) / 2, (width + s) / 2, (height + s) / 2)
            p.style = Paint.Style.FILL; p.color = 0x88000000.toInt()
            cv.drawRect(0f, 0f, width.toFloat(), r.top, p)
            cv.drawRect(0f, r.bottom, width.toFloat(), height.toFloat(), p)
            cv.drawRect(0f, r.top, r.left, r.bottom, p)
            cv.drawRect(r.right, r.top, width.toFloat(), r.bottom, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 3 * dp; p.color = Color.WHITE
            cv.drawRoundRect(r, 16 * dp, 16 * dp, p)
            p.style = Paint.Style.FILL; p.textAlign = Paint.Align.CENTER; p.textSize = 16 * dp
            cv.drawText("Đưa mã QR vào khung", width / 2f, r.top - 20 * dp, p)
        }
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_TEXT = "text"   // nội dung QR đã đọc sẵn (từ ảnh chụp màn hình)
        private const val REQ_IMAGE = 80
        private var pendingText: String? = null
        private var pendingPkg = ""
        private var pendingAt = 0L

        /** Bàn phím gọi khi quay lại ô nhập: lấy nội dung chờ chèn (đúng ứng dụng cũ, trong 1 phút). */
        fun take(pkg: String): String? {
            val t = pendingText ?: return null
            if (SystemClock.elapsedRealtime() - pendingAt > 60_000) { pendingText = null; return null }
            if (pkg != pendingPkg) return null
            pendingText = null
            return t
        }
    }
}

package com.vikey.keyboard

import android.content.ClipData
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.inputmethod.InputContentInfo
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager

class VietIME : InputMethodService(), KeyboardView.Listener {

    private lateinit var kb: KeyboardView
    private val eng = VietEngine()
    private var composingOn = true
    private var uriField = false
    // Gõ trực tiếp cho trình duyệt / web app: không dùng "chữ đang soạn", mà xoá phần khác rồi chèn lại
    private var direct = false
    private var typedWord = "" // chữ của từ hiện tại đã nằm trong ô (chỉ dùng khi direct)
    private var action = EditorInfo.IME_ACTION_NONE
    private var lastSpace = 0L
    private var lastSpaceElig = false // dấu cách vừa gõ đứng sau một từ (đủ điều kiện đổi thành ". ")
    private var dblSpace = true
    private var dblOk = true

    override fun onCreateInputView(): View {
        kb = KeyboardView(this)
        kb.listener = this
        try { window.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT)) } catch (e: Exception) { }
        return kb
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val p = getSharedPreferences("vikey", MODE_PRIVATE)
        eng.telex = p.getString("method", "telex") == "telex"
        kb.haptic = p.getBoolean("haptic", true)
        kb.sound = p.getBoolean("sound", false)
        kb.soundVol = p.getInt("soundVol", 60)
        KeySound.style = p.getInt("soundStyle", 0)
        kb.telex = eng.telex
        // web app hay khởi động lại ô nhập giữa chừng: giữ từ đang gõ nếu nó vẫn còn nguyên trong ô
        val keepWord = restarting && direct && !eng.isEmpty() && currentInputConnection?.let { wordStillThere(it) } == true
        if (!keepWord) eng.reset()
        if (!restarting && trOn) { trOn = false; kb.setTrOn(false); ui.removeCallbacks(trRun); trSeq++ }
        if (!restarting && gmOn) { gmOn = false; kb.setGmOn(false) }
        // ô mật khẩu (và email, địa chỉ web): tạm chuyển sang English (không ghi vào cài đặt); rời ô là tự về lại ngôn ngữ đang chọn
        val iCls = info.inputType and InputType.TYPE_MASK_CLASS
        val iVar = info.inputType and InputType.TYPE_MASK_VARIATION
        // công tắc "gõ tiếng Việt ở mọi ô": ô khai báo không phải chữ (TYPE_NULL) hoặc kiểu email vẫn ghép dấu tiếng Việt (ô mật khẩu thì không)
        val relaxed = p.getBoolean("viAnyField", false)
        pwField = (iCls == InputType.TYPE_CLASS_TEXT && iVar in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )) || (iCls == InputType.TYPE_CLASS_NUMBER && iVar == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        // email cũng tạm sang English (gõ Telex ở đó dễ ra chữ sai dấu); ô địa chỉ web và ô tìm kiếm giữ nguyên ngôn ngữ đang chọn
        val forceEn = pwField || (!relaxed && iCls == InputType.TYPE_CLASS_TEXT && iVar in listOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
        ))
        kb.langOverride = if (forceEn) "en" else null
        lang = if (forceEn) "en" else p.getString("lang", "vi") ?: "vi"
        eng.plain = lang == "en"
        autoCapOn = p.getBoolean("autoCap", true)
        fixVi = p.getBoolean("fixVi", true)
        fixEn = p.getBoolean("fixEn", true)
        abbrevOn = p.getBoolean("abbrevOn", true)
        kb.applyPrefs(p, predOn())
        if (kb.sound) KeySound.warm(this)

        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val v = info.inputType and InputType.TYPE_MASK_VARIATION
        // ô mật khẩu: không bao giờ hiện nội dung vừa sao chép trên thanh công cụ
        dropUndo(); delSnapWord = ""; delSnapSel = ""
        secretField = (cls == InputType.TYPE_CLASS_TEXT && v in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )) || (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        quickBlocked = (cls == InputType.TYPE_CLASS_TEXT && v in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )) || (cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val textLike = cls == InputType.TYPE_CLASS_TEXT || (relaxed && info.inputType and InputType.TYPE_MASK_CLASS == 0)
        composingOn = textLike && v !in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        ) && (relaxed || v !in listOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
        ))
        uriField = cls == InputType.TYPE_CLASS_TEXT && v == InputType.TYPE_TEXT_VARIATION_URI
        direct = composingOn && ( // trình duyệt / web app: luôn gõ trực tiếp
            uriField || v == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT || isBrowser(info.packageName ?: "")
        )
        if (!keepWord) typedWord = ""
        else if (!direct) { eng.reset(); typedWord = "" }
        val kind = if (cls != InputType.TYPE_CLASS_TEXT) 0 else when (v) {
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> 2
            InputType.TYPE_TEXT_VARIATION_URI -> 1
            else -> 0
        }
        kb.setFieldKind(kind)
        // không học ở ô mật khẩu, email, địa chỉ web, ô không phải chữ, tab ẩn danh
        learnOk = composingOn && !uriField && kind != 2 &&
            info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0
        // email / số điện thoại / tên đăng nhập: học và gợi ý ở mọi ô chữ (trừ ô mật khẩu, tab ẩn danh, app ngân hàng)
        val hint = listOfNotNull(info.hintText, info.label, info.fieldName).joinToString(" ").lowercase()
        val incognito = info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        userField = (cls == InputType.TYPE_CLASS_TEXT && v in listOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
        )) || userHintRe.containsMatchIn(hint)
        val accountLike = secretHintRe.containsMatchIn(hint)
        perKinds = if (!p.getBoolean("predPersonal", true) || pwField || secretField || incognito || isBankApp(info.packageName ?: "")) ""
        else when (cls) {
            InputType.TYPE_CLASS_TEXT -> "eu" + (if (!accountLike) "p" else "")
            InputType.TYPE_CLASS_PHONE -> if (accountLike) "" else "p"
            InputType.TYPE_CLASS_NUMBER -> if (phoneHintRe.containsMatchIn(hint) && !accountLike) "p" else ""
            else -> ""
        }
        pendingPer = null
        PersonalStore.init(this)
        if (p.getBoolean("restored", false)) { // vừa khôi phục sao lưu: nạp lại từ đã học
            p.edit().remove("restored").apply()
            predVi = null; predEnModel = null
            PersonalStore.reload(this)
        }
        dblSpace = p.getBoolean("dblSpace", true)
        mixEn = p.getBoolean("mixEn", true) && p.getBoolean("predEn", true)
        eng.newTone = p.getBoolean("toneNew", true)
        dblOk = cls != InputType.TYPE_CLASS_NUMBER && cls != InputType.TYPE_CLASS_PHONE && cls != InputType.TYPE_CLASS_DATETIME && kind == 0 && v !in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )
        lastSpace = 0L
        // ô số / điện thoại / ngày giờ: vào thẳng bàn số.
        // ô chữ nhưng gợi ý cho thấy chỉ nhập số (ngày sinh, OTP, số tiền...): cũng vào bàn số, nhưng chỉ khi vừa chạm vào ô
        // (không phải ô tự khởi động lại), để người dùng đã bấm ABC thì không bị kéo ngược lại.
        val numericClass = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME
        // ô số nguyên (không dấu thập phân / dấu âm), ví dụ ô PIN: bàn số riêng cho gọn; ô số thập phân, điện thoại, ngày giờ cần thêm ký hiệu nên dùng trang số
        val pinClass = cls == InputType.TYPE_CLASS_NUMBER &&
            (info.inputType and (InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED)) == 0
        val hintKind = if (!numericClass && p.getBoolean("autoNum", true) && !restarting) numericHintKind(info, cls, v, hint) else 0
        val usePin = p.getBoolean("pinPad", true) && (pinClass || hintKind == 2)
        if (restarting && !numericClass && (kb.page == KeyboardView.Page.NUMBERS || kb.page == KeyboardView.Page.PIN) && numHintShown) {
            // ô chữ khởi động lại giữa chừng: giữ nguyên trang người dùng đang thấy
        } else {
            numHintShown = hintKind != 0
            kb.setPage(when {
                usePin -> KeyboardView.Page.PIN
                numericClass || hintKind != 0 -> KeyboardView.Page.NUMBERS
                else -> KeyboardView.Page.LETTERS
            })
        }
        action = info.imeOptions and EditorInfo.IME_MASK_ACTION
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) action = EditorInfo.IME_ACTION_NONE
        applyEnter()
        kb.shift = 0
        purgeClips()
        showQuick()
        showQrShot()
        if (!restarting) catchUpShots()
        after()
        kb.invalidate()
        insertScanned(info.packageName ?: "")
    }

    private var lang = "vi"

    private fun isBrowser(pkg: String) = pkg.startsWith("org.chromium.webapk.") || listOf(
        "com.android.chrome", "com.chrome.", "org.chromium.", "com.sec.android.app.sbrowser", "org.mozilla.",
        "com.microsoft.emmx", "com.brave.browser", "com.opera.", "com.coccoc.", "com.vivaldi.browser",
        "com.duckduckgo.mobile", "com.mi.globalbrowser", "com.android.browser", "com.kiwibrowser.", "com.UCMobile",
        "com.heytap.browser", "com.vivo.browser", "com.huawei.browser"
    ).any { pkg.startsWith(it) }

    /** Chữ trước con trỏ còn khớp với từ đang gõ không (người dùng chưa chạm sang chỗ khác, web chưa sửa ô). */
    private fun wordStillThere(ic: InputConnection): Boolean {
        val b = ic.getTextBeforeCursor(typedWord.length, 0)?.toString() ?: return true
        return b.isEmpty() && typedWord.isEmpty() || b == typedWord
    }

    /** Đưa từ đang gõ vào ô: [old] là phần đang có, [new] là phần cần có. */
    private fun showWord(ic: InputConnection, old: String, new: String) {
        if (!direct) {
            if (new.isEmpty()) ic.commitText("", 1) else ic.setComposingText(new, 1)
            return
        }
        var k = 0
        while (k < old.length && k < new.length && old[k] == new[k]) k++
        ic.beginBatchEdit()
        if (old.length > k) ic.deleteSurroundingText(old.length - k, 0)
        if (new.length > k) ic.commitText(new.substring(k), 1)
        ic.endBatchEdit()
        typedWord = new
    }

    private var pwField = false

    private fun predOn(): Boolean = !pwField &&
        getSharedPreferences("vikey", MODE_PRIVATE).getBoolean(if (lang == "en") "predEn" else "predVi", true)

    private fun applyEnter() {
        val en = lang == "en"
        when (action) {
            EditorInfo.IME_ACTION_GO -> kb.setEnter(if (en) "Go" else "Đi", true)
            EditorInfo.IME_ACTION_SEARCH -> kb.setEnter(if (en) "Search" else "Tìm", true)
            EditorInfo.IME_ACTION_SEND -> kb.setEnter(if (en) "Send" else "Gửi", true)
            EditorInfo.IME_ACTION_DONE -> kb.setEnter(if (en) "Done" else "Xong", true)
            EditorInfo.IME_ACTION_NEXT -> kb.setEnter(if (en) "Next" else "Tiếp", false)
            EditorInfo.IME_ACTION_PREVIOUS -> kb.setEnter(if (en) "Previous" else "Trước", false)
            else -> kb.setEnter(if (en) "return" else "xuống dòng", false)
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        cancelVoice()
        // nút dán nhanh chỉ hiện đúng 1 lần: bàn phím đã hiện kèm nó rồi thì thôi (nội dung vẫn nằm trong bảng ghi tạm)
        // (chỉ bỏ khi chip đã hiện đủ lâu; bàn phím bật tắt thoáng qua khi đổi ô nhập / đổi cửa sổ không làm mất chip)
        if (quickShown && SystemClock.uptimeMillis() - quickShownAt > 8000L) {
            pendingQuick = 0L; quickShown = false; if (::kb.isInitialized) kb.setQuick(null)
        }
        ui.removeCallbacks(trRun)
        flushPersonal()
        saveLearned()
        super.onFinishInputView(finishingInput)
    }

    override fun onFinishInput() {
        super.onFinishInput()
        currentInputConnection?.let { commit(it) }
    }

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (direct) {
            val ic = currentInputConnection
            if (!eng.isEmpty() && ic != null && (newSelStart != newSelEnd || newSelStart < oldSelStart - 1) && !wordStillThere(ic)) {
                eng.reset(); typedWord = ""
                refresh()
            }
        } else if (!eng.isEmpty() && (newSelStart != candidatesEnd || newSelEnd != candidatesEnd)) {
            eng.reset()
            currentInputConnection?.finishComposingText()
            refresh()
        }
        if (voiceOn || voicePaused) checkVoiceHostClear()
        trSchedule()
    }

    private var autoCapOn = true

    private fun caps() {
        if (!autoCapOn || pwField) { kb.autoCap(false); return }
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo ?: return
        if ((info.inputType and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) { kb.autoCap(false); return }
        kb.autoCap(ic.getCursorCapsMode(info.inputType) != 0)
    }

    private fun commit(ic: InputConnection) {
        if (!eng.isEmpty()) {
            if (!direct) { // gõ trực tiếp thì chữ đã nằm sẵn trong ô
                ic.setComposingText(eng.text(), 1)
                ic.finishComposingText()
            }
            eng.reset()
            typedWord = ""
        }
    }

    private var abbrevOn = true // thay từ viết tắt do người dùng tạo (tn -> Thái Nguyên)

    /**
     * Từ vừa gõ là một từ viết tắt đã tạo trong Cài đặt thì thay bằng nội dung đầy đủ (gọi khi bấm dấu cách / xuống dòng).
     * Không thay ở ô mật khẩu, email, địa chỉ web. Trả về true nếu đã thay (từ đã được chốt).
     */
    private fun expandAbbrev(ic: InputConnection): Boolean {
        if (!abbrevOn || pwField || !composingOn || eng.isEmpty()) return false
        val typed = eng.text()
        var full = Abbrev.find(this, typed) ?: Abbrev.find(this, eng.rawText()) ?: return false
        if (typed.isNotEmpty() && typed[0].isUpperCase() && full[0].isLowerCase()) full = full.replaceFirstChar { it.uppercaseChar() }
        if (!direct) {
            ic.setComposingText(full, 1)
            ic.finishComposingText()
        } else showWord(ic, if (wordStillThere(ic)) typedWord else "", full)
        eng.reset(); typedWord = ""
        justCommitted = ""
        return true
    }

    private var fixVi = true // tiếng Việt: trả lại chữ gốc khi gõ Telex / VNI nhầm ra chữ không phải tiếng Việt
    private var fixEn = true // English: tự sửa lỗi gõ nhầm hay gặp (teh -> the)

    /** Chốt từ khi gặp dấu cách / dấu câu / xuống dòng: từ không phải tiếng Việt thì trả lại đúng chữ đã gõ. */
    private fun commitWord(ic: InputConnection) {
        justCommitted = if (eng.isEmpty()) "" else eng.text()
        val back = if (composingOn && fixVi) eng.englishRestore() else null
        if (back != null) {
            justCommitted = back
            if (!direct) {
                ic.setComposingText(back, 1)
                ic.finishComposingText()
                eng.reset(); typedWord = ""
                return
            }
            if (wordStillThere(ic)) showWord(ic, typedWord, back)
        } else if (composingOn && fixEn && lang == "en" && !eng.isEmpty()) {
            val fixed = EnFix.fix(eng.text())
            if (fixed != null) {
                justCommitted = fixed
                if (!direct) {
                    ic.setComposingText(fixed, 1)
                    ic.finishComposingText()
                    eng.reset(); typedWord = ""
                    return
                }
                if (wordStillThere(ic)) showWord(ic, typedWord, fixed)
            }
        }
        commit(ic)
    }

    private var sugRaw: List<String> = listOf("", "", "")
    /** Chữ bộ gõ vừa chốt: đọc từ ô nhập có thể trễ / thiếu ký tự cuối, nên học theo chữ này cho đủ. */
    private var justCommitted = ""

    // ---------- gợi ý email / số điện thoại / tên đăng nhập ----------
    private var perKinds = ""                       // loại được phép ở ô hiện tại: e email, u tên đăng nhập, p số điện thoại ("" = tắt)
    private var userField = false                   // ô giống ô tên đăng nhập / email
    private var pendingPer: Pair<Char, String>? = null // mục hợp lệ đang nằm trước con trỏ, sẽ được học khi gõ xong (dấu cách / xuống dòng / rời ô)
    private var sugKind = BooleanArray(3)           // ô gợi ý nào là gợi ý cá nhân
    // ô chữ nhưng nội dung chỉ là số: ngày sinh, số tiền, số điện thoại (cần trang số có / - ( ) .)
    private val numHintRe = Regex("ngày sinh|ngay sinh|ngày tháng|ngay thang|dd/mm|date of birth|\\bdob\\b|birthday|số tiền|so tien|\\bamount\\b|số điện thoại|so dien thoai|\\bphone\\b")
    // mã chỉ gồm chữ số: PIN, OTP / mã xác thực, CCCD / CMND (bàn số riêng)
    private val pinHintRe = Regex("\\bpin\\b|mã pin|passcode|\\botp\\b|mã otp|mã xác|ma xac|verification code|cccd|cmnd|căn cước|can cuoc")
    // gợi ý cho thấy ô nhận cả chữ: không chuyển sang bàn số
    private val textHintRe = Regex("nội dung|noi dung|ghi chú|ghi chu|lời nhắn|loi nhan|mô tả|mo ta|message|\\bnote\\b|tìm|tim kiếm|search|địa chỉ|dia chi|họ tên|ho ten|\\bname\\b|email")
    private var numHintShown = false

    /** 0: giữ bàn chữ, 1: trang số, 2: bàn số riêng (mã PIN / OTP / CCCD). */
    private fun numericHintKind(info: EditorInfo, cls: Int, v: Int, hint: String): Int {
        if (cls != InputType.TYPE_CLASS_TEXT) return 0
        if (info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0) return 0
        if (hint.isBlank() || textHintRe.containsMatchIn(hint)) return 0
        if (pinHintRe.containsMatchIn(hint)) {
            // mã PIN hay khai báo kiểu mật khẩu chữ: vẫn là ô chỉ nhập số
            val ok = v == InputType.TYPE_TEXT_VARIATION_NORMAL || v == InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT ||
                v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            return if (ok) 2 else 0
        }
        if (v != InputType.TYPE_TEXT_VARIATION_NORMAL && v != InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT) return 0
        return if (numHintRe.containsMatchIn(hint)) 1 else 0
    }

    private val userHintRe = Regex("user ?name|login|đăng nhập|dang nhap|tên đăng|ten dang|tên tài khoản")
    private val secretHintRe = Regex("tài khoản|tai khoan|stk|account|\\bthẻ\\b|card|cccd|cmnd|otp|\\bpin\\b|mật|password|passcode|cvv|iban|swift")
    private val phoneHintRe = Regex("điện thoại|dien thoai|sđt|sdt|phone|mobile|di động|zalo")
    private val bankKeys = listOf("bank", "vcb", "bidv", "techcom", "mbbank", "vpbank", "acb.", "sacom", "tpb", "agribank",
        "vietin", "shbank", "ocb", "msb", "hdbank", "vib.", "momo", "zalopay", "viettelpay", "vnpay", "napas")

    private fun isBankApp(pkg: String): Boolean { val s = pkg.lowercase(); return bankKeys.any { it in s } }

    /** Đoạn chữ liền trước con trỏ (đến khoảng trắng gần nhất): email, số điện thoại, tên đăng nhập đang gõ dở. */
    private fun tokenBefore(ic: InputConnection): String {
        val b = ic.getTextBeforeCursor(64, 0)?.toString() ?: return ""
        var i = b.length
        while (i > 0 && !b[i - 1].isWhitespace()) i--
        return b.substring(i)
    }

    private fun classifyPersonal(tok: String): Pair<Char, String>? {
        val t = tok.trimEnd('.', ',', ';', ':', '!', '?')
        if (t.isEmpty() || t.length > 64) return null
        return when {
            'e' in perKinds && PersonalStore.isEmail(t) -> PersonalStore.EMAIL to t
            'p' in perKinds && PersonalStore.isPhone(t) -> PersonalStore.PHONE to t
            'u' in perKinds && PersonalStore.isUser(t) && (userField || (t.any { it.isDigit() } && t.any { it.isLetter() })) -> PersonalStore.USER to t
            else -> null
        }
    }

    private var perMatches: List<PersonalStore.Item> = emptyList()   // mục cá nhân khớp chữ đang gõ (cho cả dải gợi ý lẫn vuốt lên)
    private var perTokLen = 0

    /**
     * Cập nhật mục chờ học và trả về các gợi ý cá nhân khớp với chữ đang gõ cho dải gợi ý.
     * [before]: văn bản trước con trỏ đã đọc sẵn (đọc một lần cho cả lượt, tránh gọi sang ứng dụng nhiều lần mỗi phím).
     */
    private fun personalRefresh(before: String): List<PersonalStore.Item> {
        pendingPer = null; perMatches = emptyList(); perTokLen = 0
        if (perKinds.isEmpty()) return emptyList()
        val tok = before.takeLast(64).takeLastWhile { !it.isWhitespace() }
        perTokLen = tok.length
        pendingPer = classifyPersonal(tok)
        val kinds = StringBuilder()
        if (tok.isEmpty()) {
            // ô tên đăng nhập / email còn trống: gợi ý các mục hay dùng nhất
            if (!userField) return emptyList()
            if ('e' in perKinds) kinds.append(PersonalStore.EMAIL)
            if ('u' in perKinds) kinds.append(PersonalStore.USER)
        } else if (tok.length >= 2) {
            val digits = tok[0].isDigit() || tok[0] == '+'
            if ('p' in perKinds && digits && tok.length >= 3) kinds.append(PersonalStore.PHONE)
            if (!digits || tok.any { it.isLetter() }) {
                // ô email / tên đăng nhập: gợi ý từ 2 ký tự; ô thường: cần ít nhất 4 ký tự (hoặc đã có @) để khỏi gợi ý nhầm khi viết văn
                if ('e' in perKinds && (userField || '@' in tok || tok.length >= 4)) kinds.append(PersonalStore.EMAIL)
                if ('u' in perKinds && (userField || tok.length >= 4)) kinds.append(PersonalStore.USER)
            }
        }
        if (kinds.isEmpty()) return emptyList()
        perMatches = PersonalStore.match(tok, kinds.toString(), 3, if (userField) 1 else 2)
        return if (kb.predOn && tok.length >= 2) perMatches.take(2) else emptyList()
    }

    /** Phím chữ để đặt nhãn vuốt lên của mục cá nhân: chữ kế tiếp chưa gõ, không có thì lùi về chữ đã gõ. */
    private fun personalKey(value: String, typedLen: Int, taken: Set<Char>): Char? {
        for (i in typedLen until value.length) { val c = value[i].lowercaseChar(); if (c in 'a'..'z' && c !in taken) return c }
        for (i in minOf(typedLen, value.length) - 1 downTo 0) { val c = value[i].lowercaseChar(); if (c in 'a'..'z' && c !in taken) return c }
        return null
    }

    /** Học mục đang chờ (đã gõ xong). */
    private fun flushPersonal() {
        if (pendingPer == null && perKinds.isEmpty()) return   // ô không học email / số / tên đăng nhập: khỏi gọi sang ứng dụng khác mỗi lần gõ dấu cách
        // đọc lại chữ trước con trỏ ngay lúc chốt: nhiều app trả chữ trễ một ký tự (mất số 1 ở cuối "tranquochuy1")
        val fresh = currentInputConnection?.let { classifyPersonal(tokenBefore(it)) }
        val p = fresh ?: pendingPer ?: return
        pendingPer = null
        PersonalStore.learn(p.first, p.second)
        // mảnh chữ của email / tên đăng nhập không phải từ thường: gỡ khỏi bộ học từ nếu đã lỡ học
        predVi?.purgePersonal(); predEnModel?.purgePersonal()
    }

    /** Đưa gợi ý cá nhân lên dải gợi ý (ô rộng hơn để hiện đủ), phần còn lại giữ như cũ. */
    private fun applyStrip(per: List<PersonalStore.Item>, raw: List<String>, shown: List<String>) {
        val kinds = BooleanArray(3)
        if (per.isEmpty()) {
            sugKind = kinds; sugRaw = raw
            kb.setSuggestions(shown, 0)
            return
        }
        val n = minOf(per.size, 2)
        val outRaw = raw.toMutableList(); val outShown = shown.toMutableList()
        while (outRaw.size < 3) outRaw.add("")
        while (outShown.size < 3) outShown.add("")
        for (i in 0 until n) { outRaw[i] = per[i].value; outShown[i] = per[i].value; kinds[i] = true }
        if (n == 2) { outRaw[2] = ""; outShown[2] = "" }
        sugKind = kinds; sugRaw = outRaw
        kb.setSuggestions(outShown, if (n == 2) 2 else 1)
    }

    /** Chọn một gợi ý cá nhân: thay phần đang gõ dở bằng nguyên email / số / tên đăng nhập (không thêm dấu cách). */
    private fun putPersonal(ic: InputConnection, value: String, allowEmpty: Boolean = false) {
        commitWord(ic)
        val tok = tokenBefore(ic)
        if (tok.isEmpty() && !allowEmpty || tok.isNotEmpty() && !value.startsWith(tok, ignoreCase = true)) { after(); return }
        ic.beginBatchEdit()
        if (tok.isNotEmpty()) ic.deleteSurroundingText(tok.length, 0)
        ic.commitText(value, 1)
        ic.endBatchEdit()
        PersonalStore.touch(value)
        pendingPer = null
        typedWord = ""
        after()
    }

    private var predVi: Predictor? = null
    private var predEnModel: Predictor? = null
    private var learnOk = false // ô hiện tại được phép học từ
    private var mixEn = true    // gõ tiếng Việt vẫn gợi ý (vuốt lên) vài từ English mình hay viết

    private fun userFile(en: Boolean) = java.io.File(noBackupFilesDir, if (en) "learned_en.txt" else "learned_vi.txt")

    private fun assetLines(name: String): List<String> =
        try { assets.open("dict/$name").bufferedReader(Charsets.UTF_8).readLines() } catch (e: Exception) { emptyList() }

    @Synchronized
    private fun predictor(en: Boolean): Predictor {
        PersonalStore.init(this)
        (if (en) predEnModel else predVi)?.let { return it }
        val p = Predictor(!en)
        for (w in if (en) Dict.enWords else Dict.viWords) p.addWord(w)
        try {
            assets.open(if (en) "dict/en_phrases.txt" else "dict/vi_phrases.txt").bufferedReader(Charsets.UTF_8)
                .useLines { p.loadCorpus(it) }
        } catch (e: Exception) { }
        // từ điển mở rộng: câu quen dùng, từ thông dụng, tên riêng / địa danh / hãng xe
        if (!en) p.loadCorpus(assetLines("vi_phrases2.txt").asSequence())
        for (l in assetLines(if (en) "en_common.txt" else "vi_words.txt")) for (w in l.split(' ')) if (w.isNotEmpty()) p.addWord(w)
        val names = assetLines("proper.txt")
        for (n in names) p.addProper(n)
        Predictor.registerProper(names)
        p.loadUser(userFile(en))
        if (en) predEnModel = p else predVi = p
        return p
    }

    /** Lưu từ đã học: chụp dữ liệu ở đây, ghi file ở luồng nền ([sync] chỉ dùng lúc tắt dịch vụ). */
    private fun saveLearned(sync: Boolean = false) {
        predVi?.save(userFile(false), sync); predEnModel?.save(userFile(true), sync)
        PersonalStore.save(sync)
    }

    // từ vừa học ở dấu cách gần nhất: xoá lùi sửa ngay từ đó thì gỡ lần học (gõ nhầm không được nhớ)
    private var recentWord = ""
    private var recentAt = 0L

    /** Trước khi xoá một ký tự: nếu chữ ngay trước con trỏ chính là từ vừa học và bạn đang sửa nó thì gỡ lần học đó. */
    private fun forgetIfEditing(ic: InputConnection) {
        val w = recentWord
        if (w.isEmpty()) return
        if (SystemClock.uptimeMillis() - recentAt > 20000L) { recentWord = ""; return }
        val b = ic.getTextBeforeCursor(w.length, 0)?.toString() ?: return
        if (!b.lowercase().endsWith(w)) return
        recentWord = ""
        predictor(lang == "en").forgetLast(w)
        if (lang != "en") predEnModel?.forgetLast(w)
    }

    /** Gọi ngay sau khi một từ vừa được chốt (trước khi chèn dấu cách / dấu câu). */
    private fun learnLast() {
        if (!learnOk) return
        var before = currentInputConnection?.getTextBeforeCursor(60, 0)?.toString() ?: return
        // nhiều app trả chữ trễ: từ đọc được thiếu ký tự cuối (\"Tranquo\" thay vì \"Tranquoc\"): vá lại bằng chữ bộ gõ đã chốt
        val jc = justCommitted; justCommitted = ""
        if (jc.isNotEmpty() && jc.all { it.isLetter() } && !before.endsWith(jc)) {
            val stale = before.takeLastWhile { it.isLetter() }
            if (stale.length < jc.length && jc.startsWith(stale, ignoreCase = true))
                before = before.dropLast(stale.length) + jc
        }
        if (before.isEmpty() || !before.last().isLetter()) return
        // mảnh của email / địa chỉ (có @): không học từng mảnh như từ thường
        val glued = before.takeLastWhile { !it.isWhitespace() }
        if ('@' in glued || '_' in glued || (glued.any { it.isDigit() } && glued.any { it.isLetter() })) return
        val t = Predictor.context(before)
        if (t.isEmpty()) return
        // chữ gốc + có đứng giữa câu không: để nhận ra tên riêng / địa danh / thương hiệu hay viết hoa
        val rawW = java.text.Normalizer.normalize(before.takeLastWhile { it.isLetter() }, java.text.Normalizer.Form.NFC)
        val head = before.dropLast(rawW.length).trimEnd(' ')
        val mid = head.isNotEmpty() && head.last() !in ".!?…:\n"
        val model = predictor(lang == "en")
        model.learn(t.dropLast(1), t.last(), false, if (rawW.lowercase() == t.last()) rawW else null, mid)
        if (model.lastLearned() == t.last()) { recentWord = t.last(); recentAt = SystemClock.uptimeMillis() }
        // đang gõ tiếng Việt mà chữ vừa chốt là English (bộ gõ đã trả lại chữ gốc): học cả vào bộ English để gợi ý vuốt lên
        if (lang != "en" && mixEn) {
            val w = t.last()
            if (w.length >= 3 && w.all { it in 'a'..'z' } && !VietCheck.isValid(w)) {
                val en = predictor(true)
                en.learn(t.dropLast(1), w, true)
                if (en.pending >= 30) saveLearned()
            }
        }
        if (model.pending >= 30) saveLearned() // lưu dần (ở luồng nền), phòng khi bàn phím bị hệ thống tắt
    }

    /**
     * Từ vuốt lên: bộ đang dùng (từ đơn lẫn cụm). Đang gõ tiếng Việt thì thêm tối đa 2 từ English mình hay viết vào các phím còn trống;
     * chữ đang gõ không phải đầu của từ tiếng Việt nào thì gợi ý thêm từ English thông dụng.
     */
    private fun flickWords(model: Predictor, ctx: List<String>, typed: String): Map<Char, String> {
        val main = model.flick(ctx, typed)
        if (lang == "en" || !mixEn) return main
        val raw = eng.rawText()
        val en = predictor(true)
        var out: Map<Char, String> = main
        val extra = en.flickUser(ctx, raw, main.keys, 2)
        if (extra.isNotEmpty()) out = out + extra
        if (main.isEmpty() && raw.length >= 3) {
            val common = en.flick(ctx, raw, 4)
            for ((c, w) in common) if (c !in out) out = out + (c to w)
        }
        return out
    }

    /** Học cả câu nói bằng giọng: mỗi câu tính riêng, mỗi từ kèm các từ đứng trước. */
    private fun learnText(s: String) {
        if (!learnOk) return
        val model = predictor(lang == "en")
        for (part in s.split('.', '!', '?', '\n', ',', ';', ':')) {
            val t = Predictor.context(part)
            for (i in t.indices) model.learn(t.subList(0, i), t[i])
        }
        if (model.pending >= 30) saveLearned()
    }

    private fun refresh() {
        trSchedule()
        // đọc văn bản trước con trỏ MỘT lần cho cả lượt (mỗi lần đọc là một lần gọi sang ứng dụng khác, có thể chậm)
        val b80 = currentInputConnection?.getTextBeforeCursor(80, 0)?.toString() ?: ""
        val per = personalRefresh(b80)
        if (!composingOn || (!kb.predOn && !kb.flickOn)) {
            applyStrip(per, listOf("", "", ""), listOf("", "", ""))
            kb.setFlick(emptyMap())
            return
        }
        val model = predictor(lang == "en")
        val typed = eng.text()
        var before = b80
        if (typed.isNotEmpty()) before = if (before.endsWith(typed)) before.dropLast(typed.length) else before.dropLastWhile { it.isLetter() }
        val ctx = Predictor.context(before)
        // vuốt lên chọn từ: chạy được cả khi tắt dải gợi ý
        if (!kb.flickOn) kb.setFlick(emptyMap())
        else {
            val m = LinkedHashMap<Char, String>()
            // email / tên đăng nhập đã nhớ: hiện NGUYÊN chuỗi, ưu tiên hơn từ thường
            for (item in perMatches) {
                val c = personalKey(item.value, perTokLen, m.keys) ?: continue
                m[c] = item.value
            }
            for ((c, w) in flickWords(model, ctx, typed)) {
                if (m.size >= 5) break   // tối đa 5 từ vuốt lên
                if (c in m) continue
                val p = Predictor.pretty(w)
                m[c] = if (typed.isNotEmpty() && typed[0].isUpperCase()) p.replaceFirstChar { it.uppercaseChar() } else p
            }
            kb.setFlick(m)
        }
        if (!kb.predOn) {
            applyStrip(emptyList(), listOf("", "", ""), listOf("", "", ""))
            return
        }
        val raw: List<String>
        val shown: List<String>
        if (typed.isNotEmpty()) {
            val c = model.complete(ctx, typed, 2).map { Predictor.pretty(it) }
            raw = listOf(typed, c.getOrElse(0) { "" }, c.getOrElse(1) { "" })
            shown = listOf("\u201C$typed\u201D") + raw.drop(1).map { w ->
                if (w.isNotEmpty() && typed[0].isUpperCase()) w.replaceFirstChar { it.uppercaseChar() } else w
            }
        } else {
            var c = model.next(ctx).map { Predictor.pretty(it) }
            if (c.isEmpty()) c = if (lang == "en") listOf("I", "The", "Thanks") else listOf("tôi", "xin chào", "cảm ơn")
            if (kb.shift > 0) c = c.map { w -> w.replaceFirstChar { it.uppercaseChar() } }
            raw = List(3) { c.getOrElse(it) { "" } }
            shown = raw
        }
        applyStrip(per, raw, shown)
    }

    private fun after() { caps(); refresh() }

    override fun onChar(c: Char) {
        dropUndo()
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        if (composingOn && (c.isLetter() || (eng.plain && c == '\'') || (!eng.plain && !eng.telex && c.isDigit()))) {
            if (direct && !eng.isEmpty() && !wordStillThere(ic)) eng.reset()
            if (eng.isEmpty()) adoptWord(ic, c)
            val old = if (eng.isEmpty()) "" else typedWord
            if (eng.push(c)) {
                showWord(ic, old, eng.text())
                refresh()
                return
            }
        }
        commitWord(ic)
        if (!c.isLetter() && !c.isDigit() && c != '@' && c != '_') learnLast()
        ic.commitText(c.toString(), 1)
        after()
    }

    /**
     * Phím dấu / phím biến đổi mà gõ vào từ đã chốt (đã bấm dấu cách rồi xoá lùi, hoặc chạm con trỏ về cuối từ)
     * phải sửa được từ đó: nạp lại từ ngay trước con trỏ vào engine để thêm hoặc đổi dấu, không cần xoá cả từ.
     */
    private fun adoptWord(ic: InputConnection, c: Char) {
        if (eng.plain) return
        val lower = c.lowercaseChar()
        val modifier = if (eng.telex) lower in "sfrxjzwaeod" else c.isDigit()
        if (!modifier) return
        val before = ic.getTextBeforeCursor(12, 0)?.toString() ?: return
        var i = before.length
        while (i > 0 && before[i - 1].isLetter()) i--
        val w = before.substring(i)
        if (w.isEmpty() || (i == 0 && before.length >= 12)) return
        val after = ic.getTextAfterCursor(1, 0)?.toString() ?: ""
        if (after.isNotEmpty() && after[0].isLetter()) return // con trỏ đang ở giữa từ
        if (!eng.load(w)) return
        if (direct) {
            typedWord = w
        } else {
            // đưa từ cũ về dạng đang gõ dở (composing) để dấu mới thay thế được
            ic.beginBatchEdit()
            ic.deleteSurroundingText(w.length, 0)
            ic.setComposingText(eng.text(), 1)
            ic.endBatchEdit()
        }
    }

    // ---------- xoá cả từ + hoàn tác ----------
    private var undoText = ""     // nội dung đã vuốt xoá, chờ hoàn tác
    private var undoPrev = ""
    private var undoTail = ""     // chữ trước con trỏ ngay sau khi xoá, để biết con trỏ chưa bị dời
    private var delSnapWord = ""
    private var delSnapSel = ""
    private var secretField = false

    private fun dropUndo() {
        if (undoText.isEmpty()) return
        undoText = ""
        if (::kb.isInitialized) kb.setUndo(false)
    }

    /** Đoạn cuối gồm một từ và khoảng trắng theo sau (hoặc đúng một dấu xuống dòng). */
    private fun lastWord(s: String): String {
        if (s.isEmpty()) return ""
        if (s.last() == '\n') return "\n"
        var i = s.length
        while (i > 0 && s[i - 1].isWhitespace() && s[i - 1] != '\n') i--
        while (i > 0 && !s[i - 1].isWhitespace()) i--
        return s.substring(i)
    }

    private var delPreBefore = ""   // chữ trước con trỏ lúc chạm xuống phím xoá (để trả lại nếu hoá ra là cú vuốt lên đổi giao diện)

    override fun onDelCancel() {
        val ic = currentInputConnection ?: return
        val snap = delPreBefore
        val sel = delSnapSel
        commit(ic)
        val cur = ic.getTextBeforeCursor(40, 0)?.toString() ?: return
        if (sel.isEmpty() && cur == snap) return
        ic.beginBatchEdit()
        if (cur.isNotEmpty()) ic.deleteSurroundingText(cur.length, 0)
        ic.commitText(snap + sel, 1)
        ic.endBatchEdit()
        dropUndo()
        after()
    }

    override fun onDelStart() {
        val ic = currentInputConnection ?: return
        delPreBefore = ic.getTextBeforeCursor(40, 0)?.toString() ?: ""
        delSnapSel = ic.getSelectedText(0)?.toString() ?: ""
        delSnapWord = lastWord(ic.getTextBeforeCursor(200, 0)?.toString() ?: "")
        undoPrev = undoText
        dropUndo()
    }

    /** [first]: lần đầu trong một cú vuốt; lúc chạm xuống phím xoá đã xoá sẵn 1 ký tự (hoặc phần bôi đen). */
    override fun onDeleteWord(first: Boolean) {
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        commit(ic)
        val removed: String
        val oneChar = delSnapWord.isNotEmpty() && delSnapWord.codePointCount(0, delSnapWord.length) == 1
        if (first && delSnapSel.isEmpty() && oneChar) {
            removed = delSnapWord // ký tự vừa xoá đã là trọn "từ"
        } else {
            val before = ic.getTextBeforeCursor(200, 0)?.toString() ?: ""
            val w = lastWord(before)
            if (w.isNotEmpty()) ic.deleteSurroundingText(w.length, 0)
            removed = when {
                first && delSnapSel.isNotEmpty() -> w + delSnapSel
                first && delSnapWord.isNotEmpty() -> delSnapWord
                else -> w
            }
        }
        undoText = removed + (if (first) undoPrev else undoText)
        if (secretField) undoText = "" // ô mật khẩu: không giữ lại gì
        undoTail = ic.getTextBeforeCursor(20, 0)?.toString() ?: ""
        kb.setUndo(undoText.isNotEmpty())
        after()
    }

    override fun onQr() {
        dropUndo()
        currentInputConnection?.let { commit(it) }
        val pkg = currentInputEditorInfo?.packageName ?: ""
        startActivity(
            Intent(this, QrActivity::class.java).putExtra(QrActivity.EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    /** Quay lại từ màn quét QR và đã chọn "Chèn": đưa nội dung vào ô đang gõ. */
    private fun insertScanned(pkg: String) {
        val t = QrActivity.take(pkg) ?: return
        ui.postDelayed({
            val ic = currentInputConnection ?: return@postDelayed
            commit(ic)
            ic.commitText(t, 1)
            after()
        }, 200)
    }

    override fun onUndo() {
        val ic = currentInputConnection ?: return
        val t = undoText
        undoText = ""
        if (t.isEmpty()) return
        commit(ic)
        if ((ic.getTextBeforeCursor(20, 0)?.toString() ?: "") != undoTail) {
            Toast.makeText(this, "Con trỏ đã đổi chỗ nên không hoàn tác.", Toast.LENGTH_SHORT).show()
            return
        }
        ic.commitText(t, 1)
        after()
    }

    override fun onDelete() {
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        if (direct && !eng.isEmpty() && !wordStillThere(ic)) eng.reset()
        // đang bôi đen (hoặc web đang gợi ý sẵn phần đuôi) thì để phím xoá làm việc bình thường
        if (direct && !eng.isEmpty() && !ic.getSelectedText(0).isNullOrEmpty()) eng.reset()
        if (!eng.isEmpty()) {
            val old = typedWord
            eng.backspace()
            showWord(ic, old, eng.text())
        } else {
            forgetIfEditing(ic)
            sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
        }
        after()
    }

    /**
     * Chạm hai lần dấu cách = ". ". Không đọc lại văn bản của ứng dụng để quyết định (nhiều ứng dụng trả về
     * dữ liệu trễ nên hay lỗi): ghi nhớ ngay lúc gõ dấu cách đầu xem nó có đứng sau một từ không.
     * Mọi phím khác (chữ, xoá, xuống dòng, gợi ý, emoji...) đều xoá trạng thái này.
     */
    override fun onSpace() {
        dropUndo()
        val ic = currentInputConnection ?: return
        val hadWord = !eng.isEmpty()
        val expanded = expandAbbrev(ic)
        if (!expanded) commitWord(ic)
        flushPersonal()
        if (!expanded) learnLast()
        val now = SystemClock.uptimeMillis()
        if (dblOk && dblSpace && lastSpace != 0L && lastSpaceElig && now - lastSpace < 500) {
            val b = ic.getTextBeforeCursor(1, 0)?.toString() ?: ""
            if (b.isEmpty() || b == " ") {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                ic.endBatchEdit()
                lastSpace = 0L
                lastSpaceElig = false
                after()
                if (autoCapOn) kb.autoCap(true)
                return
            }
        }
        var elig = hadWord
        if (!elig) {
            val b = ic.getTextBeforeCursor(1, 0)?.toString() ?: ""
            elig = b.isNotEmpty() && b[0] !in " \n\t.!?…,;:" && !Character.isSurrogate(b[0])
        }
        ic.commitText(" ", 1)
        lastSpace = now
        lastSpaceElig = dblOk && dblSpace && elig
        after()
    }

    override fun onEnter() {
        dropUndo()
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        val expanded = expandAbbrev(ic)
        if (!expanded) commitWord(ic)
        flushPersonal()
        if (!expanded) learnLast()
        if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
        after()
    }

    override fun onSuggest(i: Int) {
        dropUndo()
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        if (i in 0..2 && sugKind[i]) {
            val v = sugRaw.getOrNull(i) ?: return
            if (v.isNotEmpty()) putPersonal(ic, v)
            return
        }
        var w = sugRaw.getOrNull(i) ?: return
        if (w.isEmpty()) return
        if (i > 0) {
            val typed = eng.text()
            val cap = if (typed.isNotEmpty()) typed[0].isUpperCase() else kb.shift > 0
            if (cap) w = w.replaceFirstChar { it.uppercaseChar() }
        }
        putWord(ic, w)
    }

    /** Vuốt lên trên phím chữ: chèn từ tiên đoán đang hiện trên phím đó. */
    override fun onFlick(word: String) {
        dropUndo()
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        if (kb.shift == 1) kb.shift = 0
        if (PersonalStore.has(word)) { putPersonal(ic, word, true); return }   // email / tên đăng nhập: điền nguyên chuỗi, không thêm dấu cách
        putWord(ic, word)
    }

    /** Thay phần đang gõ dở bằng từ [w] (hoặc chèn mới), kèm dấu cách. */
    private fun putWord(ic: InputConnection, w: String) {
        if (!eng.isEmpty()) {
            if (direct) showWord(ic, if (wordStillThere(ic)) typedWord else "", w)
            else {
                ic.setComposingText(w, 1)
                ic.finishComposingText()
            }
            eng.reset()
            typedWord = ""
        } else {
            ic.commitText(w, 1)
        }
        justCommitted = w.takeIf { ' ' !in it } ?: ""
        learnLast()
        ic.commitText(" ", 1)
        after()
    }

    override fun onMenu(id: Int) {
        val p = getSharedPreferences("vikey", MODE_PRIVATE)
        when (id) {
            0 -> {
                requestHideSelf(0)
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            1 -> {
                currentInputConnection?.let { commit(it) }
                lang = if (lang == "vi") "en" else "vi"
                eng.plain = lang == "en"; eng.reset()
                p.edit().putString("lang", lang).apply()
                kb.langOverride = null   // bạn tự đổi ngôn ngữ: theo lựa chọn của bạn, không tự đổi lại trong ô này
                kb.applyPrefs(p, predOn())
                kb.flashLang()
                applyEnter(); refresh()
            }
            2 -> {
                currentInputConnection?.let { commit(it) }
                eng.telex = !eng.telex; kb.telex = eng.telex
                p.edit().putString("method", if (eng.telex) "telex" else "vni").apply()
                refresh()
            }
            3 -> {
                val key = if (lang == "en") "predEn" else "predVi"
                val v = !p.getBoolean(key, true)
                p.edit().putBoolean(key, v).apply()
                kb.setPred(v) // bật/tắt luôn dải gợi ý từ
                refresh()
            }
            6 -> {
                autoCapOn = !autoCapOn; kb.autoCapOn = autoCapOn
                p.edit().putBoolean("autoCap", autoCapOn).apply()
                caps()
            }
            4 -> { kb.haptic = !kb.haptic; p.edit().putBoolean("haptic", kb.haptic).apply() }
            5 -> (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }
    }

    override fun onEmoji(e: String) {
        dropUndo()
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        commit(ic)
        ic.commitText(e, 1)
        after()
    }

    override fun onText(s: String) {
        dropUndo()
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        commit(ic)
        ic.commitText(s, 1)
        after()
    }

    override fun onCursor(steps: Int) {
        val ic = currentInputConnection ?: return
        lastSpace = 0L
        commit(ic)
        val code = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        repeat(kotlin.math.abs(steps)) { sendDownUpKeyEvents(code) }
    }

    @Suppress("DEPRECATION")
    override fun onGlobe(long: Boolean) {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        if (long) { imm.showInputMethodPicker(); return }
        onMenu(1) // chạm phím địa cầu: đổi ngôn ngữ Việt <-> English
    }

    // ---------- nhận diện giọng nói (Google) ----------
    private var recognizer: SpeechRecognizer? = null
    private var voiceOn = false        // bộ nhận diện đang chạy
    private var voicePaused = false    // đang tạm dừng: màn ghi âm còn mở, micro nghỉ
    private var voiceStop = 0          // 0 không, 1 chờ kết quả để tạm dừng, 2 chờ kết quả để đóng, 3 chờ kết quả để gửi luôn
    private var voiceCap = false
    private var voiceAuto = true       // tự thêm dấu chấm, phẩy theo ngữ cảnh
    private var sendHinted = false
    private var voiceSeq = 0           // mã phiên nhận diện: kết quả trễ của phiên đã dừng bị bỏ, không chèn lại chữ cũ
    private var voiceSawText = false   // ô nhập đang có chữ (để biết khi nào app chủ vừa xoá sạch ô, vd bấm Gửi trong Zalo)

    private fun fieldHasText(ic: InputConnection): Boolean =
        (ic.getTextBeforeCursor(1, 0)?.length ?: 0) > 0 || (ic.getTextAfterCursor(1, 0)?.length ?: 0) > 0

    /** Đang ghi âm mà ô nhập bỗng trống hẳn (app chủ vừa gửi tin và xoá ô): dừng ghi âm luôn, không chèn lại chữ cũ. */
    private fun checkVoiceHostClear() {
        val ic = currentInputConnection ?: return
        if (fieldHasText(ic)) { voiceSawText = true; return }
        if (!voiceSawText) return
        voiceSawText = false
        ui.removeCallbacks(voiceGuard)
        try { recognizer?.cancel() } catch (e: Exception) { }   // cancel: bỏ luôn kết quả đang chờ, khác stopListening
        eng.reset(); typedWord = ""
        ic.finishComposingText()
        endVoice()
        after()
    }

    private val voiceGuard = Runnable {
        // bộ nhận diện không trả kết quả: tự thoát chờ để không kẹt màn hình
        if (voiceOn) {
            val m = voiceStop
            if (m == 2 || m == 3) {
                currentInputConnection?.finishComposingText() // giữ chữ tạm đang hiện nếu dịch vụ không trả kết quả cuối
                endVoice(); if (m == 3) sendNow()
            } else enterVoicePause()
        }
    }

    /** Nút micro trên thanh công cụ: đang nghe thì tạm dừng, đang tạm dừng thì nói tiếp. */
    override fun onMic() {
        if (voicePaused) { startVoice(); return }
        if (voiceOn) { onVoicePause(); return }
        openVoicePaused()
    }

    /** Đã có quyền micro chưa; chưa có thì nhắc và mở màn xin quyền. */
    private fun micPermissionOk(): Boolean {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) return true
        Toast.makeText(this, "Hãy cấp quyền micro cho VietKey, rồi chạm lại biểu tượng micro.", Toast.LENGTH_LONG).show()
        startActivity(Intent(this, MicPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return false
    }

    /** Vào màn ghi âm nhưng CHƯA ghi: micro nghỉ, chạm nút giữa hoặc sóng âm để bắt đầu nói. */
    private fun openVoicePaused() {
        if (voiceOn || voicePaused) return
        if (currentInputConnection == null) return
        if (!micPermissionOk()) return
        commit(currentInputConnection)
        voiceCap = kb.shift > 0
        kb.setListening(true)
        voicePaused = true
        kb.setVoicePaused(true, true)   // trạng thái đầu: "Chạm để bắt đầu"
    }

    override fun onVoicePause() {
        if (!voiceOn) return
        voiceStop = 1
        try { recognizer?.stopListening() } catch (e: Exception) { enterVoicePause(); return }
        ui.removeCallbacks(voiceGuard); ui.postDelayed(voiceGuard, 3000)
    }

    override fun onVoiceResume() { if (voicePaused) startVoice() }

    /** Nút X: giữ chữ đã nhận rồi tắt hẳn màn ghi âm. */
    override fun onVoiceClose() {
        if (!voiceOn) { endVoice(); return }
        voiceStop = 2
        try { recognizer?.stopListening() } catch (e: Exception) { endVoice(); return }
        ui.removeCallbacks(voiceGuard); ui.postDelayed(voiceGuard, 3000)
    }

    /** Nút Xóa trên màn ghi âm: bỏ kết quả đang chờ, xoá hết chữ trong ô nhập rồi tạm dừng; bấm nút micro để ghi âm lại. */
    override fun onVoiceClear() {
        ui.removeCallbacks(voiceGuard)
        try { recognizer?.cancel() } catch (e: Exception) { }
        releaseRecognizer()
        eng.reset(); typedWord = ""
        voiceSawText = false
        val ic = currentInputConnection
        if (ic != null) {
            ic.beginBatchEdit()
            ic.commitText("", 1) // bỏ đoạn chữ tạm đang hiện (hoặc phần đang bôi đen)
            val b = ic.getTextBeforeCursor(100000, 0)?.length ?: 0
            val a = ic.getTextAfterCursor(100000, 0)?.length ?: 0
            if (b > 0 || a > 0) ic.deleteSurroundingText(b, a)
            ic.endBatchEdit()
        }
        enterVoicePause() // không tự ghi âm lại: bấm nút micro giữa màn hình để nói tiếp
        after()
    }

    /** Nút Gửi trên màn ghi âm: chèn chữ vừa nói rồi gửi luôn (phím gửi / xuống dòng của ô nhập). */
    override fun onVoiceSend() {
        if (!voiceOn) { endVoice(); sendNow(); return }
        voiceStop = 3
        try { recognizer?.stopListening() } catch (e: Exception) { endVoice(); sendNow(); return }
        ui.removeCallbacks(voiceGuard); ui.postDelayed(voiceGuard, 3000)
    }

    override fun onHide() { requestHideSelf(0) }

    /**
     * Gửi tin vừa nói. Ô nhập có phím gửi/tìm/đi thì dùng đúng phím đó, còn lại gửi phím Enter
     * (app chat như Zalo, Messenger cần bật "nhấn Enter để gửi"). Không dùng dịch vụ Trợ năng.
     */
    private fun sendNow() {
        if (action == EditorInfo.IME_ACTION_SEND || action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_SEARCH) {
            onEnter(); return
        }
        ui.postDelayed({
            onEnter()
            if (!sendHinted) {
                sendHinted = true
                Toast.makeText(this, "App chat như Zalo, Messenger có thể không nhận phím gửi của bàn phím. Hãy bật \"nhấn Enter để gửi\" trong app chat.", Toast.LENGTH_LONG).show()
            }
        }, 150)
    }

    private fun startVoice() {
        if (voiceOn) return
        val ic = currentInputConnection ?: return
        if (!micPermissionOk()) return
        val src = VoiceSources.selected(this)
        if (src != VoiceSources.OFFLINE && !SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Máy chưa có dịch vụ nhận diện giọng nói. Hãy cài hoặc bật ứng dụng Google.", Toast.LENGTH_LONG).show()
            return
        }
        voicePaused = false; voiceStop = 0
        getSharedPreferences("vikey", MODE_PRIVATE).let { voiceAuto = it.getBoolean("voiceAuto", true) }
        commit(ic)
        voiceCap = kb.shift > 0
        voiceSawText = fieldHasText(ic)
        val seq = ++voiceSeq
        try {
            val sr = VoiceSources.create(this, src)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { if (seq == voiceSeq) kb.setVoiceState(2) }
                override fun onBeginningOfSpeech() { if (seq == voiceSeq) kb.setVoiceState(2) }
                override fun onRmsChanged(rmsdB: Float) { if (seq == voiceSeq) kb.setVoiceLevel(rmsdB) }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { if (seq == voiceSeq) kb.setVoiceState(3) }
                override fun onError(error: Int) { if (seq == voiceSeq) voiceError(error) }
                override fun onResults(results: Bundle?) { if (seq == voiceSeq) voiceDone(results) }
                override fun onPartialResults(partialResults: Bundle?) {
                    if (seq != voiceSeq) return
                    val t = voiceText(partialResults)
                    if (t.isNotEmpty()) { currentInputConnection?.setComposingText(t, 1); kb.setVoicePartial(t) }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (lang == "en") "en-US" else "vi-VN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
                if (voiceAuto && android.os.Build.VERSION.SDK_INT >= 33) {
                    // nhờ dịch vụ giọng nói tự đặt dấu câu và viết hoa (Android 13+, tuỳ dịch vụ có hỗ trợ hay không)
                    putExtra("android.speech.extra.ENABLE_FORMATTING", "quality")
                    putExtra("android.speech.extra.HIDE_PARTIAL_TRAILING_PUNCTUATION", true)
                }
                if (src == VoiceSources.OFFLINE) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            voiceOn = true; kb.setListening(true)
            sr.startListening(i)
        } catch (e: Exception) {
            endVoice()
            Toast.makeText(this, "Không bật được nhận diện giọng nói.", Toast.LENGTH_LONG).show()
        }
    }

    private fun voiceText(b: Bundle?, isFinal: Boolean = false): String {
        var t = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim() ?: ""
        if (t.isNotEmpty() && voiceAuto) t = Punct.process(t, lang == "en", false, voiceAuto, isFinal)
        if (t.isNotEmpty() && voiceCap) t = t.replaceFirstChar { it.uppercaseChar() }
        return t
    }

    private fun releaseRecognizer() {
        voiceSeq++   // mọi kết quả trễ của phiên này sau đó đều bị bỏ
        ui.removeCallbacks(voiceGuard)
        try { recognizer?.destroy() } catch (e: Exception) { }
        recognizer = null
    }

    /** Hết một lượt nói: chữ đã nhận được giữ lại, màn ghi âm ở trạng thái tạm dừng chờ nói tiếp hoặc bấm X. */
    private fun enterVoicePause() {
        voiceOn = false; voiceStop = 0
        releaseRecognizer()
        voicePaused = true
        if (::kb.isInitialized) kb.setVoicePaused(true)
    }

    private fun voiceDone(results: Bundle?) {
        val t = voiceText(results, true)
        val mode = voiceStop
        val ic = currentInputConnection
        if (ic != null) {
            if (t.isNotEmpty()) ic.commitText(if (mode == 3) t else "$t ", 1) else { ic.commitText("", 1); voiceSawText = fieldHasText(ic) }
            if (t.isNotEmpty()) learnText(t)
        }
        if (mode == 2 || mode == 3) endVoice() else enterVoicePause()
        after()
        if (mode == 3) sendNow()
    }

    private fun voiceError(error: Int) {
        currentInputConnection?.let { it.commitText("", 1); voiceSawText = fieldHasText(it) } // bỏ đoạn chữ tạm đang hiện
        // im lặng / không khớp: không phải lỗi, chỉ là hết lượt nói
        if (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH) {
            val mode = voiceStop
            if (mode == 2 || mode == 3) endVoice() else enterVoicePause()
            if (mode == 3) sendNow()
            return
        }
        endVoice()
        when (error) {
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                startActivity(Intent(this, MicPermissionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                Toast.makeText(this, "Không kết nối được dịch vụ giọng nói. Kiểm tra mạng.", Toast.LENGTH_SHORT).show()
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                Toast.makeText(this, "Dịch vụ giọng nói đang bận, thử lại sau.", Toast.LENGTH_SHORT).show()
            12, 13 -> Toast.makeText(this, "Nguồn này chưa có gói tiếng đang chọn. Mở app VietKey > Nhận diện giọng nói > Tải gói ngoại tuyến, hoặc đổi nguồn.", Toast.LENGTH_LONG).show()
            else -> {} // không nghe thấy gì / không khớp: im lặng
        }
    }

    private fun endVoice() {
        voiceOn = false; voicePaused = false; voiceStop = 0; voiceSawText = false
        releaseRecognizer()
        if (::kb.isInitialized) kb.setListening(false)
    }

    private fun cancelVoice() {
        if (!voiceOn && recognizer == null && !voicePaused) return
        try { recognizer?.cancel() } catch (e: Exception) { }
        currentInputConnection?.commitText("", 1)
        endVoice()
    }

    // ---------- dịch trực tiếp Việt <-> ngoại ngữ ----------
    private var trOn = false
    private var trSeq = 0
    private var trResult = ""
    private var trSrcText = ""
    private var trSelected = false
    private var trLastKey = ""
    private var trFromClip = false // đang dịch nội dung vừa sao chép (ô nhập trống)
    private val trRun = Runnable { trStart() }

    private fun trPrefs() = getSharedPreferences("vikey", MODE_PRIVATE)

    /** Văn bản trong bảng nhớ tạm của máy; bỏ qua nội dung được đánh dấu nhạy cảm. */
    private fun clipText(): String = try {
        val c = cm.primaryClip
        val secret = c?.description?.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true
        if (c == null || secret || c.itemCount == 0) "" else c.getItemAt(0).text?.toString()?.take(1500) ?: ""
    } catch (e: Exception) { "" }

    override fun onTrMode(mode: Int) {
        trPrefs().edit().putInt("trMode", mode).apply()
        kb.setTrMode(mode)
        trLastKey = ""; trResult = ""
        kb.setTranslation(0)
        ui.removeCallbacks(trRun); trSeq++
        ui.postDelayed(trRun, 80)
    }

    override fun onTrToggle(on: Boolean) {
        trOn = on
        ui.removeCallbacks(trRun); trSeq++
        trLastKey = ""; trResult = ""
        if (on) {
            val p = getSharedPreferences("vikey", MODE_PRIVATE)
            kb.setTrMode(p.getInt("trMode", 0))
            kb.setTrFrom(p.getString("trFrom", "auto") ?: "auto")
            kb.setTrLang(p.getString("trLang", "en") ?: "en")
            kb.setTranslation(0)
            ui.postDelayed(trRun, 150)
        }
    }

    override fun onTrLang(code: String) {
        if (trPrefs().getInt("trMode", 0) == Translator.MODE_TO_VI) {
            trPrefs().edit().putString("trFrom", code).apply()
            kb.setTrFrom(code)
        } else {
            trPrefs().edit().putString("trLang", code).apply()
            kb.setTrLang(code)
        }
        trLastKey = ""
        ui.removeCallbacks(trRun); ui.postDelayed(trRun, 80)
    }

    private fun trSchedule() {
        if (!trOn) return
        ui.removeCallbacks(trRun); ui.postDelayed(trRun, 650)
    }

    private fun trStart() {
        if (!trOn) return
        val ic = currentInputConnection ?: return
        if (!composingOn || uriField) { kb.setTranslation(4); return }
        val sel = try { ic.getSelectedText(0)?.toString() } catch (e: Exception) { null } ?: ""
        var src: String
        val selected: Boolean
        var fromClip = false
        val mode = trPrefs().getInt("trMode", 0)
        if (sel.isNotBlank()) {
            src = sel; selected = true
        } else {
            val b = ic.getTextBeforeCursor(1000, 0)?.toString() ?: ""
            val a = ic.getTextAfterCursor(1000, 0)?.toString() ?: ""
            src = b + a; selected = false
            if (src.isBlank() && mode == Translator.MODE_TO_VI) { src = clipText(); fromClip = src.isNotBlank() }
        }
        if (src.isBlank()) { trSrcText = ""; trResult = ""; trLastKey = ""; kb.setTranslation(0); return }
        val lng = trPrefs().getString("trLang", "en") ?: "en"
        val from = trPrefs().getString("trFrom", "auto") ?: "auto"
        val key = "$mode|$from|$lng|$fromClip|$src"
        if (key == trLastKey) return
        trLastKey = key
        trSrcText = src; trSelected = selected; trFromClip = fromClip
        val seq = ++trSeq
        kb.setTranslation(1)
        val input = src.trim()
        Thread {
            var res: Translator.Result? = null
            var err = ""
            try {
                res = Translator.translate(input, lng, mode, from)
            } catch (e: java.io.IOException) {
                err = "Không kết nối được mạng."
            } catch (e: Exception) {
                err = e.message ?: "Không dịch được lúc này."
            }
            ui.post {
                if (seq != trSeq || !trOn) return@post
                val r = res
                if (r == null) {
                    trLastKey = ""
                    kb.setTranslation(3, t = err)
                } else {
                    trResult = r.text
                    kb.setTranslation(2, r.src, r.dst, r.text)
                }
            }
        }.start()
    }

    /** Chạm kết quả = thay văn bản trong ô (hoặc phần bôi đen); giữ = chèn thêm tại con trỏ. */
    override fun onTrApply(insertOnly: Boolean) {
        val ic = currentInputConnection ?: return
        val t = trResult
        if (t.isEmpty()) return
        // bản dịch của tin đã sao chép: chạm để xem đầy đủ, giữ để chèn
        if (trFromClip && !insertOnly) { kb.showTrFull(t); return }
        commit(ic)
        if (insertOnly) { ic.commitText(t, 1); after(); return }
        if (trSelected) {
            val cur = ic.getSelectedText(0)?.toString() ?: ""
            if (cur != trSrcText) { trLastKey = ""; trStart(); return }
            ic.commitText(t, 1)
        } else {
            val b = ic.getTextBeforeCursor(1000, 0)?.toString() ?: ""
            val a = ic.getTextAfterCursor(1000, 0)?.toString() ?: ""
            if (b + a != trSrcText) { trLastKey = ""; trStart(); return }
            ic.beginBatchEdit()
            ic.deleteSurroundingText(b.length, a.length)
            ic.commitText(t, 1)
            ic.endBatchEdit()
        }
        after()
    }

    // ---------- tìm kiếm Google trực tiếp từ bàn phím (không cần API) ----------
    private var gmOn = false
    private var gmEngine = 0        // 0 app Google (mặc định), 1 Chrome, 2 YouTube, 3 Google Maps
    private var gmSugQ = ""
    private var gmSugSeq = 0
    private val gmSugRun = Runnable {
        val q = gmSugQ; val seq = ++gmSugSeq; val eng = gmEngine
        Thread {
            val list = fetchSuggest(q, eng)
            ui.post { if (seq == gmSugSeq && gmOn) kb.setGmSuggest(list) }
        }.start()
    }

    override fun onGmToggle(on: Boolean) {
        gmOn = on
        ui.removeCallbacks(gmSugRun); gmSugSeq++; gmSugQ = ""
        if (on && trOn) { trOn = false; kb.setTrOn(false); ui.removeCallbacks(trRun); trSeq++ }
        if (on) {
            gmEngine = getSharedPreferences("vikey", MODE_PRIVATE).getInt("gmEngine2", 0).let { if (it in 0..3) it else 0 }  // 4 = Chế độ AI cũ đã bỏ -> về Google
            kb.setGmEngine(gmEngine)
            kb.setGemini(0)
        }
    }

    override fun onGmEngine(i: Int) {
        gmEngine = i.coerceIn(0, 3)
        getSharedPreferences("vikey", MODE_PRIVATE).edit().putInt("gmEngine2", gmEngine).apply()
        kb.setGmEngine(gmEngine)
        onGmQuery(gmSugQ)   // YouTube có danh sách gợi ý riêng
    }

    /** Gõ đến đâu hỏi gợi ý đến đó (chờ ngắt quãng ngắn để không gọi mạng liên tục). */
    override fun onGmQuery(q: String) {
        if (!gmOn) return
        gmSugQ = q.trim()
        ui.removeCallbacks(gmSugRun)
        if (gmSugQ.isEmpty()) { gmSugSeq++; kb.setGmSuggest(emptyList()); return }
        ui.postDelayed(gmSugRun, 200)
    }

    /** Gợi ý tìm kiếm của Google (không cần khoá API). YouTube dùng danh sách gợi ý riêng (ds=yt). */
    private fun fetchSuggest(q: String, eng: Int): List<String> = try {
        val ds = if (eng == 2) "&ds=yt" else ""
        val url = java.net.URL("https://suggestqueries.google.com/complete/search?client=firefox&hl=vi$ds&q=" + java.net.URLEncoder.encode(q, "UTF-8"))
        val c = url.openConnection() as java.net.HttpURLConnection
        c.connectTimeout = 3000; c.readTimeout = 3000
        val body = try { c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } } finally { c.disconnect() }
        val arr = org.json.JSONArray(body).getJSONArray(1)
        (0 until minOf(arr.length(), 5)).map { arr.getString(it) }.filter { it.isNotBlank() }
    } catch (e: Exception) { emptyList() }

    private fun launch(url: String, pkg: String?): Boolean = try {
        val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (pkg != null) intent.setPackage(pkg)
        startActivity(intent); true
    } catch (e: Exception) { false }

    /** Tìm bằng ứng dụng Google (ACTION_WEB_SEARCH). Dùng URL https sẽ bị chuyển sang trình duyệt mặc định (Chrome). */
    private fun googleSearch(q: String, pkg: String?): Boolean = try {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, q).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (pkg != null) intent.setPackage(pkg)
        startActivity(intent); true
    } catch (e: Exception) { false }

    /** Mở kết quả tìm theo công cụ đã chọn; nếu máy chưa cài app tương ứng thì mở bằng trình duyệt. */
    private fun gmOpen(q: String, eng: Int): Boolean {
        val e = java.net.URLEncoder.encode(q, "UTF-8")
        val web = "https://www.google.com/search?q=$e"
        return when (eng) {
            1 -> launch(web, "com.android.chrome") || launch(web, null)
            2 -> { val yt = "https://www.youtube.com/results?search_query=$e"; launch(yt, "com.google.android.youtube") || launch(yt, null) }
            3 -> launch("geo:0,0?q=$e", "com.google.android.apps.maps") || launch("https://www.google.com/maps/search/?api=1&query=$e", null)
            else -> googleSearch(q, "com.google.android.googlequicksearchbox") || googleSearch(q, null) || launch(web, null)
        }
    }

    /** Tìm từ khoá gõ ở ô trên bàn phím; nếu ô đó trống thì lấy phần bôi đen hoặc văn bản trong ô nhập. */
    override fun onGmAsk(q: String) {
        if (!gmOn) return
        var query = q
        if (query.isBlank()) {
            val ic = currentInputConnection ?: return
            if (!composingOn || uriField) { kb.setGemini(3, "Gõ từ khoá vào ô tìm kiếm."); return }
            commit(ic)
            val sel = try { ic.getSelectedText(0)?.toString() } catch (e: Exception) { null } ?: ""
            query = if (sel.isNotBlank()) sel else {
                val b = ic.getTextBeforeCursor(300, 0)?.toString() ?: ""
                val a = ic.getTextAfterCursor(300, 0)?.toString() ?: ""
                b + a
            }
        }
        query = query.replace(Regex("\\s+"), " ").trim().take(300)
        if (query.isEmpty()) { kb.setGemini(0); return }
        val names = arrayOf("Google", "Chrome", "YouTube", "Maps")
        if (gmOpen(query, gmEngine)) kb.setGemini(2, "Đã mở ${names[gmEngine]}")
        else kb.setGemini(3, "Không mở được ứng dụng.")
    }

    // ---------- bảng ghi tạm ----------
    private lateinit var cm: ClipboardManager
    private var ignoreClip = false
    private val ui = Handler(Looper.getMainLooper())
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { onClipboardChanged() }

    override fun onCreate() {
        super.onCreate()
        cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        cm.addPrimaryClipChangedListener(clipListener)
        lastShotId = getSharedPreferences("vikey", MODE_PRIVATE).getLong("lastShotId", -1L)
        contentResolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, shotObserver)
        PersonalStore.init(this)   // đọc kho cá nhân ngay trên luồng này (file nhỏ) để luồng nền không đọc chồng
        // nạp sẵn kho từ gợi ý ở luồng nền: lần gõ đầu tiên không bị khựng
        Thread { try { predictor(false); predictor(true) } catch (e: Exception) { } }.also { it.priority = Thread.MIN_PRIORITY }.start()
        UpdateRemind.schedule(this)   // đảm bảo lịch nhắc cập nhật luôn tồn tại, kể cả khi chưa mở app cài đặt
    }

    // ---------- tự lưu ảnh chụp màn hình ----------
    // Chạy trên một luồng riêng (không chiếm luồng giao diện, không tạo luồng mới mỗi lần kiểm tra, không chạy chồng chéo).
    private val shotThread = HandlerThread("vikey-shot", android.os.Process.THREAD_PRIORITY_FOREGROUND).also { it.start() }
    private val shotBg = Handler(shotThread.looper)
    @Volatile private var lastShotId = -1L
    private var shotRetry = 0
    private val shotRun = Runnable { checkScreenshot() }
    private val shotObserver = object : ContentObserver(shotBg) {
        override fun onChange(selfChange: Boolean) {
            // kiểm tra ngay lập tức (không chờ), huỷ lần thử lại đang hẹn để làm ngay
            shotRetry = 0
            shotBg.removeCallbacks(shotRun); shotBg.post(shotRun)
        }
    }

    /**
     * Tìm ảnh chụp màn hình mới (chưa lưu) trong [windowSec] giây gần đây và đưa vào bảng ghi tạm.
     * [retry]: chờ hệ thống ghi xong ảnh vừa chụp (dùng khi nhận báo từ hệ thống). Khi bàn phím hiện lại
     * thì dò bù một lần, không chờ: bắt được ảnh chụp lúc bàn phím đang ẩn (lúc đó hệ thống có thể không báo cho bàn phím).
     */
    @Suppress("DEPRECATION")
    private fun checkScreenshot(windowSec: Long = 30L, retry: Boolean = true) {
        val p = getSharedPreferences("vikey", MODE_PRIVATE)
        if (!p.getBoolean("shotClip", false) || !p.getBoolean("clipOn", true)) return
        val perm = if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_IMAGES
        else android.Manifest.permission.READ_EXTERNAL_STORAGE
        if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) return
        val app = applicationContext
        var handled = false
        var sawNew = false
        try {
            val since = System.currentTimeMillis() / 1000 - windowSec
            val col = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            val proj = arrayOf(
                MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.MIME_TYPE, MediaStore.Images.Media.DATA
            )
            // gom mọi ảnh chụp mới hơn ảnh đã lưu gần nhất (có thể có vài ảnh chụp lúc bàn phím ẩn)
            val fresh = ArrayList<Pair<Long, String>>()
            app.contentResolver.query(
                col, proj, MediaStore.Images.Media.DATE_ADDED + " >= ?", arrayOf(since.toString()),
                MediaStore.Images.Media.DATE_ADDED + " DESC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val name = c.getString(1) ?: ""
                    val mime = c.getString(2) ?: "image/png"
                    val path = c.getString(3) ?: ""
                    val key = (name + path).lowercase()
                    if (!(key.contains("screenshot") || key.contains("screen_shot") || key.contains("screencap"))) continue
                    if (id <= lastShotId) continue // ảnh chụp cũ đã lưu rồi
                    fresh.add(id to mime)
                }
            }
            // thấy ảnh chụp mới: hiện nút dán nhanh ngay (chưa có hình thu nhỏ), đọc và giải mã ảnh làm sau
            if (fresh.isNotEmpty()) { sawNew = true; ui.post { showQuickLoading() } }
            // lưu từ cũ đến mới để ảnh mới nhất nằm trên cùng và là ảnh hiện ở nút dán nhanh
            for ((id, mime) in fresh.asReversed()) {
                var fired = false
                val ok = try {
                    app.contentResolver.openInputStream(ContentUris.withAppendedId(col, id))?.use {
                        ClipStore.addImage(app, it, mime) { nid -> fired = true; ui.post { refreshClips(); offerQuick(nid); scanShotForQr(nid) } }
                    } ?: false
                } catch (e: Exception) { false } // ảnh còn ghi dở: để vòng thử lại xử lý
                if (!ok) break
                if (!fired) ui.post { clearQuickLoading() } // ảnh quá lớn / không lưu: bỏ nút chờ
                lastShotId = id; handled = true
                p.edit().putLong("lastShotId", id).apply()
            }
        } catch (e: Exception) { }
        // Ảnh chụp chỉ hiện trong MediaStore sau khi hệ thống ghi xong: dò rất dày (0,05 giây) trong 2 giây đầu,
        // rồi thưa dần (0,15 giây) đến khoảng 11 giây.
        if (retry && !handled && shotRetry < 100) {
            val d = if (shotRetry < 40) 50L else 150L
            shotRetry++
            shotBg.postDelayed(shotRun, d)
        } else if (!handled && sawNew) ui.post { clearQuickLoading() }
    }

    // ---------- mã QR trong ảnh chụp màn hình ----------
    // Ảnh chụp mới được kiểm tra ngay trên máy (ZXing, không gửi đi đâu); có mã QR thì hiện chip "Quét QR" trên thanh công cụ.
    private var qrShotText: String? = null
    private var qrShotAt = 0L
    private val qrShotThread = HandlerThread("vikey-qrshot").also { it.start() }
    private val qrShotBg = Handler(qrShotThread.looper)

    private fun scanShotForQr(id: Long) {
        val p = getSharedPreferences("vikey", MODE_PRIVATE)
        if (!p.getBoolean("qrShot", true) || !p.getBoolean("qrKey", true)) return
        val app = applicationContext
        val item = ClipStore.find(app, id) ?: return
        if (item.file.isEmpty()) return
        val path = java.io.File(ClipStore.dir(app), item.file).path
        qrShotBg.post {
            val text = try { QrDecode.decodeFile(path) } catch (e: Throwable) { null }
            if (text != null) ui.post {
                qrShotText = text
                qrShotAt = SystemClock.elapsedRealtime()
                showQrShot()
            }
        }
    }

    /** Hiện chip "Quét QR" nếu ảnh chụp gần đây (trong 3 phút) có mã QR và đang ở ô nhập thường. */
    private fun showQrShot() {
        if (!::kb.isInitialized) return
        val p = getSharedPreferences("vikey", MODE_PRIVATE)
        val fresh = qrShotText != null && SystemClock.elapsedRealtime() - qrShotAt < 3 * 60_000L
        if (!fresh) qrShotText = null
        kb.setQrShot(fresh && isInputViewShown && !quickBlocked && p.getBoolean("qrShot", true) && p.getBoolean("qrKey", true))
    }

    override fun onQrShot() {
        val t = qrShotText
        qrShotText = null
        if (t == null) { onQr(); return }   // không còn nội dung đã đọc: mở máy ảnh như thường
        dropUndo()
        currentInputConnection?.let { commit(it) }
        val pkg = currentInputEditorInfo?.packageName ?: ""
        startActivity(
            Intent(this, QrActivity::class.java).putExtra(QrActivity.EXTRA_PKG, pkg).putExtra(QrActivity.EXTRA_TEXT, t)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    override fun onQrShotDismiss() { qrShotText = null }

    /** Bàn phím vừa hiện lại: dò bù ảnh chụp màn hình lúc bàn phím ẩn (hệ thống không báo cho bàn phím lúc đó). */
    private fun catchUpShots() {
        // chưa từng lưu ảnh nào thì chỉ lấy ảnh rất mới, tránh nhặt ảnh cũ; đã có mốc thì lấy trong 30 phút gần đây
        val window = if (lastShotId < 0L) 30L else 1800L
        shotBg.post { checkScreenshot(window, false) }
    }

    override fun onDestroy() {
        try { flushPersonal(); saveLearned(true) } catch (e: Exception) { }
        cancelVoice()
        KeySound.release()
        ui.removeCallbacks(trRun)
        cm.removePrimaryClipChangedListener(clipListener)
        contentResolver.unregisterContentObserver(shotObserver)
        shotBg.removeCallbacksAndMessages(null); shotThread.quitSafely()
        qrShotBg.removeCallbacksAndMessages(null); qrShotThread.quitSafely()
        super.onDestroy()
    }

    /** Tự xoá mục quá 24 giờ (trừ mục ghim) khi người dùng bật trong Cài đặt. */
    private fun purgeClips() {
        if (!getSharedPreferences("vikey", MODE_PRIVATE).getBoolean("clipAutoClear", false)) return
        ClipStore.purgeExpired(this, 24L * 60 * 60 * 1000)
    }

    private fun refreshClips() {
        if (::kb.isInitialized && kb.page == KeyboardView.Page.CLIP) kb.setClips(ClipStore.list(this))
    }

    private fun onClipboardChanged() {
        if (trOn) { trLastKey = ""; trSchedule() }
        if (ignoreClip) { ignoreClip = false; return }
        if (!getSharedPreferences("vikey", MODE_PRIVATE).getBoolean("clipOn", true)) return
        val clip = try { cm.primaryClip } catch (e: Exception) { null } ?: return
        if (clip.itemCount == 0) return
        val item = clip.getItemAt(0)
        val desc = clip.description
        val app = applicationContext
        val uri = item.uri
        var imgMime: String? = null
        for (i in 0 until desc.mimeTypeCount) if (desc.getMimeType(i).startsWith("image/")) { imgMime = desc.getMimeType(i); break }
        if (uri != null && imgMime != null) {
            val mime = imgMime
            Thread {
                try {
                    app.contentResolver.openInputStream(uri)?.use {
                        ClipStore.addImage(app, it, mime) { nid -> ui.post { refreshClips(); offerQuick(nid) } }
                    }
                } catch (e: Exception) { }
            }.start()
        } else if (desc.hasMimeType("text/*") || item.text != null || item.htmlText != null || (uri != null && uri.scheme == "tel")) {
            var txt = try { item.coerceToText(this)?.toString() ?: "" } catch (e: Exception) { "" }
            // số điện thoại sao chép dạng liên kết tel:0912... thì lấy đúng số
            if (txt.startsWith("tel:", true)) txt = Uri.decode(txt.substring(4)).trim()
            if (txt.isNotBlank()) { ClipStore.addText(app, txt); refreshClips(); offerQuick(ClipStore.lastId) }
        }
    }

    // ---------- nút dán nhanh (nội dung vừa sao chép, hiện 1 lần trên thanh công cụ) ----------
    private var pendingQuick = 0L
    private var quickShown = false
    private var quickShownAt = 0L
    private var quickOfferedAt = 0L
    private var quickBlocked = false

    private var quickLoading = false // đang hiện nút dán nhanh "chờ" (ảnh chụp đang được đọc)

    /** Hiện ngay nút "Dán ảnh" khi vừa thấy ảnh chụp màn hình; hình thu nhỏ sẽ thay vào khi đọc xong. */
    private fun showQuickLoading() {
        if (quickLoading || !::kb.isInitialized || !isInputViewShown || quickBlocked) return
        if (!getSharedPreferences("vikey", MODE_PRIVATE).getBoolean("quickPaste", true)) return
        quickLoading = true
        kb.setQuick(ClipStore.Item(0L, "i", "", "", "", "image/png", "", false))
    }

    private fun clearQuickLoading() {
        if (!quickLoading) return
        quickLoading = false
        if (pendingQuick != 0L) showQuick() else if (::kb.isInitialized) kb.setQuick(null)
    }

    private fun offerQuick(id: Long) {
        if (id <= 0L) return
        quickLoading = false
        pendingQuick = id; quickShown = false; quickOfferedAt = SystemClock.uptimeMillis()
        if (::kb.isInitialized && isInputViewShown) showQuick()
    }

    private fun showQuick() {
        if (!::kb.isInitialized) return
        val on = getSharedPreferences("vikey", MODE_PRIVATE).getBoolean("quickPaste", true)
        // nội dung sao chép quá 3 phút thì không còn gợi ý dán nữa
        if (pendingQuick != 0L && SystemClock.uptimeMillis() - quickOfferedAt > 180_000L) pendingQuick = 0L
        val item = if (on && !quickBlocked && pendingQuick != 0L) ClipStore.find(this, pendingQuick) else null
        if (item == null) {
            if (on && !quickBlocked) pendingQuick = 0L // mục đã bị xoá khỏi bảng ghi tạm
            kb.setQuick(null); quickShown = false
            return
        }
        kb.setQuick(item)
        if (!quickShown) quickShownAt = SystemClock.uptimeMillis()
        quickShown = true
    }

    override fun onQuickDismiss() { pendingQuick = 0L; quickShown = false; quickLoading = false }

    override fun onClipOpen() { purgeClips(); kb.setClips(ClipStore.list(this)) }

    override fun onClipPaste(id: Long) {
        dropUndo()
        val ic = currentInputConnection ?: return
        val it = ClipStore.find(this, id) ?: return
        if (id == pendingQuick) { pendingQuick = 0L; quickShown = false; kb.setQuick(null) }
        commit(ic)
        if (it.type == "t") ic.commitText(it.text, 1) else pasteImage(ic, it)
        kb.setPage(KeyboardView.Page.LETTERS)
        after()
    }

    private fun pasteImage(ic: InputConnection, it: ClipStore.Item) {
        val uri = ClipProvider.uriFor(it.file)
        val ok = try {
            ic.commitContent(
                InputContentInfo(uri, ClipDescription("image", arrayOf(it.mime))),
                InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null
            )
        } catch (e: Exception) { false }
        if (!ok) {
            ignoreClip = true
            cm.setPrimaryClip(ClipData.newUri(contentResolver, "image", uri))
            Toast.makeText(this, "Ô này không nhận ảnh trực tiếp. Ảnh đã được chép, hãy chạm giữ rồi chọn Dán.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onClipDelete(id: Long) { ClipStore.remove(this, id); kb.setClips(ClipStore.list(this)) }
    override fun onClipPin(id: Long) { ClipStore.togglePin(this, id); kb.setClips(ClipStore.list(this)) }
    override fun onClipClear() { ClipStore.clear(this); kb.setClips(ClipStore.list(this)) }
}

package com.vikey.keyboard

import android.content.Context
import android.content.res.Configuration
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioManager
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.PathInterpolator
import android.widget.OverScroller
import java.io.File
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Bàn phím vẽ tay theo số đo của bàn phím iOS:
 * thanh gợi ý 3 ô, phím 42pt / khoảng cách 6x12pt / bo góc 5pt, bóng 1pt dưới phím,
 * hàng dưới "123 · emoji · dấu cách · return", vùng globe phía dưới,
 * bong bóng phóng to phím, giữ dấu cách để di chuyển con trỏ, bảng emoji cuộn ngang.
 */
class KeyboardView(ctx: Context) : View(ctx) {

    interface Listener {
        fun onChar(c: Char)
        fun onDelete()
        fun onSpace()
        fun onEnter()
        fun onSuggest(i: Int)
        fun onGlobe(long: Boolean)
        fun onEmoji(e: String)
        fun onCursor(steps: Int)
        fun onMenu(id: Int)
        fun onClipOpen()
        fun onClipPaste(id: Long)
        fun onClipDelete(id: Long)
        fun onClipPin(id: Long)
        fun onClipClear()
        fun onMic()
        fun onVoicePause()
        fun onVoiceResume()
        fun onVoiceClose()
        fun onVoiceSend()
        fun onVoiceClear()
        fun onHide()
        fun onTrToggle(on: Boolean)
        fun onTrApply(insertOnly: Boolean)
        fun onTrLang(code: String)
        fun onTrMode(mode: Int)
        fun onGmToggle(on: Boolean)
        fun onGmAsk(q: String)
        fun onGmQuery(q: String)
        fun onGmEngine(i: Int)
        fun onText(s: String)
        fun onQuickDismiss()
        fun onDelStart()
        fun onDeleteWord(first: Boolean)
        fun onUndo()
        fun onDelCancel()   // vuốt lên từ phím xoá (đổi giao diện): trả lại phần vừa xoá lúc chạm xuống
        fun onQr()
        fun onQrShot()
        fun onQrShotDismiss()
        fun onFlick(word: String)
    }

    enum class Page { LETTERS, NUMBERS, SYMBOLS, EMOJI, CLIP, PIN }

    class Key(val label: String, val code: Int) { val r = RectF(); var ghost = false }

    var listener: Listener? = null
    var haptic = true
    var sound = false
    var soundVol = 60      // 0..100 (%), âm lượng tiếng gõ phím
    var lift = 0           // 0..100 (%): nâng cả bàn phím lên cao (tối đa 80dp)
    var quickOn = true     // bật nút dán nhanh
    var telex = true
    var lang = "vi"
    /** Ngôn ngữ tạm thời (ô mật khẩu = "en"); null = theo cài đặt. Không ghi vào cài đặt nên rời ô là tự về lại. */
    var langOverride: String? = null
    var showEmojiKey = true
    var showGear = true
    var keyScale = 100
    var predOn = true
    var showClip = true
    var punct = false
    var showBar = true
    var numRow = false
    var swipeLang = false
    var autoCapOn = true
    var showMic = true
    var flickOn = true                        // vuốt lên trên phím chữ để chọn từ tiên đoán
        private set
    private var flickWords: Map<Char, String> = emptyMap()
    private val flickFrom = HashMap<Int, Key>()   // ngón tay -> phím bắt đầu chạm
    private var micRow = true                 // phím micro ở hàng dưới (giữ ra dấu ,)
    var bgTrans = 0        // % trong suốt của nền (0 = đặc)
    var uiStyle = 0        // 0 cổ điển, 1 iOS 28 (phím trắng bo lớn, nền xám nhạt)
    var keyRad = 5         // độ bo góc phím (dp)
    var keyShadow = true   // viền bóng dưới phím
    var emojiPack = 0      // 0 hệ thống, 1 Blobmoji, 2 OpenMoji, 3 Android 17
    var showTrans = true
    var splitMode = 1          // 0 tắt, 1 tự động (xoay ngang / màn hình gập mở rộng), 2 luôn bật
    var splitDup = false       // lặp lại phím sát giữa cho nửa bên kia (như iPad)
    var splitW = 40            // % chiều rộng màn hình cho mỗi nửa
    var edgeLdp = 0            // lề thêm bên trái (dp) khi xoay ngang / tách đôi, cho dễ bấm phím sát mép
    var edgeRdp = 0            // lề thêm bên phải (dp)
    private var halves: List<Pair<List<Key>, List<Key>>>? = null
    var fieldKind = 0          // 0 thường, 1 ô địa chỉ web, 2 ô email
        private set
    private val suffixes = listOf(".info", ".vn", ".org", ".com") // trái sang phải; mặc định = .com ngay trên phím
    private var suffixOpen = false
    private var suffixSel = 3
    private var suffixKey: Key? = null
    private val suffixRect = RectF()
    private var suffixItemW = 0f
    private val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL_AND_STROKE; strokeJoin = Paint.Join.ROUND
    }
    var trOn = false
        private set
    var gmOn = false
        private set
    var showGemini = true
    private var gmStatus = 0       // 0 gợi ý, 1 đang hỏi, 2 có kết quả, 3 lỗi
    private var gmText = ""
    private var gmResLong = false
    private var trLang = "en"
    private var trStatus = 0       // 0 gợi ý, 1 đang dịch, 2 có kết quả, 3 lỗi, 4 ô không hỗ trợ
    private var trSrc = ""
    private var trDst = ""
    private var trText = ""
    private var trMenuOpen = false
    private var trResLong = false
    private var trMode = 0
    private var trFrom = "auto"
    private var trFull = ""        // bản dịch đầy đủ đang mở

    // sóng âm khi ghi âm
    private var voiceState = 0     // 0 tắt, 1 đang khởi động, 2 đang nghe, 3 đang xử lý
    private var voiceTarget = 0f
    private var voiceLevel = 0f
    private var noiseFloor = 2f              // mức ồn nền đo được (rmsdB)
    private var speechUntil = 0L             // còn coi là đang nói tới thời điểm này
    private var voicePartial = ""
    private var wave = FloatArray(0)
    private var waveAcc = 0L
    private var waveLast = 0L
    private var voiceStart = 0L
    private var voiceTouch = false
    private var voiceDownX = 0f; private var voiceDownY = 0f   // điểm chạm xuống: nhận biết vuốt xuống để về bàn phím chữ
    private var voiceSendOn = true               // bật/tắt nút Gửi ở màn ghi âm (Cài đặt)
    private var voiceFresh = false               // vừa mở màn ghi âm, chưa nói lần nào: hiện "Chạm để bắt đầu"
    private var voiceHit = 0                  // 0 không trúng nút nào, 1 nút tạm dừng/nói tiếp, 2 nút X, 3 Gửi, 4 Xóa, 5 Sửa
    private val voiceBtn = RectF()
    private var voiceBgShader: Shader? = null
    private var voiceBgKey = -1
    private val voicePath = Path()                // dùng lại cho các biểu tượng nút ghi âm, khỏi tạo mới mỗi khung hình
    private val voiceWave = RectF()               // vùng sóng âm: chạm để tạm dừng / nói tiếp
    private val voiceX = RectF()
    private val voiceSend = RectF()
    private val voiceClear = RectF()
    private val voiceEdit = RectF()
    var voicePaused = false                   // đã tạm dừng: micro nghỉ, chữ đã nhận vẫn giữ nguyên trong ô nhập
        private set
    private val rnd = java.util.Random()
    private val vp = Paint(Paint.ANTI_ALIAS_FLAG)
    private var barShader: Shader? = null
    private var barShaderKey = 0f
    var listening = false
        private set
    private val useInter = true // luôn dùng font Inter (giống iOS)
    var returnLabel = "xuống dòng"
    var returnBlue = false
    var shift = 0 // 0 tắt, 1 một lần, 2 caps lock
    var page = Page.LETTERS
        private set

    private var sugs: List<String> = listOf("", "", "")

    private val dp = resources.displayMetrics.density
    private var barH = 44 * dp
    private var topGap = 8 * dp
    private var rowH = 42 * dp
    private var gapV = 12 * dp
    private var toolH = 36 * dp
    private var bottomPad = 6 * dp
    private val rowsTop get() = toolH + barH + topGap

    private var rows: List<List<Key>> = emptyList()
    private val sugKeys = List(3) { Key("", SUG0 - it) }
    private val gearKey = Key("", GEAR)
    private val clipKey = Key("", CLIPBTN)
    private val micKey = Key("", MIC)
    private val transKey = Key("", TRANS)
    private val trLangKey = Key("", TRLANG)
    private val trResKey = Key("", TRRES)
    private val trCloseKey = Key("", TRCLOSE)
    private val geminiKey = Key("", GMBTN)
    private val gmAskKey = Key("", GMASK)
    private val gmEngKey = Key("", GMENG)
    private val gmSugKeys = Array(5) { Key("", GMSUG0 - it) }
    private var gmSug: List<String> = emptyList()
    private var gmSugShown = 0
    private var gmEngine = 0           // 0 app Google (mặc định), 1 Chrome, 2 YouTube, 3 Google Maps
    private val gmBlink = Runnable { if (gmOn) invalidate() }
    private var gmRow1 = 0f            // chiều cao hàng 1 của dải Google (ô nhập + nút)
    private val gmEngNames = arrayOf("Google", "Chrome", "YouTube", "Maps")
    private val gmEngCols = intArrayOf(0xFF1A73E8.toInt(), 0xFF34A853.toInt(), 0xFFE53935.toInt(), 0xFF0F9D58.toInt())
    private val quickKey = Key("", QUICK)
    private val quickXKey = Key("", QUICKX)
    private val chipRect = RectF()
    // chip "Quét QR": ảnh chụp màn hình vừa rồi có mã QR (do VietIME tự dò trên máy)
    private val qrChipKey = Key("", QRSHOT)
    private val qrChipXKey = Key("", QRSHOTX)
    private val qrChipRect = RectF()
    private var qrShot = false
    private var quickItem: ClipStore.Item? = null
    private var quickBmp: Bitmap? = null
    private var toolLeft = 0f
    private var toolRight = 0f
    private var prefsRef: SharedPreferences? = null
    // emoji thường dùng (khai báo sớm để dùng được ngay khi nạp cài đặt)
    private val RECENT_ICON = "🕒"
    private val recents = ArrayList<Pair<String, Int>>()
    private val RECENT_MAX = 40
    private var packMenuOpen = false
    private var packFromHold = false   // menu vừa mở do giữ phím emoji, ngón tay chưa nhấc
    private var packDownX = 0f
    private var packDownY = 0f
    private var emojiTf: Typeface? = null
    private val packNames = listOf("Hệ thống", "Blobmoji", "OpenMoji", "Android 17")
    private fun packDescAt(i: Int): String = when (i) {
        0 -> "Emoji có sẵn của máy"
        1 -> "Kiểu giọt nước (Google cũ)"
        2 -> "Nét phẳng, có viền"
        else -> if (tfForPack(3) != null) "Noto Color · đủ bộ, có cờ" else "Chưa có font · dùng hệ thống"
    }
    private var showLoan = true
    private val loanKey = Key("", LOANBTN)
    private var showQr = true
    private val qrKey = Key("", QRBTN)
    private val loan by lazy { LoanPanel(resources.displayMetrics.density) }
    /** Thứ tự các nút thanh công cụ do người dùng sắp xếp (Cài đặt > Sắp xếp thanh công cụ). */
    private var toolOrder: List<String> = ToolOrder.DEFAULT

    private fun toolKeyOf(id: String): Key? = when (id) {
        ToolOrder.CLIP -> clipKey.takeIf { showClip }
        ToolOrder.MIC -> micKey.takeIf { showMic }
        ToolOrder.TRANS -> transKey.takeIf { showTrans }
        ToolOrder.GEMINI -> geminiKey.takeIf { showGemini }
        ToolOrder.LOAN -> loanKey.takeIf { showLoan }
        ToolOrder.QR -> qrKey.takeIf { showQr }
        else -> null
    }

    private fun toolKeys(): List<Key> = toolOrder.mapNotNull { toolKeyOf(it) }

    // ---- nút ⊞ gom tiện ích: ngoài thanh chỉ để Bảng ghi tạm + Micro, các nút khác xổ ngang ra khi bấm ⊞ ----
    private var hubOn = true                 // cài đặt "toolHub"
    private val hubKey = Key("", HUBBTN)
    private var hubOpen = false
    private var hubAnim = 0f                 // 0 = thu lại, 1 = xổ hết
    private var hubAnimator: ValueAnimator? = null
    private val hubPinned = setOf(ToolOrder.CLIP, ToolOrder.MIC)

    private fun extraKeys(): List<Key> =
        if (!hubOn) emptyList() else toolOrder.filter { it !in hubPinned }.mapNotNull { toolKeyOf(it) }
    private fun hubActive() = hubOn && extraKeys().isNotEmpty()
    private fun leadKeys(): List<Key> =
        if (!hubActive()) toolKeys()
        else listOf(hubKey) + toolOrder.filter { it in hubPinned }.mapNotNull { toolKeyOf(it) }

    private fun setHub(open: Boolean) {
        if (open == hubOpen && hubAnimator == null) return
        hubOpen = open
        hubAnimator?.cancel()
        val a = ValueAnimator.ofFloat(hubAnim, if (open) 1f else 0f)
        a.duration = (140 + 260 * kotlin.math.abs((if (open) 1f else 0f) - hubAnim)).toLong()
        a.interpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
        a.addUpdateListener { hubAnim = it.animatedValue as Float; invalidate() }
        a.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(an: Animator) { if (hubAnimator === a) hubAnimator = null }
        })
        hubAnimator = a
        a.start()
    }

    private fun hubReset() { hubAnimator?.cancel(); hubAnimator = null; hubOpen = false; hubAnim = 0f }

    /** Biểu tượng đang hiện: khi có nút Hoàn tác thì ẩn những cái bị nút đó chiếm chỗ. */
    private fun visibleToolKeys(): List<Key> {
        val all = if (hubActive()) leadKeys() + (if (hubAnim > 0.001f) extraKeys() else emptyList()) else toolKeys()
        if (!undoOn || isPanel()) return all
        val limit = undoRect().left - 4 * dp
        return all.filter { it.r.right <= limit }
    }

    /** Nút bấm được: các nút xổ ra chỉ nhận chạm khi ⊞ đang mở. */
    private fun touchToolKeys(): List<Key> {
        val all = if (hubActive()) leadKeys() + (if (hubOpen) extraKeys() else emptyList()) else toolKeys()
        if (!undoOn || isPanel()) return all
        val limit = undoRect().left - 4 * dp
        return all.filter { it.r.right <= limit }
    }

    // menu cài đặt
    private var menuOpen = false
    private var menuRight = false
    private var menuFromHold = false
    private val pressed = HashMap<Int, Key>()
    private val handler = Handler(Looper.getMainLooper())
    private var globeLong = false
    private var lastShiftTap = 0L
    private var repeatInterval = 70L

    // trackpad trên dấu cách
    private var trackpad = false
    private var spaceDownX = 0f
    private var spaceSwiped = false
    private var lastX = 0f
    private var lastY = 0f
    private var trackX = 0f

    // bảng ghi tạm
    private var clips: List<ClipStore.Item> = emptyList()
    private var clipScroll = 0f
    private var clipDrag = false
    private var clipLongFired = false
    private var clipDownX = 0f
    private var clipDownY = 0f
    private var clipStartScroll = 0f
    private val thumbs = HashMap<Long, Bitmap>()
    private val thumbFailed = HashSet<Long>()
    private var clipRects: List<RectF> = emptyList()
    private var clipContentH = 0f
    private var clipFooter = RectF() // hàng đầu danh sách bảng ghi tạm: gợi ý ghim + nút "Xoá hết"
    private var clipClearArmed = false
    private val clipClearReset = Runnable { clipClearArmed = false; invalidate() }
    private var langShownAt = 0L

    // bảng emoji
    private var cat = 0
    private var emoScroll = 0f
    private var gridTouch = false
    private var emoDrag = false
    private var emoDownX = 0f
    private var emoStartScroll = 0f
    // trôi theo đà khi nhả tay (fling) cho bảng emoji
    private val emoScroller = OverScroller(context)
    private var emoVel: VelocityTracker? = null
    private val flingMin = ViewConfiguration.get(context).scaledMinimumFlingVelocity.toFloat()
    private val flingMax = ViewConfiguration.get(context).scaledMaximumFlingVelocity.toFloat()
    private var recentCache: List<String>? = null   // danh sách "thường dùng" đã lọc: không dựng lại mỗi khung hình

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private var tf: Typeface = Typeface.create("sans-serif", Typeface.NORMAL)
    private var tfMed: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = tf
    }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.6f * dp
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val audio = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var cBg = 0; private var cKey = 0; private var cSpecial = 0
    private var cShadow = 0; private var cText = 0; private var cHint = 0
    private val cBlue = 0xFF007AFF.toInt()
    private var kbTheme = 2   // giao diện bàn phím: 0 sáng, 1 tối, 2 tự động (theo máy); vuốt lên từ phím xoá để đổi vòng tròn
    private var cFlick = 0   // nền nhãn chữ gợi ý vuốt lên: xanh nhạt nhẹ

    init { palette(); metrics() }

    private fun palette() {
        val dark = when (kbTheme) {
            0 -> false
            1 -> true
            else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        if (dark) {
            cBg = 0xFF2B2B2D.toInt(); cKey = 0xFF6B6B6D.toInt(); cSpecial = 0xFF454547.toInt()
            cShadow = 0xFF151516.toInt(); cText = 0xFFFFFFFF.toInt(); cHint = 0x99FFFFFF.toInt()
        } else {
            cBg = 0xFFD1D4DA.toInt(); cKey = 0xFFFFFFFF.toInt(); cSpecial = 0xFFACB1BB.toInt()
            cShadow = 0xFF898A8D.toInt(); cText = 0xFF000000.toInt(); cHint = 0x99000000.toInt()
        }
        cFlick = if (dark) 0xFF35506E.toInt() else 0xFFDCEBFF.toInt()
        if (uiStyle == 1) { // iOS 28: nền xám nhạt, mọi phím cùng màu trắng, bóng rất nhẹ
            if (dark) {
                cBg = 0xFF2C2C2E.toInt(); cKey = 0xFF5A5A5E.toInt(); cSpecial = 0xFF5A5A5E.toInt()
                cShadow = 0xFF1A1A1C.toInt()
            } else {
                cBg = 0xFFE3E4E8.toInt(); cKey = 0xFFFFFFFF.toInt(); cSpecial = 0xFFFFFFFF.toInt()
                cShadow = 0xFFC4C6CB.toInt()
            }
        }
    }

    /** Màu phím khi đang nhấn: đảo màu phím thường/chức năng; nếu hai màu trùng nhau thì làm tối nhẹ. */
    private fun pressCol(normal: Int, other: Int): Int =
        if (normal == other) mix(normal, if (cText == 0xFFFFFFFF.toInt()) 0xFFFFFFFF.toInt() else 0xFF000000.toInt(), 0.14f) else other

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(sh: Int) = ((a shr sh and 0xFF) * (1 - t) + (b shr sh and 0xFF) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    private fun metrics() {
        val land = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val sc = keyScale / 100f
        val tools = showGear || showClip || showMic || showTrans || showLoan || showGemini || showQr
        if (land) {
            toolH = if (tools) 30 * dp else 0f
            barH = if (showBar || trOn || gmOn || emoSearch) 36 * dp else 0f; topGap = 6 * dp; rowH = 34 * dp * sc; gapV = 9 * dp * (0.6f + 0.4f * sc); bottomPad = 4 * dp
        } else {
            toolH = if (tools) 36 * dp else 0f
            barH = if (showBar || trOn || gmOn || emoSearch) 44 * dp else 0f; topGap = 8 * dp; rowH = 42 * dp * sc; gapV = 12 * dp * (0.6f + 0.4f * sc); bottomPad = 6 * dp
        }
        gmRow1 = barH
        if (gmOn) barH += (if (land) 30f else 36f) * dp   // thêm hàng gợi ý tìm kiếm dưới ô nhập
    }

    private fun totalRows() = if (numRow) 5 else 4
    private fun area() = totalRows() * rowH + (totalRows() - 1) * gapV
    /** Chiều cao hàng phím của trang hiện tại (các trang 4 hàng được giãn ra khi bật hàng số riêng). */
    private fun rh() = if (page == Page.LETTERS || !numRow) rowH else (area() - 3 * gapV) / 4
    private fun swipeOn() = punct && swipeLang && page == Page.LETTERS

    private fun loadFonts() {
        if (useInter) {
            try {
                val t = Typeface.createFromAsset(context.assets, "fonts/Inter.ttf")
                tf = t
                tfMed = if (Build.VERSION.SDK_INT >= 28) Typeface.create(t, 500, false) else t
                text.typeface = tf
                return
            } catch (e: Exception) { }
        }
        tf = Typeface.create("sans-serif", Typeface.NORMAL)
        tfMed = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        text.typeface = tf
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        palette(); metrics(); layoutKeys(); requestLayout(); invalidate()
    }

    fun applyPrefs(p: SharedPreferences, pred: Boolean) {
        lang = langOverride ?: p.getString("lang", "vi") ?: "vi"
        showEmojiKey = p.getBoolean("emojiKey", true)
        showGear = p.getBoolean("gear", true)
        showClip = p.getBoolean("clipOn", true)
        punct = p.getBoolean("punct", false)
        autoCapOn = p.getBoolean("autoCap", true)
        showBar = pred // dải gợi ý tự bật/tắt theo công tắc "Gợi ý từ"
        numRow = p.getBoolean("numRow", false)
        swipeLang = p.getBoolean("swipeLang", false)
        keyScale = p.getInt("keyScale", 100)
        showMic = p.getBoolean("micOn", true)
        micRow = p.getBoolean("micRow", true)
        flickOn = p.getBoolean("flick", true)
        if (!flickOn) flickWords = emptyMap()
        showTrans = p.getBoolean("trKey", true)
        showLoan = p.getBoolean("loanKey", true)
        showQr = p.getBoolean("qrKey", true)
        hubOn = p.getBoolean("toolHub", true)
        if (!hubOn) hubReset()   // trạng thái xổ / thu giữ nguyên qua các ô nhập, chỉ bấm ⊞ mới đổi
        if (!showQr) qrShot = false
        toolOrder = ToolOrder.parse(p.getString(ToolOrder.PREF, null))
        showGemini = p.getBoolean("gmKey", true)
        voiceSendOn = p.getBoolean("voiceSendBtn", true)
        gmOn = false; gmStatus = 0; gmText = ""
        loan.open = false
        trLang = p.getString("trLang", "en") ?: "en"
        trMode = p.getInt("trMode", 0).coerceIn(0, 2)
        trFrom = p.getString("trFrom", "auto") ?: "auto"
        trFull = ""
        soundVol = p.getInt("soundVol", 60).coerceIn(0, 100)
        lift = p.getInt("lift", 0).coerceIn(0, 100)
        quickOn = p.getBoolean("quickPaste", true)
        if (!quickOn) setQuick(null)
        bgTrans = p.getInt("bgTrans", 0).coerceIn(0, 80)
        uiStyle = p.getInt("uiStyle", 0).coerceIn(0, 1)
        keyRad = p.getInt("keyRad", 5).coerceIn(0, 20)
        keyShadow = p.getBoolean("keyShadow", true)
        emojiPack = 0   // chỉ dùng emoji của máy
        splitMode = p.getInt("splitMode", 1).coerceIn(0, 2)
        splitDup = p.getBoolean("splitDup2", false)
        splitW = p.getInt("splitW", 40).coerceIn(30, 48)
        edgeLdp = p.getInt("edgeL", 0).coerceIn(0, 60)
        edgeRdp = p.getInt("edgeR", 0).coerceIn(0, 60)
        altOn = p.getBoolean("altKeys", true)
        swipeDel = p.getBoolean("swipeDel", true)
        touchAssist = p.getBoolean("touchAssist", true)
        swipeDown = p.getBoolean("swipeDown", true)
        oneHand = p.getInt("oneHand", 0).coerceIn(0, 2)
        emoSearch = false
        popSpeed = p.getInt("popSpeed", 70).coerceIn(0, 100)
        prefsRef = p
        kbTheme = p.getInt("kbTheme", 2).coerceIn(0, 2)
        loadRecents(p)
        predOn = pred
        palette(); loadFonts(); loadEmojiPack(); metrics(); requestLayout(); layoutKeys(); invalidate()
    }

    /** Bật/tắt gợi ý từ: dải gợi ý hiện/ẩn theo. */
    fun setPred(on: Boolean) {
        predOn = on; showBar = on
        metrics(); requestLayout(); layoutKeys(); invalidate()
    }

    fun setListening(on: Boolean) {
        enterAnim?.cancel(); enterAnim = null; enterPending = false; flickOut = 1f
        if (on) vcClear() else if (listening) vcBegin()   // tắt ghi âm: màn ghi âm trượt xuống, bàn phím chữ hiện dần
        // bật ghi âm (nút micro thanh công cụ hoặc phím micro): chụp bàn phím cũ để màn ghi âm trượt ngang vào như đổi tab
        val enterSnap = if (on && !listening && width > 0 && isShown) slideSnap(toolH, height - toolH, { c -> drawBody(c) }) else null
        listening = on
        voiceState = if (on) 1 else 0
        voiceTarget = 0f; voiceLevel = 0f; voicePartial = ""
        noiseFloor = 2f; speechUntil = 0L
        wave = FloatArray(0); waveAcc = 0L; waveLast = 0L
        voiceStart = SystemClock.uptimeMillis()
        voiceTouch = false
        voicePaused = false
        voiceFresh = false
        if (enterSnap != null) {
            val startSlide = {
                slideStart(enterSnap, 1, toolH, { height.toFloat() }, { c -> drawVoiceOverlay(c) }, true)   // true: chữ tiên đoán vẫn ẩn suốt lúc trượt
                slideIsVoice = true
            }
            if (flickWords.isNotEmpty() && page == Page.LETTERS) {
                // chữ tiên đoán mờ dần rồi mất hẳn TRƯỚC, sau đó mới trượt vào màn ghi âm
                enterPending = true; flickOut = 1f
                val a = ValueAnimator.ofFloat(1f, 0f)
                a.duration = 150
                a.interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                a.addUpdateListener { flickOut = it.animatedValue as Float; invalidate() }
                a.addListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false
                    override fun onAnimationCancel(an: Animator) { cancelled = true }
                    override fun onAnimationEnd(an: Animator) {
                        if (cancelled || enterAnim !== a) return
                        enterAnim = null; enterPending = false
                        if (listening) startSlide()
                        flickOut = 1f
                        invalidate()
                    }
                })
                enterAnim = a
                a.start()
            } else startSlide()
        }
        invalidate()
    }

    /** Tạm dừng / nói tiếp: màn ghi âm vẫn mở, chỉ micro nghỉ. */
    fun setVoicePaused(on: Boolean, fresh: Boolean = false) {
        if (!listening) return
        voicePaused = on
        voiceFresh = on && fresh
        voiceState = if (on) 4 else 1
        voiceTarget = 0f; voicePartial = ""; speechUntil = 0L
        invalidate()
    }

    /** 1 đang khởi động, 2 đang nghe, 3 đang xử lý. */
    fun setVoiceState(st: Int) { if (listening && !voicePaused) { voiceState = st; invalidate() } }

    /** rmsdB của SpeechRecognizer (khoảng -2..10) đổi sang mức 0..1. */
    fun setVoiceLevel(db: Float) {
        val n = ((db + 2f) / 11f).coerceIn(0f, 1f)
        voiceTarget = if (n < 0.07f) 0f else Math.pow(n.toDouble(), 0.8).toFloat()
        // phân biệt tiếng nói với ồn nền: nền hạ ngay theo mức thấp nhất, tăng rất chậm
        noiseFloor = if (db < noiseFloor) db else minOf(noiseFloor + 0.02f, 5f)
        if (db > max(noiseFloor + 2.5f, 1.5f)) speechUntil = SystemClock.uptimeMillis() + 350
    }

    fun setVoicePartial(t: String) {
        // có thêm chữ mới cũng là đang nói (phòng dịch vụ không báo âm lượng)
        if (t != voicePartial) speechUntil = max(speechUntil, SystemClock.uptimeMillis() + 350)
        voicePartial = t
        if (listening) invalidate()
    }

    fun setTrLang(code: String) { trLang = code; invalidate() }
    fun setTrMode(m: Int) { trMode = m.coerceIn(0, 2); invalidate() }
    fun setTrFrom(code: String) { trFrom = code; invalidate() }
    fun showTrFull(t: String) { trFull = t; invalidate() }

    fun setGmOn(on: Boolean) {
        gmOn = on
        if (on) trOn = false
        gmStatus = 0; gmText = ""
        queryEng.reset(); queryEng.telex = telex; queryDone = ""
        gmSug = emptyList()
        metrics(); requestLayout(); layoutKeys(); invalidate()
    }

    fun setGmEngine(i: Int) { gmEngine = i.coerceIn(0, 3); invalidate() }

    /** Danh sách gợi ý tìm kiếm (từ Google Suggest) hiện ở hàng dưới ô nhập. */
    fun setGmSuggest(list: List<String>) {
        if (!gmOn) return
        gmSug = list; layoutGmSug(); invalidate()
    }

    private fun layoutGmSug() {
        gmSugShown = 0
        if (!gmOn || width <= 0) return
        val y0 = toolH + gmRow1 + 3 * dp
        val y1 = toolH + barH - 3 * dp
        text.typeface = tf; text.textSize = 13 * dp
        var x = 6 * dp
        for (i in gmSug.indices) {
            if (i >= gmSugKeys.size) break
            val room = width - 6 * dp - x
            if (room < 50 * dp) break
            var tw = text.measureText(gmSug[i]) + 22 * dp
            if (tw > room) { if (i == 0) tw = room else break }
            gmSugKeys[i].r.set(x, y0, x + tw, y1)
            x += tw + 6 * dp
            gmSugShown++
        }
    }

    /** Trạng thái dải Google: 0 gợi ý, 1 đang hỏi, 2 kết quả, 3 lỗi. */
    fun setGemini(status: Int, t: String = "") {
        gmStatus = status; gmText = t
        invalidate()
    }

    fun setTrOn(on: Boolean) {
        trOn = on
        if (on) gmOn = false
        trFull = ""
        if (!on) { trStatus = 0; trText = "" }
        metrics(); requestLayout(); layoutKeys(); invalidate()
    }

    /** Trạng thái dải dịch: 0 gợi ý, 1 đang dịch, 2 kết quả, 3 lỗi, 4 ô không hỗ trợ. */
    fun setTranslation(status: Int, src: String = "", dst: String = "", t: String = "") {
        trStatus = status; trSrc = src; trDst = dst; trText = t
        invalidate()
    }



    private fun tfForPack(i: Int): Typeface? = when (i) {
        else -> null   // chỉ dùng emoji của máy
    }

    private fun loadEmojiPack() { emojiTf = tfForPack(emojiPack); faceOk.clear(); recentCache = null }

    private val probe = Paint()
    private val faceOk = HashMap<String, Int>()   // 0 hệ thống, 1 gói đang chọn, 2 Noto đóng gói, -1 không vẽ được

    private fun fullTf(): Typeface? = null

    /** Chọn font vẽ emoji: gói đang chọn; thiếu glyph (cờ, emoji mới...) thì dùng Noto đóng gói, rồi tới font máy. */
    private fun faceCode(e: String): Int = faceOk.getOrPut(e) {
        probe.typeface = emojiTf ?: tf
        if (probe.hasGlyph(e)) return@getOrPut if (emojiTf != null) 1 else 0
        val full = fullTf()
        if (full != null) { probe.typeface = full; if (probe.hasGlyph(e)) return@getOrPut 2 }
        probe.typeface = Typeface.DEFAULT
        if (probe.hasGlyph(e)) 0 else -1
    }

    private fun faceFor(e: String): Typeface = when (faceCode(e)) {
        1 -> emojiTf ?: tf
        2 -> fullTf() ?: tf
        else -> tf
    }

    private fun setPack(i: Int) {
        emojiPack = i
        prefsRef?.edit()?.putInt("emojiPack", i)?.apply()
        loadEmojiPack(); invalidate()
    }

    /** Chiều cao thêm phía dưới để nâng bàn phím lên (không áp dụng khi xoay ngang). */
    private fun liftPx(): Float {
        val land = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return if (land) 0f else lift / 100f * 80f * dp
    }

    private fun changeLift(d: Int) {
        val n = (lift + d).coerceIn(0, 100)
        if (n == lift) return
        lift = n
        prefsRef?.edit()?.putInt("lift", n)?.apply()
        requestLayout(); invalidate()
    }

    /** Bật / tắt chip "Quét QR" trên thanh công cụ (chỉ hiện khi nút QR đang bật). */
    fun setQrShot(on: Boolean) {
        val v = on && showQr
        if (qrShot == v) return
        qrShot = v
        layoutKeys(); invalidate()
    }

    /** Nội dung vừa sao chép, hiện 1 lần trên thanh công cụ để dán nhanh. null = ẩn. */
    fun setQuick(it: ClipStore.Item?) {
        quickItem = if (quickOn) it else null
        quickBmp?.recycle(); quickBmp = null
        val q = quickItem
        if (q != null && q.type == "i" && (q.thumb.isNotEmpty() || q.file.isNotEmpty())) {
            try {
                val f = File(ClipStore.dir(context), if (q.thumb.isNotEmpty()) q.thumb else q.file)
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.path, o)
                var s = 1
                while (o.outWidth / s > 160 || o.outHeight / s > 160) s *= 2
                quickBmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = s })
            } catch (e: Throwable) { quickBmp = null }
        }
        layoutKeys(); invalidate()
    }

    fun setClips(l: List<ClipStore.Item>) {
        clips = l
        val ids = l.map { it.id }.toSet()
        thumbs.keys.retainAll(ids); thumbFailed.clear()
        layoutClips()
        clipScroll = clipScroll.coerceIn(0f, maxClipScroll())
        invalidate()
    }

    fun flashLang() {
        langShownAt = SystemClock.uptimeMillis()
        invalidate()
        handler.postDelayed({ invalidate() }, 1300)
    }

    fun setPage(p: Page) = slidePageChange(p) { setPageNow(p) }

    private fun setPageNow(p: Page) {
        stopEmoFling()
        if (emoSearch) { emoSearch = false; metrics(); requestLayout() }
        if (p == Page.EMOJI && page != Page.EMOJI && recents.isNotEmpty()) { cat = RECENT; emoScroll = 0f }
        page = p; trackpad = false; gridTouch = false
        handler.removeCallbacks(clipLong)
        layoutKeys(); invalidate()
    }

    fun autoCap(on: Boolean) {
        if (shift == 2) return
        val ns = if (on) 1 else 0
        if (ns != shift) { shift = ns; invalidate() }
    }

    fun setEnter(label: String, blue: Boolean) { returnLabel = label; returnBlue = blue; invalidate() }

    /** Ô địa chỉ web / email luôn hiện hàng ". ," (email: "@ .") dù tuỳ chọn có tắt. */
    private fun punctOn() = punct || fieldKind != 0

    fun setFieldKind(k: Int) {
        if (k == fieldKind) return
        fieldKind = k
        layoutKeys(); invalidate()
    }

    // độ rộng của 3 ô gợi ý: bình thường 1:1:1. Chữ nào không vừa ô thì các ô khác nhường chỗ (ô rỗng thu về 0,
    // nếu vẫn chưa đủ thì ô dài chiếm cả dải) để luôn thấy đủ chữ, không bị cắt "…".
    private var sugW = floatArrayOf(1f, 1f, 1f)
    private var sugReq = 0
    private var sugWide = false
    private val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** [wide]: 0 ba ô đều nhau; 1 ô đầu rộng (hai ô sau hẹp); 2 hai ô đầu rộng, ô cuối ẩn. */
    fun setSuggestions(l: List<String>, wide: Int = 0) {
        sugs = l
        sugReq = wide
        layoutSugs()
        invalidate()
    }

    private fun layoutSugs() {
        val w = width.toFloat()
        if (w <= 0f) return
        val base = when (sugReq) { 1 -> floatArrayOf(1.7f, 0.65f, 0.65f); 2 -> floatArrayOf(1.5f, 1.5f, 0f); else -> floatArrayOf(1f, 1f, 1f) }
        val bt = base.sum()
        measurePaint.typeface = tf
        // bề ngang cần để hiện đủ chữ ở cỡ 12dp (cỡ nhỏ nhất vẫn dễ đọc)
        val need = FloatArray(3) { i ->
            var t = sugs.getOrElse(i) { "" }
            if (t.isEmpty()) 0f else {
                if (i == 0 && t.length > 1 && t.startsWith("“") && !t.endsWith("”")) t += "”"
                measurePaint.textSize = 12 * dp
                measurePaint.measureText(t) + 16 * dp
            }
        }
        var px = FloatArray(3) { w * base[it] / bt }
        var fits = true
        for (i in 0..2) if (base[i] > 0f && need[i] > px[i]) fits = false
        sugWide = sugReq != 0
        if (!fits) {
            sugWide = true
            val total = need.sum()
            if (total <= w) {
                val extra = (w - total) / need.count { it > 0f }.coerceAtLeast(1)
                px = FloatArray(3) { if (need[it] > 0f) need[it] + extra else 0f }
            } else {
                val big = (0..2).maxByOrNull { need[it] } ?: 0
                px = FloatArray(3).also { it[big] = w }
            }
        }
        sugW = px
        val tot = px.sum()
        var x = 0f
        for (i in 0..2) {
            val wi = w * px[i] / tot
            sugKeys[i].r.set(x, toolH, x + wi, toolH + barH)
            x += wi
        }
    }

    private fun sugKeyAt(x: Float): Key {
        for (i in 0..2) if (sugW[i] > 0f && x < sugKeys[i].r.right) return sugKeys[i]
        return sugKeys[if (sugW[1] > 0f) 1 else 0]
    }

    // ---------- giữ phím ra ký tự phụ ----------
    private var altOn = true
    private var altKey: Key? = null
    private var altActive = false
    private val altMap: Map<Char, String> =
        ("qwertyuiop".zip("1234567890") + "asdfghjkl".zip("@#₫_&-+()") + "zxcvbnm".zip("*\"':;!?"))
            .associate { it.first to it.second.toString() }
    private fun altOf(k: Key): String? =
        if (k.code == MICKEY) "," else if (altOn && page == Page.LETTERS && !emoSearch && k.code > SPACE) altMap[k.code.toChar()] else null
    private val altHold = Runnable {
        if (altKey != null) {
            altActive = true
            if (haptic) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            invalidate()
        }
    }

    // ---------- vuốt trái phím xoá + hoàn tác ----------
    private var swipeDel = true
    private var touchAssist = true   // chống chạm nhầm: bù lệch ngón cái + chỉ đổi phím khi ngón ra hẳn khỏi phím cũ
    private var swipeDown = true
    private val swipeSink = Key("", SWIPESINK)  // phím giả: cú vuốt đã nhận, không gõ ký tự khi nhấc tay
    private var ghostT = 0L; private var ghostX = 0f; private var ghostY = 0f
    private val sx = FloatArray(16)
    private val sy = FloatArray(16)
    private var swipeWords = 0
    private var delDownX = 0f
    private var delWords = 0
    private var undoOn = false
    private val undoKey = Key("", UNDO)
    private val undoHide = Runnable { setUndo(false) }
    fun setUndo(on: Boolean) {
        handler.removeCallbacks(undoHide)
        undoOn = on
        if (on) handler.postDelayed(undoHide, 10000)
        if (width > 0) layoutChip(width.toFloat())
        invalidate()
    }
    private fun undoRect(): RectF {
        val right = width - (if (toolH > 0f && showGear) 60 * dp else 6 * dp)
        val top = if (toolH > 0f) 0f else toolH
        val h = if (toolH > 0f) toolH else barH
        return RectF(right - 108 * dp, top + 4 * dp, right, top + h - 4 * dp)
    }
    private fun drawUndo(cv: Canvas) {
        if (!undoOn || isPanel() || (toolH <= 0f && barH <= 0f)) return
        val r = undoRect()
        fill.color = cBlue
        cv.drawRoundRect(r, r.height() / 2, r.height() / 2, fill)
        text.typeface = tfMed; text.textSize = 13 * dp; text.color = 0xFFFFFFFF.toInt()
        cv.drawText("↶ Hoàn tác", r.centerX(), ty(r.centerY(), text), text)
        text.typeface = tf
    }

    // ---------- chế độ một tay ----------
    private var oneHand = 0 // 0 tắt, 1 sát trái, 2 sát phải
    private val sideKey = Key("", ONESIDE)
    private val fullKey = Key("", ONEFULL)
    private fun oneActive() = oneHand != 0 && halves == null && !isPanel() &&
        resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
    private fun setOneHand(v: Int) {
        oneHand = v
        prefsRef?.edit()?.putInt("oneHand", v)?.apply()
        layoutKeys(); invalidate()
    }
    private fun drawOneHand(cv: Canvas) {
        if (!oneActive()) return
        for (k in listOf(sideKey, fullKey)) {
            val cx = k.r.centerX(); val cy = k.r.centerY()
            fill.color = if (pressed.containsValue(k)) cKey else cSpecial
            cv.drawCircle(cx, cy, minOf(k.r.width() * 0.38f, 20 * dp), fill)
            stroke.color = cText; stroke.strokeWidth = 2f * dp
            val a = 6 * dp
            if (k === sideKey) { // mũi tên chỉ sang bên còn lại
                val d = if (oneHand == 1) 1f else -1f
                cv.drawLine(cx - d * a / 2, cy - a, cx + d * a / 2, cy, stroke)
                cv.drawLine(cx + d * a / 2, cy, cx - d * a / 2, cy + a, stroke)
            } else { // mở rộng lại toàn màn hình
                cv.drawLine(cx - a, cy, cx + a, cy, stroke)
                cv.drawLine(cx - a, cy, cx - a / 3, cy - a * 0.65f, stroke); cv.drawLine(cx - a, cy, cx - a / 3, cy + a * 0.65f, stroke)
                cv.drawLine(cx + a, cy, cx + a / 3, cy - a * 0.65f, stroke); cv.drawLine(cx + a, cy, cx + a / 3, cy + a * 0.65f, stroke)
            }
            stroke.strokeWidth = 1.6f * dp
        }
    }

    // ---------- tìm emoji bằng tiếng Việt ----------
    var emoSearch = false
        private set
    private val findKey = Key("🔍", EMOFIND)
    private val queryEng = VietEngine()
    private var queryDone = ""          // các từ đã gõ xong của câu tìm
    private var found: List<String> = emptyList()
    private var foundScroll = 0f
    private var foundDownX = 0f
    private var foundStart = 0f
    private var foundTouch = false
    private var foundDrag = false
    private val emojiNames: List<Pair<String, List<String>>> by lazy {
        try {
            context.assets.open("dict/emoji_vi.txt").bufferedReader(Charsets.UTF_8).useLines { seq ->
                seq.mapNotNull { l -> val p = l.split('\t'); if (p.size == 2) p[0] to p[1].split(',') else null }.toList()
            }
        } catch (e: Exception) { emptyList() }
    }
    private fun query() = queryDone + queryEng.text()

    /** Xếp hạng: đúng cả dấu trước, rồi đến khớp không dấu. */
    private fun searchEmoji() {
        foundScroll = 0f
        val q = query().trim().lowercase()
        if (q.isEmpty()) { found = emptyList(); return }
        val plain = Dict.strip(q)
        val marked = plain != q
        fun hit(name: String, key: String) = name == key || name.startsWith(key) || " $name".contains(" $key")
        found = emojiNames.mapNotNull { (e, names) ->
            val score = when {
                names.any { it == q } -> 0
                names.any { hit(it, q) } -> 1
                !marked && names.any { Dict.strip(it) == plain } -> 2
                !marked && names.any { hit(Dict.strip(it), plain) } -> 3
                else -> return@mapNotNull null
            }
            e to score
        }.sortedBy { it.second }.map { it.first }
    }

    private fun setEmoSearch(on: Boolean) {
        emoSearch = on
        queryEng.reset(); queryEng.telex = telex; queryDone = ""; found = emptyList(); foundScroll = 0f
        page = if (on) Page.LETTERS else Page.EMOJI
        shift = 0
        metrics(); requestLayout(); layoutKeys(); invalidate()
    }

    /** Phím bấm khi đang tìm: gõ vào ô tìm, không gửi ra ứng dụng. */
    private fun searchInput(code: Int) {
        when (code) {
            DEL -> when {
                !queryEng.isEmpty() -> queryEng.backspace()
                queryDone.isNotEmpty() -> queryDone = queryDone.dropLast(1)
                else -> { if (emoSearch) setEmoSearch(false); return }
            }
            SPACE -> { queryDone = query() + " "; queryEng.reset() }
            else -> {
                val ch = code.toChar()
                if (!queryEng.push(ch)) { queryDone = query() + ch; queryEng.reset() }
            }
        }
        if (emoSearch) searchEmoji() else { gmStatus = 0; if (gmOn) listener?.onGmQuery(query()) }
        invalidate()
    }

    private val caretBlink = Runnable { if (emoSearch) invalidate() }
    private fun queryW() = 112 * dp
    private fun emoW() = 40 * dp
    private fun drawSearchBar(cv: Canvas) {
        val oy = toolH; val cy = oy + barH / 2
        val w = width.toFloat()
        fill.color = (cText and 0x00FFFFFF) or 0x16000000
        cv.drawRoundRect(6 * dp, oy + 5 * dp, queryW(), oy + barH - 5 * dp, 10 * dp, 10 * dp, fill)
        text.textAlign = Paint.Align.LEFT; text.typeface = tf; text.textSize = 14 * dp
        val empty = query().isEmpty()
        var q = if (empty) "Tìm emoji…" else query()
        text.color = if (empty) cHint else cText
        while (q.length > 1 && text.measureText(q) > queryW() - 26 * dp) q = q.drop(1)
        val x0 = 14 * dp
        val caretX = if (empty) x0 else x0 + text.measureText(q)
        cv.drawText(q, if (empty) x0 + 4 * dp else x0, ty(cy, text), text)
        // dấu nháy nhấp nháy: cho biết chữ sẽ được gõ vào đâu
        if ((SystemClock.uptimeMillis() / 500) % 2L == 0L) {
            fill.color = cBlue
            cv.drawRoundRect(caretX, cy - 9 * dp, caretX + 2 * dp, cy + 9 * dp, 1 * dp, 1 * dp, fill)
        }
        handler.removeCallbacks(caretBlink)
        handler.postDelayed(caretBlink, 500)
        text.textAlign = Paint.Align.CENTER
        cv.save(); cv.clipRect(queryW() + 4 * dp, oy, w - 40 * dp, oy + barH)
        if (found.isEmpty() && query().isNotBlank()) {
            text.color = cHint; text.textSize = 13 * dp
            cv.drawText("Không thấy", (queryW() + w - 40 * dp) / 2, ty(cy, text), text)
        }
        text.color = cText; text.textSize = 25 * dp; text.typeface = emojiTf ?: tf
        for ((i, e) in found.withIndex()) {
            val x = queryW() + 4 * dp + i * emoW() - foundScroll + emoW() / 2
            if (x > -emoW() && x < w) { text.typeface = faceFor(e); cv.drawText(e, x, ty(cy, text), text) }
        }
        text.typeface = tf
        cv.restore()
        stroke.color = cText
        val cx = w - 20 * dp; val a = 5 * dp
        cv.drawLine(cx - a, cy - a, cx + a, cy + a, stroke)
        cv.drawLine(cx - a, cy + a, cx + a, cy - a, stroke)
    }

    private fun searchBarTouch(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN && e.y >= toolH && e.y < toolH + barH) {
            foundTouch = true; foundDrag = false; foundDownX = e.x; foundStart = foundScroll
            return true
        }
        if (!foundTouch) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = e.x - foundDownX
                if (!foundDrag && abs(dx) > 8 * dp) foundDrag = true
                if (foundDrag) {
                    val maxS = max(0f, found.size * emoW() - (width - 40 * dp - queryW() - 4 * dp))
                    foundScroll = (foundStart - dx).coerceIn(0f, maxS); invalidate()
                }
            }
            MotionEvent.ACTION_UP -> {
                foundTouch = false
                if (!foundDrag) {
                    if (e.x >= width - 40 * dp) { feedback(0); setEmoSearch(false) }
                    else if (e.x > queryW()) {
                        val i = ((e.x - queryW() - 4 * dp + foundScroll) / emoW()).toInt()
                        if (i in found.indices) { feedback(0); noteEmoji(found[i]); listener?.onEmoji(found[i]) }
                    }
                }
            }
            MotionEvent.ACTION_CANCEL -> foundTouch = false
        }
        return true
    }

    // ---------- bố cục ----------
    private fun c(ch: Char) = Key(ch.toString(), ch.code)
    private fun s(code: Int, label: String = "") = Key(label, code)

    private fun bottomRow(first: Key, withPunct: Boolean): List<Key> {
        val l = ArrayList<Key>()
        l.add(first)
        if (!(withPunct && swipeLang && punct)) l.add(s(GLOBE))
        if (showEmojiKey) l.add(s(EMOJI))
        if (micRow && fieldKind != 2) l.add(s(MICKEY))
        else if (withPunct) l.add(if (fieldKind == 2) c('@') else c(','))
        l.add(s(SPACE))
        if (withPunct) l.add(c('.'))
        l.add(s(ENTER))
        return l
    }

    private fun buildRows(): List<List<Key>> {
        return when (page) {
            Page.LETTERS -> (if (numRow) listOf("1234567890".map { c(it) }) else emptyList()) + listOf(
                "qwertyuiop".map { c(it) },
                "asdfghjkl".map { c(it) },
                listOf(s(SHIFT)) + "zxcvbnm".map { c(it) } + listOf(s(DEL)),
                bottomRow(s(NUM, "123"), punctOn())
            )
            Page.NUMBERS -> listOf(
                "1234567890".map { c(it) },
                "-/:;()₫&@\"".map { c(it) },
                listOf(s(SYM, "#+=")) + ".,?!'".map { c(it) } + listOf(s(DEL)),
                bottomRow(s(ABC, "ABC"), false)
            )
            Page.SYMBOLS -> listOf(
                "[]{}#%^*+=".map { c(it) },
                "_\\|~<>€£¥•".map { c(it) },
                listOf(s(NUM, "123")) + ".,?!'".map { c(it) } + listOf(s(DEL)),
                bottomRow(s(ABC, "ABC"), false)
            )
            Page.EMOJI -> listOf(
                emptyList(), emptyList(), emptyList(),
                listOf(s(ABC, "ABC"), findKey, Key(RECENT_ICON, CAT0 - RECENT)) + Dict.catIcons.mapIndexed { i, ic -> Key(ic, CAT0 - i) } + listOf(s(DEL))
            )
            Page.CLIP -> listOf(
                emptyList(), emptyList(), emptyList(),
                listOf(s(ABC, "ABC"), s(DEL))
            )
            // bàn số riêng cho ô PIN / mã số: 3 cột số, cột phải là xoá và nút Xong cao ba hàng
            Page.PIN -> listOf(
                listOf(c('1'), c('2'), c('3'), s(DEL)),
                listOf(c('4'), c('5'), c('6'), s(ENTER)),
                listOf(c('7'), c('8'), c('9')),
                listOf(s(ABC, "ABC"), c('0'), s(SYM, "#+="))
            )
        }
    }

    private fun layoutPin(w: Float) {
        val edge = 3 * dp
        val g = 6 * dp
        val bw = minOf(w - 2 * edge, 460 * dp)
        val x0 = (w - bw) / 2
        val cw = (bw - 3 * g) / 4
        fun colX(i: Int) = x0 + i * (cw + g)
        val step = rh() + gapV
        for ((ri, row) in rows.withIndex()) {
            val top = rowsTop + ri * step
            for ((ci, k) in row.withIndex()) {
                if (k.code == ENTER) k.r.set(colX(3), top, colX(3) + cw, rowsTop + 3 * step + rh())
                else k.r.set(colX(ci), top, colX(ci) + cw, top + rh())
            }
        }
    }

    // ---------- bàn phím tách đôi (như iPad) ----------
    /** Tách đôi khi xoay ngang hoặc màn hình đủ rộng (điện thoại gập khi mở ra). Bảng emoji / ghi tạm giữ nguyên toàn chiều ngang. */
    private fun splitActive(): Boolean {
        if (isPanel() || page == Page.PIN || splitMode == 0) return false
        val w = width.toFloat()
        if (w <= 0f) return false
        if (splitMode == 2) return true
        val land = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        return land || w / dp >= 560f
    }

    private fun dup(k: Key) = Key(k.label, k.code).also { it.ghost = true }

    /** Hàng chữ: phím đặc biệt đầu hàng (shift, 123, #+=) về nửa trái, phím cuối hàng (xoá) về nửa phải; mỗi nửa lặp lại phím sát giữa của nửa kia. */
    private fun splitLetterRow(row: List<Key>): Pair<List<Key>, List<Key>> {
        val lead = row.firstOrNull()?.takeIf { it.code < 0 }
        val trail = row.lastOrNull()?.takeIf { it.code < 0 && it !== lead }
        val mid = row.subList(if (lead != null) 1 else 0, row.size - (if (trail != null) 1 else 0))
        val n = mid.size
        val cut = (n + 1) / 2   // zxcv | bnm, qwert | yuiop, asdfg | hjkl
        val l = mid.subList(0, cut); val r = mid.subList(cut, n)
        val left = ArrayList<Key>(); val right = ArrayList<Key>()
        lead?.let { left.add(it) }
        left.addAll(l)
        if (splitDup && r.isNotEmpty()) left.add(dup(r.first()))
        if (splitDup && l.isNotEmpty()) right.add(dup(l.last()))
        right.addAll(r)
        trail?.let { right.add(it) }
        return left to right
    }

    /** Hàng dưới: phím cách tách làm hai, mỗi nửa một phím cách. */
    private fun splitBottomRow(row: List<Key>): Pair<List<Key>, List<Key>> {
        val si = row.indexOfFirst { it.code == SPACE }
        if (si < 0) return row to emptyList()
        val left = ArrayList<Key>(row.subList(0, si)); left.add(Key("", SPACE))
        val right = ArrayList<Key>(); right.add(Key("", SPACE)); right.addAll(row.subList(si + 1, row.size))
        return left to right
    }

    private fun buildSplitRows(): List<Pair<List<Key>, List<Key>>> {
        val base = buildRows()
        return base.mapIndexed { i, row -> if (i == base.size - 1) splitBottomRow(row) else splitLetterRow(row) }
    }

    /**
     * Mỗi nửa là một khối chữ nhật đều: 5 cột phím chữ bằng nhau (6 cột nếu bật phím lặp).
     * Shift, xoá, enter nở ra cho đầy khối; chỉ hàng "hjkl" thụt vào nửa phím như bàn phím thường.
     */
    private fun layoutSplit(h: List<Pair<List<Key>, List<Key>>>, w: Float) {
        val eL = 3 * dp + edgeLdp * dp
        val eR = 3 * dp + edgeRdp * dp
        val edge = maxOf(eL, eR)
        val g = 5 * dp
        val cols = if (splitDup) 6 else 5
        // màn hình hẹp thì nới mỗi nửa cho phím đỡ nhỏ; màn hình rất rộng thì không kéo phím quá to
        val frac = (if (w / dp < 700f) max(splitW + 4, 46) else splitW).coerceAtMost(48) / 100f
        val kw = minOf((w * frac - edge - (cols - 1) * g) / cols, 60 * dp).coerceAtLeast(20 * dp)
        val block = cols * kw + (cols - 1) * g
        val leftX = eL
        val rightX = w - eR - block

        /** Xếp một hàng đầy khối [x0, x0 + block]: phím có trọng số 0 giữ bề rộng kw, còn lại chia phần dư. */
        fun fillRow(list: List<Key>, x0: Float, top: Float, weight: (Key) -> Float) {
            if (list.isEmpty()) return
            var fixed = g * (list.size - 1)
            var total = 0f
            for (k in list) { val wt = weight(k); if (wt == 0f) fixed += kw else total += wt }
            val unit = if (total > 0f) (block - fixed) / total else 0f
            var x = x0
            for (k in list) {
                val wt = weight(k)
                val kwid = if (wt == 0f) kw else unit * wt
                k.r.set(x, top, x + kwid, top + rh()); x += kwid + g
            }
        }

        for ((ri, pair) in h.withIndex()) {
            val (left, right) = pair
            val top = rowsTop + ri * (rh() + gapV)
            if (ri == h.size - 1) {
                // hàng dưới: phím cách rộng gấp đôi các phím khác
                val bottomW: (Key) -> Float = { k ->
                    when (k.code) {
                        SPACE -> 2.2f
                        NUM, ABC, ENTER -> 1.4f
                        else -> 1f
                    }
                }
                fillRow(left, leftX, top, bottomW)
                fillRow(right, rightX, top, bottomW)
            } else {
                for ((half, list) in listOf(left, right).withIndex()) {
                    val x0 = if (half == 0) leftX else rightX
                    if (list.any { it.code < 0 }) fillRow(list, x0, top) { if (it.code < 0) 1f else 0f }
                    else {
                        // hàng chỉ có chữ: đủ cột thì xếp đầy, thiếu thì canh giữa khối
                        val used = list.size * kw + (list.size - 1) * g
                        var x = x0 + (block - used) / 2
                        for (k in list) { k.r.set(x, top, x + kw, top + rh()); x += kw + g }
                    }
                }
            }
        }
    }

    private fun layoutKeys() {
        popStart.clear(); popGone.clear()
        val w = width.toFloat()
        if (w <= 0f) return
        halves = if (splitActive()) buildSplitRows() else null
        rows = halves?.map { it.first + it.second } ?: buildRows()
        layoutClips()
        val edge = 3 * dp
        val g = 6 * dp
        val kw = (w - 2 * edge - 9 * g) / 10
        val sw = kw * 1.33f
        layoutSugs()
        var tx = 0f
        val tools = if (hubActive()) leadKeys() + extraKeys() else toolKeys()
        // nhiều biểu tượng trên màn hẹp thì thu ô lại cho khỏi đè bánh răng
        val slot = if (tools.isEmpty()) 52 * dp else minOf(52 * dp, (w - (if (showGear) 56 * dp else 0f)) / tools.size)
        for (k in tools) { k.r.set(tx, 0f, tx + slot, toolH); tx += slot }
        toolLeft = tx
        layoutChip(w)
        trLangKey.r.set(0f, toolH, 84 * dp, toolH + barH)
        gmEngKey.r.set(0f, toolH, 64 * dp, toolH + gmRow1)
        gmAskKey.r.set(w - 46 * dp - 76 * dp, toolH, w - 46 * dp, toolH + gmRow1)
        trCloseKey.r.set(w - 46 * dp, toolH, w, toolH + gmRow1)
        trResKey.r.set(84 * dp, toolH, w - 46 * dp, toolH + gmRow1)
        layoutGmSug()
        gearKey.r.set(w - 56 * dp, 0f, w, toolH)
        toolRight = if (showGear) w - 56 * dp else w
        halves?.let { layoutSplit(it, w); return }
        if (oneActive()) {
            val kbW = w * 0.82f
            val x0 = if (oneHand == 2) w - kbW else 0f
            layoutRows(kbW)
            for (row in rows) for (k in row) k.r.offset(x0, 0f)
            val gx = if (oneHand == 2) 0f else kbW
            val mid = rowsTop + area() / 2
            sideKey.r.set(gx, rowsTop, gx + w - kbW, mid)
            fullKey.r.set(gx, mid, gx + w - kbW, rowsTop + area())
        } else if (!isPanel() && resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE && edgeLdp + edgeRdp > 0) {
            // xoay ngang: chừa thêm lề hai bên cho dễ bấm phím sát mép
            val l = edgeLdp * dp
            val r = edgeRdp * dp
            layoutRows(w - l - r)
            for (row in rows) for (k in row) k.r.offset(l, 0f)
        } else layoutRows(w)
    }

    /** Có chip dán nhanh và / hoặc chip "Quét QR": ẩn các icon công cụ, chip chiếm chỗ đó (chừa nút Hoàn tác nếu đang hiện). */
    private fun layoutChip(w: Float) {
        val gearW = if (showGear) 56 * dp else 0f
        val active = quickItem != null || qrShot
        val l = if (active) 4 * dp else toolLeft + 4 * dp
        var r = if (active) w - gearW - 4 * dp else minOf(w - gearW - 4 * dp, l + 200 * dp)
        if (undoOn && toolH > 0f) r = minOf(r, undoRect().left - 6 * dp)
        chipRect.setEmpty(); qrChipRect.setEmpty()
        if (toolH <= 0f || r - l < 70 * dp) return
        val top = 4 * dp
        val bot = toolH - 4 * dp
        if (quickItem != null && qrShot && r - l >= 150 * dp) {
            val mid = l + (r - l) * 0.5f
            chipRect.set(l, top, mid - 2 * dp, bot)
            qrChipRect.set(mid + 2 * dp, top, r, bot)
        } else if (quickItem != null) chipRect.set(l, top, r, bot)
        else if (qrShot) qrChipRect.set(l, top, minOf(r, l + 200 * dp), bot)
    }

    private fun layoutRows(w: Float) {
        val edge = 3 * dp
        val g = 6 * dp
        val kw = (w - 2 * edge - 9 * g) / 10
        val sw = kw * 1.33f
        if (page == Page.PIN) { layoutPin(w); return }
        for ((ri, row) in rows.withIndex()) {
            if (row.isEmpty()) continue
            val top = rowsTop + ri * (rh() + gapV)
            val bot = top + rh()
            when {
                ri == rows.size - 1 && (page == Page.EMOJI || page == Page.CLIP) -> {
                    row.first().r.set(edge, top, edge + sw, bot)
                    row.last().r.set(w - edge - sw, top, w - edge, bot)
                    val lead = if (row.size > 2 && row[1] === findKey) 2 else 1
                    val n = row.size - 1 - lead
                    val cw = if (n > 0) (w - 2 * edge - 2 * sw - 2 * g) / n else 0f
                    var x = edge + sw + g
                    if (lead == 2) { // nút tìm chiếm một ô như các nhóm
                        val each = (w - 2 * edge - 2 * sw - 2 * g) / (n + 1)
                        row[1].r.set(x, top, x + each, bot); x += each
                        for (i in 2..n + 1) { row[i].r.set(x, top, x + each, bot); x += each }
                    } else for (i in 1..n) { row[i].r.set(x, top, x + cw, bot); x += cw }
                }
                ri == rows.size - 1 -> {
                    val longEnter = (punctOn() && page == Page.LETTERS) || row.any { it.code == MICKEY }
                    fun wd(k: Key) = when (k.code) {
                        NUM, ABC -> sw
                        GLOBE, EMOJI -> kw * 1.2f
                        ENTER -> if (longEnter) kw * 2.1f else kw * 2.7f
                        SPACE -> 0f
                        else -> kw
                    }
                    var fixed = 2 * edge + g * (row.size - 1)
                    for (k in row) fixed += wd(k)
                    val spaceW = (w - fixed).coerceAtLeast(kw * 2)
                    var x = edge
                    for (k in row) {
                        val kwid = if (k.code == SPACE) spaceW else wd(k)
                        k.r.set(x, top, x + kwid, bot); x += kwid + g
                    }
                }
                ri == rows.size - 2 -> {
                    row.first().r.set(edge, top, edge + sw, bot)
                    row.last().r.set(w - edge - sw, top, w - edge, bot)
                    val mid = row.size - 2
                    if (page == Page.LETTERS) {
                        var x = (w - (mid * kw + (mid - 1) * g)) / 2
                        for (i in 1..mid) { row[i].r.set(x, top, x + kw, bot); x += kw + g }
                    } else {
                        val mw = (w - 2 * edge - 2 * sw - (mid + 1) * g) / mid
                        var x = edge + sw + g
                        for (i in 1..mid) { row[i].r.set(x, top, x + mw, bot); x += mw + g }
                    }
                }
                row.size == 9 -> {
                    var x = (w - (9 * kw + 8 * g)) / 2
                    for (k in row) { k.r.set(x, top, x + kw, bot); x += kw + g }
                }
                else -> {
                    var x = edge
                    for (k in row) { k.r.set(x, top, x + kw, bot); x += kw + g }
                }
            }
        }
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        metrics()
        val h = toolH + barH + topGap + area() + bottomPad + liftPx()
        setMeasuredDimension(MeasureSpec.getSize(wSpec), h.toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { layoutKeys() }

    // ---------- vẽ ----------
    private val tyFm = Paint.FontMetrics()   // dùng lại, không cấp phát mới mỗi lần vẽ chữ
    private fun ty(cy: Float, p: Paint): Float { p.getFontMetrics(tyFm); return cy - (tyFm.ascent + tyFm.descent) / 2 }

    private fun isPanel() = page == Page.EMOJI || page == Page.CLIP

    override fun onDraw(cv: Canvas) {
        // lưới an toàn: một lỗi vẽ hiếm gặp chỉ làm bỏ qua khung hình đó, không làm sập cả bàn phím
        val sc = cv.save()
        try { drawAll(cv) } catch (e: Exception) { } finally { cv.restoreToCount(sc) }
    }

    private fun drawAll(cv: Canvas) {
        if (!emoScroller.isFinished && emoScroller.computeScrollOffset()) {
            emoScroll = emoScroller.currX.toFloat().coerceIn(0f, maxEmoScroll())
            postInvalidateOnAnimation()
        }
        val alpha = ((100 - bgTrans) * 255 / 100).coerceIn(0, 255)
        cv.drawColor((cBg and 0x00FFFFFF) or (alpha shl 24), PorterDuff.Mode.SRC)
        drawToolbar(cv)
        if (vcOverlay != null && SystemClock.uptimeMillis() - vcStart >= VC_MS) {
            vcClear()
            val t0 = SystemClock.uptimeMillis()
            for (c in flickWords.keys) flickSince[c] = t0   // chữ tiên đoán mờ dần hiện lại sau khi thoát ghi âm
        }
        if (vcOverlay != null) { drawVoiceClose(cv); postInvalidateOnAnimation() }
        else if (!(slideFull && slideActive())) drawBody(cv)   // đang trượt đổi tab: hiệu ứng đã phủ kín thân bàn phím, khỏi vẽ hai lần
        if (slideActive()) drawSlide(cv, alpha)
        drawFlick(cv)
        drawOneHand(cv)
        drawUndo(cv)
        if (!trackpad && !isPanel()) drawPops(cv) else popGone.clear()
        if (suffixOpen) drawSuffix(cv)
        if (!isPanel()) drawFlyers(cv) else flyers.clear()
        if (listening && !enterPending && !(slideIsVoice && slideActive())) drawVoiceOverlay(cv)
        if (menuOpen) drawMenu(cv)
        if (packMenuOpen) drawPackMenu(cv)
        if (trMenuOpen) drawTrMenu(cv)
        if (trFull.isNotEmpty()) drawTrFull(cv)
        if (loan.open) loan.draw(cv, width.toFloat(), height - liftPx(), cBg, cKey, cSpecial, cText, cHint, cBlue)
    }

    // ----- hiệu ứng thoát màn ghi âm: màn ghi âm trượt xuống và mờ dần, bàn phím chữ hiện dần từ mờ nhoè tới rõ nét -----
    private var vcOverlay: Bitmap? = null      // ảnh chụp màn ghi âm lúc vừa tắt
    private var vcBlur: Bitmap? = null         // ảnh bàn phím chữ thu nhỏ; phóng lên lại thành bản nhoè
    private var vcStart = 0L
    private val VC_MS = 340L
    private val vcPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private fun vcClear() {
        vcOverlay?.recycle(); vcBlur?.recycle()
        vcOverlay = null; vcBlur = null
    }

    private fun vcBegin() {
        vcClear()
        if (width <= 0 || !isShown || height <= toolH) return
        try {
            val h = (height - toolH).toInt()
            val o = slideSnap(toolH, h.toFloat(), { c -> drawVoiceOverlay(c) }) ?: return
            val bs = 10
            val b = Bitmap.createBitmap(maxOf(1, width / bs), maxOf(1, h / bs), Bitmap.Config.ARGB_8888)
            val c2 = Canvas(b); c2.scale(1f / bs, 1f / bs); c2.translate(0f, -toolH); drawBody(c2)
            vcOverlay = o; vcBlur = b; vcStart = SystemClock.uptimeMillis()
        } catch (e: Throwable) { vcClear() }
    }

    private fun drawVoiceClose(cv: Canvas) {
        val o = vcOverlay ?: return
        val t = ((SystemClock.uptimeMillis() - vcStart).toFloat() / VC_MS).coerceIn(0f, 1f)
        val e = 1f - (1f - t) * (1f - t) * (1f - t)        // chậm dần về cuối cho mượt
        val w = width.toFloat(); val hh = height - toolH
        vcBlur?.let {   // bản nhoè mờ đi khi bản rõ hiện lên
            vcPaint.alpha = (255 * (1f - e * e)).toInt().coerceIn(0, 255)
            cv.drawBitmap(it, null, RectF(0f, toolH, w, height.toFloat()), vcPaint)
        }
        cv.saveLayerAlpha(0f, toolH, w, height.toFloat(), (255 * e).toInt().coerceIn(0, 255))
        drawBody(cv)
        cv.restore()
        vcPaint.alpha = (255 * (1f - e)).toInt().coerceIn(0, 255)   // màn ghi âm trượt xuống và mờ dần
        cv.save(); cv.clipRect(0f, toolH, w, height.toFloat())
        cv.drawBitmap(o, 0f, toolH + e * hh, vcPaint)
        cv.restore()
        vcPaint.alpha = 255
    }

    /** Phần thân bàn phím (dải gợi ý, lưới emoji / ghi tạm, các hàng phím): đây là vùng trượt khi đổi tab. */
    private fun drawBarOrSearch(cv: Canvas) { if (emoSearch) drawSearchBar(cv) else drawBar(cv) }

    private fun drawBody(cv: Canvas) {
        drawBarOrSearch(cv)
        if (page == Page.EMOJI) drawEmojiGrid(cv)
        if (page == Page.CLIP) drawClipGrid(cv)
        for (row in rows) for (k in row) drawKey(cv, k)
    }

    // ----- hiệu ứng trượt trái / phải khi đổi tab -----
    // Chụp lại vùng cũ trước khi đổi, rồi trượt vùng cũ ra và vùng mới vào cùng lúc (vùng mới luôn vẽ lại theo trạng thái mới nhất).
    private var slideBmp: Bitmap? = null
    private var slideDrawer: ((Canvas) -> Unit)? = null
    private var slideDir = 1
    private var slideTop = 0f
    private var slideBotFn: () -> Float = { 0f }
    private var slideP = 1f
    private var slideAnim: ValueAnimator? = null
    private var enterPending = false      // vào màn ghi âm: đang mờ dần chữ tiên đoán, xong mới bắt đầu trượt
    private var flickOut = 1f             // độ đậm chữ tiên đoán trong lúc mờ đi (1 -> 0)
    private var enterAnim: ValueAnimator? = null
    private var slideIsVoice = false     // đang trượt vào màn ghi âm: màn ghi âm do hiệu ứng trượt vẽ, không vẽ chồng lên
    private var slideHidesFlick = false   // trượt đổi trang chữ/số/ký hiệu: ẩn chữ tiên đoán trên phím, trượt xong mới hiện mờ dần
    private val slideInterp = PathInterpolator(0.22f, 1f, 0.36f, 1f)   // êm: vào nhanh rồi giảm tốc dần (ease-out)

    private fun slideActive() = slideBmp != null && slideDrawer != null && slideP < 1f

    // hai ảnh chụp dùng lại giữa các lần đổi tab (0: tab cũ, 1: tab mới): không cấp phát vài MB mới mỗi lần đổi tab nên không bị GC làm khựng
    private val slidePool = arrayOfNulls<Bitmap>(2)
    private var slideNewBmp: Bitmap? = null   // tab mới đã chụp sẵn: lúc trượt chỉ dán ảnh, không vẽ lại cả bàn phím mỗi khung hình
    private var slideFull = false             // vùng trượt phủ kín thân bàn phím: không cần vẽ thân bàn phím bên dưới nữa

    private fun slideSnap(top: Float, h: Float, drawer: (Canvas) -> Unit, slot: Int = -1): Bitmap? {
        val w = width
        val hh = h.toInt()
        if (w <= 0 || hh <= 0 || !isShown) return null
        return try {
            val old = if (slot >= 0) slidePool[slot] else null
            val b: Bitmap
            if (old != null && !old.isRecycled && old.width == w && old.height == hh) { old.eraseColor(0); b = old }
            else { b = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888); if (slot >= 0) slidePool[slot] = b }
            val c = Canvas(b)
            c.translate(0f, -top)
            drawer(c)
            b
        } catch (e: Throwable) { null }
    }

    private fun slideStart(snap: Bitmap?, dir: Int, top: Float, botFn: () -> Float, drawer: (Canvas) -> Unit, hidesFlick: Boolean = false, snapNew: Boolean = false, full: Boolean = false) {
        slideAnim?.cancel()
        slideHidesFlick = false; slideIsVoice = false; slideFull = false; slideNewBmp = null
        if (snap == null || dir == 0) { invalidate(); return }
        // chụp luôn tab mới một lần: mỗi khung hình chỉ còn dán hai ảnh (rất nhẹ, kể cả màn hình 120 Hz)
        if (snapNew) { val nb = botFn() - top; if (nb > 0f) slideNewBmp = slideSnap(top, nb, drawer, 1) }
        slideFull = full
        slideHidesFlick = hidesFlick
        slideBmp = snap; slideDrawer = drawer; slideDir = dir; slideTop = top; slideBotFn = botFn; slideP = 0f
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 300
        a.interpolator = slideInterp
        a.addUpdateListener { slideP = it.animatedValue as Float; invalidate() }
        a.addListener(object : AnimatorListenerAdapter() {
            private var cancelled = false
            override fun onAnimationCancel(an: Animator) { cancelled = true }
            override fun onAnimationEnd(an: Animator) {
                if (slideAnim === a) {
                    slideAnim = null; slideBmp = null; slideDrawer = null; slideNewBmp = null; slideFull = false; slideP = 1f
                    // trượt xong: chữ tiên đoán mới bắt đầu hiện từ mờ lên rõ (không chạy lại nếu bị huỷ để trượt tiếp)
                    if (slideHidesFlick && !cancelled) {
                        val now = SystemClock.uptimeMillis()
                        for (c in flickWords.keys) flickSince[c] = now
                    }
                    slideHidesFlick = false
                    invalidate()
                }
            }
        })
        slideAnim = a
        a.start()
    }

    private fun drawSlide(cv: Canvas, bgAlpha: Int) {
        val bmp = slideBmp ?: return
        val drawer = slideDrawer ?: return
        val w = width.toFloat()
        val bot = slideBotFn()
        if (bot <= slideTop) return
        val e = slideP.coerceIn(0f, 1f)
        cv.save()
        cv.clipRect(0f, slideTop, w, bot)
        cv.drawColor((cBg and 0x00FFFFFF) or (bgAlpha shl 24), PorterDuff.Mode.SRC)
        cv.drawBitmap(bmp, -slideDir * e * w, slideTop, bmpPaint)          // tab cũ trôi ra
        val nb = slideNewBmp
        if (nb != null) cv.drawBitmap(nb, slideDir * (1f - e) * w, slideTop, bmpPaint)   // tab mới trôi vào (ảnh chụp sẵn)
        else {
            cv.translate(slideDir * (1f - e) * w, 0f)                       // tab mới trôi vào (vẽ trực tiếp)
            drawer(cv)
        }
        cv.restore()
    }

    private fun bodyBottom() = height - liftPx()

    /** Đổi trang bàn phím (chữ / số / ký hiệu / emoji / ghi tạm): trang đứng sau trượt vào từ bên phải, quay lại thì từ bên trái. */
    private fun slidePageChange(to: Page, change: () -> Unit) {
        val from = page
        val ok = to != from && width > 0 && !emoSearch && isShown
        val drawer: (Canvas) -> Unit = { c -> drawBody(c) }
        val snap = if (ok) slideSnap(toolH, bodyBottom() - toolH, drawer, 0) else null
        change()
        if (ok) slideStart(snap, Integer.signum(to.ordinal - from.ordinal), toolH, { bodyBottom() }, drawer, true, true, true)
    }

    /** Đổi nhóm emoji: lưới trượt sang trái nếu nhóm mới nằm bên phải thanh nhóm, sang phải nếu nằm bên trái. */
    private fun catPos(c: Int) = if (c == RECENT) -1 else c

    private fun slideCatChange(to: Int) {
        val from = cat
        val ok = to != from && page == Page.EMOJI && width > 0 && !emoSearch && isShown
        val drawer: (Canvas) -> Unit = { c -> drawBarOrSearch(c); drawEmojiGrid(c) }
        val snap = if (ok) slideSnap(toolH, gridBottom() - toolH, drawer, 0) else null
        stopEmoFling()
        cat = to; emoScroll = 0f
        if (ok) slideStart(snap, Integer.signum(catPos(to) - catPos(from)), toolH, { gridBottom() }, drawer, false, true)
    }

    /** 0: dải gợi ý, 1: dải dịch, 2: dải tìm Gemini / Google. */
    private fun barMode() = if (trOn) 1 else if (gmOn) 2 else 0

    private fun barStripH() = if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) 36 * dp else 44 * dp

    /** Bật / tắt / đổi giữa các dải dịch và tìm kiếm: dải trượt ngang tại chỗ, không làm cả bàn phím chuyển động. */
    private fun barSwitch(change: () -> Unit) {
        val from = barMode()
        val ok = width > 0 && isShown && !emoSearch && !isPanel()
        val drawer: (Canvas) -> Unit = { c -> if (barH > 0f) drawBarOrSearch(c) }
        val snap = if (ok && !(slideBmp != null && slideActive())) slideSnap(toolH, if (barH > 0f) barH else barStripH(), drawer, 0) else null   // đang trượt dở thì không chụp đè lên ảnh đang hiện
        change()
        if (!ok || slideBmp != null && slideActive()) return
        slideStart(snap, Integer.signum(barMode() - from), toolH, { toolH + barH }, drawer, false, true)
    }

    /** Chỉ một chức năng trên thanh công cụ hoạt động tại một thời điểm: mở chức năng nào thì đóng các chức năng còn lại. */
    private fun closeOtherTools(keep: Int) {
        if (keep != MIC && listening) listener?.onVoiceClose()
        if (keep != LOANBTN && loan.open) loan.open = false
        if (keep != TRANS && trOn) { setTrOn(false); listener?.onTrToggle(false) }
        if (keep != GMBTN && gmOn) { setGmOn(false); listener?.onGmToggle(false) }
        if (keep != CLIPBTN && page == Page.CLIP) setPage(Page.LETTERS)
        invalidate()
    }

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val iconCache = HashMap<Int, Bitmap>()
    private val catShort = listOf("MẶT CƯỜI", "ĐỘNG VẬT", "ĐỒ ĂN", "HOẠT ĐỘNG", "DU LỊCH", "ĐỒ VẬT", "BIỂU TƯỢNG", "CỜ", "THƯỜNG DÙNG")

    /** Mọi biểu tượng thanh công cụ đều dựng ra cùng một khung 24dp rồi lưu lại, nên bằng nhau và vẽ rất nhẹ. */
    private fun iconBmp(kind: Int): Bitmap = iconCache.getOrPut(kind) { Icons3D.render(kind, ((if (kind == Icons3D.NUM123 || kind == Icons3D.ABC) 30 else if (kind == Icons3D.ENTER) 27 else 24) * dp).toInt()) }

    private val iconDst = RectF()
    private fun drawToolIcon(cv: Canvas, kind: Int, cx: Float, cy: Float, scale: Float = 1f) {
        val b = iconBmp(kind)
        if (scale == 1f) { cv.drawBitmap(b, cx - b.width / 2f, cy - b.height / 2f, bmpPaint); return }
        val hw = b.width * scale / 2f; val hh = b.height * scale / 2f
        iconDst.set(cx - hw, cy - hh, cx + hw, cy + hh)
        cv.drawBitmap(b, null, iconDst, bmpPaint)
    }

    private fun drawToolbar(cv: Canvas) {
        if (toolH <= 0f) return
        val cy = toolH / 2
        val quickUp = (!chipRect.isEmpty || !qrChipRect.isEmpty) && !isPanel()
        val extras = if (hubActive()) extraKeys() else emptyList()
        for (k in (if (quickUp) emptyList() else visibleToolKeys())) {
            var cx = k.r.centerX()
            // nút xổ ra: trượt từ ⊞ sang phải, lần lượt từng nút, rõ dần và phóng to nhẹ
            val ei = extras.indexOf(k)
            var te = 1f
            if (ei >= 0) {
                val n = extras.size
                val stag = if (n > 1) 0.45f / (n - 1) else 0f
                val t = ((hubAnim - ei * stag) / (1f - 0.45f)).coerceIn(0f, 1f)
                te = 1f - (1f - t) * (1f - t) * (1f - t)
                if (te <= 0.001f) continue
            }
            val slideDx = if (ei >= 0) (hubKey.r.centerX() - cx) * (1f - te) * 0.6f else 0f
            val on = (k.code == CLIPBTN && page == Page.CLIP) || (k.code == TRANS && trOn) || (k.code == GMBTN && gmOn) ||
                (k.code == HUBBTN && hubOpen)
            val rec = k.code == MIC && listening && !voicePaused
            val cvSaved = cv.save()
            if (ei >= 0) {
                cv.translate(slideDx, 0f)
                cv.scale(0.7f + 0.3f * te, 0.7f + 0.3f * te, cx, cy)
                bmpPaint.alpha = (255 * te).toInt()
                fill.alpha = 255
            }
            if (on || rec || pressed.containsValue(k)) {
                fill.color = when {
                    rec -> 0x2BFF3B30
                    on -> 0x2B007AFF
                    else -> (cText and 0x00FFFFFF) or 0x18000000
                }
                if (ei >= 0) fill.alpha = (fill.alpha * te).toInt()
                cv.drawRoundRect(k.r.left + 6 * dp, 3 * dp, k.r.right - 6 * dp, toolH - 3 * dp, 10 * dp, 10 * dp, fill)
            }
            val kind = when (k.code) {
                CLIPBTN -> if (page == Page.CLIP) Icons3D.CLIP_ON else Icons3D.CLIP
                MIC -> if (listening && !voicePaused) Icons3D.MIC_REC else Icons3D.MIC
                LOANBTN -> Icons3D.LOAN
                QRBTN -> Icons3D.QR
                GMBTN -> Icons3D.GOOGLE
                HUBBTN -> Icons3D.HUB
                else -> Icons3D.TRANS
            }
            if (k.code == HUBBTN) {
                // ⊞ xoay 90° theo tiến độ xổ ra; chấm xanh khi có tiện ích đang chạy mà đang thu lại
                val sv = cv.save()
                cv.rotate(90f * hubAnim, cx, cy)
                drawToolIcon(cv, kind, cx, cy)
                cv.restoreToCount(sv)
                if (!hubOpen && (trOn || gmOn || loan.open)) {
                    fill.color = cBlue
                    cv.drawCircle(cx + 9 * dp, cy - 9 * dp, 3.2f * dp, fill)
                }
            } else drawToolIcon(cv, kind, cx, cy)
            cv.restoreToCount(cvSaved)
            bmpPaint.alpha = 255
            fill.alpha = 255
        }
        drawQuick(cv)
        drawQrChip(cv)
        if (showGear) {
            if (pressed.containsValue(gearKey)) {
                fill.color = (cText and 0x00FFFFFF) or 0x18000000
                cv.drawRoundRect(width - 50 * dp, 3 * dp, width - 6 * dp, toolH - 3 * dp, 10 * dp, 10 * dp, fill)
            }
            drawToolIcon(cv, Icons3D.GEAR, width - 28 * dp, cy)
        }
    }

    private fun drawQrChip(cv: Canvas) {
        if (!qrShot || qrChipRect.isEmpty || isPanel()) return
        val r = qrChipRect
        val cy = r.centerY()
        val down = pressed.containsValue(qrChipKey)
        fill.color = (cBlue and 0x00FFFFFF) or (if (down) 0x40000000 else 0x26000000)
        cv.drawRoundRect(r, r.height() / 2, r.height() / 2, fill)
        var x = r.left + 10 * dp
        val s = 18 * dp
        cv.drawBitmap(iconBmp(Icons3D.QR), null, RectF(x, cy - s / 2, x + s, cy + s / 2), bmpPaint)
        x += s + 6 * dp
        text.textAlign = Paint.Align.LEFT
        text.typeface = tfMed
        text.textSize = 13 * dp
        text.color = cBlue
        cv.drawText("Quét QR", x, ty(cy, text), text)
        // nút × bỏ qua
        val cx = r.right - 14 * dp
        stroke.color = cHint; stroke.strokeWidth = 1.6f * dp
        val d = 3.6f * dp
        cv.drawLine(cx - d, cy - d, cx + d, cy + d, stroke)
        cv.drawLine(cx - d, cy + d, cx + d, cy - d, stroke)
        stroke.color = cText
        text.textAlign = Paint.Align.CENTER
        text.typeface = tf
    }

    /** Chip "Dán nhanh": viên thuốc nền xanh nhạt viền mảnh, biểu tượng bảng ghi tạm 3D, chữ "Dán" xanh đậm + xem trước nội dung, nút × tròn. */
    private fun drawQuick(cv: Canvas) {
        val q = quickItem ?: return
        if (chipRect.isEmpty || isPanel()) return
        val r = chipRect
        val cy = r.centerY()
        val rad = r.height() / 2
        val down = pressed.containsValue(quickKey)
        val blueRgb = cBlue and 0x00FFFFFF
        fill.color = blueRgb or (if (down) 0x40000000 else 0x1F000000)
        cv.drawRoundRect(r, rad, rad, fill)
        stroke.color = blueRgb or 0x55000000; stroke.strokeWidth = 1f * dp
        cv.drawRoundRect(r.left + 0.5f * dp, r.top + 0.5f * dp, r.right - 0.5f * dp, r.bottom - 0.5f * dp, rad, rad, stroke)
        stroke.strokeWidth = 1.6f * dp

        var x = r.left + 9 * dp
        val xr = r.right - 30 * dp      // chừa chỗ cho nút ×
        text.textAlign = Paint.Align.LEFT
        text.typeface = tfMed
        text.textSize = 13 * dp
        text.color = cBlue
        val bm = quickBmp
        val head: String
        if (q.type == "i") {
            if (bm != null) {
                val s = 20 * dp
                val side = minOf(bm.width, bm.height)
                val src = android.graphics.Rect((bm.width - side) / 2, (bm.height - side) / 2, (bm.width + side) / 2, (bm.height + side) / 2)
                val dst = RectF(x, cy - s / 2, x + s, cy + s / 2)
                cv.drawBitmap(bm, src, dst, bmpPaint)
                stroke.color = 0xFFFFFFFF.toInt(); stroke.strokeWidth = 1.2f * dp
                cv.drawRoundRect(dst, 3 * dp, 3 * dp, stroke)
                stroke.strokeWidth = 1.6f * dp
                x += s + 7 * dp
            }
            head = "Dán ảnh"
        } else {
            drawToolIcon(cv, Icons3D.CLIP, x + 9.5f * dp, cy, 0.82f)
            x += 19 * dp + 6 * dp
            head = "Dán"
        }
        cv.drawText(head, x, ty(cy, text), text)
        x += text.measureText(head) + 9 * dp
        if (q.type == "t" && xr - x > 28 * dp) {
            // vạch ngăn mảnh giữa "Dán" và phần xem trước
            fill.color = blueRgb or 0x59000000
            cv.drawRoundRect(x - 5 * dp, cy - 6 * dp, x - 4 * dp, cy + 6 * dp, 0.5f * dp, 0.5f * dp, fill)
            text.typeface = tf
            text.color = (cText and 0x00FFFFFF) or 0xCC000000.toInt()
            var t = q.text.replace(Regex("\\s+"), " ").trim()
            if (text.measureText(t) > xr - x) {
                while (t.length > 1 && text.measureText("$t…") > xr - x) t = t.dropLast(1)
                t += "…"
            }
            cv.drawText(t, x, ty(cy, text), text)
        }
        // nút × bỏ qua: chấm tròn xám nhạt
        val cx = r.right - 15 * dp
        fill.color = (cText and 0x00FFFFFF) or 0x22000000
        cv.drawCircle(cx, cy, 8 * dp, fill)
        stroke.color = cHint; stroke.strokeWidth = 1.5f * dp
        val d = 2.8f * dp
        cv.drawLine(cx - d, cy - d, cx + d, cy + d, stroke)
        cv.drawLine(cx - d, cy + d, cx + d, cy - d, stroke)
        stroke.color = cText; stroke.strokeWidth = 1.6f * dp
        text.textAlign = Paint.Align.CENTER
        text.typeface = tf
    }

    private fun packItemH() = minOf(52 * dp, (height - toolH - 12 * dp) / packNames.size)

    private fun packRect(): RectF {
        val pw = minOf(width - 24 * dp, 300 * dp)
        val top = toolH + 4 * dp
        return RectF(12 * dp, top, 12 * dp + pw, top + packNames.size * packItemH())
    }

    private fun packHit(x: Float, y: Float): Int {
        val r = packRect()
        if (!r.contains(x, y)) return -1
        return ((y - r.top) / packItemH()).toInt().coerceIn(0, packNames.size - 1)
    }

    private fun drawPackMenu(cv: Canvas) {
        fill.color = 0x66000000; cv.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        val r = packRect(); val ih = packItemH()
        fill.color = 0x44000000; cv.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, 14 * dp, 14 * dp, fill)
        fill.color = cKey; cv.drawRoundRect(r, 14 * dp, 14 * dp, fill)
        for (i in packNames.indices) {
            val cy = r.top + i * ih + ih / 2
            if (i == emojiPack) {
                stroke.color = cBlue; stroke.strokeWidth = 2.2f * dp
                cv.drawLine(r.left + 12 * dp, cy, r.left + 17 * dp, cy + 5 * dp, stroke)
                cv.drawLine(r.left + 17 * dp, cy + 5 * dp, r.left + 26 * dp, cy - 5 * dp, stroke)
                stroke.color = cText; stroke.strokeWidth = 1.6f * dp
            }
            text.textAlign = Paint.Align.LEFT; text.typeface = tf
            text.textSize = 16 * dp; text.color = cText
            cv.drawText(packNames[i], r.left + 36 * dp, ty(cy - 8 * dp, text), text)
            text.textSize = 12 * dp; text.color = cHint
            cv.drawText(packDescAt(i), r.left + 36 * dp, ty(cy + 10 * dp, text), text)
            text.textAlign = Paint.Align.RIGHT
            text.typeface = tfForPack(i) ?: tf
            text.textSize = 20 * dp; text.color = cText
            cv.drawText("😀🚗❤️", r.right - 14 * dp, ty(cy, text), text)
            if (i > 0) {
                fill.color = (cText and 0x00FFFFFF) or 0x22000000
                cv.drawRect(r.left + 16 * dp, r.top + i * ih, r.right, r.top + i * ih + 1, fill)
            }
        }
        text.textAlign = Paint.Align.CENTER; text.typeface = tf
    }

    /** Dải gợi ý đang tắt: tiêu đề nhóm emoji nằm ngay dưới thanh công cụ, góc trên bên trái. */
    private fun drawEmoTitle(cv: Canvas) {
        text.textAlign = Paint.Align.LEFT
        text.typeface = tfMed
        text.textSize = 13 * dp; text.color = cHint
        var t = catShort[cat]
        val avail = width - 28 * dp
        if (text.measureText(t) > avail) {
            while (t.length > 1 && text.measureText("$t…") > avail) t = t.dropLast(1)
            t += "…"
        }
        cv.drawText(t, 14 * dp, ty(toolH + emoTitleH() / 2, text), text)
        text.textAlign = Paint.Align.CENTER
        text.typeface = tf
    }

    private fun drawBar(cv: Canvas) {
        val w = width.toFloat()
        val oy = toolH
        if (barH <= 0f) {
            if (page == Page.EMOJI && toolH > 0f) drawEmoTitle(cv)
            return
        }
        if (page == Page.CLIP) return
        if (page == Page.EMOJI) {
            text.textAlign = Paint.Align.LEFT
            text.textSize = 13 * dp; text.color = cHint
            text.typeface = tfMed
            val title = Dict.catNames[cat]
            cv.drawText(title, 14 * dp, ty(oy + barH / 2, text), text)
            text.textAlign = Paint.Align.CENTER
            text.typeface = tf
            return
        }
        if (trOn) { drawTranslateStrip(cv); return }
        if (gmOn) { drawGeminiStrip(cv); return }
        for (i in 0..2) if (pressed.containsValue(sugKeys[i]) && sugs[i].isNotEmpty()) {
            fill.color = cSpecial and 0x00FFFFFF or 0x66000000
            val r = sugKeys[i].r
            cv.drawRoundRect(r.left + 3 * dp, oy + 3 * dp, r.right - 3 * dp, oy + barH - 3 * dp, 6 * dp, 6 * dp, fill)
        }
        fill.color = (cText and 0x00FFFFFF) or 0x2E000000
        for (i in 1..2) if (sugW[i] > 0f && sugKeys[i].r.left > 1f) { val dx = sugKeys[i].r.left; cv.drawRect(dx - 0.5f * dp, oy + 10 * dp, dx + 0.5f * dp, oy + barH - 10 * dp, fill) }
        text.textSize = 17 * dp; text.color = cText
        for (i in 0..2) {
            var t = sugs[i]
            if (t.isEmpty() || sugW[i] <= 0f) continue
            val avail = sugKeys[i].r.width() - 16 * dp
            val minSz = if (sugWide) 9 * dp else 12 * dp
            if (i == 0 && t.length > 1 && t.startsWith("“") && !t.endsWith("”")) t += "”"
            text.textSize = 17 * dp
            val full = text.measureText(t)
            if (full > avail) text.textSize = maxOf(minSz, 17 * dp * avail / full)
            if (text.measureText(t) > avail) {
                while (t.length > 1 && text.measureText("$t…") > avail) t = t.dropLast(1)
                t += "…"
            }
            cv.drawText(t, sugKeys[i].r.centerX(), ty(oy + barH / 2, text), text)
        }
    }

    // ----- bảng ghi tạm -----
    private val clipLong = Runnable {
        val i = clipIndexAt(clipDownX, clipDownY)
        if (i >= 0) {
            clipLongFired = true
            if (haptic) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            listener?.onClipPin(clips[i].id)
        }
    }

    private fun cardW() = (width - 3 * 8 * dp) / 2
    private fun textCardH() = 64 * dp
    private fun imageCardH() = 124 * dp

    /** Xếp thẻ thành 2 cột: thẻ chữ thấp, thẻ ảnh cao hơn để thấy rõ thumbnail. */
    private fun layoutClips() {
        val g = 8 * dp
        val w = cardW()
        if (w <= 0f) { clipRects = emptyList(); clipContentH = 0f; clipFooter = RectF(); return }
        val hh = 36 * dp
        var top = g
        if (clips.isNotEmpty()) { clipFooter = RectF(g, g, width - g, g + hh); top = g + hh + g } else clipFooter = RectF()
        val colY = floatArrayOf(top, top)
        val out = ArrayList<RectF>(clips.size)
        for (it in clips) {
            val h = if (it.type == "i") imageCardH() else textCardH()
            val col = if (colY[0] <= colY[1]) 0 else 1
            val l = g + col * (w + g)
            out.add(RectF(l, colY[col], l + w, colY[col] + h))
            colY[col] += h + g
        }
        clipRects = out
        clipContentH = max(colY[0], colY[1])
    }

    /** Nút "Xoá hết" nằm bên phải hàng đầu danh sách (toạ độ ngang; dọc tính theo hàng). */
    private fun clipClearBtn(): RectF {
        val bw = (if (clipClearArmed) 150 else 84) * dp
        val bh = 28 * dp
        return RectF(clipFooter.right - bw, 0f, clipFooter.right, bh)
    }

    private fun maxClipScroll(): Float = max(0f, clipContentH - (gridBottom() - gridTop()))

    private fun cardRect(i: Int): RectF {
        val b = clipRects.getOrNull(i) ?: return RectF()
        val t = gridTop() + b.top - clipScroll
        return RectF(b.left, t, b.right, t + b.height())
    }

    private fun clipIndexAt(x: Float, y: Float): Int {
        if (y < gridTop() || y >= gridBottom()) return -1
        for (i in clips.indices) if (cardRect(i).contains(x, y)) return i
        return -1
    }

    private fun thumb(it: ClipStore.Item): Bitmap? {
        thumbs[it.id]?.let { return it }
        if (thumbFailed.contains(it.id)) return null
        var bm: Bitmap? = null
        try {
            val n = if (it.thumb.isNotEmpty()) it.thumb else it.file
            val path = File(ClipStore.dir(context), n).path
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, o)
            var sm = 1
            while (o.outWidth / sm > 480 || o.outHeight / sm > 480) sm *= 2
            bm = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sm })
        } catch (e: Throwable) { }
        if (bm != null) thumbs[it.id] = bm else thumbFailed.add(it.id)
        return bm
    }

    private fun wrap(t: String, maxW: Float, maxLines: Int): List<String> {
        val src = t.replace('\n', ' ').replace(Regex("\\s+"), " ").trim()
        val out = ArrayList<String>()
        var line = StringBuilder()
        var i = 0
        while (i < src.length && out.size < maxLines) {
            line.append(src[i])
            if (text.measureText(line.toString()) > maxW) {
                line.setLength(line.length - 1)
                out.add(line.toString()); line = StringBuilder(); continue
            }
            i++
        }
        if (line.isNotEmpty() && out.size < maxLines) out.add(line.toString())
        if (i < src.length && out.isNotEmpty()) out[out.size - 1] = out.last().dropLast(1) + "…"
        return out
    }

    private fun drawClipGrid(cv: Canvas) {
        cv.save()
        cv.clipRect(0f, gridTop(), width.toFloat(), gridBottom())
        if (clips.isEmpty()) {
            text.textSize = 15 * dp; text.color = cHint
            cv.drawText("Chưa có nội dung nào", width / 2f, ty((gridTop() + gridBottom()) / 2 - 12 * dp, text), text)
            text.textSize = 13 * dp
            cv.drawText("Sao chép văn bản hoặc hình ảnh, nội dung sẽ hiện ở đây.", width / 2f, ty((gridTop() + gridBottom()) / 2 + 12 * dp, text), text)
            cv.restore(); return
        }
        for ((i, it) in clips.withIndex()) {
            val r = cardRect(i)
            if (r.bottom < gridTop() || r.top > gridBottom()) continue
            fill.color = cShadow; cv.drawRoundRect(r.left, r.top + 1 * dp, r.right, r.bottom + 1 * dp, 10 * dp, 10 * dp, fill)
            fill.color = cKey; cv.drawRoundRect(r, 10 * dp, 10 * dp, fill)
            if (it.type == "i") {
                val bm = thumb(it)
                if (bm != null) {
                    cv.save()
                    val rp = Path().apply { addRoundRect(r, 10 * dp, 10 * dp, Path.Direction.CW) }
                    cv.clipPath(rp)
                    val ar = r.width() / r.height(); val br = bm.width.toFloat() / bm.height
                    val sw = if (br > ar) (bm.height * ar).toInt() else bm.width
                    val sh = if (br > ar) bm.height else (bm.width / ar).toInt()
                    val sx = (bm.width - sw) / 2; val sy = ((bm.height - sh) * 0.15f).toInt() // thiên về phần đầu ảnh chụp
                    cv.drawBitmap(bm, android.graphics.Rect(sx, sy, sx + sw, sy + sh), r, null)
                    cv.restore()
                } else {
                    text.textSize = 13 * dp; text.color = cHint
                    cv.drawText("Ảnh", r.centerX(), ty(r.centerY(), text), text)
                }
            } else {
                text.textAlign = Paint.Align.LEFT; text.textSize = 13 * dp; text.color = cText
                val lines = wrap(it.text, r.width() - 36 * dp, 3)
                for ((li, ln) in lines.withIndex()) cv.drawText(ln, r.left + 12 * dp, ty(r.top + 16 * dp + li * 17 * dp, text), text)
                text.textAlign = Paint.Align.CENTER
            }
            if (it.pinned) {
                text.textSize = 12 * dp; text.textAlign = Paint.Align.LEFT
                cv.drawText("📌", r.left + 5 * dp, ty(r.bottom - 10 * dp, text), text)
                text.textAlign = Paint.Align.CENTER
            }
            // nút xoá
            val cx = r.right - 13 * dp; val cy = r.top + 13 * dp
            fill.color = 0x66000000; cv.drawCircle(cx, cy, 8 * dp, fill)
            stroke.color = 0xFFFFFFFF.toInt()
            cv.drawLine(cx - 3 * dp, cy - 3 * dp, cx + 3 * dp, cy + 3 * dp, stroke)
            cv.drawLine(cx + 3 * dp, cy - 3 * dp, cx - 3 * dp, cy + 3 * dp, stroke)
            stroke.color = cText
        }
        if (!clipFooter.isEmpty) {
            val ty0 = gridTop() + clipFooter.top - clipScroll
            val row = RectF(clipFooter.left, ty0, clipFooter.right, ty0 + clipFooter.height())
            if (row.bottom >= gridTop() && row.top <= gridBottom()) {
                text.typeface = tfMed; text.textSize = 12 * dp
                text.textAlign = Paint.Align.LEFT; text.color = cHint
                cv.drawText("Giữ lâu một mục để ghim", row.left + 4 * dp, ty(row.centerY(), text), text)
                val b = clipClearBtn()
                val br = RectF(b.left, ty0 + (row.height() - b.height()) / 2, b.right, ty0 + (row.height() + b.height()) / 2)
                fill.color = if (clipClearArmed) 0x26E5484D else (cText and 0x00FFFFFF) or 0x14000000
                cv.drawRoundRect(br, br.height() / 2, br.height() / 2, fill)
                text.textAlign = Paint.Align.CENTER; text.textSize = 13 * dp
                text.color = if (clipClearArmed) 0xFFE5484D.toInt() else cBlue
                cv.drawText(if (clipClearArmed) "Chạm lần nữa để xoá" else "Xoá hết", br.centerX(), ty(br.centerY(), text), text)
                text.typeface = tf
            }
        }
        cv.restore()
    }

    private fun tapClip(x: Float, y: Float) {
        if (!clipFooter.isEmpty && y >= gridTop() && y < gridBottom()) {
            val t = gridTop() + clipFooter.top - clipScroll
            val b = clipClearBtn()
            if (x >= b.left - 6 * dp && x <= b.right + 6 * dp && y >= t && y <= t + clipFooter.height()) {
                feedback(0)
                handler.removeCallbacks(clipClearReset)
                if (clipClearArmed) { clipClearArmed = false; listener?.onClipClear() }
                else { clipClearArmed = true; handler.postDelayed(clipClearReset, 3000); invalidate() }
                return
            }
        }
        val i = clipIndexAt(x, y)
        if (i < 0) return
        val r = cardRect(i)
        feedback(0)
        if (x > r.right - 30 * dp && y < r.top + 30 * dp) listener?.onClipDelete(clips[i].id)
        else listener?.onClipPaste(clips[i].id)
    }

    // ----- emoji -----
    /** Dải tiêu đề emoji (dưới thanh công cụ, góc trái) khi dải gợi ý đang tắt. */
    private fun emoTitleH() = if (page == Page.EMOJI && barH <= 0f && toolH > 0f) 22 * dp else 0f
    private fun gridTop() = toolH + barH + emoTitleH()
    private fun gridBottom() = rowsTop + 3 * (rh() + gapV) - 6 * dp
    private fun cell() = (gridBottom() - gridTop()) / 4
    private val emoCache = HashMap<Int, List<String>>()

    // ----- emoji thường dùng: đếm số lần dùng, nhiều nhất lên trước; bằng nhau thì dùng gần nhất lên trước -----

    private fun loadRecents(p: SharedPreferences) {
        recents.clear()
        val raw = p.getString("emoFreq", "") ?: ""
        for (ln in raw.split('\n')) {
            val t = ln.split('\t')
            if (t.size == 2 && t[0].isNotEmpty()) {
                val n = t[1].toIntOrNull() ?: continue
                recents.add(t[0] to n)
            }
        }
        recents.sortByDescending { it.second }
        while (recents.size > RECENT_MAX) recents.removeAt(recents.size - 1)
        emoCache.clear(); recentCache = null
    }

    private fun noteEmoji(e: String) {
        if (e.isBlank()) return
        var n = 1
        val at = recents.indexOfFirst { it.first == e }
        if (at >= 0) { n = recents[at].second + 1; recents.removeAt(at) }
        var pos = recents.indexOfFirst { it.second <= n }
        if (pos < 0) pos = recents.size
        recents.add(pos, e to n)
        while (recents.size > RECENT_MAX) recents.removeAt(recents.size - 1)
        recentCache = null
        prefsRef?.edit()?.putString("emoFreq", recents.joinToString("\n") { it.first + "\t" + it.second })?.apply()
    }

    /** Emoji 17.0 chỉ hiện khi máy/gói đang chọn vẽ được, để không thấy ô vuông trống. */
    private fun emojis(): List<String> =
        if (cat == RECENT) recentCache ?: recents.map { it.first }.filter { faceCode(it) >= 0 }.also { recentCache = it }
        else emoCache.getOrPut(emojiPack * 10 + cat) {
            Dict.emojiAll(context)[cat].filter { faceCode(it) >= 0 }
        }
    private fun maxEmoScroll(): Float {
        val cols = (emojis().size + 3) / 4
        return max(0f, cols * cell() + 8 * dp - width)
    }

    private fun drawEmojiGrid(cv: Canvas) {
        val c = cell()
        val list = emojis()
        val cols = (list.size + 3) / 4
        cv.save()
        cv.clipRect(0f, gridTop(), width.toFloat(), gridBottom())
        if (list.isEmpty() && cat == RECENT) {
            text.textSize = 14 * dp; text.color = cHint
            text.typeface = tfMed
            cv.drawText("Chưa có emoji nào. Emoji bạn gửi sẽ hiện ở đây.", width / 2f, ty((gridTop() + gridBottom()) / 2, text), text)
            text.typeface = tf
        }
        text.textSize = c * 0.66f; text.color = cText
        var face: Typeface = emojiTf ?: tf
        text.typeface = face
        val first = ((emoScroll - 4 * dp) / c).toInt().coerceAtLeast(0)
        val last = (((emoScroll + width - 4 * dp) / c).toInt() + 1).coerceAtMost(cols - 1)
        // làm tròn vị trí cột theo điểm ảnh: biểu tượng màu không bị nhoè / rung khi đang trôi
        val x0 = 4 * dp - emoScroll + c / 2
        val top = gridTop()
        for (col in first..last) {
            val cx = Math.round(x0 + col * c).toFloat()
            for (r in 0..3) {
                val idx = col * 4 + r
                if (idx >= list.size) break
                val e = list[idx]
                val f = faceFor(e)
                if (f !== face) { face = f; text.typeface = f }
                cv.drawText(e, cx, ty(top + r * c + c / 2, text), text)
            }
        }
        text.typeface = tf
        cv.restore()
    }

    /** Nhả tay khi đang vuốt: lưới tiếp tục trôi theo đà rồi chậm dần (giống cuộn danh sách của hệ thống). */
    private fun flingEmoji() {
        val vt = emoVel ?: return
        vt.computeCurrentVelocity(1000, flingMax)
        val v = -vt.xVelocity
        val mx = maxEmoScroll()
        if (mx > 0f && abs(v) >= flingMin) {
            emoScroller.fling(emoScroll.toInt(), 0, v.toInt(), 0, 0, mx.toInt(), 0, 0)
            postInvalidateOnAnimation()
        }
    }

    private fun stopEmoFling() { if (!emoScroller.isFinished) emoScroller.abortAnimation() }

    private fun endEmoTouch() { emoVel?.recycle(); emoVel = null; gridTouch = false }

    override fun onDetachedFromWindow() {
        stopEmoFling(); endEmoTouch()
        abortTouches()   // bàn phím bị ẩn giữa chừng khi đang giữ phím xoá: không để lặp xoá mãi
        vcClear()
        super.onDetachedFromWindow()
    }

    private fun tapEmoji(x: Float, y: Float) {
        val c = cell()
        val col = ((x + emoScroll - 4 * dp) / c).toInt()
        val r = ((y - gridTop()) / c).toInt()
        val idx = col * 4 + r
        if (col >= 0 && r in 0..3 && idx < emojis().size) {
            feedback(0)
            val em = emojis()[idx]
            noteEmoji(em)
            listener?.onEmoji(em)
        }
    }

    // ----- phím -----
    // bóng nổi khối của phím Shift / Xoá / Enter: dựng một lần cho mỗi vị trí rồi dùng lại (trước đây tạo mới ba lần mỗi khung hình)
    private val glossCache = HashMap<Long, LinearGradient>()
    private fun glossFor(top: Float, bottom: Float): LinearGradient {
        val id = (top.toBits().toLong() shl 32) or (bottom.toBits().toLong() and 0xFFFFFFFFL)
        glossCache[id]?.let { return it }
        if (glossCache.size > 24) glossCache.clear()
        val g = LinearGradient(0f, top, 0f, bottom,
            intArrayOf(0x40FFFFFF, 0x00FFFFFF, 0x12000000), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        glossCache[id] = g
        return g
    }

    private fun drawKey(cv: Canvas, k: Key) {
        val isP = pressed.containsValue(k)
        val r = k.r
        val cx = r.centerX(); val cy = r.centerY()

        if (isPanel()) {
            // hàng dưới của bảng emoji / ghi tạm: không nền phím
            val sel = k.code <= CAT0 && (CAT0 - k.code) == cat
            if (isP || sel) {
                fill.color = if (sel) (cText and 0x00FFFFFF or 0x22000000) else (cText and 0x00FFFFFF or 0x18000000)
                cv.drawRoundRect(r.left, r.top, r.right, r.bottom, 7 * dp, 7 * dp, fill)
            }
            stroke.color = cText; text.color = cText
            when {
                k.code == DEL -> { drawDelete(cv, cx, cy, isP); drawDelTag(cv, r) }
                k.code == ABC -> drawToolIcon(cv, Icons3D.ABC, cx, cy)
                else -> {
                    text.textSize = 21 * dp
                    text.typeface = faceFor(k.label)
                    cv.drawText(k.label, cx, ty(cy, text), text)
                    text.typeface = tf
                }
            }
            return
        }

        val special = k.code < 0 && k.code != MICKEY
        val blue = k.code == ENTER && returnBlue
        val col = when {
            blue -> cBlue
            k.code == SHIFT -> accentKey(shiftTint(), isP)
            k.code == DEL -> accentKey(delTint(), isP)
            k.code == ENTER -> accentKey(enterTint(), isP)
            special -> if (isP) pressCol(cSpecial, cKey) else cSpecial
            else -> if (isP) pressCol(cKey, cSpecial) else cKey
        }
        val rad = keyRad * dp
        if (keyShadow) {
            fill.color = cShadow
            cv.drawRoundRect(r.left, r.top + (if (uiStyle == 1) 0.8f else 1f) * dp, r.right, r.bottom + (if (uiStyle == 1) 0.8f else 1f) * dp, rad, rad, fill)
        }
        // phím lặp (ghost) sát giữa: nền và chữ nhạt hơn một chút để phân biệt với phím gốc
        fill.color = if (k.ghost && !isP) mix(col, cBg, 0.28f) else col
        cv.drawRoundRect(r, rad, rad, fill)
        if (k.code == SHIFT || k.code == DEL || k.code == ENTER) {   // bóng sáng nửa trên, tối nhẹ ở đáy: phím nổi khối
            keyGloss.shader = glossFor(r.top, r.bottom)
            cv.drawRoundRect(r, rad, rad, keyGloss)
        }

        stroke.color = cText; text.color = cText
        if (k.ghost) text.color = (cText and 0x00FFFFFF) or 0xA6000000.toInt()
        when (k.code) {
            SHIFT -> drawShift(cv, cx, cy)
            DEL -> { drawDelete(cv, cx, cy, isP); drawDelTag(cv, r) }
            EMOJI -> drawToolIcon(cv, Icons3D.FACE, cx, cy)
            MICKEY -> drawMicKey(cv, k)
            GLOBE -> drawGlobe(cv, cx, cy, 9.5f * dp)
            SPACE -> {
                if (!trackpad) {
                    text.textSize = 15 * dp
                    val flash = SystemClock.uptimeMillis() - langShownAt < 1200
                    val t = when {
                        flash -> if (lang == "en") "English (US)" else "Tiếng Việt"
                        lang == "en" -> "space"
                        else -> "dấu cách"
                    }
                    cv.drawText(t, cx, ty(cy, text), text)
                    // ngôn ngữ đang chọn: VN / EN nhỏ, đậm, ở góc trên bên phải phím
                    text.textAlign = Paint.Align.RIGHT
                    text.isFakeBoldText = true
                    text.textSize = 10.5f * dp
                    text.color = (cText and 0x00FFFFFF) or 0xBF000000.toInt()
                    cv.drawText(if (lang == "en") "EN" else "VN", r.right - 7 * dp, r.top + 13 * dp, text)
                    text.isFakeBoldText = false
                    text.textAlign = Paint.Align.CENTER
                }
            }
            ENTER -> if (!blue) drawToolIcon(cv, Icons3D.ENTER, cx, cy) else {
                // nút hành động xanh (Gửi, Tìm...): giữ chữ trắng trên nền xanh để đọc được
                text.textSize = 16 * dp; text.color = 0xFFFFFFFF.toInt()
                val mw = r.width() - 10 * dp
                val tw = text.measureText(returnLabel)
                if (tw > mw) text.textSize = text.textSize * mw / tw
                cv.drawText(returnLabel, cx, ty(cy, text), text)
            }
            NUM -> drawToolIcon(cv, Icons3D.NUM123, cx, cy)
            ABC -> drawToolIcon(cv, Icons3D.ABC, cx, cy)
            SYM -> { text.textSize = 16 * dp; cv.drawText(k.label, cx, ty(cy, text), text) }
            else -> if (!trackpad) {
                text.textSize = 24 * dp * (0.7f + 0.3f * keyScale / 100f)
                cv.drawText(label(k), cx, ty(cy, text), text)
                altOf(k)?.let { a -> // ký tự phụ mờ ở góc trên phải
                    text.textSize = 10 * dp; text.color = cHint
                    cv.drawText(a, r.right - 6 * dp, r.top + 11 * dp, text)
                }
            }
        }
    }

    /** Phím micro hàng dưới: cùng biểu tượng với thanh công cụ, dấu , mờ ở góc; ô tìm kiếm thì là phím , thường. */
    private fun drawMicKey(cv: Canvas, k: Key) {
        val r = k.r
        if (emoSearch || gmOn) {
            text.textSize = 24 * dp * (0.7f + 0.3f * keyScale / 100f)
            cv.drawText(",", r.centerX(), ty(r.centerY(), text), text)
            return
        }
        drawToolIcon(cv, Icons3D.MIC, r.centerX(), r.centerY() + 2 * dp)
        text.textSize = 12 * dp; text.color = cHint
        cv.drawText(",", r.right - 6 * dp, r.top + 11 * dp, text)
    }

    // ---------- vuốt lên chọn từ (kiểu BlackBerry 10) ----------
    fun setFlick(words: Map<Char, String>) {
        val now = SystemClock.uptimeMillis()
        // chỉ chữ mới (hoặc đổi chữ trên phím) mới chạy hiệu ứng rõ dần
        for ((c, w) in words) if (flickWords[c] != w) flickSince[c] = now
        flickWords = words
        invalidate()
    }

    private fun flickWord(k: Key): String? =
        if (flickOn && page == Page.LETTERS && !emoSearch && !gmOn && !trackpad && k.code > SPACE)
            flickWords[k.code.toChar()] else null

    private fun flickShown(w: String) =
        if (shift > 0 && w.all { it.isLetter() || it == ' ' }) w.replaceFirstChar { it.uppercaseChar() } else w

    private val flickSince = HashMap<Char, Long>()
    private class FlickLabel(val text: String, val size: Float, val half: Float, val cx: Float, val cy: Float)
    private class Flyer(val label: FlickLabel, val at: Long)
    private val flyers = ArrayList<Flyer>()
    private val flickFadeMs = 260f
    private val flickFlyMs = 480f

    /**
     * Vị trí nhãn của cả một hàng phím. Chữ giữ NGUYÊN cỡ, không thu nhỏ, không cắt "…": nhãn dài được rộng hơn phím,
     * lấn sang chỗ phím bên cạnh. Nhãn nào không còn chỗ trên dòng sát hàng phím thì được xếp lên dòng thứ hai ngay phía trên
     * (nhãn dài xếp trước nên được chỗ đẹp nhất). Hết chỗ cả hai dòng thì nhãn đó không hiện (và cũng không chọn được).
     */
    private fun layoutFlickRow(items: List<Pair<Key, String>>): Map<Key, FlickLabel> {
        val out = HashMap<Key, FlickLabel>()
        if (items.isEmpty()) return out
        val pad = 3 * dp
        val extra = 2 * pad + 4 * dp
        val gapMin = 2 * dp
        val tierH = 17 * dp
        val screenW = if (width > 0) width.toFloat() else (items.maxOf { it.first.r.right } + 4 * dp)
        val size = 11.5f * dp
        text.typeface = tfMed
        text.textSize = size
        val top = items.first().first.r.top
        val tiers = if (top - 4.5f * dp - tierH >= 8 * dp) 2 else 1
        val placed = Array(tiers) { ArrayList<FloatArray>() }   // mỗi dòng: các đoạn [trái, phải] đã có nhãn
        // nhãn dài xếp trước
        for ((k, word) in items.sortedByDescending { it.second.length }) {
            val w = text.measureText(word) + extra
            if (w > screenW) continue
            val pref = k.r.left + w / 2   // căn trái: chữ đầu của nhãn nằm ngay trên phím vuốt lên (nhãn dài lấn sang phải)
            val maxShift = max(k.r.width() * 1.5f, w / 2)
            var bestT = -1; var bestC = 0f; var bestD = Float.MAX_VALUE
            for (t in 0 until tiers) {
                val iv = placed[t].sortedBy { it[0] }
                // các khoảng trống giữa các nhãn đã đặt
                var gl = 0f
                var tBest = Float.MAX_VALUE; var cBest = 0f
                fun tryGap(l: Float, r: Float) {
                    if (r - l < w) return
                    val c = pref.coerceIn(l + w / 2, r - w / 2)
                    val d = abs(c - pref)
                    if (d < tBest) { tBest = d; cBest = c }
                }
                for (seg in iv) { tryGap(gl, seg[0] - gapMin); gl = seg[1] + gapMin }
                tryGap(gl, screenW)
                if (tBest <= maxShift) { bestT = t; bestC = cBest; bestD = tBest; break }
            }
            if (bestT < 0) continue
            placed[bestT].add(floatArrayOf(bestC - w / 2, bestC + w / 2))
            out[k] = FlickLabel(word, size, w / 2, bestC, max(8 * dp, k.r.top - 4.5f * dp - bestT * tierH))
        }
        text.typeface = tf
        return out
    }

    // bố cục nhãn của cả bàn phím: chỉ tính lại khi chữ gợi ý / phím Shift / kích thước đổi (không tính lại mỗi khung hình)
    private var flickSig = 0
    private var flickSigSet = false
    private var flickCache: Map<Key, FlickLabel> = emptyMap()

    private fun flickLayoutAll(): Map<Key, FlickLabel> {
        val sig = java.util.Objects.hash(flickWords, shift, width, System.identityHashCode(rows), page, flickOn, emoSearch, gmOn, trackpad)
        if (flickSigSet && sig == flickSig) return flickCache
        val all = HashMap<Key, FlickLabel>()
        for (row in rows) {
            val items = ArrayList<Pair<Key, String>>()
            for (k in row) {
                if (k.ghost) continue
                val w = flickWord(k) ?: continue
                items.add(k to flickShown(w))
            }
            if (items.isNotEmpty()) all.putAll(layoutFlickRow(items))
        }
        flickCache = all; flickSig = sig; flickSigSet = true
        return all
    }

    private fun flickLabel(k: Key): FlickLabel? = flickLayoutAll()[k]

    /** Vẽ một nhãn nền xanh nhạt nhẹ với độ rõ [alpha] 0..1. */
    private fun drawFlickLabel(cv: Canvas, l: FlickLabel, cy: Float, scale: Float, alpha: Float) {
        val a = (255 * alpha).toInt().coerceIn(0, 255)
        if (a == 0) return
        fill.color = (cFlick and 0x00FFFFFF) or (a shl 24)
        val hh = 7.5f * dp * scale
        cv.drawRoundRect(l.cx - l.half * scale, cy - hh, l.cx + l.half * scale, cy + hh, hh, hh, fill)
        text.typeface = tfMed
        text.textSize = l.size * scale
        text.color = (cText and 0x00FFFFFF) or (a shl 24)
        cv.drawText(l.text, l.cx, ty(cy, text), text)
        text.typeface = tf
    }

    private fun drawFlick(cv: Canvas) {
        if (flickWords.isEmpty()) return
        if (vcOverlay != null) return   // đang thoát màn ghi âm: chữ tiên đoán hiện lại sau khi hiệu ứng xong
        if (slideHidesFlick && slideActive()) return   // đang trượt: chưa hiện, chờ trượt xong mới mờ dần lên
        val now = SystemClock.uptimeMillis()
        var fading = false
        val laid = flickLayoutAll()
        for (row in rows) for (k in row) {
            val l = laid[k] ?: continue
            val since = flickSince[k.code.toChar()]
            val alpha = (if (since == null) 1f else ((now - since) / flickFadeMs).coerceIn(0f, 1f)) * flickOut
            if (alpha < 1f) fading = true
            drawFlickLabel(cv, l, l.cy, 1f, alpha)
        }
        if (fading) postInvalidateOnAnimation()
    }

    /** Từ vừa vuốt chọn: bay lên, phóng nhẹ rồi mờ dần. */
    private fun drawFlyers(cv: Canvas) {
        if (flyers.isEmpty()) return
        val now = SystemClock.uptimeMillis()
        flyers.removeAll { now - it.at >= flickFlyMs }
        for (f in flyers) {
            val t = ((now - f.at) / flickFlyMs).coerceIn(0f, 1f)
            val rise = 1f - (1f - t) * (1f - t)   // bay nhanh rồi chậm dần
            val cy = max(10 * dp, f.label.cy - 64 * dp * rise)
            drawFlickLabel(cv, f.label, cy, 1f + 0.5f * rise, 1f - t * t)
        }
        if (flyers.isNotEmpty()) postInvalidateOnAnimation()
    }

    /** Ngón tay [id] đi từ phím có từ tiên đoán lên đủ xa, gần như thẳng đứng: chọn từ đó. */
    private fun tryFlick(id: Int, x: Float, y: Float): Boolean {
        val from = flickFrom[id] ?: return false
        val old = pressed[id] ?: return false
        if (old === swipeSink || altActive) return false
        val word = flickWord(from) ?: return false
        val fl = flickLabel(from) ?: return false   // nhãn đang bị ẩn vì hết chỗ: không chọn từ vô hình
        val pid = id and 15
        val up = sy[pid] - y
        if (up < 24 * dp || up < abs(x - sx[pid]) * 1.2f) return false
        cancelHold(old); if (altKey === old) altKey = null
        popStart.remove(old); popGone.removeAll { it.key === old }
        pressed[id] = swipeSink; swipeWords = 0
        flickFrom.remove(id)
        if (haptic) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        val chosen = fl.text
        flyers.add(Flyer(fl, SystemClock.uptimeMillis()))
        listener?.onFlick(chosen)
        return true
    }

    private fun label(k: Key) =
        if (page == Page.LETTERS && shift > 0) k.label.uppercase() else k.label

    // Shift / Xoá: biểu tượng 3D (Icons3D) như thanh công cụ; nền phím có màu riêng để nổi bật
    private fun drawShift(cv: Canvas, cx: Float, cy: Float) =
        drawToolIcon(cv, when (shift) { 0 -> Icons3D.SHIFT_OFF; 1 -> Icons3D.SHIFT_ON; else -> Icons3D.SHIFT_LOCK }, cx, cy)

    private fun drawDelete(cv: Canvas, cx: Float, cy: Float, filled: Boolean) =
        drawToolIcon(cv, Icons3D.DELETE, cx, cy)

    private val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    /** Chữ nhỏ ở góc trên bên phải phím xoá: giao diện đang dùng (Sáng / Tối / Auto). */
    private fun drawDelTag(cv: Canvas, r: RectF) {
        tagPaint.typeface = tfMed
        tagPaint.textSize = 8f * dp
        tagPaint.textAlign = Paint.Align.RIGHT
        tagPaint.color = (cText and 0x00FFFFFF) or 0xB3000000.toInt()
        cv.drawText(when (kbTheme) { 0 -> "Sáng"; 1 -> "Tối"; else -> "Auto" }, r.right - 4 * dp, r.top + 10 * dp, tagPaint)
    }

    /** Đổi giao diện bàn phím vòng tròn: Sáng, Tối, Auto; lưu lại để lần mở sau vẫn giữ. */
    private fun cycleTheme() {
        kbTheme = (kbTheme + 1) % 3
        prefsRef?.edit()?.putInt("kbTheme", kbTheme)?.apply()
        if (haptic) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        palette(); metrics(); layoutKeys(); requestLayout(); invalidate()
    }

    private val keyGloss = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun darkTheme() = cText == 0xFFFFFFFF.toInt()
    // Nền hoà với bảng màu chung: Shift/Xoá dùng màu phím chức năng của giao diện (Shift đang bật thì sáng như phím thường),
    // icon 3D mới là điểm nhấn. Xuống dòng là màu phím chức năng pha một chút xanh dương.
    private fun shiftTint(): Int = if (shift > 0) cKey else cSpecial
    private fun delTint(): Int = cSpecial
    private fun enterTint(): Int = cSpecial
    private fun accentKey(c: Int, pressed: Boolean): Int =
        if (pressed) mix(c, if (darkTheme()) 0xFFFFFFFF.toInt() else 0xFF000000.toInt(), 0.14f) else c

    private fun drawGlobe(cv: Canvas, cx: Float, cy: Float, r: Float) {
        stroke.color = cText
        cv.drawCircle(cx, cy, r, stroke)
        cv.drawOval(cx - r * 0.42f, cy - r, cx + r * 0.42f, cy + r, stroke)
        cv.drawLine(cx - r, cy, cx + r, cy, stroke)
    }

    private fun onOff(b: Boolean) = if (b) "Bật" else "Tắt"

    private fun menuItems(): List<Triple<Int, String, String>> {
        val l = ArrayList<Triple<Int, String, String>>()
        l.add(Triple(0, "Cài đặt VietKey…", ""))
        l.add(Triple(1, "Ngôn ngữ", if (lang == "vi") "Tiếng Việt" else "English (US)"))
        if (lang == "vi") l.add(Triple(2, "Kiểu gõ", if (telex) "Telex" else "VNI"))
        l.add(Triple(3, "Gợi ý từ", onOff(predOn)))
        l.add(Triple(6, "Tự viết hoa đầu câu", onOff(autoCapOn)))
        l.add(Triple(4, "Rung khi gõ", onOff(haptic)))
        l.add(Triple(8, "Nâng bàn phím (${lift}%)", ""))
        l.add(Triple(9, "Chế độ một tay", listOf("Tắt", "Trái", "Phải")[oneHand]))
        l.add(Triple(5, "Đổi bàn phím…", ""))
        return l
    }

    private fun menuItemH() = minOf(46 * dp, (height - toolH - 12 * dp) / menuItems().size)

    private fun menuRect(): RectF {
        val pw = minOf(width - 24 * dp, 300 * dp)
        val left = if (menuRight) width - 12 * dp - pw else 12 * dp
        val top = toolH + 4 * dp
        return RectF(left, top, left + pw, top + menuItems().size * menuItemH())
    }

    private fun drawMenu(cv: Canvas) {
        fill.color = 0x66000000; cv.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        val r = menuRect(); val ih = menuItemH()
        fill.color = 0x44000000; cv.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, 14 * dp, 14 * dp, fill)
        fill.color = cKey; cv.drawRoundRect(r, 14 * dp, 14 * dp, fill)
        for ((i, it) in menuItems().withIndex()) {
            val cy = r.top + i * ih + ih / 2
            text.textAlign = Paint.Align.LEFT; text.textSize = 16 * dp; text.color = cText
            cv.drawText(it.second, r.left + 16 * dp, ty(cy, text), text)
            if (it.first == 8) {
                val bw = 34 * dp; val bh = minOf(ih - 6 * dp, 28 * dp)
                val upL = r.right - 12 * dp - bw
                val dnL = upL - 6 * dp - bw
                for (b in 0..1) {
                    val l = if (b == 0) dnL else upL
                    fill.color = cSpecial
                    cv.drawRoundRect(l, cy - bh / 2, l + bw, cy + bh / 2, 7 * dp, 7 * dp, fill)
                    fill.color = cText
                    val mx = l + bw / 2; val a = 5 * dp
                    val pth = Path()
                    if (b == 1) { pth.moveTo(mx, cy - a * 0.8f); pth.lineTo(mx - a, cy + a * 0.7f); pth.lineTo(mx + a, cy + a * 0.7f) }
                    else { pth.moveTo(mx, cy + a * 0.8f); pth.lineTo(mx - a, cy - a * 0.7f); pth.lineTo(mx + a, cy - a * 0.7f) }
                    pth.close(); cv.drawPath(pth, fill)
                }
            }
            if (it.third.isNotEmpty()) {
                text.textAlign = Paint.Align.RIGHT; text.color = if (it.third == "Bật") 0xFF34C759.toInt() else cHint
                cv.drawText(it.third, r.right - 16 * dp, ty(cy, text), text)
            }
            if (i > 0) {
                fill.color = (cText and 0x00FFFFFF) or 0x22000000
                cv.drawRect(r.left + 16 * dp, r.top + i * ih, r.right, r.top + i * ih + 1, fill)
            }
        }
        text.textAlign = Paint.Align.CENTER
    }

    /** Trả về id mục menu được chạm, hoặc -1. */
    private fun menuHit(x: Float, y: Float): Int {
        val r = menuRect()
        if (!r.contains(x, y)) return -1
        val items = menuItems()
        return items[((y - r.top) / menuItemH()).toInt().coerceIn(0, items.size - 1)].first
    }

    private fun closeMenu() { menuOpen = false; menuFromHold = false; invalidate() }

    /**
     * Hình bong bóng kiểu iOS: thân bo tròn phía trên, cổ thu hẹp bằng đúng chiều rộng phím,
     * hai mép nối mềm (cung lõm) vào phím; góc dưới phím bo 5dp. L/R/T/B là khung thân bong bóng.
     */
    private fun popPath(kr: RectF, L: Float, R: Float, T: Float, B: Float): Path {
        val nl = kr.left; val nr = kr.right; val kb = kr.bottom
        val rk = keyRad * dp
        val rt = minOf(11 * dp, (R - L) / 2f, (B - T) / 2f)
        val lE = nl - L; val rE = R - nr
        val rfL = minOf(8 * dp, lE * 0.55f); val rbL = (lE - rfL).coerceIn(0f, 10 * dp)
        val rfR = minOf(8 * dp, rE * 0.55f); val rbR = (rE - rfR).coerceIn(0f, 10 * dp)
        val p = Path()
        p.moveTo(L + rt, T)
        p.lineTo(R - rt, T)
        p.arcTo(RectF(R - 2 * rt, T, R, T + 2 * rt), -90f, 90f)
        if (rE >= 1f) {
            p.lineTo(R, B - rbR)
            p.arcTo(RectF(R - 2 * rbR, B - 2 * rbR, R, B), 0f, 90f)
            p.lineTo(nr + rfR, B)
            p.arcTo(RectF(nr, B, nr + 2 * rfR, B + 2 * rfR), 270f, -90f)
        }
        p.lineTo(nr, kb - rk)
        p.arcTo(RectF(nr - 2 * rk, kb - 2 * rk, nr, kb), 0f, 90f)
        p.lineTo(nl + rk, kb)
        p.arcTo(RectF(nl, kb - 2 * rk, nl + 2 * rk, kb), 90f, 90f)
        if (lE >= 1f) {
            p.lineTo(nl, B + rfL)
            p.arcTo(RectF(nl - 2 * rfL, B, nl, B + 2 * rfL), 0f, -90f)
            p.lineTo(L + rbL, B)
            p.arcTo(RectF(L, B - 2 * rbL, L + 2 * rbL, B), 90f, 90f)
        }
        p.lineTo(L, T + rt)
        p.arcTo(RectF(L, T, L + 2 * rt, T + 2 * rt), 180f, 90f)
        p.close()
        return p
    }

    /** Bóng đổ mềm quanh bong bóng (3 lớp mờ dần). */
    private fun popShadow(cv: Canvas, path: Path) {
        cv.save()
        cv.translate(0f, 1.5f * dp)
        shadowP.strokeWidth = 6f * dp; shadowP.color = 0x10000000; cv.drawPath(path, shadowP)
        shadowP.strokeWidth = 3.5f * dp; shadowP.color = 0x16000000; cv.drawPath(path, shadowP)
        shadowP.strokeWidth = 1f * dp; shadowP.color = 0x26000000; cv.drawPath(path, shadowP)
        cv.restore()
    }

    // ---------- hiệu ứng phím nổi ----------
    private var popSpeed = 70 // 0 = không hiệu ứng, 1..100: càng lớn càng nhanh
    private val popStart = HashMap<Key, Long>()
    private class Gone(val key: Key, val label: String, val at: Long)
    private val popGone = ArrayList<Gone>()
    private fun popMs(): Long = if (popSpeed <= 0) 0L else (300 - popSpeed * 2.7f).toLong()

    /** Vẽ một bong bóng ở mức [t] (0 = vừa nhú, 1 = đầy đủ): phóng to dần từ phím và rõ dần. */
    private fun drawPop(cv: Canvas, k: Key, t: Float, label: String?) {
        if (t >= 1f) { drawBalloon(cv, k, label); return }
        val e = 1f - (1f - t) * (1f - t) // chậm dần về cuối
        val r = k.r
        val n = cv.saveLayerAlpha(
            r.left - r.width(), 0f, r.right + r.width(), r.bottom + 4 * dp,
            (60 + 195 * e).toInt().coerceIn(0, 255)
        )
        val s = 0.55f + 0.45f * e
        cv.scale(s, s, r.centerX(), r.bottom)
        drawBalloon(cv, k, label)
        cv.restoreToCount(n)
    }

    private fun drawPops(cv: Canvas) {
        val ms = popMs()
        val now = SystemClock.uptimeMillis()
        var moving = false
        popGone.removeAll { now - it.at >= ms }
        for (g in popGone) { drawPop(cv, g.key, 1f - (now - g.at) / ms.toFloat(), g.label); moving = true }
        for (k in pressed.values) {
            val commaUp = k.code == MICKEY && altActive && altKey === k
            if ((k.code <= SPACE && !commaUp) || (suffixOpen && k === suffixKey)) continue
            val start = popStart[k]
            val t = if (ms == 0L || start == null) 1f else ((now - start) / ms.toFloat()).coerceIn(0f, 1f)
            if (t < 1f) moving = true
            drawPop(cv, k, t, null)
        }
        if (moving) postInvalidateOnAnimation()
    }

    private fun drawBalloon(cv: Canvas, k: Key, shown: String? = null) {
        val kr = k.r
        val topSpace = minOf(1.6f * kr.height(), kr.top - 2 * dp)
        if (topSpace < 20 * dp) return
        val e = kr.width() * 0.45f
        var lE = minOf(e, kr.left - 2 * dp).coerceAtLeast(0f)
        var rE = minOf(e, width - 2 * dp - kr.right).coerceAtLeast(0f)
        if (lE < e) rE = minOf(2 * e - lE, width - 2 * dp - kr.right).coerceAtLeast(0f)
        if (rE < e) lE = minOf(2 * e - rE, kr.left - 2 * dp).coerceAtLeast(0f)
        val L = kr.left - lE
        val R = kr.right + rE
        val T = kr.top - topSpace
        val B = kr.top - 0.30f * topSpace
        val path = popPath(kr, L, R, T, B)
        popShadow(cv, path)
        fill.color = cKey
        cv.drawPath(path, fill)
        text.color = cText
        text.textSize = minOf((B - T) * 0.8f, 38 * dp)
        cv.drawText(shown ?: if (altActive && altKey === k) altOf(k) ?: label(k) else label(k), (L + R) / 2f, ty((T + B) / 2f, text), text)
    }

    // ----- giữ phím "." ở ô web/email: chọn đuôi tên miền (.com .org .vn .info) -----
    private val suffixHold = Runnable { openSuffix() }

    private fun openSuffix() {
        val k = suffixKey ?: return
        text.typeface = tf; text.textSize = 15 * dp
        var iw = 0f
        for (sf in suffixes) iw = max(iw, text.measureText(sf))
        val kr = k.r
        val right = minOf(kr.right + 10 * dp, width - 2 * dp)
        val left = max(2 * dp, right - (iw + 18 * dp) * suffixes.size - 12 * dp)
        suffixItemW = (right - left - 12 * dp) / suffixes.size
        val bottom = kr.top - 8 * dp
        val top = bottom - rowH * 1.05f
        suffixRect.set(left, top, right, bottom)
        suffixSel = suffixes.size - 1
        suffixOpen = true
        if (haptic) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        invalidate()
    }

    private fun drawSuffix(cv: Canvas) {
        val k = suffixKey ?: return
        val r = suffixRect
        val path = popPath(k.r, r.left, r.right, r.top, r.bottom)
        popShadow(cv, path)
        fill.color = cKey
        cv.drawPath(path, fill)
        text.typeface = tf
        for ((i, sf) in suffixes.withIndex()) {
            val x0 = r.left + 6 * dp + i * suffixItemW
            val cell = RectF(x0 + 2 * dp, r.top + 6 * dp, x0 + suffixItemW - 2 * dp, r.bottom - 6 * dp)
            val sel = i == suffixSel
            if (sel) { fill.color = cBlue; cv.drawRoundRect(cell, 6 * dp, 6 * dp, fill) }
            text.textSize = 15 * dp
            text.color = if (sel) 0xFFFFFFFF.toInt() else cText
            cv.drawText(sf, cell.centerX(), ty(cell.centerY(), text), text)
        }
    }

    // ---------- giọng nói: sóng âm ----------
    private fun drawWhitePause(cv: Canvas, cx: Float, cy: Float, u: Float) {
        vp.reset(); vp.isAntiAlias = true
        vp.color = 0xFFFFFFFF.toInt()
        cv.drawRoundRect(RectF(cx - 9 * u, cy - 11 * u, cx - 3 * u, cy + 11 * u), 2 * u, 2 * u, vp)
        cv.drawRoundRect(RectF(cx + 3 * u, cy - 11 * u, cx + 9 * u, cy + 11 * u), 2 * u, 2 * u, vp)
    }

    private fun voiceHitAt(x: Float, y: Float): Int = when {
        voiceX.contains(x, y) -> 2
        voiceClear.contains(x, y) -> 4
        voiceEdit.contains(x, y) -> 5
        voiceSend.contains(x, y) -> 3
        voiceBtn.contains(x, y) -> 1
        voiceWave.contains(x, y) -> 1
        else -> 0
    }

    private fun drawWhiteMic(cv: Canvas, cx: Float, cy: Float, u: Float) {
        vp.reset(); vp.isAntiAlias = true
        vp.color = 0xFFFFFFFF.toInt()
        cv.drawRoundRect(RectF(cx - 5 * u, cy - 13 * u, cx + 5 * u, cy + 3 * u), 5 * u, 5 * u, vp)
        vp.style = Paint.Style.STROKE; vp.strokeWidth = 2.4f * u; vp.strokeCap = Paint.Cap.ROUND
        cv.drawArc(RectF(cx - 9 * u, cy - 8 * u, cx + 9 * u, cy + 9 * u), 0f, 180f, false, vp)
        cv.drawLine(cx, cy + 9 * u, cx, cy + 14 * u, vp)
        cv.drawLine(cx - 5 * u, cy + 14 * u, cx + 5 * u, cy + 14 * u, vp)
    }

    /**
     * Màn hình ghi âm: dải sóng âm chỉ cuộn (từ phải sang trái) khi đang nói, chiều cao thật theo âm lượng micro
     * (onRmsChanged), có quầng sáng và dải màu xanh - tím - hồng; nút micro đỏ có vòng sóng lan toả.
     */
    private fun drawVoiceOverlay(cv: Canvas) {
        val w = width.toFloat()
        val top = toolH
        val hh = height - top
        if (hh <= 0f || w <= 0f) return
        val now = SystemClock.uptimeMillis()
        val dt = if (waveLast == 0L) 16L else (now - waveLast).coerceIn(1L, 64L)
        waveLast = now
        val t = (now - voiceStart) / 1000f

        // nền tối dạng chuyển màu
        vp.reset(); vp.isAntiAlias = true
        if (voiceBgShader == null || voiceBgKey != height) {   // nền chuyển màu chỉ dựng lại khi đổi chiều cao, không dựng mỗi khung hình
            voiceBgShader = LinearGradient(0f, top, 0f, height.toFloat(), 0xFF1C1C30.toInt(), 0xFF0D0D17.toInt(), Shader.TileMode.CLAMP)
            voiceBgKey = height
        }
        vp.shader = voiceBgShader
        cv.drawRect(0f, top, w, height.toFloat(), vp)

        // làm mượt mức âm lượng: lên nhanh, xuống chậm
        val speaking = voiceState == 2 && now < speechUntil
        val target = if (speaking) max(voiceTarget, 0.12f) else 0f
        val tau = if (target > voiceLevel) 45f else 190f
        voiceLevel += (target - voiceLevel) * (1f - exp(-dt / tau))

        // lịch sử sóng cuộn
        val pitch = 6f * dp
        val n = ((w - 32f * dp) / pitch).toInt().coerceAtLeast(8)
        if (wave.size != n) wave = FloatArray(n)
        val interval = 48L
        if (speaking) waveAcc += dt
        else for (i in wave.indices) { // im lặng / tạm dừng: sóng xẹp xuống rồi đứng yên
            wave[i] *= exp(-dt / 70f)
            if (wave[i] < 0.01f) wave[i] = 0f
        }
        while (waveAcc >= interval) {
            waveAcc -= interval
            System.arraycopy(wave, 1, wave, 0, n - 1)
            val jit = if (voiceState == 2) 0.70f + 0.30f * rnd.nextFloat() else 1f
            wave[n - 1] = (voiceLevel * jit).coerceIn(0f, 1f)
        }
        val off = waveAcc.toFloat() / interval * pitch

        val cy = top + hh * 0.34f
        val maxH = minOf(50f * dp, hh * 0.20f)
        val minH = 2f * dp
        val x0 = (w - n * pitch) / 2f
        voiceWave.set(0f, cy - maxH - 14f * dp, w, cy + maxH + 14f * dp)
        val key = w + n
        if (barShader == null || barShaderKey != key) {
            barShader = LinearGradient(
                x0, 0f, x0 + n * pitch, 0f,
                intArrayOf(0x004C8BFF, 0xFF4C8BFF.toInt(), 0xFFA855F7.toInt(), 0xFFFF4D8D.toInt(), 0x00FF4D8D),
                floatArrayOf(0f, 0.18f, 0.55f, 0.88f, 1f), Shader.TileMode.CLAMP
            )
            barShaderKey = key
        }
        vp.reset(); vp.isAntiAlias = true
        vp.style = Paint.Style.STROKE; vp.strokeCap = Paint.Cap.ROUND
        vp.shader = barShader
        vp.strokeWidth = 7f * dp; vp.alpha = 46        // quầng sáng
        for (i in 0 until n) {
            val bh = minH + wave[i] * maxH
            val x = x0 + i * pitch + pitch / 2f - off
            cv.drawLine(x, cy - bh, x, cy + bh, vp)
        }
        vp.strokeWidth = 3.2f * dp; vp.alpha = 255     // thanh sóng
        for (i in 0 until n) {
            val bh = minH + wave[i] * maxH
            val x = x0 + i * pitch + pitch / 2f - off
            cv.drawLine(x, cy - bh, x, cy + bh, vp)
        }

        // dòng trạng thái
        vp.reset(); vp.isAntiAlias = true
        vp.textAlign = Paint.Align.CENTER; vp.typeface = tfMed; vp.textSize = 14f * dp
        vp.color = 0xE6FFFFFF.toInt()
        val label = when (voiceState) {
            1 -> "Đang khởi động micro…"
            2 -> "Đang nghe · " + (if (lang == "en") "English" else "Tiếng Việt")
            4 -> if (voiceFresh) "Chạm để bắt đầu" else "Đã tạm dừng"
            else -> "Đang xử lý…"
        }
        val ty0 = top + 24f * dp
        cv.drawText(label, w / 2f, ty0, vp)
        if (voiceState == 2) {
            val tw = vp.measureText(label)
            val a = (150 + 105 * sin(t * 5f)).toInt().coerceIn(40, 255)
            vp.color = (a shl 24) or 0x00FF3B30
            cv.drawCircle(w / 2f - tw / 2f - 12f * dp, ty0 - 5f * dp, 4.5f * dp, vp)
        }

        // chữ đang nhận diện (xem trước)
        if (voicePartial.isNotEmpty()) {
            vp.typeface = tf; vp.textSize = 14f * dp; vp.color = 0xCCFFFFFF.toInt()
            var sp = if (voicePartial.length > 70) voicePartial.takeLast(70) else voicePartial
            val avail = w - 40f * dp
            if (vp.measureText(sp) > avail) {
                while (sp.length > 1 && vp.measureText("…$sp") > avail) sp = sp.drop(1)
                sp = "…$sp"
            }
            cv.drawText(sp, w / 2f, cy + maxH + 20f * dp, vp)
        }

        // nút micro + vòng sóng lan toả
        val rad = minOf(26f * dp, hh * 0.12f)
        val mcx = w / 2f
        val mcy = top + hh * 0.86f
        if (speaking) {
            vp.reset(); vp.isAntiAlias = true
            vp.style = Paint.Style.STROKE; vp.strokeWidth = 2f * dp
            for (k in 0..2) {
                val ph = ((now - voiceStart) / 1700f + k / 3f) % 1f
                val rr = rad * (1f + 0.22f * voiceLevel) + ph * (14f * dp + 8f * dp * voiceLevel)
                val al = ((1f - ph) * (90 + 120 * voiceLevel)).toInt().coerceIn(0, 255)
                vp.color = (al shl 24) or 0x00FF4D6D
                cv.drawCircle(mcx, mcy, rr, vp)
            }
        }
        val br = rad * (1f + 0.12f * voiceLevel)
        vp.reset(); vp.isAntiAlias = true
        vp.shader = if (voicePaused) RadialGradient(
            mcx - br * 0.3f, mcy - br * 0.4f, br * 1.6f,
            intArrayOf(0xFF7DB5FF.toInt(), 0xFF007AFF.toInt(), 0xFF0A4FB3.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        ) else RadialGradient(
            mcx - br * 0.3f, mcy - br * 0.4f, br * 1.6f,
            intArrayOf(0xFFFF8A9B.toInt(), 0xFFFF2D55.toInt(), 0xFFB3122F.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
        )
        cv.drawCircle(mcx, mcy, br, vp)
        if (voicePaused) drawWhiteMic(cv, mcx, mcy, br / 26f) else drawWhitePause(cv, mcx, mcy, br / 26f)
        val hit = maxOf(rad * 1.8f, 34f * dp)
        voiceBtn.set(mcx - hit, mcy - hit, mcx + hit, mcy + hit)

        vp.reset(); vp.isAntiAlias = true
        vp.typeface = tf; vp.textSize = 12f * dp; vp.color = 0xB3FFFFFF.toInt()
        vp.textAlign = Paint.Align.CENTER
        if (!voiceFresh) cv.drawText(if (voicePaused) "Chạm để nói tiếp" else "Chạm để tạm dừng", mcx, mcy - rad - 8f * dp, vp)

        // nút Gửi nhanh: chèn chữ vừa nói rồi gửi luôn (như bấm phím gửi/xuống dòng)
        // bên phải micro có hai nút (Xóa, Sửa) nên bề rộng nút co theo màn hình; Gửi cùng cỡ
        val sw = minOf(76f * dp, (w / 2f - rad - 22f * dp) / 2f); val sh = 36f * dp
        val sl = mcx - rad - 10f * dp - sw
        val sRect = RectF(sl, mcy - sh / 2f, sl + sw, mcy + sh / 2f)
        if (voiceSendOn) {
            vp.reset(); vp.isAntiAlias = true
            vp.color = if (voiceHit == 3 && voiceTouch) 0xFF0A5FD0.toInt() else cBlue
            cv.drawRoundRect(sRect, sh / 2f, sh / 2f, vp)
            val ax = sRect.centerX() - 14f * dp
            val ar = voicePath.apply {
                reset()
                moveTo(ax - 6f * dp, mcy - 7f * dp); lineTo(ax + 8f * dp, mcy); lineTo(ax - 6f * dp, mcy + 7f * dp)
                lineTo(ax - 3f * dp, mcy); close()
            }
            vp.color = 0xFFFFFFFF.toInt()
            cv.drawPath(ar, vp)
            vp.typeface = tfMed; vp.textSize = 14f * dp; vp.textAlign = Paint.Align.CENTER
            cv.drawText("Gửi", sRect.centerX() + 9f * dp, mcy + 5f * dp, vp)
            voiceSend.set(sRect.left - 6f * dp, sRect.top - 8f * dp, sRect.right + 6f * dp, sRect.bottom + 8f * dp)
        } else voiceSend.setEmpty()   // tắt nút Gửi: không vẽ, không nhận chạm

        // nút Xóa: bên phải micro, cùng kích thước; xoá hết chữ trong ô nhập, rồi chờ bấm micro để ghi âm lại
        val cl = mcx + rad + 10f * dp
        val cRect = RectF(cl, mcy - sh / 2f, cl + sw, mcy + sh / 2f)
        vp.reset(); vp.isAntiAlias = true
        vp.color = if (voiceHit == 4 && voiceTouch) 0xFFC5281F.toInt() else 0xFFFF3B30.toInt()
        cv.drawRoundRect(cRect, sh / 2f, sh / 2f, vp)
        val ix = cRect.centerX() - 14f * dp
        vp.style = Paint.Style.STROKE; vp.strokeWidth = 1.8f * dp
        vp.strokeCap = Paint.Cap.ROUND; vp.strokeJoin = Paint.Join.ROUND
        vp.color = 0xFFFFFFFF.toInt()
        cv.drawLine(ix - 6f * dp, mcy - 4.5f * dp, ix + 6f * dp, mcy - 4.5f * dp, vp)   // nắp
        cv.drawLine(ix - 2.2f * dp, mcy - 7.2f * dp, ix + 2.2f * dp, mcy - 7.2f * dp, vp) // quai
        val bin = voicePath.apply {
            reset()
            moveTo(ix - 4.8f * dp, mcy - 4.5f * dp); lineTo(ix - 3.9f * dp, mcy + 6.5f * dp)
            lineTo(ix + 3.9f * dp, mcy + 6.5f * dp); lineTo(ix + 4.8f * dp, mcy - 4.5f * dp)
        }
        cv.drawPath(bin, vp)
        vp.style = Paint.Style.FILL
        vp.typeface = tfMed; vp.textSize = 14f * dp; vp.textAlign = Paint.Align.CENTER
        cv.drawText("Xóa", cRect.centerX() + 9f * dp, mcy + 5f * dp, vp)
        voiceClear.set(cRect.left - 6f * dp, cRect.top - 8f * dp, cRect.right + 3f * dp, cRect.bottom + 8f * dp)

        // nút Sửa: cạnh nút Xóa, cùng kiểu; dừng ghi âm, giữ chữ và về bàn phím để sửa
        val el = if (voiceSendOn) cRect.right + 6f * dp else sl   // tắt nút Gửi: Sửa thế vào chỗ Gửi, Xóa giữ nguyên
        val eRect = RectF(el, mcy - sh / 2f, el + sw, mcy + sh / 2f)
        vp.reset(); vp.isAntiAlias = true
        vp.color = if (voiceHit == 5 && voiceTouch) 0xFFC97600.toInt() else 0xFFFF9500.toInt()
        cv.drawRoundRect(eRect, sh / 2f, sh / 2f, vp)
        val px = eRect.centerX() - 14f * dp
        vp.style = Paint.Style.STROKE; vp.strokeWidth = 1.8f * dp
        vp.strokeCap = Paint.Cap.ROUND; vp.strokeJoin = Paint.Join.ROUND
        vp.color = 0xFFFFFFFF.toInt()
        val pen = voicePath.apply {
            reset()
            moveTo(px - 6f * dp, mcy + 6f * dp); lineTo(px - 5f * dp, mcy + 2f * dp)
            lineTo(px + 3f * dp, mcy - 6f * dp); lineTo(px + 6f * dp, mcy - 3f * dp)
            lineTo(px - 2f * dp, mcy + 5f * dp); close()
        }
        cv.drawPath(pen, vp)
        cv.drawLine(px + 1f * dp, mcy - 4f * dp, px + 4f * dp, mcy - 1f * dp, vp)
        vp.style = Paint.Style.FILL
        vp.typeface = tfMed; vp.textSize = 14f * dp; vp.textAlign = Paint.Align.CENTER
        cv.drawText("Sửa", eRect.centerX() + 9f * dp, mcy + 5f * dp, vp)
        if (voiceSendOn) voiceEdit.set(eRect.left - 3f * dp, eRect.top - 8f * dp, eRect.right + 6f * dp, eRect.bottom + 8f * dp)
        else voiceEdit.set(eRect.left - 6f * dp, eRect.top - 8f * dp, eRect.right + 3f * dp, eRect.bottom + 8f * dp)

        // nút X: tắt hẳn, không nói tiếp nữa
        val xr = 13f * dp
        val xcx = w - 26f * dp
        val xcy = top + 22f * dp
        vp.reset(); vp.isAntiAlias = true
        vp.color = 0x33FFFFFF
        cv.drawCircle(xcx, xcy, xr, vp)
        vp.style = Paint.Style.STROKE; vp.strokeWidth = 2f * dp; vp.strokeCap = Paint.Cap.ROUND
        vp.color = 0xE6FFFFFF.toInt()
        val xa = 4.2f * dp
        cv.drawLine(xcx - xa, xcy - xa, xcx + xa, xcy + xa, vp)
        cv.drawLine(xcx + xa, xcy - xa, xcx - xa, xcy + xa, vp)
        val xh = 24f * dp
        voiceX.set(xcx - xh, xcy - xh, xcx + xh, xcy + xh)

        postInvalidateOnAnimation()
    }

    // ---------- dịch trực tiếp ----------
    private fun trKeyAt(x: Float): Key = when {
        x < trLangKey.r.right -> trLangKey
        x >= trCloseKey.r.left -> trCloseKey
        else -> trResKey
    }

    private fun gmKeyAt(x: Float, y: Float): Key? {
        if (y >= toolH + gmRow1) {
            for (i in 0 until gmSugShown) if (x >= gmSugKeys[i].r.left && x < gmSugKeys[i].r.right + 6 * dp) return gmSugKeys[i]
            return null
        }
        return when {
            x < gmEngKey.r.right -> gmEngKey
            x >= trCloseKey.r.left -> trCloseKey
            x >= gmAskKey.r.left -> gmAskKey
            else -> trResKey
        }
    }

    /** Nút đóng tròn có dấu X ở bên phải dải dịch / dải tìm kiếm. */
    private fun drawStripClose(cv: Canvas, cy: Float) {
        val cx = trCloseKey.r.centerX()
        fill.color = (cText and 0x00FFFFFF) or 0x22000000
        cv.drawCircle(cx, cy, 10 * dp, fill)
        stroke.color = cText; stroke.strokeWidth = 1.8f * dp
        cv.drawLine(cx - 3.5f * dp, cy - 3.5f * dp, cx + 3.5f * dp, cy + 3.5f * dp, stroke)
        cv.drawLine(cx + 3.5f * dp, cy - 3.5f * dp, cx - 3.5f * dp, cy + 3.5f * dp, stroke)
        stroke.strokeWidth = 1.6f * dp
    }

    private fun drawGeminiStrip(cv: Canvas) {
        val oy = toolH
        val cy = oy + gmRow1 / 2
        // chip chọn công cụ tìm (chạm để đổi: Google / Chrome / YouTube / Maps)
        val eng = RectF(gmEngKey.r.left + 6 * dp, oy + 7 * dp, gmEngKey.r.right - 2 * dp, oy + gmRow1 - 7 * dp)
        val ec = gmEngCols[gmEngine]
        fill.color = (ec and 0x00FFFFFF) or (if (pressed.containsValue(gmEngKey)) 0x44000000 else 0x26000000)
        cv.drawRoundRect(eng, 12 * dp, 12 * dp, fill)
        text.typeface = tfMed; text.textSize = 11 * dp; text.color = ec
        cv.drawText(gmEngNames[gmEngine] + " \u25BE", eng.centerX(), ty(eng.centerY(), text), text)

        // ô nhập từ khoá
        val box = RectF(gmEngKey.r.right + 4 * dp, oy + 5 * dp, gmAskKey.r.left - 4 * dp, oy + gmRow1 - 5 * dp)
        fill.color = (cText and 0x00FFFFFF) or 0x16000000
        cv.drawRoundRect(box, 10 * dp, 10 * dp, fill)
        text.textAlign = Paint.Align.LEFT; text.typeface = tf; text.textSize = 14 * dp
        val qs = query()
        var shown = qs
        val maxW = box.width() - 24 * dp
        while (shown.length > 1 && text.measureText(shown) > maxW) shown = shown.drop(1)
        val tx = box.left + 10 * dp
        text.color = cText
        if (shown.isNotEmpty()) cv.drawText(shown, tx, ty(cy, text), text)
        val caretX = tx + (if (shown.isEmpty()) 0f else text.measureText(shown)) + 1.5f * dp
        // dấu nháy nhấp nháy: chỉ vị trí sẽ nhập tiếp
        if ((System.currentTimeMillis() / 500) % 2 == 0L) {
            stroke.color = ec; stroke.strokeWidth = 2f * dp
            cv.drawLine(caretX, cy - 9 * dp, caretX, cy + 9 * dp, stroke)
            stroke.strokeWidth = 1.6f * dp
        }
        handler.removeCallbacks(gmBlink); handler.postDelayed(gmBlink, 500)
        if (qs.isEmpty()) {
            var hint: String
            when (gmStatus) {
                2 -> { hint = gmText; text.color = cHint }
                3 -> { hint = gmText.ifEmpty { "Không mở được ứng dụng." }; text.color = 0xFFFF3B30.toInt() }
                else -> { hint = "Gõ từ khoá để tìm…"; text.color = cHint }
            }
            val hx = caretX + 6 * dp
            val hw = box.right - hx - 8 * dp
            while (hint.length > 1 && text.measureText(hint) > hw) hint = hint.dropLast(1)
            cv.drawText(hint, hx, ty(cy, text), text)
        }
        text.textAlign = Paint.Align.CENTER

        // nút Tìm (màu theo công cụ), bên phải ô nhập
        val chip = RectF(gmAskKey.r.left + 2 * dp, oy + 7 * dp, gmAskKey.r.right - 4 * dp, oy + gmRow1 - 7 * dp)
        fill.color = if (pressed.containsValue(gmAskKey)) ((ec and 0x00FFFFFF) or 0xCC000000.toInt()) else ec
        cv.drawRoundRect(chip, 12 * dp, 12 * dp, fill)
        text.typeface = tfMed; text.textSize = 13 * dp; text.color = 0xFFFFFFFF.toInt()
        cv.drawText("Tìm", chip.centerX(), ty(chip.centerY(), text), text)
        text.typeface = tf

        drawStripClose(cv, cy)   // nút đóng

        // hàng gợi ý dưới ô nhập
        text.textSize = 13 * dp
        for (i in 0 until gmSugShown) {
            val r = gmSugKeys[i].r
            fill.color = if (pressed.containsValue(gmSugKeys[i])) ((ec and 0x00FFFFFF) or 0x44000000) else ((cText and 0x00FFFFFF) or 0x14000000)
            cv.drawRoundRect(r, 12 * dp, 12 * dp, fill)
            var t = gmSug[i]
            val tw = r.width() - 16 * dp
            if (text.measureText(t) > tw) { while (t.length > 1 && text.measureText("$t…") > tw) t = t.dropLast(1); t += "…" }
            text.color = cText
            cv.drawText(t, r.centerX(), ty(r.centerY(), text), text)
        }
        if (gmSugShown == 0) {
            text.color = cHint; text.textSize = 12 * dp; text.textAlign = Paint.Align.LEFT
            cv.drawText("Gợi ý tìm kiếm sẽ hiện ở đây", 10 * dp, ty(oy + gmRow1 + (barH - gmRow1) / 2, text), text)
            text.textAlign = Paint.Align.CENTER
        }
    }

    private val trResHold = Runnable {
        if (gmOn) { gmResLong = true; return@Runnable }
        trResLong = true
        if (trStatus == 2) {
            if (haptic) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            listener?.onTrApply(true)
        }
    }

    private fun drawTranslateStrip(cv: Canvas) {
        val w = width.toFloat()
        val oy = toolH
        val cy = oy + barH / 2

        // nút ngôn ngữ bên trái
        val chip = RectF(trLangKey.r.left + 8 * dp, oy + 7 * dp, trLangKey.r.right - 6 * dp, oy + barH - 7 * dp)
        fill.color = if (pressed.containsValue(trLangKey)) 0x40007AFF else 0x24007AFF
        cv.drawRoundRect(chip, 12 * dp, 12 * dp, fill)
        text.typeface = tfMed; text.textSize = 12 * dp; text.color = cBlue
        val chipT = if (trStatus == 2) Translator.code(trSrc) + " → " + Translator.code(trDst)
        else when (trMode) {
            Translator.MODE_TO_VI -> (if (trFrom == "auto") "?" else Translator.code(trFrom)) + " → VI"
            Translator.MODE_FROM_VI -> "VI → " + Translator.code(trLang)
            else -> "VI ⇄ " + Translator.code(trLang)
        }
        cv.drawText(chipT, chip.centerX(), ty(chip.centerY(), text), text)

        // kết quả
        if (pressed.containsValue(trResKey) && trStatus == 2) {
            fill.color = (cText and 0x00FFFFFF) or 0x14000000
            cv.drawRoundRect(trResKey.r.left, oy + 3 * dp, trResKey.r.right, oy + barH - 3 * dp, 8 * dp, 8 * dp, fill)
        }
        text.typeface = tf; text.textAlign = Paint.Align.LEFT; text.textSize = 14 * dp
        val msg: String
        val col: Int
        when (trStatus) {
            1 -> { msg = "Đang dịch…"; col = cHint }
            2 -> { msg = trText; col = cText }
            3 -> { msg = if (trText.isEmpty()) "Không dịch được. Kiểm tra mạng." else trText; col = 0xFFFF3B30.toInt() }
            4 -> { msg = "Ô nhập này không hỗ trợ dịch."; col = cHint }
            else -> { msg = if (trMode == Translator.MODE_TO_VI) "Sao chép tin nhắn, gõ hoặc bôi đen để dịch" else "Gõ hoặc bôi đen văn bản để dịch"; col = cHint }
        }
        text.color = col
        val tx0 = trResKey.r.left + 8 * dp
        val lines = wrap(msg, trResKey.r.width() - 12 * dp, 2)
        if (lines.size <= 1) {
            cv.drawText(lines.firstOrNull() ?: "", tx0, ty(cy, text), text)
        } else {
            cv.drawText(lines[0], tx0, ty(cy - 9 * dp, text), text)
            cv.drawText(lines[1], tx0, ty(cy + 9 * dp, text), text)
        }
        text.textAlign = Paint.Align.CENTER

        drawStripClose(cv, cy)   // nút đóng

        // vạch ngăn
        fill.color = (cText and 0x00FFFFFF) or 0x2E000000
        cv.drawRect(trLangKey.r.right - 0.5f * dp, oy + 10 * dp, trLangKey.r.right + 0.5f * dp, oy + barH - 10 * dp, fill)
    }

    /** Mã ngôn ngữ trong bảng chọn: chiều "→ Việt" chọn ngôn ngữ nguồn (có Tự nhận diện), chiều khác chọn ngôn ngữ đích. */
    private fun trCodes(): List<String> =
        (if (trMode == Translator.MODE_TO_VI) listOf("auto") else emptyList()) + Translator.langs.map { it.code }
    private fun trRows() = (trCodes().size + 2) / 3 + 1   // +1 hàng chọn chiều dịch
    private fun trCellH() = minOf(44 * dp, (height - toolH - 12 * dp) / trRows())

    private fun trRect(): RectF {
        val pw = minOf(width - 24 * dp, 330 * dp)
        val top = toolH + 4 * dp
        return RectF(12 * dp, top, 12 * dp + pw, top + trRows() * trCellH())
    }

    /** -1 ngoài bảng; 0..2 chiều dịch; >= 3 là ngôn ngữ thứ (i - 3). */
    private fun trHit(x: Float, y: Float): Int {
        val r = trRect()
        if (!r.contains(x, y)) return -1
        val col = ((x - r.left) / (r.width() / 3)).toInt().coerceIn(0, 2)
        val row = ((y - r.top) / trCellH()).toInt().coerceIn(0, trRows() - 1)
        val i = row * 3 + col
        return if (i < trCodes().size + 3) i else -1
    }

    private fun drawTrMenu(cv: Canvas) {
        fill.color = 0x66000000; cv.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        val r = trRect(); val ch = trCellH(); val cw = r.width() / 3
        fill.color = 0x44000000; cv.drawRoundRect(r.left, r.top + 2 * dp, r.right, r.bottom + 2 * dp, 14 * dp, 14 * dp, fill)
        fill.color = cKey; cv.drawRoundRect(r, 14 * dp, 14 * dp, fill)
        text.typeface = tfMed
        val codes = trCodes()
        val cur = if (trMode == Translator.MODE_TO_VI) trFrom else trLang
        for (i in 0 until codes.size + 3) {
            val colI = i % 3
            val rowI = i / 3
            val cell = RectF(r.left + colI * cw + 4 * dp, r.top + rowI * ch + 3 * dp, r.left + (colI + 1) * cw - 4 * dp, r.top + (rowI + 1) * ch - 3 * dp)
            val sel = if (i < 3) i == trMode else codes[i - 3].equals(cur, true)
            if (i < 3) { fill.color = if (sel) cBlue else (cText and 0x00FFFFFF) or 0x18000000; cv.drawRoundRect(cell, 10 * dp, 10 * dp, fill) }
            else if (sel) { fill.color = 0x26007AFF; cv.drawRoundRect(cell, 10 * dp, 10 * dp, fill) }
            val name = if (i < 3) Translator.modeNames[i] else Translator.nameOf(codes[i - 3])
            text.textSize = (if (i < 3) 13 else 15) * dp
            text.color = if (i < 3) { if (sel) 0xFFFFFFFF.toInt() else cText } else if (sel) cBlue else cText
            val tw = text.measureText(name)
            val avail = cell.width() - 8 * dp
            if (tw > avail) text.textSize = text.textSize * avail / tw
            cv.drawText(name, cell.centerX(), ty(cell.centerY(), text), text)
        }
        text.typeface = tf
    }

    /** Bảng xem toàn bộ bản dịch; chạm bất kỳ đâu để đóng. */
    private fun drawTrFull(cv: Canvas) {
        fill.color = 0x66000000; cv.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fill)
        val r = RectF(8 * dp, 6 * dp, width - 8 * dp, height - 8 * dp - liftPx())
        fill.color = cKey or 0xFF000000.toInt(); cv.drawRoundRect(r, 14 * dp, 14 * dp, fill)
        text.typeface = tf; text.textAlign = Paint.Align.LEFT; text.color = cText
        val maxW = r.width() - 24 * dp
        val room = r.height() - 40 * dp
        var size = 16 * dp
        var lines: List<String>
        while (true) {
            text.textSize = size
            lines = trFull.split('\n').flatMap { wrap(it, maxW, 200) }
            if (lines.size * size * 1.35f <= room || size <= 10 * dp) break
            size -= 1 * dp
        }
        var y = r.top + 10 * dp + size
        for (l in lines) {
            if (y > r.bottom - 28 * dp) break
            cv.drawText(l, r.left + 12 * dp, y, text)
            y += size * 1.35f
        }
        text.textAlign = Paint.Align.CENTER
        text.textSize = 12 * dp; text.color = cHint
        cv.drawText("Chạm để đóng", r.centerX(), r.bottom - 10 * dp, text)
    }

    // ---------- chạm ----------
    /** Ngón vẫn coi là đang ở phím cũ nếu chưa ra khỏi mép phím quá 4dp (ngón lăn nhẹ khi gõ không làm nhảy sang phím bên cạnh). */
    private fun stillOnKey(k: Key, x: Float, y: Float): Boolean {
        if (k.r.isEmpty) return false
        // ngón cái hay trượt nhẹ: giữ phím cũ nếu còn trong vùng đệm (rộng hơn theo chiều ngang, phím nhỏ cạnh dấu cách cần đệm lớn hơn)
        val mx = (if (smallSide(k)) 9f else 7f) * dp
        val my = 5f * dp
        val yy = y - 1.5f * dp
        return x >= k.r.left - mx && x <= k.r.right + mx && yy >= k.r.top - my && yy <= k.r.bottom + my
    }

    /** Phím nhỏ nằm cạnh dấu cách (dấu phẩy, dấu chấm, @, micro, cầu, emoji): hay bị chạm nhầm khi bấm dấu cách. */
    private fun smallSide(k: Key) = k.code == 46 || k.code == 44 || k.code == 64 || k.code == MICKEY || k.code == GLOBE || k.code == EMOJI

    /** Dọn sạch mọi trạng thái chạm đang dở (dùng khi có lỗi bất ngờ hoặc khi view bị gỡ khỏi cửa sổ): tránh kẹt phím, tránh lặp xoá mãi. */
    private fun abortTouches() {
        handler.removeCallbacks(repeater); handler.removeCallbacks(globeHold); handler.removeCallbacks(trackStart)
        handler.removeCallbacks(trResHold); handler.removeCallbacks(suffixHold); handler.removeCallbacks(emojiHold)
        handler.removeCallbacks(altHold); handler.removeCallbacks(clipLong)
        altKey = null; altActive = false; suffixOpen = false; suffixKey = null
        pressed.clear(); flickFrom.clear(); trackpad = false; gridTouch = false
    }

    private fun keyAt(x: Float, y: Float): Key? {
        if (rows.isEmpty()) return null
        if (y > height - liftPx()) return null // vùng đệm do nâng bàn phím: không có phím
        if (undoOn && !isPanel() && !emoSearch && !gmOn && undoRect().contains(x, y)) return undoKey
        if (y < toolH) {
            if (!chipRect.isEmpty && !isPanel() && x >= chipRect.left && x <= chipRect.right)
                return if (x > chipRect.right - 30 * dp) quickXKey else quickKey
            if (!qrChipRect.isEmpty && !isPanel() && x >= qrChipRect.left && x <= qrChipRect.right)
                return if (x > qrChipRect.right - 28 * dp) qrChipXKey else qrChipKey
            for (k in touchToolKeys()) if (x >= k.r.left && x < k.r.right) return k
            return if (showGear && x > width - 56 * dp) gearKey else null
        }
        if (y < toolH + barH) return when (page) {
            Page.EMOJI -> null
            Page.CLIP -> null
            else -> if (trOn) trKeyAt(x) else if (gmOn) gmKeyAt(x, y) else sugKeyAt(x)
        }
        if (oneActive()) {
            if (sideKey.r.contains(x, y)) return sideKey
            if (fullKey.r.contains(x, y)) return fullKey
        }
        if (page == Page.PIN) for (row in rows) for (k in row) if (k.r.contains(x, y)) return k // nút Xong cao nhiều hàng
        // ngón cái thường chạm thấp hơn tâm phím: dịch điểm chạm lên 1,5dp khi chọn hàng
        val yy = if (touchAssist) y - 1.5f * dp else y
        val ri = ((yy - (rowsTop - gapV / 2)) / (rh() + gapV)).toInt().coerceIn(0, rows.size - 1)
        var best: Key? = null; var bd = Float.MAX_VALUE
        val bottomRow = ri == rows.size - 1 && page == Page.LETTERS
        for (k in rows[ri]) {
            var dx = if (x < k.r.left) k.r.left - x else if (x > k.r.right) x - k.r.right else 0f
            if (touchAssist && bottomRow) {
                // sát ranh giới: dấu cách (phím lớn) được ưu tiên, phím nhỏ cạnh nó phải chạm "chính tâm" mới ăn
                if (k.code == SPACE) dx -= 5 * dp else if (smallSide(k)) dx += 4 * dp
            }
            if (dx < bd) { bd = dx; best = k }
        }
        // bàn phím tách đôi: chạm vào khoảng trống giữa hai nửa thì bỏ qua (như iPad)
        if (halves != null && bd > 24 * dp) return null
        return best
    }

    private val repeater = object : Runnable {
        override fun run() {
            if (emoSearch || gmOn) searchInput(DEL) else listener?.onDelete()
            feedback(DEL)
            repeatInterval = (repeatInterval - 4).coerceAtLeast(35)
            handler.postDelayed(this, repeatInterval)
        }
    }
    private val globeHold = Runnable {
        globeLong = true; menuRight = false; menuFromHold = true; menuOpen = true
        if (haptic) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        invalidate()
    }
    private val emojiHold = Runnable {
        // giữ phím emoji: mở danh sách gói biểu tượng
        packMenuOpen = true; packFromHold = true
        packDownX = lastX; packDownY = lastY
        if (haptic) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        invalidate()
    }
    private val trackStart = Runnable {
        trackpad = true; trackX = lastX
        if (haptic) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        invalidate()
    }

    private fun feedback(code: Int) {
        if (haptic) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        if (sound) KeySound.play(
            context,
            when (code) {
                DEL -> KeySound.DELETE
                SPACE, ENTER, SHIFT, NUM, ABC, SYM, EMOJI, GLOBE, MICKEY -> KeySound.MODIFIER
                else -> KeySound.NORMAL
            },
            soundVol
        )
    }

    private fun down(k: Key) {
        // đang giữ phím micro ra dấu , mà ngón khác gõ tiếp: chốt dấu , trước, không mở ghi âm
        val held = altKey
        if (altActive && held != null && held.code == MICKEY && held !== k) {
            for (e in pressed.entries) if (e.value === held) e.setValue(swipeSink)
            altKey = null; altActive = false
            typeComma()
        }
        feedback(k.code)
        if (k.code > SPACE) {
            popStart[k] = SystemClock.uptimeMillis()
            popGone.removeAll { it.key === k }
        }
        if (altOf(k) != null && !(k.code == MICKEY && (emoSearch || gmOn))) {
            handler.removeCallbacks(altHold)
            altKey = k; altActive = false
            handler.postDelayed(altHold, 350)
        }
        when (k.code) {
            DEL -> {
                delDownX = lastX; delWords = 0
                if (emoSearch || gmOn) searchInput(DEL) else { listener?.onDelStart(); listener?.onDelete() }
                repeatInterval = 70; handler.postDelayed(repeater, 400)
            }
            GLOBE -> { globeLong = false; handler.postDelayed(globeHold, 500) }
            TRRES -> { trResLong = false; gmResLong = false; handler.postDelayed(trResHold, 500) }
            46 -> if (fieldKind != 0) { suffixKey = k; handler.postDelayed(suffixHold, 400) }
            SPACE -> { trackpad = false; spaceSwiped = false; spaceDownX = lastX; if (!emoSearch && !gmOn) handler.postDelayed(trackStart, 400) }
        }
    }

    /** Phím nào được phép bắt cú vuốt trái / vuốt xuống: phím chữ, dấu cách, shift, 123, ABC, #+=, xuống dòng, xoá. */
    private fun swipeKey(k: Key) = k.code > 0 || k.code == DEL || k.code == SHIFT || k.code == NUM ||
        k.code == ABC || k.code == SYM || k.code == ENTER || k.code == MICKEY

    private fun cancelHold(k: Key) {
        if (altKey === k) handler.removeCallbacks(altHold)
        when (k.code) {
            DEL -> handler.removeCallbacks(repeater)
            GLOBE -> handler.removeCallbacks(globeHold)
            EMOJI -> handler.removeCallbacks(emojiHold)
            TRRES -> handler.removeCallbacks(trResHold)
            46 -> handler.removeCallbacks(suffixHold)
            SPACE -> handler.removeCallbacks(trackStart)
        }
    }

    private fun typeComma() {
        if (emoSearch || gmOn) searchInput(44) else listener?.onChar(',')
        if (shift == 1) shift = 0
    }

    private fun up(k: Key) {
        cancelHold(k)
        popStart.remove(k)
        if (popMs() > 0L && k.code > SPACE && !isPanel() && !(suffixOpen && k === suffixKey)) {
            // thả tay: bong bóng thu nhỏ, mờ dần theo cùng tốc độ
            val shownLabel = (if (altActive && altKey === k) altOf(k) else null) ?: label(k)
            popGone.add(Gone(k, shownLabel, SystemClock.uptimeMillis()))
        }
        if (k.code == MICKEY) {
            val comma = altKey === k && altActive
            if (altKey === k) { altKey = null; altActive = false }
            if (comma || emoSearch || gmOn) typeComma() else listener?.onMic()
            return
        }
        if (altKey === k) {
            val a = if (altActive) altOf(k) else null
            altKey = null; altActive = false
            if (a != null) { listener?.onText(a); if (shift == 1) shift = 0; return }
        }
        if (k.code == UNDO) { setUndo(false); listener?.onUndo(); return }
        if (k.code == ONESIDE) { setOneHand(if (oneHand == 1) 2 else 1); return }
        if (k.code == ONEFULL) { setOneHand(0); return }
        if (k.code == EMOFIND) { setEmoSearch(true); return }
        if (emoSearch || gmOn) {
            if (k.code >= SPACE) { searchInput(if (shift > 0 && k.code > SPACE) k.code.toChar().uppercaseChar().code else k.code); if (shift == 1) shift = 0; return }
            if (k.code == ENTER) { if (gmOn) listener?.onGmAsk(query().trim()) else setEmoSearch(false); return }
        }
        if (suffixOpen && k === suffixKey) {
            val sf = suffixes[suffixSel]
            suffixOpen = false; suffixKey = null
            listener?.onText(sf)
            return
        }
        if (k.code in (SUG0 - 2)..SUG0) {
            val i = SUG0 - k.code
            if (sugs[i].isNotEmpty()) listener?.onSuggest(i)
            return
        }
        if (k.code <= CAT0 && k.code > CAT0 - 10) { slideCatChange(CAT0 - k.code); return }
        when (k.code) {
            DEL -> {}
            GLOBE -> if (!globeLong) listener?.onGlobe(false)
            GEAR -> { menuRight = true; menuFromHold = false; menuOpen = true }
            HUBBTN -> setHub(!hubOpen)
            CLIPBTN -> {
                if (page == Page.CLIP) setPage(Page.LETTERS)
                else {
                    barSwitch { closeOtherTools(CLIPBTN) }
                    clipScroll = 0f; listener?.onClipOpen(); setPage(Page.CLIP)
                }
            }
            CLIPCLEAR -> listener?.onClipClear()
            MIC -> { barSwitch { closeOtherTools(MIC) }; listener?.onMic() }
            QRBTN -> {
                barSwitch { closeOtherTools(QRBTN) }
                listener?.onQr()
            }
            LOANBTN -> {
                barSwitch { closeOtherTools(LOANBTN) }
                loan.open = true; pressed.clear()
            }
            TRANS -> {
                val on = !trOn
                barSwitch {
                    if (on) closeOtherTools(TRANS)
                    setTrOn(on); listener?.onTrToggle(on)
                }
            }
            GMBTN -> {
                val on = !gmOn
                barSwitch {
                    if (on) closeOtherTools(GMBTN)
                    setGmOn(on); listener?.onGmToggle(on)
                }
            }
            GMASK -> listener?.onGmAsk(query().trim())
            GMENG -> { gmEngine = (gmEngine + 1) % 4; listener?.onGmEngine(gmEngine) }
            in (GMSUG0 - 4)..GMSUG0 -> gmSug.getOrNull(GMSUG0 - k.code)?.let { sg -> queryDone = sg; queryEng.reset(); listener?.onGmAsk(sg) }
            TRLANG -> trMenuOpen = true
            TRRES -> if (!gmOn && !trResLong && trStatus == 2) listener?.onTrApply(false)
            TRCLOSE -> barSwitch { if (gmOn) { setGmOn(false); listener?.onGmToggle(false) } else { setTrOn(false); listener?.onTrToggle(false) } }
            QUICK -> quickItem?.let { q -> if (q.id != 0L) { setQuick(null); listener?.onClipPaste(q.id) } } // id 0 = nút chờ, chưa dán được
            QUICKX -> { setQuick(null); listener?.onQuickDismiss() }
            QRSHOT -> { setQrShot(false); barSwitch { closeOtherTools(QRBTN) }; listener?.onQrShot() }
            QRSHOTX -> { setQrShot(false); listener?.onQrShotDismiss() }
            SHIFT -> {
                val now = SystemClock.uptimeMillis()
                shift = when {
                    shift == 1 && now - lastShiftTap < 300 -> 2
                    shift == 0 -> 1
                    else -> 0
                }
                lastShiftTap = now
            }
            NUM -> setPage(Page.NUMBERS)
            ABC -> setPage(Page.LETTERS)
            SYM -> setPage(Page.SYMBOLS)
            EMOJI -> setPage(Page.EMOJI)
            SPACE -> { if (spaceSwiped) spaceSwiped = false else if (trackpad) trackpad = false else listener?.onSpace() }
            ENTER -> listener?.onEnter()
            else -> {
                val ch = k.code.toChar()
                val out = if (page == Page.LETTERS && shift > 0) ch.uppercaseChar() else ch
                listener?.onChar(out)
                if (shift == 1) shift = 0
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        return try { handleTouch(e) } catch (ex: Exception) { abortTouches(); invalidate(); true }
    }

    private fun handleTouch(e: MotionEvent): Boolean {
        if (loan.open) {
            val i = e.actionIndex
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> { loan.press(e.getX(i), e.getY(i)); feedback(0) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    pressed.clear()
                    loan.release(e.getX(i), e.getY(i))?.let { listener?.onText(it) }
                }
                MotionEvent.ACTION_MOVE -> loan.move(e.getY(0))
                MotionEvent.ACTION_CANCEL -> { pressed.clear(); loan.cancel() }
            }
            invalidate()
            return true
        }
        if (packMenuOpen) {
            when (e.actionMasked) {
                MotionEvent.ACTION_UP -> {
                    pressed.clear()
                    // nhấc tay tại chỗ sau khi giữ: để menu mở; trượt lên một mục rồi thả: chọn luôn
                    val still = packFromHold && abs(e.x - packDownX) < 16 * dp && abs(e.y - packDownY) < 16 * dp
                    val i = if (still) -1 else packHit(e.x, e.y)
                    if (i >= 0) { feedback(0); setPack(i) }
                    packMenuOpen = packFromHold && i < 0
                    packFromHold = false
                    invalidate()
                }
                MotionEvent.ACTION_CANCEL -> { pressed.clear(); packMenuOpen = false; packFromHold = false; invalidate() }
            }
            return true
        }
        if (trFull.isNotEmpty()) {
            if (e.actionMasked == MotionEvent.ACTION_UP) { trFull = ""; pressed.clear(); invalidate() }
            return true
        }
        if (trMenuOpen) {
            when (e.actionMasked) {
                MotionEvent.ACTION_UP -> {
                    pressed.clear()
                    val i = trHit(e.x, e.y)
                    trMenuOpen = false
                    if (i in 0..2) {
                        feedback(0)
                        listener?.onTrMode(i)
                        trMenuOpen = true   // giữ bảng mở để chọn tiếp ngôn ngữ
                    } else if (i >= 3) {
                        feedback(0)
                        listener?.onTrLang(trCodes()[i - 3])
                    }
                    invalidate()
                }
                MotionEvent.ACTION_CANCEL -> { pressed.clear(); trMenuOpen = false; invalidate() }
            }
            return true
        }
        if (menuOpen) {
            when (e.actionMasked) {
                MotionEvent.ACTION_UP -> {
                    pressed.clear(); handler.removeCallbacks(globeHold)
                    val i = menuHit(e.x, e.y)
                    if (i == 8) {
                        // hàng "Nâng bàn phím": nút ▼ (hạ) bên trái, ▲ (nâng) bên phải
                        val mr = menuRect()
                        val right = mr.right - 12 * dp
                        if (e.x >= right - 74 * dp) {
                            feedback(0)
                            changeLift(if (e.x >= right - 34 * dp - 3 * dp) 10 else -10)
                        }
                    } else if (i == 9) {
                        feedback(0); setOneHand((oneHand + 1) % 3)
                    } else if (i >= 0) {
                        feedback(0)
                        if (i in 1..4 || i == 6) { listener?.onMenu(i); invalidate() }
                        else { closeMenu(); listener?.onMenu(i) }
                    } else if (menuFromHold) menuFromHold = false
                    else closeMenu()
                    invalidate()
                }
                MotionEvent.ACTION_CANCEL -> { pressed.clear(); closeMenu() }
            }
            return true
        }
        if (listening) {
            // đang ghi âm / tạm dừng: chỉ nút giữa (tạm dừng, nói tiếp) và nút X mới có tác dụng
            if (e.actionMasked == MotionEvent.ACTION_DOWN && e.y >= toolH) {
                voiceTouch = true; voiceHit = voiceHitAt(e.x, e.y); voiceDownX = e.x; voiceDownY = e.y; return true
            }
            if (voiceTouch) {
                if (e.actionMasked == MotionEvent.ACTION_UP) {
                    voiceTouch = false
                    val dy = e.y - voiceDownY; val dx = e.x - voiceDownX
                    if (dy > 48 * dp && dy > abs(dx) * 1.3f) {   // vuốt xuống ở bất kỳ đâu: giữ chữ đã nhận, về bàn phím chữ
                        feedback(0); listener?.onVoiceClose(); invalidate(); return true
                    }
                    val h = voiceHitAt(e.x, e.y)
                    if (h != 0 && h == voiceHit) {
                        feedback(0)
                        if (h == 2 || h == 5) listener?.onVoiceClose() // X và Sửa: giữ chữ, về bàn phím
                        else if (h == 3) listener?.onVoiceSend()
                        else if (h == 4) listener?.onVoiceClear()
                        else if (voicePaused) listener?.onVoiceResume()
                        else if (voiceState != 3) listener?.onVoicePause()
                    }
                } else if (e.actionMasked == MotionEvent.ACTION_CANCEL) voiceTouch = false
                return true
            }
        }
        if (page == Page.CLIP) {
            if (e.actionMasked == MotionEvent.ACTION_DOWN && e.y >= gridTop() && e.y < gridBottom()) {
                gridTouch = true; clipDrag = false; clipLongFired = false
                clipDownX = e.x; clipDownY = e.y; clipStartScroll = clipScroll
                handler.postDelayed(clipLong, 450)
                return true
            }
            if (gridTouch) {
                when (e.actionMasked) {
                    MotionEvent.ACTION_MOVE -> {
                        val dy = e.y - clipDownY
                        if (!clipDrag && abs(dy) > 8 * dp) { clipDrag = true; handler.removeCallbacks(clipLong) }
                        if (clipDrag) { clipScroll = (clipStartScroll - dy).coerceIn(0f, maxClipScroll()); invalidate() }
                    }
                    MotionEvent.ACTION_UP -> {
                        handler.removeCallbacks(clipLong)
                        if (!clipDrag && !clipLongFired) tapClip(e.x, e.y)
                        gridTouch = false
                    }
                    MotionEvent.ACTION_CANCEL -> { handler.removeCallbacks(clipLong); gridTouch = false }
                }
                return true
            }
        }
        if (page == Page.EMOJI) {
            if (e.actionMasked == MotionEvent.ACTION_DOWN && e.y >= gridTop() && e.y < gridBottom()) {
                gridTouch = true
                // đang trôi theo đà: chạm vào là giữ lại ngay, và cú chạm đó không tính là chọn emoji
                emoDrag = !emoScroller.isFinished
                stopEmoFling()
                emoVel?.recycle(); emoVel = VelocityTracker.obtain(); emoVel?.addMovement(e)
                emoDownX = e.x; emoStartScroll = emoScroll
                return true
            }
            if (gridTouch) {
                emoVel?.addMovement(e)
                when (e.actionMasked) {
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.x - emoDownX
                        if (!emoDrag) {
                            if (abs(dx) > 8 * dp) {
                                // bắt đầu vuốt: tính lại mốc từ đây để lưới không nhảy một đoạn 8dp
                                emoDrag = true; emoDownX = e.x; emoStartScroll = emoScroll
                                parent?.requestDisallowInterceptTouchEvent(true)
                            }
                        } else {
                            emoScroll = (emoStartScroll - dx).coerceIn(0f, maxEmoScroll()); invalidate()
                        }
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!emoDrag) tapEmoji(e.x, e.y) else flingEmoji()
                        endEmoTouch()
                    }
                    MotionEvent.ACTION_CANCEL -> endEmoTouch()
                }
                return true
            }
        }
        if (emoSearch && searchBarTouch(e)) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex
                lastX = e.getX(i); lastY = e.getY(i)
                val pid = e.getPointerId(i) and 15
                sx[pid] = lastX; sy[pid] = lastY
                var k = keyAt(e.getX(i), e.getY(i))
                flickFrom.remove(e.getPointerId(i))
                val now = SystemClock.uptimeMillis()
                // chạm lướt: ngón/bàn tay thứ 2 chạm xuống trong <35ms và rất gần ngón đang bấm = chạm nhầm, bỏ qua
                if (touchAssist && k != null && e.actionMasked == MotionEvent.ACTION_POINTER_DOWN && now - ghostT < 35 &&
                    abs(lastX - ghostX) < 70 * dp && abs(lastY - ghostY) < 50 * dp && k.code > 0) k = null
                ghostT = now; ghostX = lastX; ghostY = lastY
                if (k != null) { pressed[e.getPointerId(i)] = k; flickFrom[e.getPointerId(i)] = k; down(k) }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                val id = e.getPointerId(i)
                val old = pressed[id] ?: continue
                lastX = e.getX(i); lastY = e.getY(i)
                if (suffixOpen && old === suffixKey) {
                    // trượt ngang để chọn đuôi; thả tay là chèn
                    suffixSel = ((lastX - suffixRect.left - 6 * dp) / suffixItemW).toInt().coerceIn(0, suffixes.size - 1)
                    continue
                }
                val pid = id and 15
                if (old === swipeSink) {
                    // cú vuốt trái đang chạy: mỗi đoạn 40dp xoá thêm một từ
                    if (swipeWords > 0) {
                        val want = 1 + ((sx[pid] - lastX - 36 * dp) / (40 * dp)).toInt()
                        while (swipeWords < want) { listener?.onDeleteWord(false); swipeWords++; feedback(DEL) }
                    }
                    continue
                }
                if (tryFlick(id, lastX, lastY)) continue
                // đang vuốt lên từ phím có từ: giữ nguyên phím, chưa nhảy sang hàng trên
                val from = flickFrom[id]
                if (from === old && flickWord(old) != null && !altActive) {
                    val up = sy[pid] - lastY
                    if (up > 8 * dp && up > abs(lastX - sx[pid]) * 1.2f) continue
                }
                if (old.code == DEL && !trackpad && !altActive && !emoSearch && !gmOn && delWords == 0) {
                    // vuốt lên trên phím xoá = đổi giao diện bàn phím vòng tròn: Sáng, Tối, Auto
                    val up = sy[pid] - lastY
                    if (up > 24 * dp && up > abs(lastX - sx[pid]) * 1.5f) {
                        cancelHold(old)
                        pressed[id] = swipeSink; swipeWords = 0
                        listener?.onDelCancel()
                        cycleTheme()
                        continue
                    }
                }
                if (old.code == SHIFT && !trackpad && !altActive && !emoSearch && !gmOn && page == Page.LETTERS) {
                    // vuốt lên trên phím Shift = bật caps lock ngay (chạm Shift lần nữa để về bình thường)
                    val up = sy[pid] - lastY
                    if (up > 16 * dp && up > abs(lastX - sx[pid]) * 1.5f) {
                        cancelHold(old)
                        pressed[id] = swipeSink; swipeWords = 0
                        if (shift != 2) { shift = 2; feedback(SHIFT); invalidate() }
                        lastShiftTap = 0L
                        continue
                    }
                }
                if (!trackpad && !altActive && !emoSearch && !gmOn && swipeKey(old)) {
                    val dx = sx[pid] - lastX            // > 0: vuốt sang trái
                    val dy = lastY - sy[pid]            // > 0: vuốt xuống
                    val leftOk = swipeDel && old.code != DEL && !(old.code == SPACE && swipeOn())
                    if (leftOk && dx > 36 * dp && dx > abs(dy) * 1.5f) {
                        // vuốt trái từ bất kỳ phím nào = xoá chữ, giống vuốt trên phím xoá
                        cancelHold(old); if (altKey === old) altKey = null
                        popStart.remove(old); popGone.removeAll { it.key === old }
                        pressed[id] = swipeSink
                        feedback(DEL)
                        listener?.onDelStart(); listener?.onDelete()
                        swipeWords = 0
                        val want = 1 + ((dx - 36 * dp) / (40 * dp)).toInt()
                        while (swipeWords < want) { listener?.onDeleteWord(swipeWords == 0); swipeWords++ }
                        continue
                    }
                    if (swipeDown && dy > 64 * dp && dy > abs(dx) * 1.5f) {
                        // vuốt xuống từ bất kỳ phím nào = hạ bàn phím
                        cancelHold(old); if (altKey === old) altKey = null
                        popStart.remove(old); popGone.removeAll { it.key === old }
                        pressed[id] = swipeSink; swipeWords = 0
                        if (haptic) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        listener?.onHide()
                        continue
                    }
                }
                if (old.code == DEL && swipeDel && !emoSearch && !gmOn) {
                    // vuốt sang trái: mỗi đoạn 40dp xoá thêm một từ
                    val dist = delDownX - lastX
                    if (dist > 28 * dp) {
                        handler.removeCallbacks(repeater)
                        val want = 1 + ((dist - 28 * dp) / (40 * dp)).toInt()
                        while (delWords < want) {
                            listener?.onDeleteWord(delWords == 0); delWords++
                            feedback(DEL)
                        }
                        continue
                    }
                    if (delWords > 0) continue
                }
                if (trackpad && old.code == SPACE) {
                    val step = 10 * dp
                    val n = ((lastX - trackX) / step).toInt()
                    if (n != 0) { listener?.onCursor(n); trackX += n * step }
                    continue
                }
                if (old.code == SPACE && swipeOn()) {
                    // vuốt ngang trên phím cách để đổi ngôn ngữ
                    if (!spaceSwiped && abs(lastX - spaceDownX) > 40 * dp) {
                        spaceSwiped = true
                        handler.removeCallbacks(trackStart)
                        if (haptic) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        listener?.onGlobe(false)
                    }
                    continue
                }
                val nk = keyAt(e.getX(i), e.getY(i))
                if (old.code == DEL && swipeDel && lastX < delDownX && !emoSearch && !gmOn) continue
                if (altActive && old === altKey) continue
                if (nk != null && nk !== old && touchAssist && (old.code > 0 || smallSide(old)) && (nk.code > 0 || smallSide(nk)) && stillOnKey(old, lastX, lastY)) continue
                if (nk != null && nk !== old) { cancelHold(old); if (altKey === old) altKey = null; pressed[id] = nk; flickFrom.remove(id) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val ai = e.actionIndex
                val aid = e.getPointerId(ai)
                tryFlick(aid, e.getX(ai), e.getY(ai)) // vuốt rất nhanh: có thể chỉ thấy ở lúc nhấc tay
                flickFrom.remove(aid)
                val k = pressed.remove(aid)
                if (k === swipeSink) swipeWords = 0
                else if (k != null) up(k)
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(repeater); handler.removeCallbacks(globeHold)
                handler.removeCallbacks(trackStart); handler.removeCallbacks(trResHold); handler.removeCallbacks(suffixHold)
                handler.removeCallbacks(emojiHold)
                handler.removeCallbacks(altHold); altKey = null; altActive = false
                suffixOpen = false; suffixKey = null; pressed.clear(); flickFrom.clear(); trackpad = false
            }
        }
        invalidate()
        return true
    }

    companion object {
        const val SHIFT = -1; const val DEL = -2; const val NUM = -3; const val ABC = -4
        const val SYM = -5; const val GLOBE = -6; const val ENTER = -7
        const val SUG0 = -8      // -8, -9, -10: ba ô gợi ý
        const val EMOJI = -11
        const val GEAR = -12
        const val CLIPBTN = -13
        const val CLIPCLEAR = -14
        const val MIC = -15
        const val TRANS = -17
        const val TRLANG = -18
        const val TRRES = -19
        const val TRCLOSE = -30
        const val QUICK = -31
        const val QUICKX = -32
        const val QRSHOT = -53; const val QRSHOTX = -54
        const val CAT0 = -20     // -20 ... -27: nhóm emoji, -28: thường dùng
        const val RECENT = 8     // chỉ số nhóm "thường dùng" (nằm ngoài danh sách emoji gốc)
        const val UNDO = -33; const val ONESIDE = -34; const val ONEFULL = -35; const val EMOFIND = -36
        const val LOANBTN = -37
        const val GMBTN = -41; const val GMASK = -42; const val GMENG = -43; const val GMSUG0 = -44   // -44 ... -48: gợi ý tìm kiếm
        const val SWIPESINK = -50
        const val QRBTN = -52
        const val HUBBTN = -55   // nút ⊞ gom tiện ích
        const val MICKEY = -51   // phím micro ở hàng dưới
        const val SPACE = 32
    }
}

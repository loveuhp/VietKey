package com.vikey.keyboard

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.ModelDownloadListener
import android.speech.RecognitionService
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/** Các nguồn chuyển giọng nói thành chữ có trên máy. */
object VoiceSources {
    const val DEFAULT = "default"
    const val OFFLINE = "offline"

    class Source(val id: String, val name: String)

    private fun onDeviceAvailable(ctx: Context) =
        Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)

    fun list(ctx: Context): List<Source> {
        val out = arrayListOf(Source(DEFAULT, "Mặc định của máy"))
        if (onDeviceAvailable(ctx)) out.add(Source(OFFLINE, "Google ngoại tuyến (trên máy)"))
        val pm = ctx.packageManager
        for (r in pm.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)) {
            val si = r.serviceInfo ?: continue
            val app = si.applicationInfo.loadLabel(pm).toString()
            val name = when (si.packageName) {
                "com.google.android.googlequicksearchbox" -> "Google (ứng dụng Google)"
                "com.google.android.tts" -> "Google (Speech Services)"
                else -> app
            }
            out.add(Source(ComponentName(si.packageName, si.name).flattenToString(), name))
        }
        return out
    }

    /** Nguồn đã chọn; nếu ứng dụng đó đã bị gỡ thì quay về mặc định. */
    fun selected(ctx: Context): String {
        val id = ctx.getSharedPreferences("vikey", Context.MODE_PRIVATE).getString("voiceSrc", DEFAULT) ?: DEFAULT
        return if (list(ctx).any { it.id == id }) id else DEFAULT
    }

    fun nameOf(ctx: Context, id: String): String = list(ctx).firstOrNull { it.id == id }?.name ?: "Mặc định của máy"

    fun create(ctx: Context, id: String): SpeechRecognizer {
        if (id == OFFLINE && Build.VERSION.SDK_INT >= 31) return SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        val cn = if (id == DEFAULT || id == OFFLINE) null else ComponentName.unflattenFromString(id)
        return if (cn != null) SpeechRecognizer.createSpeechRecognizer(ctx, cn) else SpeechRecognizer.createSpeechRecognizer(ctx)
    }

    /**
     * Tải gói ngôn ngữ cho bộ nhận diện trên máy (Android 13+). Gọi trên luồng chính.
     * [fallback] được gọi khi máy không hỗ trợ tải từ trong app.
     */
    fun download(ctx: Context, tag: String, status: (String) -> Unit, fallback: () -> Unit) {
        if (Build.VERSION.SDK_INT < 33 || !onDeviceAvailable(ctx)) {
            status("Tải trong cài đặt máy"); fallback(); return
        }
        val sr = SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, tag)
        status("Đang kiểm tra…")
        fun same(l: List<String>) = l.any { it.equals(tag, true) || it.equals(tag.substringBefore('-'), true) }
        sr.checkRecognitionSupport(intent, ctx.mainExecutor, object : RecognitionSupportCallback {
            override fun onSupportResult(s: RecognitionSupport) {
                when {
                    same(s.installedOnDeviceLanguages) -> { status("Đã có sẵn"); sr.destroy() }
                    same(s.pendingOnDeviceLanguages) -> { status("Đang chờ tải"); sr.destroy() }
                    !same(s.supportedOnDeviceLanguages) -> { status("Máy chưa hỗ trợ tiếng này"); sr.destroy(); fallback() }
                    Build.VERSION.SDK_INT >= 34 -> {
                        status("Đang tải…")
                        sr.triggerModelDownload(intent, ctx.mainExecutor, object : ModelDownloadListener {
                            override fun onProgress(completedPercent: Int) { status("Đang tải $completedPercent%") }
                            override fun onSuccess() { status("Đã tải xong"); sr.destroy() }
                            override fun onScheduled() { status("Đã xếp lịch tải"); sr.destroy() }
                            override fun onError(error: Int) { status("Tải lỗi (mã $error)"); sr.destroy(); fallback() }
                        })
                    }
                    else -> {
                        sr.triggerModelDownload(intent); status("Đã yêu cầu tải")
                        // chờ yêu cầu được gửi đi rồi mới giải phóng
                        android.os.Handler(ctx.mainLooper).postDelayed({ sr.destroy() }, 5000)
                    }
                }
            }
            override fun onError(error: Int) { status("Không kiểm tra được"); sr.destroy(); fallback() }
        })
    }
}

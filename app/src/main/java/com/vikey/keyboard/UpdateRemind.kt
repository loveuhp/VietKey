package com.vikey.keyboard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Nhắc cập nhật: một công việc nền định kỳ (JobScheduler, không cần thư viện ngoài) hỏi GitHub Releases;
 * có bản mới hơn bản đang cài thì hiện một thông báo, chạm vào mở màn Cài đặt ở mục Cập nhật.
 * Mỗi bản mới chỉ nhắc một lần (nhớ build đã nhắc), không làm phiền liên tục.
 * Bật/tắt bằng khoá "updRemind" (mặc định bật) trong SharedPreferences "vikey".
 */
object UpdateRemind {
    const val PREF = "updRemind"
    const val EXTRA_FROM_NOTIF = "fromUpdateNotif"
    private const val JOB_ID = 6701
    private const val NOTIF_ID = 6701
    private const val CHANNEL = "vikey_update"
    private const val REMINDED = "updRemindedBuild"
    private const val PERIOD_MS = 6L * 60 * 60 * 1000   // 6 giờ / lần

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("vikey", Context.MODE_PRIVATE)

    fun enabled(ctx: Context) = prefs(ctx).getBoolean(PREF, true)

    /** Đặt lịch nếu đang bật (chưa có lịch thì mới tạo, để không làm lệch chu kỳ), huỷ lịch nếu đang tắt. */
    fun schedule(ctx: Context) {
        val js = ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (!enabled(ctx)) { js.cancel(JOB_ID); return }
        if (js.getPendingJob(JOB_ID) != null) return
        val job = JobInfo.Builder(JOB_ID, ComponentName(ctx, UpdateJobService::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .setPeriodic(PERIOD_MS)
            .build()
        try { js.schedule(job) } catch (e: Exception) { /* máy hạn chế nền: bỏ qua, vẫn kiểm tra được khi mở app */ }
    }

    fun cancelNotification(ctx: Context) {
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(NOTIF_ID)
    }

    fun hasNotifPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Chạy trong luồng nền. Trả true nếu đã kiểm tra được (kể cả khi không có bản mới). */
    fun checkNow(ctx: Context): Boolean {
        if (!enabled(ctx)) return true
        return try {
            val p = prefs(ctx)
            val repo = p.getString("updRepo", MainActivity.DEFAULT_REPO) ?: MainActivity.DEFAULT_REPO
            val token = p.getString("updToken", "") ?: ""
            val cur = Updater.currentBuild(ctx)
            val info = Updater.fetchLatest(repo, token, cur)
            if (info.build > cur && info.build > p.getInt(REMINDED, 0)) {
                if (notifyNew(ctx, info)) p.edit().putInt(REMINDED, info.build).apply()
            }
            true
        } catch (e: Exception) { false }
    }

    private fun notifyNew(ctx: Context, info: Updater.Info): Boolean {
        if (!hasNotifPermission(ctx)) return false
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        if (!nm.areNotificationsEnabled()) return false
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Nhắc cập nhật VietKey", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Báo khi có bản VietKey mới" }
        )
        val open = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_FROM_NOTIF, true)
        val pi = PendingIntent.getActivity(ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // dòng đầu của ghi chú (bỏ dấu đầu dòng) làm nội dung xem nhanh
        val first = info.notes.lines().map { it.trim().removePrefix("•").trim() }
            .firstOrNull { it.isNotEmpty() && !it.startsWith("Build ") } ?: "Chạm để xem thay đổi và cập nhật."
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle("VietKey có bản mới (build ${info.build})")
            .setContentText(first)
            .setStyle(Notification.BigTextStyle().bigText(first + "\n\nChạm để mở mục Cập nhật."))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID, n)
        return true
    }
}

class UpdateJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = applicationContext
        Thread {
            UpdateRemind.checkNow(app)
            jobFinished(params, false)
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}

/** Đặt lại lịch sau khi khởi động máy hoặc sau khi app được cập nhật (cập nhật app xoá lịch cũ). */
class UpdateBootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val a = intent.action
        if (a == Intent.ACTION_BOOT_COMPLETED || a == Intent.ACTION_MY_PACKAGE_REPLACED) {
            UpdateRemind.schedule(ctx)
            UpdateRemind.cancelNotification(ctx)
        }
    }
}

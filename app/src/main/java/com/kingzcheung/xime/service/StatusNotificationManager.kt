package com.kingzcheung.xime.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.kingzcheung.xime.MainActivity
import com.kingzcheung.xime.R

/**
 * 系统状态栏常驻通知：在通知栏顶部常驻一个通知，下拉可见
 * 当前输入方案名 / 中英模式 / Alt 锁定 三项状态。
 *
 * 说明：Android 系统状态栏图标区域只能显示单色小图标，正文文字需下拉通知栏查看，
 * 这是系统限制，输入法无法绕过。
 */
class StatusNotificationManager(private val context: Context) {

    companion object {
        private const val TAG = "StatusNotificationManager"
        /** v9.9：换新通道 ID（v4）——旧通道可能已被系统/用户降为静默，
         * 新通道重新以 IMPORTANCE_HIGH 创建（重要性按通道而非按通知判定）。 */
        private const val CHANNEL_ID = "xime_status_bar_v4"
        private const val CHANNEL_NAME = "输入法状态栏"
        private const val NOTIFICATION_ID = 0x58494D45 // "XIME"
        /** 前台服务通知（v9.8：startForeground 用，与普通通知同 ID 承接） */
        const val FG_NOTIFICATION_ID = 0x58494D45
        /** Alt 状态第二通知（独立 ID，让状态栏多出一个 Alt 小图标）。 */
        private const val ALT_NOTIFICATION_ID = 0x58494C41 // "XILA"
    }

    /** 当前 Alt 图标是否已显示（去重，避免重复 notify）。 */
    private var altShown = false

    private val notificationManager: NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private var channelCreated = false

    private fun ensureChannel() {
        if (channelCreated) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH, // v9.9：v4 新通道，确保未被降级
            ).apply {
                description = "显示当前输入法方案、中英文与 Alt 锁定状态"
                setShowBadge(false)
                enableVibration(false)
                enableLights(false)
                setSound(null, null) // 静音：响铃震动弹窗全关，仅状态栏图标+下拉可见
                setBypassDnd(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
        channelCreated = true
    }

    /** 构建状态文本，如「五笔86 · 中 · ALT○」。 */
    private fun buildStatusText(
        schemaName: String,
        isAsciiMode: Boolean,
        hwAltLocked: Boolean,
    ): String {
        val scheme = schemaName.ifBlank { "—" }
        val lang = if (isAsciiMode) "英" else "中"
        val alt = if (hwAltLocked) "ALT●" else "ALT○"
        return "$scheme · $lang · $alt"
    }

    /**
     * 刷新常驻通知。uiState 每次变化时调用。
     * v9.9：小图标换纯白单色 ic_status_ime；priority 升 HIGH；
     * 新增「诊断日志」action，免 adb 直接把诊断日志分享到微信。
     */
    fun update(
        schemaName: String,
        isAsciiMode: Boolean,
        hwAltLocked: Boolean,
    ) {
        ensureChannel()

        val title = "莓码输入法"
        val text = buildStatusText(schemaName, isAsciiMode, hwAltLocked)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val sharePI = PendingIntent.getActivity(
            context,
            1,
            Intent(context, LogShareActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_status_ime)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)              // 常驻，不可滑动清除
            .setShowWhen(false)
            .setOnlyAlertOnce(true)        // 更新时不重复提醒
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .addAction(0, "诊断日志", sharePI)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        try {
            if (hasNotificationPermission()) {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            }
        } catch (e: SecurityException) {
            // 未授予通知权限，静默跳过
        }
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return androidx.core.content.ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    /** 服务销毁时移除常驻通知。 */
    fun cancel() {
        try {
            notificationManager.cancel(NOTIFICATION_ID)
            notificationManager.cancel(ALT_NOTIFICATION_ID)
        } catch (_: Exception) {
            // ignore
        }
    }

    /**
     * 状态栏 Alt 图标：物理 Alt 按下/锁定时发第二个常驻通知（单色小图标 "A"），
     * 松开且未锁定时取消。与输入法主图标并存。
     */
    fun setAltPressed(pressed: Boolean) {
        if (pressed == altShown) return
        altShown = pressed
        ensureChannel()
        if (!pressed) {
            try {
                NotificationManagerCompat.from(context).cancel(ALT_NOTIFICATION_ID)
            } catch (_: Exception) {
            }
            return
        }
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_status_alt)
            .setContentTitle("Alt")
            .setContentText("ALT 已按下")
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
        try {
            if (hasNotificationPermission()) {
                NotificationManagerCompat.from(context).notify(ALT_NOTIFICATION_ID, notification)
            }
        } catch (_: SecurityException) {
        }
    }

    /**
     * v9.8：构造用于 startForeground 的前台服务通知（inputMethod 类型）。
     * Android 15 下普通 notify() 的 IME 通知可能被系统抑制（不在状态栏显示图标），
     * 前台服务通知系统保证显示。返回 null 表示无通知权限。
     * 注意：内容与常驻状态通知一致，共用同一 ID，避免状态栏出现两个主图标。
     */
    fun buildForeground(
        schemaName: String? = null,
        isAsciiMode: Boolean = false,
        hwAltLocked: Boolean = false,
    ): android.app.Notification? {
        if (!hasNotificationPermission()) return null
        ensureChannel()
        val title = "莓码输入法"
        val text = if (schemaName != null) buildStatusText(schemaName, isAsciiMode, hwAltLocked)
        else "输入法运行中"
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val sharePI = PendingIntent.getActivity(
            context, 1, Intent(context, LogShareActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_status_ime)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .addAction(0, "诊断日志", sharePI)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
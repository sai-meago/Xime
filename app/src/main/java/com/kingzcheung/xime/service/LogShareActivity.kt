package com.kingzcheung.xime.service

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.kingzcheung.xime.util.FileLogger

/**
 * 诊断日志分享入口（v9.9），由常驻通知上的「诊断日志」按钮拉起。
 *
 * 用途：状态栏图标 / 光标竖线两个问题都不依赖 adb——用户点通知上的
 * 「诊断日志」按钮，自动把最近日志中与前台服务、光标锚点（HWAnchor）
 * 相关的行聚合成文本并弹出系统分享面板，可直接分享到微信发给开发者，
 * 免去连电脑跑 adb logcat 的门槛。
 */
class LogShareActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val keywords = listOf(
            "HWAnchor", "startForeground", "StatusNotification",
            "FGS:", "LogShare", "cursorCalib",
        )
        val sb = StringBuilder()
        var matchedTotal = 0
        val files = FileLogger.getAllLogFiles()
            .sortedByDescending { it.lastModified() }
            .take(2) // 最近的两个日志文件足够
        for (f in files) {
            try {
                val lines = f.useLines { seq -> seq.toList() }
                val matched = lines.filter { l -> keywords.any { l.contains(it) } }
                matchedTotal += matched.size
                if (matched.isNotEmpty()) {
                    sb.append("=== ${f.name}（相关 ${matched.size} 条）===\n")
                    sb.append(matched.takeLast(60).joinToString("\n"))
                    sb.append("\n\n")
                }
            } catch (_: Exception) {
                // 单文件读取失败跳过，继续尝试下一个
            }
        }
        if (matchedTotal == 0) {
            sb.append("（未捕获到相关日志。请先切到莓码输入法、点一下任意输入框，再回来点「诊断日志」）")
        }
        val ver = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: ""
        } catch (_: Exception) { "" }
        val text = "莓码输入法 $ver 诊断日志（状态栏图标/光标）：\n\n$sb"
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            startActivity(Intent.createChooser(send, "分享诊断日志"))
        } catch (_: Exception) {
            // 分享失败静默
        }
        finish()
    }
}

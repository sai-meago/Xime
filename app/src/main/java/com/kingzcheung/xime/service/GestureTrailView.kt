package com.kingzcheung.xime.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.DecelerateInterpolator

/**
 * v9.22 键盘手势透明光效层（参考 Key2 自带键盘：只在底部浮一层半透明柔光）。
 *
 * 叠加在 IME 的 inputArea 上（底部对齐、不消费触摸、纯绘制），由
 * [XimeInputMethodService.onGenericMotionEvent] 喂入触摸板归一化坐标：
 * - 上滑选字：[showSelect] 候选列柔光 + 升起光柱 + 顶部光晕
 * - 左滑拂除：[showWipe] 白芯光带 + 淡红晕（从手指位置向拖尾方向延伸）
 * - 右滑撤销：[showUndo] 白芯光带 + 淡绿晕
 * - 光标模式：[showCursor] 底部淡蓝光条 + 左右箭头
 *
 * 抬手后 [fadeOut] 约 300ms 渐隐。颜色均为低 alpha，不遮挡候选与内容。
 */
class GestureTrailView(context: Context) : View(context) {

    enum class Mode { NONE, SELECT, WIPE, UNDO, CURSOR }

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density

    private var mode = Mode.NONE
    /** 手指横向位置（0..1 屏宽比例）。 */
    private var xRatio = 0.5f
    /** 纵向进度（0..1，上滑光柱高度）。 */
    private var progress = 0f
    /** 光带起点横向比例（0..1）。 */
    private var startRatio = 0.5f
    /** 光带方向：1=向右（撤销），-1=向左（拂除）。 */
    private var dir = -1
    /** 整体透明度（1=显示，0=完全透明）。改名 fadeAlpha 避免遮蔽 View.alpha。 */
    private var fadeAlpha = 0f
    private var fadeAnim: ValueAnimator? = null
    /** 底部系统导航栏高度（px）。光效不能画到导航栏底下，否则在最底部看不见。 */
    private var bottomInsetPx = 0f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        setWillNotDraw(false)
    }

    // ===== 外部喂入接口（主线程调用） =====

    fun setBottomInset(px: Float) {
        if (bottomInsetPx != px) {
            bottomInsetPx = px.coerceAtLeast(0f)
            invalidate()
        }
    }

    fun showSelect(xRatio: Float, progress: Float) {
        mode = Mode.SELECT
        this.xRatio = xRatio.coerceIn(0f, 1f)
        this.progress = progress.coerceIn(0f, 1f)
        revive()
    }

    fun showWipe(startRatio: Float, curRatio: Float) {
        mode = Mode.WIPE
        this.startRatio = startRatio.coerceIn(0f, 1f)
        this.xRatio = curRatio.coerceIn(0f, 1f)
        dir = if (curRatio >= startRatio) 1 else -1
        revive()
    }

    fun showUndo(startRatio: Float, curRatio: Float) {
        mode = Mode.UNDO
        this.startRatio = startRatio.coerceIn(0f, 1f)
        this.xRatio = curRatio.coerceIn(0f, 1f)
        dir = if (curRatio >= startRatio) 1 else -1
        revive()
    }

    fun showCursor(xRatio: Float) {
        mode = Mode.CURSOR
        this.xRatio = xRatio.coerceIn(0f, 1f)
        revive()
    }

    /** 抬手后渐隐（300ms）。 */
    fun fadeOut() {
        if (mode == Mode.NONE || fadeAlpha <= 0f) return
        fadeAnim?.cancel()
        fadeAnim = ValueAnimator.ofFloat(fadeAlpha, 0f).apply {
            duration = 300L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                fadeAlpha = it.animatedValue as Float
                invalidate()
                if (fadeAlpha <= 0.001f) {
                    mode = Mode.NONE
                    fadeAnim = null
                    invalidate()
                }
            }
            start()
        }
    }

    /** 立即清空（切换输入法/隐藏键盘时）。 */
    fun resetNow() {
        fadeAnim?.cancel()
        fadeAnim = null
        fadeAlpha = 0f
        mode = Mode.NONE
        invalidate()
    }

    private fun revive() {
        fadeAnim?.cancel()
        fadeAnim = null
        fadeAlpha = 1f
        invalidate()
    }

    // ===== 绘制 =====

    override fun onDraw(canvas: Canvas) {
        if (mode == Mode.NONE || fadeAlpha <= 0f) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        when (mode) {
            Mode.SELECT -> drawSelect(canvas, w, h)
            Mode.WIPE -> drawTrail(canvas, w, h, 0xFFFF7D7D.toInt())
            Mode.UNDO -> drawTrail(canvas, w, h, 0xFF7DD9A0.toInt())
            Mode.CURSOR -> drawCursor(canvas, w, h)
            Mode.NONE -> Unit
        }
    }

    /** 上滑选字：候选列柔光 + 竖直光柱 + 顶部光晕。 */
    private fun drawSelect(canvas: Canvas, w: Float, h: Float) {
        val cx = w * xRatio
        val bottom = (h - bottomInsetPx - dp(12f)).coerceAtLeast(dp(24f))
        val barH = dp(96f)
        val colW = dp(76f)
        val beamMax = dp(150f)
        val beamH = beamMax * (0.25f + 0.75f * progress)
        val beamTop = (bottom - beamH).coerceAtLeast(dp(8f))

        // 1) 候选列柔光（蓝色，浅色候选栏上也看得见）
        paint.shader = RadialGradient(
            cx, bottom, colW * 1.05f,
            intArrayOf(a(0x66, 0x6EC6FF), a(0x00, 0x6EC6FF)),
            null, Shader.TileMode.CLAMP
        )
        rect.set(cx - colW / 2f, bottom - barH, cx + colW / 2f, bottom)
        canvas.drawRect(rect, paint)

        // 1.5) 候选栏顶边高光条，强化“选中这一列”的反馈
        paint.shader = LinearGradient(
            cx - colW / 2f, 0f, cx + colW / 2f, 0f,
            intArrayOf(a(0x00, 0x8FD8FF), a(0xCC, 0x8FD8FF), a(0x00, 0x8FD8FF)),
            null, Shader.TileMode.CLAMP
        )
        rect.set(cx - colW / 2f, bottom - barH + dp(2f), cx + colW / 2f, bottom - barH + dp(7f))
        canvas.drawRoundRect(rect, dp(3f), dp(3f), paint)

        // 2) 竖直柔光柱（蓝晕 + 白芯，避免白底上看不见）
        paint.shader = LinearGradient(
            cx, bottom, cx, beamTop,
            intArrayOf(a(0xC8, 0x8FD8FF), a(0x00, 0x8FD8FF)),
            null, Shader.TileMode.CLAMP
        )
        rect.set(cx - dp(14f), beamTop, cx + dp(14f), bottom)
        canvas.drawRoundRect(rect, dp(10f), dp(10f), paint)
        paint.shader = LinearGradient(
            cx, bottom, cx, beamTop,
            intArrayOf(a(0xE6, 0xFFFFFF), a(0x00, 0xFFFFFF)),
            null, Shader.TileMode.CLAMP
        )
        rect.set(cx - dp(5f), beamTop, cx + dp(5f), bottom)
        canvas.drawRoundRect(rect, dp(4f), dp(4f), paint)

        // 3) 顶部光晕
        paint.shader = RadialGradient(
            cx, beamTop, dp(52f),
            intArrayOf(a(0x99, 0xB6E6FF), a(0x00, 0xB6E6FF)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, beamTop, dp(52f), paint)
        paint.shader = null
    }

    /** 拂除/撤销：白芯细光带 + 淡色柔晕 + 手指光点。 */
    private fun drawTrail(canvas: Canvas, w: Float, h: Float, tint: Int) {
        val startX = w * startRatio
        val curX = w * xRatio
        val left = minOf(startX, curX)
        val right = maxOf(startX, curX)
        if (right - left < dp(2f)) return
        val bandY = (h - bottomInsetPx - dp(40f)).coerceAtLeast(dp(24f))

        // 1) 大面积柔晕（低 alpha，模拟模糊）
        val tintR = (tint shr 16) and 0xFF
        val tintG = (tint shr 8) and 0xFF
        val tintB = tint and 0xFF
        paint.shader = LinearGradient(
            if (dir > 0) left else right, bandY,
            if (dir > 0) right else left, bandY,
            intArrayOf(argb(0x33, tintR, tintG, tintB), argb(0x00, tintR, tintG, tintB)),
            null, Shader.TileMode.CLAMP
        )
        rect.set(left - dp(14f), bandY - dp(18f), right + dp(14f), bandY + dp(18f))
        canvas.drawRoundRect(rect, dp(18f), dp(18f), paint)

        // 2) 白芯细光带（靠手指端最亮，向后渐隐）
        paint.shader = LinearGradient(
            if (dir > 0) left else right, bandY,
            if (dir > 0) right else left, bandY,
            intArrayOf(a(0xA6, 0xFFFFFF), a(0x0F, 0xFFFFFF)),
            null, Shader.TileMode.CLAMP
        )
        rect.set(left, bandY - dp(2f), right, bandY + dp(2f))
        canvas.drawRoundRect(rect, dp(2f), dp(2f), paint)

        // 3) 手指光点 + 光晕
        val dotX = curX
        paint.shader = RadialGradient(
            dotX, bandY, dp(40f),
            intArrayOf(argb(0x3D, tintR, tintG, tintB), argb(0x00, tintR, tintG, tintB)),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(dotX, bandY, dp(40f), paint)
        paint.shader = null
        paint.color = a(0xE0, 0xFFFFFF)
        canvas.drawCircle(dotX, bandY, dp(5f), paint)
        paint.color = 0
    }

    /** 光标模式：底部淡蓝光条 + 左右箭头。 */
    private fun drawCursor(canvas: Canvas, w: Float, h: Float) {
        val bandY = (h - bottomInsetPx - dp(38f)).coerceAtLeast(dp(24f))
        val cx = w * xRatio
        val half = w * 0.22f

        // 底部柔光灯带
        paint.shader = RadialGradient(
            cx, bandY, half,
            intArrayOf(a(0x24, 0x96B9FF), a(0x00, 0x96B9FF)),
            null, Shader.TileMode.CLAMP
        )
        rect.set(cx - half, bandY - dp(26f), cx + half, bandY + dp(26f))
        canvas.drawRect(rect, paint)

        // 细光条
        paint.shader = LinearGradient(
            cx - half, bandY, cx + half, bandY,
            intArrayOf(a(0x00, 0x96B9FF), a(0x8C, 0x96B9FF), a(0x00, 0x96B9FF)),
            null, Shader.TileMode.CLAMP
        )
        rect.set(cx - half, bandY - dp(1.5f), cx + half, bandY + dp(1.5f))
        canvas.drawRoundRect(rect, dp(1.5f), dp(1.5f), paint)
        paint.shader = null

        // 左右半透明箭头
        paint.color = a(0xBF, 0x9CC0FF)
        val arrowY = bandY - dp(16f)
        val aSize = dp(9f)
        val pad = dp(40f)
        // 左箭头
        path.reset()
        path.moveTo(pad - aSize, arrowY)
        path.lineTo(pad, arrowY - aSize * 0.8f)
        path.lineTo(pad, arrowY + aSize * 0.8f)
        path.close()
        canvas.drawPath(path, paint)
        // 右箭头
        path.reset()
        path.moveTo(w - pad + aSize, arrowY)
        path.lineTo(w - pad, arrowY - aSize * 0.8f)
        path.lineTo(w - pad, arrowY + aSize * 0.8f)
        path.close()
        canvas.drawPath(path, paint)
        paint.color = 0
    }

    /** 颜色按整体 alpha 缩放（0..0x?? 的 alpha 通道 × alpha）。 */
    private fun a(baseAlpha: Int, rgb: Int): Int {
        val av = (baseAlpha * fadeAlpha).toInt().coerceIn(0, 255)
        return (av shl 24) or (rgb and 0xFFFFFF)
    }

    private fun argb(baseAlpha: Int, r: Int, g: Int, b: Int): Int {
        val av = (baseAlpha * fadeAlpha).toInt().coerceIn(0, 255)
        return (av shl 24) or (r shl 16) or (g shl 8) or b
    }
}

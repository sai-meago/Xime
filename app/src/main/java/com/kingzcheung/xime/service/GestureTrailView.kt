package com.kingzcheung.xime.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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

    // ===== 上飞字（原版观感：选中的字从候选格往上飘一下再消失） =====
    private var flyText = ""
    /** 上飞起点的横向比例（候选格中心）。 */
    private var flyXRatio = 0.5f
    /** 上飞起点基线 Y（px）；<=0 时按视图高度自算。 */
    private var flyStartY = -1f
    /** 上飞位移（px）。 */
    private var flyRise = 0f
    /** 上飞字号（px）。 */
    private var flySize = 0f
    /** 上飞字颜色（首选候选为绿色）。 */
    private var flyColor = Color.WHITE
    /** 上飞进度 0..1。 */
    private var flyT = 0f
    private var flyAnim: ValueAnimator? = null
    private val flyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        setShadowLayer(dp(3f), 0f, dp(1f), 0x88000000.toInt())
    }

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

    /**
     * v9.31：上飞字——选中候选从候选格位置向上飘出一小段后淡出。
     *
     * 黑莓原版选字后没有光柱/光带，只有这个“字往上飞一下”的确认感；
     * 这里只画字形本身（白字 + 软阴影保证浅底也看得清），
     * 不改候选栏内容，避免与调用方的上屏时序打架。
     */
    fun showFlyUp(text: String, xRatio: Float, textSizePx: Float, color: Int = 0xFFFFFFFF.toInt(), startY: Float = -1f) {
        if (text.isBlank()) return
        flyText = text
        flyColor = color
        flyXRatio = xRatio.coerceIn(0f, 1f)
        flyStartY = startY
        flySize = (if (textSizePx > 0f) textSizePx else dp(22f))
        // 一般飘一个字高多一点；字号大时别飞太远
        flyRise = (flySize * 1.7f).coerceIn(dp(28f), dp(96f))
        flyT = 0f
        flyAnim?.cancel()
        flyAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                flyT = it.animatedValue as Float
                invalidate()
                if (flyT >= 0.999f) {
                    flyText = ""
                    flyAnim = null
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
        flyAnim?.cancel()
        flyAnim = null
        flyText = ""
        flyT = 0f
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
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (mode != Mode.NONE && fadeAlpha > 0f) {
            when (mode) {
                Mode.SELECT -> drawSelect(canvas, w, h)
                Mode.WIPE -> drawTrail(canvas, w, h, 0xFFFF7D7D.toInt())
                Mode.UNDO -> drawTrail(canvas, w, h, 0xFF7DD9A0.toInt())
                Mode.CURSOR -> drawCursor(canvas, w, h)
                Mode.NONE -> Unit
            }
        }
        drawFlyUp(canvas, w, h)
    }

    /** 上飞字：抬手时把选中的那个字往上飘 1.7 个字高，末段淡出。 */
    private fun drawFlyUp(canvas: Canvas, w: Float, h: Float) {
        if (flyText.isEmpty() || flyT >= 1f) return
        val e = 1f - (1f - flyT) * (1f - flyT)
        // 默认起点：候选卡文字所在的那一行（紧凑模式下容器是整屏，这里按贴底 + 导航栏留白算）
        val baseY = if (flyStartY > 0f) flyStartY else h - bottomInsetPx - dp(16f)
        val y = baseY - flyRise * e
        // 原版观感：上飞全程一路变淡（不是前段实色、后段才淡）
        val alpha = (1f - flyT).coerceIn(0f, 1f)
        flyPaint.textSize = flySize * (1f - 0.08f * e)
        flyPaint.color = flyColor
        flyPaint.alpha = (255 * alpha).toInt().coerceIn(0, 255)
        canvas.drawText(flyText, w * flyXRatio, y, flyPaint)
        flyPaint.alpha = 255
    }

    /**
     * 上滑选字拖动中的反馈：原版没有光柱，只有选中候选格的一点高亮；
     * 这里只铺一层很淡的白底块标出“松手就选这一格”，真正的确认感交给上飞字。
     */
    private fun drawSelect(canvas: Canvas, w: Float, h: Float) {
        val cx = w * xRatio
        val bottom = (h - bottomInsetPx - dp(4f)).coerceAtLeast(dp(20f))
        val colW = dp(72f)
        paint.shader = null
        paint.color = a(0x1C, 0xFFFFFF)
        rect.set(cx - colW / 2f, bottom - dp(84f), cx + colW / 2f, bottom)
        canvas.drawRoundRect(rect, dp(8f), dp(8f), paint)
        paint.color = 0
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

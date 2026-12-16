package com.kingzcheung.xime.ui.keyboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private const val ESTIMATED_CARD_HEIGHT_DP = 180

/** 首选候选的文字色（对齐黑莓原版：首个候选标绿）。 */
private val FirstCandidateGreen = Color(0xFF7ED456)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HardwareKeyboardCandidateBar(
    inputText: String,
    preeditText: String,
    candidates: List<String>,
    /** 候选注释（如五笔编码/Z键反查编码），长度与 candidates 对齐；空列表则不渲染注释。 */
    candidateComments: List<String> = emptyList(),
    hasNextPage: Boolean,
    hasPrevPage: Boolean,
    cursorX: Int,
    cursorY: Int,
    cursorVisible: Boolean,
    highlightIndex: Int,
    cardBackgroundColor: Color,
    candidateTextColor: Color,
    activeColor: Color,
    selectedTextColor: Color = activeColor,
    /** true=卡片固定屏幕底部（设置项），false=跟随光标定位。 */
    pinToBottom: Boolean = false,
    /** 候选字号（sp）：跟随设置「候选字号」，与软键盘候选栏共用同一设置。 */
    candidateTextSize: Int = 15,
    /** 每页候选数量：跟随设置「每页候选数」，替代原先硬编码的 10 个。 */
    pageSize: Int = 3,
    /** 候选点选上屏（index 与显示顺序一致，0..9）。 */
    onCandidateClick: ((Int) -> Unit)? = null,
    onPrevPage: (() -> Unit)? = null,
    onNextPage: (() -> Unit)? = null,
    /** 卡片窗口坐标矩形上报（onComputeInsets 触摸区）；卡片隐藏时回调 null。 */
    onCardBoundsChanged: ((android.graphics.Rect?) -> Unit)? = null,
) {
    // 空闲（无候选/无编码）时不再隐藏候选卡：保持渲染以显示光标竖线，点击输入框即有焦点反馈。

    val density = LocalDensity.current
    val displayText = if (preeditText.isNotEmpty()) preeditText else inputText

    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val screenWidthPx = with(density) { screenWidthDp.dp.toPx() }.roundToInt()
    val screenHeightPx = with(density) {
        LocalConfiguration.current.screenHeightDp.dp.toPx()
    }.roundToInt()

    val view = LocalView.current
    // v9.47：候选方向受设置开关控制（默认右起）
    val candCtx = androidx.compose.ui.platform.LocalContext.current
    val viewLoc = remember { IntArray(2) }
    view.getLocationOnScreen(viewLoc)

    val marginPx = with(density) { 8.dp.toPx() }.roundToInt()
    val cardTopMarginPx = with(density) { 16.dp.toPx() }.roundToInt()
    val estCardHeightPx = with(density) { ESTIMATED_CARD_HEIGHT_DP.dp.toPx() }.roundToInt()
    val maxCardWidthDp = (screenWidthDp * 0.85f).roundToInt().coerceIn(260, 420)
    val halfEstPx = with(density) { (maxCardWidthDp / 2).dp.toPx() }.roundToInt()

    var actualCardHeight by remember { mutableIntStateOf(estCardHeightPx) }

    // 空闲态：无编码且无候选。
    // v9.19：按用户反馈移除空闲光标竖线（宿主上报坐标不可靠、位置总不对），空闲态不渲染任何内容。
    val isIdle = displayText.isEmpty() && candidates.isEmpty()
    if (isIdle) {
        onCardBoundsChanged?.invoke(null)
        return
    }
    val idleLineHeightPx = with(density) { 24.dp.toPx() }.roundToInt()
    // cursorY 为宿主光标【底部】坐标（Service 取 insertionMarkerBottom / characterBounds.bottom）：
    // 竖线以其为底端、向上绘制，正好覆盖宿主光标行高，不会再穿出输入框下边界。
    val idleXPx = with(density) {
        val maxX = (screenWidthPx - marginPx).coerceAtLeast(marginPx)
        (cursorX - viewLoc[0]).coerceIn(marginPx, maxX)
    }
    val idleYPx = with(density) {
        val maxY = (screenHeightPx - idleLineHeightPx - marginPx).coerceAtLeast(marginPx)
        (cursorY - viewLoc[1] - idleLineHeightPx).coerceIn(marginPx, maxY)
    }

    val cardXPx = with(density) {
        if (isIdle) {
            idleXPx
        } else if (pinToBottom) {
            // 贴底模式：铺满整行（v9.19：候选均分宽度，与键盘上滑区域对齐）
            0
        } else {
            val relX = cursorX - viewLoc[0]
            val maxX = (screenWidthPx - halfEstPx * 2 - marginPx).coerceAtLeast(marginPx)
            if (cursorVisible && relX > 0) {
                (relX - halfEstPx).coerceIn(marginPx, maxX)
            } else {
                (screenWidthPx - halfEstPx * 2).coerceAtLeast(0) / 2
            }
        }
    }

    val cardYPx = with(density) {
        if (isIdle) {
            idleYPx
        } else if (pinToBottom) {
            // 贴底模式：固定屏幕底部（预留 8dp 边距）
            (screenHeightPx - actualCardHeight - marginPx).coerceAtLeast(marginPx)
        } else {
            val maxY = (screenHeightPx - actualCardHeight - marginPx).coerceAtLeast(marginPx)
            if (cursorVisible && cursorY > 0) {
                val relY = cursorY - viewLoc[1]
                if (relY + actualCardHeight + cardTopMarginPx <= screenHeightPx) {
                    (relY + cardTopMarginPx).coerceIn(marginPx, maxY)
                } else if (relY - actualCardHeight - cardTopMarginPx >= marginPx) {
                    (relY - actualCardHeight - cardTopMarginPx).coerceIn(marginPx, maxY)
                } else {
                    maxY
                }
            } else {
                with(density) { 60.dp.toPx() }.roundToInt().coerceIn(marginPx, maxY)
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(cardXPx, cardYPx) }
                .then(
                    if (pinToBottom) Modifier.fillMaxWidth()
                    else Modifier.widthIn(min = 160.dp, max = maxCardWidthDp.dp).wrapContentWidth()
                )
                .then(
                    if (isIdle) {
                        // 空闲态：仅光标竖线，无卡片背景/阴影/圆角，避免压黑宿主输入框
                        Modifier
                    } else {
                        Modifier
                            .shadow(12.dp, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .background(cardBackgroundColor)
                    }
                )
                .onSizeChanged { actualCardHeight = it.height }
                .onGloballyPositioned { coords ->
                    onCardBoundsChanged?.let { cb ->
                        // 空闲态（仅光标竖线、无背景）不占触摸区：回调 null 让触摸穿透，
                        // 避免透明卡片拦截宿主输入框的点击。
                        if (isIdle) {
                            cb(null)
                        } else {
                            val r = coords.boundsInWindow()
                            cb(
                                android.graphics.Rect(
                                    r.left.toInt(), r.top.toInt(),
                                    r.right.toInt(), r.bottom.toInt()
                                )
                            )
                        }
                    }
                }
        ) {
            Column(
                modifier = Modifier
                    .padding(
                        start = if (isIdle) 0.dp else 12.dp,
                        end = if (isIdle) 0.dp else 12.dp,
                        top = if (isIdle) 0.dp else 4.dp,
                        bottom = if (isIdle) 0.dp else 4.dp
                    )
                    .then(
                        if (pinToBottom) Modifier.fillMaxWidth()
                        else Modifier.widthIn(max = maxCardWidthDp.dp - 24.dp)
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    if (displayText.isNotEmpty()) {
                        Text(
                            text = displayText,
                            fontSize = (candidateTextSize - 2).coerceAtLeast(11).sp,
                            color = activeColor,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (candidates.isNotEmpty()) {
                    // v9.19：候选按页等宽均分（每列居中），与键盘上滑选字的水平区域一一对应：
                    // 左列=第1个候选、中列=中间、右列=最后一个。量多时列变窄但仍单行。
                    val shown = candidates.take(pageSize.coerceIn(1, 30))
                    // v9.45：候选右起排列（最右=第 1 个候选），右手单手打字时拇指够得着。
                    // 遍历顺序反转，但 index 仍是原候选位次（点击/选词按原位次）。
                    val order = if (com.kingzcheung.xime.settings.SettingsPreferences.isHwCandidateRtl(candCtx)) {
                        shown.indices.reversed().toList()
                    } else {
                        shown.indices.toList()
                    }
                    // v9.31 对齐黑莓原版：候选均分 + 格间细竖线，首选候选标绿
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        order.forEachIndexed { pos, index ->
                            val candidate = shown[index]
                            val isActive = index == highlightIndex
                            val label = (index + 1) % 10
                            val labelText = if (index == 9) "0" else "$label"
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = onCandidateClick != null) {
                                            onCandidateClick?.invoke(index)
                                        }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "$labelText $candidate",
                                            fontSize = candidateTextSize.sp,
                                            color = when {
                                                index == 0 -> FirstCandidateGreen
                                                isActive -> selectedTextColor
                                                else -> candidateTextColor
                                            },
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontFamily = AppFonts.candidateFontFamily
                                        )
                                        if (index < candidateComments.size) {
                                            val comment = candidateComments[index]
                                            if (comment.isNotBlank()) {
                                                Text(
                                                    text = comment,
                                                    fontSize = (candidateTextSize - 4).coerceAtLeast(9).sp,
                                                    color = candidateTextColor.copy(alpha = 0.6f),
                                                    maxLines = 1,
                                                    fontFamily = AppFonts.commentFontFamily
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            // 候选之间的细竖线（原版样式）：上下各留一小段，不顶到边
                            if (pos != order.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height((candidateTextSize + 16).dp)
                                        .background(candidateTextColor.copy(alpha = 0.22f))
                                )
                            }
                        }
                    }
                }
            }

            if (hasNextPage || hasPrevPage) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (hasPrevPage) {
                            Text(
                                "◀",
                                fontSize = (candidateTextSize - 3).coerceAtLeast(10).sp,
                                color = candidateTextColor.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = onPrevPage != null) { onPrevPage?.invoke() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        if (hasNextPage) {
                            Text(
                                "▶",
                                fontSize = (candidateTextSize - 3).coerceAtLeast(10).sp,
                                color = candidateTextColor.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = onNextPage != null) { onNextPage?.invoke() }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

    }
}

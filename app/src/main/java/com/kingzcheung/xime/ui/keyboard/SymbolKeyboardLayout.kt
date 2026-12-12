package com.kingzcheung.xime.ui.keyboard

import com.kingzcheung.xime.i18n.localizeData

import com.kingzcheung.xime.R

import com.kingzcheung.xime.i18n.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.data.RecentUsageStore
import com.kingzcheung.xime.settings.KeysConfigHelper
import com.kingzcheung.xime.ui.isTablet
import com.kingzcheung.xime.data.SymbolCategory
import com.kingzcheung.xime.data.SymbolData
import kotlinx.coroutines.launch

/**
 * v9.35：符号面板改为百度式布局。
 *
 * 结构自上而下：
 *  1. 顶部：返回圆钮 + 分类标签横排（选中=强调色 + 下划线）
 *  2. 中部：符号网格（分页切换，竖向可滚）
 *  3. 底部：空格 / 删除 / 发送 三大键（发送用强调色）
 *
 * 「常用」页 = 最近使用优先 + 固定高频标点补足，避免新装用户看到空页。
 */
@Composable
fun SymbolKeyboardLayout(
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    backgroundColor: Color,
    textColor: Color,
    accentColor: Color,
    keyBgColor: Color,
    /** 功能键（返回、空格、删除）的底色/文字色：与数字/常用符号面板的功能键同一套 */
    specialKeyBgColor: Color = keyBgColor,
    specialKeyTextColor: Color = textColor,
    bottomPaddingDp: Int = 0,
    modifier: Modifier = Modifier,
    /** 分类 tab 切换与返回按钮的振动钩子（符号点击/删除经 onSelect 由调用方统一振动）。 */
    onHapticFeedback: (() -> Unit)? = null,
    /** 底部「空格」：走宿主键盘的空格回调；为 null 时不显示该键。 */
    onSpace: (() -> Unit)? = null,
    /** 底部「发送」：与物理回车站同一套（微信里发送、多行框换行）；为 null 时不显示该键。 */
    onEnter: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val isTablet = isTablet()
    val kbKey = KeysConfigHelper.getKeyboardKeyConfig()
    // 键圆角与键盘同档：xime.yaml 的 key.symbol.corner_radius 也能管到这块全量符号面板
    val keyCornerRadius = keyCornerRadiusFor(kbKey, "symbol", isTablet)
    // 键距与面板一致：面板是「每键内衬 spacing/2」，这里用等距 gap 表达 ⇒ gap = spacing
    val (keySpacingX, keySpacingY) = kbKey.spacingFor("symbol")
    val columnGap = ((keySpacingX ?: 2f) * 2).dp
    val rowGap = ((keySpacingY ?: 2f) * 2).dp
    // 最近使用（LRU）：惰性排序——面板打开期间点按任何符号只持久化使用记录，
    // 不重排当前 UI（最近使用页位置稳定，便于连续输入同一符号）；面板关闭后
    // 组合状态丢弃，下次打开重新读取持久化结果，即为最新顺序。
    val recentSymbols = remember {
        RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_SYMBOLS)
    }
    val displayCategories = remember {
        val common = buildCommonSymbols(recentSymbols)
        (listOf(SymbolCategory(name = "常用", id = COMMON_ID, symbols = common)) +
            SymbolData.categories)
            // v9.35：原始符号集里有同一符号的全角/异体变体重复项（如两个「》」、
            // 多个「：」变体），面板上按页去重，只显示第一次出现的位置。
            .map { it.copy(symbols = it.symbols.distinct()) }
    }
    // 图标按钮容器色 = 功能键底色（与面板的返回/空格/删除键同色，不再自造 lerp 色调）
    val iconButtonContainer = specialKeyBgColor
    val scope = rememberCoroutineScope()
    // 发送键在强调色底上用黑白字：按底色亮度取对比色
    val onAccentColor = if (accentColor.luminance() > 0.6f) Color.Black else Color.White

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { displayCategories.size }
    )

    // 布局按父容器真实宽度自适应（悬浮卡片/键盘收窄/分屏的容器宽 ≠ 屏幕宽），
    // 不再读屏幕方向：宽容器（横屏全屏）用大边距与更多列，其余按竖屏形态
    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth >= WIDE_CONTAINER_WIDTH
        val symbolColumns = gridColumnCount(maxWidth, targetCellWidth = 50.dp, minColumns = 8, maxColumns = 15)
        // 外围留白与数字/常用符号面板同一套：平板两侧 16dp + 底部 8dp、
        // 手机竖屏 4dp、手机横屏（宽容器）沿用面板的 2/50dp 档
        val outerPadding = panelOuterPadding(isLandscape = isWide && !isTablet, isTablet = isTablet)

        CompositionLocalProvider(LocalKeyCornerRadius provides keyCornerRadius) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backgroundColor)
                    .padding(outerPadding)
            ) {
                // ── 顶部：返回 + 分类标签（百度式：标签在上、选中带下划线）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(iconButtonContainer)
                            .tolerantClick {
                                onHapticFeedback?.invoke()
                                onBack()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowLeft,
                            contentDescription = tr(R.string.s_fanhui),
                            tint = specialKeyTextColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        displayCategories.forEachIndexed { index, category ->
                            SymbolCategoryTab(
                                name = symbolTabLabel(category),
                                isSelected = index == pagerState.currentPage,
                                onClick = {
                                    onHapticFeedback?.invoke()
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                },
                                textColor = textColor,
                                accentColor = accentColor,
                            )
                        }
                    }
                }

                // ── 中部：符号网格 + HorizontalPager
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(top = 4.dp, bottom = 4.dp)
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        val category = displayCategories[page]
                        val columns = symbolColumns

                        if (category.symbols.isEmpty()) {
                            // 最近使用为空时的占位提示
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tr(R.string.s_zanwuzuijinshiyong),
                                    color = textColor.copy(alpha = 0.5f),
                                    fontSize = 14.sp
                                )
                            }
                        } else Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(rowGap)
                        ) {
                            category.symbols.chunked(columns).forEach { rowSymbols ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(columnGap)
                                ) {
                                    rowSymbols.forEach { symbol ->
                                        SymbolButton(
                                            symbol = symbol,
                                            onClick = {
                                                // 惰性排序：任何页（含常用页）点按都只持久化使用记录、
                                                // 不重排当前 UI（常用页位置稳定，便于连续输入同一符号）；
                                                // 面板关闭后下次打开重新读取 store，即为最新顺序。
                                                RecentUsageStore.record(
                                                    context, RecentUsageStore.KEY_RECENT_SYMBOLS, symbol
                                                )
                                                onSelect(symbol)
                                            },
                                            modifier = Modifier.weight(1f),
                                            textColor = textColor,
                                            backgroundColor = keyBgColor,
                                        )
                                    }
                                    repeat(columns - rowSymbols.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 底部：空格 / 删除 / 发送（宽度 48 : 35 : 17，方案图比例）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    horizontalArrangement = Arrangement.spacedBy(columnGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onSpace != null) {
                        KeyButton(
                            text = "空格",
                            onClick = {
                                onHapticFeedback?.invoke()
                                onSpace()
                            },
                            backgroundColor = specialKeyBgColor,
                            textColor = specialKeyTextColor,
                            modifier = Modifier.weight(48f),
                            fontSize = 13.sp
                        )
                    }
                    KeyButton(
                        text = tr(R.string.s_shanchu),
                        onClick = { onSelect("delete") },
                        backgroundColor = specialKeyBgColor,
                        textColor = specialKeyTextColor,
                        modifier = Modifier.weight(35f),
                        fontSize = 13.sp
                    )
                    if (onEnter != null) {
                        KeyButton(
                            text = "发送",
                            onClick = {
                                onHapticFeedback?.invoke()
                                onEnter()
                            },
                            backgroundColor = accentColor,
                            textColor = onAccentColor,
                            modifier = Modifier.weight(17f),
                            fontSize = 13.sp
                        )
                    }
                }

                // 底部留空（至少覆盖导航栏 inset 与键盘底部内边距）
                Spacer(modifier = Modifier.height(bottomPaddingDp.dp))
            }
        }
    }
}

/** 「常用」分类 id：与 SymbolData 的分类 id 不重名。 */
private const val COMMON_ID = "recentSymbols"

/** 常用页补位用固定高频标点（最近使用不足时按此顺序补足，去重）。 */
private val HOT_SYMBOLS = listOf(
    "，", "。", "、", "？", "！", "；", "：", "…",
    "（", "）", "《", "》", "“", "”", "‘", "’",
    "「", "」", "【", "】", "—", "·", "~", "@",
    "#", "&", "%", "¥", "+", "-", "×", "÷",
    "=", "≈", "≠", "≤", "≥", "°", "℃", "№",
)

/** 常用页内容：最近使用在前，不足 [limit] 个时用高频标点补足，最后兜底标点页开头。 */
private fun buildCommonSymbols(recent: List<String>, limit: Int = 40): List<String> {
    val out = ArrayList<String>(limit)
    for (s in recent + HOT_SYMBOLS) {
        if (s.isNotEmpty() && out.size < limit && s !in out) out.add(s)
    }
    return out
}

/** 分类标签显示名：SymbolData 里是图标式单字（中/英/数/Xⁿ…），面板顶部改用完整中文名。 */
private fun symbolTabLabel(category: SymbolCategory): String = when (category.id) {
    COMMON_ID -> "常用"
    "punctuationSymbols" -> "标点"
    "englishSymbols" -> "英文"
    "mathematicalSymbols" -> "数学"
    "numericSymbols" -> "数字"
    "superscriptSubscript" -> "上下标"
    "graphicalSymbols" -> "图形"
    "arrowSymbols" -> "箭头"
    "currencySymbols" -> "货币"
    "englishLetters" -> "字母"
    "greekAlphabet" -> "希腊"
    "circledChinese" -> "圈注"
    "unitSymbols" -> "单位"
    "japaneseSymbols" -> "日文"
    "koreanSymbols" -> "韩文"
    "musicSymbols" -> "音乐"
    "zodiacSymbols" -> "星座"
    "pinyinSymbols" -> "拼音"
    else -> localizeData(category.name)
}

@Composable
private fun SymbolButton(
    symbol: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = Color.Unspecified,
    backgroundColor: Color,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(LocalKeyCornerRadius.current))
            .background(
                if (isPressed) androidx.compose.ui.graphics.lerp(backgroundColor, Color.Black, 0.2f)
                else backgroundColor
            )
            .tolerantClick(
                showRipple = false,
                interactionSource = interactionSource,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            color = textColor,
            fontFamily = AppFonts.keyFontFamily
        )
    }
}

/** 顶部分类标签：文字 + 选中下划线（强调色）。 */
@Composable
private fun SymbolCategoryTab(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    textColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .tolerantClick(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = name,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            color = if (isSelected) accentColor else textColor.copy(alpha = 0.62f)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (isSelected) 16.dp else 0.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(accentColor)
        )
    }
}

package com.kingzcheung.xime.service

import com.kingzcheung.xime.R

import com.kingzcheung.xime.i18n.tr

import android.content.Context
import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.CursorAnchorInfo
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputContentInfo
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import com.kingzcheung.xime.ui.keyboard.LocalStretchFactor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.keyboard.FloatingCardGeometry
import com.kingzcheung.xime.ui.keyboard.FloatingExitGlow
import com.kingzcheung.xime.ui.keyboard.KeyboardResizeOverlay
import com.kingzcheung.xime.ui.keyboard.KeyboardResizeBounds
import com.kingzcheung.xime.ui.keyboard.KeyboardHostFit
import com.kingzcheung.xime.ui.keyboard.HardwareKeyboardCandidateBar
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.asCoroutineDispatcher
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.kingzcheung.xime.MainActivity
import com.kingzcheung.xime.association.AssociationManager
import com.kingzcheung.xime.ui.keyboard.KeyboardCallbacks
import com.kingzcheung.xime.ui.keyboard.KeyboardLayoutState
import com.kingzcheung.xime.viewmodel.KeyboardUiState
import com.kingzcheung.xime.viewmodel.KeyboardViewModel
import com.kingzcheung.xime.ui.keyboard.KeyboardDispatchAction
import com.kingzcheung.xime.association.AssociationService
import com.kingzcheung.xime.clipboard.ClipboardManager
import com.kingzcheung.xime.clipboard.sync.ChannelPolicy
import com.kingzcheung.xime.clipboard.sync.ClipboardSyncBridge
import com.kingzcheung.xime.clipboard.sync.P2pClipboardPlugin
import com.kingzcheung.xime.clipboard.sync.SyncHealth
import com.kingzcheung.xime.p2p.P2pSyncController
import com.kingzcheung.xime.plugin.ActivePluginSelection
import com.kingzcheung.xime.plugin.ExtensionManager
import com.kingzcheung.xime.plugin.core.api.ToolPlugin
import com.kingzcheung.xime.plugin.core.api.ToolResult
import com.kingzcheung.xime.plugin.core.js.PluginEvent
import com.kingzcheung.xime.plugin.core.runtime.PluginManager
import com.kingzcheung.xime.speech.AsrBackendFactory
import com.kingzcheung.xime.speech.RecognitionState
import com.kingzcheung.xime.rime.RimeConfigHelper
import com.kingzcheung.xime.rime.RimeEngine
import com.kingzcheung.xime.rime.T9InputController
import com.kingzcheung.xime.rime.buildT9DisplayState
import com.kingzcheung.xime.rime.RimeCandidate
import com.kingzcheung.xime.rime.resolveRimeCandidateIndex

import com.kingzcheung.xime.correction.KeyTapLogger
import com.kingzcheung.xime.settings.AppLocale
import com.kingzcheung.xime.settings.SchemaConfigHelper
import com.kingzcheung.xime.settings.SchemaManager
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.scheme.SchemeStore
import com.kingzcheung.xime.settings.SyncManager
import com.kingzcheung.xime.ui.keyboard.KeyboardView
import com.kingzcheung.xime.ui.keyboard.isT9Schema
import com.kingzcheung.xime.ui.keyboard.isHandwritingSchema
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import com.kingzcheung.xime.ui.theme.keyboardBackground
import kotlin.math.abs
import kotlin.math.roundToInt
import com.kingzcheung.xime.settings.KeysConfigHelper
import com.kingzcheung.xime.ui.theme.XimeTheme
import com.kingzcheung.xime.util.FileLogger
import com.kingzcheung.xime.util.PreeditMergeHelper
import com.kingzcheung.xime.BuildConfig
import com.kingzcheung.xime.keyboard.ActionExecutor
import com.kingzcheung.xime.keyboard.KeyboardPage
import com.kingzcheung.xime.keyboard.OverlayRoute
import com.kingzcheung.xime.keyboard.ToolbarButtonItem
import com.kingzcheung.xime.plugin.core.api.PluginResultItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import android.os.Bundle
import android.view.inputmethod.InlineSuggestion
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.view.Window
import androidx.annotation.RequiresApi
import androidx.core.view.updateLayoutParams
import java.io.File
import java.io.FileInputStream

object QuickSendFormEditTextHolder {
    var editText: android.widget.EditText? = null
}

/** 快捷发送表单的触发编码输入框 holder（与内容输入框独立）。 */
object QuickSendFormCodeEditTextHolder {
    var editText: android.widget.EditText? = null
}

/** 通用工具面板输入框 holder（与快捷发送独立，避免互相覆盖）。 */
object ToolPanelEditTextHolder {
    /** 当前聚焦的输入框（软/硬按键路由目标；主输入框与控件行字段共用，谁聚焦指向谁）。 */
    var editText: android.widget.EditText? = null

    /** 主输入框（预填与生成取词的锚点；控件行字段聚焦时与 editText 不同）。 */
    var main: android.widget.EditText? = null

    /** 用户是否手动编辑过主输入框：true 后宿主不再回填 prefill（防覆盖用户正在输入的内容）。 */
    var userEdited: Boolean = false

    /** 宿主程序化写入输入框期间的抑制标志：写入不标记 userEdited。 */
    var applyingProgrammatically: Boolean = false
}

/**
 * T9 九键 partial commit 段：右选部分提交时累积的（文本, 拼音）对。
 * 文本用于 preedit 拼接与上屏，拼音用于用户词典调频/回滚，两者同源同步维护。
 */
data class T9PartialSegment(val text: String, val pinyin: String)

class XimeInputMethodService : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner, ActionExecutor {

    override fun attachBaseContext(newBase: Context) {
        // 键盘与设置页共用同一语言（zh-MO 归一化到 zh-HK）
        localeBaseContext = newBase
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    /** 语言覆盖前的原始 Context，用于切换语言后重建 Compose 资源。 */
    private var localeBaseContext: Context? = null

    /** 按当前语言重新包装 Context（语言切换后 Compose 需要新资源）。 */
    private fun localizedContext(): Context = AppLocale.wrap(localeBaseContext ?: this)

    private var lastLocales: android.os.LocaleList = android.os.LocaleList.getDefault()

    companion object {
        internal const val TAG = "XimeInputMethodService"
        private const val DARK_MODE_LIGHT = 0
        private const val DARK_MODE_DARK = 1
        private const val DARK_MODE_SYSTEM = 2
        private const val HARDWARE_CANDIDATE_BAR_HEIGHT = 72
        internal const val SAFE_TEXT_LIMIT = 262144

        /**
         * 撤回快照 / 落点校验读取输入框的窗口（code unit，2026-10-02）。
         * 足够覆盖单次删除会话（长按连删），避免按 [SAFE_TEXT_LIMIT] 整段读取时
         * 每次手势都拷贝几百 KB 字符串。
         */
        internal const val UNDO_TEXT_WINDOW = 4096

        /** 面板 loading 延迟显示阈值：此时间内完成的动作不显示进度条（面板高度也不变，防闪烁）。 */
        private const val TOOL_PANEL_LOADING_SHOW_DELAY_MS = 250L
        /** 左滑手势模式：无 / 组词中（抬手判定）/ 拂除（实时删） */
        private const val KB_SWIPE_NONE = 0
        private const val KB_SWIPE_COMPOSING = 1
        private const val KB_SWIPE_WIPE = 2
        private const val KB_SWIPE_UNDO = 3
    }

    /** release 构建不输出调试日志，减少 logcat 写入开销。 */
    private fun debugLog(msg: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, msg)
        }
    }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    internal val rimeEngine = RimeEngine.getInstance()
    
    internal lateinit var clipboardManager: ClipboardManager

    internal var clipboardSyncBridge: ClipboardSyncBridge? = null
    /** 局域网直连的 2 秒拉取循环（插件通道不跑这个循环）。 */
    private var p2pPullJob: Job? = null

    // ── 同步通道（剪贴板同步启用哪些通道，首个优先）──
    /** 决策 tick：每 2 秒采一次健康度并按通道列表决定是否切换。 */
    private var channelJob: Job? = null
    /** 当前活跃通道 id；`null` 表示还没建起来。 */
    private var activeChannel: String? = null
    /** 上次切换时间（最短驻留判定）。 */
    private var channelSwitchedAt = 0L
    private val channelHealth = SyncHealth()
    
    internal lateinit var keyboardContainer: VoiceKeyboardContainer
    
    internal val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    internal val keyProcessingDispatcher = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "key-process").also { it.isDaemon = true }
    }.asCoroutineDispatcher()
    
    internal val keyJobs = Channel<Job>(Channel.UNLIMITED)
    internal val uiEventChannel = Channel<suspend () -> Unit>(Channel.CONFLATED)

    /** 按键看门狗超时（ms）：正常按键 < 100ms，超过此值视为该 job 卡死。 */
    private val KEY_JOB_STALL_MS = 3_000L

    /** 卡死复位次数（只用于日志，便于判断是否频繁发生）。 */
    private var stalledKeyJobRecoveries = 0

    /** v9.32：当前编辑框所属应用包名（无候选上滑发送只在微信里生效）。 */
    private var currentEditorPackage: String = ""

    // v9.33 双击（进/退光标模式）灵敏度：v9.25 为了修“打不进文本框”把窗口收到 120~300ms、
    // 容差 130/60px，实际用下来太紧——两次点击稍慢一点就判不出来。这里放宽间隔与容差，
    // 同时把“刚按过键”的冷却从 400ms 缩短到 250ms（真正防误触主要靠打字冷却）。
    private val DTAP_MIN_MS = 80L
    private val DTAP_MAX_MS = 450L
    // v9.44：双击改为“同一键位”判定后，坐标容差可以放宽——容差不再承担防误判职责，
    // 只用于粗略圈定“点在同一片区域”，窄容差会让稍微点偏就判不出来。
    private val DTAP_MAX_DX = 320f
    private val DTAP_MAX_DY = 200f

    /** v9.33：上屏计数。双击只要求“两次点击之间没有上过字”，不再看时间——
     *  原来用“刚按过键 250ms”做门槛，点键盘时按键事件先到，冷却永远处于生效状态，双击就很难触发。 */
    @Volatile private var commitSeq = 0L
    private var kbLastTapCommitSeq = -1L

    /** v9.44：上一次点击命中的键 id。双击要求两次落在同一键位——只靠坐标容差在
     *  相邻键之间容易误判，按键位一致判定既准又能区分“快速打相邻两键”。 */
    private var kbLastTapKeyId: String? = null

    /** v9.44：双击命中后紧接着到达的那一次按键，是双击本身的按键事件（键盘按下同时
     *  产生触摸事件和按键事件）。必须把它吞掉——否则它会先消耗掉刚置位的
     *  「数字后一位英文」，用户紧接着打的字母就又变成中文了。 */
    @Volatile private var kbDoubleTapKeyPending: String? = null
    @Volatile private var kbDoubleTapPendingAt = 0L

    /** v9.51：是否处于输入会话——点了文本框、输入法被调起来时为 true。
     *  由 onStartInput / onFinishInput 明确置位，不靠推断。 */
    @Volatile private var imeEditorActive = false

    // ===== v9.48 双击（在键盘触摸板上“敲两下”，不压下物理按键）=====
    /** 这一次轻触：按下时刻、坐标、命中的键位。 */
    private var kbTouchTapDownAt = 0L
    private var kbTouchTapX = 0f
    private var kbTouchTapY = 0f
    private var kbTouchTapKey: String? = null
    /** 这一下按下时是否满足“可敲字符”的前置条件（见 ACTION_DOWN）。 */
    private var kbTouchTapEligible = false
    /** 距上次按键多久算“手停稳”。 */
    private val TTAP_SETTLE_MS = 250L
    /** 上一次“干净轻敲”：抬起时刻、键位，以及敲之前手是否已稳住（可参与双击）。 */
    private var kbTouchTapLastUpAt = 0L
    private var kbTouchTapLastKey: String? = null
    private var kbTouchTapLastClean = false
    private var kbTouchTapLastEligible = false
    /** 一下轻敲的最大按下时长与最大位移。 */
    private val TTAP_MAX_MS = 180L
    private val TTAP_MAX_MOVE = 40f
    /** 两下轻敲之间的间隔窗口（上一抬起 → 下一次按下）。 */
    private val TTAP_GAP_MIN = 30L
    private val TTAP_GAP_MAX = 350L

    /**
     * v9.49：数字后标点半角。
     *
     * 打过数字后置位；紧接着的**标点**出半角英文（2.5、10:30、2026,12），之后自动回中文全角。
     * 数字后跟字母不出英文——字母正常进五笔编码（“买了2个”这类不受影响）。
     * 字母/空格/退格/候选上屏等一律清除标记，避免“隔了几个字才生效”。
     */
    @Volatile private var latinAfterDigitArmed = false

    internal fun armLatinAfterDigit() { latinAfterDigitArmed = true }

    internal fun disarmLatinAfterDigit() { latinAfterDigitArmed = false }

    /** 取走并清除标记：true 表示这一次要吃“数字后标点半角”。 */
    internal fun consumeLatinAfterDigit(): Boolean {
        val armed = latinAfterDigitArmed
        latinAfterDigitArmed = false
        return armed
    }

    /**
     * 长按退格合并锁/状态。
     *
     * 长按退格以约 80ms 的固定频率重复派发，而 rime 退格（JNI + 输入重组）耗时可能
     * 超过 80ms。若每次重复都排队，keyJobs 会堆积，候选栏 UI 更新变成"迟到的跳帧"
     * 突发式刷新（一闪一闪）。这里把高频重复的退格合并为单个 job：处理完一次后
     * 立即消费累积的 [pendingDeleteCount]，删除速率被 rime 吞吐自然限制，
     * UI 更新平滑，抬手后也不会洪水式多删。
     */
    internal val deleteCoalesceLock = Any()
    internal var deleteJobActive = false
    internal var pendingDeleteCount = 0

    init {
        serviceScope.launch {
            keyJobs.consumeEach { job ->
                // v9.30 按键看门狗：keyJobs 是单消费者 FIFO，任一 job 卡住不返回，
                // 后续按键就全部无限排队（表现即“打着打着打不上字”，候选栏也不动）。
                // 超时只记日志 + 复位可见输入态，不强杀 job：native 调用不可中断，
                // 中途取消会留下半提交状态；下次再出现可按日志定位卡在哪个环节。
                val watchdog = serviceScope.launch {
                    delay(KEY_JOB_STALL_MS)
                    if (job.isActive) {
                        FileLogger.e(
                            TAG,
                            "key job 超过 ${KEY_JOB_STALL_MS}ms 未完成：疑似卡死，复位组合态",
                        )
                        mainHandler.post { recoverFromStalledKeyJob() }
                    }
                }
                try {
                    job.join()
                } catch (e: CancellationException) {
                    // 服务销毁时正常取消：必须继续向上抛出，否则消费者会吞掉取消信号
                    throw e
                } catch (e: Throwable) {
                    // 单个按键任务失败不能让消费者协程退出，否则后续按键/候选点选会永久堆积失效
                    FileLogger.e(TAG, "key job failed, keep consuming", e)
                } finally {
                    watchdog.cancel()
                }
            }
        }
        serviceScope.launch(Dispatchers.Main) {
            uiEventChannel.consumeEach { work -> work() }
        }
    }
    
    internal val mainHandler = Handler(Looper.getMainLooper())

    /** 系统状态栏常驻通知：显示当前方案 / 中英 / Alt 锁定状态。 */
    
    internal val uiState = mutableStateOf(InputUIState())
    /** 悬浮键盘拖到底部"松手切换非悬浮"的提示态：拖动回调边沿写入（进入时震动一次），
     *  松手在 onFloatingKeyboardDragEnd 消费；底部光效（FloatingExitGlow）按它显隐 */
    internal val floatingExitHintState = mutableStateOf(false)
    internal val candidateState = mutableStateOf(CandidateState())
    private val clipboardItemsState = mutableStateOf<List<com.kingzcheung.xime.clipboard.ClipboardItem>>(emptyList())
    private val voiceAmplitudeState = mutableFloatStateOf(0f)
    private val voiceSpectrumState = mutableStateOf(FloatArray(16))
    private val quickSendItemsState = mutableStateOf<List<com.kingzcheung.xime.clipboard.ClipboardItem>>(emptyList())
    internal val recentClipboardItemsState = mutableStateOf<List<com.kingzcheung.xime.clipboard.ClipboardItem>>(emptyList())


    private val bottomInsetPxState = mutableStateOf(0)
    /** 左右 inset（px）：手机上键盘内容避让挖孔/横屏导航栏，平板不做避让（候选栏按钮靠边）。 */
    private val horizontalInsetPxState = mutableStateOf(0 to 0)
    /**
     * 宿主承载区（`android.R.id.inputArea`）实测高度 px；0 = 尚未测得。
     *
     * 手机/平板上它等于整屏高度，键盘恒装得下；独立 IME 面板（如 Horizon OS）
     * 只给键盘一段区域，而 `configuration` 上报的屏高是整块虚拟屏，
     * 键盘高度必须按这个实测值夹取（见 [KeyboardHostFit]）。
     */
    private val hostAreaHeightPxState = mutableStateOf(0)
    private val hostAreaLayoutListener =
        View.OnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
            val h = bottom - top
            if (h > 0 && h != hostAreaHeightPxState.value) {
                hostAreaHeightPxState.value = h
                // 承载区比键盘还小（独立 IME 面板）：上次会话留下的浮动键盘无处安放，
                // 直接退回停靠态，否则用户找不到退出悬浮的入口（入口已隐藏）
                if (uiState.value.isFloatingMode && isHostConstrained()) {
                    schemaController.toggleFloatingMode(false)
                }
            }
        }
    private var hostAreaView: View? = null
    private var hasHardwareKeyboard = false
    /** 物理 Shift 按下到抬起之间是否有其他按键（组合输入大写等），抬起时据此决定是否切换中英文。 */
    private var shiftComboDetected = false
    /** 当前输入框是否受限（密码/终端/NO_SUGGESTIONS，见 EditorInfoClassifier）。
     *  主线程写（onStartInput）、key-processing 线程读（英文联想短路），volatile 保证可见性。 */
    @Volatile
    private var editorRestricted: Boolean = false
    /** 秘密输入框（密码/TYPE_NULL）：英文联想与回删替换的统一禁用线 */
    private var editorSecret: Boolean = false

    internal var isTrackingVoiceButtons = false
    internal var voiceRecordingStarted = false
    private var pendingVoiceAction: (() -> Unit)? = null
    internal var composeViewRef: View? = null
    /**
     * 撤销槽：最近一次「上滑清空 / 删除」掉的内容，下滑撤回（undo_clear）时回插。
     * 单槽语义 —— 后一次清空/删除会覆盖前一次（= 撤回最近一次操作）。
     */
    internal var lastClearedText: String = ""
    /**
     * 撤销落点锚：删除会话入账（[finishDeleteSession]）时光标前的文本（窗口读取，
     * 见 [UNDO_TEXT_WINDOW]）。下滑撤回前校验光标前文本未变，避免用户随后打过字 /
     * 移过光标时把旧内容插到错误位置。
     *
     * null = 无锚（清空入账，或读不到输入框文本）→ 不做校验，保持改动前的撤回行为。
     */
    internal var lastUndoAnchorText: String? = null
    /**
     * 删除会话状态（下滑撤回删除，2026-10-02）。
     *
     * 长按连删以 30ms 频率重复派发（KeyButton 长按重复），逐次记账会在热路径上
     * 引入 InputConnection 往返，故只在会话首尾各读一次光标前文本：
     *   · [beginDeleteSession]（删除键按下 / 首次派发退格）：快照光标前文本 +
     *     候选栏模式下的编码串；
     *   · [finishDeleteSession]（下滑撤回请求 / 按了别的键）：两次读取之差即本次
     *     删掉的内容，写入 [lastClearedText]，复用既有 undo_clear 回插通道。
     *
     * 结算**不挂在按键抬起**上：抬手时退格 job 可能仍在 keyJobs 队列里（还没落到
     * 输入框），过早读取会少记内容并让落点锚失配。撤回请求与其它按键都排在退格 job
     * 之后（同一 keyJobs FIFO），读到的是删干净之后的状态。
     */
    private var deleteSessionActive = false
    private var deleteSessionBeforeText = ""
    private var deleteSessionBeforeCode = ""
    /** 累积的 partial commit 段列表（多段选词场景下逐段追加，文本+拼音同源，供调频/回滚） */
    internal val t9PartialSegments = mutableListOf<T9PartialSegment>()
    /**
     * 组合态编码编辑光标（raw input 字符偏移，-1 = 位于末尾/非编辑态）。
     * 仅全键盘（非 T9）使用：滑动移动此位置，退格/字母键在编辑态由宿主直接改
     * 编码串后 setInput 整串重建——librime caret 恒在编码末尾，候选始终针对
     * 整个编码转换，编辑位置只影响插入/删除点。
     * 主线程（滑动）写、key-processing 线程（编辑拦截）读写，人手操作天然串行。
     */
    @Volatile
    internal var editingCaretPos: Int = -1
    /** 编辑态建立时的编码快照：displayCaretOffset 比对检测非编辑路径的编码变化
     *  （Shift+字母清组合、选词、外部清空等），不一致即复位编辑态（失同步自愈）。 */
    @Volatile
    internal var editingCaretInput: String = ""
    /** 键盘回调引用，用于在 RIME selectCandidate 前同步通知 T9 控制器 */
    internal var keyboardCallbacks: KeyboardCallbacks? = null
    internal var isChineseMode = true
    /** 悬浮卡片实测矩形（窗口坐标，px）：FloatingKeyboardContainer 布局后回传，
     *  触摸区（onComputeInsets）的唯一真源；null = 尚未实测（走 FloatingCardGeometry 兜底） */
    internal var floatingCardBounds: FloatingCardGeometry.CardBounds? = null
    /** 悬浮卡片实测高（dp）；0 = 尚未实测（拖动钳制此时用 FloatingCardGeometry 兜底） */
    internal var currentFloatingCardHeightDp: Int = 0
    internal var previousSchemaId: String = ""
    
    internal val calculatorEngine = com.kingzcheung.xime.calculator.CalculatorEngine()

    private val _viewModelStore = ViewModelStore()
    override val viewModelStore: ViewModelStore get() = _viewModelStore

    internal val keyboardViewModel: KeyboardViewModel by lazy {
        ViewModelProvider(
            _viewModelStore,
            androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(applicationContext as android.app.Application)
        ).get(KeyboardViewModel::class.java)
    }

    /** 候选展开页自动收起：候选与联想均空（编码删空）时收起在位展开页，不留空页。
     *  在状态生产端调用（而非依赖 UI 重组观察）——候选变化时键盘区作用域被设计为跳过重组。 */
    internal fun maybeCollapseCandidatePage() {
        if (!keyboardViewModel.candidatePageExpanded.value) return
        val cs = candidateState.value
        if (cs.candidates.isEmpty() && cs.associationCandidates.isEmpty()) {
            keyboardViewModel.setCandidatePageExpanded(false)
        }
    }

    /** 刷新展开页的跨页全量候选；非展开态清空以省内存。编码变化与展开动作时调用 */
    internal fun refreshExpandedCandidates() {
        if (!keyboardViewModel.candidatePageExpanded.value) {
            if (candidateState.value.expandedCandidates.isNotEmpty()) {
                candidateState.value = candidateState.value.copy(
                    expandedCandidates = emptyList(),
                    expandedActions = emptyList()
                )
            }
            return
        }
        val perfT0 = android.os.SystemClock.elapsedRealtime()
        // 纠错候选由 librime 插件（correction_translator）直接产出并参与引擎排序，
        // 展开页只需拉取引擎的跨页全量候选，不再在 Kotlin 侧合成候选。
        val all = rimeEngine.getAllCandidates().toList()
        candidateState.value = candidateState.value.copy(
            expandedCandidates = all,
            expandedActions = emptyList()
        )
        android.util.Log.d(
            "CandidatePerf",
            "refreshExpandedCandidates: count=${all.size} cost=${android.os.SystemClock.elapsedRealtime() - perfT0}ms"
        )
    }

    /** 硬件键盘在展开态按 DPAD_DOWN/UP：展开页滚动一屏（经事件流驱动 UI） */
    private fun expandedPageScroll(direction: Int) {
        keyboardViewModel.requestExpandedPageScroll(direction)
    }
    
    internal val predictionManager = PredictionManager(
        context = this,
        serviceScope = serviceScope,
        onPredictionResult = { candidates ->
            candidateState.value = candidateState.value.copy(
                associationCandidates = candidates
            )
        },
    )
    
    internal val voiceRecognitionHandler = VoiceRecognitionHandler(
        context = this,
        onStateChanged = { newState -> uiState.value = newState },
        getState = { uiState.value },
        getInputConnection = { currentInputConnection },
        onVoiceComplete = {
            val action = pendingVoiceAction
            pendingVoiceAction = null
            action?.invoke()

            restoreAfterVoiceFinish()
        },
        onAmplitudeChanged = { amplitude ->
            voiceAmplitudeState.floatValue = amplitude
        },
        onSpectrumChanged = { spectrum ->
            voiceSpectrumState.value = spectrum
        },
        onComposingWritten = { markInputBoxComposing() }
    )

    /**
     * 结束语音会话的统一出口：停止预启动并进入收尾——等待引擎最终结果后提交，
     * 超时回退提交部分结果（见 VoiceRecognitionHandler.finishRecognition）。
     * 键盘状态在收尾完成时经 onVoiceComplete → [restoreAfterVoiceFinish] 恢复，
     * 期间语音面板保持"正在识别..."显示，避免用户感知到结果被截断。
     * 幂等：收尾已在进行中时重复调用自动跳过。
     */
    internal fun endVoiceSession() {
        voiceRecognitionHandler.cancelPreStart()
        voiceRecognitionHandler.finishRecognition()
    }

    /**
     * 发送类动作前的语音会话收尾：立即冲刷已识别文本并丢弃迟到结果
     * （见 [VoiceRecognitionHandler.sealPendingForSend]），随后结束会话。
     *
     * 与 [endVoiceSession] 的区别是"不等引擎最终结果"——宿主动作（聊天应用的回车即"发送"）
     * 马上就要执行，等来的最终结果只会落在动作之后，造成输入框内容重复或错位。
     */
    internal fun sealVoiceSessionForSend() {
        voiceRecognitionHandler.sealPendingForSend()
        endVoiceSession()
    }

    /** 语音会话真正完成（最终结果已提交/超时兜底/出错）后恢复键盘状态。幂等。 */
    internal fun restoreAfterVoiceFinish() {
        // 兜底：会话结束的任何路径都确保录音已请求停止（幂等，正常松手路径
        // recordingThread 已置空时直接返回）。UI 状态一旦清零，松手停止链就失效，
        // 这里漏一次 stop 麦克风/引擎连接就会一直后台占用。
        voiceRecognitionHandler.stopRecognition()
        keyboardViewModel.exitVoice()
        isTrackingVoiceButtons = false
        voiceRecordingStarted = false
        voiceAmplitudeState.floatValue = 0f
        uiState.value = uiState.value.copy(
            isVoiceMode = false,
            voiceSticky = false,
            voiceButtonState = VoiceButtonState(),
            voiceRecognitionState = RecognitionState.IDLE,
            voiceRecognizedText = "",
            voiceAmplitude = 0f
        )
    }
    
    private var sharedPrefsListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var clipboardCollectorJob: kotlinx.coroutines.Job? = null
    
    internal val feedbackManager = FeedbackManager(this)

    internal val keyRouter = ImeKeyRouter(this)

    internal val sessionController = ImeSessionController(this)

    internal val schemaController = ImeSchemaController(this)

    /** ascii（中/西文）模式唯一控制入口：切换/会话决策/归位均收敛于此 */
    internal val asciiModeController = AsciiModeController(this)

    internal val textCommit = ImeTextCommit(this)
    
    private val inlineSuggestionManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        InlineSuggestionManager(this)
    } else null
    
    private fun loadDarkModePreference() {
        val isLandscape = resources.configuration.screenWidthDp > resources.configuration.screenHeightDp
        val isFloatingMode = SettingsPreferences.isFloatingMode(this, isLandscape)
        val loadedX = SettingsPreferences.getFloatingOffsetX(this, isLandscape)
        val loadedY = SettingsPreferences.getFloatingOffsetY(this, isLandscape)
        val screenW = resources.configuration.screenWidthDp
        val screenH = resources.configuration.screenHeightDp
        val portraitWidth = minOf(screenW, screenH)
        val halfMargin = FloatingCardGeometry.halfMarginDp(screenW, portraitWidth)
        val kbH = SettingsPreferences.getKeyboardHeightDp(this, isLandscape)
        val cappedKbH = kbH.coerceAtMost((screenH * 8) / 10)
        val cardH = FloatingCardGeometry.fallbackCardHeightDp(
            cappedKbH,
            SettingsPreferences.getKeyboardBottomPaddingDp(this),
        )
        val navBarDp = tryGetNavBarHeightDp(this, window.window)
        val minY = if (isFloatingMode) navBarDp else 0
        val effectiveH = if (isFloatingMode) screenH - tryGetStatusBarHeightDp(this, window.window) else screenH
        val maxY = maxOf(minY, effectiveH - cardH - 20)
        val clampedX = loadedX.coerceIn(-halfMargin, halfMargin)
        val clampedY = loadedY.coerceIn(minY, maxY)
        if (clampedX != loadedX || clampedY != loadedY) {
            SettingsPreferences.setFloatingOffsetX(this, clampedX, isLandscape)
            SettingsPreferences.setFloatingOffsetY(this, clampedY, isLandscape)
        }
        // 边距按当前屏宽收紧：横竖屏/折叠屏切换后旧值可能超出上限（键盘会收到负宽）
        val maxMargin = KeyboardResizeBounds.maxHorizontalMarginDp(screenW)
        uiState.value = uiState.value.copy(
            darkMode = SettingsPreferences.getDarkMode(this),
            themeId = SettingsPreferences.getKeyboardTheme(this),
            isSttEnabled = SettingsPreferences.isSttEnabled(this@XimeInputMethodService),
            keyboardHeightDp = SettingsPreferences.getKeyboardHeightDp(this, isLandscape),
            keyboardBottomPaddingDp = SettingsPreferences.getKeyboardBottomPaddingDp(this),
            keyboardFlushBottom = SettingsPreferences.isKeyboardFlushBottom(this),
            keyboardMarginStartDp = SettingsPreferences.getKeyboardMarginStartDp(this).coerceIn(0, maxMargin),
            keyboardMarginEndDp = SettingsPreferences.getKeyboardMarginEndDp(this).coerceIn(0, maxMargin),
            // 调节进行中的预览值同样收紧（旋转/折叠切换后可能超出新屏宽上限）
            resizePreviewMarginStartDp = uiState.value.resizePreviewMarginStartDp.coerceIn(0, maxMargin),
            resizePreviewMarginEndDp = uiState.value.resizePreviewMarginEndDp.coerceIn(0, maxMargin),
            toolbarButtons = SettingsPreferences.getToolbarButtons(this),
            isFloatingMode = isFloatingMode,
            floatingOffsetX = clampedX,
            floatingOffsetY = clampedY,
        )
    }
    
    private fun registerSharedPrefsListener() {
        val prefs = SettingsPreferences.getPrefsPublic(this)
        sharedPrefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                "dark_mode", "keyboard_theme", "show_bottom_buttons", "keyboard_height_dp", "keyboard_bottom_padding_dp", "keyboard_flush_bottom" -> {
                    loadDarkModePreference()
                    applyWindowBackground()
                }
                "floating_mode", "floating_mode_landscape" -> {
                    loadDarkModePreference()
                    applyWindowBackground()
                }
                "stt_enabled" -> {
                    val sttEnabled = SettingsPreferences.isSttEnabled(this@XimeInputMethodService)
                    uiState.value = uiState.value.copy(isSttEnabled = sttEnabled)
                    // 关闭开关时结束进行中的语音会话
                    if (!sttEnabled && (uiState.value.isVoiceMode || voiceRecordingStarted)) {
                        endVoiceSession()
                    }
                }
                SettingsPreferences.KEY_STT_KEEP_ENGINE_ALIVE -> {
                    // 开启时立即预热模型常驻待命（走 AsrSupport.warmup 注册常驻后端）；
                    // 关闭时不主动销毁，:asr 服务端按同步到的设置恢复空闲回收，
                    // 且下一会话开始时 OfflineAsrBackend 会重新同步设置
                    if (SettingsPreferences.isSttKeepEngineAlive(this@XimeInputMethodService)) {
                        Thread { AsrBackendFactory.warmup(this@XimeInputMethodService) }.start()
                    }
                }
                SettingsPreferences.KEY_SMART_PREDICTION_ENABLED -> onPredictionSettingChanged()
                SettingsPreferences.KEY_CLIPBOARD_SYNC_ENABLED -> updateClipboardSync()
                SettingsPreferences.KEY_CLIPBOARD_SYNC_PLUGIN_ID -> {
                    stopClipboardSync()
                    updateClipboardSync()
                }
                SettingsPreferences.KEY_CLIPBOARD_SYNC_CHANNELS,
                SettingsPreferences.KEY_CLIPBOARD_SYNC_PEERS_REVISION -> {
                    stopClipboardSync()
                    updateClipboardSync()
                }
                SettingsPreferences.KEY_HARDWARE_KEYBOARD_DETECTION_ENABLED -> {
                    hasHardwareKeyboard = SettingsPreferences.isHardwareKeyboardDetectionEnabled(this@XimeInputMethodService) &&
                        resources.configuration.keyboard != android.content.res.Configuration.KEYBOARD_NOKEYS
                    applyCompactMode()
                    applyWindowBackground()
                    updateCursorUpdateMonitoring()
                }
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(sharedPrefsListener)
    }

    /** 设置驱动：智能联想开启时加载联想模型，关闭时卸载。 */
    private fun onPredictionSettingChanged() {
        val enabled = SettingsPreferences.isSmartPredictionEnabled(this)
        if (enabled) {
            serviceScope.launch(Dispatchers.IO) {
                com.kingzcheung.xime.association.AssociationManager.initialize(this@XimeInputMethodService)
            }
        } else {
            com.kingzcheung.xime.association.AssociationManager.release()
        }
    }
    
    private fun saveDarkModePreference(mode: Int) {
        SettingsPreferences.setDarkMode(this, mode)
        uiState.value = uiState.value.copy(darkMode = mode)
    }
    
    fun toggleDarkMode() {
        val currentMode = uiState.value.darkMode
        val newMode = when (currentMode) {
            DARK_MODE_LIGHT -> DARK_MODE_DARK
            DARK_MODE_DARK -> DARK_MODE_LIGHT
            else -> { // DARK_MODE_SYSTEM: 切换到当前系统主题的反面
                if (isDarkTheme()) DARK_MODE_LIGHT else DARK_MODE_DARK
            }
        }
        saveDarkModePreference(newMode)
    }
    
    fun isDarkTheme(): Boolean {
        return when (uiState.value.darkMode) {
            DARK_MODE_DARK -> true
            DARK_MODE_SYSTEM -> {
                val nightModeFlags = resources.configuration.uiMode and
                        android.content.res.Configuration.UI_MODE_NIGHT_MASK
                nightModeFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES
            }
            else -> false
        }
    }

    override fun onCreate() {
        super.onCreate()
        // 允许 IME 窗口绘制到摄像头挖孔/刘海区域（横屏时背景覆盖全屏）
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            window.window?.attributes?.layoutInDisplayCutoutMode =
                android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        savedStateRegistryController.performRestore(null)
        window.window?.decorView?.setViewTreeLifecycleOwner(this)
        window.window?.decorView?.setViewTreeSavedStateRegistryOwner(this)

        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        
        
        FileLogger.init(this)
        KeyTapLogger.init(this)
        KeyTapLogger.enabled = SettingsPreferences.isKeyTapLogEnabled(this)
        KeyTapLogger.schemaProvider = { uiState.value.currentSchemaId }
        FileLogger.i(TAG, "XimeInputMethodService created")
        FileLogger.i(
            TAG,
            "Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}), " +
                "screen=${resources.displayMetrics.widthPixels}x${resources.displayMetrics.heightPixels}@${resources.displayMetrics.density}"
        )
        
        feedbackManager.initialize()
        
        loadDarkModePreference()
        registerSharedPrefsListener()

        initRimeEngine()
        
        serviceScope.launch(Dispatchers.IO) {
            try {
                initClipboardManager()
                initAssociationEngine()
                initSpeechRecognition()

                withContext(Dispatchers.Main) {
                    FileLogger.i(TAG, "Service initialization completed")
                }
            } catch (e: Exception) {
                FileLogger.e(TAG, "Initialization failed: ${e.message}")
            }
        }
    }
    
    private fun initSpeechRecognition() {
        voiceRecognitionHandler.initialize()
    }
    
    private fun initAssociationEngine() {
        predictionManager.initialize()
    }
    
    
    private fun getPredictionFromPlugin(contextText: String) {
        predictionManager.getPrediction(contextText)
    }
    
    private fun initRimeEngine() {
        Log.d(TAG, "initRimeEngine: Starting initialization...")
        
        // 必须在任何异步操作之前同步加载键盘按键配置，
        // 否则 KeyboardLayout 组合时 swipeUp/swipeDown 配置可能尚未就绪，
        // 导致按键上的符号不显示、上滑/下滑手势不触发。
        val configStartAt = android.os.SystemClock.elapsedRealtime()
        runBlocking(Dispatchers.IO) {
            KeysConfigHelper.loadConfig(this@XimeInputMethodService)
        }
        // 冷启动性能基线：超过 100ms 说明配置解析/资产读取又想主线程要时间了
        val configCost = android.os.SystemClock.elapsedRealtime() - configStartAt
        if (configCost > 100L) {
            FileLogger.w(TAG, "initRimeEngine: keys config load blocked main thread ${configCost}ms")
        }

        // 引擎异步就绪前先以持久化方案填充 UI 状态：键盘首帧事件链（InputSessionStarted/
        // AsciiModeChanged）即携带正确 schemaId 推导布局，避免弹出时先渲染全键盘、
        // 引擎就绪后才切九键/笔画的闪烁。引擎实际方案随后由 updateSchemaName 权威覆盖
        uiState.value = uiState.value.copy(
            currentSchemaId = SettingsPreferences.getCurrentSchema(this)
        )
        
        RimeEngine.setDeploymentCallback { isDeploying, message ->
            serviceScope.launch(Dispatchers.Main) {
                uiState.value = uiState.value.copy(
                    isDeploying = isDeploying,
                    deploymentMessage = message
                )
            }
        }
        
        val initJob = serviceScope.launch(Dispatchers.IO) {
            try {
                notifyDeploymentStatus(true, tr(R.string.s_zhengzaichushihua))
                
                val (userDataDir, sharedDataDir) = RimeConfigHelper.initializeRimeDataAsync(this@XimeInputMethodService)
                
                notifyDeploymentStatus(true, tr(R.string.s_zhengzaijiazaishurufayinqing))
                rimeEngine.initialize(userDataDir, sharedDataDir)

                // 冷启动自检：每进程一次；首次安装/产物缺失时内部自动升级为
                // fullCheck 维护，无改动时按顶层 yaml 的 mtime 立即返回。
                // 只有确实缺产物时才提示“正在编译词库”，避免每次冷启动闪一下遮罩。
                val needsBuild = !RimeConfigHelper.isDeploymentComplete(this@XimeInputMethodService)
                if (needsBuild) {
                    notifyDeploymentStatus(true, tr(R.string.s_zhengzaibianyiciku))
                }
                if (!RimeConfigHelper.ensureDeployment(this@XimeInputMethodService)) {
                    FileLogger.e(TAG, "initRimeEngine: ensureDeployment failed, deployment may not have completed")
                }

                // 部署末尾已重建会话；这里只兜底等待（维护超时/引擎未就绪场景）
                val sessionReady = rimeEngine.ensureSession(180_000L)
                if (sessionReady) {
                    Log.d(TAG, "initRimeEngine: Session ready")
                } else {
                    FileLogger.w(TAG, "initRimeEngine: Session not ready after 180s, continuing in background")
                }
                notifyDeploymentStatus(false, "")

                // 恢复备份时若引擎未就绪，自造词快照只落了盘没合并：此处补做一次
                // （librime 按时间戳合并，不会吃掉本机新词）。失败保留标记，下次引擎就绪再试。
                if (SettingsPreferences.isPendingDictMerge(this@XimeInputMethodService)) {
                    val merged = SyncManager.mergePendingSnapshots(this@XimeInputMethodService)
                    FileLogger.i(
                        TAG,
                        "initRimeEngine: pending 自造词快照合并=${merged.getOrNull() ?: "失败"}"
                    )
                    if (merged.isSuccess) SettingsPreferences.setPendingDictMerge(this@XimeInputMethodService, false)
                }

                withContext(Dispatchers.Main) {
                    val savedSchema = SettingsPreferences.getCurrentSchema(this@XimeInputMethodService)
                    val availableSchemas = rimeEngine.getAvailableSchemas()
                    val currentSchema = rimeEngine.getCurrentSchema()
                    Log.d(TAG, "initRimeEngine: currentSchema=$currentSchema, savedSchema=$savedSchema, availableSchemas=${availableSchemas.joinToString()}")
                    
                    when {
                        isHandwritingSchema(savedSchema) -> {
                            // 手写方案：不要调 rimeEngine.switchSchema（Rime 没有手写引擎），
                            // 也不要覆盖 savedSchema（由 onStartInput 恢复 UI）
                            Log.d(TAG, "initRimeEngine: savedSchema is handwriting, keeping current Rime schema")
                            // UI 布局恢复：冷启动时第一次 onStartInput 先于引擎初始化完成，
                            // RimeEngine.isInitialized()=false 会跳过 handwriting UI 恢复，
                            // 此处必须补切，否则第一次弹出键盘停留在默认全键盘
                            val hwDir = com.kingzcheung.xime.model.ModelStorage.getModelDir(
                                this@XimeInputMethodService, "ochwpro"
                            )
                            com.kingzcheung.xime.model.ModelStorage.migrateLegacyForModel(
                                this@XimeInputMethodService, "ochwpro"
                            )
                            val modelOk = java.io.File(hwDir, "ochwpro.onnx").exists() &&
                                java.io.File(hwDir, "char_index.json").exists()
                            if (modelOk) {
                                val page = keyboardViewModel.page.value
                                val alreadyHandwriting = page is com.kingzcheung.xime.keyboard.KeyboardPage.Main &&
                                    page.type == com.kingzcheung.xime.keyboard.MainType.HANDWRITING
                                if (!alreadyHandwriting) {
                                    keyboardViewModel.switchMain(com.kingzcheung.xime.keyboard.MainType.HANDWRITING)
                                }
                                // 手写模型按"用键盘时加载"管理：不在此预载，
                                // HandwritingKeyboardLayout 创建时（LaunchedEffect）负责加载
                            } else {
                                FileLogger.w(TAG, "initRimeEngine: handwriting model missing, keep full keyboard")
                                android.widget.Toast.makeText(
                                    this@XimeInputMethodService,
                                    tr(R.string.s_qingxianxiazaishouxiemoxing),
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                        savedSchema in availableSchemas -> {
                            // 即使 savedSchema == currentSchema 也要调用 switchSchema，
                            // 因为 nativeCreateSession 后 schema 的 processor/translator 等
                            // 可能未完全初始化，switchSchema 会触发完整的初始化流程
                            Log.d(TAG, "initRimeEngine: Switching to saved schema: $savedSchema")
                            schemaController.applyPageSizeSetting(savedSchema)
                            rimeEngine.switchSchema(savedSchema)
                        }
                        SchemaManager.isSchemaCompiled(this@XimeInputMethodService, savedSchema) -> {
                            Log.d(TAG, "initRimeEngine: Schema compiled but not in get_schema_list, switching anyway")
                            schemaController.applyPageSizeSetting(savedSchema)
                            rimeEngine.switchSchema(savedSchema)
                        }
                        availableSchemas.isNotEmpty() -> {
                            // savedSchema 不可用且未编译，退而求其次用第一个可用方案
                            val fallbackSchema = availableSchemas.first()
                            Log.d(TAG, "initRimeEngine: savedSchema '$savedSchema' not available, falling back to '$fallbackSchema'")
                            schemaController.applyPageSizeSetting(fallbackSchema)
                            rimeEngine.switchSchema(fallbackSchema)
                            SchemeStore.setCurrent(this@XimeInputMethodService, fallbackSchema)
                        }
                    }
                    
                    sessionController.updateSchemaName()
                    // onStartInput 在部署进行中会跳过 schema 切换与选项恢复，
                    // 部署完成后这里补齐 UI 状态，保证键盘可用
                    sessionController.restorePersistedSchemaOptions()
                    updateUI()
                    Log.d(TAG, "initRimeEngine: Rime engine initialized successfully")
                }
            } catch (e: Exception) {
                FileLogger.e(TAG, "initRimeEngine: Failed to initialize Rime engine", e)
                notifyDeploymentStatus(false, tr(R.string.s_chushihuashibai))
            }
        }
        
        // Watchdog: force-clear loading state after 190s
        // withTimeout cannot cancel native JNI calls; if rimeEngine.initialize() hangs
        // in librime, the IO coroutine would block forever. This watchdog ensures the
        // user is never permanently stuck on the loading screen.
        // 首次编译最多等 120s + ensureSession 60s + 10s 缓冲
        serviceScope.launch(Dispatchers.Main) {
            delay(190_000L)
            if (uiState.value.isDeploying) {
                FileLogger.w(TAG, "initRimeEngine: Watchdog triggered - native init appears stuck, forcing loading state cleared")
                uiState.value = uiState.value.copy(
                    isDeploying = false,
                    deploymentMessage = tr(R.string.s_chushihuachaoshi_qingzhongqish_4e17f)
                )
            }
        }
    }
    
    internal fun notifyDeploymentStatus(isDeploying: Boolean, message: String) {
        serviceScope.launch(Dispatchers.Main) {
            uiState.value = uiState.value.copy(
                isDeploying = isDeploying,
                deploymentMessage = message
            )
        }
    }
    
    private fun initClipboardManager() {
        Log.d(TAG, "initClipboardManager: Starting initialization...")
        try {
            clipboardManager = ClipboardManager.getInstance(this)
            clipboardItemsState.value = clipboardManager.clipboardItems.value
            quickSendItemsState.value = clipboardManager.quickSendItems.value

            serviceScope.launch {
                clipboardManager.clipboardItems.collect { items ->
                    clipboardItemsState.value = items
                }
            }
            serviceScope.launch {
                clipboardManager.quickSendItems.collect { items ->
                    quickSendItemsState.value = items
                    // 快捷发送列表变更 → 插件事件（仅投递给 manifest 声明
                    // capabilities.events 含 quick_send_changed 的插件）
                    PluginManager.dispatchEvent(
                        com.kingzcheung.xime.plugin.core.js.PluginEvent(
                            com.kingzcheung.xime.plugin.core.js.PluginEvent.TYPE_QUICK_SEND_CHANGED,
                            mapOf(com.kingzcheung.xime.plugin.core.js.PluginEvent.FIELD_COUNT to items.size)
                        )
                    )
                }
            }
            startClipboardSyncIfEnabled()
            serviceScope.launch {
                PluginManager.pluginInstancesFlow.collect {
                    updateClipboardSync()
                    refreshToolbarPluginButtons()
                    closeToolPanelIfPluginGone()
                }
            }
            Log.d(TAG, "initClipboardManager: Clipboard manager initialized successfully")
        } catch (e: Exception) {
            FileLogger.e(TAG, "initClipboardManager: Failed to initialize clipboard manager", e)
        }
    }

    private fun startClipboardSyncIfEnabled() {
        if (channelJob != null) return
        try {
            if (!SettingsPreferences.isClipboardSyncEnabled(this)) {
                Log.d(TAG, "Clipboard sync disabled in settings")
                return
            }
            val channels = SettingsPreferences.getClipboardSyncChannels(this)
            if (channels.isEmpty()) {
                Log.d(TAG, "未选择同步通道")
                return
            }
            // 有 p2p 通道才需要起节点：插件通道自带 HTTP，与配对无关
            if (channels.contains(ChannelPolicy.CHANNEL_P2P)) {
                P2pSyncController.start(this)
            }
            channelHealth.started(System.currentTimeMillis())
            activeChannel = null
            channelSwitchedAt = 0L
            channelJob = serviceScope.launch {
                while (isActive) {
                    delay(2_000)
                    tickChannels()
                }
            }
            // 首通道不必等第一个 tick：启动即决策，否则前 2 秒是空窗
            tickChannels()
            Log.d(TAG, "Clipboard sync started: channels=$channels")
        } catch (e: Exception) {
            FileLogger.e(TAG, "Failed to start clipboard sync", e)
        }
    }

    /**
     * 按插件 id 建 bridge；不传 id 时用当前偏好的插件。
     *
     * 通道与功能解耦后，插件只是「通道」的一种实现：同一份构造逻辑既要给
     * 「用户只选了一个插件」用，也要给「多通道切换」用。
     */
    private fun createPluginClipboardBridge(pluginId: String? = null): ClipboardSyncBridge? {
        val enabled = ExtensionManager.getEnabledClipboardSyncPlugins(this)
        if (enabled.isEmpty()) return null
        val preferredId = pluginId ?: SettingsPreferences.getClipboardSyncPluginId(this)
        // 与插件管理页共用同一判定规则（ActivePluginSelection），避免"引擎在跑、页面显示未使用"
        val resolvedId = ActivePluginSelection.resolve(preferredId, enabled.map { it.first })
        val selected = enabled.firstOrNull { it.first == resolvedId } ?: enabled.first()
        if (pluginId == null && resolvedId != preferredId) {
            SettingsPreferences.setClipboardSyncPluginId(this, selected.first)
            Log.d(TAG, "Clipboard sync plugin id resolved: '$preferredId' -> '${selected.first}'")
        }
        // 能力声明校验：未声明同步协议的插件不启动（manifest.capabilities.clipboard_sync.protocols）
        val clipboardSyncCapabilities = ExtensionManager.getAllInstalledPlugins()
            .firstOrNull { it.id == selected.first }
            ?.capabilities?.clipboardSync
        if (clipboardSyncCapabilities?.protocols.isNullOrEmpty()) {
            FileLogger.w(TAG, "Clipboard sync plugin ${selected.first} 未声明同步协议，拒绝启动")
            return null
        }
        val syncConfigStore = PluginManager.configStoreFactory
            .create(applicationContext as android.app.Application, selected.first)
        return ClipboardSyncBridge(
            clipboardManager,
            selected.second,
            pluginId = selected.first,
            // 未声明 attachments 的插件自动降级为仅文本同步（图片不推送、远端图片不落盘）
            supportsAttachments = clipboardSyncCapabilities.attachments,
            pullIntervalSeconds = {
                syncConfigStore.get(ClipboardSyncBridge.CONFIG_KEY_PULL_INTERVAL_SECONDS)
            }
        )
    }

    /** 每 2 秒采一次健康度，按通道列表决定是否换通道。 */
    private fun tickChannels() {
        val now = System.currentTimeMillis()
        val channels = SettingsPreferences.getClipboardSyncChannels(this)
        if (channels.isEmpty()) {
            stopClipboardSync()
            return
        }
        // 非 p2p 活跃时 P2P 事件没人消费：主动排空只为刷新连接状态，内容丢弃
        if (activeChannel != ChannelPolicy.CHANNEL_P2P) {
            P2pSyncController.pollRemote()
        }
        channelHealth.note(P2pSyncController.isConnected, now)
        val dwellOk = channelSwitchedAt == 0L ||
            now - channelSwitchedAt >= ChannelPolicy.MIN_DWELL_MS
        val want = ChannelPolicy.decide(channels, activeChannel, channelHealth, dwellOk, now)
        if (want == null || want == activeChannel) return
        val from = activeChannel ?: "无"
        if (switchChannel(want)) {
            channelSwitchedAt = now
            Log.d(TAG, "同步通道 $from → $want")
        } else {
            Log.d(TAG, "同步通道 $from → $want 建立失败，下一轮重试")
        }
    }

    /** 切换通道：释放旧 bridge（杜绝双推）→ 建新的 → 补拉一次并把当前剪贴板补推出去。 */
    private fun switchChannel(channel: String): Boolean {
        p2pPullJob?.cancel()
        p2pPullJob = null
        clipboardSyncBridge?.release()
        clipboardSyncBridge = null

        val bridge = if (channel == ChannelPolicy.CHANNEL_P2P) {
            ClipboardSyncBridge(
                clipboardManager,
                P2pClipboardPlugin(),
                pluginId = P2pSyncController.PLUGIN_ID,
                supportsAttachments = false,
                // 直连没有插件配置：2 秒轮询一次事件队列
                pullIntervalSeconds = { "2" }
            )
        } else {
            createPluginClipboardBridge(channel)
        } ?: return false

        bridge.start()
        clipboardSyncBridge = bridge
        activeChannel = channel
        if (channel == ChannelPolicy.CHANNEL_P2P) startP2pPullLoop()
        // 新通道还没见过当前内容：不补推的话，切换瞬间正在同步的那一条会漏在旧通道上
        bridge.pushCurrent()
        uiState.value = uiState.value.copy(clipboardSyncEnabled = true)
        return true
    }

    private fun stopClipboardSync() {
        channelJob?.cancel()
        channelJob = null
        activeChannel = null
        channelSwitchedAt = 0L
        p2pPullJob?.cancel()
        p2pPullJob = null
        clipboardSyncBridge?.release()
        clipboardSyncBridge = null
        P2pSyncController.stop()
        uiState.value = uiState.value.copy(clipboardSyncEnabled = false)
    }

    private fun startP2pPullLoop() {
        p2pPullJob?.cancel()
        p2pPullJob = serviceScope.launch {
            while (isActive) {
                delay(2_000)
                val bridge = clipboardSyncBridge ?: break
                if (bridge.pluginId != P2pSyncController.PLUGIN_ID) break
                bridge.pullOnce()
            }
        }
    }

    /** 剪贴板同步设置或插件状态变化时调用，按条件动态启停。 */
    private fun updateClipboardSync() {
        if (!::clipboardManager.isInitialized) return
        val enabled = SettingsPreferences.isClipboardSyncEnabled(this)
        val channels = SettingsPreferences.getClipboardSyncChannels(this)
        if (!enabled || channels.isEmpty()) {
            stopClipboardSync()
            return
        }
        // 通道集合变了（勾选/取消、插件装卸）→ 整体重建，避免留下半套状态
        val needRestart = channelJob == null ||
            activeChannel == null ||
            !channels.contains(activeChannel) ||
            (activeChannel != ChannelPolicy.CHANNEL_P2P &&
                ExtensionManager.getEnabledClipboardSyncPlugins(this).none { it.first == activeChannel })
        if (needRestart) {
            stopClipboardSync()
            startClipboardSyncIfEnabled()
        }
    }

    /**
     * 刷新已启用插件声明的工具栏按钮到 uiState（插件启用/加载/卸载变化时调用）。
     * 两层显示控制的第一层：只有启用插件的按钮进入候选池；toolbar_buttons 偏好决定最终显示。
     */
    private fun refreshToolbarPluginButtons() {
        serviceScope.launch(Dispatchers.IO) {
            val buttons = ExtensionManager.getAllInstalledPlugins()
                .filter { SettingsPreferences.isPluginEnabled(this@XimeInputMethodService, it.id) }
                .flatMap { info ->
                    info.toolbarButtons.map { btn ->
                        ToolbarButtonItem.Plugin(
                            id = btn.id,
                            label = btn.label.ifBlank { btn.id },
                            icon = ExtensionManager.extractToolbarButtonIcon(
                                this@XimeInputMethodService, info.id, info, btn.icon
                            ) ?: ExtensionManager.extractPluginManifestIcon(this@XimeInputMethodService, info),
                            pluginId = info.id,
                            action = btn.action,
                        )
                    }
                }
            withContext(Dispatchers.Main) {
                uiState.value = uiState.value.copy(toolbarPluginButtons = buttons)
            }
        }
    }

    /** 面板打开时记录的输入框选区起止（上屏前恢复以替换原选区）。 */
    private var toolPanelSelection: Pair<Int, Int>? = null

    /** 面板生成轮询任务（流式生成期间持续刷新候选）。 */
    private var toolPanelPollJob: Job? = null

    /** 面板 loading 延迟显示任务：快速动作（互换语言等）不闪进度条、面板高度不跳动。 */
    private var toolPanelLoadingJob: Job? = null

    /**
     * 延迟显示面板 loading 指示（标题栏小圈）：阈值内完成的快速动作（本地互换、快速插件）
     * 全程不显示，避免指示器闪烁；慢动作（网络类 onAction / 生成）超时后照常反馈。
     * 面板重开（epoch 递增）后过期自动作废。
     */
    private fun scheduleToolPanelLoading(epoch: Long) {
        toolPanelLoadingJob?.cancel()
        toolPanelLoadingJob = serviceScope.launch {
            delay(TOOL_PANEL_LOADING_SHOW_DELAY_MS)
            if (uiState.value.toolPanelRequestEpoch == epoch && uiState.value.toolPanelVisible) {
                uiState.value = uiState.value.copy(toolPanelLoading = true)
            }
        }
    }

    /**
     * 插件工具栏按钮 action=open_panel 的宿主入口：打开该插件的通用面板。
     * 记录选区、按优先级收集上下文预填、向插件取初始面板状态并渲染。
     */
    internal fun openToolPanel(pluginId: String) {
        if (uiState.value.isFloatingMode ||
            resources.configuration.screenWidthDp > resources.configuration.screenHeightDp
        ) {
            Toast.makeText(this, tr(R.string.s_gongjumianbanbuzhichizaixuanfu_69e6b), Toast.LENGTH_SHORT).show()
            return
        }
        if (uiState.value.showQuickSendForm) {
            uiState.value = uiState.value.copy(
                showQuickSendForm = false,
                quickSendFormFocused = false,
                quickSendCodeFocused = false,
                quickSendEditingItemId = null,
                quickSendEditingItemText = "",
                quickSendEditingItemCode = "",
            )
            QuickSendFormEditTextHolder.editText = null
            QuickSendFormCodeEditTextHolder.editText = null
        }
        // 打开面板前清理宿主输入框残留输入态（未上屏的拼音/英文），
        // 避免旧组合混入面板输入、或面板关闭后覆盖宿主输入框中段文字。
        val pending = candidateState.value
        if (pending.isComposing || pending.inputText.isNotEmpty() || pending.pendingEnglishText.isNotEmpty()) {
            rimeEngine.clearComposition()
            endComposingInputBox()
            candidateState.value = candidateState.value.copy(
                candidates = emptyList(),
                candidateComments = emptyList(),
                associationCandidates = emptyList(),
                pendingEnglishText = "",
                inputText = "",
                candidateActions = emptyList(),
                preeditText = "",
                isComposing = false,
                isShowingRecentClipboard = false,
                hasNextPage = false,
                hasPrevPage = false
            )
        }
        toolPanelSelection = readCurrentSelection()
        // 每次打开都是新会话：清空用户编辑标记，允许宿主回填一次 prefill
        ToolPanelEditTextHolder.userEdited = false
        val contextText = collectToolPanelContext()
        val pluginName = ExtensionManager.getAllInstalledPlugins()
            .firstOrNull { it.id == pluginId }?.name ?: pluginId
        val display = ExtensionManager.getAllInstalledPlugins()
            .firstOrNull { it.id == pluginId }?.capabilities?.tool?.display
        val epoch = uiState.value.toolPanelRequestEpoch + 1
        uiState.value = uiState.value.copy(
            toolPanelVisible = true,
            toolPanelInputFocused = display != ToolResult.PASSIVE,
            toolPanelPluginId = pluginId,
            toolPanelTitle = pluginName,
            toolPanelPrefillText = contextText,
            toolPanelItems = emptyList(),
            toolPanelDisplay = display?.name,
            toolPanelUiNodes = null,
            toolPanelLoading = false,
            toolPanelRequestEpoch = epoch,
            enterKeyText = if (display == ToolResult.PASSIVE) tr(R.string.s_fasong) else tr(R.string.s_shengcheng),
        )
        scheduleToolPanelLoading(epoch)
        serviceScope.launch(Dispatchers.IO) {
            // runCatching：插件异常（超时/中毒/网络失败）时不卡 loading，面板恢复可交互
            val state = runCatching {
                (ExtensionManager.getPluginById(pluginId) as? ToolPlugin)
                    ?.getPanelState(contextText)
            }.getOrNull()
            // inputText 契约：插件未返回 = 沿用上下文（适配器已解析）；
            // 返回空串 = 插件明确要求空输入框（如翻译插件拒绝剪贴板预填）
            val prefill = state?.inputText ?: contextText
            withContext(Dispatchers.Main) {
                if (uiState.value.toolPanelRequestEpoch != epoch || !uiState.value.toolPanelVisible) {
                    return@withContext
                }
                toolPanelLoadingJob?.cancel()
                uiState.value = uiState.value.copy(
                    toolPanelPrefillText = prefill,
                    toolPanelItems = state?.items ?: emptyList(),
                    toolPanelUiNodes = state?.ui,
                    toolPanelLoading = false,
                )
            }
        }
        if (display == ToolResult.PASSIVE) {
            // 纯展示面板与表情/符号同级：Overlay 全屏覆盖键盘，不撑高候选栏上方区域
            keyboardViewModel.showOverlay(OverlayRoute.ToolPanel)
        }
    }

    /**
     * 面板 action（InfoPanel 按钮 / direct 控件行按钮，如互换语言）：通知插件后单次重拉
     * getPanelState 刷新 ui 节点（action 改变数据后面板立即反映）。
     * 先置 loading 再执行：同步生成（插件 onPanelAction 阻塞返回）期间面板显示加载态。
     * 上下文与打开面板/生成时同口径（最近一次 prefill），避免 ai-reply 这类
     * "inputText 变化即重置缓存"的插件在按钮动作后被空上下文清状态。
     */
    internal fun dispatchToolPanelAction(actionId: String) {
        val pluginId = uiState.value.toolPanelPluginId
        val epoch = uiState.value.toolPanelRequestEpoch
        val contextText = uiState.value.toolPanelPrefillText
        // 延迟显示 loading：本地快动作（如互换语言）不闪指示器
        scheduleToolPanelLoading(epoch)
        serviceScope.launch(Dispatchers.IO) {
            val plugin = ExtensionManager.getPluginById(pluginId) as? ToolPlugin ?: return@launch
            // runCatching：插件异常（超时/中毒）时不卡 loading，面板恢复可交互
            val state = runCatching {
                plugin.onPanelInput("", contextText)
                plugin.onPanelAction(actionId)
                plugin.getPanelState(contextText)
            }.getOrNull()
            toolPanelLoadingJob?.cancel()
            withContext(Dispatchers.Main) {
                if (uiState.value.toolPanelRequestEpoch == epoch && uiState.value.toolPanelVisible) {
                    uiState.value = uiState.value.copy(
                        toolPanelUiNodes = state?.ui,
                        toolPanelItems = state?.items ?: uiState.value.toolPanelItems,
                        toolPanelLoading = state?.loading ?: false,
                    )
                }
            }
        }
    }

    /**
     * 控件行字段变更（文本输入/下拉选择）：实时通知插件（key = ui 节点 key）。
     * 插件自行保存状态，宿主不代存；UI 同步返回，插件侧由 JsScriptRuntime 全量捕获异常。
     */
    internal fun onToolPanelFieldInput(key: String, value: String) {
        val pluginId = uiState.value.toolPanelPluginId
        serviceScope.launch(Dispatchers.IO) {
            runCatching {
                (ExtensionManager.getPluginById(pluginId) as? ToolPlugin)?.onPanelInput(key, value)
            }
        }
    }

    internal fun closeToolPanel() {        toolPanelSelection = null
        stopToolPanelPoll()
        // 面板相关 Overlay 页面（ToolPanel 纯展示页）开着时联动关闭
        val page = keyboardViewModel.page.value
        if (page is com.kingzcheung.xime.keyboard.KeyboardPage.Overlay &&
            page.route == OverlayRoute.ToolPanel
        ) {
            keyboardViewModel.closeOverlay()
        }
        uiState.value = uiState.value.copy(
            toolPanelVisible = false,
            toolPanelInputFocused = false,
            toolPanelPluginId = "",
            toolPanelTitle = "",
            toolPanelPrefillText = "",
            toolPanelItems = emptyList(),
            toolPanelDisplay = null,
            toolPanelUiNodes = null,
            toolPanelLoading = false,
            enterKeyText = tr(R.string.s_fasong),
        )
        ToolPanelEditTextHolder.editText = null
        ToolPanelEditTextHolder.main = null
        ToolPanelEditTextHolder.userEdited = false
        toolPanelLoadingJob?.cancel()
    }

    /**
     * 面板候选条目上屏：有选区时先恢复选区再提交（替换原选区），无选区时光标处追加。
     * 直接经 InputConnection 提交，不走 commitText 重定向（避免注入回面板输入框）。
     */
    internal fun commitToolPanelItem(text: String) {
        val pluginId = uiState.value.toolPanelPluginId
        val itemId = uiState.value.toolPanelItems.firstOrNull { it.text == text }?.id ?: text
        serviceScope.launch(Dispatchers.IO) {
            (ExtensionManager.getPluginById(pluginId) as? ToolPlugin)?.onPanelItemClick(itemId)
        }
        val ic = currentInputConnection ?: return
        toolPanelSelection?.let { (start, end) ->
            runCatching { ic.setSelection(start, end) }
        }
        ic.commitText(text, 1)
        if (isChineseMode) {
            predictionManager.appendCommittedText(text)
            predictionManager.recordInput(text)
        }
        closeToolPanel()
    }

    /**
     * 面板触发生成：通知插件输入变化并触发 generate，异步轮询取回最新面板状态。
     * 同步生成（智能回复）阻塞返回后一次取回；流式生成（帮写）期间插件 loading=true，
     * 宿主持续轮询刷新，直到 loading 结束或面板关闭。
     * 代际号防旧结果回填：新请求/重开会递增 epoch，旧结果回来时检测到已过期则丢弃。
     */
    internal fun triggerToolPanelGenerate() {
        val pluginId = uiState.value.toolPanelPluginId
        // passive 纯展示面板：无生成语义，enter 不触发（数据由事件驱动 + InfoPanel 点击 action 刷新）
        if (uiState.value.toolPanelDisplay == ToolResult.PASSIVE.name) {
            return
        }
        // 使用前授权检测：插件有未授权网络域名时先引导授权，不发起请求
        if (!com.kingzcheung.xime.plugin.PluginNetworkAuthHelper.ensureAuthorized(this, pluginId)) {
            return
        }
        // 生成取词固定读主输入框（控件行字段聚焦时按键路由指向字段本身，不影响生成上下文）
        val inputText = ToolPanelEditTextHolder.main?.text?.toString() ?: ""
        // 捕获当前代际号（openToolPanel 时递增）。轮询期间持续对比：
        // 面板被重新打开（epoch 递增）即视为过期，丢弃本轮结果。
        val epoch = uiState.value.toolPanelRequestEpoch
        val epochStartTime = System.currentTimeMillis()
        toolPanelPollJob?.cancel()
        toolPanelPollJob = serviceScope.launch(Dispatchers.IO) {
            val plugin = ExtensionManager.getPluginById(pluginId) as? ToolPlugin
            plugin?.onPanelInput("", inputText)
            plugin?.onPanelAction("generate")
            while (uiState.value.toolPanelVisible) {
                val state = plugin?.getPanelState(inputText) ?: break
                val items = state.items
                val loading = state.loading
                withContext(Dispatchers.Main) {
                    if (uiState.value.toolPanelRequestEpoch == epoch) {
                        // 轮询接管 loading（插件报告），取消尚未触发的延迟显示
                        toolPanelLoadingJob?.cancel()
                        uiState.value = uiState.value.copy(
                            toolPanelItems = items,
                            toolPanelLoading = loading,
                        )
                    }
                }
                if (!loading) break
                delay(200)
            }
            // 结果交互：生成结束后按结果显示方式决策——
            //   display=DIRECT → 直接上屏替换选区并关闭面板（AI 翻译/帮写等单结果场景，无需点击）
            //   display=PASSIVE → 面板本身全屏展示 items（InfoPanel 点选上屏），无需分派
            //   display=null（未声明）→ 直接上屏（旧行为为按数量兜底开页面，页面已并入 passive 面板）
            //   空结果 → 保持面板（用户可重新生成）
            withContext(Dispatchers.Main) {
                if (uiState.value.toolPanelVisible) {
                    val items = uiState.value.toolPanelItems
                    when {
                        items.isEmpty() -> {
                            // 空结果：静默失败。原因已记录到 PluginErrorLog
                            // （插件中心错误弹窗 / 设置→日志查看器可查看），不打断用户。
                            com.kingzcheung.xime.plugin.core.security.PluginErrorLog
                                .getLastError(pluginId)
                                ?.let { lastError ->
                                    FileLogger.w(
                                        TAG,
                                        "tool panel generate empty result, plugin error: ${
                                            com.kingzcheung.xime.plugin.core.security.PluginErrorLog
                                                .userMessage(lastError)
                                        } ${lastError.message}"
                                    )
                                }
                        }
                        else -> commitToolPanelItem(items[0].text)
                    }
                }
            }
        }
    }

    private fun stopToolPanelPoll() {
        toolPanelPollJob?.cancel()
        toolPanelPollJob = null
    }

    /**
     * 面板所属插件被禁用/卸载时自动关闭面板（工具栏按钮候选池同步移除，
     * toolbar_buttons 偏好中残留 id 匹配不到自然不显示，无需清理偏好）。
     */
    private fun closeToolPanelIfPluginGone() {
        val state = uiState.value
        if (!state.toolPanelVisible) return
        val pluginId = state.toolPanelPluginId
        if (pluginId.isBlank()) return
        val stillEnabled = ExtensionManager.getAllInstalledPlugins().any {
            it.id == pluginId && SettingsPreferences.isPluginEnabled(this, it.id)
        }
        if (!stillEnabled) {
            closeToolPanel()
        }
    }

    /** 读取当前输入框选区（起止不等时返回，供上屏替换原选区）。 */
    private fun readCurrentSelection(): Pair<Int, Int>? {
        val ic = currentInputConnection ?: return null
        return runCatching {
            val req = android.view.inputmethod.ExtractedTextRequest()
            val extracted = ic.getExtractedText(req, 0)
            if (extracted != null && extracted.selectionStart >= 0 && extracted.selectionEnd > extracted.selectionStart) {
                Pair(extracted.selectionStart, extracted.selectionEnd)
            } else null
        }.getOrNull()
    }

    /** 收集面板上下文：仅选中文本；未选中时返回空串（不预填输入框全文/剪贴板，待用户自行输入）。 */
    /**
     * 工具面板上下文收集（选区 > 输入框选区 > 剪贴板）：
     * 对方消息通常来自聊天 App 复制而非输入框选区，剪贴板兜底是 AI 回复等
     * 插件拿到上下文的关键路径（插件契约见 plugins/ai-reply/main.ts）。
     */
    private fun collectToolPanelContext(): String {
        val ic = currentInputConnection
        if (ic != null) {
            runCatching {
                val sel = ic.getSelectedText(0)?.toString()
                if (!sel.isNullOrBlank()) return sel
            }
            runCatching {
                val req = android.view.inputmethod.ExtractedTextRequest()
                val extracted = ic.getExtractedText(req, 0)
                if (extracted != null && extracted.selectionStart >= 0 && extracted.selectionEnd > extracted.selectionStart) {
                    val t = extracted.text?.toString()
                    if (t != null) {
                        val s = extracted.selectionStart.coerceIn(0, t.length)
                        val e = extracted.selectionEnd.coerceIn(s, t.length)
                        if (e > s) return t.substring(s, e)
                    }
                }
            }
        }
        // 剪贴板兜底：无选区/无输入连接时取系统剪贴板
        runCatching {
            if (::clipboardManager.isInitialized) {
                clipboardManager.getCurrentClipboardText()?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return ""
    }

    private fun ensureClipboardManagerInitialized() {
        if (!::clipboardManager.isInitialized) {
            Log.d(TAG, "ensureClipboardManagerInitialized: Initializing clipboard manager synchronously")
            try {
                clipboardManager = ClipboardManager.getInstance(this)
                clipboardItemsState.value = clipboardManager.clipboardItems.value
                quickSendItemsState.value = clipboardManager.quickSendItems.value
                Log.d(TAG, "ensureClipboardManagerInitialized: Clipboard manager initialized")
            } catch (e: Exception) {
                FileLogger.e(TAG, "ensureClipboardManagerInitialized: Failed to initialize clipboard manager", e)
            }
        }
    }

    override fun onCreateInputView(): View {
        keyboardContainer = VoiceKeyboardContainer(
            context = this,
            uiStateProvider = { uiState.value },
            onUiStateChanged = { newState -> uiState.value = newState },
            onPerformVibration = { view -> feedbackManager.hapticFeedback(view) },
            onPerformUndo = { pendingVoiceAction = { textCommit.performUndo() } },
            onPerformSearch = { pendingVoiceAction = { textCommit.performSearch() } },
            onStopRecognition = {
                endVoiceSession()
            },
            isRecording = { voiceRecordingStarted },
            setRecording = { voiceRecordingStarted = it },
            onVoiceDismiss = {
                val action = pendingVoiceAction
                pendingVoiceAction = null
                // 滑到左/右按钮抬手＝撤销/发送：动作执行前先封口。
                // 动作=发送时收尾等待中的最终结果会落在发送之后（内容重复/错位）；
                // 动作=撤销时也需先冲刷，撤销按"已上屏文本"计数才准。
                if (action != null) voiceRecognitionHandler.sealPendingForSend()
                action?.invoke()
                endVoiceSession()
            },
            onTouchCancel = {
                uiState.value = uiState.value.copy(
                    swipeCancelEpoch = uiState.value.swipeCancelEpoch + 1
                )
            }
        )
        // 编码气泡绘制在候选栏上方（栏外，drawBehind 负坐标）：insets 重构后容器
        // 物理高度 = Compose 内容总高（gravity BOTTOM），候选栏紧贴容器顶边，
        // 气泡落在容器顶边之外——关闭容器裁剪，气泡才能画进 inputArea 的空白区。
        // 仅影响越界绘制裁剪，不触碰容器高度/insets 计算路径。
        keyboardContainer.clipChildren = false

        bottomInsetPxState.value = getActiveBottomInsetPx(window.window)
        horizontalInsetPxState.value = getActiveHorizontalInsetsPx(window.window)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            keyboardContainer.setOnApplyWindowInsetsListener { v, insets ->
                val px = extractBottomInset(insets)
                if (px != bottomInsetPxState.value) {
                    bottomInsetPxState.value = px
                }
                val h = extractHorizontalInsets(insets)
                if (h != horizontalInsetPxState.value) {
                    horizontalInsetPxState.value = h
                }
                v.onApplyWindowInsets(insets)
            }
        }
        
        val composeView = ComposeView(localizedContext()).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            composeViewRef = this
            // 键盘调节的半透明遮罩要画到 composeView 顶边之外（键盘上方的应用区域）：
            // ComposeView 默认 clipChildren=true 会把越界内容裁掉，这里必须关闭
            clipChildren = false
            setContent {
                val cand = candidateState.value
                val state = uiState.value
                val page by keyboardViewModel.page.collectAsState(com.kingzcheung.xime.keyboard.KeyboardPage.Main(com.kingzcheung.xime.keyboard.MainType.FULL))
                val isHandwritingMode = (page as? com.kingzcheung.xime.keyboard.KeyboardPage.Main)?.type == com.kingzcheung.xime.keyboard.MainType.HANDWRITING
                val isDarkTheme = isDarkTheme()
                val screenHeightDp = resources.configuration.screenHeightDp
                val physicalScreenDp = (resources.displayMetrics.heightPixels / resources.displayMetrics.density).roundToInt()
                val statusBarHeightDp = tryGetStatusBarHeightDp(this@XimeInputMethodService, window.window)
                val navBarHeightDp = tryGetNavBarHeightDp(this@XimeInputMethodService, window.window)
                val visibleNavBarHeightDp = tryGetVisibleNavBarHeightDp(this@XimeInputMethodService, window.window)
                // 用物理屏幕高度减去状态栏，保证不同 Android 版本一致
                val effectiveScreenH = if (state.isFloatingMode) physicalScreenDp - statusBarHeightDp else screenHeightDp
                val windowVisibleHeightDp = effectiveScreenH
                val navBarAlreadyExcluded = (physicalScreenDp - screenHeightDp) >= (navBarHeightDp + statusBarHeightDp - 3)
                val floatingMinY = if (navBarAlreadyExcluded) 0 else visibleNavBarHeightDp

                val screenWidthDp = resources.configuration.screenWidthDp
                val screenIsLandscape = screenWidthDp > screenHeightDp
                val portraitScreenHeightDp = if (screenIsLandscape) screenWidthDp else screenHeightDp
                val isLandscape = !state.isFloatingMode && screenIsLandscape
                val orientationHeight = if (state.isFloatingMode) {
                    val prefs = SettingsPreferences.getPrefsPublic(this@XimeInputMethodService)
                    val storedPortrait = prefs.getInt("keyboard_height_dp", -1)
                    if (storedPortrait > 0) storedPortrait else {
                        val storedLandscape = prefs.getInt("keyboard_height_dp_landscape", -1)
                        if (storedLandscape > 0) storedLandscape else portraitScreenHeightDp * SettingsPreferences.DEFAULT_KEYBOARD_HEIGHT_PERCENT / 100
                    }
                } else {
                    SettingsPreferences.getKeyboardHeightDp(this@XimeInputMethodService, screenIsLandscape)
                }
                val displayHeight = orientationHeight.coerceAtMost((if (state.isFloatingMode) portraitScreenHeightDp else screenHeightDp) * 8 / 10)
                val keyboardHeight = if (state.showKeyboardResize) {
                    if (screenIsLandscape) (screenHeightDp * 7) / 10 else displayHeight.coerceAtLeast(screenHeightDp / 2)
                } else if (isHandwritingMode) {
                    screenHeightDp / 2
                } else {
                    displayHeight
                }
                val floatScale = if (state.isFloatingMode) FloatingCardGeometry.CARD_SCALE else 1f
                val floatingDragBarHeight = if (state.isFloatingMode) FloatingCardGeometry.DRAG_BAR_HEIGHT_DP else 0

                val density = LocalDensity.current
                // 统一使用 View 层多类型检测的 insets，避免 Compose
                // navigationBars 恒为手势条高度导致与系统栏（三键导航）差异被抹平。
                val activeBottomPx = bottomInsetPxState.value
                val rawDp = if (activeBottomPx > 0) {
                    with(density) { activeBottomPx.toDp().value.toInt() }
                } else 0
                // 底部留白整体缩减量（dp）：让键盘比系统导航栏实际高度再低一点，
                // 键盘背景已 edge-to-edge 延伸到系统栏后，留白可小于系统栏高度。
                // 横屏手势区 inset 更大（约 32dp vs 竖屏 16dp），固定减 8 会留下过厚的
                // 底条（24dp，为竖屏 3 倍）；横屏多减一档到 16dp，仍足以盖住手势条。
                val bottomInsetShrinkDp = if (isLandscape) 16 else 8
                // 标准（三键）导航栏 inset 明显大于手势条，额外多减一点，
                // 让标准模式高度更接近抬高模式，但保留可辨识的差异。
                val extraShrinkDp = if (rawDp >= 120) 8 else 0
                val bottomSpaceDp = if (rawDp > 0) (rawDp - bottomInsetShrinkDp - extraShrinkDp).coerceAtLeast(0) else 0
                // 兜底仅用于彻底检测不到任何底部 inset 的场景（全屏沉浸），
                // 不再把已有差异（标准 44dp / 手势 16dp）强行垫平。
                val minBottomDp = 18
                // 贴底开关：导航栏/手势条隐藏时，系统 inset 仍可能回退出安全留白，
                // 导致键面离屏幕底边偏高。开启后按 0 处理，键面落到屏幕底边。
                val activeBottomDp = if (state.keyboardFlushBottom) 0
                    else if (bottomSpaceDp == 0) minBottomDp else bottomSpaceDp
                val navBarDp = activeBottomDp.dp
                val hasNavBar = navBarDp > 0.dp
                // 左右边衬区：手机上键盘内容（候选栏 logo/收起按钮与按键区）避让挖孔/横屏导航栏；
                // 平板不避让（候选栏 logo/收起按钮靠边，见 CandidateBar）；浮动键盘可拖动，同样不避让。
                val isTabletDevice = com.kingzcheung.xime.ui.isTablet()
                val horizontalInsetDp = with(density) {
                    horizontalInsetPxState.value.first.toDp() to horizontalInsetPxState.value.second.toDp()
                }

                // 快捷发送 / 工具面板为"键盘上方的撑高面板"：显示时键盘总高增加面板高度（面板在键盘上方，
                // 不遮键盘按键），同时容器物理高度同步变大（updateHeight）→ IME insets 由系统确定性重算，
                // 关闭后容器还原，彻底避免 insets 残留与白色区域。
                // Overlay 页面（menubar/剪贴板/emoji 等）全屏覆盖键盘内容区：激活期间撑高面板
                // 不参与计算，否则 Overlay 页面会带上表单/工具面板的额外高度（容器整体被撑高）。
                val isOverlayPage = page is com.kingzcheung.xime.keyboard.KeyboardPage.Overlay
                val quickSendFormExtra = if (state.showQuickSendForm && !isOverlayPage) 200 else 0
                // 需与 ToolPanel 渲染高度一致（toolPanelHeightDp：内容自适应 + 上限），
                // 否则容器比面板多/少一截，键盘被拉高。
                // PASSIVE 纯展示面板走 Overlay 全屏覆盖（键盘窗口内容区），不撑高。
                val toolPanelExtra = if (state.toolPanelVisible &&
                    state.toolPanelDisplay != "PASSIVE" &&
                    !isOverlayPage
                ) {
                    com.kingzcheung.xime.ui.keyboard.toolPanelHeightDp(
                        hasControls = !state.toolPanelUiNodes.isNullOrEmpty(),
                    )
                } else 0
                val overlayPanelExtra = quickSendFormExtra + toolPanelExtra

                // 键盘内容高度 = 期望值 ∩ 宿主承载区预算。
                // 独立 IME 面板（如 Horizon OS 悬浮面板）只给键盘一段区域，而 configuration
                // 上报的屏高是整块虚拟屏：按屏高百分比算出的高度会超出承载区，容器贴底后
                // 顶边落到窗口外，只剩最后两行可见。手机/平板承载区 = 整屏，期望高度恒小于
                // 预算 → 结果与改动前完全一致。
                // 浮动键盘有自己的卡片几何与拖动语义，调节预览由用户显式指定高度，两者不夹取。
                val requestedKeyboardHeight = (keyboardHeight * floatScale).toInt()
                val hostAvailableDp = with(density) { hostAreaHeightPxState.value.toDp().value.toInt() }
                val hostConstrained = isHostConstrained()
                val effectiveKeyboardHeight = if (state.isFloatingMode || state.showKeyboardResize) {
                    requestedKeyboardHeight
                } else {
                    KeyboardHostFit.fitContentHeightDp(
                        requestedDp = requestedKeyboardHeight,
                        hostHeightDp = hostAvailableDp,
                        reservedDp = state.keyboardBottomPaddingDp + activeBottomDp + floatingDragBarHeight,
                        extraPanelDp = overlayPanelExtra,
                    )
                }
                val floatingCardContentHeight = effectiveKeyboardHeight + floatingDragBarHeight
                // 仅夹取生效时打一行，便于无真机的验证（"是否真的被承载区收缩了"）
                LaunchedEffect(hostAvailableDp, effectiveKeyboardHeight) {
                    if (effectiveKeyboardHeight < requestedKeyboardHeight) {
                        Log.i(
                            "XimeImeGeometry",
                            "host=${hostAvailableDp}dp requested=${requestedKeyboardHeight}dp -> ${effectiveKeyboardHeight}dp"
                        )
                    }
                }
                // 兜底：承载区受限时调节页的确定/取消按钮会落到可见区外（关不掉），强制退出
                LaunchedEffect(hostConstrained) {
                    if (hostConstrained && uiState.value.showKeyboardResize) {
                        uiState.value = uiState.value.copy(showKeyboardResize = false)
                    }
                }

                XimeTheme(darkTheme = isDarkTheme, themeId = state.themeId) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Sync FrameLayout height with Compose content height
                        val contentHeight = if (state.showKeyboardResize) state.resizePreviewHeightDp else floatingCardContentHeight + overlayPanelExtra
                        val totalDp = if ((state.isCompact && !state.hwSymbolPanel) || state.isFloatingMode) effectiveScreenH
                            else contentHeight + state.keyboardBottomPaddingDp + activeBottomDp
                        SideEffect {
                            // 容器物理高度 = Compose 内容总高（含底部留白），全模式统一。
                            // 容器高度变化 → View 层 relayout → traversal → onComputeInsets
                            // 自动以新高度重算并上报（ViewRootImpl 每次 traversal 都 dispatch
                            // OnComputeInternalInsetsListener，值变化即 setInsets），
                            // 无需 +1dp hack 强制造型变化。
                            // 悬浮模式不在此写卡片高：卡片矩形以 onCardPositioned 实测为唯一
                            // 真源，公式兜底收敛在 FloatingCardGeometry——此前实测值与公式值
                            // 双写同一字段，静止时公式值（偏高约 80–100dp）会覆盖实测值，
                            // 导致触摸区吞掉卡片上方点击、再次拖动时钳制跳位。
                            keyboardContainer.updateHeight(totalDp)
                        }
                        val kbColors = KeysConfigHelper.getKeyboardColors()
                        val longToColor: (Long) -> androidx.compose.ui.graphics.Color = { if (it == 0L)  { androidx.compose.ui.graphics.Color(0xE61E1E1E) } else if (it > 0xFFFFFF) { androidx.compose.ui.graphics.Color(it) } else { androidx.compose.ui.graphics.Color(0xFF000000 or it) } }
                        val isDark = isDarkTheme
                        val cardBg = if (isDark) longToColor(com.kingzcheung.xime.settings.KeyboardColorsConfig.FALLBACK_BG_DARK) else longToColor(com.kingzcheung.xime.settings.KeyboardColorsConfig.FALLBACK_BG_LIGHT)
                        val candidateTextCol = com.kingzcheung.xime.ui.theme.KeyboardThemes.getCandidateTextColorOverride(state.themeId, isDark)
                            ?: if (isDark) longToColor(kbColors.candidateTextColorDark) else longToColor(kbColors.candidateTextColor)
                        val accentCol = com.kingzcheung.xime.ui.theme.KeyboardThemes.getAccentColor(state.themeId, isDark)
                        val selectedTextCol = com.kingzcheung.xime.ui.theme.KeyboardThemes.getCandidateSelectedTextColor(state.themeId, isDark)
                        val keyboardBgColor = cardBg
                        val rootTheme = com.kingzcheung.xime.ui.theme.KeyboardThemes.getThemeById(state.themeId)
                        // 紧凑模式下始终渲染候选卡：即使未输入也显示，用于呈现光标竖线、
                        // 提示“当前可输入”，避免点击输入框后空白无焦点感（Key2 全键盘体验优化）。
                        if (state.isCompact && !state.hwSymbolPanel) {
                            HardwareKeyboardCandidateBar(
                                inputText = cand.inputText,
                                preeditText = cand.preeditText,
                                // 紧凑/浮空候选栏只渲染文本：图片位替换为「图片」标签，
                                // 长度与顺序不变（点选索引仍与 recentClipboardItemsState 对齐）
                                candidates = cand.candidates.mapIndexed { i, text ->
                                    if (cand.isShowingRecentClipboard &&
                                        recentClipboardItemsState.value.getOrNull(i)?.isImage == true
                                    ) {
                                        tr(R.string.s_tupian_2)
                                    } else {
                                        text
                                    }
                                },
                                candidateComments = if (cand.isShowingRecentClipboard) emptyList() else cand.candidateComments,
                                hasNextPage = cand.hasNextPage,
                                hasPrevPage = cand.hasPrevPage,
                                cursorX = state.cursorX,
                                cursorY = state.cursorY,
                                cursorVisible = state.cursorVisible,
                                highlightIndex = highlightIndex.intValue,
                                cardBackgroundColor = cardBg,
                                candidateTextColor = candidateTextCol,
                                activeColor = accentCol,
                                selectedTextColor = selectedTextCol,
                                pinToBottom = SettingsPreferences.isHwCandidateBarPinBottom(this@XimeInputMethodService),
                                candidateTextSize = SettingsPreferences.getCandidateTextSize(this@XimeInputMethodService),
                                // v9.31：紧凑候选栏对齐原版，一行至少 5 个候选（设置里更大则按设置）
                                pageSize = SettingsPreferences.getPageSize(this@XimeInputMethodService)
                                    .coerceAtLeast(5).coerceIn(1, 30),
                                onCandidateClick = { index -> selectHwCandidate(index) },
                                onPrevPage = { keyRouter.pageUp() },
                                onNextPage = { keyRouter.pageDown() },
                                onCardBoundsChanged = { rect -> updateHwCandidateCardBounds(rect) },
                            )
                        } else {
                        // 非浮动：背景与键盘内容同区域，贴底覆盖键盘内容高度 + 底部导航栏留白，
                        // 键盘内容通过 offset 上移 activeBottomDp 留出导航栏空间（对齐参考实现 bottomPaddingSpace）。
                        // 浮动模式：卡片由 KeyboardView 内部 FloatingKeyboardContainer 自绘背景与定位，此处不做背景/偏移。
                        // 键盘宽度调节：左右边距各自独立内收（可整体偏移），背景随内容同宽
                        // （调节进行中用预览值，拖动实时跟随；非调节用已保存值）
                        val keyboardMarginStartDp = if (state.showKeyboardResize) state.resizePreviewMarginStartDp else state.keyboardMarginStartDp
                        val keyboardMarginEndDp = if (state.showKeyboardResize) state.resizePreviewMarginEndDp else state.keyboardMarginEndDp
                        if (!state.isFloatingMode) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (state.showKeyboardResize) (state.resizePreviewHeightDp + state.keyboardBottomPaddingDp + activeBottomDp).dp else (floatingCardContentHeight + state.keyboardBottomPaddingDp + overlayPanelExtra + activeBottomDp).dp)
                                    .padding(start = keyboardMarginStartDp.dp, end = keyboardMarginEndDp.dp)
                                    .align(androidx.compose.ui.Alignment.BottomCenter)
                                    .keyboardBackground(rootTheme.keyboardBackground, isDark, keyboardBgColor)
                            )
                        }
                        Box(
                            modifier = Modifier

                                .fillMaxWidth()
                                .height(if (state.showKeyboardResize) (state.resizePreviewHeightDp + state.keyboardBottomPaddingDp).dp else (floatingCardContentHeight + state.keyboardBottomPaddingDp + overlayPanelExtra).dp)
                                .align(androidx.compose.ui.Alignment.BottomCenter)
                                .then(if (state.isFloatingMode) Modifier else Modifier.offset(y = (-activeBottomDp).dp))
                                .then(
                                    // 手机：键盘内容整体避入左右边衬区（挖孔/横屏导航栏）；平板不避让。
                                    // 宽度调节的左右边距两种设备都生效（边距为 0 时与原行为一致）
                                    if (state.isFloatingMode) Modifier
                                    else if (isTabletDevice) Modifier.padding(
                                        start = keyboardMarginStartDp.dp,
                                        end = keyboardMarginEndDp.dp,
                                    )
                                    else Modifier.padding(
                                        start = horizontalInsetDp.first + keyboardMarginStartDp.dp,
                                        end = horizontalInsetDp.second + keyboardMarginEndDp.dp,
                                    )
                                )
                        ) {
                        CompositionLocalProvider(LocalStretchFactor provides state.stretchFactor) {
                            // 注意：kbState 只承载键盘按键/布局状态，不承载候选数据。
                            // 候选数据单独通过 candidateState 传给 KeyboardView。
                            // remember 的 key 均为候选无关依赖：候选变化时 kbState 实例保持不变，
                            // KeyboardView（按键区）跳过重组，只有读取 candidateState 的候选栏重组，
                            // 避免长按退格时高频候选更新触发整个键盘重组导致候选栏闪烁。
                            val kbState = remember(
                                state,
                                isDarkTheme,
                                effectiveKeyboardHeight,
                                hostConstrained,
                                floatingMinY,
                            isHandwritingMode,
                            clipboardItemsState.value,
                            quickSendItemsState.value,
                            recentClipboardItemsState.value,
                            calculatorEngine.isActive(),
                            ) {
                                KeyboardUiState(
                                    isAsciiMode = state.isAsciiMode,
                                    schemaName = state.schemaName,
                                    currentSchemaId = state.currentSchemaId,
                                    schemas = state.schemas,
                                    schemaSwitches = state.schemaSwitches,
                                    enterKeyText = state.enterKeyText,
                                    isDarkTheme = isDarkTheme,
                                    darkMode = state.darkMode,
                                    themeId = state.themeId,
                                    keyboardHeightDp = effectiveKeyboardHeight,
                                    keyboardBottomPaddingDp = state.keyboardBottomPaddingDp,
                                    clipboardItems = clipboardItemsState.value,
                                    quickSendItems = quickSendItemsState.value,
                                    recentClipboardItems = recentClipboardItemsState.value,
                                    isVoiceMode = state.isVoiceMode,
                                    voiceSticky = state.voiceSticky,
                                    voiceBottomActive = state.voiceButtonState.bottomActive,
                                    voiceLeftActive = state.voiceButtonState.leftActive,
                                    voiceRightActive = state.voiceButtonState.rightActive,
                                    voicePluginName = state.voicePluginName,
                                    voiceRecognitionState = state.voiceRecognitionState,
                                    voiceRecognizedText = state.voiceRecognizedText,
                                    isSttEnabled = state.isSttEnabled,
                                    toolbarButtons = state.toolbarButtons,
                                    toolbarPluginButtons = state.toolbarPluginButtons,
                                    isCalculatorMode = calculatorEngine.isActive(),
                                    inputSessionId = state.inputSessionId,
                                    isInputSessionRestarting = state.isInputSessionRestarting,
                                    isFloatingMode = state.isFloatingMode,
                                    isHostConstrained = hostConstrained,
                                    isHandwritingMode = isHandwritingMode,
                                    floatingOffsetX = state.floatingOffsetX,
                                    floatingOffsetY = state.floatingOffsetY,
                                    t9ResetSignal = state.t9ResetSignal,
                                    swipeCancelEpoch = state.swipeCancelEpoch,
                                    t9RightCandidateSelectedCount = state.t9RightCandidateSelectedCount,
                                    t9SelectedCandidatePinyin = state.t9SelectedCandidatePinyin,
                                    showQuickSendForm = state.showQuickSendForm,
                                    quickSendFormFocused = state.quickSendFormFocused,
                                    quickSendEditingItemId = state.quickSendEditingItemId,
                                    quickSendEditingItemText = state.quickSendEditingItemText,
                                    quickSendEditingItemCode = state.quickSendEditingItemCode,
                                    toolPanelVisible = state.toolPanelVisible,
                                    toolPanelInputFocused = state.toolPanelInputFocused,
                                    toolPanelPluginId = state.toolPanelPluginId,
                                    toolPanelTitle = state.toolPanelTitle,
                                    toolPanelPrefillText = state.toolPanelPrefillText,
                                    toolPanelItems = state.toolPanelItems,
                                    toolPanelLoading = state.toolPanelLoading,
                                    toolPanelRequestEpoch = state.toolPanelRequestEpoch,
                                    toolPanelDisplay = state.toolPanelDisplay,
                                    toolPanelUiNodes = state.toolPanelUiNodes,
                                    clipboardSyncEnabled = state.clipboardSyncEnabled,
                                )
                            }
                            // 覆盖页（菜单/剪贴板/表情等）激活时清除内联建议：
                            // InlineContentView 由独立 surface 支撑，其子 surface 合成在
                            // 窗口自身内容之上，Compose 覆盖层即使不透明也遮不住，
                            // 建议会浮在剪贴板/菜单面板上方（表现为候选栏位置内容重叠）。
                            // 与开始输入时 dismissInlineSuggestions 同语义，均含 surface
                            // 释放（InlineSuggestionViews.releaseAll）；覆盖页关闭后由
                            // 宿主 app 重新下发建议。
                            val isOverlayActive = keyboardViewModel.page
                                .collectAsState().value is KeyboardPage.Overlay
                            LaunchedEffect(isOverlayActive) {
                                if (isOverlayActive) dismissInlineSuggestions()
                            }
                            val callbacks = rememberImeKeyboardCallbacks(this@XimeInputMethodService, floatingMinY)
                            keyboardCallbacks = callbacks
                            val hapticView = LocalView.current
                            KeyboardView(
                                viewModel = keyboardViewModel,
                                state = kbState,
                                candidateState = candidateState,
                                voiceAmplitudeState = this@XimeInputMethodService.voiceAmplitudeState,
                                voiceSpectrumState = this@XimeInputMethodService.voiceSpectrumState,
                                callbacks = callbacks,
                                inlineSuggestions = inlineSuggestionManager?.suggestions.orEmpty(),
                                // 非按键交互（符号/表情面板、菜单栏、候选栏按钮）的振动，
                                // 语义与按键按下反馈完全一致（模式/时长/振幅走同一配置）
                                onHapticFeedback = { feedbackManager.hapticFeedback(hapticView) },
                                hwAltLocked = uiState.value.hwAltLocked,
                                onCardPositioned = { left: Int, top: Int, right: Int, bottom: Int ->
                                    val cardHeightPx = bottom - top
                                    if (cardHeightPx > 0) {
                                        // 实测矩形（窗口坐标）是触摸区与拖动钳制的唯一真源
                                        floatingCardBounds = FloatingCardGeometry.CardBounds(left, top, right, bottom)
                                        currentFloatingCardHeightDp = (cardHeightPx / density.density).roundToInt()
                                    }
                                },
                            )
                           }
                           if (state.showKeyboardResize) {
                              // 键盘调节层：渲染在键盘内容 Box 内部，matchParentSize 与键盘
                              // 同一矩形——遮罩、四边手柄、三按钮与键盘像素级对齐，不存在
                              // 坐标复制误差。拖动中实时预览，「确定」才落盘；「取消」全部
                              // 还原；「重置」回默认（预览态，仍需确定）。边界收敛在
                              // KeyboardResizeBounds，覆盖层只上报合法绝对值。
                              KeyboardResizeOverlay(
                                  heightDp = state.resizePreviewHeightDp,
                                  bottomPaddingDp = state.keyboardBottomPaddingDp,
                                  marginStartDp = state.resizePreviewMarginStartDp,
                                  marginEndDp = state.resizePreviewMarginEndDp,
                                  onHeightChange = { newHeight ->
                                      uiState.value = uiState.value.copy(resizePreviewHeightDp = newHeight)
                                  },
                                  onBottomPaddingChange = { newPadding ->
                                      uiState.value = uiState.value.copy(keyboardBottomPaddingDp = newPadding)
                                  },
                                  onMarginStartChange = { newMargin ->
                                      uiState.value = uiState.value.copy(resizePreviewMarginStartDp = newMargin)
                                  },
                                  onMarginEndChange = { newMargin ->
                                      uiState.value = uiState.value.copy(resizePreviewMarginEndDp = newMargin)
                                  },
                                  onReset = {
                                      uiState.value = uiState.value.copy(
                                          resizePreviewHeightDp = SettingsPreferences.getDefaultKeyboardHeightDp(this@XimeInputMethodService, isLandscape),
                                          keyboardBottomPaddingDp = 0,
                                          resizePreviewMarginStartDp = 0,
                                          resizePreviewMarginEndDp = 0,
                                      )
                                  },
                                  onConfirm = {
                                      val snapshot = uiState.value
                                      schemaController.setKeyboardHeight(snapshot.resizePreviewHeightDp)
                                      SettingsPreferences.setKeyboardBottomPaddingDp(this@XimeInputMethodService, snapshot.keyboardBottomPaddingDp)
                                      SettingsPreferences.setKeyboardMarginStartDp(this@XimeInputMethodService, snapshot.resizePreviewMarginStartDp)
                                      SettingsPreferences.setKeyboardMarginEndDp(this@XimeInputMethodService, snapshot.resizePreviewMarginEndDp)
                                      uiState.value = snapshot.copy(
                                          showKeyboardResize = false,
                                          keyboardHeightDp = snapshot.resizePreviewHeightDp,
                                          keyboardMarginStartDp = snapshot.resizePreviewMarginStartDp,
                                          keyboardMarginEndDp = snapshot.resizePreviewMarginEndDp,
                                      )
                                  },
                                  onCancel = {
                                      val restoreHeight = SettingsPreferences.getKeyboardHeightDp(this@XimeInputMethodService, isLandscape)
                                      val restoreStart = SettingsPreferences.getKeyboardMarginStartDp(this@XimeInputMethodService)
                                      val restoreEnd = SettingsPreferences.getKeyboardMarginEndDp(this@XimeInputMethodService)
                                      uiState.value = uiState.value.copy(
                                          showKeyboardResize = false,
                                          keyboardHeightDp = restoreHeight,
                                          resizePreviewHeightDp = restoreHeight,
                                          keyboardBottomPaddingDp = SettingsPreferences.getKeyboardBottomPaddingDp(this@XimeInputMethodService),
                                          keyboardMarginStartDp = restoreStart,
                                          resizePreviewMarginStartDp = restoreStart,
                                          keyboardMarginEndDp = restoreEnd,
                                          resizePreviewMarginEndDp = restoreEnd,
                                      )
                                  },
                                  modifier = Modifier.matchParentSize()
                              )
                          }
                           }
                            if (!state.isFloatingMode && navBarDp > 0.dp) {
                                Spacer(modifier = Modifier.fillMaxWidth().height(navBarDp))
                            }
                            // 悬浮拖到底部的停靠提示光：必须是根 Box 最后一个子级
                            // （画在键盘内容之上）——第一版画在卡片后面，手势导航设备上
                            // minY=0、卡片底边贴住窗口底边，光晕几乎全被卡片挡住而不可见。
                            // 颜色取主题强调色；x 含 offsetX 与卡片对齐。
                            if (state.isFloatingMode && floatingExitHintState.value) {
                                FloatingExitGlow(
                                    offsetXdp = state.floatingOffsetX,
                                    cardWidthDp = FloatingCardGeometry.cardWidthDp(minOf(screenWidthDp, screenHeightDp)),
                                    bottomGapDp = floatingMinY,
                                    glowColor = accentCol,
                                    modifier = Modifier
                                        .align(androidx.compose.ui.Alignment.BottomCenter)
                                        .offset(x = state.floatingOffsetX.dp),
                                )
                            }
                       }
                      }
                 }
             }
         }
        
        keyboardContainer.addView(composeView)

        applyWindowBackground()

        return keyboardContainer
    }

    override fun onConfigureWindow(win: Window, isFullscreen: Boolean, isCandidatesOnly: Boolean) {
        win.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
    }

    override fun setInputView(view: View) {
        super.setInputView(view)
        try {
            window.window?.decorView
                ?.findViewById<FrameLayout>(android.R.id.inputArea)
                ?.let { area ->
                    area.updateLayoutParams<android.view.ViewGroup.LayoutParams> {
                        height = android.view.ViewGroup.LayoutParams.MATCH_PARENT
                    }
                    // 栏外编码气泡越出容器顶边后进入 inputArea 空白区，
                    // inputArea 默认 clipChildren=true 会把越界部分裁掉。
                    area.clipChildren = false
                    // 承载区高度变化（面板/分屏/旋转）实时同步给键盘高度预算
                    if (hostAreaView !== area) {
                        hostAreaView?.removeOnLayoutChangeListener(hostAreaLayoutListener)
                        area.addOnLayoutChangeListener(hostAreaLayoutListener)
                        hostAreaView = area
                    }
                    if (area.height > 0) hostAreaHeightPxState.value = area.height
                    // v9.22：手势光效层挂到 inputArea 顶层（须在容器加进来之后保证在最上层）
                    ensureGestureTrail()
                }
            // 容器在 inputArea 内底部对齐（gravity BOTTOM）：
            // 容器物理高度 = Compose 内容总高，小于全屏窗口时若默认 top-left
            // 对齐会让键盘跑到屏顶。高度由 SideEffect 的 updateHeight 动态设置。
            view.updateLayoutParams<android.widget.FrameLayout.LayoutParams> {
                gravity = android.view.Gravity.BOTTOM
            }
            val state = uiState.value
            if (state.isFloatingMode || (state.isCompact && !state.hwSymbolPanel)) {
                view.updateLayoutParams<android.widget.FrameLayout.LayoutParams> {
                    height = android.view.ViewGroup.LayoutParams.MATCH_PARENT
                }
            } else {
                // 首显前预设容器高度：容器初始 MATCH_PARENT（贴底 → 顶部 y=0）会让窗口
                // 第一次 traversal 的 onComputeInsets 报告"键盘占满全屏"，而 SideEffect 的
                // updateHeight 下一帧才生效；部分应用按首次 inset 布局后不再响应修正，
                // 输入框被顶到屏顶、与键盘间留大片空白（重进时容器已带正确高度故不复现）。
                // 按偏好高度预设首帧真实几何，之后仍由 SideEffect 统一维护。
                val isLandscape =
                    resources.configuration.screenWidthDp > resources.configuration.screenHeightDp
                val displayHeight = SettingsPreferences.getKeyboardHeightDp(this, isLandscape)
                    .coerceAtMost((resources.configuration.screenHeightDp * 8) / 10)
                val density = resources.displayMetrics.density
                val rawDp = if (bottomInsetPxState.value > 0)
                    (bottomInsetPxState.value / density).toInt() else 0
                val extraShrink = if (rawDp >= 120) 8 else 0
                val bottomSpace = if (rawDp > 0) (rawDp - 8 - extraShrink).coerceAtLeast(0) else 0
                val activeBottomDp = if (SettingsPreferences.isKeyboardFlushBottom(this)) 0
                    else if (bottomSpace == 0) 18 else bottomSpace
                // 独立 IME 面板：承载区比屏高小得多，首帧高度同样要装得下
                val fittedHeight = KeyboardHostFit.fitContentHeightDp(
                    requestedDp = displayHeight,
                    hostHeightDp = hostAreaHeightDp(),
                    reservedDp = state.keyboardBottomPaddingDp + activeBottomDp,
                )
                view.updateLayoutParams<android.widget.FrameLayout.LayoutParams> {
                    height = ((fittedHeight + state.keyboardBottomPaddingDp + activeBottomDp) * density).toInt()
                }
            }
        } catch (_: Exception) {}
    }

    /**
     * 宿主承载区高度（dp）：优先用 `inputArea` 实测值；未测得（首帧前）退回 displayMetrics。
     * 独立面板下二者一致（decor 已被系统裁到面板大小），手机上都是整屏 → 不产生额外约束。
     */
    private fun hostAreaHeightDp(): Int {
        val density = resources.displayMetrics.density
        if (density <= 0f) return 0
        val px = hostAreaHeightPxState.value.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        return (px / density).toInt()
    }

    /**
     * 承载区受限：按配置屏高算出的键盘高度装不进系统实际给的空间（独立 IME 面板、极小窗口）。
     *
     * 此时 `configuration` 上报的屏幕尺寸不代表可用空间，依赖屏幕尺寸的
     * 「浮动键盘」「键盘调节」都无法正确工作 —— 入口隐藏、调用直接拒绝。
     * 普通手机/平板上键盘恒小于承载区，判定恒为 false，行为不变。
     */
    internal fun isHostConstrained(): Boolean {
        val px = hostAreaHeightPxState.value
        if (px <= 0) return false
        val density = resources.displayMetrics.density
        if (density <= 0f) return false
        val config = resources.configuration
        val isLandscape = config.screenWidthDp > config.screenHeightDp
        val requested = SettingsPreferences.getKeyboardHeightDp(this, isLandscape)
            .coerceAtMost(config.screenHeightDp * 8 / 10)
        return KeyboardHostFit.isHostConstrained(requested, (px / density).toInt())
    }

    // ── ActionExecutor 实现 ──

    override fun performEditorMenuAction(actionId: Int) {
        when (actionId) {
            android.R.id.undo -> {
                // performContextMenuAction 对 undo 支持不一致，改用 Ctrl+Z 键盘快捷键
                val now = SystemClock.uptimeMillis()
                currentInputConnection?.sendKeyEvent(
                    KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON)
                )
                currentInputConnection?.sendKeyEvent(
                    KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, KeyEvent.META_CTRL_ON)
                )
            }
            else -> currentInputConnection?.performContextMenuAction(actionId)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val e = event ?: return super.onKeyDown(keyCode, event)
        // v9.19 飞字防误触：记录按键时间；手势进行中一旦有按键，本次手势作废
        kbLastKeyAt = android.os.SystemClock.uptimeMillis()
        if (kbSwipeStartY >= 0f) kbSwipeInvalid = true
        // v9.50：一旦开始打字，之前拂除的撤销记录作废——否则打完字再右滑，
        // 会把早就删掉的旧内容插到新位置（也是“能反复恢复”的来源之一）。
        if (kbWipeUndoBuffer.isNotEmpty() && kbSwipeMode == KB_SWIPE_NONE) {
            kbWipeUndoBuffer.setLength(0)
            kbUndoRestored = 0
        }
        // 物理 Shift 单击切中英文的组合检测：Shift 按下重置标记，期间任何其他键按下即视为组合
        // （如 Shift+字母大写），抬起时不再触发切换。
        if (isShiftKeyCode(keyCode)) {
            if (e.repeatCount == 0) shiftComboDetected = false
        } else {
            shiftComboDetected = true
        }
        // Ctrl 编辑快捷键（复制/剪切/粘贴/全选/撤销）：必须在 rime 路由之前拦截，
        // 否则字母会被当作拼音吞掉（如 Ctrl+C 变成向引擎输入 c，复制失效）。
        // 执行链路与软键盘工具栏按钮一致（performEditorMenuAction）。
        if (e.isCtrlPressed) {
            val actionId = when (keyCode) {
                KeyEvent.KEYCODE_C -> android.R.id.copy
                KeyEvent.KEYCODE_X -> android.R.id.cut
                KeyEvent.KEYCODE_V -> android.R.id.paste
                KeyEvent.KEYCODE_A -> android.R.id.selectAll
                KeyEvent.KEYCODE_Z -> android.R.id.undo
                else -> 0
            }
            if (actionId != 0) {
                performEditorMenuAction(actionId)
                return true
            }
            // 其余 Ctrl 组合（Ctrl+方向键词移动、Ctrl+Shift 系列等）交还系统与目标应用处理
            return super.onKeyDown(keyCode, event)
        }
        // 物理键盘 Sym 键（KEYCODE_SYM=63，G1 沿用至今的硬件键码）：紧凑模式下
        // 开/关屏幕符号面板（面板可见、可触屏点选符号上屏）。仅在检测到硬件
        // 键盘时接管，避免纯软键盘设备误触。
        if (hasHardwareKeyboard && keyCode == KeyEvent.KEYCODE_SYM) {
            toggleHwSymbolPanel()
            return true
        }
        // 物理键盘 Alt 组合：直接上屏按键副字符（Key2 等 QWERTY 机型键帽 Alt 层，
        // 如 Alt+Q=1、Alt+M=?）。系统 keyCharacterMap 已定义 Alt 层字符，
        // getUnicodeChar(metaState|META_ALT_ON) 即该副字符；不进入 Rime 编码/选词
        // 管线，避免组合态下 Alt+数字被误当作选词。触发条件：按住 Alt（isAltPressed
        // = ALT_ON|ALT_LEFT|ALT_RIGHT）、系统 Alt 锁定位（META_ALT_LOCKED=0x200，
        // META_ALT_MASK 不含此位须单独判）、或双击 Alt 的软锁定 hwAltLockOn（驱动
        // 不下发锁定位的机型兜底，见 onKeyUp）。Alt+功能键（退格/回车/方向键，无字符）
        // 与 Ctrl+Alt 系列放行原逻辑。掩码以数值判断：META_ALT_LOCKED 常量在部分
        // SDK stub 下不可见（编译期 Unresolved）。
        val altActive = e.isAltPressed || (e.metaState and 0x200) != 0 || hwAltLockOn || hwAltArmOnce
        if (altActive && !e.isCtrlPressed) {
            val ch = e.getUnicodeChar(e.metaState or KeyEvent.META_ALT_ON)
            if (ch != 0) {
                // 按住 Alt 组合（isAltPressed）真实消费了副字符：标记，松开时不进入单次待命
                if (e.isAltPressed) hwAltComboConsumed = true
                // 单次待命（单击 Alt 后下一个字母）只消费一次，立即熄灭
                if (hwAltArmOnce) hwAltArmOnce = false
                keyRouter.handleHardwareAltChar(ch.toChar())
                return true
            }
            return super.onKeyDown(keyCode, event)
        }
        // Caps Lock 的 meta state 由系统自动维护，与 Shift 同效（物理键盘大小写切换）
        val isShifted = e.isShiftPressed || e.isCapsLockOn
        // 符号面板（Sym 打开）下按字母键：说明用户要打字，自动收起符号面板回到全键盘，
        // 避免"面板打开时字母只能打英文、候选栏也不显示"。输入方案（中文/英文）保持不变。
        if (hasHardwareKeyboard && uiState.value.hwSymbolPanel &&
            keyCode in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z
        ) {
            toggleHwSymbolPanel()
        }
        if (hasHardwareKeyboard && candidateState.value.candidates.isNotEmpty()) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (keyboardViewModel.candidatePageExpanded.value) {
                        expandedPageScroll(1); highlightIndex.intValue = 0; return true
                    }
                    if (candidateState.value.hasNextPage) { keyRouter.pageDown(); highlightIndex.intValue = 0; return true }
                }
                KeyEvent.KEYCODE_DPAD_UP -> {
                    if (keyboardViewModel.candidatePageExpanded.value) {
                        expandedPageScroll(-1); highlightIndex.intValue = 0; return true
                    }
                    if (candidateState.value.hasPrevPage) { keyRouter.pageUp(); highlightIndex.intValue = 0; return true }
                }
                KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    val maxIdx = candidateState.value.candidates.size - 1
                    highlightIndex.intValue = (highlightIndex.intValue + 1).coerceAtMost(maxIdx)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT -> {
                    highlightIndex.intValue = (highlightIndex.intValue - 1).coerceAtLeast(0)
                    return true
                }
                KeyEvent.KEYCODE_SPACE -> {
                    if (candidateState.value.candidates.isNotEmpty()) {
                        keyRouter.selectCandidate(highlightIndex.intValue)
                        highlightIndex.intValue = 0
                        return true
                    }
                }
                KeyEvent.KEYCODE_ENTER -> {
                    // v9.22 回车选词开关（物理键盘回车不走 ImeKeyRouter 的 enter 分支，
                    // 必须先在这里分支）：开=回车选候选（同空格，选高亮项）；
                    // 关=不拦截，落到下方 keyRouter.handleKeyPress("enter") 按原编码上屏。
                    if (SettingsPreferences.isHwEnterSelectWord(this) &&
                        candidateState.value.candidates.isNotEmpty()
                    ) {
                        keyRouter.selectCandidate(highlightIndex.intValue)
                        highlightIndex.intValue = 0
                        return true
                    }
                }
                // 组合态 Shift+数字是打符号（如 Shift+1 = ！），放行到 Shift 转换路径，不选候选
                KeyEvent.KEYCODE_1 -> if (!isShifted) { keyRouter.selectCandidate(0); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_2 -> if (!isShifted) { keyRouter.selectCandidate(1); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_3 -> if (!isShifted) { keyRouter.selectCandidate(2); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_4 -> if (!isShifted) { keyRouter.selectCandidate(3); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_5 -> if (!isShifted) { keyRouter.selectCandidate(4); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_6 -> if (!isShifted) { keyRouter.selectCandidate(5); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_7 -> if (!isShifted) { keyRouter.selectCandidate(6); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_8 -> if (!isShifted) { keyRouter.selectCandidate(7); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_9 -> if (!isShifted) { keyRouter.selectCandidate(8); highlightIndex.intValue = 0; return true }
                KeyEvent.KEYCODE_0 -> if (!isShifted) { keyRouter.selectCandidate(9); highlightIndex.intValue = 0; return true }
            }
        }
        val key = keyCodeToKey(keyCode, isShifted)
        if (key != null) {
            // 硬件 Shift+符号：keyCodeToKey 不转换 Shift，系统 keyCharacterMap 已被消费，在此补转换
            val effKey = if (isShifted) (shiftedSymbol(key, !uiState.value.isAsciiMode) ?: key) else key
            // v9.44：双击命中后紧跟着的那次按键，是双击第二下自带的按键事件——吞掉它。
            // 不吞的后果：它会走一遍正常输入，把刚置位的「数字后一位英文」当场消耗掉，
            // 用户接下来打的字母又进中文（这是“数字后跟着的还是中文”的直接原因）。
            val pendKey = kbDoubleTapKeyPending
            if (pendKey != null) {
                if (effKey == pendKey &&
                    android.os.SystemClock.uptimeMillis() - kbDoubleTapPendingAt < 400L
                ) {
                    kbDoubleTapKeyPending = null
                    FileLogger.w(TAG, "dtap key swallowed: $effKey")
                    return true
                }
                // 超时作废；未超时且键不同（用户已改打别的键）也保留到过期，避免错吞
                if (android.os.SystemClock.uptimeMillis() - kbDoubleTapPendingAt >= 400L) {
                    kbDoubleTapKeyPending = null
                }
            }
            keyRouter.handleKeyPress(effKey, isShifted)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        // 物理 Alt 键双击软锁定（Key2 驱动不下发 META_ALT_LOCKED 时的兜底）：
        // 两次 Alt 抬起间隔 <350ms → 开启键帽副字符锁定模式；锁定中单击 Alt → 解除。
        // 与系统级锁定位（metaState 0x200，见 onKeyDown）并存，两种来源任一生效即可。
        if (keyCode == KeyEvent.KEYCODE_ALT_LEFT || keyCode == KeyEvent.KEYCODE_ALT_RIGHT) {
            val now = event?.eventTime ?: 0L
            // 本按下周期是否属于「按住 Alt 组合」（如 Alt+字母）——是则松开算组合收尾，
            // 不进入单次待命；只有单独点按 Alt（无组合消费）才进入单次待命。
            val wasCombo = hwAltComboConsumed
            hwAltComboConsumed = false
            if (now - hwLastAltUpAt in 1..350) {
                // 双击 Alt：进入/退出持续软锁定
                hwAltLockOn = !hwAltLockOn
                hwLastAltUpAt = 0L
                // 双击不复位单次待命：若双击前处于单击待命态，用户应是连按出符号
            } else {
                if (hwAltLockOn) {
                    // 锁定中单击 Alt → 解除锁定（沿用原有语义）
                    hwAltLockOn = false
                    hwLastAltUpAt = now
                } else if (!wasCombo) {
                    // 纯点按 Alt（非双击、非锁定、非组合）→ 进入单次待命：仅对下一个字母生效
                    hwAltArmOnce = true
                    hwLastAltUpAt = now
                } else {
                    // 按住 Alt 组合收尾：不进待命，仅更新抬起时间
                    hwLastAltUpAt = now
                }
            }
            // 同步 Alt 锁定状态
            uiState.value = uiState.value.copy(hwAltLocked = hwAltLockOn)
            return true
        }
        // 物理 Shift 单击（按下到抬起间无其他按键）切换中英文，与 PC 中文输入法习惯一致；
        // 复用软键盘 earth 键的 ime_switch 链路（USER_TOGGLE，会话级不持久化）。
        // 组合使用（Shift+字母等）时放行 super；CapsLock 按住时按 Shift 是换挡意图，不切。
        if (isShiftKeyCode(keyCode) && !shiftComboDetected && event?.isCapsLockOn != true) {
            dispatchKey("ime_switch")
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    override fun sendKeyEvent(keyCode: Int) {
        currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    override fun moveCursor(direction: Int) {
        if (direction == 0) return
        if (candidateState.value.isComposing && !isT9Schema(uiState.value.currentSchemaId)) {
            // 组合态（仅全键盘）：移动编码编辑光标。光标由宿主维护、仅是插入/删除
            // 位置——librime caret 恒在编码末尾，候选始终针对整个编码转换；编辑操作
            // （退格/字母）由路由层按此位置拦截处理。上屏（空闲态）后走下方编辑器光标逻辑
            val input = rimeEngine.getInput()
            if (input.isNotEmpty()) {
                val base = if (editingCaretPos < 0) input.length else editingCaretPos
                val target = (base + direction).coerceIn(0, input.length)
                editingCaretPos = if (target >= input.length) -1 else target
                // 编码快照供 displayCaretOffset 失同步自愈比对
                editingCaretInput = if (editingCaretPos >= 0) input else ""
                updateUI()
            }
        } else {
            val ic = currentInputConnection ?: return
            var movedBySelection = false
            try {
                val req = android.view.inputmethod.ExtractedTextRequest()
                val extracted = ic.getExtractedText(req, 0)
                if (extracted != null && extracted.selectionStart >= 0) {
                    val newPos = (extracted.selectionStart + direction)
                        .coerceIn(0, extracted.text?.length ?: 0)
                    ic.setSelection(newPos, newPos)
                    movedBySelection = true
                }
            } catch (_: Exception) {}
            if (!movedBySelection) {
                val keyCode = if (direction < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
                repeat(abs(direction)) {
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                    ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
                }
            }
        }
    }

    override fun executeCommand(name: String) {
        when (name) {
            "clear_composition" -> {
                keyRouter.postRimeJob {
                    rimeEngine.clearComposition()
                    withContext(Dispatchers.Main) {
                        mainHandler.post { updateUI() }
                    }
                }
            }
            "show_ime_picker" -> {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                @Suppress("DEPRECATION")
                imm.showInputMethodPicker()
            }
            else -> FileLogger.w(TAG, "Unknown command: $name")
        }
    }

    override fun repeatLastInput() {
        val lastText = predictionManager.lastCommittedText
        if (lastText.isNotEmpty()) {
            currentInputConnection?.commitText(lastText, 1)
        }
    }

    override fun dispatchKey(key: String) {
        // 与物理键盘 onKeyDown 同一入口：handleKeyPress 内部自行调度到 key-processing 线程
        keyRouter.handleKeyPress(key, false)
    }

    override fun cycleSchema() {
        schemaController.cycleSchema()
    }

    // ── 原有方法 ──

    
    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        loadDarkModePreference()
        // v9.32：记住当前编辑框所属应用（无候选时上滑发送只在微信生效）
        currentEditorPackage = attribute?.packageName ?: ""
        // v9.51：进入输入会话（点了文本框）——键盘触摸板事件从现在起由输入法接管
        imeEditorActive = true
        FileLogger.w(TAG, "ime: input started pkg=$currentEditorPackage restart=$restarting")

        // 敏感输入框（密码等）判定 + composing 去重标志重置（详见 PluginEventDispatcher）
        pluginEvents.onStartInput(attribute)

        // 受限输入框判定（密码/终端/NO_SUGGESTIONS）：供英文联想等补全功能短路
        editorRestricted = EditorInfoClassifier.isRestrictedEditor(attribute)
        // 秘密输入框判定（密码/终端，不含 NO_SUGGESTIONS）：英文联想/回删替换的禁用线
        editorSecret = EditorInfoClassifier.isSecretEditor(attribute)

        // 输入 target 变化：旧编辑框的 composing 区域不再可达，复位标记。
        // 防御 stale 标记导致 endComposingInputBox 对新编辑框执行 setComposingText("")
        // （无 composing 时会在光标处插入空串，选中文字时等于删除选区）。
        if (!restarting) {
            inputBoxComposingActive = false
        }

        predictionManager.clearCommittedText()
        selfWriteCaret.reset()
        // 新输入会话清空 partial commit 累积：外部 UI（如设置页输入框"清除"按钮仅清 Compose
        // state）会触发 restartInput → 此处重建 T9，若残留累积会被 buildT9DisplayState 拼进
        // preedit 回灌输入框（2026-08-07 日志实证：清除后 testText 从 '' 回灌为 '几乎'）。
        t9PartialSegments.clear()
        debugLog("onStartInput: cleared lastCommittedText")

        // 跨进程同步文件日志开关（开关在主进程设置页切换）。
        // 同步到 native：控制 rime JNI 的按键/候选 logcat 日志（tag XimeRime），
        // postRimeJob 在 key-processing 线程执行，避免主线程等 rimeLock。
        val verboseLogging = SettingsPreferences.isVerboseLoggingEnabled(this)
        FileLogger.setVerboseLoggingEnabled(verboseLogging)
        keyRouter.postRimeJob { rimeEngine.setVerboseLogging(verboseLogging) }
        
        if (RimeEngine.isInitialized()) {
            // 部署/全量编译进行中：不执行 schema 切换（switchSchema 会等待 rimeLock，
            // 60MB 词库编译可达 30s+，主线程等待会导致 ANR）。部署完成后
            // initRimeEngine 的流程会自动切换到正确方案，这里只做 UI 状态恢复。
            if (!rimeEngine.isMaintaining()) {
                val savedSchema = SettingsPreferences.getCurrentSchema(this)
                val currentSchema = rimeEngine.getCurrentSchema()
                val availableSchemas = rimeEngine.getAvailableSchemas()
                debugLog("onStartInput: saved=$savedSchema, current=$currentSchema, available=${availableSchemas.joinToString()}")
                
                val actualSchema: String
                when {
                    isHandwritingSchema(savedSchema) -> {
                        debugLog("onStartInput: saved schema is handwriting, checking model files")
                        val hwDir = com.kingzcheung.xime.model.ModelStorage.getModelDir(this, "ochwpro")
                        com.kingzcheung.xime.model.ModelStorage.migrateLegacyForModel(this, "ochwpro")
                        val modelFile = java.io.File(hwDir, "ochwpro.onnx")
                        val charIndexFile = java.io.File(hwDir, "char_index.json")
                        if (!modelFile.exists() || !charIndexFile.exists()) {
                            FileLogger.w(TAG, "Handwriting model not found, falling back to first available schema")
                            android.widget.Toast.makeText(
                                this, tr(R.string.s_qingxianxiazaishouxiemoxing), android.widget.Toast.LENGTH_LONG
                            ).show()
                            val fallbackSchema = if (availableSchemas.isNotEmpty()) {
                                availableSchemas.first()
                            } else {
                                savedSchema
                            }
                            schemaController.applyPageSizeSetting(fallbackSchema)
                            rimeEngine.switchSchema(fallbackSchema)
                            SchemeStore.setCurrent(this, fallbackSchema)
                            actualSchema = fallbackSchema
                        } else {
                            debugLog("onStartInput: saved schema is handwriting, keeping handwriting mode")
                            keyboardViewModel.switchMain(com.kingzcheung.xime.keyboard.MainType.HANDWRITING)
                            // 手写模型按"用键盘时加载"管理：不在此加载/重载，
                            // 布局创建（LaunchedEffect）与落笔时的 predict 自愈兜底
                            actualSchema = savedSchema
                        }
                    }
                    savedSchema in availableSchemas -> {
                        if (savedSchema != currentSchema) {
                            debugLog("onStartInput: Switching to saved schema: $savedSchema")
                            schemaController.applyPageSizeSetting(savedSchema)
                            rimeEngine.switchSchema(savedSchema)
                        } else {
                            // 方案未变：select_schema 会重建全部 processor/translator（连用户词典一起重开），
                            // 而 current==saved 已证明当前会话的引擎应用了该方案（会话重建后 current 是
                            // ".default"）。这里跳过重建，只兜底清一次上轮可能残留的组合态
                            //（原实现靠 ApplySchema 的 context.Clear 顺带完成）。
                            debugLog("onStartInput: Schema already active, skip redundant switch")
                            rimeEngine.clearComposition()
                        }
                        actualSchema = savedSchema
                    }
                    SchemaManager.isSchemaCompiled(this@XimeInputMethodService, savedSchema) -> {
                        debugLog("onStartInput: Schema compiled but not in get_schema_list, switching anyway")
                        schemaController.applyPageSizeSetting(savedSchema)
                        rimeEngine.switchSchema(savedSchema)
                        actualSchema = savedSchema
                    }
                    availableSchemas.isNotEmpty() -> {
                        val fallbackSchema = availableSchemas.first()
                        debugLog("onStartInput: savedSchema '$savedSchema' not available, falling back to '$fallbackSchema'")
                        schemaController.applyPageSizeSetting(fallbackSchema)
                        rimeEngine.switchSchema(fallbackSchema)
                        SchemeStore.setCurrent(this, fallbackSchema)
                        actualSchema = fallbackSchema
                    }
                    else -> actualSchema = savedSchema
                }
                sessionController.updateSchemaName()
                
                // 从 user.yaml 恢复方案选项（中/西、简/繁等，含 ascii_mode）
                sessionController.restorePersistedSchemaOptions()
                updateUI()
            } else {
                debugLog("onStartInput: deployment in progress, skipping schema switch")
            }
        }

        uiState.value = uiState.value.copy(
            inputSessionId = System.nanoTime(),
            isInputSessionRestarting = restarting,
            isSttEnabled = SettingsPreferences.isSttEnabled(this@XimeInputMethodService),
        )

        // 重置键盘布局到初始状态，避免切换应用后仍残留之前的布局（如英文、数字、符号）。
        // 必须携带当前 schemaId，否则 T9/笔画等专用布局会被错误重置为默认全键盘。
        // restarting=true 表示同一输入会话内的状态刷新（应用 restartInput），此时不应
        // 重置布局，否则数字/符号面板会在输入中被切回全键盘。
        if (RimeEngine.isInitialized() && !restarting) {
            // ascii 确定性决策：默认中文（英文态不跨收起存活），密码框临时英文。
            // 不读引擎当前值——上次会话收起时的落点不再决定本次初始状态
            val startAscii = asciiModeController.applyStartDecision(attribute)
            FileLogger.i(TAG, "onStartInput: reset keyboard, startAscii=$startAscii")
            uiState.value = uiState.value.copy(isAsciiMode = startAscii)
            // currentSchemaId 为空（如引擎重建后 updateSchemaName 尚未完成）时，
            // 用持久化方案兜底，避免布局退化为 26 键全键盘
            val schemaId = uiState.value.currentSchemaId
                .ifBlank { SettingsPreferences.getCurrentSchema(this) }
            // 纯数字输入框（号码/验证码等）自动进入数字面板，可由设置关闭
            val forceNumberPanel = EditorInfoClassifier.isNumberEditor(attribute) &&
                SettingsPreferences.isAutoNumberKeyboardEnabled(this)
            debugLog(
                "onStartInput: editor inputType=0x${Integer.toHexString(attribute?.inputType ?: 0)}, " +
                    "restricted=$editorRestricted, forceNumberPanel=$forceNumberPanel"
            )
            keyboardViewModel.resetKeyboard(startAscii, schemaId, forceNumberPanel)
        } else {
            val rimeAscii = if (RimeEngine.isInitialized()) rimeEngine.isAsciiMode() else "n/a"
            FileLogger.i(TAG, "onStartInput: skip keyboard reset, restarting=$restarting, rimeAscii=$rimeAscii, ui=${uiState.value.isAsciiMode}")
        }

        // 先重置候选状态到初始值，避免前一 session 的残留状态影响新输入
        candidateState.value = CandidateState()

        // 获取最近30秒的剪切板内容
        ensureClipboardManagerInitialized()
        try {
            recentClipboardItemsState.value = clipboardManager.getRecentItems(30)
            // 将最近剪切板内容显示在候选栏
            candidateState.value = candidateState.value.copy(
                candidates = recentClipboardItemsState.value.map { it.text },
                candidateComments = emptyList(),
                isShowingRecentClipboard = true
            )
        } catch (e: Exception) {
            FileLogger.e(TAG, "Failed to get recent clipboard items", e)
        }

        // 监听clipboardItems变化，更新候选栏
        clipboardCollectorJob?.cancel()
        clipboardCollectorJob = serviceScope.launch {
            clipboardManager.clipboardItems.collect { _ ->
                val items = clipboardManager.getRecentItems(30)
                recentClipboardItemsState.value = items
                if (items.isNotEmpty()) {
                    // 清空Rime联想词等
                    rimeEngine.clearComposition()
                    candidateState.value = candidateState.value.copy(
                        candidates = items.map { it.text.take(8) + if (it.text.length > 8) "..." else "" },
                        candidateComments = emptyList(),
                        inputText = "",
                        isComposing = false,
                        associationCandidates = emptyList(),
                        isShowingRecentClipboard = true
                    )
                } else if (candidateState.value.isShowingRecentClipboard) {
                    // 如果没有recent items，清空候选栏
                    candidateState.value = candidateState.value.copy(
                        candidates = emptyList(),
                        candidateComments = emptyList(),
                        isShowingRecentClipboard = false,
                        candidateActions = emptyList()
                    )
                }
            }
        }

        // 硬件键盘会话态复位：Alt 软锁定与临时符号面板不跨输入会话存活
        hwAltLockOn = false
        hwAltArmOnce = false
        hwAltComboConsumed = false
        hwLastAltUpAt = 0L
        uiState.value = uiState.value.copy(hwAltLocked = false)
        if (uiState.value.hwSymbolPanel) {
            uiState.value = uiState.value.copy(hwSymbolPanel = false)
        }
        hwCandidateCardBounds = null

        attribute?.let { updateEnterKeyText(it) }
    }
    
    private val highlightIndex = mutableIntStateOf(0)


    /** 硬件 Alt 软锁定（双击 Alt 开启键帽副字符模式；Key2 等机型驱动不下发 META_ALT_LOCKED 的兜底）。 */
    private var hwAltLockOn = false

    /** 硬件 Alt 单次待命：单击 Alt（非双击、非按住组合）后，仅对下一个字母按键生效一次，
     *  输出该键帽 Alt 层副字符后自动熄灭（不进入持续锁定）。与双击软锁 hwAltLockOn 独立。 */
    private var hwAltArmOnce = false

    /** 按住 Alt 组合是否已消费过按键（Alt+字母输出副字符等）：用于 onKeyUp 区分「点按待命」与
     *  「按住组合」，避免按住 Alt 打字母松开时被误判为单击待命而污染下一个字母。 */
    private var hwAltComboConsumed = false

    /** 上一次物理 Alt 抬起时间（eventTime），用于双击判定。 */
    private var hwLastAltUpAt = 0L

    /** 硬件候选栏卡片实测矩形（窗口坐标）：onComputeInsets 触摸区唯一真源；null=卡片隐藏。 */
    private var hwCandidateCardBounds: android.graphics.Rect? = null

    /** 飞字（v9.17）：键盘触摸板上滑检测状态（事件来源 InputMethodService.onGenericMotionEvent）。 */
    private var kbSwipeStartY = -1f
    private var kbSwipeStartX = -1f
    private var kbSwipeTriggered = false
    private var kbSwipeInvalid = false
    /** 当前手势模式（KB_SWIPE_*）。 */
    private var kbSwipeMode = KB_SWIPE_NONE
    /** 拂除模式已删字数（抬手时提示）。 */
    private var kbWipeDeleted = 0
    /** 双击检测：上次按下时间/位置。 */
    private var kbLastTapAt = 0L
    private var kbLastTapX = -1f
    private var kbLastTapY = -1f
    /** 光标模式开关与模式切换防抖时间。 */
    private var hwCursorMode = false
    private var kbCursorModeToggledAt = 0L
    /** 光标模式累计移动步数（每次滑动清零）。 */
    private var kbCursorMoved = 0
    /** 右滑撤销缓冲：最近一次拂除删掉的文本（供右滑退回）。 */
    private val kbWipeUndoBuffer = StringBuilder()
    /** 本次撤销已退回字数。 */
    private var kbUndoRestored = 0
    private var kbLastY = -1f
    private var kbLastSwipeAt = 0L
    /** v9.36：本次手势的按下时刻与“按键是否参与”标记（键上滑=飞字/数字，纯触摸板滑=发送）。 */
    private var kbSwipeStartAt = 0L
    private var kbSwipeKeyDuring = false
    /** 本次手势是否已进入“发送”档（滑过 1.4 倍阈值后飘一次“发送”字 + 轻震）。 */
    private var kbSwipeSendArmed = false
    /** 最近一次按键时间（防误触：打字期间的手指位移不算上滑）。 */
    private var kbLastKeyAt = 0L
    /** 飞字开关/灵敏度（输入法弹出时从设置读取）。 */
    private var hwSwipeSelectEnabled = true
    private var hwSwipeSensitivity = 5
    /** v9.22：键盘手势分项开关（输入法弹出时从设置读取）。 */
    private var hwWipeEnabled = true
    private var hwUndoSwipeEnabled = true
    private var hwCursorModeEnabled = true
    /** v9.34：无候选时长距上滑发送（微信）/ 下滑换行（多行输入框）。 */
    private var hwSwipeSendEnabled = true
    private var hwSwipeNewlineEnabled = true
    private var hwSymbolSwipeEnabled = true
    private var hwGestureTrailEnabled = true
    /** v9.22：手势透明光效层（挂在 inputArea 顶层，底部对齐）。 */
    private var gestureTrail: GestureTrailView? = null
    /** 光效层当前挂在哪个窗口上；窗口重建后 token 会变，用于识别旧宿主。 */
    private var gestureTrailWindowToken: android.os.IBinder? = null
    /** v9.24：键盘触摸板设备 ID（首次识别后锁定，同设备任何来源事件一律吸收，
     *  防指针加速层把触摸板事件重标成 SOURCE_MOUSE 后透传成宿主点击）。 */
    private var kbTouchpadDeviceId = -1



    /** 物理键盘 Sym 键：紧凑模式下开/关屏幕符号面板（面板可见、可触屏点选上屏）。 */
    private fun toggleHwSymbolPanel() {
        val state = uiState.value
        FileLogger.w(
            TAG,
            "toggleHwSymbolPanel: enter, hwSymbolPanel=${state.hwSymbolPanel}, isAsciiMode(ui)=${state.isAsciiMode}, isAsciiMode(rime)=${rimeEngine.isAsciiMode()}, isCompact=${state.isCompact}"
        )
        if (!state.isCompact) {
            // 非紧凑（如已切到软键盘）时 Sym 仅做普通符号面板切换
            keyboardViewModel.dispatch(KeyboardDispatchAction.ShowCommonSymbol)
            FileLogger.w(TAG, "toggleHwSymbolPanel: non-compact -> ShowCommonSymbol, after rime ascii=${rimeEngine.isAsciiMode()}")
            return
        }
        val open = !state.hwSymbolPanel
        uiState.value = state.copy(hwSymbolPanel = open)
        keyboardViewModel.dispatch(
            if (open) KeyboardDispatchAction.ShowCommonSymbol
            else KeyboardDispatchAction.ExitPanel
        )
        FileLogger.w(
            TAG,
            "toggleHwSymbolPanel AFTER dispatch, open=$open, hwSymbolPanel=${uiState.value.hwSymbolPanel}, isAsciiMode(rime)=${rimeEngine.isAsciiMode()}, isAsciiMode(ui)=${uiState.value.isAsciiMode}"
        )
        // 触摸区随卡片显隐重算（紧凑候选栏区域 ↔ 全键盘区域）
        window.window?.decorView?.requestApplyInsets()
    }

    /** 硬件候选栏候选点选：普通候选走引擎选词，剪贴板面板按条目类型上屏。 */
    private fun selectHwCandidate(index: Int) {
        val cs = candidateState.value
        if (cs.isShowingRecentClipboard) {
            val item = recentClipboardItemsState.value.getOrNull(index) ?: return
            if (item.isImage) {
                textCommit.selectClipboardImage(item)
            } else {
                textCommit.selectClipboardItem(item.text)
            }
        } else {
            keyRouter.selectCandidate(index)
        }
        highlightIndex.intValue = 0
    }

    /** 硬件候选栏卡片实测矩形上报（Compose → insets 触摸区）。值未变化时不触发重算。 */
    private fun updateHwCandidateCardBounds(bounds: android.graphics.Rect?) {
        if (bounds == hwCandidateCardBounds) return
        hwCandidateCardBounds = bounds
        window.window?.decorView?.requestApplyInsets()
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        hwSwipeSelectEnabled = SettingsPreferences.isHwSwipeSelectEnabled(this)
        hwSwipeSensitivity = SettingsPreferences.getHwSwipeSelectSensitivity(this)
        hwWipeEnabled = SettingsPreferences.isHwWipeDeleteEnabled(this)
        hwUndoSwipeEnabled = SettingsPreferences.isHwUndoSwipeEnabled(this)
        hwCursorModeEnabled = SettingsPreferences.isHwCursorModeEnabled(this)
        hwSwipeSendEnabled = SettingsPreferences.isHwSwipeSendEnabled(this)
        hwSwipeNewlineEnabled = SettingsPreferences.isHwSwipeNewlineEnabled(this)
        hwSymbolSwipeEnabled = SettingsPreferences.isHwSymbolSwipeEnabled(this)
        hwGestureTrailEnabled = SettingsPreferences.isHwGestureTrailEnabled(this)
        ensureGestureTrail()
        info?.let { updateEnterKeyText(it) }
        hasHardwareKeyboard = SettingsPreferences.isHardwareKeyboardDetectionEnabled(this) &&
            resources.configuration.keyboard != android.content.res.Configuration.KEYBOARD_NOKEYS
        applyCompactMode()
        applyWindowBackground()
        updateCursorUpdateMonitoring()
    }

    /** 根据当前硬件键盘状态管理光标位置更新监听。 */
    private fun updateCursorUpdateMonitoring() {
        currentInputConnection?.requestCursorUpdates(
            if (hasHardwareKeyboard) {
                InputConnection.CURSOR_UPDATE_MONITOR or InputConnection.CURSOR_UPDATE_IMMEDIATE
            } else {
                0
            }
        )
    }

    private var anchorCoords = floatArrayOf(0f, 0f, 0f, 0f)

    override fun onUpdateCursorAnchorInfo(info: CursorAnchorInfo) {
        if (!hasHardwareKeyboard) return
        try {
            // 优先取光标【插入点】(insertionMarker)——它才是竖线应显示的位置；
            // getCharacterBounds(0) 是第 0 个字符的边界，有文字时会偏左/停在旧位置(v9.4 竖线偏移根因)。
            val imh = info.insertionMarkerHorizontal
            val imTop = info.insertionMarkerTop
            val imBottom = info.insertionMarkerBottom
            if (!imh.isNaN() && !imTop.isNaN() && !imBottom.isNaN()) {
                anchorCoords[0] = imh
                anchorCoords[1] = imBottom
                anchorCoords[2] = imh
                anchorCoords[3] = imTop
            } else {
                val bounds = info.getCharacterBounds(0)
                if (bounds != null) {
                    anchorCoords[0] = bounds.left
                    anchorCoords[1] = bounds.bottom
                    anchorCoords[2] = bounds.left
                    anchorCoords[3] = bounds.top
                } else {
                    // 无任何锚点信息：清零并隐藏竖线（组件据此不渲染，避免残留旧坐标）
                    uiState.value = uiState.value.copy(cursorX = 0, cursorY = 0, cursorVisible = false)
                    return
                }
            }
            if (anchorCoords.any(Float::isNaN)) return
            info.matrix.mapPoints(anchorCoords)
            val screenY = anchorCoords[1].toInt().coerceIn(0, resources.displayMetrics.heightPixels)
            val screenX = anchorCoords[0].toInt().coerceIn(0, resources.displayMetrics.widthPixels)
            uiState.value = uiState.value.copy(
                cursorX = screenX,
                cursorY = screenY,
                cursorVisible = true,
            )
        } catch (e: Exception) {
            FileLogger.e(TAG, "onUpdateCursorAnchorInfo failed", e)
        }
    }

    /**
     * 键盘触摸板事件入口（v9.17 飞字 / v9.20 拂除 / v9.21 光标与符号直滑 / v9.22 光效）。
     *
     * 关键机制：键盘触摸面板事件不进入 IME 窗口的 View 层，而是走
     * ViewRootImpl.ImeInputStage → InputMethodManager.dispatchInputEvent →
     * IInputMethodSession.dispatchGenericMotionEvent → 本回调，且发生在事件
     * 处理给宿主 App **之前**。返回 true 即拦截。
     * 参考实现：K12KB（tim-ecoder）InputMethodServiceCoreGesture，同为普通 IME 权限。
     *
     * v9.22 消费规则（重要）：键盘触摸板事件一律由输入法消费（return true），**绝不透传宿主**。
     * 透传时触摸板 raw 坐标会被宿主 App 当成屏幕像素触摸：微信聊天输入框被“点”到就失焦、
     * 光标消失、字打不进去（手动点输入框才恢复）。手势分项开关只控制功能启停，
     * 不改变“事件是否被吸收”。
     */
    override fun onGenericMotionEvent(event: android.view.MotionEvent?): Boolean {
        val e = event ?: return super.onGenericMotionEvent(event)
        // v9.24：触摸板按“设备”而非“事件源”识别——ROM 的指针加速层可能把部分触摸板
        // 事件重标成 SOURCE_MOUSE，单看事件源会漏网，透传后变成宿主鼠标点击（微信等
        // 输入框被点失焦、光标丢失、字打不进去）。设备能力含 SOURCE_TOUCHPAD 即视为
        // 键盘触摸板，锁定其 deviceId，该设备今后任何来源的事件一律吸收。
        val device = e.device
        val deviceIsKbTouchpad =
            device != null && (device.sources and android.view.InputDevice.SOURCE_TOUCHPAD) != 0
        if (deviceIsKbTouchpad && kbTouchpadDeviceId < 0) {
            kbTouchpadDeviceId = e.deviceId
            FileLogger.w(TAG, "gesture: lock touchpad deviceId=${e.deviceId} name=${device?.name}")
        }
        val eventIsKbTouchpad = e.isFromSource(android.view.InputDevice.SOURCE_TOUCHPAD) ||
            e.isFromSource(android.view.InputDevice.SOURCE_TOUCH_NAVIGATION)
        val absorb = eventIsKbTouchpad || deviceIsKbTouchpad ||
            (kbTouchpadDeviceId >= 0 && e.deviceId == kbTouchpadDeviceId)
        // 非键盘触摸板事件（鼠标等）：走系统默认分发
        if (!absorb) return super.onGenericMotionEvent(event)
        // v9.51：只有当前确实连着输入框（点了文本框、输入法被调起来——onStartInput 已置位）
        // 才接管键盘触摸板。
        // 没有输入框时事件原样交回系统/应用，键盘触摸板可以正常滚动、翻页——
        // 上游原版没有这套手势，任何时候都不接管；这里把“不接管”的范围还原回去。
        // 不用 isInputStarted()：它是 @hide API，编译期不可见；用自己记的会话标记
        // + 输入连接双重确认（onStartInput/onFinishInput 已维护，见 imeEditorActive）。
        val editorActive = imeEditorActive && currentInputConnection != null
        if (!editorActive) {
            if (kbSwipeMode != KB_SWIPE_NONE) {
                // 输入框中途丢失：把残留的手势状态清干净，避免下次进来带脏状态
                kbSwipeMode = KB_SWIPE_NONE
                kbSwipeStartX = -1f
                kbSwipeStartY = -1f
                kbLastY = -1f
                kbWipeDeleted = 0
                kbUndoRestored = 0
                kbCursorMoved = 0
                gestureTrail?.fadeOut()
            }
            return super.onGenericMotionEvent(event)
        }
        // v9.24：不再用“上滑选字”开关一票否决所有手势——各手势由自己的开关独立控制，
        // 事件无论如何一律吸收（防透传）。
        val composing = candidateState.value.isComposing &&
            candidateState.value.candidates.isNotEmpty()
        // 光标模式下开始打字（出现编码/候选）→ 自动退出光标模式，避免手势互相打架
        if (composing && hwCursorMode) {
            hwCursorMode = false
            gestureTrail?.fadeOut()
            FileLogger.w(TAG, "gesture: cursor mode auto-OFF on typing")
        }
        // v9.48：双击 = 在键盘触摸板上“轻敲两下”（触碰，不压下物理按键）。
        // 触摸层天然能区分：轻敲只有触摸事件，压键会额外产生按键事件。
        if (touchTapDoubleCheck(e)) return true
        // 打字中（有候选）：拦截手势流，抬手才判定（上滑选字 / 左滑清编码）
        // 非打字：按下先记起点，识别出左滑/右滑后接管（拂除删字/右滑撤销）
        if (!composing && kbSwipeMode == KB_SWIPE_NONE) {
            when (e.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN,
                android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                    // v9.21 修复：v9.20 这里直接放行没记起点，拂除（左滑删字）成死代码
                    kbSwipeStartX = e.x
                    kbSwipeStartY = e.y
                    kbLastY = e.y
                    kbSwipeInvalid = (android.os.SystemClock.uptimeMillis() - kbLastKeyAt) < 200L
                    // v9.36：记下本次手势的起始时刻，MOVE 里用“之后有没有按键”区分
                    // 键上滑（飞字/数字）与纯触摸板滑（发送）。
                    kbSwipeStartAt = android.os.SystemClock.uptimeMillis()
                    kbSwipeKeyDuring = false
                    kbSwipeSendArmed = false
                    // v9.28：非打字态手势（拂除/撤回/光标）同样对着当前窗口确认光效层
                    if (hwGestureTrailEnabled) ensureGestureTrail()
                    // 双击判定已在 onGenericMotionEvent 入口统一处理（v9.44），此处不再重复。
                    return true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    // 光标模式：左右滑移动光标（每滑 8% 键宽移 1 字符位）
                    if (hwCursorMode) {
                        cursorMoveProgress(e)
                        if (hwGestureTrailEnabled) gestureTrail?.showCursor(kbXRatio(e))
                        return true
                    }
                    // 左滑过识别门槛 → 拂除模式（实时删）
                    val dx = e.x - kbSwipeStartX
                    // v9.37：上滑不再按距离分档（短滑数字/长滑发送模糊带彻底取消）——
                    // ① 双击某列 = 该列数字/符号（见上面的双击分支）
                    // ② 长上滑（≥1.4 阈值）= 发送（保持 v9.36 逻辑，微距离要求不变，
                    //    但现在只作为“长距离上滑”触发，与数字（改双击）彻底分开）
                    // ③ 下滑换行逻辑不变
                    // ④ 双击光标模式取消，hwCursorMode 永远为 false
                    if (kbSwipeStartY >= 0f && kbLastKeyAt > kbSwipeStartAt) {
                        kbSwipeKeyDuring = true
                    }
                    if (!kbSwipeSendArmed && kbSwipeStartY >= 0f &&
                        currentEditorPackage != null && hwSwipeSendEnabled
                    ) {
                        val dyNow = kbSwipeStartY - e.y
                        val thrNow = swipeThresholdFor(e)
                        if (dyNow >= thrNow * 0.8f && kotlin.math.abs(dx) < dyNow * 0.6f) {
                            kbSwipeSendArmed = true
                            gestureTrail?.showFlyUp(
                                "发送",
                                kbXRatio(e),
                                26f * resources.displayMetrics.scaledDensity,
                                0xFF7ED456.toInt(),
                            )
                            window?.window?.decorView?.performHapticFeedback(
                                android.view.HapticFeedbackConstants.CLOCK_TICK
                            )
                        }
                    }
                    if (kbSwipeStartX >= 0f && dx < -swipeIdentifyFor(e) && hwWipeEnabled) {
                        kbSwipeMode = KB_SWIPE_WIPE
                        kbWipeDeleted = 0
                        kbUndoRestored = 0
                        FileLogger.w(TAG, "gesture: enter WIPE start=${kbSwipeStartX.toInt()} x=${e.x.toInt()}")
                    } else if (kbSwipeStartX >= 0f && dx > swipeIdentifyFor(e) && hwUndoSwipeEnabled &&
                        kbWipeUndoBuffer.isNotEmpty()
                    ) {
                        // 右滑识别门槛 → 右滑撤销模式（缓冲空则没有可退内容，不进该模式）
                        kbSwipeMode = KB_SWIPE_UNDO
                        kbWipeDeleted = 0
                        kbUndoRestored = 0
                        FileLogger.w(
                            TAG,
                            "gesture: enter UNDO start=${kbSwipeStartX.toInt()} x=${e.x.toInt()} " +
                                "buf=${kbWipeUndoBuffer.length}",
                        )
                    } else {
                        // v9.22：未识别手势也不透传宿主
                        return true
                    }
                }
                android.view.MotionEvent.ACTION_POINTER_UP -> {
                    // v9.36：多指抬手不参与手势判定，判定统一放在 ACTION_UP。
                    // v9.50：手势进行中（拂除/撤销）忽略多指抬手——原来这里无条件把模式复位成
                    // NONE，手指抖动、掌缘碰到触摸板触发多指后，同一次滑动会被重新识别成另一个
                    // 方向：右滑退回 → 又被当成左滑删掉（删的字重新进缓冲）→ 再右滑退回，
                    // 内容越退越多（“你好”变成“你好你好你好”）。
                    if (kbSwipeMode != KB_SWIPE_NONE) return true
                    kbSwipeStartX = -1f; kbSwipeStartY = -1f; kbLastY = -1f
                    kbWipeDeleted = 0
                    kbUndoRestored = 0
                    kbCursorMoved = 0
                    gestureTrail?.fadeOut()
                    return true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    // v9.37 手势终版（无候选状态）：
                    //  双击某列（同一位置 80~450ms 内两击）→ 上屏该列数字/符号
                    //  长上滑（≥1.4 阈值，仅微信）→ 发送（MOVE 时已飘“发送”+轻震提示）
                    //  短上滑出数字的旧行为已删除（改双击），避免与发送混淆
                    //  下滑（≥2.2 阈值）→ 插入一个空格（v9.53 起，原来是换行）
                    val dy = kbSwipeStartY - e.y
                    val dx = e.x - kbSwipeStartX
                    val thr = swipeThresholdFor(e)
                    val vertical = kotlin.math.abs(dx) < kotlin.math.abs(dy) * 0.6f
                    val wechat = currentEditorPackage == "com.tencent.mm"
                    // 下滑门槛保持 2.2 倍阈值（防误触）。v9.53 起下滑插空格而不是回车，
                    // 不再需要“只在多行输入框生效”的限制——空格不会触发任何宿主动作。
                    val downThreshold = thr * 2.2f
                    val canNewline = supportsNewlineEditor()
                    // v9.35 修“上滑也换行”：只要有明显的向上位移（dy ≥ 0.4 阈值），
                    // 一律不允许进换行分支。此前只看 -dy ≥ 门槛，斜滑/坐标抖动时
                    // 上滑可能同时满足两个条件，表现成上滑也换行。
                    val upIntent = dy >= thr * 0.4f
                    // v9.36 修「打完字自动换行」：抬手必须有本次 DOWN 记录的起点。
                    // 打字时按键会连带产生触摸事件，上屏后可能收到一个没有对应 DOWN 的孤立 UP；
                    // 那时 kbSwipeStartY 还是 -1f，dy = -1 - e.y 是个巨大负值，被当成“长距下滑”
                    // 于是一上屏就插了个换行。起点无效一律不判定手势。
                    val startValid = kbSwipeStartX >= 0f && kbSwipeStartY >= 0f
                    // 距上次物理按键的时间：刚打完字的 400ms 内手还在键盘上移动/抬起，
                    // 这段时间不做下滑判定（上滑发送仍允许，它是用户主动动作）。
                    val sinceKey = android.os.SystemClock.uptimeMillis() - kbLastKeyAt
                    val quiet = sinceKey >= 400L
                    // v9.33 诊断：每次无候选抬手都记下距离/阈值/判定输入，装上看日志能直接定位
                    FileLogger.w(
                        TAG,
                        "swipeUpDown: dy=${dy.toInt()} dx=${dx.toInt()} thr=${thr.toInt()} " +
                            "vertical=$vertical wechat=$wechat newlineOk=$canNewline " +
                            "upIntent=$upIntent startValid=$startValid sinceKey=$sinceKey " +
                            "invalid=$kbSwipeInvalid",
                    )
                    when {
                        // v9.43：全应用生效（不限微信）；不再受 keyDuring/invalid 闸——
                        // Key2 电容键上起滑几乎必带按键事件，那些“防误触”闸会把正常上滑
                        // 全部挡掉（v9.36~v9.42 发送发不出的共同根因）
                        startValid && vertical && dy >= thr * 0.8f && hwSwipeSendEnabled ->
                            triggerSwipeSend()
                        startValid && quiet && !kbSwipeInvalid && vertical && !upIntent &&
                            -dy >= downThreshold && hwSwipeNewlineEnabled -> {
                            // v9.53：下滑改为插入一个空格（原来是换行）。
                            // 空格在任何输入框都安全（不会触发发送），所以不再限定多行输入框。
                            val ic = currentInputConnection
                            if (ic != null) {
                                ic.commitText(" ", 1)
                            } else {
                                sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_SPACE)
                            }
                            FileLogger.w(TAG, "swipe space: pkg=$currentEditorPackage")
                        }
                    }
                    kbSwipeMode = KB_SWIPE_NONE
                    kbSwipeStartX = -1f; kbSwipeStartY = -1f; kbLastY = -1f
                    kbWipeDeleted = 0
                    kbUndoRestored = 0
                    kbCursorMoved = 0
                    gestureTrail?.fadeOut()
                    return true
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    kbSwipeMode = KB_SWIPE_NONE
                    kbSwipeStartX = -1f; kbSwipeStartY = -1f; kbLastY = -1f
                    kbWipeDeleted = 0
                    kbUndoRestored = 0
                    kbCursorMoved = 0
                    gestureTrail?.fadeOut()
                    return true
                }
                else -> return true
            }
        }
        // v9.19：抬手才判定 + 按键否决；v9.20：左滑改为黑莓式拂除（滑动实时删）
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN,
            android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                kbSwipeStartX = e.x
                kbSwipeStartY = e.y
                kbLastY = e.y
                kbSwipeTriggered = false
                kbSwipeInvalid = (android.os.SystemClock.uptimeMillis() - kbLastKeyAt) < 200L
                kbSwipeMode = if (composing) KB_SWIPE_COMPOSING else KB_SWIPE_NONE
                // v9.36：每次按下都重置手势档位状态（两段共用同一套手势状态）
                kbSwipeStartAt = android.os.SystemClock.uptimeMillis()
                kbSwipeKeyDuring = false
                kbSwipeSendArmed = false
                kbWipeDeleted = 0
                // v9.28：每次手势按下都对着“当前窗口”重新确认光效层。
                // 只依赖 isAttachedToWindow 会漏掉“仍挂在已隐藏旧窗口”的情况。
                if (hwGestureTrailEnabled) ensureGestureTrail()
                // v9.27：按下先给一帧很短的蓝色光柱，快速上滑/中间帧很少时也能看到动画
                if (composing && hwGestureTrailEnabled && hwSwipeSelectEnabled) {
                    gestureTrail?.showSelect(kbXRatio(e), 0.12f)
                }
            }
            android.view.MotionEvent.ACTION_MOVE -> {
                // v9.36：手势期间按过键 → 记为“键上滑”（只飞字，不发送）
                if (kbSwipeStartY >= 0f && kbLastKeyAt > kbSwipeStartAt) {
                    kbSwipeKeyDuring = true
                }
                // 拂除模式（非打字态删字）：实时删，每滑过 8% 键宽删 1 字
                if (kbSwipeMode == KB_SWIPE_WIPE && !kbSwipeInvalid) {
                    wipeDeleteProgress(e)
                }
                // 右滑撤销模式：实时退回已删字（与拂除对称，滑多远退多少）
                if (kbSwipeMode == KB_SWIPE_UNDO && !kbSwipeInvalid) {
                    undoRestoreProgress(e)
                }
                // v9.22 手势光效（上滑光柱 / 拂除红带 / 撤销绿带）
                if (!kbSwipeInvalid) feedGestureTrail(e, kbSwipeMode)
                kbLastY = e.y
            }
            android.view.MotionEvent.ACTION_UP,
            android.view.MotionEvent.ACTION_POINTER_UP -> {
                var swipeSelectDone = false
                // v9.36：同样要求有效起点，避免残留的 -1f 起点被算成巨大位移
                val startValid = kbSwipeStartX >= 0f && kbSwipeStartY >= 0f
                if (startValid && !kbSwipeInvalid && kbSwipeMode == KB_SWIPE_COMPOSING && hwSwipeSelectEnabled) {
                    val dy = kbSwipeStartY - e.y
                    val dx = e.x - kbSwipeStartX
                    val thrY = swipeThresholdFor(e)
                    val thrX = swipeHThresholdFor(e)
                    // v9.20 垂直约束放宽 0.6→0.85、门槛 12%→8%（修复左滑无反应）
                    when {
                        dy > thrY && kotlin.math.abs(dx) < dy * 0.85f ->
                            swipeSelectDone = triggerSwipeCommit(e)
                        dx < -thrX && kotlin.math.abs(dy) < kotlin.math.abs(dx) * 0.85f ->
                            clearBySwipeLeft()
                        else -> FileLogger.w(
                            TAG, "swipeLeft: dx=${dx.toInt()} dy=${dy.toInt()} " +
                                "thrX=${-thrX.toInt()} thrY=${thrY.toInt()} no-match"
                        )
                    }
                    // v9.25 抬手补最后一帧：选字成功时光柱冲顶再渐隐（快速滑动中间帧少，
                    // 不补帧会"一闪而过/看不见"——这是"动画只用一次"的主因）
                    if (swipeSelectDone && hwGestureTrailEnabled) {
                        gestureTrail?.showSelect(kbXRatio(e), 1f)
                    }
                } else if (kbSwipeMode == KB_SWIPE_WIPE) {
                    if (kbWipeDeleted > 0) {
                        Toast.makeText(this, "拂除 $kbWipeDeleted 字", Toast.LENGTH_SHORT).show()
                        FileLogger.w(TAG, "wipe: released, deleted=$kbWipeDeleted")
                        // v9.25：补最后一帧，整条光带渐隐
                        if (hwGestureTrailEnabled) {
                            gestureTrail?.showWipe(kbXRatioOf(kbSwipeStartX, e), kbXRatio(e))
                        }
                    }
                } else if (kbSwipeMode == KB_SWIPE_UNDO) {
                    if (kbUndoRestored > 0) {
                        Toast.makeText(this, "已退回 $kbUndoRestored 字", Toast.LENGTH_SHORT).show()
                        FileLogger.w(TAG, "undo: released, restored=$kbUndoRestored")
                        // v9.25：补最后一帧
                        if (hwGestureTrailEnabled) {
                            gestureTrail?.showUndo(kbXRatioOf(kbSwipeStartX, e), kbXRatio(e))
                        }
                    }
                }
                kbSwipeTriggered = false
                kbSwipeInvalid = false
                kbSwipeMode = KB_SWIPE_NONE
                kbSwipeStartY = -1f
                kbSwipeStartX = -1f
                kbLastY = -1f
                kbWipeDeleted = 0
                kbUndoRestored = 0
                kbCursorMoved = 0
                gestureTrail?.fadeOut()
            }
            android.view.MotionEvent.ACTION_CANCEL -> {
                kbSwipeTriggered = false
                kbSwipeInvalid = false
                kbSwipeMode = KB_SWIPE_NONE
                kbSwipeStartY = -1f
                kbSwipeStartX = -1f
                kbLastY = -1f
                kbWipeDeleted = 0
                kbUndoRestored = 0
                kbCursorMoved = 0
                gestureTrail?.fadeOut()
            }
        }
        return true
    }

    /** 左滑识别门槛（X 量程 8%；比触发门槛略高，防止误入拂除）。 */
    private fun swipeIdentifyFor(e: android.view.MotionEvent): Float {
        val xRange = e.device?.getMotionRange(android.view.MotionEvent.AXIS_X)
        val span = xRange?.let { it.max - it.min } ?: 0f
        return if (span > 1f) span * 0.08f
        else resources.displayMetrics.widthPixels * 0.08f
    }


    /** 左滑清空：清掉当前输入编码（已上屏文字不动），重新开始输入。 */
    private fun clearBySwipeLeft() {
        val now = System.currentTimeMillis()
        if (now - kbLastSwipeAt < 400L) return
        kbLastSwipeAt = now
        try {
            rimeEngine.clearComposition()
            candidateState.value = candidateState.value.copy(
                candidates = emptyList(),
                candidateComments = emptyList(),
                inputText = "",
                preeditText = "",
                isComposing = false,
                hasNextPage = false,
                hasPrevPage = false,
            )
            FileLogger.w(TAG, "swipeLeft: clear composition")
            Toast.makeText(this, "已清空，重新输入", Toast.LENGTH_SHORT).show()
        } catch (ex: Exception) {
            FileLogger.w(TAG, "swipeLeft clear failed: ${ex.message}")
        }
    }

    /** 左滑触发/删除步进阈值（X 量程 8%）。 */
    private fun swipeHThresholdFor(e: android.view.MotionEvent): Float {
        val xRange = e.device?.getMotionRange(android.view.MotionEvent.AXIS_X)
        val span = xRange?.let { it.max - it.min } ?: 0f
        return if (span > 1f) span * 0.08f
        else resources.displayMetrics.widthPixels * 0.08f
    }

    /**
     * v9.37 双击取键位字符：按 Key2 键帽实拍表（内置）定位到具体键，取该键 Alt 层字符。
     *
     * 为什么不用 xime.yaml 的 swipe_up：那套是 9900/Classic 风格（q=1…p=0），
     * 与 Key2 键帽印的 # 1 2 3 ( ) _ - + @ 完全不同，直接用会打错字符。
     *
     * 中文态上中文标点，英文态上键帽原字符（见 [altForCurrentMode]）。
     * 功能键（alt/删除/$/回车/shift/sym/空格/空白键）格内无字符，双击不动作。
     */
    private fun altHitAt(e: android.view.MotionEvent): Triple<String, String, Float>? {
        val xRange = e.device?.getMotionRange(android.view.MotionEvent.AXIS_X)
        val yRange = e.device?.getMotionRange(android.view.MotionEvent.AXIS_Y)
        val xMin = xRange?.min ?: 0f
        val xSpan = xRange?.let { it.max - it.min }?.takeIf { it > 1f }
            ?: resources.displayMetrics.widthPixels.toFloat()
        val yMin = yRange?.min ?: 0f
        val ySpan = yRange?.let { it.max - it.min }?.takeIf { it > 1f }
            ?: resources.displayMetrics.heightPixels.toFloat()
        val xr = ((e.x - xMin) / xSpan).coerceIn(0f, 0.9999f)
        val yr = ((e.y - yMin) / ySpan).coerceIn(0f, 0.9999f)
        val rows = key2AltRows
        val rowIdx = (yr * rows.size).toInt().coerceIn(0, rows.size - 1)
        val row = rows[rowIdx]
        val totalW = row.sumOf { it.third.toDouble() }.toFloat().takeIf { it > 0f } ?: return null
        val local = xr * totalW
        var acc = 0f
        var hit: Triple<String, String, Float>? = null
        for (cell in row) {
            if (local < acc + cell.third) {
                hit = cell
                break
            }
            acc += cell.third
        }
        return hit?.also {
            FileLogger.w(
                TAG,
                "dtap key: row=$rowIdx key=${it.first} yr=${"%.2f".format(yr)} xr=${"%.2f".format(xr)} " +
                    "raw=${it.second} ascii=${uiState.value.isAsciiMode}",
            )
        }
    }

    /**
     * v9.44：双击上屏键帽字符。
     *
     * 走 key-processing 队列：若第一下点击已经把字符/编码打进了输入框，先在队列里退一格，
     * 再在主线程 commit——顺序由队列保证，不会出现“先上字符又被退格删掉”的竞态。
     * 数字上屏后置位「数字后一位英文」。
     */
    private fun doubleTapAltAt(e: android.view.MotionEvent, backspaces: Int) {
        val hit = altHitAt(e) ?: return
        val rawAlt = hit.second
        if (rawAlt.isEmpty()) return
        val text = altForCurrentMode(rawAlt)
        if (text.isEmpty()) return
        // 飘字反馈：确认这次双击上的是哪个字符
        gestureTrail?.showFlyUp(
            text,
            kbXRatio(e),
            26f * resources.displayMetrics.scaledDensity,
            0xFF7ED456.toInt(),
        )
        keyRouter.handleDoubleTapAlt(text, backspaces)
    }

    /**
     * v9.48：双击 = 在键盘触摸板上**轻敲两下**（这是触摸，不是压键）。
     *
     * 判据（全部满足才算）：
     *  · 每一下都是一次完整的轻敲：按下到抬起 ≤180ms，位移 ≤40（不是滑动、不是按住）；
     *  · 这一下期间**没有压过物理键**（kbLastKeyAt 早于本次按下）——压了键就是打字，不算敲；
     *  · 两下敲的是同一个键位；
     *  · 第二下在第一下抬起后 30~350ms 内按下。
     *
     * 因为两下都是纯触摸，本身不会打出任何字符，所以命中后直接上屏键帽字符即可，不需要退格。
     */
    private fun touchTapDoubleCheck(e: android.view.MotionEvent): Boolean {
        if (!hwSymbolSwipeEnabled) return false
        val now = android.os.SystemClock.uptimeMillis()
        when (e.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                kbTouchTapDownAt = now
                kbTouchTapX = e.x
                kbTouchTapY = e.y
                kbTouchTapKey = altHitAt(e)?.first
                // v9.48：这一下能不能当作“要敲字符的第一下”——
                //  · 没在组词：无编码、无待上屏英文（打字进行中一律不认）；
                //  · 手已停稳：距上一次按键 ≥250ms（刚打完字手指还在键盘上移动，容易带出两下）。
                val composingNow = candidateState.value.isComposing ||
                    candidateState.value.inputText.isNotEmpty() ||
                    candidateState.value.pendingEnglishText.isNotEmpty()
                val settled = now - kbLastKeyAt >= TTAP_SETTLE_MS
                kbTouchTapEligible = !composingNow && settled
                if (!kbTouchTapEligible) {
                    FileLogger.w(
                        TAG,
                        "dtap touchtap not eligible: composing=$composingNow settled=$settled " +
                            "sinceKey=${now - kbLastKeyAt}ms",
                    )
                }
                return false
            }
            android.view.MotionEvent.ACTION_UP -> {
                val dur = now - kbTouchTapDownAt
                val moved = kotlin.math.abs(e.x - kbTouchTapX) > TTAP_MAX_MOVE ||
                    kotlin.math.abs(e.y - kbTouchTapY) > TTAP_MAX_MOVE
                // 这一下期间压过物理键 → 是打字，不是敲
                val pressedKey = kbLastKeyAt >= kbTouchTapDownAt
                val key = kbTouchTapKey
                if (dur in 1..TTAP_MAX_MS && !moved && !pressedKey && key != null) {
                    val gap = now - kbTouchTapLastUpAt
                    if (kbTouchTapLastClean && kbTouchTapLastKey == key &&
                        gap in TTAP_GAP_MIN..TTAP_GAP_MAX &&
                        kbTouchTapEligible && kbTouchTapLastEligible
                    ) {
                        kbTouchTapLastClean = false
                        kbTouchTapLastKey = null
                        val text = altTextForKeyId(key) ?: return false
                        FileLogger.w(TAG, "dtap touchtap: key=$key gap=${gap}ms dur=${dur}ms text=$text")
                        keyRouter.handleDoubleTapAlt(text, 0)
                        return true
                    }
                    kbTouchTapLastUpAt = now
                    kbTouchTapLastKey = key
                    kbTouchTapLastClean = true
                    // 第一下必须是“可用状态”下敲的，第二下才算数
                    kbTouchTapLastEligible = kbTouchTapEligible
                } else {
                    if (kbTouchTapLastClean) {
                        FileLogger.w(
                            TAG,
                            "dtap touchtap rejected: dur=${dur}ms moved=$moved pressed=$pressedKey key=$key",
                        )
                    }
                    kbTouchTapLastClean = false
                }
                return false
            }
            android.view.MotionEvent.ACTION_CANCEL -> {
                kbTouchTapLastClean = false
            }
        }
        return false
    }

    /** 键 id → 当前模式下应上屏的键帽字符（见 [key2AltRows] 与 [altForCurrentMode]）。 */
    private fun altTextForKeyId(keyId: String): String? {
        for (row in key2AltRows) {
            for (cell in row) {
                if (cell.first == keyId) {
                    if (cell.second.isEmpty()) return null
                    return altForCurrentMode(cell.second)
                }
            }
        }
        return null
    }

    /**
     * Key2 键帽 Alt 层实拍表（每行：键 id、英文 Alt 字符、占宽格数）。
     * 行 1~3 各 10 格满宽（含删除/alt/$/回车等功能键占格），底排 7 键按实宽铺满。
     */
    private val key2AltRows: List<List<Triple<String, String, Float>>> = listOf(
        listOf(
            Triple("q", "#", 1f), Triple("w", "1", 1f), Triple("e", "2", 1f), Triple("r", "3", 1f),
            Triple("t", "(", 1f), Triple("y", ")", 1f), Triple("u", "_", 1f), Triple("i", "-", 1f),
            Triple("o", "+", 1f), Triple("p", "@", 1f),
        ),
        listOf(
            Triple("a", "*", 1f), Triple("s", "4", 1f), Triple("d", "5", 1f), Triple("f", "6", 1f),
            Triple("g", "/", 1f), Triple("h", ":", 1f), Triple("j", ";", 1f), Triple("k", "'", 1f),
            Triple("l", "\"", 1f), Triple("delete", "", 1f),
        ),
        listOf(
            Triple("alt", "", 1f), Triple("z", "7", 1f), Triple("x", "8", 1f), Triple("c", "9", 1f),
            Triple("v", "?", 1f), Triple("b", "!", 1f), Triple("n", ",", 1f), Triple("m", ".", 1f),
            Triple("dollar", "", 1f), Triple("enter", "", 1f),
        ),
        listOf(
            Triple("blank", "", 1f), Triple("shift", "", 1f), Triple("zero", "0", 1f),
            Triple("space", "", 2.5f), Triple("sym", "", 1f), Triple("grid", "", 1f),
            Triple("blank2", "", 1f),
        ),
    )

    /**
     * 按当前输入法状态取字符：中文态把标点转中文（，。？！：；（）与引号开/闭交替），
     * 其余（数字、# * / + @ _ 等）保持半角；英文态一律键帽原字符。
     * 引号开/闭交替：双击 K 出“后，下次双击 K 出”；中间出了其它字符则重新从开引号开始。
     */
    private fun altForCurrentMode(raw: String): String {
        if (uiState.value.isAsciiMode) return raw
        // v9.49：数字后紧跟的标点出半角（2.5、10:30、2026,12 这类）。
        // 消耗“数字后”标记；数字后跟字母则由路由层正常进编码（不留英文）。
        if (latinAfterDigitArmed && raw in HALF_PUNCT_AFTER_DIGIT) {
            latinAfterDigitArmed = false
            return raw
        }
        return when (raw) {
            "," -> "，"
            "." -> "。"
            "?" -> "？"
            "!" -> "！"
            ":" -> "："
            ";" -> "；"
            "(" -> "（"
            ")" -> "）"
            "\"" -> if (kbQuoteDqOpen) { kbQuoteDqOpen = false; "”" } else { kbQuoteDqOpen = true; "“" }
            "'" -> if (kbQuoteSqOpen) { kbQuoteSqOpen = false; "’" } else { kbQuoteSqOpen = true; "‘" }
            "_" -> "——"
            "-" -> "－"
            else -> {
                // 输入其它字符：引号交替重置，下次从开引号开始
                kbQuoteDqOpen = false
                kbQuoteSqOpen = false
                raw
            }
        }
    }

    /** v9.49：数字后可半角化的标点集合（与 altForCurrentMode 的全角转换表对应）。 */
    private val HALF_PUNCT_AFTER_DIGIT = setOf(",", ".", "?", "!", ":", ";", "(", ")", "\"", "'", "_", "-")

    /** 双引号开/闭交替状态：true=已出过开引号，下一次双击出闭引号。 */
    private var kbQuoteDqOpen = false
    /** 单引号开/闭交替状态。 */
    private var kbQuoteSqOpen = false

    /**
     * v9.21 右滑撤销：与拂除对称。拂除时记录被删文本，右滑时按滑距逐字写回
     * （commitText）。只回退未被其他编辑覆盖的最近一次拂除内容。
     */
    private fun undoRestoreProgress(e: android.view.MotionEvent) {
        val buf = kbWipeUndoBuffer
        if (buf.isEmpty()) return
        val dx = e.x - kbSwipeStartX
        val step = swipeHThresholdFor(e)
        // v9.50：退回的字从缓冲里取走（消费），而不是只用下标标记读过——
        // 原来每起一次右滑手势 kbUndoRestored 归零、缓冲还在，同一段能反复退回上屏。
        val maxTotal = kbUndoRestored + buf.length
        val want = (dx / step).toInt().coerceIn(0, maxTotal)
        var toRestore = want - kbUndoRestored
        if (toRestore <= 0) return
        if (toRestore > buf.length) toRestore = buf.length
        if (toRestore <= 0) return
        val text = buf.substring(0, toRestore)
        buf.delete(0, toRestore)
        kbUndoRestored += toRestore
        try {
            currentInputConnection?.commitText(text, 1)
            FileLogger.w(
                TAG,
                "undo: restore ${toRestore} chars '$text' (total ${kbUndoRestored}, left ${buf.length})",
            )
        } catch (ex: Exception) {
            FileLogger.w(TAG, "undo restore failed: ${ex.message}")
        }
    }

    /**
     * v9.21 光标模式：左右滑移动光标（每滑过 8% 键宽移 1 个字符位，
     * 支持 emoji 等代理对按码点计数太复杂，按代码单元走 sendKeyEvent 的 DPAD）。
     */
    private fun cursorMoveProgress(e: android.view.MotionEvent) {
        val dx = e.x - kbSwipeStartX
        val step = swipeHThresholdFor(e)
        val want = (dx / step).toInt()
        val moves = want - kbCursorMoved
        if (moves == 0) return
        try {
            repeat(kotlin.math.abs(moves)) {
                currentInputConnection?.sendKeyEvent(
                    android.view.KeyEvent(
                        android.view.KeyEvent.ACTION_DOWN,
                        if (moves > 0) android.view.KeyEvent.KEYCODE_DPAD_RIGHT
                        else android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                    )
                )
            }
            kbCursorMoved = want
            FileLogger.w(TAG, "cursor: moved $moves (step=1 char)")
        } catch (ex: Exception) {
            FileLogger.w(TAG, "cursor move failed: ${ex.message}")
        }
    }

    /** 拂除进度：从进入拂除起每滑过 thrX 删 1 字（黑莓式，划多远删多少）。
     *  删除前先把待删文本存入撤销缓冲，供右滑退回。 */
    private fun wipeDeleteProgress(e: android.view.MotionEvent) {
        val dx = kbSwipeStartX - e.x
        val step = swipeHThresholdFor(e)
        val want = (dx / step).toInt().coerceAtLeast(0)
        val toDelete = want - kbWipeDeleted
        if (toDelete > 0) {
            try {
                // 先读光标前文本，存撤销缓冲，再删（顺序重要：删了就读不到了）
                val ic = currentInputConnection
                val before = ic?.getTextBeforeCursor(toDelete, 0)?.toString() ?: ""
                if (before.length == toDelete) {
                    kbWipeUndoBuffer.insert(0, before)
                    if (kbWipeUndoBuffer.length > 200) kbWipeUndoBuffer.setLength(200)
                } else {
                    // 读不全（宿主限制）：仍执行删除，但撤销缓冲可能缺口，退回时以缓冲为准
                    kbWipeUndoBuffer.insert(0, before)
                    FileLogger.w(TAG, "wipe: before-text short ($before/${toDelete})")
                }
                deleteBeforeCursor(toDelete)
                kbWipeDeleted = want
                FileLogger.w(TAG, "wipe: step delete $toDelete (total $kbWipeDeleted)")
            } catch (ex: Exception) {
                FileLogger.w(TAG, "wipe delete failed: ${ex.message}")
            }
        }
    }

    /** 灵敏度 → 触发阈值（设备 Y 量程比例）。量程拿不到时退回屏幕高度 8%。 */
    private fun swipeThresholdFor(e: android.view.MotionEvent): Float {
        val yRange = e.device?.getMotionRange(android.view.MotionEvent.AXIS_Y)
        val span = yRange?.let { it.max - it.min } ?: 0f
        return if (span > 1f) span * (0.24f - 0.02f * hwSwipeSensitivity)
        else resources.displayMetrics.heightPixels * 0.08f
    }

    /**
     * 上滑上屏：按滑动位置选择对应区域的候选（对齐黑莓飘字——滑在左侧选第 1 个、
     * 中间选中部、右侧选最后一个）。N 个候选把触摸板 X 量程均分为 N 区。
     */
    private fun triggerSwipeCommit(e: android.view.MotionEvent): Boolean {
        val now = System.currentTimeMillis()
        if (now - kbLastSwipeAt < 400L) return false // 防抖
        kbLastSwipeAt = now
        val candidates = candidateState.value.candidates
        if (candidates.isEmpty()) {
            FileLogger.w(TAG, "swipe: no candidate")
            return false
        }
        val xRange = e.device?.getMotionRange(android.view.MotionEvent.AXIS_X)
        val xMin = xRange?.min ?: 0f
        val xSpan = xRange?.let { it.max - it.min }?.takeIf { it > 1f }
            ?: resources.displayMetrics.widthPixels.toFloat()
        val frac = ((e.x - xMin) / xSpan).coerceIn(0f, 0.9999f)
        val n = candidates.size
        // v9.47：上滑选字跟随候选栏方向（右起时最右=第 1 个候选，左起时最左=第 1 个）
        val candRtl = SettingsPreferences.isHwCandidateRtl(this)
        val index = ((if (candRtl) 1f - frac else frac) * n).toInt().coerceIn(0, n - 1)
        try {
            val picked = candidates[index]
            keyRouter.selectCandidate(index)
            // v9.31：原版确认感是“选中的字往上飞一下”，不再弹 Toast（Toast 会盖住输入框）
            if (SettingsPreferences.isHwGestureTrailEnabled(this)) {
                ensureGestureTrail()
                val labelPx = SettingsPreferences.getCandidateTextSize(this) *
                    resources.displayMetrics.scaledDensity
                gestureTrail?.showFlyUp(
                    text = picked,
                    xRatio = if (candRtl) 1f - (index + 0.5f) / n else (index + 0.5f) / n,
                    textSizePx = labelPx,
                    // 首选候选是绿色，飞出去的字跟它同色
                    color = if (index == 0) 0xFF7ED456.toInt() else 0xFFFFFFFF.toInt(),
                )
            }
            FileLogger.w(
                TAG,
                "swipe: x=${e.x} xMin=$xMin xSpan=$xSpan frac=$frac n=$n -> index=$index " +
                    "commit=$picked sens=$hwSwipeSensitivity"
            )
            return true
        } catch (ex: Exception) {
            FileLogger.w(TAG, "swipe commit failed: ${ex.message}")
            return false
        }
    }

    /**
     * v9.34：当前输入框能否“换行”。多行输入框或声明了 NO_ENTER_ACTION 的输入框才允许
     * 下滑换行；单行输入框（微信/短信聊天框）回车就是发送，不能拿来当换行用。
     */
    private fun supportsNewlineEditor(): Boolean {
        val info = currentInputEditorInfo ?: return false
        val inputType = info.inputType
        val multiline = (inputType and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        val noEnterAction = (info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        return multiline || noEnterAction
    }

    /** onUpdateSelection 重入闸门（见 SelectionUpdateGate）。 */
    private val selectionUpdateGate = SelectionUpdateGate()

    /**
     * v9.32：无候选时上滑 = 发送（仅微信）。
     *
     * v9.35 修“上滑也换行”：微信聊天输入框是多行输入框，回车在微信里等于**换行**而不是发送。
     * 原来 action 不是 SEND 时 fallback 发回车，多行框里就插了一个换行，看起来就是“上滑也换行”。
     * 现在一律走 performEditorAction(SEND)，永不发回车；微信不认就什么都不做，绝不误插换行。
     * 其他应用一律不动，避免误发短信/邮件。
     */
    private fun triggerSwipeSend(): Boolean {
        val ic = currentInputConnection ?: return false
        val action = currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: 0
        // v9.43：保持 v9.37 实测可用的写法——无条件 performEditorAction(SEND)。
        // 微信聊天框声明的 action 不是 SEND，但它响应 SEND 这个动作；
        // v9.38~v9.42 按“声明值分发”反而发不出（教训）。
        // 「模拟回车」开关留给个别不认 SEND 的应用。
        if (SettingsPreferences.isHwSwipeSendEnterEnabled(this)) {
            return try {
                sendDownUpKeyEvents(android.view.KeyEvent.KEYCODE_ENTER)
                FileLogger.w(TAG, "swipe send: pkg=$currentEditorPackage declared=$action via=enterKey(forced)")
                true
            } catch (ex: Exception) {
                FileLogger.w(TAG, "swipe send(enter) failed: ${ex.message}")
                false
            }
        }
        return try {
            ic.performEditorAction(EditorInfo.IME_ACTION_SEND)
            FileLogger.w(TAG, "swipe send: pkg=$currentEditorPackage declared=$action via=editorAction(SEND)")
            true
        } catch (ex: Exception) {
            FileLogger.w(TAG, "swipe send failed: ${ex.message}")
            false
        }
    }
    /** 自身写入引起的光标位移识别（见 [SelfWriteCaretGuard]）。 */
    private val selfWriteCaret = SelfWriteCaretGuard()

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        // 光标/选区变化（含上屏、点选候选）后强制宿主立刻上报最新锚点：
        // 修"上屏后竖线停在编码期旧位置"（宿主 MONITOR 模式上报不及时）。
        if (hasHardwareKeyboard) {
            try {
                currentInputConnection?.requestCursorUpdates(InputConnection.CURSOR_UPDATE_IMMEDIATE)
            } catch (_: Exception) {
            }
        }
        // 自身写入 InputConnection 会同步触发本回调，处理中直接忽略，避免递归
        if (!selectionUpdateGate.tryEnter()) return
        try {
            // 自身写入（上屏/删除）回传的光标变化：不是用户移动光标，不清组合态
            if (selfWriteCaret.consumedBySelfWrite(
                    oldSelStart, newSelStart, android.os.SystemClock.uptimeMillis()
                )
            ) {
                return
            }
            if (!shouldBreakCompositionOnSelectionChange(
                    oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd
                )
            ) {
                return
            }
            if (!hasPendingComposition()) return
            FileLogger.i(
                TAG,
                "onUpdateSelection: 丢弃待上屏组合态 ($oldSelStart,$oldSelEnd)->($newSelStart,$newSelEnd)"
            )
            breakPendingCompositionForCaretMove(newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        } finally {
            selectionUpdateGate.exit()
        }
    }

    /** 是否存在未上屏的组合态（输入框 composing / t9 半提交 / 引擎输入）。 */
    private fun hasPendingComposition(): Boolean {
        val state = candidateState.value
        return inputBoxComposingActive ||
            t9PartialSegments.isNotEmpty() ||
            state.isComposing ||
            state.preeditText.isNotEmpty() ||
            rimeEngine.getInput().isNotEmpty()
    }

    /**
     * 光标移动后丢弃未上屏组合态：引擎输入 / t9 半提交 / 输入框编码全部作废，
     * 下一键从新光标处重新开始，避免旧编码与新输入合并上屏到错误位置。
     */
    private fun breakPendingCompositionForCaretMove(
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        keyRouter.postRimeJob {
            rimeEngine.clearComposition()
            withContext(Dispatchers.Main) {
                mainHandler.post { updateUI() }
            }
        }
        t9PartialSegments.clear()
        val ic = currentInputConnection
        val wasInputBoxComposing = inputBoxComposingActive
        inputBoxComposingActive = false
        val restoreCaret = restoreCaretAfterInputBoxComposingRemoval(
            newSelStart, newSelEnd, candidatesStart, candidatesEnd
        )
        if (wasInputBoxComposing && ic != null && restoreCaret != null) {
            // 编码在输入框里以 composing 区域存在：setComposingText("") 原地删除（丢弃），
            // 随后把被带到编码起点的光标恢复到用户点击位置
            ic.beginBatchEdit()
            try {
                ic.setComposingText("", 0)
                ic.finishComposingText()
                ic.setSelection(restoreCaret, restoreCaret)
            } finally {
                ic.endBatchEdit()
            }
        } else {
            // 无组合区可删/拖动选区：只 finish 不定案清空（setComposingText("") 会误删光标处选区）
            ic?.finishComposingText()
        }
        uiState.value = uiState.value.copy(
            t9ResetSignal = uiState.value.t9ResetSignal + 1,
            t9RightCandidateSelectedCount = 0,
            t9SelectedCandidatePinyin = ""
        )
        candidateState.value = candidateState.value.copy(
            candidates = emptyList(),
            candidateComments = emptyList(),
            inputText = "",
            preeditText = "",
            isComposing = false,
            associationCandidates = emptyList(),
            hasNextPage = false,
            hasPrevPage = false,
            candidateActions = emptyList(),
            preeditCaretPos = -1
        )
    }

    /**
     * v9.30：按键任务卡死后的兜底复位。
     *
     * 只复位“看得见的输入态”（候选栏、组合标记、输入框 composing），**不碰 rime 锁**：
     * 主线程再去等可能被占住的 rimeLock 会变成二次死锁；引擎侧清理另派到按键线程。
     * 这样即使某个 job 真的卡在 native 调用上，至少不会让界面停在“有候选但打不进字”的状态。
     */
    private fun recoverFromStalledKeyJob() {
        stalledKeyJobRecoveries += 1
        FileLogger.w(TAG, "stalled key job recovery #$stalledKeyJobRecoveries")
        runCatching { currentInputConnection?.finishComposingText() }
        inputBoxComposingActive = false
        t9PartialSegments.clear()
        candidateState.value = candidateState.value.copy(
            candidates = emptyList(),
            candidateComments = emptyList(),
            inputText = "",
            preeditText = "",
            isComposing = false,
            associationCandidates = emptyList(),
            hasNextPage = false,
            hasPrevPage = false,
            candidateActions = emptyList(),
            preeditCaretPos = -1
        )
        uiState.value = uiState.value.copy(
            t9ResetSignal = uiState.value.t9ResetSignal + 1,
            t9RightCandidateSelectedCount = 0,
            t9SelectedCandidatePinyin = ""
        )
        keyRouter.postRimeJob { rimeEngine.clearComposition() }
    }

    override fun onEvaluateFullscreenMode(): Boolean {
        return false
    }

    override fun onEvaluateInputViewShown(): Boolean {
        return true
    }

    override fun onShowInputRequested(flags: Int, configChange: Boolean): Boolean {
        return true
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        // sysNight 来自系统新配置，resNight 是 service 实际读到的值；深浅色跟随失效时两者会不一致
        val sysNight = newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        val resNight =
            resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        FileLogger.i(TAG, "onConfigurationChanged: sysNight=$sysNight resNight=$resNight darkMode=${uiState.value.darkMode}")
        val localeChanged = newConfig.locales != lastLocales
        lastLocales = newConfig.locales
        hasHardwareKeyboard = SettingsPreferences.isHardwareKeyboardDetectionEnabled(this) &&
            newConfig.keyboard != android.content.res.Configuration.KEYBOARD_NOKEYS
        super.onConfigurationChanged(newConfig)
        if (newConfig.screenWidthDp > newConfig.screenHeightDp) {
            closeToolPanel()
        }
        applyCompactMode()
        loadDarkModePreference()
        applyWindowBackground()
        updateCursorUpdateMonitoring()
        if (localeChanged) {
            // 系统语言变化：刷新全局取词并重建键盘，Compose 才能取到新语言资源
            com.kingzcheung.xime.i18n.UiText.init(AppLocale.wrap(this))
            if (isInputViewShown) setInputView(onCreateInputView())
        }
    }

    internal fun applyWindowBackground() {
        val state = uiState.value
        val isDark = isDarkTheme()
        try {
            val theme = com.kingzcheung.xime.ui.theme.KeyboardThemes.getThemeById(state.themeId)
            // 图片背景无法映射到 window 层，用主题主色作为导航栏/窗口兜底色；
            // solid / gradient 用解析出的键盘背景兜底色。
            val bgColor = if (theme.keyboardBackground?.type == "image") {
                com.kingzcheung.xime.ui.theme.KeyboardThemes.getPrimaryColor(state.themeId, isDark)
            } else {
                com.kingzcheung.xime.ui.theme.KeyboardThemes.getKeyboardBackgroundColor(state.themeId, isDark)
            }
            val argb = (bgColor.alpha * 255).toInt() shl 24 or
                (bgColor.red * 255).toInt() shl 16 or
                (bgColor.green * 255).toInt() shl 8 or
                (bgColor.blue * 255).toInt()
            window.window?.let { win ->
                if (state.isCompact) {
                    // 硬件键盘候选栏模式：窗口透明
                    win.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                    win.setDimAmount(0f)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        win.setNavigationBarColor(android.graphics.Color.TRANSPARENT)
                    }
                } else if (state.isFloatingMode) {
                    win.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                    win.setDimAmount(0f)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        win.setNavigationBarColor(android.graphics.Color.TRANSPARENT)
                    }
                } else {
                    // 非浮动模式：参考成熟输入法 FULL 方案的背景/高度布局。
                    // 1) edge-to-edge：窗口绘制到系统导航栏后面，键盘背景（渐变/图片）可延伸到底部；
                    // 2) 窗口背景透明：键盘内容由 Compose 绘制，键盘上方露出应用内容而不是白色/主题色块；
                    // 3) 导航栏透明 + 关闭强制对比度：底部导航栏区域由键盘背景覆盖，不会露出系统白色。
                    androidx.core.view.WindowCompat.setDecorFitsSystemWindows(win, false)
                    win.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                    win.setDimAmount(0f)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        win.isNavigationBarContrastEnforced = false
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        win.setNavigationBarColor(android.graphics.Color.TRANSPARENT)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    win.decorView?.let { decor ->
                        val controller = androidx.core.view.WindowInsetsControllerCompat(win, decor)
                        controller.isAppearanceLightNavigationBars = !isDark
                    }
                }
                // setDecorFitsSystemWindows(false) 后必须重新分发 insets，
                // 否则 onApplyWindowInsets 不会触发、底部导航栏高度检测不到。
                win.decorView?.requestApplyInsets()
            }
        } catch (e: Exception) {
            FileLogger.e(TAG, "applyWindowBackground failed", e)
        }
    }

    /**
     * v9.20：候选在而候选栏不显示的防御性重估。applyCompactMode 只在
     * isCompact 变化时写 uiState，若首次评估时 configuration.keyboard 尚未就绪
     * （读成 NOKEYS），之后不会再有触发点。这里强制按当前状态重写。
     */
    internal fun reapplyCompactModeSafely(reason: String) {
        val detectionEnabled = SettingsPreferences.isHardwareKeyboardDetectionEnabled(this)
        hasHardwareKeyboard = detectionEnabled &&
            resources.configuration.keyboard != android.content.res.Configuration.KEYBOARD_NOKEYS
        val isCompact = detectionEnabled && hasHardwareKeyboard
        if (uiState.value.isCompact != isCompact) {
            uiState.value = uiState.value.copy(isCompact = isCompact)
            if (isCompact) {
                window.window?.setBackgroundDrawable(
                    android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
                )
            }
            FileLogger.w(TAG, "candidateBar: reapplyCompactMode($reason) $isCompact")
        }
    }

    private fun applyCompactMode() {
        val current = uiState.value
        val detectionEnabled = SettingsPreferences.isHardwareKeyboardDetectionEnabled(this)
        val isCompact = detectionEnabled && hasHardwareKeyboard
        FileLogger.i(
            TAG,
            "applyCompactMode: keyboardCfg=${keyboardConfigName(resources.configuration.keyboard)}, " +
                "hasHardwareKeyboard=$hasHardwareKeyboard, isCompact=$isCompact (was ${current.isCompact})"
        )
        if (current.isCompact != isCompact) {
            uiState.value = current.copy(isCompact = isCompact)
            if (isCompact) {
                window.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
            }
        }
    }

    private fun keyboardConfigName(value: Int): String = when (value) {
        android.content.res.Configuration.KEYBOARD_UNDEFINED -> "UNDEFINED"
        android.content.res.Configuration.KEYBOARD_NOKEYS -> "NOKEYS"
        android.content.res.Configuration.KEYBOARD_QWERTY -> "QWERTY"
        android.content.res.Configuration.KEYBOARD_12KEY -> "12KEY"
        else -> "UNKNOWN($value)"
    }

    private fun updateEnterKeyText(editorInfo: EditorInfo) {
        val imeOptions = editorInfo.imeOptions
        val action = imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
        val enterText = when {
            noEnterAction -> tr(R.string.s_huanxing)
            action == EditorInfo.IME_ACTION_GO -> tr(R.string.s_qianwang)
            action == EditorInfo.IME_ACTION_SEARCH -> tr(R.string.s_sousuo)
            action == EditorInfo.IME_ACTION_SEND -> tr(R.string.s_fasong)
            action == EditorInfo.IME_ACTION_NEXT -> tr(R.string.s_xiayixiang)
            action == EditorInfo.IME_ACTION_DONE -> tr(R.string.s_wancheng)
            else -> tr(R.string.s_huanxing)
        }
        uiState.value = uiState.value.copy(enterKeyText = enterText)
    }

    override fun onFinishInput() {
        super.onFinishInput()
        inlineSuggestionManager?.clear()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        // 会话结束：引擎 ascii 归位默认中文，英文态不跨会话残留
        asciiModeController.restoreDefaultChoice()
        clearInputState()
        recentClipboardItemsState.value = emptyList()
        // v9.51：输入会话结束（焦点离开/收起），键盘触摸板事件交回系统，手势状态一并清干净
        imeEditorActive = false
        kbSwipeMode = KB_SWIPE_NONE
        kbSwipeStartX = -1f
        kbSwipeStartY = -1f
        kbLastY = -1f
        kbWipeDeleted = 0
        kbUndoRestored = 0
        kbCursorMoved = 0
        FileLogger.w(TAG, "ime: input finished, gestures released")
    }
    
    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        // v9.22：收起键盘时清空手势光效残留
        gestureTrail?.resetNow()
        // v9.52：键盘收起时把残留编码清掉——否则焦点没释放的界面里，
        // 收起前打了一半的编码（如 wq）会留在引擎里，点开输入框立刻冒出来。
        if (candidateState.value.isComposing || candidateState.value.inputText.isNotEmpty()) {
            FileLogger.w(
                TAG,
                "ime: view hidden, clear stale composition '${candidateState.value.inputText}'",
            )
            clearInputState()
        }
        // 手写模型轻量，按"用键盘时加载、键盘收起即卸载"管理：输入会话结束
        // （收起键盘/焦点离开）即释放，:inference 侧同步卸载模型；未初始化时
        // release() 幂等空操作。下次落笔由 predict 自愈或布局重建重载。
        com.kingzcheung.xime.handwriting.HandwritingEngine.release()
    }

    /**
     * v9.22：确保手势光效层挂在 inputArea 顶层（底部对齐、MATCH_PARENT、不消费触摸）。
     * inputArea 已在 setInputView 中置 clipChildren=false，光效可越出候选栏顶边。
     */
    private fun ensureGestureTrail() {
        try {
            // v9.29：优先挂到当前键盘容器（它是输入视图本身，随输入视图一起进退），
            // 容器不可用时回退到 IME decor 根层。光效必须是容器最后一个子级。
            val decor = window.window?.decorView as? android.view.ViewGroup ?: return
            decor.clipChildren = false
            val root = if (::keyboardContainer.isInitialized &&
                keyboardContainer.isAttachedToWindow &&
                keyboardContainer.width > 0 && keyboardContainer.height > 0
            ) {
                keyboardContainer.clipChildren = false
                keyboardContainer
            } else {
                decor
            }
            val existing = gestureTrail
            // v9.28：parent 还是 root 不代表已重新挂到窗口上——键盘收起后 IME 窗口
            // 会 detach，再弹出时同一个 decor 被复用，View.parent 仍指向它但
            // isAttachedToWindow=false。此前这里只看 parent 就直接 return，导致
            // “第一次能用、第二次再用就再也不显示”。必须同时确认真正 attached。
            val alive = existing != null && existing.parent === root &&
                existing.isAttachedToWindow && existing.width > 0 && existing.height > 0 &&
                root.isAttachedToWindow && root.windowVisibility == android.view.View.VISIBLE &&
                root.windowToken === gestureTrailWindowToken
            if (alive) {
                // 框架/ROM 可能在收起键盘时把子 View 置为 GONE，父容器还在但不再绘制。
                existing.visibility = android.view.View.VISIBLE
                existing.alpha = 1f
                ensureGestureTrailOnTop()
                return
            }
            existing?.let {
                (it.parent as? android.view.ViewGroup)?.removeView(it)
                gestureTrailWindowToken = null
                FileLogger.w(TAG, "gestureTrail: re-attach (attached=${it.isAttachedToWindow})")
            }
            val trail = GestureTrailView(this)
            root.addView(
                trail,
                android.widget.FrameLayout.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
            // 部分 ROM 会按 Z/elevation 而不是 addView 顺序绘制，光效层必须显式抬高。
            trail.elevation = 1000f
            trail.translationZ = 1000f
            trail.visibility = android.view.View.VISIBLE
            trail.alpha = 1f
            trail.setBottomInset(navBarHeightPx())
            gestureTrail = trail
            gestureTrailWindowToken = root.windowToken
            root.post { ensureGestureTrailOnTop() }
            FileLogger.w(
                TAG,
                "gestureTrail: attached to decor (children=${root.childCount}, " +
                    "inset=${navBarHeightPx().toInt()})",
            )
        } catch (ex: Exception) {
            FileLogger.w(TAG, "gestureTrail: attach failed: ${ex.message}")
        }
    }

    /** 底部系统导航栏高度；光效不能画到导航栏底下。 */
    private fun navBarHeightPx(): Float {
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id).toFloat() else 0f
    }

    /**
     * v9.26：光效层必须是 inputArea 最后一个子级。
     * 根因：setInputView 里挂载光效时键盘容器还没进 inputArea，系统随后 addView
     * 键盘容器 → 容器在光效之上，底部候选栏/键盘背景把光效完全遮住（动画"没有"）。
     */
    private fun ensureGestureTrailOnTop() {
        val trail = gestureTrail ?: return
        val root = trail.parent as? android.view.ViewGroup ?: return
        if (root.indexOfChild(trail) != root.childCount - 1) {
            root.bringChildToFront(trail)
            FileLogger.w(TAG, "gestureTrail: bringChildToFront (children=${root.childCount})")
        }
        trail.elevation = 1000f
        trail.translationZ = 1000f
        trail.visibility = android.view.View.VISIBLE
        trail.setBottomInset(navBarHeightPx())
        gestureTrailWindowToken = root.windowToken
    }

    /** v9.22：触摸板 X 值归一化（0..1）。 */
    private fun kbXRatioOf(x: Float, e: android.view.MotionEvent): Float {
        val xRange = e.device?.getMotionRange(android.view.MotionEvent.AXIS_X)
        val xMin = xRange?.min ?: 0f
        val xSpan = xRange?.let { it.max - it.min }?.takeIf { it > 1f }
            ?: resources.displayMetrics.widthPixels.toFloat()
        return ((x - xMin) / xSpan).coerceIn(0f, 1f)
    }

    private fun kbXRatio(e: android.view.MotionEvent): Float = kbXRatioOf(e.x, e)

    /** v9.22：手势光效喂数据（打字态上滑光柱 / 拂除红带 / 撤销绿带 / 光标模式指示）。 */
    private fun feedGestureTrail(e: android.view.MotionEvent, mode: Int) {
        if (!hwGestureTrailEnabled) return
        // v9.25：光效层若因窗口重建脱离窗口树，自动重挂（此前会静默失效）
        if (gestureTrail?.isAttachedToWindow != true) ensureGestureTrail()
        ensureGestureTrailOnTop()
        val trail = gestureTrail ?: return
        when (mode) {
            KB_SWIPE_COMPOSING -> {
                if (!hwSwipeSelectEnabled) return
                val dy = kbSwipeStartY - e.y
                if (dy <= 0f) return
                val thr = swipeThresholdFor(e).coerceAtLeast(1f)
                // v9.27：光柱不要从 0 开始，否则起手一小段几乎看不见
                val p = (0.18f + 0.82f * (dy / thr)).coerceIn(0.18f, 1f)
                trail.showSelect(kbXRatio(e), p)
            }
            KB_SWIPE_WIPE -> trail.showWipe(kbXRatioOf(kbSwipeStartX, e), kbXRatio(e))
            KB_SWIPE_UNDO -> trail.showUndo(kbXRatioOf(kbSwipeStartX, e), kbXRatio(e))
            else -> Unit
        }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        clearInputState()
        recentClipboardItemsState.value = emptyList()
        // 键盘隐藏时重置快捷发送表单临时态：表单开启状态下直接隐藏键盘（未走 onClose）
        // 会把 showQuickSendForm 残留到下次弹窗，候选栏上方渲染出残留表单背景造成遮挡；
        // 回车键文案也需一并还原（打开表单时被改为"确定"）。
        if (uiState.value.showQuickSendForm || uiState.value.quickSendFormFocused) {
            uiState.value = uiState.value.copy(
                showQuickSendForm = false,
                quickSendFormFocused = false,
                quickSendCodeFocused = false,
                quickSendEditingItemId = null,
                quickSendEditingItemText = "",
                quickSendEditingItemCode = "",
                enterKeyText = tr(R.string.s_fasong),
            )
            QuickSendFormEditTextHolder.editText = null
            QuickSendFormCodeEditTextHolder.editText = null
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        // 键盘弹出时对比系统取色与缓存的动态主题色，壁纸取色变化则重建主题并热更新 UI。
        // 每次弹出只做两次资源读取对比，取色未变时零成本。
        KeyboardThemes.refreshDynamicSchemes(this)
        clipboardSyncBridge?.pullOnce()
        // v9.28：窗口每次显示都把光效层重建一次。键盘收起后 IME 可能复用旧 decor，
        // 旧 View 仍 attached 在已隐藏的窗口上，只做“检查”会误判为正常；重建最稳。
        gestureTrail?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        gestureTrail = null
        ensureGestureTrail()
    }
    
    private fun clearInputState() {
        closeToolPanel()
        // 输入会话结束：关闭残留的面板页面（表情/符号等 overlay），
        // 避免下次键盘弹出时在候选栏上方渲染上次的面板背景
        var page = keyboardViewModel.page.value
        while (page is com.kingzcheung.xime.keyboard.KeyboardPage.Overlay) {
            keyboardViewModel.closeOverlay()
            page = keyboardViewModel.page.value
        }
        calculatorEngine.clear()
        rimeEngine.clearComposition()
        t9PartialSegments.clear()
        // 输入法隐藏/结束输入：静默停止语音会话，丢弃未识别文本，避免迟到结果写入新输入框
        if (uiState.value.isVoiceMode || voiceRecordingStarted) {
            voiceRecognitionHandler.abandonSession()
            voiceRecognitionHandler.stopRecognition()
            voiceRecognitionHandler.cancelPreStart()
            isTrackingVoiceButtons = false
            voiceRecordingStarted = false
            voiceAmplitudeState.floatValue = 0f
            uiState.value = uiState.value.copy(
                isVoiceMode = false,
                voiceSticky = false,
                voiceButtonState = VoiceButtonState(),
                voiceRecognitionState = RecognitionState.IDLE,
                voiceRecognizedText = "",
                voiceAmplitude = 0f
            )
            keyboardViewModel.exitVoice()
        }
        uiState.value = uiState.value.copy(
            t9ResetSignal = uiState.value.t9ResetSignal + 1,
            t9RightCandidateSelectedCount = 0,
            t9SelectedCandidatePinyin = ""
        )
        candidateState.value = candidateState.value.copy(
            candidates = emptyList(),
            candidateComments = emptyList(),
            inputText = "",
            isComposing = false,
            isShowingRecentClipboard = false,
            associationCandidates = emptyList(),
            pendingEnglishText = "",
            hasNextPage = false,
            hasPrevPage = false,
            englishReplaceSupported = true,
            candidateActions = emptyList()
        )
        endComposingInputBox()
    }

    /**
     * 输入框是否存在 IME 写入的 composing 区域（拼音编码回显 / 语音识别临时文本）。
     * Android 无法查询宿主编辑器的 composing 状态，由写入点主动标记。
     */
    private var inputBoxComposingActive = false

    /** 标记刚向输入框写入了 composing 文本（showInputBoxComposition / 语音 partial）。 */
    internal fun markInputBoxComposing() {
        inputBoxComposingActive = true
    }

    /**
     * 清理输入框中的 composing 区域（未上屏的拼音编码 / 语音临时文本）。
     *
     * 无论输入位置设置（输入框/候选栏）都执行。
     * 注意：composing 区域不存在时 [InputConnection.setComposingText] 并非空操作——
     * 它会在光标处"插入"空串，光标处有选中文字时等于删除整个选区
     * （收起键盘/焦点切换误删选中文字的根因）。因此仅在标记过 composing 时才清空，
     * 否则只调用 finishComposingText（无 composing 时是无害空操作，仅兜底清理残留 span）。
     */
    internal fun endComposingInputBox() {
        currentInputConnection?.let {
            if (inputBoxComposingActive) {
                it.setComposingText("", 0)
                it.finishComposingText()
            } else {
                it.finishComposingText()
            }
        }
        inputBoxComposingActive = false
    }

    internal fun isSecretEditor(): Boolean = editorSecret

    /**
     * 当前宿主是否支持英文候选的"回删替换"机制。
     *
     * 英文直接上屏模式下，选中候选词需要 deleteSurroundingText 回删已上屏编码再提交候选词；
     * 终端等受限宿主对该能力（含文本探测接口）通常不支持，探针返回 null。
     * 此类宿主直接不提供英文联想候选。
     */
    internal fun supportsEnglishCandidateReplace(): Boolean {
        val ic = currentInputConnection ?: return false
        return runCatching { ic.getTextBeforeCursor(1, 0) != null }.getOrDefault(false)
    }

    override fun onDestroy() {
        super.onDestroy()
        hwAltLockOn = false
        hwAltArmOnce = false
        hwAltComboConsumed = false
        hwCandidateCardBounds = null
        sharedPrefsListener?.let {
            SettingsPreferences.getPrefsPublic(this).unregisterOnSharedPreferenceChangeListener(it)
        }
        RimeEngine.setDeploymentCallback { _, _ -> }
        stopClipboardSync()
        if (::clipboardManager.isInitialized) {
            clipboardManager.release()
        }
        _viewModelStore.clear()
        feedbackManager.release()
        rimeEngine.destroy()
        AssociationManager.release()
        voiceRecognitionHandler.release()
        com.kingzcheung.xime.handwriting.HandwritingEngine.release()
        ExtensionManager.release()
        com.kingzcheung.xime.association.NativeOnnxEngine.releaseSharedEnv()
        serviceScope.cancel()
        keyProcessingDispatcher.close()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
    
    internal fun hideKeyboard() {
        clearInputState()
        requestHideSelf(0)
    }
    
    internal fun updateUI() {
        val composition = rimeEngine.getComposition()
        // 候选词变换（hotPath 插件能力）：仅 key-processing 线程同步等插件（至多 15ms），
        // 主线程调用点（联想上屏/光标移动/剪贴板点选后的刷新）一律跳过——主线程永不等待插件；
        // 这些调用点组合态已清空（input 为空），正常不触发，Looper 判定仅为防御
        val transformed = if (composition.input.isNotEmpty() &&
            android.os.Looper.myLooper() != android.os.Looper.getMainLooper()
        ) {
            candidateTransform.transform(
                inputText = composition.input,
                preedit = composition.preedit,
                engineCandidates = composition.candidates.toList(),
                asciiMode = composition.isAsciiMode,
            )
        } else {
            null
        }
        if (transformed != null) {
            sessionController.applyComposition(
                composition.copy(candidates = transformed.candidates.toTypedArray()),
                transformed.actions
            )
        } else {
            sessionController.applyComposition(composition)
        }
    }

    /**
     * 用户开始输入时清除候选栏中的 inline suggestions，让位于正常输入候选。
     */
    internal fun dismissInlineSuggestions() {
        inlineSuggestionManager?.clear()
    }


    

    override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): InlineSuggestionsRequest? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        if (inlineSuggestionManager == null) return null
        updateInlineSuggestionTheme()
        val result = inlineSuggestionManager.onCreateInlineSuggestionsRequest(uiExtras)
        return result
    }

    override fun onInlineSuggestionsResponse(response: InlineSuggestionsResponse): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return inlineSuggestionManager?.onInlineSuggestionsResponse(response) ?: false
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun updateInlineSuggestionTheme() {
        val state = uiState.value
        val isDark = when (state.darkMode) {
            1 -> true
            2 -> (resources.configuration.uiMode.and(
                android.content.res.Configuration.UI_MODE_NIGHT_MASK
            )) == android.content.res.Configuration.UI_MODE_NIGHT_YES
            else -> false
        }
        val t = com.kingzcheung.xime.ui.theme.KeyboardThemes
        inlineSuggestionManager?.apply {
            val c = t.getCandidateTextColor(state.themeId, isDark)
            candidateTextColorArgb = (c.alpha * 255).toInt() shl 24 or
                (c.red * 255).toInt() shl 16 or
                (c.green * 255).toInt() shl 8 or
                (c.blue * 255).toInt()
            val label = c.copy(alpha = 0.6f)
            labelTextColorArgb = (label.alpha * 255).toInt() shl 24 or
                (label.red * 255).toInt() shl 16 or
                (label.green * 255).toInt() shl 8 or
                (label.blue * 255).toInt()
            isDarkTheme = isDark
        }
    }

    override fun onComputeInsets(outInsets: Insets) {
        val state = uiState.value
        if (state.isCompact && !state.hwSymbolPanel) {
            try {
                val decor = window.window?.decorView
                if (decor != null) {
                    val navBarBg = decor.findViewById<View>(android.R.id.navigationBarBackground)
                    val navBarH = navBarBg?.height ?: 0
                    val h = (decor.height - navBarH).coerceAtLeast(0)
                    outInsets.contentTopInsets = h
                    outInsets.visibleTopInsets = h
                    // 触摸区：候选卡片实测矩形（可触屏点选）；卡片隐藏时保持原全透传行为
                    // （VISIBLE + 顶部 contentTopInsets 全屏 → 等效无触摸区，事件穿透到应用）。
                    val card = hwCandidateCardBounds
                    if (card != null && card.width() > 0 && card.height() > 0) {
                        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
                        outInsets.touchableRegion.set(card.left, card.top, card.right, card.bottom)
                    } else {
                        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
                    }
                    return
                }
            } catch (_: Exception) { }
            super.onComputeInsets(outInsets)
        } else if (state.isFloatingMode) {
            outInsets.apply {
                contentTopInsets = resources.displayMetrics.heightPixels
                visibleTopInsets = resources.displayMetrics.heightPixels
                touchableInsets = Insets.TOUCHABLE_INSETS_REGION
                // 卡片矩形以 onCardPositioned 实测（窗口坐标）为唯一真源；
                // 首帧实测前用 FloatingCardGeometry 兜底推算。此前在这里按
                // "0.85×窗口宽 + 公式卡高"重推，横屏下宽度直接错（0.85×长边
                // ≠ 实际 0.85×短边）、高度随公式值漂移，触摸区与卡片错位。
                val bounds = floatingCardBounds?.takeIf { it.heightPx > 0 } ?: run {
                    val density = resources.displayMetrics.density
                    val decor = window.window?.decorView
                    val windowWidthPx = decor?.width?.takeIf { it > 0 }
                        ?: resources.displayMetrics.widthPixels
                    val statusBarHeightDp = tryGetStatusBarHeightDp(this@XimeInputMethodService, window.window)
                    val windowHeightPx = (resources.displayMetrics.heightPixels -
                        (statusBarHeightDp * density).toInt()).coerceAtLeast(1)
                    val config = resources.configuration
                    val portraitWidthDp = minOf(config.screenWidthDp, config.screenHeightDp)
                    FloatingCardGeometry.fallbackBounds(
                        windowWidthPx = windowWidthPx,
                        windowHeightPx = windowHeightPx,
                        offsetXdp = state.floatingOffsetX,
                        offsetYdp = state.floatingOffsetY,
                        cardWidthDp = FloatingCardGeometry.cardWidthDp(portraitWidthDp),
                        cardHeightDp = FloatingCardGeometry.fallbackCardHeightDp(
                            SettingsPreferences.getKeyboardHeightDp(this@XimeInputMethodService, false)
                                .coerceAtMost((config.screenHeightDp * 8) / 10),
                            state.keyboardBottomPaddingDp,
                        ),
                        density = density,
                    )
                }
                touchableRegion.set(bounds.left, bounds.top, bounds.right, bounds.bottom)
            }
        } else {
            // 非浮动模式：窗口全屏，容器物理高度 = Compose 内容总高（含底部留白），
            // 容器在窗口内底部对齐（gravity BOTTOM）。
            // contentTopInsets 直接用容器顶部在窗口中的 y 同步计算：
            // 容器高度变化（面板撑高/收起）→ View relayout → traversal → 本方法
            // 自动以新几何重算并上报，无需 hack；窗口全屏时 super 会误判键盘占满
            // 全屏导致布局下沉，故必须显式报告容器顶部。
            if (::keyboardContainer.isInitialized && keyboardContainer.height > 0) {
                val loc = IntArray(2)
                keyboardContainer.getLocationInWindow(loc)
                val topPx = loc[1].coerceAtLeast(0)
                outInsets.contentTopInsets = topPx
                outInsets.visibleTopInsets = topPx
                outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_VISIBLE
            } else {
                super.onComputeInsets(outInsets)
            }
        }
    }

    /** 插件下行事件投递器（input_changed / text_committed，敏感输入豁免）。 */
    internal val pluginEvents = PluginEventDispatcher(this)

    /** 候选词变换协调器（插件 candidate_transform 能力，hotPath：key-processing 线程同步调用）。 */
    internal val candidateTransform = CandidateTransformCoordinator(this)

    override fun commitText(text: String) {
        commitTextAndPredict(text, isPaste = false)
    }

    /**
     * 粘贴性质上屏（键盘剪贴板点选/编辑面板提交）：与 [commitText] 相同的上屏与
     * 联想行为，但 text_committed 事件带 is_paste 标记——事件语义是"文本上屏"
     * （照常投递给所有订阅插件），是否把粘贴计入打字量由插件自行决定
     * （typing-stats 过滤，用户反馈"一天一万多字"的主要来源即长文本粘贴）。
     */
    internal fun commitPastedText(text: String) {
        commitTextAndPredict(text, isPaste = true)
    }

    private fun commitTextAndPredict(text: String, isPaste: Boolean) {
        commitTextSilently(text, isPaste)
        // 空串上屏不改变上下文，跳过本轮推理。空格/标点仍要进入：预测入口会判定
        // 上下文无效并清空候选栏（见 PredictionManager.isValidPredictionContext）。
        if (isChineseMode && text.isNotEmpty()) {
            mainHandler.post {
                if (!uiState.value.isAsciiMode) {
                    getPredictionFromPlugin(predictionManager.lastCommittedText)
                }
            }
        }
    }

    /**
     * 快捷发送表单内退格：按焦点路由到文本框/触发编码框，删除光标前字符或选区。
     * 与原行为对齐：表单显示即处理（未聚焦时删文本框），焦点在编码框时删编码框。
     * 需在主线程调用；返回 false 表示表单未显示（调用方继续常规退格流程）。
     */
    internal fun deleteInQuickSendForm(): Boolean {
        if (!uiState.value.showQuickSendForm) return false
        val et = if (uiState.value.quickSendFormFocused && uiState.value.quickSendCodeFocused)
            QuickSendFormCodeEditTextHolder.editText
        else QuickSendFormEditTextHolder.editText
        et?.let { box ->
            val start = box.selectionStart.coerceAtLeast(0)
            val end = box.selectionEnd.coerceAtLeast(start)
            if (end > start) {
                box.text?.delete(start, end)
                try { box.setSelection(start) } catch (_: Exception) {}
            } else if (start > 0) {
                box.text?.delete(start - 1, start)
                try { box.setSelection(start - 1) } catch (_: Exception) {}
            }
        }
        return true
    }

    /**
     * 静默上屏：与 [commitText] 相同的落盘路径（内部编辑器重定向、InputConnection、
     * text_committed 事件、联想上下文/输入统计），但不触发联想推理。
     * 手写叠写自动上屏/替换使用——笔画替换频率高，逐次推理既浪费又会闪烁候选栏。
     * [isPaste] 标记粘贴性质上屏，透传到 text_committed payload（见 commitPastedText）。
     * 需在主线程调用。
     */
    internal fun commitTextSilently(text: String, isPaste: Boolean = false) {
        // v9.33：上屏计数——双击判定用“两次点击之间有没有上过字”代替时间冷却
        if (text.isNotEmpty()) commitSeq++
        // 会话日志：上屏文本（用于把按键序列与其最终结果对齐）
        KeyTapLogger.recordCommit(text, isPaste)
        if (uiState.value.quickSendFormFocused) {
            // 焦点在触发编码输入框时路由到编码框，否则路由到快捷发送文本框
            val codeFocused = uiState.value.quickSendCodeFocused
            mainHandler.post {
                val et = if (codeFocused) QuickSendFormCodeEditTextHolder.editText
                else QuickSendFormEditTextHolder.editText
                et?.let { box ->
                    val start = box.selectionStart.coerceAtLeast(0)
                    val textLen = text.length
                    box.text?.replace(start, box.selectionEnd.coerceAtLeast(start), text)
                    try { box.setSelection(start + textLen) } catch (_: Exception) {}
                }
            }
            return
        }
        if (uiState.value.toolPanelInputFocused) {
            mainHandler.post {
                ToolPanelEditTextHolder.editText?.let { et ->
                    val start = et.selectionStart.coerceAtLeast(0)
                    val textLen = text.length
                    et.text?.replace(start, et.selectionEnd.coerceAtLeast(start), text)
                    try { et.setSelection(start + textLen) } catch (_: Exception) {}
                }
            }
            return
        }
        // 上屏会让光标前进 text.length，属自身写入
        selfWriteCaret.noteWrite(text.length, android.os.SystemClock.uptimeMillis())
        currentInputConnection?.commitText(text, 1)

        // text_committed 事件：真实上屏才累计/投递（内部编辑器分支已在上方 return；
        // 敏感输入框（密码）不计不投；粘贴性质上屏带 is_paste 标记，见 commitPastedText；
        // 详见 PluginEventDispatcher）
        pluginEvents.onTextCommitted(text, isPaste)

        if (isChineseMode) {
            predictionManager.appendCommittedText(text)
            predictionManager.recordInput(text)
        }
    }

    /**
     * 手写活动区固化后触发一轮联想推理（基于已上屏文本）。
     * 空格/标点上屏走全量 commitText 自带推理，无需调用此方法。
     */
    internal fun finalizeHandwritingPrediction() {
        if (!isChineseMode) return
        mainHandler.post {
            if (!uiState.value.isAsciiMode) {
                getPredictionFromPlugin(predictionManager.lastCommittedText)
            }
        }
    }

    // ── 删除会话撤回（下滑撤回删除，2026-10-02）────────────────────────
    // 设计见 [deleteSessionActive] 字段注释：删除是 30ms 级热路径，只在会话首尾
    // 各读一次输入框，靠两次快照之差还原"这次删掉了什么"，写入 lastClearedText，
    // 由既有 undo_clear 分支回插，不改动撤回通道本身。

    /** 编码串是否显示在输入框内（候选栏模式需单独记编码，输入框模式已含在文本差里）。 */
    private fun isInputTextInInputBox(): Boolean =
        SettingsPreferences.getInputTextLocation(this) == SettingsPreferences.INPUT_TEXT_INPUT_BOX

    /** 读取光标前文本（受限窗口，见 [UNDO_TEXT_WINDOW]）。需主线程；读不到返回 null。 */
    private fun readTextBeforeCursorWindowed(): String? = runCatching {
        currentInputConnection?.getTextBeforeCursor(UNDO_TEXT_WINDOW, 0)?.toString()
    }.getOrNull()

    /**
     * 删除会话开始：快照光标前文本与（候选栏模式下的）编码串。
     * 会话进行中重复调用为空操作——长按连删只在按下时快照一次。
     */
    internal fun beginDeleteSession() {
        // 会话快照读写 InputConnection 与 Compose 状态，必须在主线程（dispatchKey
        // 等入口可能来自后台线程，这里兜底切主线程）。
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { beginDeleteSession() }
            return
        }
        if (deleteSessionActive) return
        val before = readTextBeforeCursorWindowed() ?: return
        deleteSessionActive = true
        deleteSessionBeforeText = before
        deleteSessionBeforeCode = if (isInputTextInInputBox()) "" else candidateState.value.inputText
    }

    /**
     * 删除会话结算：把本次删掉的内容登记为可撤回（写入 [lastClearedText]）。
     *
     * 被删内容 = 输入框前缀差 +（候选栏模式下）编码串前缀差：默认候选栏模式编码不在
     * 输入框里，长按先吃编码再吃已上屏文本，两段都要记；INPUT_TEXT_INPUT_BOX 模式编码
     * 就在输入框内，已包含在前缀差里，再拼会重复插入。
     */
    internal fun finishDeleteSession() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { finishDeleteSession() }
            return
        }
        if (!deleteSessionActive) return
        deleteSessionActive = false
        val after = readTextBeforeCursorWindowed() ?: return
        val afterCode = if (isInputTextInInputBox()) "" else candidateState.value.inputText
        val removed = DeleteUndo.removedPrefix(deleteSessionBeforeText, after) +
            DeleteUndo.removedPrefix(deleteSessionBeforeCode, afterCode)
        if (removed.isEmpty()) return
        lastClearedText = removed
        lastUndoAnchorText = after
    }

    /**
     * 撤回落点校验：光标前文本与入账时一致才允许回插（详见 [DeleteUndo.anchorMatches]）。
     * 无锚（null）时放行。需主线程。
     */
    internal fun isUndoAnchorValid(): Boolean =
        DeleteUndo.anchorMatches(lastUndoAnchorText, readTextBeforeCursorWindowed())

    /**
     * 删除光标前 count 个字符。
     * 焦点在输入法内部编辑器（快捷发送/工具面板）时作用于对应 EditText，
     * 否则作用于宿主 InputConnection。需在主线程调用。
     */
    internal fun deleteBeforeCursor(count: Int) {
        val quickSendFocused = uiState.value.quickSendFormFocused
        if (quickSendFocused || uiState.value.toolPanelInputFocused) {
            val et = when {
                quickSendFocused && uiState.value.quickSendCodeFocused ->
                    QuickSendFormCodeEditTextHolder.editText
                quickSendFocused -> QuickSendFormEditTextHolder.editText
                else -> ToolPanelEditTextHolder.editText
            }
            et?.let { box ->
                val end = box.selectionStart.coerceAtLeast(0)
                val start = (end - count).coerceAtLeast(0)
                box.text?.replace(start, end, "")
            }
            return
        }
        // 删除会让光标后退 count，属自身写入
        selfWriteCaret.noteWrite(-count, android.os.SystemClock.uptimeMillis())
        currentInputConnection?.deleteSurroundingText(count, 0)
    }

    /**
     * 光标前文本与 expected 相同时替换为 replacement，返回是否替换成功。
     * 焦点在输入法内部编辑器时作用于对应 EditText，否则宿主 InputConnection。
     * 不匹配时不做任何操作（调用方决定降级策略）。需在主线程调用。
     */
    internal fun replaceBeforeCursor(expected: String, replacement: String): Boolean {
        val quickSendFocused = uiState.value.quickSendFormFocused
        if (quickSendFocused || uiState.value.toolPanelInputFocused) {
            val et = when {
                quickSendFocused && uiState.value.quickSendCodeFocused ->
                    QuickSendFormCodeEditTextHolder.editText
                quickSendFocused -> QuickSendFormEditTextHolder.editText
                else -> ToolPanelEditTextHolder.editText
            } ?: return false
            val selStart = et.selectionStart.coerceAtLeast(0)
            val start = (selStart - expected.length).coerceAtLeast(0)
            val before = et.text?.substring(start, selStart)
            if (before != expected) return false
            et.text?.replace(start, selStart, replacement)
            try { et.setSelection(start + replacement.length) } catch (_: Exception) {}
            return true
        }
        val ic = currentInputConnection ?: return false
        val before = runCatching {
            ic.getTextBeforeCursor(expected.length, 0)?.toString()
        }.getOrNull()
        if (before != expected) return false
        var replaced = false
        // 批量替换的净光标位移 = 新长度 - 旧长度
        selfWriteCaret.noteWrite(
            replacement.length - expected.length, android.os.SystemClock.uptimeMillis()
        )
        ic.beginBatchEdit()
        try {
            replaced = ic.deleteSurroundingText(expected.length, 0)
            ic.commitText(replacement, 1)
        } finally {
            ic.endBatchEdit()
        }
        return replaced
    }

    /** 登记一次自身写入后的预期光标位移（见 [SelfWriteCaretGuard]），供直写 InputConnection 的路径调用。 */
    internal fun noteSelfWriteCaretDelta(delta: Int) {
        selfWriteCaret.noteWrite(delta, android.os.SystemClock.uptimeMillis())
    }

    /** DEL 键回退一个字符，同属自身写入。 */
    override fun sendDownUpKeyEvents(keyEventCode: Int) {
        if (keyEventCode == KeyEvent.KEYCODE_DEL) {
            selfWriteCaret.noteWrite(-1, android.os.SystemClock.uptimeMillis())
        }
        super.sendDownUpKeyEvents(keyEventCode)
    }

    
    
}

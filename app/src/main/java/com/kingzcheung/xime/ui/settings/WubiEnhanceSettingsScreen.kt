package com.kingzcheung.xime.ui.settings

import com.kingzcheung.xime.R
import com.kingzcheung.xime.i18n.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.scheme.SchemeDeployer
import com.kingzcheung.xime.settings.SchemaManager
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.settings.WubiEnhanceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 五笔增强设置页（四码直接上屏 / Z键拼音反查 / 长句连打）。
 *
 * 开关只是草稿：点右上角「应用」才落 prefs，并对账各五笔方案 custom.yaml、
 * 部署使其生效（同模糊拼音页交互模式）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WubiEnhanceSettingsContent(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(SettingsPreferences.getWubiInputMode(context)) }
    var zReverse by remember { mutableStateOf(SettingsPreferences.isWubiZReverse(context)) }
    var savedMode by remember { mutableStateOf(mode) }
    var savedZReverse by remember { mutableStateOf(zReverse) }
    var dirty by remember { mutableStateOf(false) }
    var applying by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var applicable by remember { mutableStateOf<List<String>>(emptyList()) }

    fun markDirty() {
        dirty = mode != savedMode || zReverse != savedZReverse
    }

    suspend fun applyAll() {
        applying = true
        SettingsPreferences.setWubiInputMode(context, mode)
        SettingsPreferences.setWubiZReverse(context, zReverse)
        val (result, deployOk) = withContext(Dispatchers.IO) {
            val reconciled = WubiEnhanceManager.reconcile(context)
            val ok = if (reconciled.changedSchemas.isNotEmpty()) {
                SchemeDeployer.deploy(context).ok
            } else {
                true
            }
            reconciled to ok
        }
        applicable = withContext(Dispatchers.IO) {
            WubiEnhanceManager.applicableSchemas(context)
        }
        applying = false
        savedMode = mode
        savedZReverse = zReverse
        dirty = false
        status = buildStatus(result, deployOk, applicable)
    }

    LaunchedEffect(Unit) {
        applicable = withContext(Dispatchers.IO) {
            WubiEnhanceManager.applicableSchemas(context)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(tr(R.string.s_wubizengqiang)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = tr(R.string.s_fanhui),
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { scope.launch { applyAll() } },
                            enabled = dirty && !applying,
                        ) {
                            Text(tr(R.string.s_fuzzy_apply))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
                if (applying) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            item {
                Text(
                    text = when {
                        applying -> tr(R.string.s_fuzzy_applying)
                        dirty -> tr(R.string.s_fuzzy_pending_apply)
                        else -> status ?: tr(R.string.s_wubi_scope_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                // 三种输入模式互斥，改三选一单选：此前两个开关可同时打开，
                // 但 librime 里四码截断与长句组句冲突，同时开实际只有长句生效，易误导。
                SettingsSection(title = tr(R.string.s_wubi_mode_title)) {
                    WubiModeRow(
                        title = tr(R.string.s_wubi_mode_hybrid),
                        subtitle = tr(R.string.s_wubi_mode_hybrid_desc),
                        selected = mode == SettingsPreferences.WubiInputMode.HYBRID,
                        enabled = !applying,
                        onClick = {
                            mode = SettingsPreferences.WubiInputMode.HYBRID
                            markDirty()
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                    WubiModeRow(
                        title = tr(R.string.s_wubi_mode_four),
                        subtitle = tr(R.string.s_wubi_mode_four_desc),
                        selected = mode == SettingsPreferences.WubiInputMode.FOUR_CODE,
                        enabled = !applying,
                        onClick = {
                            mode = SettingsPreferences.WubiInputMode.FOUR_CODE
                            markDirty()
                        },
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 16.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                    WubiModeRow(
                        title = tr(R.string.s_wubi_mode_long),
                        subtitle = tr(R.string.s_wubi_mode_long_desc),
                        selected = mode == SettingsPreferences.WubiInputMode.LONG_SENTENCE,
                        enabled = !applying,
                        onClick = {
                            mode = SettingsPreferences.WubiInputMode.LONG_SENTENCE
                            markDirty()
                        },
                    )
                    Text(
                        text = tr(R.string.s_wubi_mode_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    )
                }
            }

            item {
                SettingsSection(title = tr(R.string.s_shuruzengqiang)) {
                    WubiToggleRow(
                        title = tr(R.string.s_zjian_pinyin_fancha),
                        subtitle = tr(R.string.s_zjian_fancha_shuoming),
                        checked = zReverse,
                        enabled = !applying,
                        onCheckedChange = { zReverse = it; markDirty() },
                    )
                }
            }

            item(key = "supported") {
                SettingsSection(title = tr(R.string.s_fuzzy_shiyongfangan)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val names = applicable.map { schemaId ->
                            SchemaManager.getSchemaDisplayName(context, schemaId) ?: schemaId
                        }
                        Text(
                            text = if (names.isEmpty()) {
                                tr(R.string.s_wubi_none)
                            } else {
                                names.joinToString("、")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = tr(R.string.s_wubi_scope_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "hint") {
                SettingsSection(title = tr(R.string.s_shuoming)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = tr(R.string.s_wubi_changju_shuoming),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = tr(R.string.s_wubi_zreverse_jiaochangju_shuoming),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = tr(R.string.s_wubi_changju_maodun),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WubiModeRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
        )
    }
}

@Composable
private fun WubiToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.primary,
                checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
            ),
        )
    }
}

private fun buildStatus(
    result: WubiEnhanceManager.ReconcileResult,
    deployOk: Boolean,
    applicable: List<String>,
): String? {
    if (!deployOk) return tr(R.string.s_fuzzy_apply_failed)
    val parts = mutableListOf<String>()
    if (result.changedSchemas.isNotEmpty()) {
        parts += tr(R.string.s_fuzzy_applied_to, result.changedSchemas.joinToString("、"))
    }
    if (result.skippedSchemas.isNotEmpty()) {
        parts += tr(R.string.s_wubi_user_patch_conflict, result.skippedSchemas.joinToString("、"))
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString("\n")
}

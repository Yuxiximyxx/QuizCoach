package io.github.yuxiximyxx.quizcoach.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuxiximyxx.quizcoach.BuildConfig
import io.github.yuxiximyxx.quizcoach.data.ai.GeminiModelOption
import io.github.yuxiximyxx.quizcoach.data.prefs.AppSettingsState
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassDialog
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToast
import io.github.yuxiximyxx.quizcoach.ui.glass.HelpRow
import io.github.yuxiximyxx.quizcoach.ui.glass.HelpSwitchRow
import io.github.yuxiximyxx.quizcoach.ui.glass.QuizDangerColor
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SectionTitle
import io.github.yuxiximyxx.quizcoach.ui.glass.TopBarBlurHost
import io.github.yuxiximyxx.quizcoach.ui.glass.statusBarTopInset
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 设置页（严格按《软件标准布局规范》4.1 组序骨架）：
 * 界面（全局玻璃质感）→ 底栏（悬浮底栏）→ AI 服务 → 练习默认 → 关于（单行进二级页）。
 * 外观深浅色与语言一律跟随系统，不做应用内主题/配色/语言设置。
 */
@Composable
fun SettingsScreen(
    settings: AppSettingsState,
    hasApiKey: Boolean,
    maskedApiKey: String,
    fetchedModels: List<GeminiModelOption>,
    fetchingModels: Boolean,
    bottomInset: Dp,
    onGlassBarChange: (Boolean) -> Unit,
    onFloatingBarChange: (Boolean) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearApiKey: () -> Unit,
    onSaveBaseUrl: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onFetchModels: () -> Unit,
    onSavePoints: (Double) -> Unit,
    onSaveTimerMinutes: (Int) -> Unit,
    onOpenAbout: () -> Unit,
) {
    var showKeyDialog by remember { mutableStateOf(false) }
    var keyDraft by remember { mutableStateOf("") }

    var showBaseUrlDialog by remember { mutableStateOf(false) }
    var baseUrlDraft by remember { mutableStateOf("") }

    var showModelDialog by remember { mutableStateOf(false) }
    var manualModelDraft by remember { mutableStateOf("") }

    var showPointsDialog by remember { mutableStateOf(false) }
    var pointsDraft by remember { mutableStateOf("") }

    var showTimerDialog by remember { mutableStateOf(false) }
    var timerDraft by remember { mutableStateOf("") }

    Scaffold(
        containerColor = MiuixTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0.dp),
    ) { _ ->
        TopBarBlurHost(
            backgroundColor = MiuixTheme.colorScheme.surface,
            initialTopBarHeight = statusBarTopInset() + 68.dp,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 8.dp, start = 16.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "设置",
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
            },
        ) { topPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = topPadding + 4.dp, bottom = bottomInset),
            ) {
                ResponsiveContentContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        // ── 1. 界面组（全局开关）──
                        SectionTitle(
                            text = "界面",
                            insideMargin = PaddingValues(start = 4.dp, top = 8.dp, bottom = 8.dp),
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            HelpSwitchRow(
                                title = "玻璃质感",
                                help = "开启后悬浮底栏、首页状态大卡、弹窗、提示胶囊与顶栏圆钮启用 Kyant 实时液态玻璃采样与折射；关闭后立即回退为高对比实色面（系统开启减弱透明度时也会自动降级）。",
                                summary = if (settings.glassBar) "已开启" else "已关闭（实色面）",
                                checked = settings.glassBar,
                                onCheckedChange = onGlassBarChange,
                            )
                        }

                        // ── 2. 底栏组 ──
                        SectionTitle(
                            text = "底栏",
                            insideMargin = PaddingValues(start = 4.dp, top = 16.dp, bottom = 8.dp),
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            HelpSwitchRow(
                                title = "悬浮底栏",
                                help = "开启使用悬浮液态玻璃四栏底栏（带深色药丸拖拽形变）；关闭切换为标准 MIUIX 通栏底栏，页面底部留白随之自适应。",
                                summary = if (settings.floatingBar) "悬浮玻璃底栏" else "标准 MIUIX 底栏",
                                checked = settings.floatingBar,
                                onCheckedChange = onFloatingBarChange,
                            )
                        }

                        // ── 3. AI 服务组 ──
                        SectionTitle(
                            text = "AI 服务",
                            insideMargin = PaddingValues(start = 4.dp, top = 16.dp, bottom = 8.dp),
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                HelpRow(
                                    title = "Gemini API Key",
                                    help = "通过 Android Keystore + EncryptedSharedPreferences 加密落盘，绝不明文保存或写入日志。仅在请求 Gemini 时通过请求头发送。未配置时本地导入、练习与批改仍可正常使用。",
                                    summary = maskedApiKey,
                                    onClick = {
                                        keyDraft = ""
                                        showKeyDialog = true
                                    },
                                    endContent = { NavChevron() },
                                )
                                SettingsDivider()
                                HelpRow(
                                    title = "接口地址（可选）",
                                    help = "留空默认直连官方 https://generativelanguage.googleapis.com。如使用自建反代或网关，可在此填写以 https:// 开头的 Base URL。",
                                    summary = settings.geminiBaseUrl.ifEmpty { "官方默认" },
                                    onClick = {
                                        baseUrlDraft = settings.geminiBaseUrl
                                        showBaseUrlDialog = true
                                    },
                                    endContent = { NavChevron() },
                                )
                                SettingsDivider()
                                HelpRow(
                                    title = "模型选择",
                                    help = "支持从 Gemini /v1beta/models 接口实时拉取可用模型列表点选，也支持手动输入任意模型 ID 作为兜底。",
                                    summary = settings.geminiModel,
                                    onClick = {
                                        manualModelDraft = settings.geminiModel
                                        showModelDialog = true
                                        if (hasApiKey && fetchedModels.isEmpty()) {
                                            onFetchModels()
                                        }
                                    },
                                    endContent = { NavChevron() },
                                )
                            }
                        }

                        // ── 4. 练习默认组 ──
                        SectionTitle(
                            text = "练习默认",
                            insideMargin = PaddingValues(start = 4.dp, top = 16.dp, bottom = 8.dp),
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                HelpRow(
                                    title = "每题分值",
                                    help = "每次开考的默认单题分值（例如 40 题 × 2.5 分 = 100 分）。开考弹窗里也可按单次练习临时微调。",
                                    summary = "${formatScore(settings.pointsPerQuestion)} 分",
                                    onClick = {
                                        pointsDraft = formatScore(settings.pointsPerQuestion)
                                        showPointsDialog = true
                                    },
                                    endContent = { NavChevron() },
                                )
                                SettingsDivider()
                                HelpRow(
                                    title = "默认计时",
                                    help = "模拟考试的默认倒计时长（分钟）。设为 0 表示不限时仅正向计时。倒计时结束时弹窗提醒，不会强行丢弃未交答案。",
                                    summary = if (settings.defaultTimerMinutes == 0) "不限时" else "${settings.defaultTimerMinutes} 分钟",
                                    onClick = {
                                        timerDraft = settings.defaultTimerMinutes.toString()
                                        showTimerDialog = true
                                    },
                                    endContent = { NavChevron() },
                                )
                            }
                        }

                        // ── 5. 关于组（永远最后一组、单行导航）──
                        SectionTitle(
                            text = "关于",
                            insideMargin = PaddingValues(start = 4.dp, top = 16.dp, bottom = 8.dp),
                        )
                        Card(modifier = Modifier.fillMaxWidth()) {
                            HelpRow(
                                title = "关于",
                                summary = "版本 ${BuildConfig.VERSION_NAME} · 刷题教练",
                                onClick = onOpenAbout,
                                endContent = { NavChevron() },
                            )
                        }
                    }
                }
            }
        }
    }

    // API Key 输入玻璃弹窗
    GlassDialog(
        show = showKeyDialog,
        title = "配置 Gemini API Key",
        onDismiss = { showKeyDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (hasApiKey) {
                    "当前已加密保存（$maskedApiKey）。输入新 Key 可覆盖，或点下方清除。"
                } else {
                    "输入你的 Google AI Studio Gemini API Key，应用将使用 EncryptedSharedPreferences 加密存储。"
                },
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            TextField(
                value = keyDraft,
                onValueChange = { keyDraft = it },
                label = "粘贴 Gemini API Key",
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = "取消",
                    onClick = { showKeyDialog = false },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = "加密保存",
                    onClick = {
                        if (keyDraft.isBlank()) {
                            GlassToast.show("请输入有效的 API Key")
                            return@TextButton
                        }
                        onSaveApiKey(keyDraft)
                        keyDraft = ""
                        showKeyDialog = false
                        GlassToast.show("API Key 已加密保存")
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
            }
            if (hasApiKey) {
                TextButton(
                    text = "清除已保存的 Key",
                    onClick = {
                        onClearApiKey()
                        showKeyDialog = false
                        GlassToast.show("已清除 API Key")
                    },
                    colors = ButtonDefaults.textButtonColors(
                        color = QuizDangerColor.copy(alpha = 0.12f),
                        textColor = QuizDangerColor,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    minHeight = 44.dp,
                )
            }
        }
    }

    // 自定义 Base URL 弹窗
    GlassDialog(
        show = showBaseUrlDialog,
        title = "自定义接口地址",
        onDismiss = { showBaseUrlDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "留空将自动使用官方地址 ${AppSettingsState.OFFICIAL_BASE_URL}。",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            TextField(
                value = baseUrlDraft,
                onValueChange = { baseUrlDraft = it },
                label = "https://your-proxy.example.com",
                singleLine = true,
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                TextButton(
                    text = "恢复官方",
                    onClick = {
                        onSaveBaseUrl("")
                        showBaseUrlDialog = false
                        GlassToast.show("已恢复官方接口地址")
                    },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                TextButton(
                    text = "保存",
                    onClick = {
                        val v = baseUrlDraft.trim()
                        if (v.isNotEmpty() && !v.startsWith("http://") && !v.startsWith("https://")) {
                            GlassToast.show("地址需以 http:// 或 https:// 开头")
                            return@TextButton
                        }
                        onSaveBaseUrl(v)
                        showBaseUrlDialog = false
                        GlassToast.show("已更新接口地址")
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    modifier = Modifier.weight(1f),
                    cornerRadius = 24.dp,
                    minHeight = 48.dp,
                )
            }
        }
    }

    // 模型选择弹窗（拉 /models 列表点选 + 手填兜底）
    GlassDialog(
        show = showModelDialog,
        title = "选择 Gemini 模型",
        onDismiss = { showModelDialog = false },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(
                text = if (fetchingModels) "正在拉取 /models 列表…" else "刷新可用模型列表",
                enabled = !fetchingModels,
                onClick = {
                    if (!hasApiKey) {
                        GlassToast.show("请先填写 API Key 再拉取列表，或在下方手填模型名")
                    } else {
                        onFetchModels()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 44.dp,
            )

            if (fetchedModels.isNotEmpty()) {
                Column {
                    fetchedModels.take(25).forEach { m ->
                        val selected = m.id == settings.geminiModel
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    onSelectModel(m.id)
                                    showModelDialog = false
                                    GlassToast.show("已切换模型：${m.id}")
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = m.id,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                                if (m.displayName.isNotBlank() && m.displayName != m.id) {
                                    Text(
                                        text = m.displayName,
                                        fontSize = 12.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                            if (selected) {
                                Text(
                                    text = "✓",
                                    fontSize = 16.sp,
                                    color = MiuixTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            } else if (!fetchingModels) {
                Text(
                    text = "常用兜底模型：gemini-2.5-flash、gemini-2.5-pro、gemini-2.0-flash",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            SettingsDivider()
            Text(
                text = "手动填写模型 ID（兜底）",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            TextField(
                value = manualModelDraft,
                onValueChange = { manualModelDraft = it },
                label = "例如 gemini-2.5-flash",
                singleLine = true,
            )
            TextButton(
                text = "使用手填模型",
                onClick = {
                    if (manualModelDraft.isBlank()) {
                        GlassToast.show("请输入模型名称")
                        return@TextButton
                    }
                    onSelectModel(manualModelDraft)
                    showModelDialog = false
                    GlassToast.show("已保存模型：${manualModelDraft.trim()}")
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
        }
    }

    // 每题分值弹窗
    GlassDialog(
        show = showPointsDialog,
        title = "设置默认每题分值",
        onDismiss = { showPointsDialog = false },
    ) {
        val presets = listOf(1.0, 2.0, 2.5, 4.0, 5.0)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            presets.forEach { preset ->
                val selected = settings.pointsPerQuestion == preset
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            onSavePoints(preset)
                            showPointsDialog = false
                            GlassToast.show("默认每题分值已设为 ${formatScore(preset)} 分")
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${formatScore(preset)} 分",
                        fontSize = 16.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Text("✓", fontSize = 16.sp, color = MiuixTheme.colorScheme.primary)
                    }
                }
            }
            TextField(
                value = pointsDraft,
                onValueChange = { pointsDraft = it },
                label = "自定义分值（0.5 - 100）",
                singleLine = true,
            )
            TextButton(
                text = "保存自定义分值",
                onClick = {
                    val v = pointsDraft.toDoubleOrNull()
                    if (v == null || v < 0.5 || v > 100.0) {
                        GlassToast.show("请输入 0.5 到 100 之间的数字")
                        return@TextButton
                    }
                    onSavePoints(v)
                    showPointsDialog = false
                    GlassToast.show("默认每题分值已设为 ${formatScore(v)} 分")
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
        }
    }

    // 默认计时弹窗
    GlassDialog(
        show = showTimerDialog,
        title = "设置默认计时时长",
        onDismiss = { showTimerDialog = false },
    ) {
        val presets = listOf(0 to "不限时", 30 to "30 分钟", 45 to "45 分钟", 60 to "60 分钟", 90 to "90 分钟", 120 to "120 分钟")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            presets.forEach { (mins, label) ->
                val selected = settings.defaultTimerMinutes == mins
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            onSaveTimerMinutes(mins)
                            showTimerDialog = false
                            GlassToast.show("默认计时已设为 $label")
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        fontSize = 16.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Text("✓", fontSize = 16.sp, color = MiuixTheme.colorScheme.primary)
                    }
                }
            }
            TextField(
                value = timerDraft,
                onValueChange = { timerDraft = it.filter { ch -> ch.isDigit() } },
                label = "自定义分钟数（0 - 300）",
                singleLine = true,
            )
            TextButton(
                text = "保存自定义时长",
                onClick = {
                    val v = timerDraft.toIntOrNull()
                    if (v == null || v !in 0..300) {
                        GlassToast.show("请输入 0 到 300 之间的整数")
                        return@TextButton
                    }
                    onSaveTimerMinutes(v)
                    showTimerDialog = false
                    GlassToast.show(if (v == 0) "默认计时已设为不限时" else "默认计时已设为 $v 分钟")
                },
                colors = ButtonDefaults.textButtonColorsPrimary(),
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
        }
    }
}

@Composable
private fun NavChevron() {
    Text(
        text = "›",
        fontSize = 18.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(0.5.dp)
            .background(MiuixTheme.colorScheme.dividerLine),
    )
}

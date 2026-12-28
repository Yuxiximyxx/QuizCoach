package io.github.yuxiximyxx.quizcoach

import android.app.Activity
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.yuxiximyxx.quizcoach.data.db.QuizSetSummaryRow
import io.github.yuxiximyxx.quizcoach.ui.glass.DOCK_BOTTOM_GAP
import io.github.yuxiximyxx.quizcoach.ui.glass.DOCK_CONTENT_BOTTOM_CLEARANCE
import io.github.yuxiximyxx.quizcoach.ui.glass.DOCK_HEIGHT
import io.github.yuxiximyxx.quizcoach.ui.glass.DockTabSpec
import io.github.yuxiximyxx.quizcoach.ui.glass.FloatingGlassDock
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassConfirmDialog
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassDegrade
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassDialogHost
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassDialogRegistry
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassHelp
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassHelpHost
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToast
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToastHost
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalPageBackdrop
import io.github.yuxiximyxx.quizcoach.ui.navigation.AppScreen
import io.github.yuxiximyxx.quizcoach.ui.navigation.RootTab
import io.github.yuxiximyxx.quizcoach.ui.screens.AboutScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.BankScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.HomeScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.ImportPasteScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.ImportPreviewScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.PracticeScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.QuizSetDetailScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.ResultReviewScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.SettingsScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.StartPracticeConfigDialog
import io.github.yuxiximyxx.quizcoach.ui.screens.TutorChatScreen
import io.github.yuxiximyxx.quizcoach.ui.screens.WrongBookScreen
import io.github.yuxiximyxx.quizcoach.ui.state.QuizCoachViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarDisplayMode
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = 0x00000000
            window.navigationBarColor = 0x00000000
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            @Suppress("DEPRECATION")
            window.isStatusBarContrastEnforced = false
        }
        GlassDegrade.refresh(this)

        setContent {
            val dark = isSystemInDarkTheme()
            val view = LocalView.current
            SideEffect {
                runCatching {
                    val act = view.context as? Activity
                    val w = act?.window ?: return@runCatching
                    val ctl = WindowCompat.getInsetsController(w, view)
                    ctl.isAppearanceLightStatusBars = !dark
                    ctl.isAppearanceLightNavigationBars = !dark
                    val surfaceArgb = (if (dark) Color.Black else Color(0xFFF7F7F7)).toArgb()
                    w.setBackgroundDrawable(ColorDrawable(surfaceArgb))
                }
            }
            val controller = remember(dark) {
                ThemeController(if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light)
            }
            MiuixTheme(controller = controller) {
                CompositionLocalProvider(
                    LocalNavigationEventDispatcherOwner provides this@MainActivity,
                ) {
                    QuizCoachRootHost()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        GlassDegrade.refresh(this)
    }
}

private data class PendingStartQuiz(
    val id: Long,
    val title: String,
    val pointsPerQuestion: Double,
    val timerLimitMinutes: Int,
)

@Composable
private fun QuizCoachRootHost(
    vm: QuizCoachViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsState()
    val hasApiKey by vm.hasApiKey.collectAsState()
    val maskedApiKey by vm.maskedApiKey.collectAsState()
    val quizSets by vm.quizSets.collectAsState()
    val totalQuestions by vm.totalQuestionCount.collectAsState()
    val pendingWrongCount by vm.pendingWrongCount.collectAsState()
    val latestInProgress by vm.latestInProgress.collectAsState()
    val completedHistory by vm.completedHistory.collectAsState()
    val wrongQuestions by vm.wrongQuestions.collectAsState()
    val importDrafts by vm.importDrafts.collectAsState()
    val fetchedModels by vm.fetchedModels.collectAsState()
    val fetchingModels by vm.fetchingModels.collectAsState()

    var currentTab by remember { mutableStateOf(RootTab.Home) }
    val backStack = remember { mutableStateListOf<AppScreen>(AppScreen.RootTabs) }
    val currentScreen = backStack.last()

    var pendingStartSet by remember { mutableStateOf<PendingStartQuiz?>(null) }
    var pendingDeleteSet by remember { mutableStateOf<QuizSetSummaryRow?>(null) }

    fun pushScreen(screen: AppScreen) {
        backStack.add(screen)
    }

    fun popScreen() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    fun replaceTop(screen: AppScreen) {
        if (backStack.size > 1) {
            backStack[backStack.lastIndex] = screen
        } else {
            backStack.add(screen)
        }
    }

    BackHandler(enabled = backStack.size > 1) {
        popScreen()
    }

    // SAF 文件导入选择器（仅支持 .md / .txt / .json，零额外存储权限）
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val readResult = withContext(Dispatchers.IO) { readUriTextWithName(context, uri) }
            readResult.onSuccess { (name, text) ->
                if (text.isBlank()) {
                    GlassToast.show("所选文件内容为空")
                } else {
                    if (currentScreen is AppScreen.ImportPaste) {
                        replaceTop(AppScreen.ImportPaste(initialText = text, fileName = name))
                    } else {
                        pushScreen(AppScreen.ImportPaste(initialText = text, fileName = name))
                    }
                }
            }.onFailure { err ->
                GlassToast.show("读取文件失败：${err.message ?: "无法访问"}", long = true)
            }
        }
    }

    fun launchFilePicker() {
        filePicker.launch(
            arrayOf(
                "text/markdown",
                "text/plain",
                "application/json",
                "text/*",
                "application/octet-stream",
            ),
        )
    }

    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val anyHostOverlayOpen = pendingDeleteSet != null ||
        GlassHelp.current != null ||
        GlassDialogRegistry.current != null

    val effectiveGlass = settings.glassBar && !GlassDegrade.reduceTransparency
    val showDock = currentScreen is AppScreen.RootTabs &&
        !imeVisible &&
        !anyHostOverlayOpen &&
        screenHeightDp >= 480

    val rootBottomInset = when {
        settings.floatingBar -> navBottomPadding + DOCK_CONTENT_BOTTOM_CLEARANCE
        else -> navBottomPadding + 76.dp
    }

    // 采样分工（严格遵守规范 6.2 红线）：
    // contentBackdrop 录页面实色内容，供悬浮底栏 / 弹窗 / Toast 同级平级共享采样
    // pageBackdrop 仅录不透明页面底色，供内容子树内的首页玻璃卡 / 筛选胶囊采样，永不自引用
    val contentBackdrop = rememberLayerBackdrop()
    val pageBackdrop = rememberLayerBackdrop()

    val dockTabs = remember {
        listOf(
            DockTabSpec(RootTab.Home, Icons.Rounded.Home, "首页"),
            DockTabSpec(RootTab.Bank, Icons.AutoMirrored.Rounded.LibraryBooks, "题库"),
            DockTabSpec(RootTab.WrongBook, Icons.Rounded.BookmarkBorder, "错题本"),
            DockTabSpec(RootTab.Settings, Icons.Rounded.Settings, "设置"),
        )
    }

    @Composable
    fun ScreenRouter() {
        when (val screen = currentScreen) {
            AppScreen.RootTabs -> when (currentTab) {
                RootTab.Home -> HomeScreen(
                    quizSets = quizSets,
                    totalQuestions = totalQuestions,
                    pendingWrongCount = pendingWrongCount,
                    latestInProgress = latestInProgress,
                    completedHistory = completedHistory,
                    hasApiKey = hasApiKey,
                    geminiModel = settings.geminiModel,
                    bottomInset = rootBottomInset,
                    glassSuppressed = anyHostOverlayOpen,
                    onQuickImportClick = { pushScreen(AppScreen.ImportPaste()) },
                    onResumeSession = { sid -> pushScreen(AppScreen.Practice(sid)) },
                    onOpenBankTab = { currentTab = RootTab.Bank },
                    onOpenWrongBookTab = { currentTab = RootTab.WrongBook },
                    onOpenSettingsTab = { currentTab = RootTab.Settings },
                    onOpenResultReview = { sid -> pushScreen(AppScreen.ResultReview(sid)) },
                    onQuickStartQuizSet = { set ->
                        pendingStartSet = PendingStartQuiz(
                            id = set.id,
                            title = set.title,
                            pointsPerQuestion = set.pointsPerQuestion,
                            timerLimitMinutes = set.timerLimitMinutes,
                        )
                    },
                )

                RootTab.Bank -> BankScreen(
                    quizSets = quizSets,
                    bottomInset = rootBottomInset,
                    glassSuppressed = anyHostOverlayOpen,
                    onImportFile = ::launchFilePicker,
                    onImportPaste = { pushScreen(AppScreen.ImportPaste()) },
                    onManualCreate = {
                        vm.setImportDrafts(emptyList())
                        pushScreen(
                            AppScreen.ImportPreview(
                                suggestedTitle = "自定义试卷",
                                sourceType = "MANUAL",
                                notice = "点右上角「+」逐题录入，完成后确认入库",
                            ),
                        )
                    },
                    onStartPractice = { set ->
                        pendingStartSet = PendingStartQuiz(
                            id = set.id,
                            title = set.title,
                            pointsPerQuestion = set.pointsPerQuestion,
                            timerLimitMinutes = set.timerLimitMinutes,
                        )
                    },
                    onOpenDetail = { set -> pushScreen(AppScreen.QuizSetDetail(set.id)) },
                    onRenameSet = { set, newName ->
                        scope.launch {
                            vm.repository.renameQuizSet(set.id, newName)
                            GlassToast.show("已重命名为 $newName")
                        }
                    },
                    onRequestDeleteSet = { set -> pendingDeleteSet = set },
                )

                RootTab.WrongBook -> WrongBookScreen(
                    wrongItems = wrongQuestions,
                    hasApiKey = hasApiKey,
                    bottomInset = rootBottomInset,
                    glassSuppressed = anyHostOverlayOpen,
                    repository = vm.repository,
                    onPracticeWrongItems = { items, title, mode, points, timerMinutes ->
                        vm.startWrongPractice(
                            items = items,
                            title = title,
                            mode = mode,
                            pointsPerQuestion = points,
                            timerLimitMinutes = timerMinutes,
                            onStarted = { sid -> pushScreen(AppScreen.Practice(sid)) },
                            onError = { msg -> GlassToast.show(msg) },
                        )
                    },
                    onOpenTutorChat = { qid ->
                        pushScreen(AppScreen.TutorChat(questionId = qid))
                    },
                    onStartSimilarSession = { sid -> pushScreen(AppScreen.Practice(sid)) },
                    onOpenSettings = { currentTab = RootTab.Settings },
                )

                RootTab.Settings -> SettingsScreen(
                    settings = settings,
                    hasApiKey = hasApiKey,
                    maskedApiKey = maskedApiKey,
                    fetchedModels = fetchedModels,
                    fetchingModels = fetchingModels,
                    bottomInset = rootBottomInset,
                    onGlassBarChange = { vm.settingsStore.setGlassBar(it) },
                    onFloatingBarChange = { vm.settingsStore.setFloatingBar(it) },
                    onSaveApiKey = { vm.saveApiKey(it) },
                    onClearApiKey = { vm.clearApiKey() },
                    onSaveBaseUrl = { vm.settingsStore.setGeminiBaseUrl(it) },
                    onSelectModel = { vm.settingsStore.setGeminiModel(it) },
                    onFetchModels = {
                        vm.fetchModels { res ->
                            res.onSuccess { list ->
                                GlassToast.show("已拉取 ${list.size} 个可用模型")
                            }.onFailure { err ->
                                GlassToast.show(err.message ?: "拉取模型失败", long = true)
                            }
                        }
                    },
                    onOpenAbout = { pushScreen(AppScreen.About) },
                )
            }

            is AppScreen.ImportPaste -> ImportPasteScreen(
                initialText = screen.initialText,
                initialFileName = screen.fileName,
                hasApiKey = hasApiKey,
                onBack = ::popScreen,
                onPickFile = ::launchFilePicker,
                onOpenSettings = {
                    backStack.clear()
                    backStack.add(AppScreen.RootTabs)
                    currentTab = RootTab.Settings
                },
                onParse = { raw, fileName, preferAi, onProgress ->
                    vm.repository.parseImportText(raw, fileName, preferAi, onProgress)
                },
                onParsedReady = { outcome, sourceType ->
                    vm.setImportDrafts(outcome.drafts)
                    replaceTop(
                        AppScreen.ImportPreview(
                            suggestedTitle = outcome.suggestedTitle,
                            sourceType = sourceType,
                            notice = outcome.notice,
                        ),
                    )
                },
            )

            is AppScreen.ImportPreview -> ImportPreviewScreen(
                suggestedTitle = screen.suggestedTitle,
                sourceType = screen.sourceType,
                notice = screen.notice,
                drafts = importDrafts,
                onUpdateDraft = { vm.updateImportDraft(it) },
                onAddDraft = { vm.addImportDraft(it) },
                onRemoveDraft = { vm.removeImportDraft(it) },
                onBack = ::popScreen,
                onConfirmSave = { title, points, timerMinutes, valid ->
                    scope.launch {
                        vm.repository.saveImportedQuizSet(
                            title = title,
                            description = "",
                            sourceType = screen.sourceType,
                            drafts = valid,
                            pointsPerQuestion = points,
                            timerLimitMinutes = timerMinutes,
                        )
                        vm.setImportDrafts(emptyList())
                        backStack.clear()
                        backStack.add(AppScreen.RootTabs)
                        currentTab = RootTab.Bank
                        GlassToast.show("已入库「$title」（${valid.size} 题）")
                    }
                },
            )

            is AppScreen.QuizSetDetail -> QuizSetDetailScreen(
                quizSetId = screen.quizSetId,
                repository = vm.repository,
                onBack = ::popScreen,
                onStartPractice = { id, title, points, timerMinutes ->
                    pendingStartSet = PendingStartQuiz(id, title, points, timerMinutes)
                },
            )

            is AppScreen.Practice -> PracticeScreen(
                sessionId = screen.sessionId,
                repository = vm.repository,
                onExitSaved = ::popScreen,
                onSubmitted = { sid -> replaceTop(AppScreen.ResultReview(sid)) },
            )

            is AppScreen.ResultReview -> ResultReviewScreen(
                sessionId = screen.sessionId,
                hasApiKey = hasApiKey,
                repository = vm.repository,
                onBack = ::popScreen,
                onOpenSettings = {
                    backStack.clear()
                    backStack.add(AppScreen.RootTabs)
                    currentTab = RootTab.Settings
                },
                onOpenTutorChat = { qid, sid, sel, reason, concept ->
                    pushScreen(
                        AppScreen.TutorChat(
                            questionId = qid,
                            sessionId = sid,
                            userSelected = sel,
                            priorWrongReason = reason,
                            priorCorrectConcept = concept,
                        ),
                    )
                },
                onStartSimilarSession = { newSid -> pushScreen(AppScreen.Practice(newSid)) },
            )

            is AppScreen.TutorChat -> TutorChatScreen(
                questionId = screen.questionId,
                sessionId = screen.sessionId,
                userSelected = screen.userSelected,
                priorWrongReason = screen.priorWrongReason,
                priorCorrectConcept = screen.priorCorrectConcept,
                hasApiKey = hasApiKey,
                repository = vm.repository,
                onBack = ::popScreen,
                onOpenSettings = {
                    backStack.clear()
                    backStack.add(AppScreen.RootTabs)
                    currentTab = RootTab.Settings
                },
            )

            AppScreen.About -> AboutScreen(onBack = ::popScreen)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        // 页面底色采样层（只录不透明页面底色）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (effectiveGlass) Modifier.layerBackdrop(pageBackdrop) else Modifier)
                .background(MiuixTheme.colorScheme.surface),
        )

        if (settings.floatingBar || currentScreen !is AppScreen.RootTabs) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (effectiveGlass) Modifier.layerBackdrop(contentBackdrop) else Modifier)
                        .background(MiuixTheme.colorScheme.surface),
                ) {
                    CompositionLocalProvider(
                        LocalPageBackdrop provides if (effectiveGlass) pageBackdrop else null,
                    ) {
                        ScreenRouter()
                    }
                }
                if (showDock) {
                    FloatingGlassDock(
                        backdrop = contentBackdrop,
                        glass = settings.glassBar,
                        tabs = dockTabs,
                        currentTab = currentTab,
                        onSelect = { currentTab = it },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        } else {
            // 关闭「悬浮底栏」时切标准 MIUIX 通栏底栏（规范第 3 节底栏双态）
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (effectiveGlass) Modifier.layerBackdrop(contentBackdrop) else Modifier)
                        .background(MiuixTheme.colorScheme.surface),
                ) {
                    CompositionLocalProvider(
                        LocalPageBackdrop provides if (effectiveGlass) pageBackdrop else null,
                    ) {
                        ScreenRouter()
                    }
                }
                if (showDock) {
                    NavigationBar(mode = NavigationBarDisplayMode.IconAndText) {
                        dockTabs.forEach { spec ->
                            NavigationBarItem(
                                selected = currentTab == spec.id,
                                onClick = { currentTab = spec.id },
                                icon = spec.icon,
                                label = spec.label,
                            )
                        }
                    }
                }
            }
        }

        // 宿主层浮层（同级共享 contentBackdrop，不采样底栏）
        val hostBackdrop = if (effectiveGlass) contentBackdrop else null

        GlassConfirmDialog(
            show = pendingDeleteSet != null,
            backdrop = hostBackdrop,
            title = "删除试卷？",
            summary = "确定要删除「${pendingDeleteSet?.title.orEmpty()}」及其全部题目吗？该操作不可撤销。",
            cancelText = "取消",
            confirmText = "确认删除",
            isDanger = true,
            onDismiss = { pendingDeleteSet = null },
            onConfirm = {
                val target = pendingDeleteSet ?: return@GlassConfirmDialog
                pendingDeleteSet = null
                scope.launch {
                    vm.repository.deleteQuizSet(target.id)
                    GlassToast.show("已删除「${target.title}」")
                }
            },
        )

        GlassHelpHost(backdrop = hostBackdrop)
        GlassDialogHost(backdrop = hostBackdrop)

        // 开考配置弹窗（托管在 GlassDialogRegistry 渲染为宿主层真液态玻璃，带出该套试卷独立分值与计时）
        StartPracticeConfigDialog(
            show = pendingStartSet != null,
            quizTitle = pendingStartSet?.title.orEmpty(),
            defaultPoints = pendingStartSet?.pointsPerQuestion ?: 2.5,
            defaultTimerMinutes = pendingStartSet?.timerLimitMinutes ?: 60,
            onDismiss = { pendingStartSet = null },
            onStart = { mode, points, timerMinutes ->
                val target = pendingStartSet ?: return@StartPracticeConfigDialog
                pendingStartSet = null
                vm.startQuizSet(
                    quizSetId = target.id,
                    mode = mode,
                    pointsPerQuestion = points,
                    timerLimitMinutes = timerMinutes,
                    onStarted = { sid -> pushScreen(AppScreen.Practice(sid)) },
                    onError = { msg -> GlassToast.show(msg) },
                )
            },
        )

        val toastBottom = when {
            showDock && settings.floatingBar -> navBottomPadding + DOCK_BOTTOM_GAP + DOCK_HEIGHT + 12.dp
            showDock && !settings.floatingBar -> navBottomPadding + 64.dp + 12.dp
            else -> navBottomPadding + 20.dp
        }
        GlassToastHost(
            backdrop = hostBackdrop,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = toastBottom),
        )
    }
}

private fun readUriTextWithName(context: Context, uri: Uri): Result<Pair<String, String>> = runCatching {
    var name = "imported_quiz.md"
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
                val queried = c.getString(idx)
                if (!queried.isNullOrBlank()) name = queried
            }
        }
    }
    val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        ?: error("无法打开文件流")
    name to text
}

package io.github.yuxiximyxx.quizcoach.ui.glass

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.fastFirstOrNull
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/** 仅录页面底色的采样层（首页玻璃卡 / 子页胶囊行用，不含任何玻璃层）。 */
val LocalPageBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** 顶栏渐进模糊带输出采样层（顶栏玻璃钮优先采样，不含顶栏本体）。 */
val LocalTopBarBackdrop = compositionLocalOf<LayerBackdrop?> { null }

/** 危险色令牌（删除按钮 / 错题标红用）。 */
val QuizDangerColor = Color(0xFFE53935)
val QuizSuccessColor = Color(0xFF2E9E5B)
val QuizWarningColor = Color(0xFFE58E26)

/** 全局自动降级开关（规范 6.9：省电模式、减弱动态、减弱透明度）。 */
object GlassDegrade {
    var powerSave by mutableStateOf(false)
        private set
    var reduceMotion by mutableStateOf(false)
        private set
    var reduceTransparency by mutableStateOf(false)
        private set

    fun refresh(context: Context) {
        powerSave = runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isPowerSaveMode == true
        }.getOrDefault(false)
        reduceMotion = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
        reduceTransparency = runCatching {
            // Android 12+ 减弱透明/高对比无障碍检查
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Settings.Global.getInt(
                    context.contentResolver,
                    "disable_window_blurs",
                    0,
                ) == 1
            } else {
                false
            }
        }.getOrDefault(false)
    }
}

@Composable
fun topBarGlassBackdrop(): LayerBackdrop? {
    val pageBackdrop = LocalPageBackdrop.current ?: return null
    return LocalTopBarBackdrop.current ?: pageBackdrop
}

@Composable
fun GlassBackdropHost(
    backdrop: LayerBackdrop?,
    background: Color,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .background(background),
        )
        CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
            content()
        }
    }
}

@Composable
fun liquidGlassTint(): Color {
    val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
    return if (dark) {
        Color(0xFF121212).copy(alpha = 0.32f)
    } else {
        Color(0xFFFAFAFA).copy(alpha = 0.32f)
    }
}

/** 悬浮方向性高光内描边（规范 6.3 悬浮三要素：左上亮 α0.65 -> 右下柔 α0.15）。 */
@Composable
fun glassRimBrush(): Brush {
    val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
    val base = if (dark) Color.White else Color.White
    return Brush.linearGradient(
        colors = listOf(
            base.copy(alpha = if (dark) 0.30f else 0.65f),
            base.copy(alpha = if (dark) 0.08f else 0.15f),
        ),
    )
}

/**
 * 全应用统一 LIQUID 液态玻璃效果链（规范 6.1/6.9）：
 * - API 33+：完整 AGSL 折射 + 模糊 + 饱和 + 高光
 * - API 31–32：RenderEffect 模糊 + 饱和 + 高光（lens 在不支持 RuntimeShader 时自动跳过）
 * - API 26–30：自动安全回退为高对比半透明玻璃层 + 高光描边，避免低版本崩溃
 */
fun Modifier.liquidGlass(
    backdrop: LayerBackdrop,
    shape: Shape,
    tint: Color,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
): Modifier {
    val powerSave = GlassDegrade.powerSave
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        val fallback = tint.copy(alpha = (tint.alpha + 0.52f).coerceAtMost(0.92f))
        return this
            .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
            .background(fallback, shape)
            .border(0.75.dp, Color.White.copy(alpha = 0.25f), shape)
    }
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            colorControls(saturation = 1.5f)
            blur(8.dp.toPx())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                lens(
                    refractionHeight = min(24.dp.toPx(), size.minDimension / 2f),
                    refractionAmount = min(24.dp.toPx(), size.minDimension),
                    chromaticAberration = !powerSave,
                )
            }
        },
        highlight = { Highlight(alpha = if (powerSave) 0.45f else 0.85f) },
        shadow = { null },
        layerBlock = layerBlock,
        onDrawSurface = { drawRect(tint) },
    )
}

private class DragDeformState(private val animationScope: CoroutineScope) {
    private val pressSpec = spring<Float>(0.5f, 300f, 0.001f)
    private val positionSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)
    private val pressAnim = Animatable(0f, 0.001f)
    private val positionAnim =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    private var startPosition = Offset.Zero

    val pressProgress: Float get() = pressAnim.value
    val offset: Offset get() = positionAnim.value - startPosition

    fun press(position: Offset) {
        startPosition = position
        animationScope.launch {
            launch { pressAnim.animateTo(1f, pressSpec) }
            launch { positionAnim.snapTo(startPosition) }
        }
    }

    fun dragTo(position: Offset) {
        animationScope.launch { positionAnim.snapTo(position) }
    }

    fun release() {
        animationScope.launch {
            launch { pressAnim.animateTo(0f, pressSpec) }
            launch { positionAnim.animateTo(startPosition, positionSpec) }
        }
    }
}

/**
 * 悬浮玻璃圆钮（规范 6.1/6.5/7.3）：48dp 触控、图标跟随拖拽形变与松手回弹。
 */
@Composable
fun GlassActionButton(
    backdrop: LayerBackdrop?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
    content: @Composable () -> Unit,
) {
    if (backdrop == null) {
        val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
        val fallbackBorder = borderColor ?: if (dark) {
            Color.White.copy(alpha = 0.10f)
        } else {
            Color.Black.copy(alpha = 0.07f)
        }
        IconButton(
            onClick = onClick,
            modifier = modifier
                .size(48.dp)
                .background(MiuixTheme.colorScheme.surfaceContainer, CircleShape)
                .border(1.dp, fallbackBorder, CircleShape),
        ) { content() }
        return
    }
    val animationScope = rememberCoroutineScope()
    val deform = remember(animationScope) { DragDeformState(animationScope) }
    val reduceMotion = GlassDegrade.reduceMotion
    val deformLayer: GraphicsLayerScope.() -> Unit = deformLayer@{
        if (reduceMotion) return@deformLayer
        val width = size.width
        val height = size.height
        val progress = deform.pressProgress
        val scale = lerp(1f, 1f + 4.dp.toPx() / height, progress)
        val maxOffset = size.minDimension
        val initialDerivative = 0.05f
        val offset = deform.offset
        translationX = maxOffset * tanh(initialDerivative * offset.x / maxOffset)
        translationY = maxOffset * tanh(initialDerivative * offset.y / maxOffset)
        val maxDragScale = 4.dp.toPx() / height
        val offsetAngle = atan2(offset.y, offset.x)
        scaleX = scale +
            maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) *
            (width / height).fastCoerceAtMost(1f)
        scaleY = scale +
            maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) *
            (height / width).fastCoerceAtMost(1f)
    }
    val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.24f else 0.10f)
    Box(
        modifier = modifier
            .size(48.dp)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick { onClick(); true }
            }
            .pointerInput(onClick) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    deform.press(down.position)
                    var dragged = false
                    var lastChange: PointerInputChange? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.fastFirstOrNull { it.id == down.id }
                        if (change == null) break
                        lastChange = change
                        if (!change.pressed) break
                        change.consume()
                        deform.dragTo(change.position)
                        if ((change.position - down.position).getDistance() >
                            viewConfiguration.touchSlop
                        ) {
                            dragged = true
                        }
                    }
                    deform.release()
                    if (lastChange?.changedToUpIgnoreConsumed() == true && !dragged) {
                        onClick()
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                )
                .liquidGlass(backdrop, CircleShape, liquidGlassTint(), deformLayer)
                .clip(CircleShape),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer(deformLayer)
                .then(
                    if (borderColor != null) {
                        Modifier.border(1.dp, borderColor, CircleShape)
                    } else {
                        Modifier.border(0.75.dp, glassRimBrush(), CircleShape)
                    },
                ),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer(deformLayer),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/** 分组小标题（规范 1 / 4.1：主色 3dp 圆角竖条 + 14sp Medium 前景色）。 */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MiuixTheme.colorScheme.onBackground,
    insideMargin: PaddingValues = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
    helpBody: String? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(insideMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(MiuixTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
        )
        if (helpBody != null) {
            HelpIcon(title = text, body = helpBody)
        }
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun GlassBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutDirection = LocalLayoutDirection.current
    GlassActionButton(
        backdrop = topBarGlassBackdrop(),
        onClick = onClick,
        modifier = modifier,
    ) {
        Icon(
            imageVector = MiuixIcons.Back,
            contentDescription = "返回",
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier
                .size(24.dp)
                .graphicsLayer {
                    if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                },
        )
    }
}

@Composable
fun SubpageTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 8.dp)
            .height(56.dp),
    ) {
        Text(
            text = title,
            style = MiuixTheme.textStyles.title3,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 76.dp),
            maxLines = 1,
        )
        if (onBack != null) {
            GlassBackButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp),
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = actions,
        )
    }
}

@Composable
fun SubpageScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    backgroundColor: Color = MiuixTheme.colorScheme.surface,
    content: @Composable (topPadding: Dp) -> Unit,
) {
    BlurTopBarScaffold(
        topBar = {
            SubpageTopBar(title = title, onBack = onBack, actions = actions)
        },
        initialTopBarHeight = statusBarTopInset() + 64.dp,
        backgroundColor = backgroundColor,
        content = content,
    )
}

/** 响应式容器（规范 2.1：窗口宽 >= 600dp 时水平居中并限制最大宽度 640dp）。 */
@Composable
fun ResponsiveContentContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            content()
        }
    }
}

/** 玻璃弹窗统一壳（规范 5：真液态玻璃、无动画压暗幕 α0.36、高度封顶屏高 75%）。 */
@Composable
private fun GlassDialogShell(
    show: Boolean,
    backdrop: LayerBackdrop?,
    onDismiss: () -> Unit,
    dismissOnClickOutside: Boolean = true,
    imePadding: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (show) {
        BackHandler(onBack = onDismiss)
    }
    val reduceMotion = GlassDegrade.reduceMotion
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(if (imePadding) Modifier.imePadding() else Modifier),
    ) {
        if (show) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        if (dismissOnClickOutside) onDismiss()
                    },
            )
        }
        AnimatedVisibility(
            visible = show,
            modifier = Modifier.align(Alignment.Center),
            enter = if (reduceMotion) fadeIn() else fadeIn() + scaleIn(initialScale = 0.92f),
            exit = if (reduceMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.92f),
        ) {
            val shape = RoundedCornerShape(28.dp)
            val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
            val shadowColor = Color.Black.copy(alpha = if (dark) 0.24f else 0.12f)
            val borderColor = if (dark) {
                Color.White.copy(alpha = 0.12f)
            } else {
                Color.Black.copy(alpha = 0.08f)
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = this@BoxWithConstraints.maxHeight * 0.75f)
                    .shadow(
                        elevation = 12.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = shadowColor,
                        spotColor = shadowColor,
                    )
                    .then(
                        if (backdrop != null) {
                            Modifier
                                .liquidGlass(backdrop, shape, liquidGlassTint())
                                .border(1.dp, borderColor, shape)
                        } else {
                            Modifier
                                .background(MiuixTheme.colorScheme.surfaceContainer, shape)
                                .border(1.dp, borderColor, shape)
                        },
                    )
                    .clip(shape),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun GlassConfirmDialog(
    show: Boolean,
    backdrop: LayerBackdrop?,
    title: String,
    summary: String,
    cancelText: String = "取消",
    confirmText: String = "确定",
    isDanger: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    GlassDialogShell(show = show, backdrop = backdrop, onDismiss = onDismiss) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = summary,
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
        ) {
            TextButton(
                text = cancelText,
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
            Spacer(Modifier.width(12.dp))
            TextButton(
                text = confirmText,
                onClick = onConfirm,
                colors = if (isDanger) {
                    ButtonDefaults.textButtonColors(
                        color = QuizDangerColor,
                        textColor = Color.White,
                    )
                } else {
                    ButtonDefaults.textButtonColorsPrimary()
                },
                modifier = Modifier.weight(1f),
                cornerRadius = 24.dp,
                minHeight = 48.dp,
            )
        }
    }
}

object GlassDialogRegistry {
    class Req(
        val seq: Int,
        val title: String?,
        val dismissOnClickOutside: Boolean,
        val onDismiss: () -> Unit,
        val content: @Composable () -> Unit,
    )

    var current by mutableStateOf<Req?>(null)
        private set

    private var seq = 0
    private var hostCount = 0

    val hostPresent: Boolean get() = hostCount > 0

    internal fun register(
        title: String?,
        dismissOnClickOutside: Boolean,
        onDismiss: () -> Unit,
        content: @Composable () -> Unit,
    ): Int {
        val id = ++seq
        current = Req(id, title, dismissOnClickOutside, onDismiss, content)
        return id
    }

    internal fun update(
        id: Int,
        title: String?,
        dismissOnClickOutside: Boolean,
        onDismiss: () -> Unit,
        content: @Composable () -> Unit,
    ) {
        if (current?.seq == id) {
            current = Req(id, title, dismissOnClickOutside, onDismiss, content)
        }
    }

    internal fun unregister(id: Int) {
        if (current?.seq == id) current = null
    }

    internal fun hostAttached() {
        hostCount++
    }

    internal fun hostDetached() {
        hostCount = (hostCount - 1).coerceAtLeast(0)
    }
}

@Composable
fun GlassDialog(
    show: Boolean,
    title: String? = null,
    onDismiss: () -> Unit,
    dismissOnClickOutside: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (GlassDialogRegistry.hostPresent) {
        var reqId by remember { mutableStateOf<Int?>(null) }
        SideEffect {
            if (show) {
                val id = reqId
                if (id == null) {
                    reqId = GlassDialogRegistry.register(
                        title, dismissOnClickOutside, onDismiss, content,
                    )
                } else {
                    GlassDialogRegistry.update(
                        id, title, dismissOnClickOutside, onDismiss, content,
                    )
                }
            } else {
                reqId?.let { GlassDialogRegistry.unregister(it) }
                reqId = null
            }
        }
        DisposableEffect(Unit) {
            onDispose { reqId?.let { GlassDialogRegistry.unregister(it) } }
        }
        return
    }
    GlassDialogSurface(
        show = show,
        title = title,
        backdrop = LocalPageBackdrop.current,
        onDismiss = onDismiss,
        dismissOnClickOutside = dismissOnClickOutside,
        content = content,
    )
}

@Composable
fun GlassDialogHost(backdrop: LayerBackdrop?) {
    DisposableEffect(Unit) {
        GlassDialogRegistry.hostAttached()
        onDispose { GlassDialogRegistry.hostDetached() }
    }
    val req = GlassDialogRegistry.current
    var lastReq by remember { mutableStateOf<GlassDialogRegistry.Req?>(null) }
    LaunchedEffect(req) {
        if (req != null) lastReq = req
    }
    val shown = req ?: lastReq
    GlassDialogSurface(
        show = req != null,
        title = shown?.title,
        backdrop = backdrop,
        onDismiss = { shown?.onDismiss?.invoke() },
        dismissOnClickOutside = shown?.dismissOnClickOutside ?: true,
    ) {
        shown?.content?.invoke()
    }
}

@Composable
private fun GlassDialogSurface(
    show: Boolean,
    title: String?,
    backdrop: LayerBackdrop?,
    onDismiss: () -> Unit,
    dismissOnClickOutside: Boolean,
    content: @Composable () -> Unit,
) {
    GlassDialogShell(
        show = show,
        backdrop = backdrop,
        onDismiss = onDismiss,
        dismissOnClickOutside = dismissOnClickOutside,
        imePadding = true,
    ) {
        if (title != null) {
            Text(
                text = title,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            content()
        }
    }
}

/** 问号说明弹窗（规范 5：不放「知道了」按钮，点弹窗外/返回关闭）。 */
object GlassHelp {
    data class Msg(val title: String, val body: String, val seq: Int)

    var current by mutableStateOf<Msg?>(null)
        private set

    private var seq = 0
    private var hostCount = 0

    val hostPresent: Boolean get() = hostCount > 0

    fun show(title: String, body: String) {
        current = Msg(title, body, ++seq)
    }

    internal fun dismiss() {
        current = null
    }

    internal fun hostAttached() {
        hostCount++
    }

    internal fun hostDetached() {
        hostCount = (hostCount - 1).coerceAtLeast(0)
    }
}

@Composable
private fun GlassHelpDialog(
    msg: GlassHelp.Msg?,
    backdrop: LayerBackdrop?,
    onDismiss: () -> Unit,
) {
    var lastMsg by remember { mutableStateOf<GlassHelp.Msg?>(null) }
    LaunchedEffect(msg) {
        if (msg != null) lastMsg = msg
    }
    GlassDialogShell(show = msg != null, backdrop = backdrop, onDismiss = onDismiss) {
        Text(
            text = lastMsg?.title.orEmpty(),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = lastMsg?.body.orEmpty(),
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
fun GlassHelpHost(backdrop: LayerBackdrop?) {
    DisposableEffect(Unit) {
        GlassHelp.hostAttached()
        onDispose { GlassHelp.hostDetached() }
    }
    GlassHelpDialog(
        msg = GlassHelp.current,
        backdrop = backdrop,
        onDismiss = { GlassHelp.dismiss() },
    )
}

@Composable
fun HelpIcon(title: String, body: String, modifier: Modifier = Modifier) {
    var localShow by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(40.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (GlassHelp.hostPresent) {
                    GlassHelp.show(title, body)
                } else {
                    localShow = true
                }
            }
            .semantics {
                role = Role.Button
                onClick(label = "查看${title}说明") { true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .border(1.dp, MiuixTheme.colorScheme.onSurfaceVariantSummary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "?",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
    if (localShow) {
        GlassHelpDialog(
            msg = GlassHelp.Msg(title, body, 0),
            backdrop = LocalPageBackdrop.current,
            onDismiss = { localShow = false },
        )
    }
}

@Composable
fun HelpSwitchRow(
    title: String,
    help: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = enabled,
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                HelpIcon(title = title, body = help)
            }
            if (summary != null) {
                Text(
                    text = summary,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = { if (enabled) onCheckedChange(it) },
        )
    }
}

@Composable
fun HelpRow(
    title: String,
    help: String? = null,
    summary: String? = null,
    onClick: (() -> Unit)? = null,
    endContent: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 16.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                if (help != null) {
                    HelpIcon(title = title, body = help)
                }
            }
            if (summary != null) {
                Text(
                    text = summary,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        endContent()
    }
}

/** 玻璃胶囊 Toast（规范 6.1 第 8 项 / 6.10）。 */
object GlassToast {
    data class Msg(val text: String, val long: Boolean, val seq: Int)

    var current by mutableStateOf<Msg?>(null)
        private set

    private var seq = 0
    private var hostCount = 0

    fun show(text: String, long: Boolean = false, fallback: Context? = null) {
        if (hostCount == 0 && fallback != null) {
            Toast.makeText(
                fallback,
                text,
                if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
            ).show()
            return
        }
        current = Msg(text, long, ++seq)
    }

    internal fun dismiss(seq: Int) {
        if (current?.seq == seq) current = null
    }

    internal fun hostAttached() {
        hostCount++
    }

    internal fun hostDetached() {
        hostCount = (hostCount - 1).coerceAtLeast(0)
    }
}

@Composable
fun GlassToastHost(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(Unit) {
        GlassToast.hostAttached()
        onDispose { GlassToast.hostDetached() }
    }
    val msg = GlassToast.current
    var lastMsg by remember { mutableStateOf<GlassToast.Msg?>(null) }
    LaunchedEffect(msg) {
        if (msg != null) lastMsg = msg
    }
    LaunchedEffect(msg?.seq) {
        val shown = msg ?: return@LaunchedEffect
        delay(if (shown.long) 4000L else 2500L)
        GlassToast.dismiss(shown.seq)
    }
    val reduceMotion = GlassDegrade.reduceMotion
    AnimatedVisibility(
        visible = msg != null,
        enter = if (reduceMotion) fadeIn() else fadeIn() + scaleIn(initialScale = 0.92f),
        exit = if (reduceMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.95f),
        modifier = modifier,
    ) {
        val shape = RoundedCornerShape(22.dp)
        val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
        val shadowColor = Color.Black.copy(alpha = if (dark) 0.22f else 0.10f)
        val borderColor = if (dark) {
            Color.White.copy(alpha = 0.12f)
        } else {
            Color.Black.copy(alpha = 0.08f)
        }
        Box(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .widthIn(max = 340.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = shadowColor,
                    spotColor = shadowColor,
                )
                .then(
                    if (backdrop != null) {
                        Modifier
                            .liquidGlass(backdrop, shape, liquidGlassTint())
                            .border(1.dp, borderColor, shape)
                    } else {
                        Modifier
                            .background(MiuixTheme.colorScheme.surfaceContainer, shape)
                            .border(1.dp, borderColor, shape)
                    },
                )
                .clip(shape)
                .padding(horizontal = 18.dp, vertical = 11.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = lastMsg?.text.orEmpty(),
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }
    }
}

/** 悬浮筛选胶囊行（规范 6.10：自动横滚、选中跟随、1dp 轮廓描边）。 */
@Composable
fun FloatingFilterChips(
    backdrop: LayerBackdrop?,
    labels: List<String>,
    selectedLabel: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = remember(labels) { androidx.compose.foundation.ScrollState(0) }
    val chipBounds = remember(labels) { mutableStateMapOf<String, IntRange>() }
    var viewportWidth by remember(labels) { mutableStateOf(0) }
    val density = LocalDensity.current
    var programmaticScroll by remember(labels) { mutableStateOf(false) }
    var lastUserScrollAt by remember(labels) { mutableStateOf(0L) }
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.isScrollInProgress }.collect { scrolling ->
            if (scrolling && !programmaticScroll) {
                lastUserScrollAt = System.currentTimeMillis()
            }
        }
    }
    val selectedBounds = chipBounds[selectedLabel]
    LaunchedEffect(selectedLabel, selectedBounds, viewportWidth) {
        val bounds = selectedBounds ?: return@LaunchedEffect
        if (viewportWidth <= 0) return@LaunchedEffect
        if (System.currentTimeMillis() - lastUserScrollAt < 800L) return@LaunchedEffect
        val margin = with(density) { 16.dp.roundToPx() }
        val scroll = scrollState.value
        val target = when {
            bounds.first - margin < scroll -> bounds.first - margin
            bounds.last + margin > scroll + viewportWidth -> bounds.last + margin - viewportWidth
            else -> return@LaunchedEffect
        }.coerceIn(0, scrollState.maxValue)
        if (target == scroll) return@LaunchedEffect
        programmaticScroll = true
        try {
            if (GlassDegrade.reduceMotion) {
                scrollState.scrollTo(target)
            } else {
                scrollState.animateScrollTo(target)
            }
        } finally {
            programmaticScroll = false
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { viewportWidth = it.width }
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEach { label ->
            val selected = label == selectedLabel
            FilterChip(
                backdrop = backdrop,
                selected = selected,
                onClick = { onSelect(label) },
                modifier = Modifier.onGloballyPositioned { coords ->
                    val start = coords.positionInParent().x.roundToInt()
                    chipBounds[label] = start..(start + coords.size.width)
                },
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                    color = if (selected) Color.White else MiuixTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
fun FilterChip(
    backdrop: LayerBackdrop?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
    val shadowColor = Color.Black.copy(alpha = if (dark) 0.22f else 0.10f)
    val borderColor = if (dark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    Row(
        modifier = modifier
            .height(36.dp)
            .shadow(
                elevation = 6.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .then(
                when {
                    selected -> Modifier.background(MiuixTheme.colorScheme.primary, shape)
                    backdrop != null -> Modifier
                        .liquidGlass(backdrop, shape, liquidGlassTint())
                        .border(1.dp, borderColor, shape)
                    else -> Modifier
                        .background(MiuixTheme.colorScheme.surfaceContainer, shape)
                        .border(1.dp, borderColor, shape)
                },
            )
            .clip(shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** 悬浮分段切换条（规范 4.3 / 6.1 第 13 项：仅限 2-4 个短标签，深色液态玻璃药丸指示块）。 */
@Composable
fun GlassSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
) {
    val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
    val containerShape = RoundedCornerShape(22.dp)
    val pillShape = RoundedCornerShape(18.dp)
    val borderColor = if (dark) {
        Color.White.copy(alpha = 0.12f)
    } else {
        Color.Black.copy(alpha = 0.08f)
    }
    val pillTint = if (dark) {
        Color.Black.copy(alpha = 0.30f)
    } else {
        Color(0xFF17171C).copy(alpha = 0.45f)
    }
    Row(
        modifier = modifier
            .height(44.dp)
            .then(
                if (backdrop != null) {
                    Modifier
                        .liquidGlass(backdrop, containerShape, liquidGlassTint())
                        .border(1.dp, borderColor, containerShape)
                } else {
                    Modifier
                        .background(MiuixTheme.colorScheme.surfaceContainer, containerShape)
                        .border(1.dp, borderColor, containerShape)
                },
            )
            .clip(containerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .then(
                        if (selected) {
                            if (backdrop != null) {
                                Modifier
                                    .liquidGlass(backdrop, pillShape, pillTint)
                                    .clip(pillShape)
                            } else {
                                Modifier.background(
                                    if (dark) Color(0xFF3A3A3C) else Color(0xFF17171C),
                                    pillShape,
                                )
                            }
                        } else {
                            Modifier.clip(pillShape)
                        },
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 14.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) Color.White else MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun LazyCapsuleRow(
    listState: LazyListState,
    anchors: List<Pair<String, Int>>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
) {
    if (anchors.size < 2) return
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val overlayVisible = visible && !imeVisible &&
        GlassHelp.current == null && GlassDialogRegistry.current == null
    val selectedLabel by remember(listState, anchors) {
        derivedStateOf {
            val first = listState.firstVisibleItemIndex
            val total = listState.layoutInfo.totalItemsCount
            if (total > 0 && !listState.canScrollForward && first > 0) {
                anchors.last().first
            } else {
                anchors.lastOrNull { it.second <= first }?.first ?: anchors.first().first
            }
        }
    }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val chipRowBottom = if (bottomInset > 0.dp) bottomInset - 4.dp else navBottom + 76.dp
    AnimatedVisibility(
        visible = overlayVisible,
        enter = if (GlassDegrade.reduceMotion) fadeIn() else fadeIn() + scaleIn(initialScale = 0.94f),
        exit = if (GlassDegrade.reduceMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.94f),
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = (chipRowBottom - 6.dp).coerceAtLeast(0.dp)),
    ) {
        FloatingFilterChips(
            backdrop = LocalPageBackdrop.current,
            labels = anchors.map { it.first },
            selectedLabel = selectedLabel,
            onSelect = { label ->
                val target = anchors.firstOrNull { it.first == label }?.second
                    ?: return@FloatingFilterChips
                scope.launch {
                    val offset = with(density) { -104.dp.roundToPx() }
                    if (GlassDegrade.reduceMotion) {
                        listState.scrollToItem(target, offset)
                    } else {
                        listState.animateScrollToItem(target, offset)
                    }
                }
            },
        )
    }
}

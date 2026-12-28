package io.github.yuxiximyxx.quizcoach.ui.glass

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastFirstOrNull
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

val DOCK_HEIGHT = 68.dp
val DOCK_BOTTOM_GAP = 16.dp
val DOCK_INNER_PADDING = 6.dp
val DOCK_CONTENT_BOTTOM_CLEARANCE = 112.dp // 68 栏高 + 16 距底 + 28 呼吸

data class DockTabSpec<T>(
    val id: T,
    val icon: ImageVector,
    val label: String,
)

fun dockBarWidth(tabCount: Int, screenWidth: Dp): Dp {
    val raw = when (tabCount) {
        2 -> 224.dp
        3 -> 288.dp
        4 -> 320.dp
        else -> (screenWidth - 32.dp).coerceAtLeast(224.dp)
    }
    return minOf(raw, 380.dp, (screenWidth - 32.dp).coerceAtLeast(0.dp))
}

/**
 * 悬浮液态玻璃底栏（严格执行《软件标准布局规范》第 3 节统一配方）：
 * - 栏体 = 磨砂玻璃基底（饱和 1.5 + 模糊 8dp，弱折射、安静作底）
 * - 药丸 = 深色调液态玻璃（浅色 #17171C α0.45 / 深色 #000000 α0.30，常驻 24/24 透镜 + 按压增幅）
 * - 采样红线：只采样底层实色页面内容 backdrop，不采样玻璃层本身
 * - 对比度：选中态浅白字/图标落在深色调药丸上，未选中态深灰/浅白字落在磨砂基底上，均 ≥ 4.5:1
 * - 降级：关闭玻璃质感或系统减弱透明度时退化为高对比实色面 + 深色实心药丸；减弱动态时禁用速度拉伸与橡皮筋
 */
@Composable
fun <T> FloatingGlassDock(
    backdrop: LayerBackdrop,
    glass: Boolean,
    tabs: List<DockTabSpec<T>>,
    currentTab: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectiveGlass = glass && !GlassDegrade.reduceTransparency
    val reduceMotion = GlassDegrade.reduceMotion
    val powerSave = GlassDegrade.powerSave

    val shape = RoundedCornerShape(percent = 50)
    val scheme = MiuixTheme.colorScheme
    val darkBar = scheme.surfaceContainer.luminance() < 0.5f

    val shellTint = if (darkBar) {
        Color(0xFF121212).copy(alpha = 0.32f)
    } else {
        Color(0xFFFAFAFA).copy(alpha = 0.36f)
    }
    // 第 3 节药丸深色调膜定值：浅 #17171C α0.45 / 深 #000000 α0.30
    val pillGlassTint = if (darkBar) {
        Color.Black.copy(alpha = 0.30f)
    } else {
        Color(0xFF17171C).copy(alpha = 0.45f)
    }
    // 6.9 实色降级深胶囊色
    val pillSolidColor = if (darkBar) Color(0xFF3A3A3C) else Color(0xFF17171C)

    // 对比度 ≥ 4.5:1：未选中高对比前景色，选中态在深色调药丸上用纯白字/图标
    val idleContent = if (darkBar) Color(0xFFE5E5EA) else Color(0xFF1C1C1E)
    val selectedContent = Color.White

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val dockWidth = dockBarWidth(tabs.size, screenWidth)
    val slotWidth = (dockWidth - DOCK_INNER_PADDING * 2) / tabs.size
    val density = LocalDensity.current
    val slotWidthPx = with(density) { slotWidth.toPx() }
    val dockWidthPx = with(density) { dockWidth.toPx() }
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val selectedIndex = tabs.indexOfFirst { it.id == currentTab }.coerceAtLeast(0)

    val animationScope = rememberCoroutineScope()
    var currentIndex by remember { mutableIntStateOf(selectedIndex) }
    val offsetAnimation = remember { Animatable(0f) }
    val panelOffset by remember(density, dockWidthPx, reduceMotion) {
        derivedStateOf {
            if (reduceMotion) return@derivedStateOf 0f
            val fraction = (offsetAnimation.value / dockWidthPx.coerceAtLeast(1f)).coerceIn(-1f, 1f)
            with(density) {
                4.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction))
            }
        }
    }
    val onSelectState = rememberUpdatedState(onSelect)
    val tabsState = rememberUpdatedState(tabs)
    val dampedDragAnimation = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.toFloat(),
            valueRange = 0f..(tabs.size - 1).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 78f / 56f,
        )
    }
    val gestureMachine = remember(slotWidthPx, tabs.size, isLtr) {
        DockGestureMachine(
            slotWidthPx = slotWidthPx.coerceAtLeast(1f),
            tabCount = tabs.size,
            isLtr = isLtr,
        )
    }

    fun executeIntent(intent: DockGestureIntent) {
        when (intent) {
            is DockGestureIntent.PressStarted -> {
                if (reduceMotion) {
                    dampedDragAnimation.snapToValue(intent.index.toFloat())
                } else {
                    if (intent.index != dampedDragAnimation.targetValue.roundToInt()) {
                        dampedDragAnimation.updateValue(intent.index.toFloat())
                    }
                    dampedDragAnimation.press()
                }
            }

            is DockGestureIntent.DragTo -> {
                if (reduceMotion) {
                    dampedDragAnimation.snapToValue(intent.value)
                } else {
                    dampedDragAnimation.updateValue(intent.value)
                    animationScope.launch {
                        offsetAnimation.snapTo(offsetAnimation.value + intent.deltaPx)
                    }
                }
            }

            is DockGestureIntent.ReleaseSelect -> {
                val wasCurrent = intent.index == currentIndex
                currentIndex = intent.index
                if (reduceMotion) {
                    dampedDragAnimation.snapToValue(intent.index.toFloat())
                } else {
                    dampedDragAnimation.animateToValue(intent.index.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                    dampedDragAnimation.release()
                }
                if (wasCurrent) {
                    tabsState.value.getOrNull(intent.index)?.let {
                        onSelectState.value(it.id)
                    }
                }
            }

            DockGestureIntent.ReleaseCancel -> {
                if (reduceMotion) {
                    dampedDragAnimation.snapToValue(currentIndex.toFloat())
                } else {
                    dampedDragAnimation.animateToValue(currentIndex.toFloat())
                    animationScope.launch {
                        offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                    }
                    dampedDragAnimation.release()
                }
            }
        }
    }

    val dockGestureModifier = Modifier.pointerInput(gestureMachine) {
        awaitEachGesture {
            awaitFirstDown(false, PointerEventPass.Initial)
            val down = awaitFirstDown(false)
            gestureMachine.onEvent(DockGestureEvent.Down(down.position.x, currentIndex))
                .forEach(::executeIntent)
            val pointerId = down.id
            var finished = false
            while (!finished) {
                val event = awaitPointerEvent()
                val change = event.changes.fastFirstOrNull { it.id == pointerId }
                when {
                    change == null -> {
                        gestureMachine.onEvent(DockGestureEvent.Cancel).forEach(::executeIntent)
                        finished = true
                    }
                    change.changedToUpIgnoreConsumed() -> {
                        gestureMachine.onEvent(DockGestureEvent.Up).forEach(::executeIntent)
                        finished = true
                    }
                    change.position != change.previousPosition -> {
                        gestureMachine.onEvent(DockGestureEvent.Move(change.position.x))
                            .forEach(::executeIntent)
                    }
                }
            }
        }
    }

    LaunchedEffect(selectedIndex) {
        currentIndex = selectedIndex
        if (reduceMotion) {
            dampedDragAnimation.snapToValue(selectedIndex.toFloat())
        } else {
            dampedDragAnimation.animateToValue(selectedIndex.toFloat())
        }
    }
    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { currentIndex }
            .drop(1)
            .collectLatest { index ->
                tabsState.value.getOrNull(index)?.let {
                    onSelectState.value(it.id)
                }
            }
    }

    val shadowColor = Color.Black.copy(alpha = if (darkBar) 0.34f else 0.14f)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (darkBar) 0.28f else 0.70f),
            Color.White.copy(alpha = if (darkBar) 0.08f else 0.20f),
        ),
    )

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = DOCK_BOTTOM_GAP),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(dockWidth)
                .height(DOCK_HEIGHT)
                .graphicsLayer {
                    translationX = panelOffset
                    val bloom = if (reduceMotion) 1f else 1f + 0.05f * dampedDragAnimation.pressProgress
                    scaleX = bloom
                    scaleY = bloom
                },
        ) {
            // 栏体：磨砂玻璃基底（弱折射，安静作底）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(
                        elevation = 12.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = shadowColor,
                        spotColor = shadowColor,
                    )
                    .then(
                        if (effectiveGlass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.drawBackdrop(
                                backdrop = backdrop,
                                shape = { shape },
                                effects = {
                                    colorControls(saturation = 1.5f)
                                    blur(8.dp.toPx())
                                },
                                highlight = { Highlight(alpha = 0.35f) },
                                shadow = { null },
                                onDrawSurface = { drawRect(shellTint) },
                            )
                        } else if (effectiveGlass) {
                            Modifier.background(
                                if (darkBar) Color(0xE01C1C1E) else Color(0xE6F2F2F7),
                                shape,
                            )
                        } else {
                            Modifier.background(scheme.surfaceContainer, shape)
                        },
                    )
                    .clip(shape)
                    .then(
                        if (effectiveGlass) {
                            Modifier.border(1.25.dp, rimBrush, shape)
                        } else {
                            Modifier.border(
                                1.dp,
                                if (darkBar) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
                                shape,
                            )
                        },
                    ),
            )

            // 内层条：药丸（深色调液态玻璃）+ 清晰层图标/标签 + 手势层
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(DOCK_INNER_PADDING),
            ) {
                val pillModifier = if (effectiveGlass && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Modifier.drawBackdrop(
                        backdrop = backdrop,
                        shape = { shape },
                        effects = {
                            val p = if (powerSave) 0f else dampedDragAnimation.pressProgress
                            lens(
                                refractionHeight = min(
                                    24.dp.toPx() + 10.dp.toPx() * p,
                                    size.minDimension / 2f,
                                ),
                                refractionAmount = min(
                                    24.dp.toPx() + 14.dp.toPx() * p,
                                    size.minDimension,
                                ),
                                chromaticAberration = !powerSave,
                            )
                        },
                        highlight = { Highlight(alpha = if (powerSave) 0.45f else 0.85f) },
                        shadow = { Shadow(alpha = 0.25f + 0.75f * dampedDragAnimation.pressProgress) },
                        innerShadow = {
                            val p = dampedDragAnimation.pressProgress
                            InnerShadow(radius = 8.dp * (0.5f + 0.5f * p), alpha = 0.5f + 0.5f * p)
                        },
                        layerBlock = {
                            if (!reduceMotion) {
                                scaleX = dampedDragAnimation.scaleX
                                scaleY = dampedDragAnimation.scaleY
                                val velocity = dampedDragAnimation.velocity / 10f
                                scaleX /= 1f - (velocity * 0.75f).coerceIn(-0.2f, 0.2f)
                                scaleY *= 1f - (velocity * 0.25f).coerceIn(-0.2f, 0.2f)
                            }
                        },
                        onDrawSurface = {
                            val p = dampedDragAnimation.pressProgress
                            drawRect(pillGlassTint, alpha = 1f - 0.3f * p)
                            drawRect(Color.Black.copy(alpha = 0.03f * p))
                        },
                    )
                } else if (effectiveGlass) {
                    Modifier
                        .background(
                            if (darkBar) Color(0xC82C2C2E) else Color(0xC817171C),
                            shape,
                        )
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), shape)
                } else {
                    Modifier.background(pillSolidColor, shape)
                }

                Box(
                    modifier = Modifier
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = if (isLtr) {
                                dampedDragAnimation.value * slotWidthPx
                            } else {
                                -dampedDragAnimation.value * slotWidthPx
                            }
                            if (!effectiveGlass || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                if (!reduceMotion) {
                                    scaleX = dampedDragAnimation.scaleX
                                    scaleY = dampedDragAnimation.scaleY
                                }
                            }
                        }
                        .then(pillModifier),
                )

                // 清晰层：图标 22dp + 11sp 标签，画在药丸之上，确保字形清晰无重影且对比度 ≥ 4.5:1
                Row(Modifier.fillMaxSize()) {
                    tabs.forEachIndexed { index, spec ->
                        val progress = (1f - abs(index.toFloat() - dampedDragAnimation.value))
                            .coerceIn(0f, 1f)
                        val contentColor = lerp(idleContent, selectedContent, progress)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(shape)
                                .semantics(mergeDescendants = true) {
                                    role = Role.Tab
                                    selected = currentTab == spec.id
                                    onClick { currentIndex = index; true }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = spec.label,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            val s = if (reduceMotion) {
                                                1f
                                            } else {
                                                1f + 0.16f * progress * dampedDragAnimation.pressProgress
                                            }
                                            scaleX = s
                                            scaleY = s
                                        },
                                )
                                Text(
                                    text = spec.label,
                                    fontSize = 11.sp,
                                    lineHeight = 13.sp,
                                    color = contentColor,
                                    fontWeight = if (progress > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // 顶层手势覆盖
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(dockGestureModifier),
                )
            }
        }
    }
}

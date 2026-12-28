package io.github.yuxiximyxx.quizcoach.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.yuxiximyxx.quizcoach.BuildConfig
import io.github.yuxiximyxx.quizcoach.ui.glass.GlassToast
import io.github.yuxiximyxx.quizcoach.ui.glass.LocalPageBackdrop
import io.github.yuxiximyxx.quizcoach.ui.glass.ResponsiveContentContainer
import io.github.yuxiximyxx.quizcoach.ui.glass.SectionTitle
import io.github.yuxiximyxx.quizcoach.ui.glass.SubpageScaffold
import io.github.yuxiximyxx.quizcoach.ui.glass.glassRimBrush
import io.github.yuxiximyxx.quizcoach.ui.glass.liquidGlass
import io.github.yuxiximyxx.quizcoach.ui.glass.liquidGlassTint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.net.HttpURLConnection
import java.net.URL

private const val REPO_URL = "https://github.com/Yuxiximyxx/QuizCoach"
private const val RELEASES_API_URL = "https://api.github.com/repos/Yuxiximyxx/QuizCoach/releases/latest"

/**
 * 关于页（严格按《软件标准布局规范》第 8 节范式）：
 * - 头部：92dp 方形圆角玻璃托 58dp 应用图标 + 30sp 粗体应用名 + 版本行 + 200dp×48dp 检查更新主按钮
 * - 背景一整面主色微渐变铺满至顶栏区域，无横向割裂感
 * - 分组：版本 → 简介 → 项目 → 页脚
 * - 检查更新直连自有仓库 GitHub Releases，有明确反馈不静默
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val primary = MiuixTheme.colorScheme.primary
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        // 整页顶部主色微渐变与顶栏渐进模糊无缝衔接
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            primary.copy(alpha = if (dark) 0.24f else 0.14f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        SubpageScaffold(
            title = "关于",
            onBack = onBack,
            backgroundColor = Color.Transparent,
        ) { topPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(top = topPadding, bottom = navBottom + 24.dp),
            ) {
                ResponsiveContentContainer {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AboutHeader(context)
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            SectionTitle(
                                text = "版本",
                                insideMargin = PaddingValues(start = 4.dp, top = 4.dp, bottom = 8.dp),
                            )
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                        fontSize = 15.sp,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · 本地离线存储",
                                        fontSize = 12.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                            }

                            SectionTitle(
                                text = "简介",
                                insideMargin = PaddingValues(start = 4.dp, top = 16.dp, bottom = 8.dp),
                            )
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "专注个人刷题练习的轻量工具：支持 .md/.txt/.json 导入解析、模拟计时交卷判分、错题本按知识点归类，以及连接 Gemini API 进行逐题讲解、对话式追问与类似题二次测试。无账号、无广告、无云同步。",
                                    fontSize = 13.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }

                            SectionTitle(
                                text = "项目",
                                insideMargin = PaddingValues(start = 4.dp, top = 16.dp, bottom = 8.dp),
                            )
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))
                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                                )
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = "项目地址",
                                        fontSize = 16.sp,
                                        color = MiuixTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = REPO_URL,
                                        fontSize = 12.sp,
                                        color = MiuixTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                            }

                            Spacer(Modifier.height(22.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "刷题教练 · 本地题库与 Gemini 智能答疑",
                                    fontSize = 12.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Copyright © 2026 Yuxiximyxx. All rights reserved.",
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.8f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutHeader(context: Context) {
    val backdrop = LocalPageBackdrop.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    val iconBitmap = remember(context) { loadAppIconBitmap(context) }
    val iconShape = RoundedCornerShape(26.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(92.dp)
                .then(
                    if (backdrop != null) {
                        Modifier
                            .liquidGlass(backdrop, iconShape, liquidGlassTint())
                            .border(0.75.dp, glassRimBrush(), iconShape)
                            .clip(iconShape)
                    } else {
                        Modifier.background(MiuixTheme.colorScheme.surfaceContainer, iconShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap,
                    contentDescription = "应用图标",
                    modifier = Modifier.size(58.dp),
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "刷题教练",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "版本 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(16.dp))
        // 规范 7.3 / 第 8 节：页面主按钮固定 200dp × 48dp
        Button(
            onClick = {
                if (checking) return@Button
                checking = true
                scope.launch {
                    val latest = withContext(Dispatchers.IO) { fetchLatestGitHubRelease() }
                    checking = false
                    when {
                        latest == null ->
                            GlassToast.show("检查更新失败或暂无正式发布版，请稍后再试", fallback = context)
                        !isNewerRelease(latest.first, BuildConfig.VERSION_NAME) ->
                            GlassToast.show("已是最新版本 ${BuildConfig.VERSION_NAME}", fallback = context)
                        else -> {
                            GlassToast.show("发现新版本 ${latest.first}，正在打开下载页", long = true, fallback = context)
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(latest.second))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }
                    }
                }
            },
            colors = ButtonDefaults.buttonColorsPrimary(),
            cornerRadius = 24.dp,
            modifier = Modifier
                .width(200.dp)
                .height(48.dp),
        ) {
            Text(
                text = if (checking) "检查中…" else "检查更新",
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
            )
        }
    }
}

private fun loadAppIconBitmap(context: Context): ImageBitmap? = runCatching {
    val drawable = context.packageManager.getApplicationIcon(context.packageName)
    val size = 192
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, size, size)
    drawable.draw(canvas)
    bmp.asImageBitmap()
}.getOrNull()

private fun fetchLatestGitHubRelease(): Pair<String, String>? = runCatching {
    val conn = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "QuizCoach-Android")
    }
    try {
        if (conn.responseCode != 200) return@runCatching null
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(body)
        val tag = json.optString("tag_name").trim().removePrefix("v")
        val url = json.optString("html_url").trim().ifEmpty { "$REPO_URL/releases" }
        if (tag.isEmpty()) null else tag to url
    } finally {
        conn.disconnect()
    }
}.getOrNull()

internal fun isNewerRelease(remote: String, local: String): Boolean {
    val r = remote.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
    val l = local.removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
    val len = maxOf(r.size, l.size)
    for (i in 0 until len) {
        val rv = r.getOrElse(i) { 0 }
        val lv = l.getOrElse(i) { 0 }
        if (rv != lv) return rv > lv
    }
    return false
}

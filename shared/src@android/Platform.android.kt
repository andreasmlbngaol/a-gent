package id.andreasmlbngaol.agent

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.TimeUnit

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun currentEpochSeconds(): Long = System.currentTimeMillis() / 1000L

actual fun generateLocalId(): String = UUID.randomUUID().toString()

actual fun createPlatformHttpClient(json: Json): HttpClient = HttpClient(OkHttp) {
    engine {
        config {
            connectTimeout(15, TimeUnit.SECONDS)
            readTimeout(45, TimeUnit.SECONDS)
            writeTimeout(30, TimeUnit.SECONDS)
            pingInterval(25, TimeUnit.SECONDS)
        }
    }
    install(ContentNegotiation) {
        json(json)
    }
    install(WebSockets)
    install(HttpTimeout) {
        requestTimeoutMillis = 45_000
        connectTimeoutMillis = 15_000
    }
}

actual fun usesBrowserHistory(): Boolean = false

actual fun readInitialBrowserRoute(): BrowserRoute? = null

actual fun syncBrowserRoute(route: BrowserRoute, replace: Boolean) = Unit

actual fun popBrowserHistory(): Boolean = false

actual fun updateBrowserDocumentTitle(title: String) = Unit

@Composable
actual fun BrowserHistoryEffect(onRouteChanged: (BrowserRoute) -> Unit) = Unit

private var themePrefsContext: android.content.Context? = null

fun initAndroidThemePrefs(context: android.content.Context) {
    themePrefsContext = context.applicationContext
}

actual fun loadThemeModePreference(): String? =
    themePrefsContext
        ?.getSharedPreferences("agent_ui_prefs", android.content.Context.MODE_PRIVATE)
        ?.getString("theme_mode", null)

actual fun saveThemeModePreference(value: String) {
    themePrefsContext
        ?.getSharedPreferences("agent_ui_prefs", android.content.Context.MODE_PRIVATE)
        ?.edit()
        ?.putString("theme_mode", value)
        ?.apply()
}

actual fun loadFontScalePreference(): String? =
    themePrefsContext
        ?.getSharedPreferences("agent_ui_prefs", android.content.Context.MODE_PRIVATE)
        ?.getString("font_scale", null)

actual fun saveFontScalePreference(value: String) {
    themePrefsContext
        ?.getSharedPreferences("agent_ui_prefs", android.content.Context.MODE_PRIVATE)
        ?.edit()
        ?.putString("font_scale", value)
        ?.apply()
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun PlatformLazyVerticalScrollbar(listState: LazyListState, modifier: Modifier) {
    val alpha by animateFloatAsState(
        targetValue = if (listState.isScrollInProgress) 0.55f else 0f,
        animationSpec = tween(durationMillis = if (listState.isScrollInProgress) 120 else 500),
        label = "androidLazyScrollThumb",
    )
    // Cache measured pixel heights per item index so thumb size and position stay smooth
    // across variable-height Markdown messages instead of jumping with visible item count.
    val heightByIndex = remember(listState) { mutableStateMapOf<Int, Int>() }
    var lastTotal by remember(listState) { mutableIntStateOf(0) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo }
            .collect { info ->
                if (info.totalItemsCount < lastTotal) {
                    heightByIndex.clear()
                }
                lastTotal = info.totalItemsCount
                for (item in info.visibleItemsInfo) {
                    if (item.size > 0 && heightByIndex[item.index] != item.size) {
                        heightByIndex[item.index] = item.size
                    }
                }
            }
    }

    val metrics by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val visible = info.visibleItemsInfo
            if (total == 0 || visible.isEmpty()) return@derivedStateOf null
            val viewportH = (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(1)
            val measuredSum = heightByIndex.values.sum()
            val measuredCount = heightByIndex.size
            val avgPx = if (measuredCount > 0) {
                measuredSum.toFloat() / measuredCount.toFloat()
            } else {
                visible.sumOf { it.size }.toFloat() / visible.size.toFloat()
            }.coerceAtLeast(1f)
            val unmeasured = (total - measuredCount).coerceAtLeast(0)
            val totalPx = (measuredSum + unmeasured * avgPx).coerceAtLeast(viewportH.toFloat())
            if (totalPx <= viewportH + 1f) return@derivedStateOf null

            val first = visible.first()
            var beforePx = 0f
            for (i in 0 until first.index) {
                beforePx += heightByIndex[i]?.toFloat() ?: avgPx
            }
            val scrollPx = (beforePx - first.offset + info.beforeContentPadding).coerceAtLeast(0f)
            val maxScrollPx = (totalPx - viewportH).coerceAtLeast(1f)
            val progress = (scrollPx / maxScrollPx).coerceIn(0f, 1f)
            val thumbFrac = (viewportH.toFloat() / totalPx).coerceIn(0.08f, 1f)
            Triple(viewportH, thumbFrac, progress)
        }
    }

    val currentMetrics = metrics ?: return
    if (alpha <= 0.01f) return
    val (viewportH, thumbFrac, progress) = currentMetrics
    val targetThumbH = (viewportH * thumbFrac).coerceAtLeast(52f)
    val smoothThumbH by animateFloatAsState(
        targetValue = targetThumbH,
        animationSpec = tween(durationMillis = 160),
        label = "androidLazyThumbHeight",
    )
    val maxOffset = (viewportH - smoothThumbH).coerceAtLeast(1f)
    val thumbY = (progress * maxOffset).toInt().coerceIn(0, maxOffset.toInt())
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .width(4.dp)
            .fillMaxHeight()
            .graphicsLayer { this.alpha = alpha },
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(0, thumbY) }
                .width(3.dp)
                .height(with(density) { smoothThumbH.toDp() })
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant),
        )
    }
}

@Composable
actual fun PlatformVerticalScrollbar(scrollState: ScrollState, modifier: Modifier) {
    val alpha by animateFloatAsState(
        targetValue = if (scrollState.isScrollInProgress) 0.55f else 0f,
        animationSpec = tween(durationMillis = if (scrollState.isScrollInProgress) 120 else 500),
        label = "androidScrollThumb",
    )
    if (alpha <= 0.01f || scrollState.maxValue <= 0) return
    val density = LocalDensity.current
    val viewportH = scrollState.viewportSize.coerceAtLeast(1)
    val totalH = (viewportH + scrollState.maxValue).coerceAtLeast(1)
    val thumbH = (viewportH.toFloat() * viewportH / totalH).coerceAtLeast(52f)
    val maxOffset = (viewportH - thumbH).coerceAtLeast(1f)
    val progress = scrollState.value.toFloat() / scrollState.maxValue.toFloat()
    val thumbY = (progress * maxOffset).toInt().coerceIn(0, maxOffset.toInt())

    Box(
        modifier = modifier
            .width(4.dp)
            .fillMaxHeight()
            .graphicsLayer { this.alpha = alpha },
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(0, thumbY) }
                .width(3.dp)
                .height(with(density) { thumbH.toDp() })
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant),
        )
    }
}

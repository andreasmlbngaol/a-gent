package id.andreasmlbngaol.agent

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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class WasmJsPlatform : Platform {
    override val name: String = "Web (Wasm)"
}

actual fun getPlatform(): Platform = WasmJsPlatform()

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsNowSeconds(): Double = js("Math.floor(Date.now() / 1000)")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsRandomUuid(): String =
    js("(globalThis.crypto && typeof globalThis.crypto.randomUUID === 'function') ? globalThis.crypto.randomUUID() : ('id-' + Math.random().toString(36).slice(2) + '-' + Date.now().toString(36))")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsStorageGet(key: String): String? =
    js("(() => { try { return globalThis.localStorage.getItem(key); } catch (e) { return null; } })()")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsStorageSet(key: String, value: String): Unit =
    js("(() => { try { globalThis.localStorage.setItem(key, value); } catch (e) {} })()")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsGetHash(): String =
    js("globalThis.location ? (globalThis.location.hash || '') : ''")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsPushHash(hash: String, replace: Boolean): Unit = js(
    """(() => {
        if (!globalThis.history || !globalThis.location) return;
        const base = globalThis.location.pathname + globalThis.location.search;
        if (replace) {
            globalThis.history.replaceState({ agentRoute: true, hash: hash }, '', base + hash);
        } else {
            globalThis.history.pushState({ agentRoute: true, hash: hash }, '', base + hash);
        }
    })()""",
)

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsPushOverlayState(): Unit = js(
    """(() => {
        if (!globalThis.history || !globalThis.location) return;
        const currentHash = globalThis.location.hash || '#/chat';
        globalThis.history.pushState({ agentOverlay: true, hash: currentHash }, '', globalThis.location.href);
    })()""",
)

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsIsOverlayState(): Boolean =
    js("Boolean(globalThis.history && globalThis.history.state && globalThis.history.state.agentOverlay === true)")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsHistoryBack(): Unit =
    js("(() => { if (globalThis.history) globalThis.history.back(); })()")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsSetTitle(title: String): Unit =
    js("(() => { if (globalThis.document) globalThis.document.title = title; })()")

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsRegisterPopStateListener(onPop: (String) -> Unit): Unit = js(
    """(() => {
        if (!globalThis.addEventListener) return;
        if (globalThis.__agentPopStateHandler) {
            globalThis.removeEventListener('popstate', globalThis.__agentPopStateHandler);
        }
        const handler = () => {
            onPop(globalThis.location ? (globalThis.location.hash || '') : '');
        };
        globalThis.__agentPopStateHandler = handler;
        globalThis.addEventListener('popstate', handler);
    })()""",
)

@OptIn(ExperimentalWasmJsInterop::class)
private fun jsRemovePopStateListener(): Unit = js(
    """(() => {
        if (globalThis.removeEventListener && globalThis.__agentPopStateHandler) {
            globalThis.removeEventListener('popstate', globalThis.__agentPopStateHandler);
            globalThis.__agentPopStateHandler = null;
        }
    })()""",
)

actual fun currentEpochSeconds(): Long = jsNowSeconds().toLong()

actual fun generateLocalId(): String = jsRandomUuid()

actual fun createPlatformHttpClient(json: Json): HttpClient = HttpClient(Js) {
    install(ContentNegotiation) {
        json(json)
    }
    install(WebSockets)
    install(HttpTimeout) {
        requestTimeoutMillis = 45_000
        connectTimeoutMillis = 15_000
    }
}

actual fun loadThemeModePreference(): String? = jsStorageGet("agent_theme_mode")

actual fun saveThemeModePreference(value: String) = jsStorageSet("agent_theme_mode", value)

actual fun loadFontScalePreference(): String? = jsStorageGet("agent_font_scale")

actual fun saveFontScalePreference(value: String) = jsStorageSet("agent_font_scale", value)

private var pushedRouteDepth: Int = 0
private var pendingOverlayPops: Int = 0
private val overlayBackHandlers = mutableListOf<Pair<Int, () -> Unit>>()
private var nextOverlayToken: Int = 1

actual fun usesBrowserHistory(): Boolean = true

actual fun readInitialBrowserRoute(): BrowserRoute? = parseBrowserHash(jsGetHash())

actual fun syncBrowserRoute(route: BrowserRoute, replace: Boolean) {
    val targetHash = formatBrowserHash(route)
    val currentHash = jsGetHash()
    if (currentHash == targetHash) return
    if (!replace) {
        pushedRouteDepth++
    }
    jsPushHash(targetHash, replace)
}

actual fun popBrowserHistory(): Boolean {
    if (pushedRouteDepth <= 0) return false
    jsHistoryBack()
    return true
}

actual fun updateBrowserDocumentTitle(title: String) {
    jsSetTitle(title)
}

@Composable
actual fun BrowserHistoryEffect(onRouteChanged: (BrowserRoute) -> Unit) {
    val latestOnRouteChanged by rememberUpdatedState(onRouteChanged)
    DisposableEffect(Unit) {
        jsRegisterPopStateListener { hash ->
            if (pendingOverlayPops > 0) {
                pendingOverlayPops--
                return@jsRegisterPopStateListener
            }
            val topOverlay = overlayBackHandlers.lastOrNull()
            if (topOverlay != null) {
                topOverlay.second.invoke()
                return@jsRegisterPopStateListener
            }
            if (pushedRouteDepth > 0) {
                pushedRouteDepth--
            }
            latestOnRouteChanged(parseBrowserHash(hash))
        }
        onDispose {
            jsRemovePopStateListener()
        }
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    val latestOnBack by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        if (!enabled) {
            return@DisposableEffect onDispose { }
        }
        val token = nextOverlayToken++
        val entry = token to { latestOnBack() }
        overlayBackHandlers.add(entry)
        jsPushOverlayState()
        onDispose {
            overlayBackHandlers.removeAll { it.first == token }
            if (jsIsOverlayState()) {
                pendingOverlayPops++
                jsHistoryBack()
            }
        }
    }
}

@Composable
actual fun PlatformLazyVerticalScrollbar(listState: LazyListState, modifier: Modifier) {
    val alpha by animateFloatAsState(
        targetValue = if (listState.isScrollInProgress) 0.6f else 0.28f,
        animationSpec = tween(durationMillis = if (listState.isScrollInProgress) 120 else 450),
        label = "webLazyScrollThumb",
    )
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
    val (viewportH, thumbFrac, progress) = currentMetrics
    val targetThumbH = (viewportH * thumbFrac).coerceAtLeast(44f)
    val smoothThumbH by animateFloatAsState(
        targetValue = targetThumbH,
        animationSpec = tween(durationMillis = 160),
        label = "webLazyThumbHeight",
    )
    val maxOffset = (viewportH - smoothThumbH).coerceAtLeast(1f)
    val thumbY = (progress * maxOffset).toInt().coerceIn(0, maxOffset.toInt())
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .width(6.dp)
            .fillMaxHeight()
            .graphicsLayer { this.alpha = alpha },
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(0, thumbY) }
                .width(5.dp)
                .height(with(density) { smoothThumbH.toDp() })
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant),
        )
    }
}

@Composable
actual fun PlatformVerticalScrollbar(scrollState: ScrollState, modifier: Modifier) {
    if (scrollState.maxValue <= 0) return
    val alpha by animateFloatAsState(
        targetValue = if (scrollState.isScrollInProgress) 0.6f else 0.28f,
        animationSpec = tween(durationMillis = if (scrollState.isScrollInProgress) 120 else 450),
        label = "webScrollThumb",
    )
    val density = LocalDensity.current
    val viewportH = scrollState.viewportSize.coerceAtLeast(1)
    val totalH = (viewportH + scrollState.maxValue).coerceAtLeast(1)
    val thumbH = (viewportH.toFloat() * viewportH / totalH).coerceAtLeast(44f)
    val maxOffset = (viewportH - thumbH).coerceAtLeast(1f)
    val progress = scrollState.value.toFloat() / scrollState.maxValue.toFloat()
    val thumbY = (progress * maxOffset).toInt().coerceIn(0, maxOffset.toInt())

    Box(
        modifier = modifier
            .width(6.dp)
            .fillMaxHeight()
            .graphicsLayer { this.alpha = alpha },
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(0, thumbY) }
                .width(5.dp)
                .height(with(density) { thumbH.toDp() })
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant),
        )
    }
}

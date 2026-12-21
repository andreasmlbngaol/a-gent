package id.andreasmlbngaol.agent

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

class JVMPlatform : Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
}

actual fun getPlatform(): Platform = JVMPlatform()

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

private fun jvmConfigDir(): java.nio.file.Path {
    val base = System.getenv("XDG_CONFIG_HOME")
        ?.takeIf { it.isNotBlank() }
        ?.let { java.nio.file.Paths.get(it) }
        ?: java.nio.file.Paths.get(System.getProperty("user.home"), ".config")
    return base.resolve("antigravity-remote")
}

private fun readPrefFile(name: String): String? = try {
    val path = jvmConfigDir().resolve(name)
    if (java.nio.file.Files.exists(path)) java.nio.file.Files.readString(path).trim() else null
} catch (_: Throwable) {
    null
}

private fun writePrefFile(name: String, value: String) {
    try {
        val dir = jvmConfigDir()
        java.nio.file.Files.createDirectories(dir)
        java.nio.file.Files.writeString(dir.resolve(name), value)
    } catch (_: Throwable) {
        // Ignore preference write failure on read-only environments.
    }
}

actual fun loadThemeModePreference(): String? = readPrefFile("theme.txt")

actual fun saveThemeModePreference(value: String) = writePrefFile("theme.txt", value)

actual fun loadFontScalePreference(): String? = readPrefFile("font_scale.txt")

actual fun saveFontScalePreference(value: String) = writePrefFile("font_scale.txt", value)

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // Desktop has no hardware system back button.
}

@Composable
private fun themedScrollbarStyle(): ScrollbarStyle = ScrollbarStyle(
    minimalHeight = 28.dp,
    thickness = 6.dp,
    shape = CircleShape,
    hoverDurationMillis = 250,
    unhoverColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
    hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
)

@Composable
actual fun PlatformLazyVerticalScrollbar(listState: LazyListState, modifier: Modifier) {
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(listState),
        style = themedScrollbarStyle(),
        modifier = modifier,
    )
}

@Composable
actual fun PlatformVerticalScrollbar(scrollState: ScrollState, modifier: Modifier) {
    VerticalScrollbar(
        adapter = rememberScrollbarAdapter(scrollState),
        style = themedScrollbarStyle(),
        modifier = modifier,
    )
}

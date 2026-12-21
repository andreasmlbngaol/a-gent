package id.andreasmlbngaol.agent

import androidx.compose.runtime.Composable

/**
 * Serializable navigation snapshot synchronized with the browser URL hash on web targets.
 */
data class BrowserRoute(
    val isSettings: Boolean = false,
    val scrollToQuota: Boolean = false,
    val sessionId: String? = null,
)

fun formatBrowserHash(route: BrowserRoute): String = when {
    route.isSettings && route.scrollToQuota -> "#/settings/quota"
    route.isSettings -> "#/settings"
    !route.sessionId.isNullOrBlank() -> "#/chat/${percentEncodeUtf8(route.sessionId)}"
    else -> "#/chat"
}

fun parseBrowserHash(rawHash: String?): BrowserRoute {
    val cleaned = rawHash
        .orEmpty()
        .trim()
        .removePrefix("#")
        .removePrefix("/")
        .trimEnd('/')
    if (cleaned.isEmpty() || cleaned == "chat") {
        return BrowserRoute()
    }
    if (cleaned == "settings") {
        return BrowserRoute(isSettings = true)
    }
    if (cleaned == "settings/quota") {
        return BrowserRoute(isSettings = true, scrollToQuota = true)
    }
    if (cleaned.startsWith("chat/")) {
        val encodedId = cleaned.removePrefix("chat/").trim()
        val decodedId = percentDecodeUtf8(encodedId).takeIf { it.isNotBlank() }
        return BrowserRoute(sessionId = decodedId)
    }
    return BrowserRoute()
}

expect fun usesBrowserHistory(): Boolean

expect fun readInitialBrowserRoute(): BrowserRoute?

expect fun syncBrowserRoute(route: BrowserRoute, replace: Boolean = false)

expect fun popBrowserHistory(): Boolean

expect fun updateBrowserDocumentTitle(title: String)

@Composable
expect fun BrowserHistoryEffect(onRouteChanged: (BrowserRoute) -> Unit)

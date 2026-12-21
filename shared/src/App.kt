package id.andreasmlbngaol.agent

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import id.andreasmlbngaol.agent.data.repository.AgentRepository
import id.andreasmlbngaol.agent.data.storage.createSecureStore
import id.andreasmlbngaol.agent.ui.screens.ChatScreen
import id.andreasmlbngaol.agent.ui.screens.PairingScreen
import id.andreasmlbngaol.agent.ui.screens.SettingsScreen
import id.andreasmlbngaol.agent.ui.theme.AgentTheme
import id.andreasmlbngaol.agent.ui.theme.FontScalePreset
import id.andreasmlbngaol.agent.ui.theme.ThemeMode

private enum class AppRoute {
    CHAT,
    SETTINGS,
}

@Composable
@Preview
fun App() {
    val repository = remember { AgentRepository(createSecureStore()) }
    val state by repository.state.collectAsState()
    val hasBrowserHistory = remember { usesBrowserHistory() }
    val initialBrowserRoute = remember { if (hasBrowserHistory) readInitialBrowserRoute() else null }

    var route by remember {
        mutableStateOf(if (initialBrowserRoute?.isSettings == true) AppRoute.SETTINGS else AppRoute.CHAT)
    }
    var scrollSettingsToQuota by remember { mutableStateOf(initialBrowserRoute?.scrollToQuota == true) }
    var pendingDeepLinkSessionId by remember { mutableStateOf(initialBrowserRoute?.sessionId) }
    var hasSyncedBrowserOnce by remember { mutableStateOf(false) }

    var themeMode by remember { mutableStateOf(ThemeMode.fromName(loadThemeModePreference())) }
    var fontScalePreset by remember { mutableStateOf(FontScalePreset.fromName(loadFontScalePreference())) }
    val snackbarHostState = remember { SnackbarHostState() }

    val setThemeMode: (ThemeMode) -> Unit = { next ->
        themeMode = next
        saveThemeModePreference(next.name)
    }

    val setFontScalePreset: (FontScalePreset) -> Unit = { next ->
        fontScalePreset = next
        saveFontScalePreference(next.name)
    }

    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    if (!hasBrowserHistory) {
        PlatformBackHandler(enabled = state.isPaired && route == AppRoute.SETTINGS) {
            route = AppRoute.CHAT
            scrollSettingsToQuota = false
        }
    } else {
        BrowserHistoryEffect { next ->
            route = if (next.isSettings) AppRoute.SETTINGS else AppRoute.CHAT
            scrollSettingsToQuota = next.scrollToQuota
            if (next.isSettings) {
                repository.refreshDevices()
                if (next.scrollToQuota) {
                    repository.refreshUsageAndModels(forceRefresh = true)
                }
            } else if (!next.sessionId.isNullOrBlank()) {
                if (state.sessions.any { it.id == next.sessionId }) {
                    repository.selectSession(next.sessionId)
                    pendingDeepLinkSessionId = null
                } else {
                    pendingDeepLinkSessionId = next.sessionId
                }
            }
        }
    }

    // Apply deep-linked session ID once sessions load from the server.
    LaunchedEffect(state.sessions, pendingDeepLinkSessionId) {
        val targetId = pendingDeepLinkSessionId ?: return@LaunchedEffect
        if (state.sessions.isEmpty()) return@LaunchedEffect
        if (state.sessions.any { it.id == targetId }) {
            repository.selectSession(targetId)
        }
        pendingDeepLinkSessionId = null
    }

    // Refresh devices/usage when landing directly on #/settings or #/settings/quota in a browser.
    LaunchedEffect(state.isPaired) {
        if (hasBrowserHistory && state.isPaired && route == AppRoute.SETTINGS) {
            repository.refreshDevices()
            if (scrollSettingsToQuota) {
                repository.refreshUsageAndModels(forceRefresh = true)
            }
        }
    }

    // Synchronize active route/session into the browser URL hash and history stack.
    LaunchedEffect(hasBrowserHistory, state.isPaired, route, scrollSettingsToQuota, state.selectedSessionId, pendingDeepLinkSessionId) {
        if (!hasBrowserHistory) return@LaunchedEffect
        if (!state.isPaired) {
            hasSyncedBrowserOnce = false
            return@LaunchedEffect
        }
        if (pendingDeepLinkSessionId != null) return@LaunchedEffect
        val browserRoute = BrowserRoute(
            isSettings = route == AppRoute.SETTINGS,
            scrollToQuota = route == AppRoute.SETTINGS && scrollSettingsToQuota,
            sessionId = if (route == AppRoute.CHAT) state.selectedSessionId else null,
        )
        syncBrowserRoute(browserRoute, replace = !hasSyncedBrowserOnce)
        hasSyncedBrowserOnce = true
    }

    // Keep browser tab title informative.
    LaunchedEffect(hasBrowserHistory, state.isPaired, route, state.selectedSession?.title) {
        if (!hasBrowserHistory) return@LaunchedEffect
        val title = when {
            !state.isPaired -> "AGent"
            route == AppRoute.SETTINGS -> "Settings - AGent"
            !state.selectedSession?.title.isNullOrBlank() -> "${state.selectedSession!!.title} - AGent"
            else -> "AGent"
        }
        updateBrowserDocumentTitle(title)
    }

    LaunchedEffect(state.errorMessage, state.isPaired) {
        val err = state.errorMessage
        if (state.isPaired && !err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            repository.clearError()
        }
    }

    LaunchedEffect(state.infoMessage) {
        val info = state.infoMessage
        if (!info.isNullOrBlank()) {
            snackbarHostState.showSnackbar(info)
            repository.clearInfo()
        }
    }

    AgentTheme(darkTheme = useDarkTheme, fontScale = fontScalePreset.scale) {
        if (!state.isPaired) {
            PairingScreen(
                themeMode = themeMode,
                onToggleTheme = { setThemeMode(themeMode.next()) },
                isPairing = state.isPairing,
                errorMessage = state.errorMessage,
                onPair = { url, code, name, totp ->
                    repository.pair(url, code, name, totp)
                },
            )
        } else {
            // Zero outer contentWindowInsets so child Scaffolds/TopAppBars apply status bar padding only once.
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding().imePadding(),
                    )
                },
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    when (route) {
                        AppRoute.CHAT -> ChatScreen(
                            state = state,
                            themeMode = themeMode,
                            onToggleTheme = { setThemeMode(themeMode.next()) },
                            onSelectSession = repository::selectSession,
                            onNewSession = {
                                repository.createSessionAndOpen {
                                    route = AppRoute.CHAT
                                }
                            },
                            onDeleteSession = repository::deleteSession,
                            onOpenSettings = {
                                repository.refreshDevices()
                                scrollSettingsToQuota = false
                                route = AppRoute.SETTINGS
                            },
                            onOpenQuotaSettings = {
                                repository.refreshUsageAndModels(forceRefresh = true)
                                scrollSettingsToQuota = true
                                route = AppRoute.SETTINGS
                            },
                            onRefreshUsage = { repository.refreshUsageAndModels(forceRefresh = true) },
                            onSendMessage = repository::sendMessage,
                            onCancelRun = repository::cancelActiveRun,
                            onAddAttachment = repository::addAttachment,
                            onRemovePendingAttachment = repository::removePendingAttachment,
                            onAttachmentError = repository::showError,
                            onRequestThumbnail = repository::loadAttachmentThumbnail,
                            onUpdateSessionControls = { sid, mode, sandbox, um, model, ue, effort ->
                                repository.updateSessionControls(sid, mode, sandbox, um, model, ue, effort)
                            },
                        )

                        AppRoute.SETTINGS -> SettingsScreen(
                            state = state,
                            themeMode = themeMode,
                            fontScalePreset = fontScalePreset,
                            scrollToQuota = scrollSettingsToQuota,
                            onSelectTheme = setThemeMode,
                            onSelectFontScale = setFontScalePreset,
                            onBack = {
                                if (!popBrowserHistory()) {
                                    route = AppRoute.CHAT
                                    scrollSettingsToQuota = false
                                }
                            },
                            onSaveDefaultModel = repository::updateDefaultModelAndEffort,
                            onSaveSystemPrompt = repository::updateSystemPrompt,
                            onRefreshUsage = { repository.refreshUsageAndModels(forceRefresh = true) },
                            onRefreshDevices = repository::refreshDevices,
                            onRevokeDevice = repository::revokeDevice,
                            onLogout = {
                                route = AppRoute.CHAT
                                scrollSettingsToQuota = false
                                repository.logout()
                            },
                        )
                    }
                }
            }
        }
    }
}

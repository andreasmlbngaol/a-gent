package id.andreasmlbngaol.agent

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

expect fun currentEpochSeconds(): Long

expect fun loadThemeModePreference(): String?

expect fun saveThemeModePreference(value: String)

expect fun loadFontScalePreference(): String?

expect fun saveFontScalePreference(value: String)

@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)

@Composable
expect fun PlatformLazyVerticalScrollbar(listState: LazyListState, modifier: Modifier = Modifier)

@Composable
expect fun PlatformVerticalScrollbar(scrollState: ScrollState, modifier: Modifier = Modifier)

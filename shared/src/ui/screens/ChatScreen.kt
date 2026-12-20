package id.andreasmlbngaol.agent.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.andreasmlbngaol.agent.PlatformBackHandler
import id.andreasmlbngaol.agent.PlatformLazyVerticalScrollbar
import id.andreasmlbngaol.agent.data.model.AgentMode
import id.andreasmlbngaol.agent.data.model.EffortLevel
import id.andreasmlbngaol.agent.data.model.SessionRecord
import id.andreasmlbngaol.agent.data.model.defaultEffortForFamily
import id.andreasmlbngaol.agent.data.model.effortDisplayLabel
import id.andreasmlbngaol.agent.data.model.resolveFamilyAndEffort
import id.andreasmlbngaol.agent.data.model.resolveVariantModelId
import id.andreasmlbngaol.agent.data.net.ConnectionState
import id.andreasmlbngaol.agent.data.repository.AppUiState
import id.andreasmlbngaol.agent.ui.components.AgentBrandMark
import id.andreasmlbngaol.agent.ui.components.EffortSlider
import id.andreasmlbngaol.agent.ui.components.GroupedModelDropdown
import id.andreasmlbngaol.agent.ui.components.MessageBubble
import id.andreasmlbngaol.agent.ui.components.StreamingBubble
import id.andreasmlbngaol.agent.ui.components.ThemeToggleButton
import id.andreasmlbngaol.agent.ui.components.UsageQuotaPanel
import id.andreasmlbngaol.agent.ui.components.UsageTopBarSummary
import id.andreasmlbngaol.agent.ui.theme.AccentAmber
import id.andreasmlbngaol.agent.ui.theme.AccentEmerald
import id.andreasmlbngaol.agent.ui.theme.AccentRose
import id.andreasmlbngaol.agent.ui.theme.ThemeMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatScreen(
    state: AppUiState,
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onDeleteSession: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQuotaSettings: () -> Unit,
    onRefreshUsage: () -> Unit,
    onSendMessage: (String) -> Unit,
    onCancelRun: () -> Unit,
    onUpdateSessionControls: (
        sessionId: String,
        mode: AgentMode?,
        sandbox: Boolean?,
        updateModel: Boolean,
        model: String?,
        updateEffort: Boolean,
        effort: EffortLevel?,
    ) -> Unit,
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var railExpanded by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    var sessionToDelete by remember { mutableStateOf<SessionRecord?>(null) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        PlatformBackHandler(enabled = !isWide && drawerState.isOpen) {
            scope.launch { drawerState.close() }
        }

        val mainPane: @Composable () -> Unit = {
            ChatMainPane(
                state = state,
                showMenuButton = !isWide,
                onOpenMenu = { scope.launch { drawerState.open() } },
                onNewSession = onNewSession,
                onOpenQuotaSettings = onOpenQuotaSettings,
                onSendMessage = onSendMessage,
                onCancelRun = onCancelRun,
                onUpdateSessionControls = onUpdateSessionControls,
            )
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                DesktopCollapsibleRail(
                    state = state,
                    expanded = railExpanded,
                    themeMode = themeMode,
                    onToggleRail = { railExpanded = !railExpanded },
                    onToggleTheme = onToggleTheme,
                    onSelectSession = onSelectSession,
                    onNewSession = onNewSession,
                    onRequestDelete = { sessionToDelete = it },
                    onOpenSettings = onOpenSettings,
                    onRefreshUsage = onRefreshUsage,
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    mainPane()
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        modifier = Modifier.width(304.dp),
                        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        MobileDrawerContent(
                            state = state,
                            themeMode = themeMode,
                            onToggleTheme = onToggleTheme,
                            onSelectSession = { id ->
                                onSelectSession(id)
                                scope.launch { drawerState.close() }
                            },
                            onNewSession = {
                                scope.launch { drawerState.close() }
                                onNewSession()
                            },
                            onRequestDelete = { sessionToDelete = it },
                            onOpenSettings = {
                                scope.launch { drawerState.close() }
                                onOpenSettings()
                            },
                            onRefreshUsage = onRefreshUsage,
                        )
                    }
                },
            ) {
                mainPane()
            }
        }
    }

    sessionToDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete session?", style = MaterialTheme.typography.headlineSmallEmphasized) },
            text = { Text("Delete '${session.title}' and its message history from the server?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSession(session.id)
                        sessionToDelete = null
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { sessionToDelete = null },
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Cancel") }
            },
        )
    }
}

private fun isSessionRunning(state: AppUiState, session: SessionRecord): Boolean =
    session.activeRunId != null || (state.activeRunSessionId == session.id && state.activeRunId != null)

/**
 * Rounded tonal section container used inside the Desktop rail and mobile drawer so each
 * functional group reads as a distinct section instead of being split by line dividers.
 */
@Composable
private fun NavSectionCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            horizontalAlignment = horizontalAlignment,
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

/**
 * Custom M3 Expressive collapsible rail built on [Surface] with distinct rounded section cards.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DesktopCollapsibleRail(
    state: AppUiState,
    expanded: Boolean,
    themeMode: ThemeMode,
    onToggleRail: () -> Unit,
    onToggleTheme: () -> Unit,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onRequestDelete: (SessionRecord) -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshUsage: () -> Unit,
) {
    val railWidth by animateDpAsState(
        targetValue = if (expanded) 280.dp else 74.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "railWidth",
    )
    val listState = rememberLazyListState()

    Surface(
        modifier = Modifier.width(railWidth).fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = if (expanded) 10.dp else 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = if (expanded) Alignment.Start else Alignment.CenterHorizontally,
        ) {
            if (expanded) {
                // Header + New Session section card
                NavSectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AgentBrandMark(size = 34.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AGent",
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            ConnectionBadge(state.connectionState)
                        }
                        IconButton(
                            onClick = onToggleRail,
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.MenuOpen, contentDescription = "Collapse navigation")
                        }
                    }
                    Button(
                        onClick = onNewSession,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("New Session", style = MaterialTheme.typography.labelLargeEmphasized, maxLines = 1)
                    }
                }

                // History section card (scrollable)
                NavSectionCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 10.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "HISTORY",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (state.sessions.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No sessions yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                items(state.sessions, key = { it.id }) { session ->
                                    SessionListRow(
                                        session = session,
                                        selected = session.id == state.selectedSessionId,
                                        running = isSessionRunning(state, session),
                                        onClick = { onSelectSession(session.id) },
                                        onDelete = { onRequestDelete(session) },
                                    )
                                }
                            }
                            PlatformLazyVerticalScrollbar(
                                listState = listState,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight(),
                            )
                        }
                    }
                }

                // Quota section card
                NavSectionCard {
                    UsageQuotaPanel(
                        usage = state.usage,
                        compact = true,
                        onRefresh = onRefreshUsage,
                    )
                }

                // Footer actions card (Settings + Theme toggle)
                NavSectionCard(contentPadding = PaddingValues(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onOpenSettings,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).height(44.dp),
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Settings", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                        ThemeToggleButton(themeMode = themeMode, onToggle = onToggleTheme)
                    }
                }
            } else {
                // Collapsed top actions card
                NavSectionCard(
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onToggleRail,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Expand navigation")
                    }
                    AgentBrandMark(size = 34.dp)
                    FilledIconButton(
                        onClick = onNewSession,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New Session")
                    }
                }

                // Collapsed History section card
                NavSectionCard(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (state.sessions.isNotEmpty()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            items(state.sessions, key = { it.id }) { session ->
                                CollapsedSessionButton(
                                    selected = session.id == state.selectedSessionId,
                                    running = isSessionRunning(state, session),
                                    title = session.title,
                                    onClick = { onSelectSession(session.id) },
                                )
                            }
                        }
                    }
                }

                // Collapsed bottom actions card
                NavSectionCard(
                    contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeToggleButton(themeMode = themeMode, onToggle = onToggleTheme)
                    FilledTonalIconButton(
                        onClick = onOpenSettings,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CollapsedSessionButton(
    selected: Boolean,
    running: Boolean,
    title: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(42.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = when {
            selected -> MaterialTheme.colorScheme.primaryContainer
            running -> MaterialTheme.colorScheme.secondaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (running) {
                LoadingIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                val initial = title.trim().firstOrNull()?.uppercase() ?: "A"
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

/**
 * Mobile drawer arranged for one-handed reachability: glanceable Header and Quota cards at top,
 * scrollable History card in the middle-lower area, and primary actions (New Session, Settings,
 * Theme toggle) anchored together in the bottom thumb zone.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MobileDrawerContent(
    state: AppUiState,
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    onSelectSession: (String) -> Unit,
    onNewSession: () -> Unit,
    onRequestDelete: (SessionRecord) -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshUsage: () -> Unit,
) {
    val listState = rememberLazyListState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Glanceable Header card
        NavSectionCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AgentBrandMark(size = 36.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AGent",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ConnectionBadge(state.connectionState)
                }
            }
        }

        // Glanceable Quota Limits card (kept compact at top since it is read-only info)
        NavSectionCard {
            UsageQuotaPanel(
                usage = state.usage,
                compact = true,
                onRefresh = onRefreshUsage,
            )
        }

        // Scrollable History card filling middle toward thumb zone
        NavSectionCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 10.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "HISTORY",
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            if (state.sessions.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No sessions yet.\nTap New Session below to start.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(state.sessions, key = { it.id }) { session ->
                            SessionListRow(
                                session = session,
                                selected = session.id == state.selectedSessionId,
                                running = isSessionRunning(state, session),
                                onClick = { onSelectSession(session.id) },
                                onDelete = { onRequestDelete(session) },
                            )
                        }
                    }
                    PlatformLazyVerticalScrollbar(
                        listState = listState,
                        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    )
                }
            }
        }

        // Thumb-zone actions card: New Session + Settings + Theme toggle (matching Desktop rail)
        NavSectionCard(
            contentPadding = PaddingValues(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onNewSession,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("New Session", style = MaterialTheme.typography.labelLargeEmphasized)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onOpenSettings,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).height(44.dp),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Settings", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                ThemeToggleButton(themeMode = themeMode, onToggle = onToggleTheme)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SessionListRow(
    session: SessionRecord,
    selected: Boolean,
    running: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = when {
            selected -> MaterialTheme.colorScheme.primaryContainer
            running -> MaterialTheme.colorScheme.secondaryContainer
            else -> androidx.compose.ui.graphics.Color.Transparent
        },
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (running) {
                LoadingIndicator(
                    modifier = Modifier.size(18.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = session.title,
                    style = if (selected || running) {
                        MaterialTheme.typography.labelLargeEmphasized
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = when {
                        selected -> MaterialTheme.colorScheme.onPrimaryContainer
                        running -> MaterialTheme.colorScheme.onSecondaryContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (running) {
                    Text(
                        text = "Running…",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }
            FilledTonalIconButton(
                onClick = onDelete,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ),
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete session",
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChatMainPane(
    state: AppUiState,
    showMenuButton: Boolean,
    onOpenMenu: () -> Unit,
    onNewSession: () -> Unit,
    onOpenQuotaSettings: () -> Unit,
    onSendMessage: (String) -> Unit,
    onCancelRun: () -> Unit,
    onUpdateSessionControls: (
        sessionId: String,
        mode: AgentMode?,
        sandbox: Boolean?,
        updateModel: Boolean,
        model: String?,
        updateEffort: Boolean,
        effort: EffortLevel?,
    ) -> Unit,
) {
    val session = state.selectedSession
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var prompt by remember { mutableStateOf("") }
    val activeStream = state.streaming?.takeIf { it.sessionId == session?.id }
    val isBusy = state.activeRunId != null
    val totalListItems = state.messages.size + (if (activeStream != null) 1 else 0) + 1
    val showScrollToBottom by remember {
        derivedStateOf { listState.canScrollForward }
    }
    // Only clear composer focus on manual user scroll so streaming auto-scroll doesn't dismiss the keyboard.
    val clearFocusOnUserScroll = remember(focusManager) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    focusManager.clearFocus()
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(state.messages.size, activeStream?.text?.length, activeStream?.tools?.size) {
        if (state.messages.isNotEmpty() || activeStream != null) {
            listState.animateScrollToItem(totalListItems - 1)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                navigationIcon = {
                    if (showMenuButton) {
                        IconButton(
                            onClick = onOpenMenu,
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(Icons.Rounded.Menu, contentDescription = "Sessions")
                        }
                    }
                },
                title = {
                    Text(
                        text = session?.title ?: "AGent",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                actions = {
                    UsageTopBarSummary(
                        usage = state.usage,
                        activeModelId = session?.model ?: state.serverSettings.defaultModel,
                        onClick = onOpenQuotaSettings,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                },
            )
        },
        bottomBar = {
            if (session != null) {
                ComposerBar(
                    session = session,
                    state = state,
                    prompt = prompt,
                    isBusy = isBusy,
                    horizontalPadding = if (showMenuButton) 12.dp else 28.dp,
                    onPromptChange = { prompt = it },
                    onSend = {
                        val toSend = prompt
                        prompt = ""
                        onSendMessage(toSend)
                    },
                    onCancel = onCancelRun,
                    onUpdateControls = { mode, sandbox, updateModel, model, updateEffort, effort ->
                        onUpdateSessionControls(
                            session.id,
                            mode,
                            sandbox,
                            updateModel,
                            model,
                            updateEffort,
                            effort,
                        )
                    },
                )
            }
        },
    ) { padding ->
        if (session == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AgentBrandMark(size = 72.dp)
                    Text(
                        text = "Start a session",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                    Button(
                        onClick = onNewSession,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(52.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("New Session", style = MaterialTheme.typography.labelLargeEmphasized)
                    }
                }
            }
        } else if (state.messages.isEmpty() && activeStream == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AgentBrandMark(
                        size = 56.dp,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "Ready",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                    Text(
                        text = "Send a message to start",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(clearFocusOnUserScroll),
                    contentPadding = PaddingValues(
                        start = if (showMenuButton) 16.dp else 32.dp,
                        end = if (showMenuButton) 16.dp else 36.dp,
                        top = 16.dp,
                        bottom = 16.dp,
                    ),
                ) {
                    itemsIndexed(state.messages, key = { _, it -> it.id }) { idx, msg ->
                        val isToolOnly = msg.role != "user" &&
                            msg.content.isBlank() &&
                            msg.toolEvents.isNotEmpty() &&
                            msg.deniedActions.isEmpty()
                        val nextMsg = state.messages.getOrNull(idx + 1)
                        val hasNextAssistant = (nextMsg != null && nextMsg.role != "user") ||
                            (nextMsg == null && activeStream != null)
                        val bottomGap = when {
                            isToolOnly && hasNextAssistant -> 4.dp
                            isToolOnly -> 12.dp
                            nextMsg == null && activeStream == null -> 0.dp
                            else -> 20.dp
                        }
                        MessageBubble(
                            message = msg,
                            modifier = Modifier.padding(bottom = bottomGap),
                        )
                    }
                    if (activeStream != null) {
                        item(key = "streaming-${activeStream.runId}") {
                            StreamingBubble(activeStream)
                        }
                    }
                    item(key = "bottom-anchor") {
                        Spacer(Modifier.height(1.dp))
                    }
                }
                PlatformLazyVerticalScrollbar(
                    listState = listState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(end = 4.dp, top = 6.dp, bottom = 6.dp),
                )
                AnimatedVisibility(
                    visible = showScrollToBottom,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            scope.launch {
                                val targetLast = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                listState.animateScrollToItem(targetLast)
                                // Wait across a few frames so late Markdown layout expansion still settles at the absolute bottom.
                                var cleanFrames = 0
                                var totalFrames = 0
                                while (cleanFrames < 4 && totalFrames < 24) {
                                    withFrameNanos { }
                                    if (listState.canScrollForward) {
                                        cleanFrames = 0
                                        val lastIdx = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                        listState.scrollToItem(lastIdx)
                                        val step = listState.layoutInfo.viewportSize.height.toFloat().coerceAtLeast(400f)
                                        listState.scrollBy(step)
                                    } else {
                                        cleanFrames++
                                    }
                                    totalFrames++
                                }
                            }
                        },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 3.dp,
                            pressedElevation = 6.dp,
                        ),
                    ) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Scroll to bottom",
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ComposerBar(
    session: SessionRecord,
    state: AppUiState,
    prompt: String,
    isBusy: Boolean,
    horizontalPadding: Dp,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onCancel: () -> Unit,
    onUpdateControls: (
        mode: AgentMode?,
        sandbox: Boolean?,
        updateModel: Boolean,
        model: String?,
        updateEffort: Boolean,
        effort: EffortLevel?,
    ) -> Unit,
) {
    var modelMenuOpen by remember { mutableStateOf(false) }
    var effortSliderOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Always resolve to an explicit real model family (no "CLI default" option).
                val (resolvedFamily, resolvedEffort) = resolveFamilyAndEffort(
                    session.model ?: state.serverSettings.defaultModel,
                    state.modelFamilies,
                )
                val selectedFamily = resolvedFamily ?: state.modelFamilies.firstOrNull()
                val currentEffortKey = resolvedEffort
                    ?: selectedFamily?.let { defaultEffortForFamily(it, session.effort?.wireValue) }
                val availableEfforts = selectedFamily?.efforts.orEmpty()

                if (state.modelFamilies.isNotEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                SuggestionChip(
                                    onClick = { modelMenuOpen = true },
                                    shape = CircleShape,
                                    label = {
                                        Text(
                                            text = selectedFamily?.label ?: "Select model",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                                GroupedModelDropdown(
                                    expanded = modelMenuOpen,
                                    families = state.modelFamilies,
                                    selectedFamily = selectedFamily,
                                    onDismiss = { modelMenuOpen = false },
                                    onSelect = { fam ->
                                        modelMenuOpen = false
                                        val nextEffort = defaultEffortForFamily(fam, currentEffortKey)
                                        val variantId = resolveVariantModelId(fam, nextEffort)
                                        onUpdateControls(null, null, true, variantId, true, null)
                                    },
                                )
                            }

                            if (availableEfforts.isNotEmpty() && selectedFamily != null) {
                                Box {
                                    SuggestionChip(
                                        onClick = { effortSliderOpen = true },
                                        shape = CircleShape,
                                        label = {
                                            val efLabel = currentEffortKey?.let(::effortDisplayLabel)
                                                ?: effortDisplayLabel(availableEfforts.first())
                                            Text("Effort: $efLabel", style = MaterialTheme.typography.labelMedium)
                                        },
                                    )
                                    DropdownMenu(
                                        expanded = effortSliderOpen,
                                        onDismissRequest = { effortSliderOpen = false },
                                        shape = MaterialTheme.shapes.extraLarge,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    ) {
                                        EffortSlider(
                                            efforts = availableEfforts,
                                            selectedEffort = currentEffortKey,
                                            onEffortSelected = { efKey ->
                                                val variantId = resolveVariantModelId(selectedFamily, efKey)
                                                onUpdateControls(null, null, true, variantId, true, null)
                                            },
                                            modifier = Modifier
                                                .width(280.dp)
                                                .padding(horizontal = 18.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = onPromptChange,
                        placeholder = { Text("Message AGent…") },
                        maxLines = 5,
                        shape = RoundedCornerShape(20.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (prompt.isNotBlank() && !isBusy && !state.isSending) {
                                    onSend()
                                }
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown &&
                                    (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                                    !event.isShiftPressed
                                ) {
                                    if (prompt.isNotBlank() && !isBusy && !state.isSending) {
                                        onSend()
                                    }
                                    true
                                } else {
                                    false
                                }
                            },
                    )

                    if (isBusy) {
                        FilledIconButton(
                            onClick = onCancel,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = "Stop run")
                        }
                    } else {
                        FilledIconButton(
                            onClick = onSend,
                            shapes = IconButtonDefaults.shapes(),
                            enabled = prompt.isNotBlank() && !state.isSending,
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionBadge(connectionState: ConnectionState) {
    val (color, label) = when (connectionState) {
        ConnectionState.CONNECTED -> AccentEmerald to "Connected"
        ConnectionState.CONNECTING -> AccentAmber to "Connecting…"
        ConnectionState.RECONNECTING -> AccentAmber to "Reconnecting…"
        ConnectionState.OFFLINE -> AccentRose to "Offline"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

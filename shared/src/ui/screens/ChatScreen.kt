package id.andreasmlbngaol.agent.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.andreasmlbngaol.agent.PickedAttachment
import id.andreasmlbngaol.agent.PlatformBackHandler
import id.andreasmlbngaol.agent.PlatformLazyVerticalScrollbar
import id.andreasmlbngaol.agent.data.model.AgentMode
import id.andreasmlbngaol.agent.data.model.AttachmentRecord
import id.andreasmlbngaol.agent.data.model.EffortLevel
import id.andreasmlbngaol.agent.data.model.ModelFamily
import id.andreasmlbngaol.agent.data.model.SessionRecord
import id.andreasmlbngaol.agent.data.model.defaultEffortForFamily
import id.andreasmlbngaol.agent.data.model.resolveFamilyAndEffort
import id.andreasmlbngaol.agent.data.model.resolveVariantModelId
import id.andreasmlbngaol.agent.data.net.ConnectionState
import id.andreasmlbngaol.agent.data.repository.AppUiState
import id.andreasmlbngaol.agent.data.repository.PendingAttachment
import id.andreasmlbngaol.agent.decodeImageBitmap
import id.andreasmlbngaol.agent.formatFileSize
import id.andreasmlbngaol.agent.rememberAttachmentPicker
import id.andreasmlbngaol.agent.ui.components.AgentBrandMark
import id.andreasmlbngaol.agent.ui.components.EffortSlider
import id.andreasmlbngaol.agent.ui.components.MessageBubble
import id.andreasmlbngaol.agent.ui.components.StreamingBubble
import id.andreasmlbngaol.agent.ui.components.ThemeToggleButton
import id.andreasmlbngaol.agent.ui.components.UsageQuotaPanel
import id.andreasmlbngaol.agent.ui.components.UsageTopBarSummary
import id.andreasmlbngaol.agent.ui.components.groupModelFamilies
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
    onAddAttachment: (PickedAttachment) -> Unit,
    onRemovePendingAttachment: (String) -> Unit,
    onAttachmentError: (String) -> Unit,
    onRequestThumbnail: (String, AttachmentRecord) -> Unit,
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
                onAddAttachment = onAddAttachment,
                onRemovePendingAttachment = onRemovePendingAttachment,
                onAttachmentError = onAttachmentError,
                onRequestThumbnail = onRequestThumbnail,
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
    onAddAttachment: (PickedAttachment) -> Unit,
    onRemovePendingAttachment: (String) -> Unit,
    onAttachmentError: (String) -> Unit,
    onRequestThumbnail: (String, AttachmentRecord) -> Unit,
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
                    isWide = !showMenuButton,
                    horizontalPadding = if (showMenuButton) 12.dp else 28.dp,
                    onPromptChange = { prompt = it },
                    onSend = {
                        val toSend = prompt
                        prompt = ""
                        onSendMessage(toSend)
                    },
                    onCancel = onCancelRun,
                    onAddAttachment = onAddAttachment,
                    onRemovePendingAttachment = onRemovePendingAttachment,
                    onAttachmentError = onAttachmentError,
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
                            attachmentThumbnails = state.attachmentThumbnails,
                            onRequestThumbnail = { att -> onRequestThumbnail(session.id, att) },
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ComposerBar(
    session: SessionRecord,
    state: AppUiState,
    prompt: String,
    isBusy: Boolean,
    isWide: Boolean,
    horizontalPadding: Dp,
    onPromptChange: (String) -> Unit,
    onSend: () -> Unit,
    onCancel: () -> Unit,
    onAddAttachment: (PickedAttachment) -> Unit,
    onRemovePendingAttachment: (String) -> Unit,
    onAttachmentError: (String) -> Unit,
    onUpdateControls: (
        mode: AgentMode?,
        sandbox: Boolean?,
        updateModel: Boolean,
        model: String?,
        updateEffort: Boolean,
        effort: EffortLevel?,
    ) -> Unit,
) {
    var optionsMenuOpen by remember { mutableStateOf(false) }
    var modelListExpanded by remember { mutableStateOf(false) }
    val picker = rememberAttachmentPicker(
        onPicked = onAddAttachment,
        onError = onAttachmentError,
    )
    val hasUploadingAttachments = state.pendingAttachments.any { it.isUploading }
    val hasReadyAttachments = state.pendingAttachments.any { it.uploaded != null && it.error == null }
    val canSend = (prompt.isNotBlank() || hasReadyAttachments) &&
        !hasUploadingAttachments &&
        !isBusy &&
        !state.isSending

    // Always resolve to an explicit real model family (no "CLI default" option).
    val (resolvedFamily, resolvedEffort) = resolveFamilyAndEffort(
        session.model ?: state.serverSettings.defaultModel,
        state.modelFamilies,
    )
    val selectedFamily = resolvedFamily ?: state.modelFamilies.firstOrNull()
    val currentEffortKey = resolvedEffort
        ?: selectedFamily?.let { defaultEffortForFamily(it, session.effort?.wireValue) }
    val availableEfforts = selectedFamily?.efforts.orEmpty()

    val dismissOptions: () -> Unit = {
        optionsMenuOpen = false
        modelListExpanded = false
    }

    val optionsContent: @Composable () -> Unit = {
        ComposerOptionsContent(
            isBusy = isBusy,
            supportsCamera = picker.supportsCamera,
            modelFamilies = state.modelFamilies,
            selectedFamily = selectedFamily,
            availableEfforts = availableEfforts,
            currentEffortKey = currentEffortKey,
            modelListExpanded = modelListExpanded,
            cardColor = if (isWide) {
                MaterialTheme.colorScheme.surfaceContainerLow
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            },
            onToggleModelList = { modelListExpanded = !modelListExpanded },
            onPickCamera = {
                dismissOptions()
                picker.capturePhoto()
            },
            onPickImage = {
                dismissOptions()
                picker.pickImage()
            },
            onPickFile = {
                dismissOptions()
                picker.pickFile()
            },
            onSelectFamily = { fam ->
                modelListExpanded = false
                val nextEffort = defaultEffortForFamily(fam, currentEffortKey)
                val variantId = resolveVariantModelId(fam, nextEffort)
                onUpdateControls(null, null, true, variantId, true, null)
            },
            onSelectEffort = { efKey ->
                if (selectedFamily != null) {
                    val variantId = resolveVariantModelId(selectedFamily, efKey)
                    onUpdateControls(null, null, true, variantId, true, null)
                }
            },
        )
    }

    if (!isWide && optionsMenuOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = dismissOptions,
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 18.dp),
            ) {
                optionsContent()
            }
        }
    }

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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (state.pendingAttachments.isNotEmpty()) {
                    PendingAttachmentsStrip(
                        items = state.pendingAttachments,
                        onRemove = onRemovePendingAttachment,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box {
                        FilledTonalIconButton(
                            onClick = { optionsMenuOpen = !optionsMenuOpen },
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = "Attachments and model options",
                            )
                        }
                        if (isWide) {
                            DropdownMenu(
                                expanded = optionsMenuOpen,
                                onDismissRequest = dismissOptions,
                                shape = MaterialTheme.shapes.extraLarge,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.width(316.dp),
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                    optionsContent()
                                }
                            }
                        }
                    }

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
                                if (canSend) {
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
                                    if (canSend) {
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
                            enabled = canSend,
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ComposerOptionsContent(
    isBusy: Boolean,
    supportsCamera: Boolean,
    modelFamilies: List<ModelFamily>,
    selectedFamily: ModelFamily?,
    availableEfforts: List<String>,
    currentEffortKey: String?,
    modelListExpanded: Boolean,
    cardColor: Color,
    onToggleModelList: () -> Unit,
    onPickCamera: () -> Unit,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onSelectFamily: (ModelFamily) -> Unit,
    onSelectEffort: (String) -> Unit,
) {
    val grouped = remember(modelFamilies) { groupModelFamilies(modelFamilies) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (modelListExpanded) 180f else 0f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "modelChevron",
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Attachments quick action row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (supportsCamera) {
                ComposerAttachAction(
                    icon = Icons.Rounded.PhotoCamera,
                    label = "Camera",
                    enabled = !isBusy,
                    containerColor = cardColor,
                    onClick = onPickCamera,
                    modifier = Modifier.weight(1f),
                )
            }
            ComposerAttachAction(
                icon = Icons.Rounded.Image,
                label = "Image",
                enabled = !isBusy,
                containerColor = cardColor,
                onClick = onPickImage,
                modifier = Modifier.weight(1f),
            )
            ComposerAttachAction(
                icon = Icons.Rounded.Description,
                label = "File",
                enabled = !isBusy,
                containerColor = cardColor,
                onClick = onPickFile,
                modifier = Modifier.weight(1f),
            )
        }

        // Expandable inline model selector with distinct trigger button and separate list tray
        if (modelFamilies.isNotEmpty()) {
            val triggerColor = if (modelListExpanded) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            } else {
                cardColor
            }
            val listTrayColor = if (cardColor == MaterialTheme.colorScheme.surfaceContainerLowest) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = triggerColor,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (modelListExpanded) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        },
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = onToggleModelList)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = if (modelListExpanded) "SELECT MODEL" else "MODEL",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = if (modelListExpanded) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                text = selectedFamily?.label ?: "Select model",
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (modelListExpanded) "Collapse models" else "Expand models",
                            tint = if (modelListExpanded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp).rotate(chevronRotation),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = modelListExpanded,
                    enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(),
                    exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = listTrayColor,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            grouped.forEach { (groupTitle, items) ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = groupTitle.uppercase(),
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                    )
                                    items.forEach { fam ->
                                        val isSelected = fam.id == selectedFamily?.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(MaterialTheme.shapes.medium)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                    else Color.Transparent,
                                                )
                                                .clickable { onSelectFamily(fam) }
                                                .padding(horizontal = 10.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = fam.label,
                                                style = if (isSelected) {
                                                    MaterialTheme.typography.labelLargeEmphasized
                                                } else {
                                                    MaterialTheme.typography.bodyMedium
                                                },
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Inline reasoning effort slider
        if (availableEfforts.isNotEmpty() && selectedFamily != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = cardColor,
            ) {
                EffortSlider(
                    efforts = availableEfforts,
                    selectedEffort = currentEffortKey,
                    onEffortSelected = onSelectEffort,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ComposerAttachAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentAlpha = if (enabled) 1f else 0.4f
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PendingAttachmentsStrip(
    items: List<PendingAttachment>,
    onRemove: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val isImage = item.mimeType.startsWith("image/")
            val bitmap = item.previewBytes?.let { decodeImageBitmap(it) }
            val containerColor = if (item.error != null) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = containerColor,
            ) {
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isImage && bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = item.filename,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = when {
                                    item.error != null -> Icons.Rounded.ErrorOutline
                                    isImage -> Icons.Rounded.Image
                                    else -> Icons.Rounded.Description
                                },
                                contentDescription = null,
                                tint = if (item.error != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.widthIn(max = 150.dp)) {
                        Text(
                            text = item.filename,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                item.error != null -> "Failed"
                                item.isUploading -> "Uploading…"
                                else -> formatFileSize(item.sizeBytes)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.error != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (item.isUploading) {
                        LoadingIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(
                        onClick = { onRemove(item.localId) },
                        modifier = Modifier.size(26.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Remove attachment",
                            modifier = Modifier.size(15.dp),
                        )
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

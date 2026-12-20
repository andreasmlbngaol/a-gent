package id.andreasmlbngaol.agent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import id.andreasmlbngaol.agent.PlatformVerticalScrollbar
import id.andreasmlbngaol.agent.data.model.DeviceRecord
import id.andreasmlbngaol.agent.data.model.EffortLevel
import id.andreasmlbngaol.agent.data.model.defaultEffortForFamily
import id.andreasmlbngaol.agent.data.model.resolveFamilyAndEffort
import id.andreasmlbngaol.agent.data.model.resolveVariantModelId
import id.andreasmlbngaol.agent.data.repository.AppUiState
import id.andreasmlbngaol.agent.ui.components.ConnectedFontScaleGroup
import id.andreasmlbngaol.agent.ui.components.ConnectedThemeGroup
import id.andreasmlbngaol.agent.ui.components.EffortSlider
import id.andreasmlbngaol.agent.ui.components.GroupedModelDropdown
import id.andreasmlbngaol.agent.ui.components.UsageQuotaPanel
import id.andreasmlbngaol.agent.ui.theme.AccentEmerald
import id.andreasmlbngaol.agent.ui.theme.AccentRose
import id.andreasmlbngaol.agent.ui.theme.FontScalePreset
import id.andreasmlbngaol.agent.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    state: AppUiState,
    themeMode: ThemeMode,
    fontScalePreset: FontScalePreset,
    scrollToQuota: Boolean,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectFontScale: (FontScalePreset) -> Unit,
    onBack: () -> Unit,
    onSaveDefaultModel: (String?, EffortLevel?) -> Unit,
    onSaveSystemPrompt: (String?) -> Unit,
    onRefreshUsage: () -> Unit,
    onRefreshDevices: () -> Unit,
    onRevokeDevice: (String) -> Unit,
    onLogout: () -> Unit,
) {
    val srv = state.serverSettings
    val initialResolved = remember(srv.defaultModel, state.modelFamilies) {
        val (fam, ef) = resolveFamilyAndEffort(srv.defaultModel, state.modelFamilies)
        val effectiveFamily = fam ?: state.modelFamilies.firstOrNull()
        val effectiveEffort = ef ?: effectiveFamily?.let { defaultEffortForFamily(it, srv.defaultEffort?.wireValue) }
        effectiveFamily to effectiveEffort
    }
    var defaultFamily by remember(initialResolved) { mutableStateOf(initialResolved.first) }
    var defaultEffortKey by remember(initialResolved) { mutableStateOf(initialResolved.second) }
    var modelMenuOpen by remember { mutableStateOf(false) }

    var isEditingInstructions by remember { mutableStateOf(false) }
    var draftInstructions by remember(srv.systemPrompt) { mutableStateOf(srv.systemPrompt.orEmpty()) }

    var deviceToRevoke by remember { mutableStateOf<DeviceRecord?>(null) }

    val availableEfforts = defaultFamily?.efforts.orEmpty()
    val pendingModelId = resolveVariantModelId(defaultFamily, defaultEffortKey)
    val modelDirty = pendingModelId != null && pendingModelId != srv.defaultModel

    val scrollState = rememberScrollState()
    var quotaYOffset by remember { mutableStateOf<Int?>(null) }
    var innerColumnHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            val isWide = maxWidth >= 820.dp
            val viewportHeightPx = constraints.maxHeight
            val verticalPadPx = with(density) { 12.dp.roundToPx() }
            // Ensure enough scroll slack when jumped from the top-bar quota pill so Quota & Usage
            // can reach the top edge of the viewport even on tall phone screens.
            val bottomSlackDp = if (!isWide && scrollToQuota && quotaYOffset != null && innerColumnHeightPx > 0) {
                val contentFromQuota = (innerColumnHeightPx - quotaYOffset!!).coerceAtLeast(0) + verticalPadPx
                val missingPx = (viewportHeightPx - contentFromQuota).coerceAtLeast(0)
                with(density) { missingPx.toDp() }
            } else {
                0.dp
            }

            // Key only on (scrollToQuota, isWide) so minor layout shifts never cancel the scroll animation.
            LaunchedEffect(scrollToQuota, isWide) {
                if (!scrollToQuota || isWide) return@LaunchedEffect
                snapshotFlow { quotaYOffset to innerColumnHeightPx }
                    .first { (y, h) -> y != null && h > 0 }
                // Wait two frames so bottomSlackDp and scrollState.maxValue are laid out.
                withFrameNanos { }
                withFrameNanos { }
                val targetY = quotaYOffset ?: return@LaunchedEffect
                scrollState.animateScrollTo(targetY.coerceAtMost(scrollState.maxValue))
            }

            val appearanceCard: @Composable () -> Unit = {
                SettingsSection(title = "Appearance") {
                    Text(
                        text = "Theme",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ConnectedThemeGroup(selected = themeMode, onSelect = onSelectTheme)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Font Size",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ConnectedFontScaleGroup(selected = fontScalePreset, onSelect = onSelectFontScale)
                }
            }

            val defaultsCard: @Composable () -> Unit = {
                SettingsSection(
                    title = "Default Model",
                    trailing = {
                        FilledIconButton(
                            onClick = { onSaveDefaultModel(pendingModelId, null) },
                            shapes = IconButtonDefaults.shapes(),
                            enabled = modelDirty && !state.isSavingSettings,
                            modifier = Modifier.size(40.dp),
                        ) {
                            if (state.isSavingSettings && modelDirty) {
                                LoadingIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(Icons.Rounded.Save, contentDescription = "Save default model")
                            }
                        }
                    },
                ) {
                    if (state.modelFamilies.isEmpty()) {
                        Text(
                            text = "Loading available models…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = defaultFamily?.label ?: state.modelFamilies.first().label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Model") },
                                shape = MaterialTheme.shapes.large,
                                trailingIcon = {
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable { modelMenuOpen = true },
                            )
                            GroupedModelDropdown(
                                expanded = modelMenuOpen,
                                families = state.modelFamilies,
                                selectedFamily = defaultFamily ?: state.modelFamilies.first(),
                                onDismiss = { modelMenuOpen = false },
                                onSelect = { fam ->
                                    defaultFamily = fam
                                    defaultEffortKey = defaultEffortForFamily(fam, defaultEffortKey)
                                    modelMenuOpen = false
                                },
                            )
                        }

                        if (availableEfforts.isNotEmpty()) {
                            EffortSlider(
                                efforts = availableEfforts,
                                selectedEffort = defaultEffortKey,
                                onEffortSelected = { defaultEffortKey = it },
                            )
                        }
                    }
                }
            }

            val instructionsCard: @Composable () -> Unit = {
                SettingsSection(
                    title = "System Instructions",
                    trailing = {
                        AnimatedContent(
                            targetState = isEditingInstructions,
                            label = "instructionsActions",
                        ) { editing ->
                            if (editing) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalIconButton(
                                        onClick = {
                                            draftInstructions = srv.systemPrompt.orEmpty()
                                            isEditingInstructions = false
                                        },
                                        shapes = IconButtonDefaults.shapes(),
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Cancel editing")
                                    }
                                    FilledIconButton(
                                        onClick = {
                                            onSaveSystemPrompt(draftInstructions.trim().takeIf { it.isNotEmpty() })
                                            isEditingInstructions = false
                                        },
                                        shapes = IconButtonDefaults.shapes(),
                                        enabled = !state.isSavingSettings,
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Save instructions")
                                    }
                                }
                            } else {
                                FilledTonalIconButton(
                                    onClick = {
                                        draftInstructions = srv.systemPrompt.orEmpty()
                                        isEditingInstructions = true
                                    },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit instructions")
                                }
                            }
                        }
                    },
                ) {
                    if (isEditingInstructions) {
                        OutlinedTextField(
                            value = draftInstructions,
                            onValueChange = { draftInstructions = it },
                            placeholder = { Text("Applied automatically to new sessions…") },
                            minLines = 4,
                            maxLines = 8,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = srv.systemPrompt?.takeIf { it.isNotBlank() }
                                    ?: "No system instructions set. Tap Edit to add one.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (srv.systemPrompt.isNullOrBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }

            val quotaCard: @Composable () -> Unit = {
                SettingsSection(
                    title = "Quota & Usage",
                    trailing = {
                        IconButton(
                            onClick = onRefreshUsage,
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh usage")
                        }
                    },
                    modifier = if (!isWide) {
                        Modifier.onGloballyPositioned { coords ->
                            quotaYOffset = coords.positionInParent().y.toInt()
                        }
                    } else {
                        Modifier
                    },
                ) {
                    UsageQuotaPanel(usage = state.usage, compact = false)
                }
            }

            val devicesCard: @Composable () -> Unit = {
                SettingsSection(
                    title = "Paired Devices",
                    trailing = {
                        IconButton(
                            onClick = onRefreshDevices,
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh devices")
                        }
                    },
                ) {
                    if (state.devices.isEmpty()) {
                        Text(
                            text = "No devices loaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        state.devices.forEach { dev ->
                            val isCurrent = dev.id == state.credentials?.deviceId
                            val isRevoked = dev.revokedAt != null
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = dev.name + if (isCurrent) " (this device)" else "",
                                                style = MaterialTheme.typography.titleSmallEmphasized,
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isRevoked) {
                                                    AccentRose.copy(alpha = 0.16f)
                                                } else {
                                                    AccentEmerald.copy(alpha = 0.16f)
                                                },
                                            ) {
                                                Text(
                                                    text = if (isRevoked) "Revoked" else "Active",
                                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                                    color = if (isRevoked) AccentRose else AccentEmerald,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Last seen: ${dev.lastSeenAt}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!isRevoked) {
                                        IconButton(
                                            onClick = { deviceToRevoke = dev },
                                            shapes = IconButtonDefaults.shapes(),
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Revoke device",
                                                tint = AccentRose,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val connectionCard: @Composable () -> Unit = {
                SettingsSection(title = "Connection") {
                    Text(
                        text = state.credentials?.serverUrl.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    )
                    Text(
                        text = "Device: ${state.credentials?.deviceName.orEmpty()} (${state.credentials?.deviceId?.take(8).orEmpty()})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = onLogout,
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Logout & Clear Token")
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 1040.dp)
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            appearanceCard()
                            defaultsCard()
                            instructionsCard()
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            quotaCard()
                            devicesCard()
                            connectionCard()
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .onGloballyPositioned { coords ->
                                    innerColumnHeightPx = coords.size.height
                                },
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            appearanceCard()
                            defaultsCard()
                            instructionsCard()
                            quotaCard()
                            devicesCard()
                            connectionCard()
                        }
                        Spacer(Modifier.height(12.dp + bottomSlackDp))
                    }
                }
            }

            PlatformVerticalScrollbar(
                scrollState = scrollState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(end = 4.dp, top = 6.dp, bottom = 6.dp),
            )
        }
    }

    deviceToRevoke?.let { dev ->
        AlertDialog(
            onDismissRequest = { deviceToRevoke = null },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Revoke device?", style = MaterialTheme.typography.headlineSmallEmphasized) },
            text = { Text("Revoke '${dev.name}'? Its tokens will stop working immediately.") },
            confirmButton = {
                Button(
                    onClick = {
                        onRevokeDevice(dev.id)
                        deviceToRevoke = null
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Revoke")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deviceToRevoke = null },
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                )
                trailing?.invoke()
            }
            content()
        }
    }
}

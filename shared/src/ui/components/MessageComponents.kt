package id.andreasmlbngaol.agent.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import id.andreasmlbngaol.agent.currentEpochSeconds
import id.andreasmlbngaol.agent.data.model.AttachmentRecord
import id.andreasmlbngaol.agent.data.model.DeniedAction
import id.andreasmlbngaol.agent.data.model.MessageRecord
import id.andreasmlbngaol.agent.data.model.ToolEventData
import id.andreasmlbngaol.agent.data.model.UsageEntry
import id.andreasmlbngaol.agent.data.model.formatResetCountdown
import id.andreasmlbngaol.agent.data.model.formatUsedPercent
import id.andreasmlbngaol.agent.data.model.parseUsedFraction
import id.andreasmlbngaol.agent.data.model.shortGroupLabel
import id.andreasmlbngaol.agent.data.model.shortWindowLabel
import id.andreasmlbngaol.agent.data.repository.StreamingMessage
import id.andreasmlbngaol.agent.decodeImageBitmap
import id.andreasmlbngaol.agent.formatFileSize
import id.andreasmlbngaol.agent.ui.theme.AccentAmber
import id.andreasmlbngaol.agent.ui.theme.AccentEmerald
import id.andreasmlbngaol.agent.ui.theme.AccentRose
import id.andreasmlbngaol.agent.ui.theme.LocalAgentFontScale
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Composable
fun usageColor(usedFraction: Float): Color = when {
    usedFraction <= 0.5f -> AccentEmerald
    usedFraction <= 0.8f -> AccentAmber
    else -> MaterialTheme.colorScheme.error
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MessageBubble(
    message: MessageRecord,
    attachmentThumbnails: Map<String, ByteArray> = emptyMap(),
    onRequestThumbnail: (AttachmentRecord) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isUser = message.role == "user"
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1400)
            copied = false
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        if (isUser) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
                if (message.content.isNotBlank()) {
                    IconButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(message.content))
                            copied = true
                        },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = if (copied) "Copied" else "Copy message",
                            tint = if (copied) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                Text(
                    text = "You",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (message.toolEvents.isNotEmpty()) {
            ToolCallsGroup(
                tools = message.toolEvents,
                modifier = Modifier.padding(
                    bottom = if (message.content.isNotBlank() || message.deniedActions.isNotEmpty()) 6.dp else 0.dp,
                ),
            )
        }
        if (message.attachments.isNotEmpty()) {
            MessageAttachmentsStrip(
                attachments = message.attachments,
                thumbnails = attachmentThumbnails,
                onRequestThumbnail = onRequestThumbnail,
                modifier = Modifier.padding(bottom = if (message.content.isNotBlank()) 6.dp else 0.dp),
            )
        }
        if (message.content.isNotBlank()) {
            if (isUser) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 24.dp,
                        topEnd = 24.dp,
                        bottomStart = 24.dp,
                        bottomEnd = 6.dp,
                    ),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.widthIn(max = 680.dp),
                ) {
                    MarkdownMessageContent(
                        text = message.content,
                        isUser = true,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            } else {
                // Assistant responses sit directly on the canvas without sender label or bubble.
                MarkdownMessageContent(
                    text = message.content,
                    isUser = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(message.content))
                        copied = true
                    },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = if (copied) "Copied" else "Copy message",
                        tint = if (copied) AccentEmerald else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        if (message.deniedActions.isNotEmpty()) {
            DeniedActionsBanner(
                actions = message.deniedActions,
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StreamingBubble(streaming: StreamingMessage, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
        horizontalAlignment = Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
        ) {
            LoadingIndicator(
                modifier = Modifier.size(22.dp),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Thinking…",
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (streaming.tools.isNotEmpty()) {
            ToolCallsGroup(
                tools = streaming.tools,
                modifier = Modifier.padding(bottom = if (streaming.text.isNotBlank()) 6.dp else 0.dp),
            )
        }
        if (streaming.text.isNotBlank()) {
            MarkdownMessageContent(
                text = streaming.text,
                isUser = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun MarkdownMessageContent(
    text: String,
    isUser: Boolean,
    modifier: Modifier = Modifier,
) {
    val textColor = if (isUser) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val linkColor = if (isUser) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    val codeBg = if (isUser) {
        MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    val baseUriHandler = LocalUriHandler.current
    val safeUriHandler = remember(baseUriHandler) {
        object : UriHandler {
            override fun openUri(uri: String) {
                try {
                    baseUriHandler.openUri(uri)
                } catch (_: Throwable) {
                    // Ignore malformed or unsupported URI schemes instead of crashing.
                }
            }
        }
    }

    val fontScale = LocalAgentFontScale.current
    // Do NOT wrap Markdown in SelectionContainer: it intercepts link tap events in Compose.
    CompositionLocalProvider(LocalUriHandler provides safeUriHandler) {
        Markdown(
            content = text,
            colors = markdownColor(
                text = textColor,
                codeBackground = codeBg,
                inlineCodeBackground = codeBg,
                dividerColor = MaterialTheme.colorScheme.outlineVariant,
                tableBackground = codeBg,
            ),
            typography = markdownTypography(
                paragraph = MaterialTheme.typography.bodyLarge.copy(lineHeight = (25 * fontScale).sp),
                text = MaterialTheme.typography.bodyLarge.copy(lineHeight = (25 * fontScale).sp),
                textLink = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.Medium,
                    ),
                ),
                code = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = (12.5f * fontScale).sp,
                    lineHeight = (19 * fontScale).sp,
                ),
                inlineCode = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = (12.5f * fontScale).sp,
                ),
                h1 = MaterialTheme.typography.headlineSmallEmphasized,
                h2 = MaterialTheme.typography.titleLargeEmphasized,
                h3 = MaterialTheme.typography.titleMediumEmphasized,
            ),
            modifier = modifier,
        )
    }
}

@Composable
private fun MessageAttachmentsStrip(
    attachments: List<AttachmentRecord>,
    thumbnails: Map<String, ByteArray>,
    onRequestThumbnail: (AttachmentRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .widthIn(max = 680.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        attachments.forEach { att ->
            val isImage = att.mimeType.startsWith("image/")
            val thumbBytes = thumbnails[att.id]
            LaunchedEffect(att.id, isImage, thumbBytes == null) {
                if (isImage && thumbBytes == null) {
                    onRequestThumbnail(att)
                }
            }
            val bitmap = if (thumbBytes != null) decodeImageBitmap(thumbBytes) else null
            if (isImage && bitmap != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                ) {
                    Column(modifier = Modifier.width(128.dp)) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = att.filename,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(96.dp),
                        )
                        Text(
                            text = att.filename,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isImage) Icons.Rounded.Image else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(modifier = Modifier.widthIn(max = 180.dp)) {
                            Text(
                                text = att.filename,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = formatFileSize(att.sizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UsageTopBarSummary(
    usage: List<UsageEntry>,
    activeModelId: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (usage.isEmpty()) return
    val wantsClaude = activeModelId?.contains("claude", ignoreCase = true) == true ||
        activeModelId?.contains("gpt", ignoreCase = true) == true
    val groupEntries = usage.filter { entry ->
        val isClaude = entry.group.contains("claude", ignoreCase = true) ||
            entry.group.contains("gpt", ignoreCase = true)
        if (wantsClaude) isClaude else !isClaude
    }.ifEmpty { usage }

    val fiveHour = groupEntries.firstOrNull { shortWindowLabel(it.window) == "5h" }
    val weekly = groupEntries.firstOrNull { shortWindowLabel(it.window) == "Weekly" }
    if (fiveHour == null && weekly == null) return

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            fiveHour?.let { MiniQuotaRow(label = "5h", entry = it) }
            weekly?.let { MiniQuotaRow(label = "W", entry = it) }
        }
    }
}

@Composable
private fun MiniQuotaRow(label: String, entry: UsageEntry) {
    val usedFraction = parseUsedFraction(entry.remaining) ?: 0f
    val color = usageColor(usedFraction)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(16.dp),
        )
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        ) {
            if (usedFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(usedFraction.coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(color),
                )
            }
        }
        Text(
            text = formatUsedPercent(entry.remaining),
            style = MaterialTheme.typography.labelSmallEmphasized,
            color = color,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UsageQuotaPanel(
    usage: List<UsageEntry>,
    compact: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val nowSecs = remember(usage) { currentEpochSeconds() }
    val grouped = remember(usage) { usage.groupBy { shortGroupLabel(it.group) } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        if (compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Usage",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (onRefresh != null) {
                    IconButton(
                        onClick = onRefresh,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Refresh usage",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (usage.isEmpty()) {
            Text(
                text = "No usage data loaded yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            grouped.forEach { (groupName, entries) ->
                Surface(
                    shape = if (compact) MaterialTheme.shapes.large else MaterialTheme.shapes.largeIncreased,
                    color = if (compact) {
                        MaterialTheme.colorScheme.surfaceContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(if (compact) 10.dp else 14.dp),
                        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
                    ) {
                        Text(
                            text = groupName,
                            style = if (compact) {
                                MaterialTheme.typography.labelMediumEmphasized
                            } else {
                                MaterialTheme.typography.titleSmallEmphasized
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        entries.forEach { entry ->
                            val usedFraction = parseUsedFraction(entry.remaining) ?: 0f
                            val barColor = usageColor(usedFraction)
                            val countdown = formatResetCountdown(entry.resetAt, nowSecs)
                            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = if (compact) {
                                            shortWindowLabel(entry.window)
                                        } else {
                                            entry.window.removeSuffix(" Remaining").trim()
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (countdown != null) {
                                        Text(
                                            text = countdown,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LinearWavyProgressIndicator(
                                        progress = { usedFraction },
                                        color = barColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(if (compact) 6.dp else 9.dp),
                                    )
                                    Text(
                                        text = formatUsedPercent(entry.remaining),
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        color = barColor,
                                        textAlign = TextAlign.End,
                                        maxLines = 1,
                                        modifier = Modifier.widthIn(min = if (compact) 34.dp else 38.dp),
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolCallsGroup(tools: List<ToolEventData>, modifier: Modifier = Modifier) {
    if (tools.size == 1) {
        ToolCallCard(tools[0], modifier = modifier)
        return
    }
    var groupExpanded by remember { mutableStateOf(false) }
    val runningCount = tools.count { (it.state ?: "DONE").equals("ACTIVE", ignoreCase = true) }
    val errorCount = tools.count {
        (it.state ?: "DONE").equals("ERROR", ignoreCase = true) || it.error != null
    }
    val totalDuration = tools.mapNotNull { it.durationSeconds }.sum()

    // Keep finished tool groups quiet and low-contrast so the assistant message remains the focal point.
    val contentTint = when {
        errorCount > 0 -> AccentRose
        runningCount > 0 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    }
    val containerBg = when {
        errorCount > 0 -> lerp(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.errorContainer, 0.22f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val peekBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
    val summaryLabel = buildString {
        append("${tools.size} tool calls")
        if (runningCount > 0) append(" ($runningCount running)")
        else if (errorCount > 0) append(" ($errorCount failed)")
    }

    // Subtle visual distinction vs single ToolCallCard: quiet neutral bar + faint peek strip + Layers icon.
    // Always full width so tapping anywhere across the row (including right-thumb area on mobile) works.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = if (!groupExpanded) 3.dp else 0.dp)
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
    ) {
        if (!groupExpanded) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp)
                    .matchParentSize()
                    .offset(y = 3.dp)
                    .zIndex(0f),
                shape = RoundedCornerShape(12.dp),
                color = peekBg,
            ) {}
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .zIndex(1f),
            shape = RoundedCornerShape(12.dp),
            color = containerBg,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 34.dp)
                        .clickable { groupExpanded = !groupExpanded }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when {
                        runningCount > 0 -> LoadingIndicator(
                            modifier = Modifier.size(14.dp),
                            color = contentTint,
                        )
                        errorCount > 0 -> Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = "Tool errors",
                            tint = contentTint,
                            modifier = Modifier.size(14.dp),
                        )
                        else -> Icon(
                            Icons.Rounded.Layers,
                            contentDescription = "Grouped tool calls",
                            tint = contentTint,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = summaryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (totalDuration > 0.0) {
                        Text(
                            text = "${((totalDuration * 100).toInt() / 100.0)}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        )
                    }
                    Icon(
                        imageVector = if (groupExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = contentTint.copy(alpha = 0.78f),
                        modifier = Modifier.size(15.dp),
                    )
                }
                AnimatedVisibility(visible = groupExpanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(start = 12.dp, end = 8.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .fillMaxHeight()
                                .padding(vertical = 4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            tools.forEach { tool ->
                                ToolCallCard(tool, nested = true)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolCallCard(
    tool: ToolEventData,
    nested: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val state = (tool.state ?: "DONE").uppercase()
    val isRunning = state == "ACTIVE"
    val isError = state == "ERROR" || tool.error != null

    val tint = when {
        isError -> AccentRose
        isRunning -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
    }
    val containerColor = when {
        isError -> AccentRose.copy(alpha = 0.08f)
        expanded -> MaterialTheme.colorScheme.surfaceContainerLow
        nested -> Color.Transparent
        else -> Color.Transparent
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec()),
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 34.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = if (expanded || nested) 8.dp else 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                when {
                    isRunning -> LoadingIndicator(
                        modifier = Modifier.size(13.dp),
                        color = tint,
                    )
                    isError -> Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = "Tool error",
                        tint = tint,
                        modifier = Modifier.size(13.dp),
                    )
                    else -> Icon(
                        Icons.Rounded.Build,
                        contentDescription = "Tool call",
                        tint = tint,
                        modifier = Modifier.size(12.dp),
                    )
                }
                Text(
                    text = tool.toolName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                    ),
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                tool.durationSeconds?.let { dur ->
                    Text(
                        text = "${((dur * 100).toInt() / 100.0)}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = tint.copy(alpha = 0.72f),
                    modifier = Modifier.size(14.dp),
                )
            }
            AnimatedVisibility(visible = expanded) {
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tool.parameters?.let { params ->
                            ToolSection("Parameters", formatElement(params))
                        }
                        tool.output?.let { out ->
                            ToolSection("Output", formatElement(out))
                        }
                        tool.error?.let { err ->
                            ToolSection("Error", formatElement(err), isError = true)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolSection(title: String, body: String, isError: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmallEmphasized,
            color = if (isError) AccentRose else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = body,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            color = if (isError) AccentRose else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

@Composable
fun DeniedActionsBanner(actions: List<DeniedAction>, modifier: Modifier = Modifier) {
    val label = actions.joinToString(", ") {
        it.displayName.ifBlank { it.action }.ifBlank { "action" }
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = AccentAmber.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Rounded.Shield,
                contentDescription = null,
                tint = AccentAmber,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "Blocked: $label",
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun formatElement(el: JsonElement): String =
    if (el is JsonPrimitive && el.isString) el.contentOrNull.orEmpty() else el.toString()

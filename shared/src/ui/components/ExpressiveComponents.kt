package id.andreasmlbngaol.agent.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.andreasmlbngaol.agent.resources.Res
import id.andreasmlbngaol.agent.resources.agent_logo
import org.jetbrains.compose.resources.painterResource
import id.andreasmlbngaol.agent.data.model.ModelFamily
import id.andreasmlbngaol.agent.data.model.effortDisplayLabel
import id.andreasmlbngaol.agent.ui.theme.AccentAmber
import id.andreasmlbngaol.agent.ui.theme.AccentEmerald
import id.andreasmlbngaol.agent.ui.theme.AccentRose
import id.andreasmlbngaol.agent.ui.theme.FontScalePreset
import id.andreasmlbngaol.agent.ui.theme.ThemeMode
import kotlin.math.roundToInt

private val AccentOrange = Color(0xFFE06428)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun expressiveToggleColors() = ToggleButtonDefaults.colors(
    containerColor = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    checkedContainerColor = MaterialTheme.colorScheme.primary,
    checkedContentColor = MaterialTheme.colorScheme.onPrimary,
)

@Composable
fun AgentBrandMark(
    size: Dp = 44.dp,
    @Suppress("UNUSED_PARAMETER") containerColor: Color = MaterialTheme.colorScheme.primary,
    @Suppress("UNUSED_PARAMETER") iconTint: Color = MaterialTheme.colorScheme.onPrimary,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(size * 0.28f)
    Surface(
        modifier = modifier.size(size),
        shape = shape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        color = Color(0xFFF3F3F5),
    ) {
        Image(
            painter = painterResource(Res.drawable.agent_logo),
            contentDescription = "AGent logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(shape),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThemeToggleButton(
    themeMode: ThemeMode,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Tonal filled surface makes the button clearly identifiable as clickable.
    FilledTonalIconButton(
        onClick = onToggle,
        shapes = IconButtonDefaults.shapes(),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier.size(40.dp),
    ) {
        AnimatedContent(
            targetState = themeMode,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.8f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.8f))
            },
            label = "themeIcon",
        ) { mode ->
            val (icon, desc) = when (mode) {
                ThemeMode.LIGHT -> Icons.Rounded.LightMode to "Theme: Light"
                ThemeMode.DARK -> Icons.Rounded.DarkMode to "Theme: Dark"
                ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto to "Theme: System"
            }
            Icon(icon, contentDescription = desc, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectedThemeGroup(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = ThemeMode.entries
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        items.forEachIndexed { index, mode ->
            ToggleButton(
                checked = mode == selected,
                onCheckedChange = { checked -> if (checked) onSelect(mode) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = expressiveToggleColors(),
                modifier = Modifier.weight(1f).height(44.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectedFontScaleGroup(
    selected: FontScalePreset,
    onSelect: (FontScalePreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = FontScalePreset.entries
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        items.forEachIndexed { index, preset ->
            ToggleButton(
                checked = preset == selected,
                onCheckedChange = { checked -> if (checked) onSelect(preset) },
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                colors = expressiveToggleColors(),
                modifier = Modifier.weight(1f).height(42.dp),
                contentPadding = PaddingValues(horizontal = 4.dp),
            ) {
                Text(
                    text = preset.label,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

fun effortDangerColor(index: Int, total: Int): Color {
    if (total <= 1) return AccentEmerald
    val frac = (index.toFloat() / (total - 1).toFloat()).coerceIn(0f, 1f)
    return when {
        frac < 0.35f -> lerp(AccentEmerald, AccentAmber, frac / 0.35f)
        frac < 0.7f -> lerp(AccentAmber, AccentOrange, (frac - 0.35f) / 0.35f)
        else -> lerp(AccentOrange, AccentRose, (frac - 0.7f) / 0.3f)
    }
}

/**
 * Custom grouped dropdown separating Gemini, Orchestrator, Claude, and Other models with dividers.
 */
@Composable
fun GroupedModelDropdown(
    expanded: Boolean,
    families: List<ModelFamily>,
    selectedFamily: ModelFamily?,
    onDismiss: () -> Unit,
    onSelect: (ModelFamily) -> Unit,
) {
    val grouped = remember(families) {
        val buckets = linkedMapOf<String, MutableList<ModelFamily>>()
        for (fam in families) {
            val idLow = fam.id.lowercase()
            val lblLow = fam.label.lowercase()
            val section = when {
                "orchestrator" in idLow || "orchestrator" in lblLow -> "Orchestrator"
                "gemini" in idLow || "gemini" in lblLow -> "Gemini"
                "claude" in idLow || "claude" in lblLow -> "Claude"
                else -> "Other"
            }
            buckets.getOrPut(section) { mutableListOf() }.add(fam)
        }
        val order = listOf("Gemini", "Orchestrator", "Claude", "Other")
        order.mapNotNull { key -> buckets[key]?.let { key to it.toList() } }
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.widthIn(min = 240.dp, max = 320.dp),
    ) {
        grouped.forEachIndexed { groupIdx, (groupTitle, items) ->
            if (groupIdx > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            Text(
                text = groupTitle.uppercase(),
                style = MaterialTheme.typography.labelSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            items.forEach { fam ->
                val isSelected = fam.id == selectedFamily?.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent,
                        )
                        .clickable { onSelect(fam) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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

/**
 * Discrete stepped M3 Slider backed by [SliderState] with danger-tinted color ramp toward higher effort.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EffortSlider(
    efforts: List<String>,
    selectedEffort: String?,
    onEffortSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (efforts.isEmpty()) return
    val committedIndex = remember(efforts, selectedEffort) {
        efforts.indexOf(selectedEffort).takeIf { it >= 0 }
            ?: efforts.indexOf("medium").takeIf { it >= 0 }
            ?: 0
    }

    key(efforts) {
        val sliderState = rememberSliderState(
            value = committedIndex.toFloat(),
            steps = (efforts.size - 2).coerceAtLeast(0),
            trackRange = 0f..efforts.lastIndex.coerceAtLeast(1).toFloat(),
        )

        LaunchedEffect(committedIndex) {
            if (sliderState.value.roundToInt() != committedIndex) {
                sliderState.value = committedIndex.toFloat()
            }
        }

        val activeIndex = sliderState.value.roundToInt().coerceIn(0, efforts.lastIndex)
        val activeKey = efforts[activeIndex]
        val accent by animateColorAsState(
            targetValue = effortDangerColor(activeIndex, efforts.size),
            animationSpec = tween(220),
            label = "effortColor",
        )

        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Reasoning Effort",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.18f),
                ) {
                    Text(
                        text = effortDisplayLabel(activeKey),
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            if (efforts.size == 1) {
                Text(
                    text = "Only ${effortDisplayLabel(efforts[0])} is supported.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Slider(
                    state = sliderState,
                    onValueChange = { raw ->
                        sliderState.value = raw.roundToInt().coerceIn(0, efforts.lastIndex).toFloat()
                    },
                    onValueChangeFinished = {
                        val idx = sliderState.value.roundToInt().coerceIn(0, efforts.lastIndex)
                        onEffortSelected(efforts[idx])
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = accent,
                        activeTickColor = Color.White.copy(alpha = 0.8f),
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    efforts.forEachIndexed { idx, key ->
                        val tickColor = if (idx == activeIndex) accent else MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            text = effortDisplayLabel(key),
                            style = if (idx == activeIndex) {
                                MaterialTheme.typography.labelSmallEmphasized
                            } else {
                                MaterialTheme.typography.labelSmall
                            },
                            color = tickColor,
                        )
                    }
                }
            }
        }
    }
}

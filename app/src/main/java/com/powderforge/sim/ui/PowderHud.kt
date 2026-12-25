package com.powderforge.sim.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Square
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powderforge.sim.model.BrushShape
import com.powderforge.sim.model.ElementCategory
import com.powderforge.sim.model.ElementItem
import com.powderforge.sim.model.SimulationSettings
import com.powderforge.sim.model.SimulationStats
import com.powderforge.sim.model.ViewMode
import com.powderforge.sim.ui.theme.ForgeAccent
import com.powderforge.sim.ui.theme.ForgeBorder
import com.powderforge.sim.ui.theme.ForgeDanger
import com.powderforge.sim.ui.theme.ForgeSurface
import com.powderforge.sim.ui.theme.ForgeTextPrimary
import com.powderforge.sim.ui.theme.ForgeTextSecondary
import com.powderforge.sim.ui.theme.ForgeWarm
import java.util.Locale

@Composable
fun PowderHud(
    settings: SimulationSettings,
    stats: SimulationStats,
    isCameraTransformed: Boolean,
    hudExpanded: Boolean,
    onToggleHud: () -> Unit,
    onSettingsChange: (SimulationSettings) -> Unit,
    onSingleStep: () -> Unit,
    onClearCanvas: () -> Unit,
    onResetCamera: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(settings.selectedItem.category) }
    var showClearDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // --- Top Bar (collapsible) ---
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            AnimatedVisibility(
                visible = hudExpanded,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it }
            ) {
                Surface(
                    color = ForgeSurface,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ForgeBorder)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        // Row 1: Telemetry & Cursor Inspector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatBadge(label = "FPS", value = "${stats.fps}", accent = ForgeAccent)
                                StatBadge(
                                    label = "CELLS",
                                    value = formatCount(stats.activeParticles),
                                    accent = ForgeTextPrimary
                                )
                            }

                            // Cursor Inspector pill
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x661E293B))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(stats.inspection.swatchColor)
                                )
                                Text(
                                    text = stats.inspection.elementName,
                                    color = ForgeTextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f°C", stats.inspection.temperatureC),
                                    color = temperatureAccent(stats.inspection.temperatureC),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Row 2: Action Controls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HudIconChip(
                                icon = if (settings.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                label = if (settings.isPaused) "Play" else "Pause",
                                active = !settings.isPaused,
                                onClick = { onSettingsChange(settings.copy(isPaused = !settings.isPaused)) }
                            )
                            HudIconChip(
                                icon = Icons.Rounded.SkipNext,
                                label = "Step",
                                active = false,
                                enabled = settings.isPaused,
                                onClick = onSingleStep
                            )
                            HudIconChip(
                                icon = Icons.Rounded.Thermostat,
                                label = if (settings.viewMode == ViewMode.THERMAL) "Thermal" else "Normal",
                                active = settings.viewMode == ViewMode.THERMAL,
                                activeColor = ForgeWarm,
                                onClick = {
                                    val next = if (settings.viewMode == ViewMode.NORMAL) ViewMode.THERMAL else ViewMode.NORMAL
                                    onSettingsChange(settings.copy(viewMode = next))
                                }
                            )
                            if (isCameraTransformed) {
                                HudIconChip(
                                    icon = Icons.Rounded.CenterFocusStrong,
                                    label = "Reset",
                                    active = true,
                                    onClick = onResetCamera
                                )
                            }
                            HudIconChip(
                                icon = Icons.Rounded.DeleteOutline,
                                label = "Clear",
                                active = false,
                                onClick = { showClearDialog = true }
                            )
                            HudIconChip(
                                icon = Icons.Rounded.Settings,
                                label = "Settings",
                                active = false,
                                onClick = onOpenSettings
                            )
                            IconButton(
                                onClick = onToggleHud,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ExpandLess,
                                    contentDescription = "Collapse HUD",
                                    tint = ForgeTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!hudExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ForgeSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ForgeBorder)
                    ) {
                        Text(
                            text = "${stats.fps} FPS · ${settings.selectedItem.shortLabel}",
                            color = ForgeTextPrimary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = ForgeSurface,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, ForgeBorder),
                        modifier = Modifier.clickable(onClick = onToggleHud)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "Expand HUD",
                            tint = ForgeTextPrimary,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(20.dp)
                        )
                    }
                }
            }
        }

        // --- Bottom Dock (collapsible) ---
        AnimatedVisibility(
            visible = hudExpanded,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            Surface(
                color = ForgeSurface,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                border = BorderStroke(1.dp, ForgeBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 8.dp)
                ) {
                    // Row 1: Brush Size + Shape + Replace/Empty Mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "R:${settings.brushSize}",
                            color = ForgeTextPrimary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(34.dp)
                        )
                        Slider(
                            value = settings.brushSize.toFloat(),
                            onValueChange = { onSettingsChange(settings.copy(brushSize = it.toInt())) },
                            valueRange = 1f..40f,
                            modifier = Modifier
                                .weight(1f)
                                .height(26.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = ForgeAccent,
                                activeTrackColor = ForgeAccent,
                                inactiveTrackColor = Color(0xFF334155)
                            )
                        )

                        BrushShapeButton(
                            icon = Icons.Rounded.RadioButtonUnchecked,
                            selected = settings.brushShape == BrushShape.CIRCLE,
                            contentDescription = "Circle",
                            onClick = { onSettingsChange(settings.copy(brushShape = BrushShape.CIRCLE)) }
                        )
                        BrushShapeButton(
                            icon = Icons.Rounded.Square,
                            selected = settings.brushShape == BrushShape.SQUARE,
                            contentDescription = "Square",
                            onClick = { onSettingsChange(settings.copy(brushShape = BrushShape.SQUARE)) }
                        )
                        BrushShapeButton(
                            icon = Icons.Rounded.Grain,
                            selected = settings.brushShape == BrushShape.SPRAY,
                            contentDescription = "Spray",
                            onClick = { onSettingsChange(settings.copy(brushShape = BrushShape.SPRAY)) }
                        )

                        // Replace vs Empty-only toggle
                        Surface(
                            color = if (settings.replaceMode) Color(0x44F59E0B) else Color(0x33334155),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (settings.replaceMode) ForgeWarm else ForgeBorder
                            ),
                            modifier = Modifier.clickable {
                                onSettingsChange(settings.copy(replaceMode = !settings.replaceMode))
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Layers,
                                    contentDescription = "Draw Mode",
                                    tint = if (settings.replaceMode) ForgeWarm else ForgeTextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (settings.replaceMode) "REPL" else "EMPTY",
                                    color = if (settings.replaceMode) ForgeWarm else ForgeTextSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Row 2: 5 Category Tabs
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ElementCategory.entries.forEach { category ->
                            val isSelected = selectedCategory == category
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color(0x3338BDF8) else Color.Transparent)
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) ForgeAccent else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { selectedCategory = category }
                                    .padding(horizontal = 11.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = category.label,
                                    color = if (isSelected) ForgeAccent else ForgeTextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Row 3: Horizontally scrollable color-coded Element Pills
                    val items = remember(selectedCategory) {
                        ElementItem.itemsInCategory(selectedCategory)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        items.forEach { item ->
                            val isSelected = settings.selectedItem == item
                            Surface(
                                color = if (isSelected) Color(0xFF1E293B) else Color(0x990F172A),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) item.swatchColor else ForgeBorder
                                ),
                                modifier = Modifier.clickable {
                                    onSettingsChange(settings.copy(selectedItem = item))
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(item.swatchColor)
                                            .border(0.5.dp, Color(0x55FFFFFF), CircleShape)
                                    )
                                    Text(
                                        text = item.displayName,
                                        color = if (isSelected) Color.White else ForgeTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = Color(0xFF111827),
            title = { Text("Clear Canvas?", color = ForgeTextPrimary) },
            text = {
                Text(
                    "All active particles and temperatures will reset to empty 22°C air.",
                    color = ForgeTextSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearCanvas()
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text("Clear", color = ForgeDanger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = ForgeTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatBadge(label: String, value: String, accent: Color) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            color = ForgeTextSecondary,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            color = accent,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun HudIconChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean = true,
    activeColor: Color = ForgeAccent,
    onClick: () -> Unit
) {
    val tint = when {
        !enabled -> Color(0xFF475569)
        active -> activeColor
        else -> ForgeTextPrimary
    }
    Surface(
        color = if (active) activeColor.copy(alpha = 0.16f) else Color(0x441E293B),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (active) activeColor.copy(alpha = 0.65f) else ForgeBorder),
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                color = tint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun BrushShapeButton(
    icon: ImageVector,
    selected: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) ForgeAccent.copy(alpha = 0.22f) else Color(0x33334155))
            .border(1.dp, if (selected) ForgeAccent else ForgeBorder, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) ForgeAccent else ForgeTextSecondary,
            modifier = Modifier.size(15.dp)
        )
    }
}

private fun temperatureAccent(tempC: Float): Color = when {
    tempC <= -40f -> Color(0xFF67E8F9)
    tempC <= 0f -> Color(0xFF60A5FA)
    tempC >= 700f -> Color(0xFFFDE047)
    tempC >= 200f -> Color(0xFFFB923C)
    tempC >= 60f -> Color(0xFFF87171)
    else -> ForgeTextSecondary
}

private fun formatCount(n: Int): String = when {
    n >= 1_000_000 -> String.format(Locale.US, "%.2fM", n / 1_000_000f)
    n >= 10_000 -> String.format(Locale.US, "%.1fk", n / 1000f)
    else -> n.toString()
}

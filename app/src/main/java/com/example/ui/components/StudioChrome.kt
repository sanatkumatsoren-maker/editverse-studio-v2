package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.StudioPrefs
import com.example.data.StudioType
import com.example.ui.theme.AudioAmber
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.ObsidianDeep
import kotlin.math.abs
import kotlin.math.sin

fun studioIcon(type: StudioType): ImageVector = when (type) {
    StudioType.VIDEO -> Icons.Default.MovieCreation
    StudioType.MOTION -> Icons.Default.Animation
    StudioType.DESIGN -> Icons.Default.Palette
    StudioType.AUDIO -> Icons.Default.GraphicEq
}

@Composable
fun studioDisplayName(type: StudioType): String {
    val s = LocalStudioStrings.current
    return when (type) {
        StudioType.VIDEO -> s.videoTitle
        StudioType.MOTION -> s.motionTitle
        StudioType.DESIGN -> s.designTitle
        StudioType.AUDIO -> s.audioTitle
    }
}

@Composable
fun StudioAsyncImage(
    model: Any,
    fallbackDrawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(fallbackDrawableRes)
    } else {
        null
    }
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = contentScale,
        modifier = modifier,
    )
}

@Composable
fun AudioArtworkCanvas(
    modifier: Modifier = Modifier,
    accent: Color = AudioAmber,
    animated: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "audio_art")
    val phase by if (animated) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.283f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wave_phase",
        )
    } else {
        remember { mutableStateOf(1.2f) }
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(Color(0xFF1A1308), Color(0xFF2B1D0A), Color(0xFF0E1118)),
            ),
        ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val barCount = 26
            val gap = w * 0.015f
            val barW = ((w - gap * (barCount + 1)) / barCount).coerceAtLeast(2f)
            val cy = h * 0.56f

            // Ambient radial glow behind waveform
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                    center = Offset(w * 0.5f, cy),
                    radius = w * 0.45f,
                ),
                center = Offset(w * 0.5f, cy),
                radius = w * 0.45f,
            )

            // Frequency bars
            for (i in 0 until barCount) {
                val n = i.toFloat() / barCount
                val envelope = 0.28f + 0.72f * abs(sin(n * Math.PI).toFloat())
                val wave = 0.35f + 0.65f * abs(sin(phase + i * 0.48f))
                val barH = (h * 0.58f * envelope * wave).coerceAtLeast(8f)
                val x = gap + i * (barW + gap)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.95f), accent.copy(alpha = 0.35f)),
                    ),
                    topLeft = Offset(x, cy - barH / 2f),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                )
            }
        }
    }
}

@Composable
fun StudioTypeBadge(
    type: StudioType,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = ObsidianDeep.copy(alpha = 0.82f),
        border = BorderStroke(1.dp, type.accentColor.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = studioIcon(type),
                contentDescription = null,
                tint = type.accentColor,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = studioDisplayName(type),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun EditorTopBar(
    title: String,
    accentColor: Color,
    canUndo: Boolean,
    canRedo: Boolean,
    savedHint: Boolean,
    onBack: () -> Unit,
    onRenameClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = LocalStudioStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("editor_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = s.navStudio,
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onRenameClick)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (savedHint) accentColor else MaterialTheme.colorScheme.onSurfaceVariant),
                    )
                    Text(
                        text = s.savedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.testTag("editor_undo_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = s.actionUndo,
                    modifier = Modifier.size(20.dp),
                    tint = if (canUndo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                )
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.testTag("editor_redo_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = s.actionRedo,
                    modifier = Modifier.size(20.dp),
                    tint = if (canRedo) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                )
            }

            Button(
                onClick = onExport,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = ObsidianDeep,
                ),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .height(40.dp)
                    .testTag("editor_export_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = s.actionExport,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun RenameProjectDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val s = LocalStudioStrings.current
    var text by remember(initialTitle) { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.actionRename) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(s.projectNameHint) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_project_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text.trim().ifEmpty { initialTitle }) },
                modifier = Modifier.testTag("rename_confirm_button"),
            ) { Text(s.actionSave) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.actionCancel) }
        },
    )
}

@Composable
fun ExportModalDialog(
    projectTitle: String,
    studioType: StudioType,
    isExporting: Boolean,
    exportMessage: String?,
    defaultQuality: String,
    onDismiss: () -> Unit,
    onConfirmExport: (quality: String) -> Unit,
) {
    val s = LocalStudioStrings.current
    val options = if (studioType == StudioType.AUDIO) {
        listOf("AAC 320k", "WAV 48k", "FLAC")
    } else {
        listOf("720p HD", "1080p FHD", "4K UHD")
    }
    var selected by remember {
        mutableStateOf(options.firstOrNull { it.startsWith(defaultQuality) } ?: options[1])
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            if (exportMessage != null && exportMessage.contains("Pictures")) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = studioType.accentColor)
            } else {
                Icon(studioIcon(studioType), contentDescription = null, tint = studioType.accentColor)
            }
        },
        title = {
            Text(
                text = "${s.actionExport} • $projectTitle",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (studioType == StudioType.DESIGN) {
                        "Renders all visible layers as a high-res PNG straight to your device Pictures gallery."
                    } else if (studioType == StudioType.AUDIO) {
                        "Saves your mix settings locally and exports a studio master card to Pictures."
                    } else {
                        "Saves your timeline project and renders a graded high-res poster frame to Pictures."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    options.forEach { opt ->
                        FilterChip(
                            selected = selected == opt,
                            onClick = { selected = opt },
                            label = {
                                Text(
                                    opt.substringBefore(" "),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = studioType.accentColor.copy(alpha = 0.2f),
                                selectedLabelColor = studioType.accentColor,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (isExporting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = studioType.accentColor,
                            strokeWidth = 2.dp,
                        )
                        Text("Rendering $selected…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (exportMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = studioType.accentColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = exportMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = studioType.accentColor,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmExport(selected) },
                enabled = !isExporting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = studioType.accentColor,
                    contentColor = ObsidianDeep,
                ),
                modifier = Modifier.testTag("export_confirm_button"),
            ) {
                Text(s.actionExport, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.actionCancel) }
        },
    )
}

@Composable
fun SettingsModalDialog(
    prefs: StudioPrefs,
    onLanguageChange: (String) -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onGridSnapChange: (Boolean) -> Unit,
    onQualityChange: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalStudioStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.settingsTitle, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = s.actionCancel)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                // Language selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.settingsLanguage, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = prefs.languageCode == "en",
                            onClick = { onLanguageChange("en") },
                            label = { Text("English") },
                            modifier = Modifier.testTag("lang_en_chip"),
                        )
                        FilterChip(
                            selected = prefs.languageCode == "hi",
                            onClick = { onLanguageChange("hi") },
                            label = { Text("हिन्दी (Hindi)") },
                            modifier = Modifier.testTag("lang_hi_chip"),
                        )
                    }
                }

                // Theme toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(s.settingsTheme, style = MaterialTheme.typography.labelLarge)
                        Text(
                            if (prefs.isDark) s.settingsThemeDark else s.settingsThemeLight,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.isDark,
                        onCheckedChange = onDarkModeChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianDeep),
                        modifier = Modifier.testTag("theme_dark_switch"),
                    )
                }

                // Grid snap toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.settingsGridSnap, style = MaterialTheme.typography.labelLarge)
                    Switch(
                        checked = prefs.showGridSnap,
                        onCheckedChange = onGridSnapChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = ObsidianDeep),
                    )
                }

                // Export quality
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.settingsExportRes, style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("720p", "1080p", "4K").forEach { q ->
                            FilterChip(
                                selected = prefs.exportQuality == q,
                                onClick = { onQualityChange(q) },
                                label = { Text(q, style = MaterialTheme.typography.labelMedium) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(s.actionSave) }
        },
    )
}

fun formatTimecode(seconds: Float): String {
    val safe = seconds.coerceAtLeast(0f)
    val mins = (safe / 60f).toInt()
    val secs = (safe % 60f).toInt()
    val tenths = ((safe * 10f).toInt()) % 10
    return "%02d:%02d.%d".format(mins, secs, tenths)
}

fun formatRelativeTime(timestampMs: Long): String {
    val diffMin = ((System.currentTimeMillis() - timestampMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 1 -> "Just now"
        diffMin < 60 -> "${diffMin}m ago"
        diffMin < 1440 -> "${diffMin / 60}h ago"
        else -> "${diffMin / 1440}d ago"
    }
}

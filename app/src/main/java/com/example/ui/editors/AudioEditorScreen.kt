package com.example.ui.editors

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AudioSynthEngine
import com.example.data.AudioProjectState
import com.example.data.ProjectEntity
import com.example.data.StudioCatalog
import com.example.data.StudioJson
import com.example.data.StudioType
import com.example.export.GalleryExporter
import com.example.ui.components.EditorTopBar
import com.example.ui.components.ExportModalDialog
import com.example.ui.components.RenameProjectDialog
import com.example.ui.theme.AudioAmber
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.MotionEmerald
import com.example.ui.theme.ObsidianDeep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private val eqLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")

@Composable
fun AudioEditorScreen(
    project: ProjectEntity,
    defaultExportQuality: String,
    onSaveProject: (ProjectEntity) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStudioStrings.current

    val engine = remember(context) { AudioSynthEngine(context) }

    var projectTitle by remember(project.id) { mutableStateOf(project.title) }
    var state by remember(project.id) { mutableStateOf(StudioJson.decodeAudio(project.payloadJson)) }
    val undoStack = remember { mutableStateListOf<AudioProjectState>() }
    val redoStack = remember { mutableStateListOf<AudioProjectState>() }
    var isPlaying by remember { mutableStateOf(false) }
    var peakL by remember { mutableFloatStateOf(0.08f) }
    var peakR by remember { mutableFloatStateOf(0.08f) }
    var stepPhase by remember { mutableFloatStateOf(0f) }
    var activeTab by remember { mutableStateOf(0) } // 0 = Mixer, 1 = 5-Band EQ
    var showRename by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    fun pushState(next: AudioProjectState) {
        undoStack.add(state)
        if (undoStack.size > 20) undoStack.removeAt(0)
        redoStack.clear()
        state = next
    }

    fun persistNow(currTitle: String = projectTitle, currState: AudioProjectState = state) {
        onSaveProject(
            project.copy(
                title = currTitle,
                metaLabel = "${currState.bpm} BPM • ${currState.eqPresetName}",
                payloadJson = StudioJson.encodeAudio(currState),
            ),
        )
    }

    LaunchedEffect(state, projectTitle) {
        engine.updateState(state)
        persistNow()
    }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            engine.start(state)
            while (isPlaying) {
                val (l, r, p) = engine.readMeter()
                peakL = l
                peakR = r
                stepPhase = p
                delay(50L)
            }
        } else {
            engine.stop()
            peakL = 0.06f
            peakR = 0.06f
        }
    }

    DisposableEffect(Unit) {
        onDispose { engine.stop() }
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Audio"
            pushState(state.copy(importedTrackUri = uri.toString(), importedTrackName = fileName))
            if (isPlaying) {
                engine.start(state.copy(importedTrackUri = uri.toString(), importedTrackName = fileName))
            }
        }
    }

    BackHandler {
        engine.stop()
        persistNow()
        onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDeep)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        EditorTopBar(
            title = projectTitle,
            accentColor = AudioAmber,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            savedHint = true,
            onBack = { engine.stop(); persistNow(); onBack() },
            onRenameClick = { showRename = true },
            onUndo = {
                if (undoStack.isNotEmpty()) {
                    redoStack.add(state)
                    state = undoStack.removeAt(undoStack.lastIndex)
                }
            },
            onRedo = {
                if (redoStack.isNotEmpty()) {
                    undoStack.add(state)
                    state = redoStack.removeAt(redoStack.lastIndex)
                }
            },
            onExport = { exportMessage = null; showExport = true },
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Live Waveform & Dual Stereo VU Meter Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, AudioAmber.copy(alpha = 0.35f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = state.importedTrackName ?: "Live 4-Stem Synth Engine",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AudioAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${state.bpm} BPM • Pitch ${if (state.pitchSemitones >= 0) "+" else ""}${state.pitchSemitones}st • Master ${(state.masterGain * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (state.importedTrackUri != null) {
                                IconButton(
                                    onClick = {
                                        pushState(state.copy(importedTrackUri = null, importedTrackName = null))
                                        if (isPlaying) engine.start(state.copy(importedTrackUri = null, importedTrackName = null))
                                    },
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Switch to Synth", tint = AudioAmber)
                                }
                            }
                        }

                        // Real-time Animated Spectrum Canvas
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(82.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianDeep),
                        ) {
                            val count = 36
                            val gap = 4f
                            val barW = ((size.width - gap * (count + 1)) / count).coerceAtLeast(2f)
                            val energy = ((peakL + peakR) / 2f).coerceIn(0.08f, 1f)
                            for (i in 0 until count) {
                                val band = (i * 5) / count
                                val eqFactor = (1f + state.eqBandsDb.getOrElse(band) { 0f } / 18f).coerceIn(0.35f, 1.45f)
                                val mod = if (isPlaying) {
                                    0.35f + 0.65f * abs(sin(stepPhase * 12.56f + i * 0.44f))
                                } else {
                                    0.22f + 0.28f * abs(sin(i * 0.44f))
                                }
                                val bh = (size.height * 0.85f * energy * mod * eqFactor).coerceIn(6f, size.height - 6f)
                                val x = gap + i * (barW + gap)
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        listOf(AudioAmber, Color(0xFFFF6B6B).copy(alpha = 0.7f)),
                                    ),
                                    topLeft = Offset(x, (size.height - bh) / 2f),
                                    size = Size(barW, bh),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                                )
                            }
                        }

                        // Dual L/R Peak Meters
                        VuBar("L", peakL)
                        VuBar("R", peakR)
                    }
                }
            }

            // Tab Switcher + Import Audio Button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("Mixer") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AudioAmber.copy(alpha = 0.22f),
                            selectedLabelColor = AudioAmber,
                        ),
                        modifier = Modifier.testTag("audio_tab_mixer"),
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text("5-Band EQ") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AudioAmber.copy(alpha = 0.22f),
                            selectedLabelColor = AudioAmber,
                        ),
                        modifier = Modifier.testTag("audio_tab_eq"),
                    )
                    Spacer(Modifier.weight(1f))
                    FilterChip(
                        selected = false,
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        leadingIcon = { Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Import") },
                        modifier = Modifier.testTag("audio_import_button"),
                    )
                }
            }

            if (activeTab == 0) {
                // Multi-Track Channel Strips
                items(state.channels.size) { idx ->
                    val ch = state.channels[idx]
                    val chColor = Color(ch.colorHex)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (ch.solo) chColor else MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(chColor),
                                    )
                                    Column {
                                        Text(ch.name, style = MaterialTheme.typography.titleSmall)
                                        Text(ch.role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    MiniToggleChip("M", ch.muted, Color(0xFFFF5252)) {
                                        val next = state.channels.mapIndexed { i, c -> if (i == idx) c.copy(muted = !c.muted) else c }
                                        pushState(state.copy(channels = next))
                                    }
                                    MiniToggleChip("S", ch.solo, MotionEmerald) {
                                        val next = state.channels.mapIndexed { i, c -> if (i == idx) c.copy(solo = !c.solo) else c }
                                        pushState(state.copy(channels = next))
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("VOL", style = MaterialTheme.typography.labelSmall, color = chColor, modifier = Modifier.width(30.dp))
                                Slider(
                                    value = ch.volume,
                                    onValueChange = { v ->
                                        val next = state.channels.mapIndexed { i, c -> if (i == idx) c.copy(volume = v) else c }
                                        state = state.copy(channels = next)
                                    },
                                    colors = SliderDefaults.colors(thumbColor = chColor, activeTrackColor = chColor),
                                    modifier = Modifier.weight(1f).height(26.dp),
                                )
                                Text("${(ch.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(36.dp))
                            }
                        }
                    }
                }

                // BPM & Pitch Controls
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Tempo", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
                                Slider(
                                    value = state.bpm.toFloat(),
                                    onValueChange = { state = state.copy(bpm = it.toInt()) },
                                    valueRange = 60f..180f,
                                    colors = SliderDefaults.colors(thumbColor = AudioAmber, activeTrackColor = AudioAmber),
                                    modifier = Modifier.weight(1f).height(26.dp),
                                )
                                Text("${state.bpm}", style = MaterialTheme.typography.labelMedium, color = AudioAmber, modifier = Modifier.width(36.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Pitch", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
                                Slider(
                                    value = state.pitchSemitones.toFloat(),
                                    onValueChange = { state = state.copy(pitchSemitones = it.toInt()) },
                                    valueRange = -12f..12f,
                                    colors = SliderDefaults.colors(thumbColor = AudioAmber, activeTrackColor = AudioAmber),
                                    modifier = Modifier.weight(1f).height(26.dp),
                                )
                                Text("${state.pitchSemitones}st", style = MaterialTheme.typography.labelMedium, color = AudioAmber, modifier = Modifier.width(36.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Master", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
                                Slider(
                                    value = state.masterGain,
                                    onValueChange = { state = state.copy(masterGain = it) },
                                    valueRange = 0f..1f,
                                    colors = SliderDefaults.colors(thumbColor = AudioAmber, activeTrackColor = AudioAmber),
                                    modifier = Modifier.weight(1f).height(26.dp),
                                )
                                Text("${(state.masterGain * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = AudioAmber, modifier = Modifier.width(36.dp))
                            }
                        }
                    }
                }
            } else {
                // 5-Band EQ Response Curve + Presets + Faders
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(StudioCatalog.eqPresets.keys.toList()) { name ->
                                    FilterChip(
                                        selected = state.eqPresetName == name,
                                        onClick = {
                                            val vals = StudioCatalog.eqPresets[name] ?: return@FilterChip
                                            pushState(state.copy(eqPresetName = name, eqBandsDb = vals))
                                        },
                                        label = { Text(name) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AudioAmber.copy(alpha = 0.22f),
                                            selectedLabelColor = AudioAmber,
                                        ),
                                    )
                                }
                            }

                            // Frequency Response Curve
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(ObsidianDeep)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                val midY = size.height / 2f
                                drawLine(Color(0x33FFFFFF), Offset(0f, midY), Offset(size.width, midY), 1.5f)
                                val pts = state.eqBandsDb.mapIndexed { idx, db ->
                                    val x = idx * (size.width / 4f)
                                    val y = midY - (db / 12f) * (size.height * 0.44f)
                                    Offset(x, y)
                                }
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (i in 0 until pts.lastIndex) {
                                        val cx = (pts[i].x + pts[i + 1].x) / 2f
                                        cubicTo(cx, pts[i].y, cx, pts[i + 1].y, pts[i + 1].x, pts[i + 1].y)
                                    }
                                }
                                drawPath(path, AudioAmber, style = Stroke(width = 5f, cap = StrokeCap.Round))
                                pts.forEach { pt ->
                                    drawCircle(Color.White, radius = 6f, center = pt)
                                    drawCircle(AudioAmber, radius = 3.5f, center = pt)
                                }
                            }

                            // 5 Band Sliders
                            state.eqBandsDb.forEachIndexed { idx, db ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        eqLabels.getOrElse(idx) { "" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AudioAmber,
                                        modifier = Modifier.width(42.dp),
                                    )
                                    Slider(
                                        value = db,
                                        onValueChange = { v ->
                                            val next = state.eqBandsDb.toMutableList().apply { set(idx, v) }
                                            state = state.copy(eqPresetName = "Custom", eqBandsDb = next)
                                        },
                                        valueRange = -10f..10f,
                                        colors = SliderDefaults.colors(thumbColor = AudioAmber, activeTrackColor = AudioAmber),
                                        modifier = Modifier.weight(1f).height(28.dp),
                                    )
                                    Text(
                                        "${if (db >= 0) "+" else ""}${"%.1f".format(db)}dB",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.width(48.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Transport Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = { pushState(state.copy(loopEnabled = !state.loopEnabled)) },
                ) {
                    Icon(
                        Icons.Default.Loop,
                        contentDescription = "Loop",
                        tint = if (state.loopEnabled) AudioAmber else Color.Gray,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = AudioAmber,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .clickable { isPlaying = !isPlaying }
                        .testTag("audio_play_pause_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = ObsidianDeep,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Text(
                    text = if (isPlaying) "LIVE" else "READY",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isPlaying) MotionEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showRename) {
        RenameProjectDialog(
            initialTitle = projectTitle,
            onDismiss = { showRename = false },
            onConfirm = { newTitle ->
                projectTitle = newTitle
                persistNow(currTitle = newTitle)
                showRename = false
            },
        )
    }

    if (showExport) {
        ExportModalDialog(
            projectTitle = projectTitle,
            studioType = StudioType.AUDIO,
            isExporting = isExporting,
            exportMessage = exportMessage,
            defaultQuality = defaultExportQuality,
            onDismiss = { showExport = false },
            onConfirmExport = { quality ->
                isExporting = true
                scope.launch {
                    persistNow()
                    val ok = GalleryExporter.exportPosterSnapshot(
                        context = context,
                        title = projectTitle,
                        subtitle = "${state.bpm} BPM • $quality • ${state.eqPresetName}",
                        drawableName = "img_studio_hero",
                        accentHex = 0xFFFFB300,
                        ratioLabel = "16:9",
                    )
                    isExporting = false
                    exportMessage = if (ok) s.exportSuccess else s.exportFailed
                }
            },
        )
    }
}

@Composable
private fun VuBar(label: String, level: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = AudioAmber, modifier = Modifier.width(14.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ObsidianDeep),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(level.coerceIn(0.02f, 1f))
                    .height(8.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(MotionEmerald, AudioAmber, Color(0xFFFF5252)),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun MiniToggleChip(
    text: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (active) accent else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(32.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (active) ObsidianDeep else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

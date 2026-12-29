package com.example.ui.editors

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AspectRatioPreset
import com.example.data.ColorGradePreset
import com.example.data.ProjectEntity
import com.example.data.StudioCatalog
import com.example.data.StudioJson
import com.example.data.StudioType
import com.example.data.VideoClipItem
import com.example.data.VideoProjectState
import com.example.export.GalleryExporter
import com.example.ui.components.EditorTopBar
import com.example.ui.components.ExportModalDialog
import com.example.ui.components.RenameProjectDialog
import com.example.ui.components.formatTimecode
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.VideoCyan
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private enum class VideoTool(val label: String, val icon: ImageVector) {
    EDIT("Split", Icons.Default.ContentCut),
    SPEED("Speed", Icons.Default.Speed),
    FILTER("Filter", Icons.Default.AutoAwesome),
    ADJUST("Adjust", Icons.Default.Tune),
    TEXT("Text", Icons.Default.TextFields),
    RATIO("Ratio", Icons.Default.AspectRatio),
    AUDIO("Audio", Icons.Default.GraphicEq),
}

@Composable
fun VideoEditorScreen(
    project: ProjectEntity,
    defaultExportQuality: String,
    onSaveProject: (ProjectEntity) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStudioStrings.current

    var projectTitle by remember(project.id) { mutableStateOf(project.title) }
    var state by remember(project.id) { mutableStateOf(StudioJson.decodeVideo(project.payloadJson)) }
    val undoStack = remember { mutableStateListOf<VideoProjectState>() }
    val redoStack = remember { mutableStateListOf<VideoProjectState>() }
    var selectedClipIdx by remember { mutableIntStateOf(0) }
    var activeTool by remember { mutableStateOf(VideoTool.FILTER) }
    var isPlaying by remember { mutableStateOf(false) }
    var playheadSec by remember { mutableFloatStateOf(0f) }
    var showRename by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    fun pushState(next: VideoProjectState) {
        undoStack.add(state)
        if (undoStack.size > 20) undoStack.removeAt(0)
        redoStack.clear()
        state = next
    }

    fun persistNow(currTitle: String = projectTitle, currState: VideoProjectState = state) {
        val totalStr = "%.1fs".format(currState.totalDurationSec)
        onSaveProject(
            project.copy(
                title = currTitle,
                metaLabel = "${currState.ratioLabel} • $totalStr",
                payloadJson = StudioJson.encodeVideo(currState),
            ),
        )
    }

    LaunchedEffect(state, projectTitle) {
        persistNow()
    }

    val totalDuration = state.totalDurationSec
    LaunchedEffect(isPlaying, totalDuration) {
        if (isPlaying) {
            while (isPlaying) {
                delay(50L)
                val next = playheadSec + 0.05f
                playheadSec = if (next >= totalDuration) 0f else next
            }
        }
    }

    val activeClipInfo = remember(state.clips, playheadSec, selectedClipIdx) {
        var acc = 0f
        var foundIdx = 0
        for (i in state.clips.indices) {
            val dur = state.clips[i].durationSec / state.clips[i].speed.coerceAtLeast(0.25f)
            if (playheadSec < acc + dur || i == state.clips.lastIndex) {
                foundIdx = i
                break
            }
            acc += dur
        }
        foundIdx to state.clips.getOrNull(foundIdx)
    }
    val currentClip = activeClipInfo.second ?: state.clips.first()
    val selectedClip = state.clips.getOrElse(selectedClipIdx.coerceIn(0, state.clips.lastIndex)) { currentClip }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val newClip = VideoClipItem(
                label = "Media ${state.clips.size + 1}",
                durationSec = 3.0f,
                mediaUri = uri.toString(),
                accentHex = 0xFF00E5FF,
            )
            pushState(state.copy(clips = state.clips + newClip))
            selectedClipIdx = state.clips.lastIndex
        }
    }

    BackHandler {
        persistNow()
        onBack()
    }

    val colorMatrix = remember(state.brightness, state.contrast, state.saturation) {
        buildColorMatrix(state.brightness, state.contrast, state.saturation)
    }
    val activePreset = ColorGradePreset.fromLabel(state.filterLabel)
    val ratioValue = AspectRatioPreset.fromLabel(state.ratioLabel).ratio

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDeep)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        EditorTopBar(
            title = projectTitle,
            accentColor = VideoCyan,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            savedHint = true,
            onBack = {
                persistNow()
                onBack()
            },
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
            onExport = {
                exportMessage = null
                showExport = true
            },
        )

        // Preview Monitor
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(ratioValue, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.Black)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
            ) {
                val model: Any = currentClip.mediaUri
                    ?: StudioCatalog.drawableResByName(currentClip.drawableName)
                AsyncImage(
                    model = model,
                    contentDescription = currentClip.label,
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(colorMatrix),
                    modifier = Modifier.fillMaxSize(),
                )
                if (activePreset.tintHex != 0L) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(activePreset.tintHex)),
                    )
                }
                if (state.showCaption && state.captionText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianDeep.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, VideoCyan.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp, start = 12.dp, end = 12.dp),
                    ) {
                        Text(
                            text = state.captionText,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(state.captionColorHex),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // Live badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianDeep.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp),
                ) {
                    Text(
                        text = "${currentClip.label} • ${"%.2fx".format(currentClip.speed)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VideoCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Transport Controls Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${formatTimecode(playheadSec)} / ${formatTimecode(totalDuration)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Surface(
                shape = CircleShape,
                color = VideoCyan,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { isPlaying = !isPlaying }
                    .testTag("video_play_pause_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = ObsidianDeep,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            IconButton(
                onClick = {
                    mediaPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                    )
                },
                modifier = Modifier.testTag("video_add_media_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.AddPhotoAlternate,
                    contentDescription = s.actionImportMedia,
                    tint = VideoCyan,
                )
            }
        }

        // Multi-Track Timeline Panel
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Scrub slider
                Slider(
                    value = playheadSec.coerceIn(0f, totalDuration),
                    onValueChange = { playheadSec = it },
                    valueRange = 0f..totalDuration,
                    colors = SliderDefaults.colors(
                        thumbColor = VideoCyan,
                        activeTrackColor = VideoCyan,
                    ),
                    modifier = Modifier.height(24.dp),
                )

                // Clips Track
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.clips.forEachIndexed { idx, clip ->
                        val isSelected = idx == selectedClipIdx
                        val effDur = clip.durationSec / clip.speed.coerceAtLeast(0.25f)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(clip.accentHex).copy(alpha = if (isSelected) 0.28f else 0.14f),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) VideoCyan else Color(clip.accentHex).copy(alpha = 0.5f),
                            ),
                            modifier = Modifier
                                .width((effDur * 42f).coerceIn(82f, 220f).dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedClipIdx = idx }
                                .testTag("video_clip_$idx"),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = clip.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${"%.1fs".format(effDur)} • ${"%.1fx".format(clip.speed)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VideoCyan,
                                )
                            }
                        }
                    }
                }

                // Waveform Audio Track Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp)) {
                        val count = 48
                        val step = size.width / count
                        for (i in 0 until count) {
                            val amp = (0.2f + 0.75f * abs(sin(i * 0.55f))) *
                                (if (state.audioMuted) 0.1f else state.audioVolume)
                            val bh = size.height * amp
                            drawRoundRect(
                                color = if (state.audioMuted) Color.Gray else Color(0xFFFFB300),
                                topLeft = Offset(i * step + 1f, (size.height - bh) / 2f),
                                size = Size((step - 2.5f).coerceAtLeast(1.5f), bh),
                                cornerRadius = CornerRadius(2f, 2f),
                            )
                        }
                    }
                }
            }
        }

        // Contextual Tool Drawer
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                when (activeTool) {
                    VideoTool.EDIT -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    if (selectedClip.durationSec >= 1.2f) {
                                        val half = selectedClip.durationSec / 2f
                                        val left = selectedClip.copy(durationSec = half, label = "${selectedClip.label} A")
                                        val right = selectedClip.copy(
                                            id = java.util.UUID.randomUUID().toString(),
                                            durationSec = half,
                                            label = "${selectedClip.label} B",
                                        )
                                        val nextClips = state.clips.toMutableList().apply {
                                            set(selectedClipIdx, left)
                                            add(selectedClipIdx + 1, right)
                                        }
                                        pushState(state.copy(clips = nextClips))
                                    }
                                },
                                leadingIcon = { Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Split Clip") },
                            )
                            FilterChip(
                                selected = false,
                                onClick = {
                                    mediaPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Add Clip") },
                            )
                            IconButton(
                                enabled = state.clips.size > 1,
                                onClick = {
                                    val nextClips = state.clips.filterIndexed { i, _ -> i != selectedClipIdx }
                                    pushState(state.copy(clips = nextClips))
                                    selectedClipIdx = (selectedClipIdx - 1).coerceAtLeast(0)
                                },
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = s.actionDelete, tint = if (state.clips.size > 1) Color(0xFFFF5252) else Color.Gray)
                            }
                        }
                    }

                    VideoTool.SPEED -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Clip Speed: ${"%.2fx".format(selectedClip.speed)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = VideoCyan,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)) { spd ->
                                    FilterChip(
                                        selected = abs(selectedClip.speed - spd) < 0.01f,
                                        onClick = {
                                            val updated = state.clips.mapIndexed { idx, c ->
                                                if (idx == selectedClipIdx) c.copy(speed = spd) else c
                                            }
                                            pushState(state.copy(clips = updated))
                                        },
                                        label = { Text("${spd}x") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = VideoCyan.copy(alpha = 0.22f),
                                            selectedLabelColor = VideoCyan,
                                        ),
                                    )
                                }
                            }
                        }
                    }

                    VideoTool.FILTER -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ColorGradePreset.entries) { preset ->
                                val isSel = state.filterLabel == preset.label
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        pushState(
                                            state.copy(
                                                filterLabel = preset.label,
                                                brightness = preset.brightness,
                                                contrast = preset.contrast,
                                                saturation = preset.saturation,
                                            ),
                                        )
                                    },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VideoCyan.copy(alpha = 0.24f),
                                        selectedLabelColor = VideoCyan,
                                    ),
                                )
                            }
                        }
                    }

                    VideoTool.ADJUST -> {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            CompactSliderRow("Contrast", state.contrast, 0.5f..1.8f, VideoCyan) {
                                state = state.copy(contrast = it)
                            }
                            CompactSliderRow("Saturation", state.saturation, 0f..2f, VideoCyan) {
                                state = state.copy(saturation = it)
                            }
                        }
                    }

                    VideoTool.TEXT -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = state.captionText,
                                onValueChange = { state = state.copy(captionText = it) },
                                label = { Text("Caption Overlay") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = state.showCaption,
                                onCheckedChange = { pushState(state.copy(showCaption = it)) },
                            )
                        }
                    }

                    VideoTool.RATIO -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = state.ratioLabel == preset.label,
                                    onClick = { pushState(state.copy(ratioLabel = preset.label)) },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VideoCyan.copy(alpha = 0.24f),
                                        selectedLabelColor = VideoCyan,
                                    ),
                                )
                            }
                        }
                    }

                    VideoTool.AUDIO -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(
                                onClick = { pushState(state.copy(audioMuted = !state.audioMuted)) },
                            ) {
                                Icon(
                                    if (state.audioMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = if (state.audioMuted) Color.Gray else Color(0xFFFFB300),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${state.audioTrackName} • ${(state.audioVolume * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFB300),
                                )
                                Slider(
                                    value = state.audioVolume,
                                    onValueChange = { state = state.copy(audioVolume = it, audioMuted = false) },
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color(0xFFFFB300),
                                        activeTrackColor = Color(0xFFFFB300),
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Tool Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(VideoTool.entries) { tool ->
                val selected = tool == activeTool
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) VideoCyan.copy(alpha = 0.18f) else Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { activeTool = tool }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("video_tool_${tool.name.lowercase()}"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = tool.label,
                            tint = if (selected) VideoCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = tool.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) VideoCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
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
            studioType = StudioType.VIDEO,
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
                        subtitle = "${state.ratioLabel} • $quality • ${state.filterLabel}",
                        drawableName = currentClip.drawableName,
                        accentHex = 0xFF00E5FF,
                        ratioLabel = state.ratioLabel,
                    )
                    isExporting = false
                    exportMessage = if (ok) s.exportSuccess else s.exportFailed
                }
            },
        )
    }
}

@Composable
private fun CompactSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(68.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
            modifier = Modifier.weight(1f).height(26.dp),
        )
        Text(
            text = "%.2f".format(value),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            modifier = Modifier.width(34.dp),
        )
    }
}

private fun buildColorMatrix(brightness: Float, contrast: Float, saturation: Float): ColorMatrix {
    val sat = ColorMatrix().apply { setToSaturation(saturation) }
    val translate = brightness * 255f + (1f - contrast) * 128f
    val cMatrix = ColorMatrix(
        floatArrayOf(
            contrast, 0f, 0f, 0f, translate,
            0f, contrast, 0f, 0f, translate,
            0f, 0f, contrast, 0f, translate,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    sat.timesAssign(cMatrix)
    return sat
}

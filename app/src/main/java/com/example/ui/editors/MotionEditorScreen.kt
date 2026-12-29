package com.example.ui.editors

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.GridOn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EasingPreset
import com.example.data.MotionKeyframe
import com.example.data.MotionLayer
import com.example.data.MotionProjectState
import com.example.data.MotionShapeKind
import com.example.data.ProjectEntity
import com.example.data.StudioJson
import com.example.data.StudioType
import com.example.export.GalleryExporter
import com.example.ui.components.EditorTopBar
import com.example.ui.components.ExportModalDialog
import com.example.ui.components.RenameProjectDialog
import com.example.ui.components.formatTimecode
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.MotionEmerald
import com.example.ui.theme.ObsidianDeep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin

private data class SampledTransform(
    val ox: Float,
    val oy: Float,
    val scale: Float,
    val rotationDeg: Float,
    val opacity: Float,
)

private fun sampleLayer(layer: MotionLayer, tSec: Float): SampledTransform {
    val kfs = layer.keyframes.sortedBy { it.timeSec }
    if (kfs.isEmpty()) return SampledTransform(0f, 0f, 1f, 0f, 1f)
    if (tSec <= kfs.first().timeSec) {
        val k = kfs.first()
        return SampledTransform(k.offsetX, k.offsetY, k.scale, k.rotationDeg, k.opacity)
    }
    if (tSec >= kfs.last().timeSec) {
        val k = kfs.last()
        return SampledTransform(k.offsetX, k.offsetY, k.scale, k.rotationDeg, k.opacity)
    }
    val easing = EasingPreset.fromLabel(layer.easingLabel)
    for (i in 0 until kfs.lastIndex) {
        val a = kfs[i]
        val b = kfs[i + 1]
        if (tSec in a.timeSec..b.timeSec) {
            val raw = ((tSec - a.timeSec) / (b.timeSec - a.timeSec).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            val e = easing.transform(raw)
            return SampledTransform(
                ox = a.offsetX + (b.offsetX - a.offsetX) * e,
                oy = a.offsetY + (b.offsetY - a.offsetY) * e,
                scale = a.scale + (b.scale - a.scale) * e,
                rotationDeg = a.rotationDeg + (b.rotationDeg - a.rotationDeg) * e,
                opacity = (a.opacity + (b.opacity - a.opacity) * e).coerceIn(0f, 1f),
            )
        }
    }
    val last = kfs.last()
    return SampledTransform(last.offsetX, last.offsetY, last.scale, last.rotationDeg, last.opacity)
}

@Composable
fun MotionEditorScreen(
    project: ProjectEntity,
    defaultExportQuality: String,
    onSaveProject: (ProjectEntity) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStudioStrings.current

    var projectTitle by remember(project.id) { mutableStateOf(project.title) }
    var state by remember(project.id) { mutableStateOf(StudioJson.decodeMotion(project.payloadJson)) }
    val undoStack = remember { mutableStateListOf<MotionProjectState>() }
    val redoStack = remember { mutableStateListOf<MotionProjectState>() }
    var selectedLayerIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var playheadSec by remember { mutableFloatStateOf(0f) }
    var showRename by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }
    var showCurveTab by remember { mutableStateOf(false) }

    fun pushState(next: MotionProjectState) {
        undoStack.add(state)
        if (undoStack.size > 20) undoStack.removeAt(0)
        redoStack.clear()
        state = next
    }

    fun persistNow(currTitle: String = projectTitle, currState: MotionProjectState = state) {
        onSaveProject(
            project.copy(
                title = currTitle,
                metaLabel = "1:1 • ${"%.1fs".format(currState.durationSec)} Loop",
                payloadJson = StudioJson.encodeMotion(currState),
            ),
        )
    }

    LaunchedEffect(state, projectTitle) { persistNow() }

    LaunchedEffect(isPlaying, state.durationSec) {
        while (isPlaying) {
            delay(33L)
            val next = playheadSec + 0.033f
            playheadSec = if (next >= state.durationSec) 0f else next
        }
    }

    val safeIdx = selectedLayerIdx.coerceIn(0, state.layers.lastIndex)
    val activeLayer = state.layers[safeIdx]
    val sampled = sampleLayer(activeLayer, playheadSec)

    fun updateActiveLayer(transform: (MotionLayer) -> MotionLayer) {
        val next = state.layers.mapIndexed { i, l -> if (i == safeIdx) transform(l) else l }
        state = state.copy(layers = next)
    }

    BackHandler {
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
            accentColor = MotionEmerald,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            savedHint = true,
            onBack = { persistNow(); onBack() },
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

        // Motion Stage Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(state.bgHex))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp)),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val cx = w / 2f
                    val cy = h / 2f

                    // Motion studio grid
                    if (state.showGrid) {
                        val step = 36.dp.toPx()
                        var gx = step
                        while (gx < w) {
                            drawLine(Color(0x18FFFFFF), Offset(gx, 0f), Offset(gx, h), 1f)
                            gx += step
                        }
                        var gy = step
                        while (gy < h) {
                            drawLine(Color(0x18FFFFFF), Offset(0f, gy), Offset(w, gy), 1f)
                            gy += step
                        }
                        drawLine(MotionEmerald.copy(alpha = 0.25f), Offset(cx, 0f), Offset(cx, h), 1.5f)
                        drawLine(MotionEmerald.copy(alpha = 0.25f), Offset(0f, cy), Offset(w, cy), 1.5f)
                    }

                    // Render keyframed layers
                    state.layers.forEach { layer ->
                        val tf = sampleLayer(layer, playheadSec)
                        val color = Color(layer.colorHex).copy(alpha = tf.opacity)
                        val lx = cx + tf.ox * w
                        val ly = cy + tf.oy * h
                        val baseR = minOf(w, h) * 0.24f

                        if (layer.glowIntensity > 0.05f && layer.kind != MotionShapeKind.TEXT) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(color.copy(alpha = layer.glowIntensity * 0.35f * tf.opacity), Color.Transparent),
                                    center = Offset(lx, ly),
                                    radius = baseR * tf.scale * 1.45f,
                                ),
                                center = Offset(lx, ly),
                                radius = baseR * tf.scale * 1.45f,
                            )
                        }

                        withTransform({
                            translate(lx, ly)
                            rotate(tf.rotationDeg, Offset.Zero)
                            scale(tf.scale, tf.scale, Offset.Zero)
                        }) {
                            when (layer.kind) {
                                MotionShapeKind.RING -> drawCircle(
                                    color = color,
                                    radius = baseR,
                                    center = Offset.Zero,
                                    style = Stroke(width = layer.strokeWidth.dp.toPx() * 0.7f, cap = StrokeCap.Round),
                                )
                                MotionShapeKind.CIRCLE -> drawCircle(
                                    color = color,
                                    radius = baseR * 0.78f,
                                    center = Offset.Zero,
                                )
                                MotionShapeKind.ROUND_RECT -> drawRoundRect(
                                    color = color,
                                    topLeft = Offset(-baseR * 0.8f, -baseR * 0.55f),
                                    size = Size(baseR * 1.6f, baseR * 1.1f),
                                    cornerRadius = CornerRadius(26f, 26f),
                                    style = Stroke(width = layer.strokeWidth.dp.toPx() * 0.65f),
                                )
                                MotionShapeKind.DIAMOND -> {
                                    val p = Path().apply {
                                        moveTo(0f, -baseR * 0.52f)
                                        lineTo(baseR * 0.52f, 0f)
                                        lineTo(0f, baseR * 0.52f)
                                        lineTo(-baseR * 0.52f, 0f)
                                        close()
                                    }
                                    drawPath(p, color = color)
                                }
                                MotionShapeKind.STAR -> {
                                    val p = Path()
                                    for (i in 0 until 10) {
                                        val r = if (i % 2 == 0) baseR * 0.72f else baseR * 0.32f
                                        val ang = i * Math.PI / 5.0 - Math.PI / 2.0
                                        val px = (cos(ang) * r).toFloat()
                                        val py = (sin(ang) * r).toFloat()
                                        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                                    }
                                    p.close()
                                    drawPath(p, color = color)
                                }
                                MotionShapeKind.TEXT -> {
                                    // Drawn as overlaid composable below for crisp font rendering
                                }
                            }
                        }
                    }
                }

                // Crisp Compose text layer overlay
                val textLayers = state.layers.filter { it.kind == MotionShapeKind.TEXT }
                if (textLayers.isNotEmpty()) {
                    androidx.compose.foundation.layout.BoxWithConstraints(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val stageW = constraints.maxWidth.toFloat()
                        val stageH = constraints.maxHeight.toFloat()
                        textLayers.forEach { layer ->
                            val tf = sampleLayer(layer, playheadSec)
                            Text(
                                text = layer.text,
                                color = Color(layer.colorHex),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                modifier = Modifier.graphicsLayer {
                                    translationX = tf.ox * stageW
                                    translationY = tf.oy * stageH
                                    scaleX = tf.scale
                                    scaleY = tf.scale
                                    rotationZ = tf.rotationDeg
                                    alpha = tf.opacity
                                },
                            )
                        }
                    }
                }

                // Grid Toggle
                IconButton(
                    onClick = { pushState(state.copy(showGrid = !state.showGrid)) },
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                ) {
                    Icon(
                        Icons.Default.GridOn,
                        contentDescription = "Toggle Grid",
                        tint = if (state.showGrid) MotionEmerald else Color.Gray,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianDeep.copy(alpha = 0.75f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                ) {
                    Text(
                        text = "${activeLayer.name} • ${activeLayer.easingLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MotionEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Transport + Layer Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${formatTimecode(playheadSec)} / ${formatTimecode(state.durationSec)}",
                style = MaterialTheme.typography.labelMedium,
            )

            Surface(
                shape = CircleShape,
                color = MotionEmerald,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { isPlaying = !isPlaying }
                    .testTag("motion_play_pause_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = ObsidianDeep,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = {
                        val kf = MotionKeyframe(
                            timeSec = playheadSec,
                            offsetX = sampled.ox,
                            offsetY = sampled.oy,
                            scale = sampled.scale,
                            rotationDeg = sampled.rotationDeg,
                            opacity = sampled.opacity,
                        )
                        updateActiveLayer { layer ->
                            layer.copy(keyframes = (layer.keyframes + kf).sortedBy { it.timeSec })
                        }
                    },
                    modifier = Modifier.testTag("motion_add_keyframe_button"),
                ) {
                    Icon(Icons.Default.Diamond, contentDescription = "Add Keyframe", tint = MotionEmerald)
                }
                IconButton(
                    onClick = {
                        val newLayer = MotionLayer(
                            name = "Shape ${state.layers.size + 1}",
                            kind = MotionShapeKind.entries[state.layers.size % 5],
                            colorHex = listOf(0xFF00E676, 0xFF00E5FF, 0xFFFF6B6B, 0xFFFFB300)[state.layers.size % 4],
                            keyframes = listOf(
                                MotionKeyframe(timeSec = 0f, scale = 0.5f, opacity = 0.5f),
                                MotionKeyframe(timeSec = state.durationSec / 2f, scale = 1.1f, rotationDeg = 180f, opacity = 1f),
                                MotionKeyframe(timeSec = state.durationSec, scale = 0.5f, rotationDeg = 360f, opacity = 0.5f),
                            ),
                        )
                        pushState(state.copy(layers = state.layers + newLayer))
                        selectedLayerIdx = state.layers.lastIndex
                    },
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add Layer", tint = MotionEmerald)
                }
            }
        }

        // Layer Strip
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            items(state.layers.size) { idx ->
                val layer = state.layers[idx]
                FilterChip(
                    selected = idx == safeIdx,
                    onClick = { selectedLayerIdx = idx },
                    label = { Text(layer.name, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MotionEmerald.copy(alpha = 0.22f),
                        selectedLabelColor = MotionEmerald,
                    ),
                )
            }
        }

        // Keyframe Timeline & Curve Panel
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = !showCurveTab,
                        onClick = { showCurveTab = false },
                        label = { Text("Keyframes (${activeLayer.keyframes.size})") },
                    )
                    FilterChip(
                        selected = showCurveTab,
                        onClick = { showCurveTab = true },
                        label = { Text("Easing Curve") },
                    )
                    Spacer(Modifier.weight(1f))
                    if (state.layers.size > 1) {
                        IconButton(
                            onClick = {
                                val next = state.layers.filterIndexed { i, _ -> i != safeIdx }
                                pushState(state.copy(layers = next))
                                selectedLayerIdx = (safeIdx - 1).coerceAtLeast(0)
                            },
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = s.actionDelete, tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp))
                        }
                    }
                }

                if (!showCurveTab) {
                    // Keyframe diamond track
                    Slider(
                        value = playheadSec.coerceIn(0f, state.durationSec),
                        onValueChange = { playheadSec = it; isPlaying = false },
                        valueRange = 0f..state.durationSec,
                        colors = SliderDefaults.colors(thumbColor = MotionEmerald, activeTrackColor = MotionEmerald),
                        modifier = Modifier.height(22.dp),
                    )
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp),
                    ) {
                        drawLine(
                            color = Color(0xFF2E384F),
                            start = Offset(0f, size.height / 2f),
                            end = Offset(size.width, size.height / 2f),
                            strokeWidth = 3f,
                        )
                        activeLayer.keyframes.forEach { kf ->
                            val x = (kf.timeSec / state.durationSec).coerceIn(0f, 1f) * size.width
                            val d = 8.dp.toPx()
                            val p = Path().apply {
                                moveTo(x, size.height / 2f - d)
                                lineTo(x + d, size.height / 2f)
                                lineTo(x, size.height / 2f + d)
                                lineTo(x - d, size.height / 2f)
                                close()
                            }
                            drawPath(p, color = MotionEmerald)
                        }
                    }
                    // Glow + Color Swatches
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0xFF00E676L, 0xFF00E5FFL, 0xFFFF6B6BL, 0xFFFFB300L, 0xFFF4F7FCL).forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (activeLayer.colorHex == hex) 2.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape,
                                    )
                                    .clickable {
                                        updateActiveLayer { it.copy(colorHex = hex) }
                                    },
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Glow", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = activeLayer.glowIntensity,
                            onValueChange = { v -> updateActiveLayer { it.copy(glowIntensity = v) } },
                            colors = SliderDefaults.colors(thumbColor = MotionEmerald, activeTrackColor = MotionEmerald),
                            modifier = Modifier.weight(1f).height(24.dp),
                        )
                    }
                } else {
                    // Interactive Easing Graph Editor
                    val easing = EasingPreset.fromLabel(activeLayer.easingLabel)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianDeep)
                                .padding(10.dp),
                        ) {
                            val w = size.width
                            val h = size.height
                            drawLine(Color(0x28FFFFFF), Offset(0f, h), Offset(w, 0f), 1.5f)
                            val path = Path()
                            for (i in 0..40) {
                                val t = i / 40f
                                val y = h - (easing.transform(t) * h)
                                val x = t * w
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, color = MotionEmerald, style = Stroke(width = 4f, cap = StrokeCap.Round))
                            val liveT = (playheadSec / state.durationSec).coerceIn(0f, 1f)
                            drawCircle(
                                color = Color.White,
                                radius = 6f,
                                center = Offset(liveT * w, h - easing.transform(liveT) * h),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Interpolation Curve", style = MaterialTheme.typography.labelLarge, color = MotionEmerald)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(EasingPreset.entries) { preset ->
                                    FilterChip(
                                        selected = activeLayer.easingLabel == preset.label,
                                        onClick = { updateActiveLayer { it.copy(easingLabel = preset.label) } },
                                        label = { Text(preset.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MotionEmerald.copy(alpha = 0.22f),
                                            selectedLabelColor = MotionEmerald,
                                        ),
                                    )
                                }
                            }
                        }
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
            studioType = StudioType.MOTION,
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
                        subtitle = "${activeLayer.easingLabel} • $quality • ${state.layers.size} Layers",
                        drawableName = "img_tpl_motion",
                        accentHex = 0xFF00E676,
                        ratioLabel = "1:1",
                    )
                    isExporting = false
                    exportMessage = if (ok) s.exportSuccess else s.exportFailed
                }
            },
        )
    }
}

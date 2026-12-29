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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AspectRatioPreset
import com.example.data.CanvasElement
import com.example.data.CanvasElementKind
import com.example.data.CanvasProjectState
import com.example.data.CanvasShapeKind
import com.example.data.ProjectEntity
import com.example.data.StudioCatalog
import com.example.data.StudioJson
import com.example.data.StudioType
import com.example.export.GalleryExporter
import com.example.ui.components.EditorTopBar
import com.example.ui.components.ExportModalDialog
import com.example.ui.components.RenameProjectDialog
import com.example.ui.theme.DesignCoral
import com.example.ui.theme.LocalStudioStrings
import com.example.ui.theme.ObsidianDeep
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class CanvasTool(val label: String, val icon: ImageVector) {
    TEXT("Text", Icons.Default.TextFields),
    SHAPES("Shapes", Icons.Default.Category),
    PHOTO("Photo", Icons.Default.AddPhotoAlternate),
    BG("Back", Icons.Default.Gradient),
    STYLE("Style", Icons.Default.Tune),
    LAYERS("Layers", Icons.Default.Layers),
    RATIO("Ratio", Icons.Default.AspectRatio),
}

private val canvasGradients = listOf(
    Pair(0xFF1F2247L, 0xFFE86A58L),
    Pair(0xFF0B0D12L, 0xFF007B8FL),
    Pair(0xFF0A241AL, 0xFF00A859L),
    Pair(0xFF2B122EL, 0xFFFF6B6BL),
    Pair(0xFF2E1E06L, 0xFFFFB300L),
)

@Composable
fun CanvasEditorScreen(
    project: ProjectEntity,
    showGridSnap: Boolean,
    defaultExportQuality: String,
    onSaveProject: (ProjectEntity) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalStudioStrings.current

    var projectTitle by remember(project.id) { mutableStateOf(project.title) }
    var state by remember(project.id) { mutableStateOf(StudioJson.decodeCanvas(project.payloadJson)) }
    val undoStack = remember { mutableStateListOf<CanvasProjectState>() }
    val redoStack = remember { mutableStateListOf<CanvasProjectState>() }
    var selectedElementId by remember { mutableStateOf(state.elements.firstOrNull()?.id) }
    var activeTool by remember { mutableStateOf(CanvasTool.TEXT) }
    var showRename by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var exportMessage by remember { mutableStateOf<String?>(null) }

    fun pushState(next: CanvasProjectState) {
        undoStack.add(state)
        if (undoStack.size > 20) undoStack.removeAt(0)
        redoStack.clear()
        state = next
    }

    fun persistNow(currTitle: String = projectTitle, currState: CanvasProjectState = state) {
        onSaveProject(
            project.copy(
                title = currTitle,
                metaLabel = "${currState.ratioLabel} • ${currState.elements.size} Layers",
                payloadJson = StudioJson.encodeCanvas(currState),
            ),
        )
    }

    LaunchedEffect(state, projectTitle) { persistNow() }

    val selectedElement = state.elements.firstOrNull { it.id == selectedElementId }

    fun updateSelected(transform: (CanvasElement) -> CanvasElement) {
        val id = selectedElementId ?: return
        state = state.copy(elements = state.elements.map { if (it.id == id) transform(it) else it })
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val el = CanvasElement(
                kind = CanvasElementKind.IMAGE,
                label = "Photo",
                imageUri = uri.toString(),
                xFraction = 0.5f,
                yFraction = 0.5f,
                scale = 1.0f,
            )
            pushState(state.copy(elements = state.elements + el))
            selectedElementId = el.id
        }
    }

    BackHandler { persistNow(); onBack() }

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
            accentColor = DesignCoral,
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

        // Interactive Layered Artboard
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(ratioValue, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(state.bgStartHex), Color(state.bgEndHex)),
                        ),
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp)),
            ) {
                val density = LocalDensity.current
                val boardWPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val boardHPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

                if (state.useArtworkBg) {
                    val res = StudioCatalog.drawableResByName(state.bgDrawableName)
                    AsyncImage(
                        model = res,
                        contentDescription = "Artboard background",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // Subtle legibility scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x26000000)),
                )

                // Snap guidelines
                if (showGridSnap && selectedElement != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawLine(
                            Color.White.copy(alpha = 0.22f),
                            Offset(size.width / 2f, 0f),
                            Offset(size.width / 2f, size.height),
                            1.5f,
                        )
                        drawLine(
                            Color.White.copy(alpha = 0.22f),
                            Offset(0f, size.height / 2f),
                            Offset(size.width, size.height / 2f),
                            1.5f,
                        )
                    }
                }

                // Draggable Elements
                state.elements.forEach { el ->
                    val isSelected = el.id == selectedElementId
                    var itemW by remember { mutableStateOf(0f) }
                    var itemH by remember { mutableStateOf(0f) }

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (el.xFraction * boardWPx - itemW / 2f).roundToInt(),
                                    y = (el.yFraction * boardHPx - itemH / 2f).roundToInt(),
                                )
                            }
                            .graphicsLayer {
                                scaleX = el.scale
                                scaleY = el.scale
                                rotationZ = el.rotationDeg
                            }
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) DesignCoral else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .pointerInput(el.id, boardWPx, boardHPx) {
                                detectDragGestures(
                                    onDragStart = { selectedElementId = el.id },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val nx = (el.xFraction + dragAmount.x / boardWPx).coerceIn(0.08f, 0.92f)
                                        val ny = (el.yFraction + dragAmount.y / boardHPx).coerceIn(0.08f, 0.92f)
                                        val snappedX = if (showGridSnap && kotlin.math.abs(nx - 0.5f) < 0.025f) 0.5f else nx
                                        val snappedY = if (showGridSnap && kotlin.math.abs(ny - 0.5f) < 0.025f) 0.5f else ny
                                        state = state.copy(
                                            elements = state.elements.map {
                                                if (it.id == el.id) it.copy(xFraction = snappedX, yFraction = snappedY)
                                                else it
                                            },
                                        )
                                    },
                                )
                            }
                            .clickable { selectedElementId = el.id }
                            .padding(6.dp),
                    ) {
                        when (el.kind) {
                            CanvasElementKind.TEXT -> {
                                val bgModifier = if (el.bgHex != 0L) {
                                    Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(el.bgHex))
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                } else Modifier
                                Text(
                                    text = el.text,
                                    color = Color(el.colorHex),
                                    fontSize = el.fontSizeSp.sp,
                                    fontWeight = if (el.bold) FontWeight.Bold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    lineHeight = (el.fontSizeSp * 1.12f).sp,
                                    modifier = bgModifier,
                                )
                            }
                            CanvasElementKind.SHAPE -> {
                                CanvasShapeItem(
                                    kind = el.shapeKind,
                                    color = Color(el.colorHex),
                                    modifier = Modifier.size(64.dp),
                                )
                            }
                            CanvasElementKind.IMAGE -> {
                                AsyncImage(
                                    model = el.imageUri ?: StudioCatalog.drawableResByName(el.drawableName),
                                    contentDescription = el.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(110.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Row for Selected Element
        if (selectedElement != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Selected: ${selectedElement.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = DesignCoral,
                )
                Row {
                    IconButton(
                        onClick = {
                            val list = state.elements.toMutableList()
                            list.removeAll { it.id == selectedElement.id }
                            list.add(selectedElement)
                            pushState(state.copy(elements = list))
                        },
                    ) {
                        Icon(Icons.Default.FlipToFront, contentDescription = "Bring Forward", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(
                        onClick = {
                            val copy = selectedElement.copy(
                                id = java.util.UUID.randomUUID().toString(),
                                xFraction = (selectedElement.xFraction + 0.06f).coerceAtMost(0.88f),
                                yFraction = (selectedElement.yFraction + 0.06f).coerceAtMost(0.88f),
                            )
                            pushState(state.copy(elements = state.elements + copy))
                            selectedElementId = copy.id
                        },
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = s.actionDuplicate, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurface)
                    }
                    IconButton(
                        onClick = {
                            pushState(state.copy(elements = state.elements.filterNot { it.id == selectedElement.id }))
                            selectedElementId = state.elements.firstOrNull()?.id
                        },
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = s.actionDelete, modifier = Modifier.size(18.dp), tint = Color(0xFFFF5252))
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
                    .height(114.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                when (activeTool) {
                    CanvasTool.TEXT -> {
                        if (selectedElement?.kind == CanvasElementKind.TEXT) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = selectedElement.text,
                                    onValueChange = { txt -> updateSelected { it.copy(text = txt) } },
                                    label = { Text("Edit Text Layer") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().height(54.dp),
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(listOf(0xFFFFFFFFL, 0xFF0B0D12L, 0xFFFFB300L, 0xFF00E5FFL, 0xFFFF6B6BL, 0xFF00E676L)) { hex ->
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                                .border(
                                                    width = if (selectedElement.colorHex == hex) 2.dp else 1.dp,
                                                    color = Color.White.copy(alpha = 0.6f),
                                                    shape = CircleShape,
                                                )
                                                .clickable { updateSelected { it.copy(colorHex = hex) } },
                                        )
                                    }
                                    item {
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                val el = CanvasElement(
                                                    kind = CanvasElementKind.TEXT,
                                                    label = "Text",
                                                    text = "NEW TEXT",
                                                    xFraction = 0.5f,
                                                    yFraction = 0.52f,
                                                    colorHex = 0xFFFFFFFF,
                                                    fontSizeSp = 24f,
                                                )
                                                pushState(state.copy(elements = state.elements + el))
                                                selectedElementId = el.id
                                            },
                                            label = { Text("+ Add Text") },
                                        )
                                    }
                                }
                            }
                        } else {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    val el = CanvasElement(
                                        kind = CanvasElementKind.TEXT,
                                        label = "Headline",
                                        text = "CREATE NOW",
                                        xFraction = 0.5f,
                                        yFraction = 0.5f,
                                        colorHex = 0xFFFFFFFF,
                                        fontSizeSp = 28f,
                                    )
                                    pushState(state.copy(elements = state.elements + el))
                                    selectedElementId = el.id
                                },
                                label = { Text("+ Add Headline Text") },
                            )
                        }
                    }

                    CanvasTool.SHAPES -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(CanvasShapeKind.entries) { kind ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            val el = CanvasElement(
                                                kind = CanvasElementKind.SHAPE,
                                                label = kind.label,
                                                shapeKind = kind,
                                                xFraction = 0.5f,
                                                yFraction = 0.5f,
                                                colorHex = 0xFFFF6B6B,
                                            )
                                            pushState(state.copy(elements = state.elements + el))
                                            selectedElementId = el.id
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        CanvasShapeItem(kind, DesignCoral, Modifier.size(30.dp))
                                        Text(kind.label, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    CanvasTool.PHOTO -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Pick from Gallery") },
                                modifier = Modifier.testTag("canvas_pick_photo_button"),
                            )
                        }
                    }

                    CanvasTool.BG -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            item {
                                FilterChip(
                                    selected = state.useArtworkBg,
                                    onClick = { pushState(state.copy(useArtworkBg = !state.useArtworkBg)) },
                                    label = { Text(if (state.useArtworkBg) "Art BG: ON" else "Art BG: OFF") },
                                )
                            }
                            items(canvasGradients) { (start, end) ->
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Brush.linearGradient(listOf(Color(start), Color(end))))
                                        .border(
                                            width = if (!state.useArtworkBg && state.bgStartHex == start) 2.dp else 1.dp,
                                            color = Color.White.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .clickable {
                                            pushState(state.copy(useArtworkBg = false, bgStartHex = start, bgEndHex = end))
                                        },
                                )
                            }
                        }
                    }

                    CanvasTool.STYLE -> {
                        if (selectedElement != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Scale", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
                                    Slider(
                                        value = selectedElement.scale,
                                        onValueChange = { v -> updateSelected { it.copy(scale = v) } },
                                        valueRange = 0.4f..2.2f,
                                        colors = SliderDefaults.colors(thumbColor = DesignCoral, activeTrackColor = DesignCoral),
                                        modifier = Modifier.weight(1f).height(28.dp),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Rotate", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(56.dp))
                                    Slider(
                                        value = selectedElement.rotationDeg,
                                        onValueChange = { v -> updateSelected { it.copy(rotationDeg = v) } },
                                        valueRange = -180f..180f,
                                        colors = SliderDefaults.colors(thumbColor = DesignCoral, activeTrackColor = DesignCoral),
                                        modifier = Modifier.weight(1f).height(28.dp),
                                    )
                                }
                            }
                        } else {
                            Text("Tap any element on canvas to resize or rotate.", style = MaterialTheme.typography.bodySmall)
                        }
                    }

                    CanvasTool.LAYERS -> {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.elements.reversed(), key = { it.id }) { el ->
                                FilterChip(
                                    selected = el.id == selectedElementId,
                                    onClick = { selectedElementId = el.id },
                                    label = { Text(el.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DesignCoral.copy(alpha = 0.22f),
                                        selectedLabelColor = DesignCoral,
                                    ),
                                )
                            }
                        }
                    }

                    CanvasTool.RATIO -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = state.ratioLabel == preset.label,
                                    onClick = { pushState(state.copy(ratioLabel = preset.label)) },
                                    label = { Text(preset.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DesignCoral.copy(alpha = 0.22f),
                                        selectedLabelColor = DesignCoral,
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
            items(CanvasTool.entries) { tool ->
                val selected = tool == activeTool
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) DesignCoral.copy(alpha = 0.18f) else Color.Transparent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { activeTool = tool }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("canvas_tool_${tool.name.lowercase()}"),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = tool.label,
                            tint = if (selected) DesignCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = tool.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) DesignCoral else MaterialTheme.colorScheme.onSurfaceVariant,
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
            studioType = StudioType.DESIGN,
            isExporting = isExporting,
            exportMessage = exportMessage,
            defaultQuality = defaultExportQuality,
            onDismiss = { showExport = false },
            onConfirmExport = { quality ->
                isExporting = true
                scope.launch {
                    persistNow()
                    val width = when {
                        quality.startsWith("4K") -> 1440
                        quality.startsWith("720") -> 720
                        else -> 1080
                    }
                    val ok = GalleryExporter.exportCanvasProject(
                        context = context,
                        title = projectTitle,
                        state = state,
                        widthPx = width,
                    )
                    isExporting = false
                    exportMessage = if (ok) s.exportSuccess else s.exportFailed
                }
            },
        )
    }
}

@Composable
private fun CanvasShapeItem(
    kind: CanvasShapeKind,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f
        when (kind) {
            CanvasShapeKind.CIRCLE -> drawCircle(color, radius = r, center = Offset(cx, cy))
            CanvasShapeKind.ROUND_RECT -> drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.08f, h * 0.25f),
                size = Size(w * 0.84f, h * 0.5f),
                cornerRadius = CornerRadius(h * 0.25f, h * 0.25f),
            )
            CanvasShapeKind.BADGE -> {
                val p = Path()
                for (i in 0 until 20) {
                    val rad = if (i % 2 == 0) r else r * 0.7f
                    val a = i * Math.PI / 10.0 - Math.PI / 2.0
                    val x = cx + (cos(a) * rad).toFloat()
                    val y = cy + (sin(a) * rad).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                drawPath(p, color)
            }
            CanvasShapeKind.STAR -> {
                val p = Path()
                for (i in 0 until 10) {
                    val rad = if (i % 2 == 0) r else r * 0.44f
                    val a = i * Math.PI / 5.0 - Math.PI / 2.0
                    val x = cx + (cos(a) * rad).toFloat()
                    val y = cy + (sin(a) * rad).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                drawPath(p, color)
            }
            CanvasShapeKind.LINE -> drawRoundRect(
                color = color,
                topLeft = Offset(0f, cy - h * 0.06f),
                size = Size(w, h * 0.12f),
                cornerRadius = CornerRadius(4f, 4f),
            )
            CanvasShapeKind.FRAME -> drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.1f, h * 0.1f),
                size = Size(w * 0.8f, h * 0.8f),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = w * 0.09f),
            )
        }
    }
}

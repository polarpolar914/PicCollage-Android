// Based on MainActivity.kt from PicCollage for Android, Copyright 2026 tailgunnerx.
// Modified in 2026 by polarpolar914 for My Collage: new editor layout and photo import. See NOTICE.
// SPDX-License-Identifier: Apache-2.0
package com.tailgunnerx.piccollage

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.roundToInt

/** Tools whose options appear in the panel under the collage. */
private enum class Tool(@StringRes val label: Int, val icon: ImageVector) {
    LAYOUT(R.string.tool_layout, LayoutIcon),
    RATIO(R.string.tool_ratio, RatioIcon),
    SPACING(R.string.tool_spacing, SpacingIcon),
    BACKGROUND(R.string.tool_background, BackgroundIcon),
    STICKERS(R.string.tool_stickers, StickerIcon)
}

/** The panel keeps one height so the collage never changes size when switching tools. */
private val PANEL_HEIGHT = 156.dp

/** Size of the photo under the finger while it is moved, relative to its cell. */
private const val DRAG_PREVIEW_SCALE = 0.6f

/** How far from a line between cells a finger still grabs it. */
private val LINE_REACH = 16.dp

/** What Undo goes back to. [addedCell] is the cell a new line made, or null when a line was moved. */
private class LineEdit(val layout: CollageType, val freeCells: List<CellRect>?, val addedCell: Int?)

private val ImagesOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

private val RainbowBrush = Brush.sweepGradient(
    listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
)

@Composable
fun EditorScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var settings by remember { mutableStateOf(SettingsStore.load(context)) }
    var showSettings by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    val customGrid = remember { SettingsStore.loadCustomGrid(context) }

    // Persist the custom grid (debounced, since dragging lines fires many updates).
    LaunchedEffect(customGrid) {
        snapshotFlow { listOf(customGrid.cols, customGrid.rows, customGrid.colStops.toList(), customGrid.rowStops.toList()) }
            .collectLatest {
                delay(400)
                SettingsStore.saveCustomGrid(context, customGrid)
            }
    }

    var tool by remember { mutableStateOf(Tool.LAYOUT) }
    var layout by remember { mutableStateOf(CollageType.GRID_2X2) }
    val photos = remember { mutableStateListOf<PhotoState?>() }

    // Cells of the Free layout, which any other layout turns into when a line is moved or added.
    var freeCells by remember { mutableStateOf<List<CellRect>?>(null) }
    val lineEdits = remember { mutableStateListOf<LineEdit>() }
    var wholeLines by remember { mutableStateOf(true) }
    // While a line is being added, tapping a cell splits it: true for a vertical line.
    var addingLine by remember { mutableStateOf<Boolean?>(null) }

    var selectedPhoto by remember { mutableStateOf<Int?>(null) }
    var isSwapping by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var importProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    var spacing by remember { mutableStateOf(BorderSpacing()) }
    var linkSpacing by remember { mutableStateOf(true) }
    var borderStyle by remember { mutableStateOf<BorderStyle>(BorderStyle.SolidColor(Color.White)) }
    var previewWidthDp by remember { mutableStateOf(320f) }

    // Session-only decorations (not persisted for privacy).
    var title by remember { mutableStateOf(TitleDecoration()) }
    var showTitleDialog by remember { mutableStateOf(false) }
    val stickers = remember { mutableStateListOf<StickerItem>() }
    var nextStickerId by remember { mutableLongStateOf(1L) }
    var selectedStickerId by remember { mutableStateOf<Long?>(null) }

    // The Auto layout is arranged for the chosen canvas shape, or a square when the canvas follows the photos.
    val layoutTargetRatio = if (settings.aspect == AspectRatioOption.AUTO) 1f else settings.effectiveRatio()
    val loadedAspects = photos.filterNotNull().map { it.aspect }
    val cells = cellsFor(layout, customGrid, loadedAspects, layoutTargetRatio, freeCells)
    val shownPhotos = List(cells.size) { photos.getOrNull(it) }
    val photoCount = shownPhotos.count { it != null }
    // Editing lines keeps the canvas shape, so the collage does not resize under the finger.
    var heldRatio by remember(loadedAspects, settings.aspect, spacing, title.isActive, title.effectiveStripFraction) {
        mutableStateOf<Float?>(null)
    }
    val autoRatio = heldRatio ?: computeAutoCanvasRatio(
        cells = cells,
        photoAspects = shownPhotos.map { it?.aspect },
        spacing = spacing,
        referenceWidth = previewWidthDp,
        hasTitle = title.isActive,
        titleStripFraction = title.effectiveStripFraction
    )
    val activePhoto = selectedPhoto?.takeIf { shownPhotos.getOrNull(it) != null }

    fun toast(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    fun clearPhotoSelection() {
        selectedPhoto = null
        isSwapping = false
    }

    fun updateSettings(next: AppSettings) {
        if (next.scaleMode != settings.scaleMode) {
            photos.forEach { it?.apply { scaleModeOverride = null; resetView() } }
        }
        settings = next
        SettingsStore.save(context, next)
    }

    /** Loads [uris] in order and returns the photos that could be opened. */
    suspend fun load(uris: List<Uri>, maxDim: Int): List<PhotoState> {
        importProgress = 0 to uris.size
        try {
            val loaded = uris.mapIndexedNotNull { i, uri ->
                val bitmap = withContext(Dispatchers.IO) {
                    try {
                        decodeSampledBitmap(context, uri, maxDim)
                    } catch (_: IOException) {
                        null
                    } catch (_: SecurityException) {
                        null
                    } catch (_: OutOfMemoryError) {
                        null
                    }
                }
                importProgress = (i + 1) to uris.size
                bitmap?.let(::PhotoState)
            }
            if (loaded.size < uris.size) toast(context.getString(R.string.photos_failed, uris.size - loaded.size))
            return loaded
        } finally {
            importProgress = null
        }
    }

    // Fills one cell, or replaces the photo in it.
    var cellToFill by remember { mutableStateOf(-1) }
    val cellPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        val target = cellToFill
        if (uri != null && target >= 0) {
            scope.launch {
                val photo = load(listOf(uri), decodeSizeFor(photoCount + 1)).firstOrNull() ?: return@launch
                if (target < photos.size) {
                    photos[target] = photo
                } else {
                    // Auto has one cell per photo, so it never has gaps.
                    if (layout != CollageType.AUTO_ROWS) while (photos.size < target) photos.add(null)
                    if (photos.size < MAX_PHOTOS) photos.add(photo)
                }
            }
        }
    }

    // Fills empty cells, or switches to a layout that fits every photo.
    val photosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)
    ) { picked: List<Uri> ->
        val room = MAX_PHOTOS - photoCount
        if (picked.isNotEmpty() && room > 0) {
            scope.launch {
                // Some pickers ignore the limit, so apply it here too.
                val uris = picked.take(room)
                val loaded = load(uris, decodeSizeFor(photoCount + uris.size))
                val plan = planAddPhotos(photos.toList(), cells.size, layout, loaded)
                photos.clear()
                photos.addAll(plan.slots)
                if (plan.layout != layout) lineEdits.clear()
                layout = plan.layout
                addingLine = null
                clearPhotoSelection()
                if (picked.size > room) toast(context.getString(R.string.photos_limit, MAX_PHOTOS))
            }
        }
    }

    fun addPhotos() {
        when {
            importProgress != null -> Unit
            photoCount >= MAX_PHOTOS -> toast(context.getString(R.string.photos_limit, MAX_PHOTOS))
            else -> photosPicker.launch(ImagesOnly)
        }
    }

    fun pickForCell(index: Int) {
        if (importProgress != null) return
        cellToFill = index
        cellPicker.launch(ImagesOnly)
    }

    fun swapCells(from: Int, to: Int) {
        val swapped = swapSlots(photos.toList(), from, to)
        photos.clear()
        photos.addAll(swapped)
        selectedPhoto = to
        isSwapping = false
    }

    fun editLines(next: List<CellRect>, addedCell: Int? = null, isNewEdit: Boolean = true) {
        if (isNewEdit) lineEdits.add(LineEdit(layout, freeCells, addedCell))
        heldRatio = autoRatio
        layout = CollageType.FREE
        freeCells = next
    }

    fun addLine(index: Int, vertical: Boolean) {
        if (importProgress != null) return
        val split = splitCell(cells, index, vertical)
        if (split == null) {
            toast(
                if (cells.size >= MAX_PHOTOS) context.getString(R.string.cells_limit, MAX_PHOTOS)
                else context.getString(R.string.cell_too_small)
            )
            return
        }
        val slots = insertSlot(photos.toList(), index + 1)
        photos.clear()
        photos.addAll(slots)
        editLines(split, addedCell = index + 1)
    }

    fun undoLine() {
        if (importProgress != null) return
        val edit = lineEdits.removeLastOrNull() ?: return
        if (edit.addedCell != null) {
            val slots = removeSlot(photos.toList(), edit.addedCell)
            photos.clear()
            photos.addAll(slots)
        }
        if (edit.layout == CollageType.AUTO_ROWS) photos.removeAll { it == null }
        layout = edit.layout
        freeCells = edit.freeCells
        heldRatio = null
        clearPhotoSelection()
    }

    fun selectLayout(type: CollageType) {
        addingLine = null
        if (type == layout) return
        if (type == CollageType.FREE && freeCells == null) freeCells = cells
        val slots = when (type) {
            CollageType.AUTO_ROWS -> photos.filterNotNull()
            else -> closeGapsFor(photos.toList(), cellsFor(type, customGrid, freeCells = freeCells).size)
        }
        photos.clear()
        photos.addAll(slots)
        lineEdits.clear()
        layout = type
        heldRatio = null
    }

    fun tapCell(index: Int) {
        val from = activePhoto
        val line = addingLine
        when {
            line != null -> addLine(index, line)
            isSwapping && from != null -> swapCells(from, index)
            shownPhotos[index] == null -> if (photoCount == 0) addPhotos() else pickForCell(index)
            else -> selectedPhoto = if (index == from) null else index
        }
    }

    fun save() {
        val emptyCells = cells.size - photoCount
        if (emptyCells > 0) {
            toast(context.getString(R.string.fill_empty_cells, emptyCells))
            return
        }
        scope.launch {
            isSaving = true
            try {
                val uri = renderAndSaveCollage(
                    context = context,
                    cells = cells,
                    photos = shownPhotos.filterNotNull().map { it.toPhotoData(settings.scaleMode) },
                    outputSize = settings.outputSize(autoRatio = autoRatio),
                    spacing = spacing,
                    cornerRadius = settings.cornerRadius,
                    previewWidthDp = previewWidthDp,
                    borderStyle = borderStyle,
                    decorations = CollageDecorations(title, stickers.toList())
                )
                toast(
                    if (uri != null) context.getString(R.string.saved, GALLERY_FOLDER)
                    else context.getString(R.string.save_failed)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                toast(context.getString(R.string.save_failed))
            } catch (_: OutOfMemoryError) {
                toast(context.getString(R.string.save_failed))
            } finally {
                isSaving = false
            }
        }
    }

    /** Starts a new collage. Export size and photo placement are app settings, so they stay. */
    fun resetCollage() {
        photos.clear()
        stickers.clear()
        selectedStickerId = null
        title = TitleDecoration()
        layout = CollageType.GRID_2X2
        freeCells = null
        lineEdits.clear()
        wholeLines = true
        addingLine = null
        customGrid.changeCols(3)
        customGrid.changeRows(3)
        customGrid.resetLines()
        spacing = BorderSpacing()
        linkSpacing = true
        borderStyle = BorderStyle.SolidColor(Color.White)
        val defaults = AppSettings()
        updateSettings(
            settings.copy(
                aspect = defaults.aspect,
                customW = defaults.customW,
                customH = defaults.customH,
                cornerRadius = defaults.cornerRadius
            )
        )
        tool = Tool.LAYOUT
        clearPhotoSelection()
    }

    // Android 9 and older need permission to write to the gallery.
    val writePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) save() else toast(context.getString(R.string.storage_needed))
    }

    BackHandler(enabled = activePhoto != null) { clearPhotoSelection() }
    BackHandler(enabled = addingLine != null) { addingLine = null }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Dark800,
            title = { Text(stringResource(R.string.reset_question), color = White, fontSize = 18.sp) },
            text = { Text(stringResource(R.string.reset_message), color = Subtle, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = { showResetDialog = false; resetCollage() }) {
                    Text(stringResource(R.string.reset_collage), color = Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text(stringResource(R.string.cancel), color = AccentLight) }
            }
        )
    }

    if (showSettings) {
        SettingsDialog(
            settings = settings,
            autoRatio = autoRatio,
            onChange = { updateSettings(it) },
            onDismiss = { showSettings = false }
        )
    }

    if (showTitleDialog) {
        TitleEditorDialog(
            initialTitle = title,
            borderStyle = borderStyle,
            onApply = {
                if (!it.isActive) {
                    // Stickers on the title strip move back onto the photos.
                    stickers.forEachIndexed { i, s -> if (s.y < 0.03f) stickers[i] = s.copy(y = 0.03f) }
                }
                title = it
                showTitleDialog = false
            },
            onDismiss = { showTitleDialog = false }
        )
    }

    val preview: @Composable (Modifier) -> Unit = { modifier ->
        BoxWithConstraints(
            modifier = modifier
                .pointerInput(Unit) { detectTapGestures { clearPhotoSelection() } }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            val ratio = settings.effectiveRatio(autoRatio)
            val previewWidth = min(maxWidth, maxHeight * ratio)
            SideEffect { previewWidthDp = previewWidth.value }
            Box(
                modifier = Modifier
                    .width(previewWidth)
                    .aspectRatio(ratio)
                    .clipToBounds()
            ) {
                CollagePreview(
                    cells = cells,
                    photos = shownPhotos,
                    defaultScaleMode = settings.scaleMode,
                    spacing = spacing,
                    cornerRadius = settings.cornerRadius,
                    borderStyle = borderStyle,
                    decorations = CollageDecorations(title, stickers.toList()),
                    selectedPhoto = activePhoto,
                    onTapCell = { tapCell(it) },
                    onDragStart = { clearPhotoSelection() },
                    onSwapCells = { from, to -> swapCells(from, to); clearPhotoSelection() },
                    onEditTitle = { showTitleDialog = true },
                    customGrid = customGrid.takeIf { layout == CollageType.CUSTOM && tool == Tool.LAYOUT },
                    wholeLines = wholeLines,
                    showLineHandles = layout == CollageType.FREE && tool == Tool.LAYOUT && activePhoto == null,
                    onMoveLine = { next: List<CellRect>, isNewEdit: Boolean ->
                        clearPhotoSelection()
                        editLines(next, isNewEdit = isNewEdit)
                    }.takeIf { importProgress == null }
                )
                if (tool == Tool.STICKERS && activePhoto == null && stickers.isNotEmpty()) {
                    StickerLayer(
                        spacing = spacing,
                        title = title,
                        stickers = stickers,
                        selectedId = selectedStickerId,
                        onSelect = { selectedStickerId = it }
                    )
                }
            }
            val progress = importProgress
            if (progress != null) {
                LoadingBadge(progress.first, progress.second)
            } else if (photoCount == 0 && addingLine == null) {
                AddPhotosButton(onClick = { addPhotos() })
            }
        }
    }

    val controls: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(Dark800)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
        ) {
            Box(Modifier.fillMaxWidth().height(PANEL_HEIGHT), contentAlignment = Alignment.Center) {
                val photo = activePhoto?.let { shownPhotos[it] }
                if (activePhoto != null && photo != null) {
                    PhotoPanel(
                        isFit = photo.effectiveMode(settings.scaleMode) == PhotoScaleMode.FIT,
                        isSwapping = isSwapping,
                        onToggleFit = {
                            val isFit = photo.effectiveMode(settings.scaleMode) == PhotoScaleMode.FIT
                            photo.scaleModeOverride = if (isFit) PhotoScaleMode.FILL else PhotoScaleMode.FIT
                            photo.resetView()
                        },
                        onRotate = { photo.rotate() },
                        onSwap = { isSwapping = !isSwapping },
                        onReplace = { isSwapping = false; pickForCell(activePhoto) },
                        onRemove = {
                            if (layout == CollageType.AUTO_ROWS) photos.removeAt(activePhoto) else photos[activePhoto] = null
                            clearPhotoSelection()
                        },
                        onClose = { clearPhotoSelection() }
                    )
                } else when (tool) {
                    Tool.LAYOUT -> LayoutPanel(
                        selected = layout,
                        customGrid = customGrid,
                        cellsOf = { cellsFor(it, customGrid, loadedAspects, layoutTargetRatio, freeCells ?: cells) },
                        onSelect = { selectLayout(it) },
                        addingLine = addingLine,
                        onAddingLine = { addingLine = it },
                        wholeLines = wholeLines,
                        onWholeLines = { wholeLines = it },
                        onUndo = { undoLine() }.takeIf { lineEdits.isNotEmpty() }
                    )
                    Tool.RATIO -> RatioPanel(
                        settings = settings,
                        autoRatio = autoRatio,
                        onChange = { next ->
                            if (next.aspect == AspectRatioOption.AUTO && layout == CollageType.CUSTOM && photoCount > 0) {
                                customGrid.fitStopsToPhotos(shownPhotos.map { it?.aspect })
                            }
                            updateSettings(next)
                        }
                    )
                    Tool.SPACING -> SpacingPanel(
                        spacing = spacing,
                        linked = linkSpacing,
                        cornerRadius = settings.cornerRadius,
                        onSpacing = { spacing = it },
                        onLinked = {
                            linkSpacing = it
                            if (it) spacing = BorderSpacing(spacing.outer, spacing.outer, spacing.outer)
                        },
                        onCornerRadius = { updateSettings(settings.copy(cornerRadius = it)) }
                    )
                    Tool.BACKGROUND -> BackgroundPanel(borderStyle, onChange = { borderStyle = it })
                    Tool.STICKERS -> InlineStickerBar(
                        stickers = stickers,
                        onAddSticker = { content ->
                            val offset = (stickers.size % 5 - 2) * 0.04f
                            val item = StickerItem(id = nextStickerId++, content = content, x = 0.5f + offset, y = 0.5f + offset)
                            stickers.add(item)
                            selectedStickerId = item.id
                        },
                        onClearStickers = {
                            stickers.clear()
                            selectedStickerId = null
                        }
                    )
                }
            }
            HorizontalDivider(color = Dark700)
            ToolBar(
                selected = tool.takeIf { activePhoto == null },
                hasTitle = title.isActive,
                onAddPhotos = { addPhotos() },
                onTitle = { clearPhotoSelection(); showTitleDialog = true },
                onSelect = { clearPhotoSelection(); addingLine = null; tool = it }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Dark900)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
    ) {
        TopBar(
            canSave = photoCount > 0 && !isSaving && importProgress == null,
            isSaving = isSaving,
            canReset = !isSaving && importProgress == null,
            onReset = {
                // Ask first when there is work that would be lost.
                if (photos.any { it != null } || title.isActive || stickers.isNotEmpty()) showResetDialog = true
                else resetCollage()
            },
            onSettings = { showSettings = true },
            onSave = {
                val needsPermission = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
                if (needsPermission) writePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else save()
            }
        )
        // On a phone held sideways the tools go beside the collage, which would otherwise be tiny.
        val configuration = LocalConfiguration.current
        if (configuration.screenHeightDp < 480 && configuration.screenWidthDp > configuration.screenHeightDp) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                preview(Modifier.weight(1f).fillMaxHeight())
                controls(Modifier.weight(1f).align(Alignment.Bottom))
            }
        } else {
            preview(Modifier.weight(1f).fillMaxWidth())
            controls(Modifier.fillMaxWidth())
        }
    }
}

// ─── Bars ────────────────────────────────────────────────────────────────────

@Composable
private fun TopBar(
    canSave: Boolean,
    isSaving: Boolean,
    canReset: Boolean,
    onReset: () -> Unit,
    onSettings: () -> Unit,
    onSave: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .padding(start = 20.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.app_name),
            color = White,
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onReset,
            enabled = canReset,
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = Subtle, disabledContentColor = Subtle.copy(alpha = 0.4f))
        ) {
            Text(stringResource(R.string.reset_collage), fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        IconButton(onClick = onSettings) {
            Icon(SettingsIcon, stringResource(R.string.settings), tint = Subtle, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(4.dp))
        Button(
            onClick = onSave,
            enabled = canSave,
            contentPadding = PaddingValues(horizontal = 22.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = PrimaryAction,
                contentColor = OnPrimaryAction,
                disabledContainerColor = Dark700,
                disabledContentColor = Subtle
            )
        ) {
            if (isSaving) {
                CircularProgressIndicator(color = White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(R.string.save), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ToolBar(
    selected: Tool?,
    hasTitle: Boolean,
    onAddPhotos: () -> Unit,
    onTitle: () -> Unit,
    onSelect: (Tool) -> Unit
) {
    Row(Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 4.dp)) {
        ToolItem(AddPhotoIcon, R.string.tool_photos, White, Modifier.weight(1f).clickable(role = Role.Button, onClick = onAddPhotos))
        Tool.entries.forEach { tool ->
            val isSelected = tool == selected
            // Title opens its own editor, next to the other decoration tool.
            if (tool == Tool.STICKERS) {
                ToolItem(
                    TitleIcon, R.string.tool_title, if (hasTitle) AccentLight else Subtle,
                    Modifier.weight(1f).clickable(role = Role.Button, onClick = onTitle)
                )
            }
            ToolItem(
                tool.icon, tool.label, if (isSelected) AccentLight else Subtle,
                Modifier.weight(1f).selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tool) })
            )
        }
    }
}

@Composable
private fun ToolItem(icon: ImageVector, @StringRes label: Int, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(4.dp))
        Text(stringResource(label), color = color, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun AddPhotosButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 26.dp, vertical = 14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = PrimaryAction, contentColor = OnPrimaryAction)
    ) {
        Icon(AddPhotoIcon, contentDescription = null, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(R.string.add_photos), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.add_photos_hint, MAX_PHOTOS), fontSize = 12.sp)
        }
    }
}

@Composable
private fun LoadingBadge(done: Int, total: Int) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Dark800)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(color = AccentLight, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.loading_photos, done, total), color = White, fontSize = 14.sp)
    }
}

// ─── Panels ──────────────────────────────────────────────────────────────────

@Composable
private fun PhotoPanel(
    isFit: Boolean,
    isSwapping: Boolean,
    onToggleFit: () -> Unit,
    onRotate: () -> Unit,
    onSwap: () -> Unit,
    onReplace: () -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (isSwapping) R.string.swap_hint else R.string.photo_hint),
                color = if (isSwapping) AccentLight else Subtle,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onClose) {
                Icon(CloseIcon, stringResource(R.string.close), tint = Subtle, modifier = Modifier.size(20.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val item = Modifier.weight(1f)
            PhotoAction(if (isFit) ExpandFillIcon else FitInsideIcon, if (isFit) R.string.photo_fill else R.string.photo_fit, item, onClick = onToggleFit)
            PhotoAction(RotateIcon, R.string.photo_rotate, item, onClick = onRotate)
            PhotoAction(SwapIcon, R.string.photo_swap, item, highlighted = isSwapping, onClick = onSwap)
            PhotoAction(ReplaceIcon, R.string.photo_replace, item, onClick = onReplace)
            PhotoAction(DeleteIcon, R.string.remove, item, color = Danger, onClick = onRemove)
        }
    }
}

@Composable
private fun PhotoAction(
    icon: ImageVector,
    @StringRes label: Int,
    modifier: Modifier,
    color: Color = White,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlighted) Accent else Dark700)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(6.dp))
        Text(stringResource(label), color = color, fontSize = 12.sp, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun LayoutPanel(
    selected: CollageType,
    customGrid: CustomGridState,
    cellsOf: (CollageType) -> List<CellRect>,
    onSelect: (CollageType) -> Unit,
    addingLine: Boolean?,
    onAddingLine: (Boolean?) -> Unit,
    wholeLines: Boolean,
    onWholeLines: (Boolean) -> Unit,
    onUndo: (() -> Unit)?
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(CollageType.entries) { type ->
                val isSelected = type == selected
                Column(
                    modifier = Modifier
                        .width(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(type) })
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LayoutThumbnail(cells = cellsOf(type), isSelected = isSelected)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(type.labelRes),
                        color = if (isSelected) White else Subtle,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (addingLine != null) {
            Row(
                Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(if (addingLine) VerticalLineIcon else HorizontalLineIcon, null, tint = AccentLight, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.add_line_hint), color = AccentLight, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (onUndo != null) LineChip(R.string.undo, UndoIcon, onClick = onUndo)
                LineChip(R.string.done, highlighted = true, onClick = { onAddingLine(null) })
            }
        } else Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected == CollageType.CUSTOM) {
                Stepper(
                    label = stringResource(R.string.columns),
                    value = customGrid.cols,
                    onMinus = { customGrid.changeCols(customGrid.cols - 1) },
                    onPlus = { customGrid.changeCols(customGrid.cols + 1) },
                    minusEnabled = customGrid.cols > 1,
                    plusEnabled = customGrid.cols < CustomGridState.MAX_LINES
                )
                Stepper(
                    label = stringResource(R.string.rows),
                    value = customGrid.rows,
                    onMinus = { customGrid.changeRows(customGrid.rows - 1) },
                    onPlus = { customGrid.changeRows(customGrid.rows + 1) },
                    minusEnabled = customGrid.rows > 1,
                    plusEnabled = customGrid.rows < CustomGridState.MAX_LINES
                )
                TextLink(R.string.grid_even) { customGrid.resetLines() }
            }
            LineChip(R.string.add_line_vertical, VerticalLineIcon, onClick = { onAddingLine(true) })
            LineChip(R.string.add_line_horizontal, HorizontalLineIcon, onClick = { onAddingLine(false) })
            if (selected == CollageType.FREE) {
                if (onUndo != null) LineChip(R.string.undo, UndoIcon, iconOnly = true, onClick = onUndo)
                LineChip(R.string.line_piece, highlighted = !wholeLines, onClick = { onWholeLines(!wholeLines) })
            } else if (selected != CollageType.CUSTOM) {
                Text(stringResource(R.string.move_line_hint), color = Subtle, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun LineChip(
    @StringRes label: Int,
    icon: ImageVector? = null,
    highlighted: Boolean = false,
    iconOnly: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(if (highlighted) Accent else Dark700)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, stringResource(label).takeIf { iconOnly }, tint = White, modifier = Modifier.size(18.dp))
        if (!iconOnly) Text(stringResource(label), color = White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun RatioPanel(settings: AppSettings, autoRatio: Float, onChange: (AppSettings) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(AspectRatioOption.entries) { option ->
                AspectChip(
                    label = stringResource(option.labelRes),
                    ratioLabel = when (option) {
                        AspectRatioOption.AUTO -> stringResource(R.string.ratio_auto)
                        AspectRatioOption.CUSTOM -> "${settings.customW}:${settings.customH}"
                        else -> option.ratioLabel
                    },
                    ratio = settings.copy(aspect = option).effectiveRatio(autoRatio),
                    selected = settings.aspect == option,
                    onClick = { onChange(settings.copy(aspect = option)) }
                )
            }
        }
        if (settings.aspect == AspectRatioOption.CUSTOM) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stepper(
                    label = stringResource(R.string.width),
                    value = settings.customW,
                    onMinus = { onChange(settings.copy(customW = settings.customW - 1)) },
                    onPlus = { onChange(settings.copy(customW = settings.customW + 1)) },
                    minusEnabled = settings.customW > 1,
                    plusEnabled = settings.customW < AppSettings.CUSTOM_MAX
                )
                Stepper(
                    label = stringResource(R.string.height),
                    value = settings.customH,
                    onMinus = { onChange(settings.copy(customH = settings.customH - 1)) },
                    onPlus = { onChange(settings.copy(customH = settings.customH + 1)) },
                    minusEnabled = settings.customH > 1,
                    plusEnabled = settings.customH < AppSettings.CUSTOM_MAX
                )
            }
        }
    }
}

@Composable
private fun SpacingPanel(
    spacing: BorderSpacing,
    linked: Boolean,
    cornerRadius: Float,
    onSpacing: (BorderSpacing) -> Unit,
    onLinked: (Boolean) -> Unit,
    onCornerRadius: (Float) -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 6.dp)
    ) {
        if (linked) {
            SliderRow(stringResource(R.string.spacing_all), spacing.outer) { onSpacing(BorderSpacing(it, it, it)) }
        } else {
            SliderRow(stringResource(R.string.spacing_outer), spacing.outer) { onSpacing(spacing.copy(outer = it)) }
            SliderRow(stringResource(R.string.spacing_columns), spacing.horizontal) { onSpacing(spacing.copy(horizontal = it)) }
            SliderRow(stringResource(R.string.spacing_rows), spacing.vertical) { onSpacing(spacing.copy(vertical = it)) }
        }
        SliderRow(stringResource(R.string.corners), cornerRadius, onCornerRadius)
        TextLink(if (linked) R.string.spacing_split else R.string.spacing_link) { onLinked(!linked) }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = White, fontSize = 13.sp, modifier = Modifier.width(96.dp))
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = 0f..AppSettings.CORNER_MAX,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            colors = SliderDefaults.colors(thumbColor = AccentLight, activeTrackColor = AccentLight, inactiveTrackColor = Surface)
        )
        Text("${value.roundToInt()}", color = Subtle, fontSize = 13.sp, textAlign = TextAlign.End, modifier = Modifier.width(32.dp))
    }
}

private enum class BackgroundKind(@StringRes val label: Int) {
    SOLID(R.string.bg_solid), GRADIENT(R.string.bg_gradient), PATTERN(R.string.bg_pattern)
}

private val SolidColors = listOf(
    Color.White, Color(0xFFFFF4E0), Color(0xFFF6D6D6), Color(0xFFCFE6E1), Color(0xFFBFD4EA),
    Color(0xFFFFB74D), Color(0xFFF44336), Pink500, Purple600, Color(0xFF2196F3), Color(0xFF4CAF50),
    Color(0xFF0F4C5C), Color(0xFF7A7F82), Color.Black
)

@Composable
private fun BackgroundPanel(style: BorderStyle, onChange: (BorderStyle) -> Unit) {
    var kind by remember {
        mutableStateOf(
            when (style) {
                is BorderStyle.SolidColor -> BackgroundKind.SOLID
                is BorderStyle.GradientPattern -> BackgroundKind.GRADIENT
                is BorderStyle.ThemedPattern -> BackgroundKind.PATTERN
            }
        )
    }
    var showColorPicker by remember { mutableStateOf(false) }

    if (showColorPicker) {
        val color = (style as? BorderStyle.SolidColor)?.color ?: Color.White
        AlertDialog(
            onDismissRequest = { showColorPicker = false },
            containerColor = Dark800,
            title = { Text(stringResource(R.string.pick_color), color = White, fontSize = 18.sp) },
            text = {
                Column {
                    Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(color))
                    Spacer(Modifier.height(16.dp))
                    ColorSpectrumPicker(initialColor = color, onColorChanged = { onChange(BorderStyle.SolidColor(it)) })
                }
            },
            confirmButton = {
                TextButton(onClick = { showColorPicker = false }) { Text(stringResource(R.string.done), color = AccentLight) }
            }
        )
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BackgroundKind.entries.forEach { option ->
                val isSelected = option == kind
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Accent else Dark700)
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { kind = option })
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(option.label), color = if (isSelected) White else Subtle, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        LazyRow(
            modifier = Modifier.height(60.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (kind) {
                BackgroundKind.SOLID -> {
                    item {
                        val isCustom = style is BorderStyle.SolidColor && style.color !in SolidColors
                        val label = stringResource(R.string.pick_color)
                        Swatch(isCustom, label, { showColorPicker = true }) { Box(Modifier.fillMaxSize().background(RainbowBrush)) }
                    }
                    items(SolidColors) { color ->
                        Swatch(style == BorderStyle.SolidColor(color), null, { onChange(BorderStyle.SolidColor(color)) }) {
                            Box(Modifier.fillMaxSize().background(color))
                        }
                    }
                }
                BackgroundKind.GRADIENT -> items(GradientPatterns) { gradient ->
                    Swatch(style == gradient, gradient.label, { onChange(gradient) }) {
                        Box(Modifier.fillMaxSize().background(gradient.toBrush(radialCornerRadius = 140f)))
                    }
                }
                BackgroundKind.PATTERN -> items(PatternTheme.entries) { theme ->
                    val pattern = BorderStyle.ThemedPattern(theme)
                    Swatch(style == pattern, theme.label, { onChange(pattern) }) {
                        Canvas(Modifier.fillMaxSize().clipToBounds()) {
                            drawIntoCanvas { drawThemedBackground(it.nativeCanvas, size.width, size.height, theme, patternScale = 2.6f) }
                        }
                    }
                }
            }
        }
    }
}

/** A square sample with an outline, separated by a gap, when selected. */
@Composable
private fun Swatch(isSelected: Boolean, label: String?, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .border(2.dp, if (isSelected) AccentLight else Color.Transparent, RoundedCornerShape(14.dp))
            .padding(4.dp)
            .clip(RoundedCornerShape(10.dp))
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { if (label != null) contentDescription = label }
    ) { content() }
}

@Composable
private fun TextLink(@StringRes label: Int, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 0.dp)) {
        Text(stringResource(label), color = AccentLight, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

// ─── Live collage preview (same aspect as saved output) ──────────────────────

@Composable
internal fun CollagePreview(
    cells: List<CellRect>,
    photos: List<PhotoState?>,
    defaultScaleMode: PhotoScaleMode,
    spacing: BorderSpacing,
    cornerRadius: Float,
    borderStyle: BorderStyle,
    decorations: CollageDecorations,
    selectedPhoto: Int?,
    onTapCell: (Int) -> Unit,
    onDragStart: () -> Unit,
    onSwapCells: (from: Int, to: Int) -> Unit,
    onEditTitle: () -> Unit,
    customGrid: CustomGridState?,
    wholeLines: Boolean = true,
    showLineHandles: Boolean = false,
    onMoveLine: ((cells: List<CellRect>, isNewEdit: Boolean) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val spacingPx = spacing.scaled(density.density)
        val regions = computeCanvasRegions(
            width = wPx,
            height = hPx,
            hasTitle = decorations.hasTitle,
            outerBorder = spacingPx.outer,
            stripFraction = decorations.title.effectiveStripFraction
        )

        when (borderStyle) {
            is BorderStyle.SolidColor -> Spacer(Modifier.fillMaxSize().background(borderStyle.color))
            is BorderStyle.GradientPattern -> Spacer(Modifier.fillMaxSize().background(borderStyle.toBrush(radialCornerRadius = maxOf(wPx, hPx))))
            is BorderStyle.ThemedPattern -> Canvas(Modifier.fillMaxSize().clipToBounds()) {
                drawIntoCanvas { drawThemedBackground(it.nativeCanvas, size.width, size.height, borderStyle.theme) }
            }
        }

        val rects = cells.map { it.toPxIn(regions.photoRect, spacingPx) }
        val currentRects by rememberUpdatedState(rects)
        // The photo being moved to another cell, and where the finger is.
        var draggedCell by remember { mutableStateOf<Int?>(null) }
        var dragPosition by remember { mutableStateOf(Offset.Zero) }
        val dropCell by remember {
            derivedStateOf { if (draggedCell == null) null else cellAt(currentRects, dragPosition.x, dragPosition.y) }
        }

        // The line being moved. It is held and dragged like a photo, so taps and pans near it still work.
        var movedLine by remember { mutableStateOf<CellLine?>(null) }
        val lineReach = with(density) { LINE_REACH.toPx() }
        val findLine by rememberUpdatedState { point: Offset ->
            if (onMoveLine == null) null
            else lineAt(cells, linesBetween(cells, wholeLines), regions.photoRect, spacingPx, lineReach, point.x, point.y)
        }
        val currentCells by rememberUpdatedState(cells)
        val currentBounds by rememberUpdatedState(regions.photoRect)
        val currentOnMoveLine by rememberUpdatedState(onMoveLine)
        val lineGesture = Modifier.pointerInput(Unit) {
            var line: CellLine? = null
            var startCells = emptyList<CellRect>()
            var startPoint = Offset.Zero
            var hasMoved = false
            detectLongPressDrag(
                accepts = { findLine(it) != null },
                onLongPress = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                onDrag = { point ->
                    val held = line ?: findLine(point)?.also {
                        line = it
                        startCells = currentCells
                        startPoint = point
                        hasMoved = false
                        movedLine = it
                    }
                    if (held != null) {
                        val moved = if (held.vertical) (point.x - startPoint.x) / currentBounds.width
                        else (point.y - startPoint.y) / currentBounds.height
                        val next = moveLine(startCells, held, held.position + moved)
                        if (next != currentCells) {
                            currentOnMoveLine?.invoke(next, !hasMoved)
                            hasMoved = true
                        }
                        val first = next[held.before.first()]
                        movedLine = held.copy(position = if (held.vertical) first.right else first.bottom)
                    }
                },
                onEnd = {
                    line = null
                    movedLine = null
                }
            )
        }

        Box(Modifier.fillMaxSize().then(lineGesture)) {
            rects.forEachIndexed { i, r ->
                key(i) {
                    CollageCell(
                        photo = photos[i],
                        index = i,
                        defaultScaleMode = defaultScaleMode,
                        cornerRadius = cornerRadius,
                        isSelected = i == selectedPhoto || (i == dropCell && i != draggedCell),
                        isDragged = i == draggedCell,
                        onTap = { onTapCell(i) },
                        canDragFrom = { position -> findLine(position + Offset(r.left, r.top)) == null },
                        onDrag = { position ->
                            if (draggedCell == null) onDragStart()
                            dragPosition = position + Offset(r.left, r.top)
                            draggedCell = i
                        },
                        onDragEnd = { dropped ->
                            val target = dropCell
                            draggedCell = null
                            if (dropped && target != null) {
                                // Letting go over the same cell selects the photo, like a tap.
                                if (target == i) onTapCell(i) else onSwapCells(i, target)
                            }
                        },
                        modifier = Modifier
                            .offset { IntOffset(r.left.roundToInt(), r.top.roundToInt()) }
                            .size(with(density) { r.width.toDp() }, with(density) { r.height.toDp() })
                    )
                }
            }
        }

        // Title & banner above the photo grid (tap to edit)
        val titleRect = regions.titleRect
        if (titleRect != null) {
            val titleLabel = stringResource(R.string.title_banner_desc, decorations.title.text)
            Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { drawTitleBanner(it.nativeCanvas, titleRect, decorations.title) }
            }
            Box(
                modifier = Modifier
                    .offset { IntOffset(titleRect.left.roundToInt(), titleRect.top.roundToInt()) }
                    .size(with(density) { titleRect.width.toDp() }, with(density) { titleRect.height.toDp() })
                    .semantics { contentDescription = titleLabel }
                    .clickable(onClick = onEditTitle)
            )
        }

        // Stickers & emoji drawn above photos (identical order & coordinates to export)
        if (decorations.stickers.isNotEmpty()) {
            Canvas(Modifier.fillMaxSize()) {
                drawIntoCanvas { drawStickers(it.nativeCanvas, regions.photoRect, decorations.stickers) }
            }
        }

        if (customGrid != null) GridLineHandles(customGrid, regions.photoRect)
        val shownLine = movedLine
        if (shownLine != null) {
            MovedLine(shownLine, regions.photoRect)
        } else if (showLineHandles) {
            linesBetween(cells, wholeLines = false).forEach { LineHandle(it, regions.photoRect) }
        }

        // A smaller copy of the moved photo follows the finger, so the target cell stays visible.
        val dragged = draggedCell
        val draggedPhoto = dragged?.let { photos.getOrNull(it) }
        val draggedRect = dragged?.let { rects.getOrNull(it) }
        if (draggedPhoto != null && draggedRect != null) {
            val width = draggedRect.width * DRAG_PREVIEW_SCALE
            val height = draggedRect.height * DRAG_PREVIEW_SCALE
            PhotoCell(
                state = draggedPhoto,
                scaleMode = draggedPhoto.effectiveMode(defaultScaleMode),
                cornerRadius = cornerRadius * DRAG_PREVIEW_SCALE,
                modifier = Modifier
                    .offset { IntOffset((dragPosition.x - width / 2f).roundToInt(), (dragPosition.y - height / 2f).roundToInt()) }
                    .size(with(density) { width.toDp() }, with(density) { height.toDp() })
                    .alpha(0.9f)
            )
        }
    }
}

/** Draggable handles on the lines of the custom grid. */
@Composable
private fun GridLineHandles(grid: CustomGridState, photoRect: PxRect) {
    val density = LocalDensity.current
    val width = photoRect.width.coerceAtLeast(1f)
    val height = photoRect.height.coerceAtLeast(1f)
    val touch = 28.dp
    val touchPx = with(density) { touch.toPx() }
    grid.colStops.forEachIndexed { i, stop ->
        Box(
            modifier = Modifier
                .offset { IntOffset((photoRect.left + stop * width - touchPx / 2f).roundToInt(), photoRect.top.roundToInt()) }
                .width(touch)
                .height(with(density) { height.toDp() })
                .pointerInput(grid, i, width) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        grid.moveColStop(i, drag.x / width)
                    }
                },
            contentAlignment = Alignment.Center
        ) { GridHandle(vertical = true) }
    }
    grid.rowStops.forEachIndexed { i, stop ->
        Box(
            modifier = Modifier
                .offset { IntOffset(photoRect.left.roundToInt(), (photoRect.top + stop * height - touchPx / 2f).roundToInt()) }
                .width(with(density) { width.toDp() })
                .height(touch)
                .pointerInput(grid, i, height) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        grid.moveRowStop(i, drag.y / height)
                    }
                },
            contentAlignment = Alignment.Center
        ) { GridHandle(vertical = false) }
    }
}

/** Shows that a line of the Free layout can be moved. Touches go to the collage underneath. */
@Composable
private fun LineHandle(line: CellLine, photoRect: PxRect) {
    val density = LocalDensity.current
    val middle = (line.start + line.end) / 2f
    val x = photoRect.left + photoRect.width * if (line.vertical) line.position else middle
    val y = photoRect.top + photoRect.height * if (line.vertical) middle else line.position
    val length = (line.end - line.start) * if (line.vertical) photoRect.height else photoRect.width
    val long = min(28.dp, with(density) { length.toDp() } / 2)
    val halfLong = with(density) { long.toPx() } / 2f
    val halfShort = with(density) { 3.dp.toPx() }
    Box(
        Modifier
            .offset {
                IntOffset(
                    (x - if (line.vertical) halfShort else halfLong).roundToInt(),
                    (y - if (line.vertical) halfLong else halfShort).roundToInt()
                )
            }
            .size(if (line.vertical) 6.dp else long, if (line.vertical) long else 6.dp)
            .clip(CircleShape)
            .background(Accent)
            .border(1.dp, White, CircleShape)
    )
}

/** Marks the line under the finger over its full length. */
@Composable
private fun MovedLine(line: CellLine, photoRect: PxRect) {
    Canvas(Modifier.fillMaxSize()) {
        fun point(along: Float) =
            if (line.vertical) Offset(photoRect.left + line.position * photoRect.width, photoRect.top + along * photoRect.height)
            else Offset(photoRect.left + along * photoRect.width, photoRect.top + line.position * photoRect.height)
        drawLine(Dark900, point(line.start), point(line.end), 6.dp.toPx())
        drawLine(AccentLight, point(line.start), point(line.end), 3.dp.toPx())
    }
}

@Composable
private fun GridHandle(vertical: Boolean) {
    Box(
        Modifier
            .size(if (vertical) 8.dp else 36.dp, if (vertical) 36.dp else 8.dp)
            .clip(CircleShape)
            .background(Accent)
            .border(1.5.dp, White, CircleShape)
    )
}

@Composable
private fun CollageCell(
    photo: PhotoState?,
    index: Int,
    defaultScaleMode: PhotoScaleMode,
    cornerRadius: Float,
    isSelected: Boolean,
    isDragged: Boolean,
    onTap: () -> Unit,
    canDragFrom: (Offset) -> Boolean,
    onDrag: (Offset) -> Unit,
    onDragEnd: (dropped: Boolean) -> Unit,
    modifier: Modifier
) {
    val shape = RoundedCornerShape(cornerRadius.dp)
    if (photo == null) {
        val label = stringResource(R.string.empty_cell, index + 1)
        Box(
            modifier = modifier
                .clip(shape)
                .background(Dark700)
                .semantics { contentDescription = label }
                .clickable(role = Role.Button, onClick = onTap),
            contentAlignment = Alignment.Center
        ) {
            Icon(PlusIcon, contentDescription = null, tint = Subtle, modifier = Modifier.size(24.dp))
            if (isSelected) SelectionOutline(shape)
        }
    } else {
        val label = stringResource(R.string.photo_cell, index + 1)
        val currentOnTap by rememberUpdatedState(onTap)
        val currentCanDragFrom by rememberUpdatedState(canDragFrom)
        val currentOnDrag by rememberUpdatedState(onDrag)
        val currentOnDragEnd by rememberUpdatedState(onDragEnd)
        val haptics = LocalHapticFeedback.current
        Box(
            modifier = modifier
                .semantics {
                    contentDescription = label
                    onClick { currentOnTap(); true }
                }
                .pointerInput(Unit) { detectTapGestures { currentOnTap() } }
                .pointerInput(Unit) {
                    detectLongPressDrag(
                        accepts = { currentCanDragFrom(it) },
                        onLongPress = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                        onDrag = { currentOnDrag(it) },
                        onEnd = { currentOnDragEnd(it) }
                    )
                }
        ) {
            PhotoCell(
                state = photo,
                scaleMode = photo.effectiveMode(defaultScaleMode),
                cornerRadius = cornerRadius,
                modifier = Modifier.fillMaxSize().alpha(if (isDragged) 0.35f else 1f)
            )
            if (isSelected) SelectionOutline(shape)
        }
    }
}

@Composable
private fun SelectionOutline(shape: Shape) {
    // The first border is drawn on top. Light and dark lines together stay visible on any photo.
    Box(Modifier.fillMaxSize().border(3.dp, AccentLight, shape).border(5.dp, Dark900, shape))
}

/**
 * Reports a one-finger drag that starts with a long press. Moving earlier or adding a second finger
 * leaves the gesture to the photo's own pan and zoom.
 *
 * Events are read in the initial pass, before the photo sees them, and are consumed after the long press.
 * Gestures that start where [accepts] is false are ignored.
 */
private suspend fun PointerInputScope.detectLongPressDrag(
    accepts: (Offset) -> Boolean,
    onLongPress: () -> Unit,
    onDrag: (Offset) -> Unit,
    onEnd: (dropped: Boolean) -> Unit
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
    if (!accepts(down.position)) return@awaitEachGesture
    val gaveUp = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            if (event.changes.size > 1 || change == null || !change.pressed ||
                (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            ) break
        }
        true
    }
    if (gaveUp != null) return@awaitEachGesture

    onLongPress()
    var dropped = false
    try {
        onDrag(down.position)
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id }
            // A consumed release means the system took the gesture over.
            val cancelled = change == null || change.isConsumed
            event.changes.forEach { it.consume() }
            if (cancelled || change == null) break
            onDrag(change.position)
            if (!change.pressed) {
                dropped = true
                break
            }
        }
    } finally {
        onEnd(dropped)
    }
}

@Composable
private fun StickerLayer(
    spacing: BorderSpacing,
    title: TitleDecoration,
    stickers: MutableList<StickerItem>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val regions = computeCanvasRegions(
            width = width,
            height = height,
            hasTitle = title.isActive,
            outerBorder = spacing.outer * LocalDensity.current.density,
            stripFraction = title.effectiveStripFraction
        )
        StickerCanvasOverlay(
            photoRect = regions.photoRect,
            canvasWidth = width,
            canvasHeight = height,
            stickers = stickers,
            selectedId = selectedId,
            onSelect = onSelect,
            onUpdateSticker = { id, transform ->
                val i = stickers.indexOfFirst { it.id == id }
                if (i >= 0) stickers[i] = transform(stickers[i])
            },
            onBringToFront = { id ->
                val i = stickers.indexOfFirst { it.id == id }
                if (i in 0 until stickers.lastIndex) stickers.add(stickers.removeAt(i))
            },
            onDelete = { id ->
                stickers.removeAll { it.id == id }
                if (selectedId == id) onSelect(null)
            }
        )
    }
}

private val PhotoState.aspect: Float
    get() = bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1)

private fun PhotoState.resetView() {
    panX = 0f
    panY = 0f
    zoom = 1f
}

private fun PhotoState.rotate() {
    val matrix = android.graphics.Matrix().apply { postRotate(90f) }
    bitmap = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    resetView()
}

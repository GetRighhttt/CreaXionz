package com.example.drawingapp.presentation.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringArrayResource
import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.drawingapp.R
import com.example.drawingapp.presentation.DrawingCanvasUiState
import com.example.drawingapp.presentation.DrawingDocumentGeometry
import com.example.drawingapp.presentation.DrawingOutputState
import com.example.drawingapp.presentation.DrawingTool
import com.example.drawingapp.presentation.DrawingToolSizes
import com.example.drawingapp.presentation.DrawingUiState
import com.example.drawingapp.presentation.EditorAction
import com.example.drawingapp.presentation.EditorDialog
import com.example.drawingapp.view.DrawingView
import kotlinx.coroutines.flow.StateFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Renders the editor's state and forwards actions. Tool visibility and entrance animation stay local;
 * the ViewModel owns dialogs, requests and their results. Canvas input remains synchronous AndroidView
 * input, avoiding pointer-event channels or rebuilding vector paths in Compose on every sample.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
@Composable
internal fun EditorScreen(
    stateFlow: StateFlow<DrawingUiState>,
    onAction: (EditorAction) -> Unit,
    choosePhoto: () -> Unit,
    openPrivacy: () -> Unit,
    playEntrance: Boolean,
) {
    val state by stateFlow.collectAsStateWithLifecycle()
    var toolsHidden by rememberSaveable { mutableStateOf(false) }
    var entrance by remember { mutableStateOf(playEntrance) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var rootBounds by remember { mutableStateOf(Rect.Zero) }
    var titleBounds by remember { mutableStateOf(Rect.Zero) }
    val snackbar = remember { SnackbarHostState() }
    val owner = LocalLifecycleOwner.current
    val notice = state.notice
    val noticeText = notice?.let { stringResource(it.message) }
    LaunchedEffect(notice?.id, owner) {
        if (notice != null && noticeText != null) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snackbar.showSnackbar(noticeText)
            onAction(EditorAction.NoticeHandled(notice.id))
        }
    }
    Box(Modifier.fillMaxSize().background(colorResource(R.color.canvas_surround)).safeDrawingPadding()
        .onGloballyPositioned { rootBounds = it.boundsInRoot() }
        .onSizeChanged {
            if (rootSize != IntSize.Zero && rootSize != it) entrance = false
            rootSize = it
        }.then(if (entrance) Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.any { it.pressed }) { entrance = false; break }
                }
            }
        } else Modifier)) {
        DrawingCanvas(state.canvas, state.document, state.tool, onAction)
        AnimatedVisibility(!toolsHidden, modifier = Modifier.align(Alignment.TopCenter),
            enter = editorToolsEnter(true), exit = editorToolsExit(true)) {
            EditorHeader(state.canOutput, state.isLoadingPhoto, state.output, state.canvas.background != null,
                hideTools = { entrance = false; toolsHidden = true }, choosePhoto = choosePhoto,
                onAction = onAction, titleVisible = !entrance, onTitleBounds = { titleBounds = it })
        }
        AnimatedVisibility(!toolsHidden, modifier = Modifier.align(Alignment.BottomCenter),
            enter = editorToolsEnter(false), exit = editorToolsExit(false)) {
            EditorDock(state.brushColor, state.savedColors, state.blendColors, state.tool,
                state.canUndo, state.canRedo, state.canvas.hasDrawing, state.brushSizeIndex, state.eraserSizeIndex,
                state.canvas.backgroundColor != DrawingCanvasUiState.PAPER_COLOR, onAction)
        }
        if (toolsHidden) TextButton(onClick = { toolsHidden = false }, modifier = Modifier.align(Alignment.BottomCenter)
            .padding(12.dp).background(colorResource(R.color.dock_surface), CircleShape)) {
            Text(stringResource(R.string.show_tools))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.Center).padding(16.dp))
        if (entrance && titleBounds != Rect.Zero) EditorWordmark(
            titleBounds.translate(-rootBounds.left, -rootBounds.top), rootSize, finish = { entrance = false })
    }
    EditorDialogs(state.dialog, state.pendingBackgroundFill, state.brushColor, state.brushSizeIndex,
        state.eraserSizeIndex, onAction, openPrivacy)
}

@Composable
private fun DrawingCanvas(canvas: DrawingCanvasUiState, document: DrawingDocumentGeometry?, tool: DrawingTool,
    onAction: (EditorAction) -> Unit) {
    AndroidView(factory = { context -> DrawingView(context).apply { this.onAction = onAction } },
        modifier = Modifier.fillMaxSize(),
        update = { it.onAction = onAction; it.render(canvas, document, tool) },
        onRelease = { it.onAction?.invoke(EditorAction.CancelStroke); it.onAction = null })
}

@Composable
private fun EditorHeader(canOutput: Boolean, loadingPhoto: Boolean, output: DrawingOutputState,
    hasPhoto: Boolean, hideTools: () -> Unit, choosePhoto: () -> Unit, onAction: (EditorAction) -> Unit,
    titleVisible: Boolean, onTitleBounds: (Rect) -> Unit) {
    Surface(color = colorResource(R.color.dock_surface), shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(8.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, end = 4.dp)) {
                Text(stringResource(R.string.app_name), fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f).onGloballyPositioned { onTitleBounds(it.boundsInRoot()) }
                        .graphicsLayer { alpha = if (titleVisible) 1f else 0f })
                EditorIcon(R.drawable.ic_expand_canvas_24, R.string.hide_tools, onClick = hideTools)
                EditorIcon(R.drawable.ic_share_24, R.string.share_drawing, canOutput,
                    busy = output is DrawingOutputState.Preparing && output.sharing, busyLabel = R.string.preparing_share,
                    onClick = { onAction(EditorAction.Share) })
                EditorIcon(R.drawable.ic_baseline_save_24, R.string.save_drawing, canOutput,
                    busy = output is DrawingOutputState.Writing || output is DrawingOutputState.Preparing && !output.sharing, busyLabel = R.string.saving_png,
                    onClick = { onAction(EditorAction.Save) })
                EditorIcon(R.drawable.ic_baseline_image_24, R.string.add_background, busy = loadingPhoto, busyLabel = R.string.opening_photo, onClick = choosePhoto)
            }
            if (hasPhoto) TextButton(onClick = { onAction(EditorAction.RemovePhoto) }, Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.remove_photo))
            }
        }
    }
}

@Composable
private fun EditorDock(color: Int, saved: List<Int>, blending: Boolean, tool: DrawingTool, canUndo: Boolean,
    canRedo: Boolean, hasDrawing: Boolean, brushIndex: Int, eraserIndex: Int, hasFill: Boolean, onAction: (EditorAction) -> Unit) {
    Surface(color = colorResource(R.color.dock_surface), shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(8.dp)) {
        Column(Modifier.padding(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val defaults = listOf(0xFF111827, 0xFFDC2626, 0xFFEA580C, 0xFFFACC15, 0xFF16A34A,
                    0xFF0891B2, 0xFF2563EB, 0xFF7C3AED, 0xFFDB2777, 0xFFFFFFFF).map(Long::toInt)
                val labels = listOf(R.string.brush_color_black, R.string.brush_color_red, R.string.brush_color_orange,
                    R.string.brush_color_yellow, R.string.brush_color_green, R.string.brush_color_teal,
                    R.string.brush_color_blue, R.string.brush_color_purple, R.string.brush_color_pink, R.string.brush_color_white)
                LazyRow(Modifier.weight(1f)) {
                    itemsIndexed(defaults + saved) { index, swatch ->
                        val label = if (index < labels.size) stringResource(labels[index])
                            else stringResource(R.string.saved_color_description, "%06X".format(swatch and 0xFFFFFF))
                        Box(Modifier.size(48.dp).semantics { selected = color == swatch; contentDescription = label }
                            .combinedClickable(role = Role.Button, onClick = { onAction(EditorAction.SelectColor(swatch)) },
                                onLongClickLabel = if (index >= defaults.size) stringResource(R.string.remove_saved_color) else null,
                                onLongClick = if (index >= defaults.size) ({ onAction(EditorAction.OpenDialog(EditorDialog.RemoveColor(swatch))) }) else null),
                            contentAlignment = Alignment.Center) {
                            Box(Modifier.size(32.dp).background(Color(swatch), CircleShape)
                                .border(if (color == swatch) 3.dp else 1.dp,
                                    if (color == swatch) MaterialTheme.colorScheme.primary else colorResource(R.color.outline), CircleShape))
                        }
                    }
                }
                EditorIcon(R.drawable.ic_color_wheel_24, R.string.color_wheel,
                    onClick = { onAction(EditorAction.OpenDialog(EditorDialog.ColorPicker)) })
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                val blendLabel = stringResource(R.string.blend_colors)
                Text(blendLabel, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
                Switch(checked = blending, onCheckedChange = { onAction(EditorAction.SetBlending(it)) },
                    modifier = Modifier.semantics { contentDescription = blendLabel })
                EditorBrushButton(brushIndex) { onAction(EditorAction.OpenDialog(EditorDialog.BrushSize)) }
                EditorIcon(R.drawable.ic_guide_24, R.string.drawing_guide,
                    onClick = { onAction(EditorAction.OpenDialog(EditorDialog.Guide)) })
                EditorIcon(R.drawable.ic_baseline_undo_24, R.string.undo, canUndo, onClick = { onAction(EditorAction.Undo) })
                EditorIcon(R.drawable.ic_redo_24, R.string.redo, canRedo, onClick = { onAction(EditorAction.Redo) })
                EditorIcon(R.drawable.ic_delete_24, R.string.clear_canvas, hasDrawing,
                    onClick = { onAction(EditorAction.OpenDialog(EditorDialog.Clear)) })
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((selection, label) in listOf(DrawingTool.BRUSH to R.string.brush, DrawingTool.ERASER to R.string.eraser, DrawingTool.FILL to R.string.fill_background)) {
                    FilterChip(tool == selection, onClick = { onAction(EditorAction.SelectTool(selection)) },
                        label = { Text(stringResource(label)) }, modifier = Modifier.heightIn(min = 48.dp))
                }
                if (tool == DrawingTool.ERASER) {
                    val sizeLabel = stringArrayResource(R.array.eraser_size_labels)[eraserIndex]
                    TextButton(onClick = { onAction(EditorAction.OpenDialog(EditorDialog.EraserSize)) },
                        modifier = Modifier.semantics { stateDescription = sizeLabel }) {
                        Text(stringResource(R.string.size))
                    }
                }
                if (tool == DrawingTool.FILL && hasFill) TextButton(onClick = { onAction(EditorAction.RemoveFill) }) {
                    Text(stringResource(R.string.remove_fill))
                }
            }
        }
    }
}

@Composable
private fun EditorIcon(icon: Int, label: Int, enabled: Boolean = true, busy: Boolean = false,
    busyLabel: Int = label, onClick: () -> Unit) {
    val description = stringResource(label)
    val busyDescription = stringResource(busyLabel)
    val showProgress by rememberEditorBusyIndicator(busy)
    val animationsEnabled = Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)
        .semantics {
            contentDescription = description
            if (busy) stateDescription = busyDescription
        }) {
        when {
            showProgress && animationsEnabled -> CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp)
            busy && !animationsEnabled -> Icon(painterResource(R.drawable.ic_more_horiz_24), contentDescription = null)
            else -> Icon(painterResource(icon), contentDescription = null)
        }
    }
}

@Composable
private fun EditorBrushButton(index: Int, onClick: () -> Unit) {
    val sizeLabel = stringArrayResource(R.array.brush_size_labels)[index]
    val description = stringResource(R.string.brush_size)
    val scale by animateEditorBrushScale(DrawingToolSizes.brush[index])
    TextButton(onClick, modifier = Modifier.heightIn(min = 48.dp).semantics {
        contentDescription = description
        stateDescription = sizeLabel
    }) {
        Icon(painterResource(R.drawable.ic_baseline_brush_24), contentDescription = null)
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(16.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .background(colorResource(R.color.ink), CircleShape))
        }
    }
}

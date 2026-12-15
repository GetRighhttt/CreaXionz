package com.example.drawingapp.presentation.editor

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.drawingapp.R
import com.example.drawingapp.presentation.BackgroundFillRequest
import com.example.drawingapp.presentation.EditorAction
import com.example.drawingapp.presentation.EditorDialog

/**
 * Renders feature-owned dialog selection. Slider drafts and guide pages are local saveable renderer
 * state; confirming sends a typed action, and canceling leaves document state unchanged.
 *
 * @author Stefan Bayne
 * @since 2026-12-14
 */
@Composable
internal fun EditorDialogs(dialog: EditorDialog?, pendingFill: BackgroundFillRequest?, color: Int,
    brushIndex: Int, eraserIndex: Int, onAction: (EditorAction) -> Unit, openPrivacy: () -> Unit) {
    val dismiss = { onAction(EditorAction.DismissDialog) }
    if (pendingFill != null) {
        AlertDialog(onDismissRequest = { onAction(EditorAction.CancelFill) },
            title = { Text(stringResource(R.string.fill_background_title)) },
            text = { Text(stringResource(R.string.fill_background_photo_choice)) },
            confirmButton = {
                Column {
                    TextButton(onClick = { onAction(EditorAction.ConfirmFill(true)) }) { Text(stringResource(R.string.replace_photo)) }
                    TextButton(onClick = { onAction(EditorAction.ConfirmFill(false)) }) { Text(stringResource(R.string.keep_photo)) }
                }
            }, dismissButton = { TextButton(onClick = { onAction(EditorAction.CancelFill) }) { Text(stringResource(android.R.string.cancel)) } })
        return
    }
    when (dialog) {
        null -> Unit
        EditorDialog.BrushSize, EditorDialog.EraserSize -> {
            val erasing = dialog == EditorDialog.EraserSize
            val labels = stringArrayResource(if (erasing) R.array.eraser_size_labels else R.array.brush_size_labels)
            AlertDialog(onDismissRequest = dismiss,
                title = { Text(stringResource(if (erasing) R.string.eraser_size else R.string.brush_size)) },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                        labels.forEachIndexed { index, label ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                                selected = index == if (erasing) eraserIndex else brushIndex,
                                role = Role.RadioButton,
                                onClick = { onAction(if (erasing) EditorAction.SelectEraserSize(index) else EditorAction.SelectBrushSize(index)) }
                            ), verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = index == if (erasing) eraserIndex else brushIndex, onClick = null)
                                Text(label, Modifier.padding(start = 12.dp))
                            }
                        }
                    }
                }, confirmButton = {}, dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } })
        }
        EditorDialog.ColorPicker -> EditorColorPicker(color, onAction)
        EditorDialog.Guide -> EditorGuide(dismiss, openPrivacy)
        EditorDialog.Clear -> ConfirmationDialog(R.string.clear_canvas, R.string.clear_canvas_message, R.string.clear,
            dismiss, confirm = { onAction(EditorAction.ConfirmClear) })
        is EditorDialog.RemoveColor -> ConfirmationDialog(R.string.remove_saved_color, R.string.remove_saved_color,
            R.string.remove_saved_color, dismiss, confirm = { onAction(EditorAction.RemoveColor(dialog.color)) })
    }
}

@Composable
private fun ConfirmationDialog(title: Int, message: Int, confirmLabel: Int, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(title)) }, text = { Text(stringResource(message)) },
        confirmButton = { TextButton(onClick = confirm) { Text(stringResource(confirmLabel)) } },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(android.R.string.cancel)) } })
}

@Composable
private fun EditorColorPicker(color: Int, onAction: (EditorAction) -> Unit) {
    val initial = remember(color) { FloatArray(3).also { AndroidColor.colorToHSV(color, it) } }
    var hue by rememberSaveable { mutableFloatStateOf(initial[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(initial[1]) }
    var brightness by rememberSaveable { mutableFloatStateOf(initial[2]) }
    val selectedColor = AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness))
    AlertDialog(onDismissRequest = { onAction(EditorAction.DismissDialog) },
        title = { Text(stringResource(R.string.color_wheel)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(48.dp).background(Color(selectedColor)))
                ColorSlider(R.string.hue, hue, 0f..360f) { hue = it }
                ColorSlider(R.string.saturation, saturation, 0f..1f) { saturation = it }
                ColorSlider(R.string.brightness, brightness, 0f..1f) { brightness = it }
            }
        }, confirmButton = { TextButton(onClick = { onAction(EditorAction.SaveColor(selectedColor)) }) { Text(stringResource(R.string.save_color)) } },
        dismissButton = { TextButton(onClick = { onAction(EditorAction.DismissDialog) }) { Text(stringResource(android.R.string.cancel)) } })
}

@Composable
private fun ColorSlider(label: Int, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) {
    val description = stringResource(label)
    Text(description)
    Slider(value, change, valueRange = range, modifier = Modifier.semantics { contentDescription = description })
}

@Composable
private fun EditorGuide(dismiss: () -> Unit, openPrivacy: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    AlertDialog(onDismissRequest = dismiss,
        title = { Text(stringResource(if (page == 0) R.string.guide_canvas_title else R.string.guide_tools_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.guide_step, page + 1, 2))
                if (page == 0) Text(stringResource(R.string.guide_canvas_body))
                else {
                    Text(stringResource(R.string.guide_header_title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.guide_header_body))
                    Text(stringResource(R.string.guide_dock_title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.guide_dock_body))
                }
                TextButton(onClick = openPrivacy) { Text(stringResource(R.string.privacy_policy)) }
            }
        }, confirmButton = { TextButton(onClick = { if (page == 0) page = 1 else dismiss() }) {
            Text(stringResource(if (page == 0) R.string.guide_next else R.string.guide_done))
        } }, dismissButton = {
            Row {
                if (page == 1) TextButton(onClick = { page = 0 }) { Text(stringResource(R.string.guide_back)) }
                TextButton(onClick = dismiss) { Text(stringResource(R.string.guide_close)) }
            }
        })
}

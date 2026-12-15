package com.example.drawingapp

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drawingapp.data.BackgroundPhotoReader
import com.example.drawingapp.data.PngDrawingWriter
import com.example.drawingapp.data.SavedBrushPalette
import com.example.drawingapp.presentation.AndroidDrawingExportService
import com.example.drawingapp.presentation.DrawingOutputState
import com.example.drawingapp.presentation.DrawingPhotoLoader
import com.example.drawingapp.presentation.DrawingViewModel
import com.example.drawingapp.presentation.EditorAction
import com.example.drawingapp.presentation.editor.EditorEntranceSession
import com.example.drawingapp.presentation.editor.EditorScreen
import com.example.drawingapp.presentation.editor.EditorTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Composes the Android editor and provides its platform services. System pickers and the share sheet
 * stay at the Activity boundary. A ready export is acknowledged before launching the destination
 * picker, preventing duplicate launches when this Activity is recreated.
 *
 * @author Stefan Bayne
 * @since 2022-06-15
 */
class MainActivity : AppCompatActivity() {
    private val viewModel: DrawingViewModel by viewModels {
        viewModelFactory {
            initializer {
                val context = applicationContext
                val reader = BackgroundPhotoReader(context.contentResolver)
                DrawingViewModel(SavedBrushPalette(context), DrawingPhotoLoader { reader.read(Uri.parse(it)) },
                    AndroidDrawingExportService(PngDrawingWriter(context)), createSavedStateHandle())
            }
        }
    }
    private val chooseBackground = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.onAction(EditorAction.SelectPhoto(uri.toString()))
    }
    private val createDrawing = registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val pending = viewModel.uiState.value.output as? DrawingOutputState.AwaitingDestination
        if (pending != null) viewModel.onAction(EditorAction.DestinationChosen(pending.id, uri?.toString()))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val firstEditor = EditorEntranceSession.claim()
        val animate = (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()) &&
            getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled != true
        setContent {
            EditorTheme {
                EditorScreen(viewModel.uiState, viewModel::onAction,
                    choosePhoto = { chooseBackground.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    openPrivacy = ::openPrivacy, playEntrance = firstEditor && savedInstanceState == null && animate)
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.map { it.output }.distinctUntilChanged().collect { output ->
                    when (output) {
                        is DrawingOutputState.DestinationReady -> openDestinationPicker(output)
                        is DrawingOutputState.ShareReady -> viewModel.onAction(EditorAction.ShareHandled(output.id, openShareSheet(output.uri)))
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun openDestinationPicker(ready: DrawingOutputState.DestinationReady) {
        viewModel.onAction(EditorAction.DestinationPickerLaunched(ready.id))
        try { createDrawing.launch(ready.drawing.filename) }
        catch (_: ActivityNotFoundException) {
            viewModel.onAction(EditorAction.CancelOutput)
            Toast.makeText(this, R.string.drawing_save_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openShareSheet(source: String): Boolean {
        val uri = Uri.parse(source)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try { startActivity(Intent.createChooser(send, null)); true }
        catch (_: ActivityNotFoundException) { false }
        catch (_: SecurityException) { false }
    }

    private fun openPrivacy() {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.privacy_policy_url)))) }
        catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.privacy_policy_open_failed, Toast.LENGTH_SHORT).show()
        }
    }
}

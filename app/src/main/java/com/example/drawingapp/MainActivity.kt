package com.example.drawingapp

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.toColorInt
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import androidx.core.view.drawToBitmap
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.drawingapp.databinding.ActivityMainBinding
import com.example.drawingapp.presentation.DrawingUiState
import com.example.drawingapp.presentation.DrawingViewModel
import com.example.drawingapp.view.EditorGuideDialog
import com.example.drawingapp.view.WordmarkEntrance
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Renders the Android drawing editor and opens the system pickers and share sheet.
 *
 * @author Stefan Bayne
 * @since 2022-06-15
 */
class MainActivity : AppCompatActivity() {
    private val viewModel: DrawingViewModel by viewModels()
    private lateinit var binding: ActivityMainBinding
    private var colorButtons: List<Pair<Int, ImageButton>> = emptyList()
    private var renderedColor: Int? = null
    private var renderedBackground: Bitmap? = null
    private var renderedBrushSize: Int? = null
    private var wordmarkEntrance: WordmarkEntrance? = null

    private val chooseBackground = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(viewModel::selectBackground)
    }

    private val createDrawing = registerForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        viewModel.finishExport(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()
        setupEditor()
        if (WordmarkEntrance.claimFirstEditor() && savedInstanceState == null) {
            val accessibility = getSystemService(AccessibilityManager::class.java)
            if (animationsEnabled() && accessibility?.isTouchExplorationEnabled != true) {
                val entrance = WordmarkEntrance(
                    binding.root, binding.editorHeader, binding.editorWordmark, binding.wordmarkBackdrop,
                )
                wordmarkEntrance = entrance
                if (Build.VERSION.SDK_INT >= 31) {
                    splashScreen.setOnExitAnimationListener {
                        it.remove()
                        entrance.start()
                    }
                }
                binding.root.doOnPreDraw {
                    if (entrance.prepare()) {
                        if (Build.VERSION.SDK_INT >= 31) {
                            // Some launch paths don't show a system splash or send its exit callback.
                            binding.root.postDelayed(entrance::start, 250L)
                        } else {
                            binding.root.postOnAnimation(entrance::start)
                        }
                    }
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.drawingShares.collect(::openShareSheet) }
                launch {
                    renderBusyIcon(
                        binding.ibShare, binding.shareProgress, R.drawable.ic_share_24,
                        DrawingUiState::isPreparingShare
                    )
                }
                launch {
                    renderBusyIcon(
                        binding.ibGallery, binding.photoProgress, R.drawable.ic_baseline_image_24,
                        DrawingUiState::isLoadingPhoto
                    )
                }
                launch {
                    renderBusyIcon(
                        binding.ibStore, binding.exportProgress, R.drawable.ic_baseline_save_24,
                        DrawingUiState::isWritingPng
                    )
                }
                launch {
                    viewModel.editorMessages.collect { message ->
                        Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) wordmarkEntrance?.finish()
        return super.dispatchTouchEvent(event)
    }

    override fun onStop() {
        wordmarkEntrance?.finish()
        super.onStop()
    }

    private fun setupEditor() = with(binding) {
        flDrawingViewContainer.clipToOutline = true
        setupColorPalette()
        drawingView.onBeginStroke = viewModel::beginStroke
        drawingView.onMoveStroke = viewModel::moveStroke
        drawingView.onEndStroke = viewModel::endStroke
        drawingView.onCancelStroke = viewModel::cancelStroke
        ibGallery.setOnClickListener {
            chooseBackground.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        ibUndo.setOnClickListener { viewModel.undo() }
        ibRedo.setOnClickListener { viewModel.redo() }
        ibBrushDialog.setOnClickListener { showBrushSizeChooserDialog() }
        ibGuide.setOnClickListener { EditorGuideDialog(this@MainActivity, animationsEnabled()).show() }
        ibClear.setOnClickListener { confirmClearCanvas() }
        removeBackground.setOnClickListener { viewModel.removeBackground() }
        ibShare.setOnClickListener { captureDrawing()?.let(viewModel::prepareShare) }
        ibStore.setOnClickListener { exportDrawing() }
    }

    private fun render(state: DrawingUiState) = with(binding) {
        drawingView.render(state.strokes, state.activeStroke)
        if (renderedColor != state.brushColor) {
            colorButtons.forEach { (color, button) -> button.isSelected = color == state.brushColor }
            renderedColor = state.brushColor
        }
        if (renderedBackground != state.background) {
            ivBackground.setImageBitmap(state.background)
            renderedBackground = state.background
        }
        removeBackground.isVisible = state.background != null
        if (renderedBrushSize != state.brushSizeIndex) {
            val size = resources.getStringArray(R.array.brush_size_labels)[state.brushSizeIndex]
            ViewCompat.setStateDescription(ibBrushDialog, size)
            val scale = (4 + viewModel.widthForBrush(state.brushSizeIndex) * 0.35f) / 16f
            if (renderedBrushSize != null && animationsEnabled()) {
                brushPreview.animate().scaleX(scale).scaleY(scale).setDuration(180).start()
            } else {
                brushPreview.scaleX = scale
                brushPreview.scaleY = scale
            }
            renderedBrushSize = state.brushSizeIndex
        }
        ibUndo.showAvailability(state.canUndo)
        ibRedo.showAvailability(state.canRedo)
        ibClear.showAvailability(state.hasDrawing)
        val canOutput = !state.isExporting && !state.isPreparingShare
        ibStore.isEnabled = canOutput
        ibShare.isEnabled = canOutput
        ViewCompat.setStateDescription(ibShare, getString(R.string.preparing_share).takeIf { state.isPreparingShare })
        ViewCompat.setStateDescription(ibGallery, getString(R.string.opening_photo).takeIf { state.isLoadingPhoto })
        ViewCompat.setStateDescription(ibStore, getString(R.string.saving_png).takeIf { state.isWritingPng })
    }

    private suspend fun renderBusyIcon(
        button: ImageButton,
        progress: ProgressBar,
        icon: Int,
        isBusy: (DrawingUiState) -> Boolean
    ) {
        viewModel.uiState.map(isBusy).distinctUntilChanged().collectLatest { busy ->
            if (busy) delay(200)
            val showSpinner = busy && animationsEnabled()
            progress.isVisible = showSpinner
            button.setImageResource(if (showSpinner) 0 else if (busy) R.drawable.ic_more_horiz_24 else icon)
        }
    }

    private fun animationsEnabled(): Boolean =
        Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled()

    private fun View.showAvailability(available: Boolean) {
        if (isEnabled == available) return
        isEnabled = available
        alpha = if (available) 1f else 0.45f
    }

    private fun applySystemBarInsets() = with(binding.root) {
        val initialLeft = paddingLeft
        val initialTop = paddingTop
        val initialRight = paddingRight
        val initialBottom = paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(this) { view, windowInsets ->
            val systemBars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                initialLeft + systemBars.left,
                initialTop + systemBars.top,
                initialRight + systemBars.right,
                initialBottom + systemBars.bottom
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(this)
    }

    private fun setupColorPalette() {
        val density = resources.displayMetrics.density
        val outline = ContextCompat.getColor(this, R.color.outline)
        colorButtons = binding.llPaintColors.children.filterIsInstance<ImageButton>().map { button ->
            val color = button.tag.toString().toColorInt()
            val swatch = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke(density.roundToInt(), outline)
            }
            button.setImageDrawable(InsetDrawable(swatch, (8 * density).roundToInt()))
            button.setOnClickListener { viewModel.selectColor(color) }
            color to button
        }.toList()
    }

    private fun showBrushSizeChooserDialog() {
        val sizes = resources.getStringArray(R.array.brush_size_labels)
        AlertDialog.Builder(this)
            .setTitle(R.string.brush_size)
            .setSingleChoiceItems(sizes, viewModel.uiState.value.brushSizeIndex) { dialog, index ->
                viewModel.selectBrushSize(index)
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmClearCanvas() {
        if (!viewModel.uiState.value.hasDrawing) return
        AlertDialog.Builder(this)
            .setTitle(R.string.clear_canvas)
            .setMessage(R.string.clear_canvas_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.clear) { _, _ -> viewModel.clear() }
            .show()
    }

    private fun exportDrawing() {
        captureDrawing()?.let(viewModel::prepareExport)?.let(createDrawing::launch)
    }

    private fun captureDrawing(): Bitmap? {
        val state = viewModel.uiState.value
        val drawing = binding.flDrawingViewContainer
        if (state.isExporting || state.isPreparingShare || drawing.width == 0 || drawing.height == 0) return null
        binding.drawingView.render(state.strokes, state.activeStroke)
        return drawing.drawToBitmap(Bitmap.Config.ARGB_8888)
    }

    private fun openShareSheet(uri: Uri) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(send, null))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.drawing_share_failed, Toast.LENGTH_SHORT).show()
        }
    }
}

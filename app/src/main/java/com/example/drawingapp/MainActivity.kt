package com.example.drawingapp

import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.core.view.drawToBitmap
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.drawingapp.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentPaintButton: ImageButton? = null
    private var pendingExport: Bitmap? = null

    private val chooseBackground = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let(binding.ivBackground::setImageURI)
    }

    private val createDrawing = registerForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bitmap = pendingExport
        pendingExport = null
        if (uri != null && bitmap != null) {
            lifecycleScope.launch { writeBitmap(uri, bitmap) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()

        with(binding) {
            flDrawingViewContainer.clipToOutline = true
            drawingView.setSizeForBrush(DEFAULT_BRUSH_SIZE)
            setupColorPalette()
            ibGallery.setOnClickListener { chooseBackground.launch("image/*") }
            ibUndo.setOnClickListener { drawingView.undo() }
            ibRedo.setOnClickListener { drawingView.redo() }
            ibBrushDialog.setOnClickListener { showBrushSizeChooserDialog() }
            ibClear.setOnClickListener { confirmClearCanvas() }
            ibStore.setOnClickListener { exportDrawing() }
        }
    }

    private fun applySystemBarInsets() = with(binding.root) {
        val initialLeft = paddingLeft
        val initialTop = paddingTop
        val initialRight = paddingRight
        val initialBottom = paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(this) { view, windowInsets ->
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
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
        binding.llPaintColors.children.filterIsInstance<ImageButton>().forEach { button ->
            button.setOnClickListener { selectPaint(button) }
        }
        selectPaint(binding.llPaintColors.getChildAt(0) as ImageButton)
    }

    private fun selectPaint(button: ImageButton) {
        if (button == currentPaintButton) return
        binding.drawingView.setColor(button.tag.toString())
        button.setImageDrawable(ContextCompat.getDrawable(this, R.drawable.pallet_pressed))
        currentPaintButton?.setImageDrawable(
            ContextCompat.getDrawable(this, R.drawable.pallet_normal)
        )
        currentPaintButton = button
    }

    private fun showBrushSizeChooserDialog() {
        val sizes = resources.getStringArray(R.array.brush_size_labels)
        AlertDialog.Builder(this)
            .setTitle(R.string.brush_size)
            .setItems(sizes) { _, index ->
                binding.drawingView.setSizeForBrush(BRUSH_SIZES[index])
            }
            .show()
    }

    private fun confirmClearCanvas() {
        if (!binding.drawingView.hasDrawing()) return
        AlertDialog.Builder(this)
            .setTitle(R.string.clear_canvas)
            .setMessage(R.string.clear_canvas_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.clear) { _, _ -> binding.drawingView.clear() }
            .show()
    }

    private fun exportDrawing() {
        val drawing = binding.flDrawingViewContainer
        if (drawing.width == 0 || drawing.height == 0) return
        pendingExport = drawing.drawToBitmap(Bitmap.Config.ARGB_8888)
        createDrawing.launch("KidCreation-${System.currentTimeMillis()}.png")
    }

    private suspend fun writeBitmap(uri: Uri, bitmap: Bitmap) {
        val saved = withContext(Dispatchers.IO) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { stream ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                } ?: error("Unable to open the selected file")
            }.isSuccess
        }
        Toast.makeText(
            this,
            if (saved) R.string.drawing_saved else R.string.drawing_save_failed,
            Toast.LENGTH_SHORT
        ).show()
    }

    private companion object {
        const val DEFAULT_BRUSH_SIZE = 12f
        val BRUSH_SIZES = floatArrayOf(4f, 8f, 12f, 20f, 32f)
    }
}

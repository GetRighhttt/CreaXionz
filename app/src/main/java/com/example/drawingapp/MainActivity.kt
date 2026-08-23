package com.example.drawingapp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.lifecycle.lifecycleScope
import com.example.drawingapp.view.DrawingView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var drawingView: DrawingView
    private lateinit var drawingContainer: FrameLayout
    private var currentPaintButton: ImageButton? = null
    private var pendingExport: Bitmap? = null

    private val chooseBackground = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { findViewById<ImageView>(R.id.iv_background).setImageURI(it) }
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
        setContentView(R.layout.activity_main)

        drawingView = findViewById(R.id.drawing_view)
        drawingContainer = findViewById(R.id.fl_drawing_view_container)
        drawingView.setSizeForBrush(DEFAULT_BRUSH_SIZE)

        setupColorPalette()
        findViewById<View>(R.id.ib_gallery).setOnClickListener {
            chooseBackground.launch("image/*")
        }
        findViewById<View>(R.id.ib_undo).setOnClickListener { drawingView.undo() }
        findViewById<View>(R.id.ib_redo).setOnClickListener { drawingView.redo() }
        findViewById<View>(R.id.ib_brush_dialog).setOnClickListener {
            showBrushSizeChooserDialog()
        }
        findViewById<View>(R.id.ib_clear).setOnClickListener { confirmClearCanvas() }
        findViewById<View>(R.id.ib_store).setOnClickListener { exportDrawing() }
    }

    private fun setupColorPalette() {
        val palette = findViewById<LinearLayout>(R.id.ll_paint_colors)
        palette.children.filterIsInstance<ImageButton>().forEach { button ->
            button.setOnClickListener { selectPaint(button) }
        }
        selectPaint(palette.getChildAt(0) as ImageButton)
    }

    private fun selectPaint(button: ImageButton) {
        if (button == currentPaintButton) return
        drawingView.setColor(button.tag.toString())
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
            .setItems(sizes) { _, index -> drawingView.setSizeForBrush(BRUSH_SIZES[index]) }
            .show()
    }

    private fun confirmClearCanvas() {
        if (!drawingView.hasDrawing()) return
        AlertDialog.Builder(this)
            .setTitle(R.string.clear_canvas)
            .setMessage(R.string.clear_canvas_message)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.clear) { _, _ -> drawingView.clear() }
            .show()
    }

    private fun exportDrawing() {
        if (drawingContainer.width == 0 || drawingContainer.height == 0) return
        pendingExport = getBitmapFromView(drawingContainer)
        createDrawing.launch("KidCreation-${System.currentTimeMillis()}.png")
    }

    private fun getBitmapFromView(view: View): Bitmap =
        Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            view.background?.draw(canvas) ?: canvas.drawColor(Color.WHITE)
            view.draw(canvas)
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

package com.example.drawingapp.view

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.ViewGroup.LayoutParams
import android.widget.Toast
import androidx.core.net.toUri
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import com.example.drawingapp.R
import com.example.drawingapp.databinding.DialogEditorGuideBinding

/**
 * Walks through the canvas and its controls without changing the drawing session.
 *
 * @author Stefan Bayne
 * @since 2026-12-05
 */
internal class EditorGuideDialog(context: Context, private val animate: Boolean) : Dialog(context) {
    private lateinit var binding: DialogEditorGuideBinding
    private var showsTools = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = DialogEditorGuideBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val metrics = context.resources.displayMetrics
        val width = minOf(metrics.widthPixels - (48 * metrics.density).toInt(), (460 * metrics.density).toInt())
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window?.setLayout(width, LayoutParams.WRAP_CONTENT)
        binding.guideClose.setOnClickListener { dismiss() }
        binding.guidePrivacy.setOnClickListener {
            val policy = context.getString(R.string.privacy_policy_url).toUri()
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, policy))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.privacy_policy_open_failed, Toast.LENGTH_SHORT).show()
            }
        }
        binding.guideBack.setOnClickListener { showPage(false) }
        binding.guideNext.setOnClickListener {
            if (showsTools) dismiss() else showPage(true)
        }
        showPage(false)
    }

    private fun showPage(tools: Boolean) = with(binding) {
        showsTools = tools
        val step = if (tools) 2 else 1
        val title = context.getString(if (tools) R.string.guide_tools_title else R.string.guide_canvas_title)
        guideTitle.text = title
        guideTitle.contentDescription = context.getString(R.string.guide_step_title, title, step, 2)
        guideProgress.text = context.getString(R.string.guide_step, step, 2)
        guideCanvasBody.isVisible = !tools
        guideTools.isVisible = tools
        guideBack.isInvisible = !tools
        guideNext.setText(if (tools) R.string.guide_done else R.string.guide_next)
        guideScroll.scrollTo(0, 0)
        if (animate) {
            guideBubble.animate().cancel()
            guideBubble.alpha = 0.5f
            guideBubble.scaleX = 0.97f
            guideBubble.scaleY = 0.97f
            guideBubble.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180).start()
        }
    }
}

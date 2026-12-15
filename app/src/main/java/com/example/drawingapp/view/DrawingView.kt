package com.example.drawingapp.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import com.example.drawingapp.R
import com.example.drawingapp.presentation.AndroidDrawingRenderer
import com.example.drawingapp.presentation.DrawingCanvasUiState
import com.example.drawingapp.presentation.DrawingDocumentGeometry
import com.example.drawingapp.presentation.DrawingTool
import com.example.drawingapp.presentation.EditorAction
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Hosts the native canvas in Compose. Document bounds are captured once by the ViewModel. Fit and
 * centered 1–6× zoom remain renderer state; input is transformed back into document units before
 * synchronous dispatch. Android microscope panning is a separate gesture adaptation, not added here.
 * A navigation sequence cancels provisional input and suppresses drawing through the last finger-up.
 * Fill requires a stationary single-pointer tap, so pinching cannot leave an accidental fill.
 *
 * @author Stefan Bayne
 * @since 2022-06-15
 */
class DrawingView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val renderer = AndroidDrawingRenderer()
    private var state = DrawingCanvasUiState()
    private var document: DrawingDocumentGeometry? = null
    private var tool = DrawingTool.BRUSH
    private var activePointer = MotionEvent.INVALID_POINTER_ID
    private var sequenceTool = tool
    private var downX = 0f
    private var downY = 0f
    private var suppressed = false
    private var zoom = 1f
    private var previousFill: DrawingCanvasUiState? = null
    private var initialized = false
    private var fillProgress = 1f
    private var fillAnimator: ValueAnimator? = null
    private val revealPath = Path()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoom = (zoom * detector.scaleFactor).coerceIn(1f, 6f)
            invalidate()
            return true
        }
    })
    internal var onAction: ((EditorAction) -> Unit)? = null

    init { contentDescription = context.getString(R.string.drawing_canvas) }

    internal fun render(canvas: DrawingCanvasUiState, geometry: DrawingDocumentGeometry?, selectedTool: DrawingTool) {
        if (tool != selectedTool) cancelTouch()
        tool = selectedTool
        document = geometry
        if (initialized && canvas.fillRevision != state.fillRevision) {
            fillAnimator?.cancel()
            previousFill = state
            fillProgress = 0f
            fillAnimator = animateBackgroundFill { progress ->
                fillProgress = progress
                if (progress >= 1f) previousFill = null
                invalidate()
            }
        }
        initialized = true
        state = canvas
        configureDocumentIfNeeded()
        postInvalidateOnAnimation()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        cancelTouch()
        configureDocumentIfNeeded()
    }

    private fun configureDocumentIfNeeded() {
        if (document == null && width > 0 && height > 0) {
            val density = resources.displayMetrics.density
            onAction?.invoke(EditorAction.ConfigureDocument(DrawingDocumentGeometry(width / density, height / density, density)))
        }
    }

    private val documentScale: Float get() = document?.let { min(width / it.width, height / it.height) * zoom } ?: 1f
    private val offsetX: Float get() = (width - (document?.width ?: 0f) * documentScale) / 2f
    private val offsetY: Float get() = (height - (document?.height ?: 0f) * documentScale) / 2f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val geometry = document ?: return
        canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.scale(documentScale, documentScale)
        canvas.clipRect(0f, 0f, geometry.width, geometry.height)
        val previous = previousFill
        if (previous != null && fillProgress < 1f) {
            renderer.drawBackground(canvas, geometry, previous.backgroundColor, previous.background)
            val radius = hypot(max(state.fillX, geometry.width - state.fillX), max(state.fillY, geometry.height - state.fillY)) * fillProgress
            revealPath.reset()
            revealPath.addCircle(state.fillX, state.fillY, radius, Path.Direction.CW)
            canvas.save()
            canvas.clipPath(revealPath)
            renderer.drawBackground(canvas, geometry, state.backgroundColor, state.background)
            canvas.restore()
            renderer.drawStrokes(canvas, geometry, state.strokes, state.activeStroke)
        } else renderer.draw(canvas, geometry, state)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            cancelTouch()
            suppressed = true
        }
        scaleDetector.onTouchEvent(event)
        if (suppressed) {
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                suppressed = false
                parent?.requestDisallowInterceptTouchEvent(false)
            }
            return true
        }
        fun x(value: Float) = (value - offsetX) / documentScale
        fun y(value: Float) = (value - offsetY) / documentScale
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                activePointer = event.getPointerId(0)
                downX = event.x
                downY = event.y
                sequenceTool = tool
                onAction?.invoke(EditorAction.BeginStroke(x(event.x), y(event.y)))
            }
            MotionEvent.ACTION_MOVE -> {
                val index = event.findPointerIndex(activePointer)
                if (index < 0) return true
                if (sequenceTool == DrawingTool.FILL) {
                    if (hypot(event.getX(index) - downX, event.getY(index) - downY) > touchSlop) {
                        cancelTouch()
                        suppressed = true
                    }
                } else {
                    for (history in 0 until event.historySize) {
                        onAction?.invoke(EditorAction.MoveStroke(x(event.getHistoricalX(index, history)), y(event.getHistoricalY(index, history))))
                    }
                    onAction?.invoke(EditorAction.MoveStroke(x(event.getX(index)), y(event.getY(index))))
                }
            }
            MotionEvent.ACTION_UP -> {
                if (activePointer != MotionEvent.INVALID_POINTER_ID) {
                    val stationary = hypot(event.x - downX, event.y - downY) <= touchSlop
                    if (sequenceTool == DrawingTool.FILL && !stationary) onAction?.invoke(EditorAction.CancelStroke)
                    else onAction?.invoke(EditorAction.EndStroke(x(event.x), y(event.y)))
                    releasePointer()
                    performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> cancelTouch()
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    private fun cancelTouch() {
        if (activePointer != MotionEvent.INVALID_POINTER_ID) onAction?.invoke(EditorAction.CancelStroke)
        releasePointer()
    }

    private fun releasePointer() {
        activePointer = MotionEvent.INVALID_POINTER_ID
        parent?.requestDisallowInterceptTouchEvent(false)
    }

    override fun onDetachedFromWindow() {
        cancelTouch()
        fillAnimator?.cancel()
        fillAnimator = null
        previousFill = null
        fillProgress = 1f
        super.onDetachedFromWindow()
    }
}

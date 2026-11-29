package com.example.dynamicisland

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View

class IslandView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    var prefs: IslandPrefs.Values = IslandPrefs.get(context)
    var state: IslandState = IslandState.idle()
    var expanded: Boolean = false
    var onToggle: (() -> Unit)? = null

    private var animProgress = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 180
        addUpdateListener {
            animProgress = it.animatedValue as Float
            invalidate()
        }
    }

    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1f
    }
    private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 255, 255, 255)
    }
    private val artPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(55, 255, 255, 255)
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
    }

    init {
        isClickable = true
    }

    fun setState(newState: IslandState, expand: Boolean) {
        state = newState
        updateExpanded(expand)
        invalidate()
    }

    fun updateExpanded(value: Boolean) {
        if (expanded == value) return
        expanded = value
        if (value) animator.start() else animator.reverse()
    }

    fun refreshPrefs() {
        prefs = IslandPrefs.get(context)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()
        val radius = prefs.cornerRadiusDp * density

        shadowPaint.color = Color.argb(70, 0, 0, 0)
        canvas.drawRoundRect(0f, 3f * density, w, h + 3f * density, radius, radius, shadowPaint)

        backgroundPaint.color = Color.rgb(7, 7, 9)
        canvas.drawRoundRect(0f, 0f, w, h, radius, radius, backgroundPaint)

        strokePaint.color = Color.argb(42, 255, 255, 255)
        strokePaint.strokeWidth = density
        canvas.drawRoundRect(
            0.5f * density, 0.5f * density,
            w - 0.5f * density, h - 0.5f * density,
            radius, radius, strokePaint,
        )

        titlePaint.textSize = sp(if (expanded) 15f else 13f)
        subPaint.textSize = sp(if (expanded) 12f else 12f)

        when (state.kind) {
            IslandState.Kind.IDLE -> drawIdle(canvas, w, h, density)
            IslandState.Kind.NOTIFICATION,
            IslandState.Kind.MEDIA -> drawContent(canvas, w, h, density)
        }
    }

    private fun drawIdle(canvas: Canvas, w: Float, h: Float, density: Float) {
        val cx = w / 2f
        val cy = h / 2f
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 255, 255, 255)
        }
        canvas.drawCircle(cx - 5f * density, cy, 2.6f * density, dotPaint)
        canvas.drawCircle(cx + 5f * density, cy, 2.6f * density, dotPaint)
    }

    private fun drawContent(canvas: Canvas, w: Float, h: Float, density: Float) {
        val art = state.albumArt
        if (art != null) {
            drawAlbumArt(canvas, art, 20f * density, h / 2f, 13f * density)
        } else if (state.kind == IslandState.Kind.MEDIA) {
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(90, 200, 250) }
            canvas.drawCircle(20f * density, h / 2f, 5f * density, dot)
        }

        val textX = if (art != null || state.kind == IslandState.Kind.MEDIA) 40f * density else 15f * density
        val primary = state.title.ifBlank { state.subtitle }

        if (expanded) {
            val titleY = 34f * density
            val subY = 56f * density
            canvas.drawText(fit(primary, titlePaint, w - textX - 40f * density), textX, titleY, titlePaint)
            if (state.subtitle.isNotBlank() && state.title.isNotBlank()) {
                canvas.drawText(fit(state.subtitle, subPaint, w - textX - 40f * density), textX, subY, subPaint)
            }
            val closePaint = TextPaint(subPaint).apply { color = Color.argb(150, 255, 255, 255) }
            canvas.drawText("×", w - 26f * density, 34f * density, closePaint)

            if (state.progress in 0f..1f) {
                val barLeft = 16f * density
                val barRight = w - 16f * density
                val barTop = h - 24f * density
                val barBottom = h - 20f * density
                canvas.drawRoundRect(barLeft, barTop, barRight, barBottom, 2f * density, 2f * density, trackPaint)
                val end = barLeft + (barRight - barLeft) * state.progress
                canvas.drawRoundRect(barLeft, barTop, end, barBottom, 2f * density, 2f * density, progressPaint)
            }
        } else {
            val baseline = h / 2f + 5f * density
            canvas.drawText(fit(primary, titlePaint, w - textX - 12f * density), textX, baseline, titlePaint)
        }
    }

    private fun drawAlbumArt(canvas: Canvas, bitmap: android.graphics.Bitmap, cx: Float, cy: Float, radius: Float) {
        val size = minOf(bitmap.width, bitmap.height)
        if (size <= 0) return
        val scale = radius * 2f / size
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(cx - bitmap.width * scale / 2f, cy - bitmap.height * scale / 2f)
        }
        shader.setLocalMatrix(matrix)
        artPaint.shader = shader
        canvas.drawCircle(cx, cy, radius, artPaint)
        artPaint.shader = null
    }

    private fun fit(text: String, paint: Paint, maxWidth: Float): String {
        if (text.isEmpty() || paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end).trimEnd() + "…"
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density

    private fun sp(value: Float): Float =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics)

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            onToggle?.invoke()
            performClick()
            return true
        }
        return true
    }
}

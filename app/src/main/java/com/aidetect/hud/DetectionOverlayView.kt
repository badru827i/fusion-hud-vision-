package com.aidetect.hud

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Transparent live detection layer. Coordinates are normalized to the camera frame. */
class DetectionOverlayView(context: Context) : View(context) {
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 235, 255)
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 22f
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
    }
    private val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(210, 0, 45, 75)
        style = Paint.Style.FILL
    }
    @Volatile private var detections: List<DetectionBox> = emptyList()
    @Volatile private var status = "AI OBJECT DETECTION • STARTING"

    fun setDetections(value: List<DetectionBox>) {
        detections = value
        status = if (value.isEmpty()) "AI ONLINE • NO OBJECT DETECTED" else "AI ONLINE • ${value.size} OBJECT(S)"
        invalidate()
    }

    fun setStatus(value: String) {
        status = value
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val sx = w / 1536f
        val sy = h / 864f
        canvas.save()
        canvas.scale(sx, sy)
        textPaint.textSize = 20f
        val labelWidth = textPaint.measureText(status) + 28f
        tagPaint.color = Color.argb(205, 0, 20, 38)
        canvas.drawRoundRect(RectF(520f, 100f, 520f + labelWidth, 137f), 8f, 8f, tagPaint)
        textPaint.color = Color.rgb(0, 235, 255)
        canvas.drawText(status, 534f, 125f, textPaint)

        for (item in detections) {
            val rect = RectF(item.left * 1536f, item.top * 864f, item.right * 1536f, item.bottom * 864f)
            boxPaint.color = Color.rgb(0, 235, 255)
            canvas.drawRoundRect(rect, 8f, 8f, boxPaint)
            val confidence = if (item.confidence > 0f) " ${(item.confidence * 100).toInt()}%" else ""
            val label = item.label.uppercase() + confidence
            textPaint.textSize = 19f
            val tw = textPaint.measureText(label) + 18f
            val labelTop = (rect.top - 30f).coerceAtLeast(142f)
            tagPaint.color = Color.argb(220, 0, 55, 85)
            canvas.drawRoundRect(RectF(rect.left, labelTop, rect.left + tw, labelTop + 26f), 5f, 5f, tagPaint)
            textPaint.color = Color.WHITE
            canvas.drawText(label, rect.left + 9f, labelTop + 19f, textPaint)
        }
        canvas.restore()
    }
}
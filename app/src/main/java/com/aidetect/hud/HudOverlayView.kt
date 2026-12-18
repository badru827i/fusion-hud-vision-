package com.aidetect.hud

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

class HudOverlayView(context: Context) : View(context) {
    private val cyan = Color.rgb(0, 210, 255)
    private val green = Color.rgb(0, 255, 120)
    private val amber = Color.rgb(255, 190, 45)
    private val ink = Color.argb(218, 2, 14, 30)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cameraOnline = false
    private var scanning = true
    private var sweep = 0f
    private var inferenceError = false
    private var detections: List<DetectionItem> = emptyList()
    private var frameWidth = 1
    private var frameHeight = 1

    fun setCameraState(value: Boolean) { cameraOnline = value; invalidate() }
    fun setInferenceError(value: Boolean) { inferenceError = value; invalidate() }
    fun setDetections(items: List<DetectionItem>, width: Int, height: Int) {
        detections = items
        frameWidth = width.coerceAtLeast(1)
        frameHeight = height.coerceAtLeast(1)
        inferenceError = false
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sx = width / 1536f
        val sy = height / 864f
        canvas.save()
        canvas.scale(sx, sy)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(92, 0, 7, 22)
        canvas.drawRect(0f, 0f, 1536f, 864f, paint)
        grid(canvas)
        drawDetectionBoxes(canvas)
        header(canvas)

        panel(canvas, 20f, 102f, 438f, 352f, "SYSTEM STATUS")
        val status = listOf(
            "CAMERA" to if (cameraOnline) "ACTIVE" else "WAITING",
            "AI ENGINE" to if (inferenceError) "ERROR" else "ML KIT",
            "OBJECTS" to detections.size.toString(),
            "TRACKING" to if (detections.any { it.trackingId != null }) "ACTIVE" else "SEARCHING"
        )
        status.forEachIndexed { i, pair ->
            val y = 160f + i * 43f
            text(canvas, "◈  ${pair.first}", 48f, y, 17f, Color.WHITE)
            text(canvas, pair.second, 270f, y, 17f, if (inferenceError) amber else green)
            rule(canvas, 42f, y + 13f, 420f, y + 13f)
        }
        text(canvas, "LIVE INFERENCE", 42f, 350f, 18f, cyan)
        text(canvas, if (inferenceError) "INFERENCE ERROR" else "ON-DEVICE OBJECT DETECTOR", 45f, 390f, 14f, Color.WHITE)
        text(canvas, "CAMERA FPS: DEVICE DEPENDENT", 45f, 420f, 12f, cyan)

        panel(canvas, 20f, 470f, 458f, 610f, "VISION FEED")
        text(canvas, if (cameraOnline) "CAMERA STREAM ACTIVE" else "CAMERA PERMISSION REQUIRED", 48f, 530f, 15f, cyan)
        text(canvas, "LIVE BOXES ARE DRAWN OVER CAMERA", 48f, 566f, 12f, Color.WHITE)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = cyan
        canvas.drawRect(48f, 490f, 430f, 590f, paint)

        panel(canvas, 20f, 626f, 458f, 770f, "SENSOR STATUS")
        text(canvas, "RGB CAMERA  •  ACTIVE", 45f, 690f, 14f, green)
        text(canvas, "DEPTH SENSOR  •  NOT VERIFIED", 45f, 725f, 13f, amber)
        text(canvas, "NO METRIC DISTANCE CLAIM", 45f, 750f, 11f, Color.WHITE)

        radar(canvas)

        panel(canvas, 1100f, 102f, 1515f, 336f, "LIVE DETECTIONS")
        if (detections.isEmpty()) {
            text(canvas, if (cameraOnline) "SEARCHING FOR OBJECTS..." else "WAITING FOR CAMERA", 1128f, 175f, 15f, Color.WHITE)
            text(canvas, "NO DETECTIONS YET", 1128f, 215f, 13f, cyan)
        } else {
            detections.take(4).forEachIndexed { i, item ->
                val y = 165f + i * 43f
                val score = item.confidence?.let { "${(it * 100).toInt()}%" } ?: "LABEL N/A"
                text(canvas, "▣  ${item.label.uppercase()}", 1128f, y, 15f, Color.WHITE)
                text(canvas, score, 1390f, y, 15f, green)
                rule(canvas, 1120f, y + 14f, 1495f, y + 14f)
            }
        }

        panel(canvas, 1080f, 355f, 1515f, 580f, "OBJECT INTELLIGENCE")
        val selected = detections.firstOrNull()
        if (selected == null) {
            text(canvas, "SELECTED OBJECT: NONE", 1110f, 415f, 14f, Color.WHITE)
            text(canvas, "SHAPE / MATERIAL: WAITING", 1110f, 450f, 13f, amber)
            text(canvas, "DEPTH: MODEL NOT INSTALLED", 1110f, 485f, 13f, amber)
        } else {
            val ratio = if (selected.height > 0f) selected.width / selected.height else 0f
            val shape = when {
                ratio > 1.35f -> "WIDE / RECTANGULAR"
                ratio < 0.72f -> "TALL / NARROW"
                else -> "ROUGHLY COMPACT"
            }
            text(canvas, "OBJECT: ${selected.label.uppercase()}", 1110f, 410f, 15f, Color.WHITE)
            text(canvas, "TRACK ID: ${selected.trackingId ?: "UNAVAILABLE"}", 1110f, 445f, 13f, cyan)
            text(canvas, "2D SHAPE: $shape", 1110f, 480f, 13f, green)
            text(canvas, "MATERIAL: NOT CLASSIFIED", 1110f, 515f, 13f, amber)
            text(canvas, "DEPTH: NOT AVAILABLE", 1110f, 550f, 13f, amber)
        }

        panel(canvas, 1100f, 598f, 1515f, 770f, "RADAR CONTACT LOG")
        detections.take(4).forEachIndexed { i, item ->
            val dx = ((item.centerX / frameWidth) - 0.5f) * 2f
            val dy = ((item.centerY / frameHeight) - 0.5f) * 2f
            text(canvas, "${item.label.uppercase()}  REL ${if (dx < 0) "L" else "R"} ${(kotlin.math.abs(dx) * 100).toInt()}%", 1120f, 645f + i * 27f, 12f, cyan)
        }
        if (detections.isEmpty()) text(canvas, "RADAR HAS NO LIVE CONTACTS", 1120f, 650f, 13f, Color.WHITE)

        panel(canvas, 478f, 625f, 650f, 770f, "RANGE")
        text(canvas, "N/A", 500f, 690f, 26f, amber)
        text(canvas, "NO DEPTH MODEL", 500f, 742f, 13f, Color.WHITE)
        panel(canvas, 895f, 625f, 1070f, 770f, "BEARING")
        text(canvas, "RELATIVE", 910f, 690f, 20f, cyan)
        text(canvas, "IMAGE PLANE", 910f, 742f, 13f, Color.WHITE)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = cyan
        canvas.drawCircle(770f, 700f, 78f, paint); canvas.drawCircle(770f, 700f, 94f, paint)
        text(canvas, "AI", 746f, 713f, 38f, cyan)

        panel(canvas, 18f, 790f, 1518f, 850f, "")
        val controls = listOf("MENU", if (scanning) "SCAN ON" else "SCAN OFF", "RADAR", "ANALYZE", "AI DETECT  v2.0", "3D VIEW", "SETTINGS", "EXIT")
        val xs = listOf(45f, 205f, 365f, 525f, 685f, 960f, 1130f, 1350f)
        controls.forEachIndexed { i, value -> text(canvas, value, xs[i], 829f, if (i == 4) 22f else 16f, cyan) }
        canvas.restore()
        postInvalidateDelayed(80)
    }

    private fun drawDetectionBoxes(c: Canvas) {
        if (!scanning) return
        detections.forEach { item ->
            val rect = RectF(
                item.left / frameWidth * 1536f,
                item.top / frameHeight * 864f,
                item.right / frameWidth * 1536f,
                item.bottom / frameHeight * 864f
            )
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; paint.color = cyan
            c.drawRect(rect, paint)
            paint.style = Paint.Style.FILL; paint.color = Color.argb(210, 0, 20, 42)
            val label = "${item.label.uppercase()} ${item.confidence?.let { (it * 100).toInt().toString() + "%" } ?: ""}"
            c.drawRect(rect.left, (rect.top - 27f).coerceAtLeast(88f), rect.left + 210f, rect.top, paint)
            text(c, label, rect.left + 5f, (rect.top - 8f).coerceAtLeast(105f), 14f, cyan)
        }
    }

    private fun grid(c: Canvas) {
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 1f
        paint.color = Color.argb(28, 0, 210, 255)
        for (x in 0..1536 step 48) c.drawLine(x.toFloat(), 85f, x.toFloat(), 780f, paint)
        for (y in 85..780 step 48) c.drawLine(0f, y.toFloat(), 1536f, y.toFloat(), paint)
    }

    private fun header(c: Canvas) {
        panel(c, 18f, 16f, 1518f, 86f, "")
        text(c, "AI DETECT", 55f, 55f, 34f, Color.WHITE)
        text(c, "J.A.R.V.I.S  VISION SYSTEM", 58f, 75f, 11f, cyan)
        text(c, "REAL-TIME OBJECT DETECTION", 610f, 53f, 22f, cyan)
        text(c, if (cameraOnline) "● CAMERA ONLINE" else "● CAMERA OFFLINE", 1090f, 54f, 15f, if (cameraOnline) green else amber)
        text(c, "CORE v2.0", 1330f, 54f, 16f, Color.WHITE)
    }

    private fun radar(c: Canvas) {
        val cx = 770f; val cy = 340f
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = cyan
        listOf(42f, 84f, 126f, 168f).forEach { c.drawCircle(cx, cy, it, paint) }
        c.drawLine(cx - 184f, cy, cx + 184f, cy, paint)
        c.drawLine(cx, cy - 184f, cx, cy + 184f, paint)
        for (deg in 0..345 step 15) {
            val angle = Math.toRadians(deg.toDouble())
            val inner = if (deg % 45 == 0) 168f else 176f
            c.drawLine(cx + cos(angle).toFloat() * inner, cy + sin(angle).toFloat() * inner,
                cx + cos(angle).toFloat() * 184f, cy + sin(angle).toFloat() * 184f, paint)
        }
        val angle = Math.toRadians(sweep.toDouble())
        paint.strokeWidth = 8f; paint.color = Color.argb(70, 0, 210, 255)
        c.drawLine(cx, cy, cx + cos(angle).toFloat() * 164f, cy + sin(angle).toFloat() * 164f, paint)
        paint.strokeWidth = 2f; paint.color = cyan
        c.drawLine(cx, cy, cx + cos(angle).toFloat() * 164f, cy + sin(angle).toFloat() * 164f, paint)
        sweep = (sweep + 2f) % 360f
        detections.forEach { item ->
            val x = cx + ((item.centerX / frameWidth) - 0.5f) * 300f
            val y = cy + ((item.centerY / frameHeight) - 0.5f) * 300f
            paint.style = Paint.Style.FILL; paint.color = green
            c.drawCircle(x.coerceIn(cx - 160f, cx + 160f), y.coerceIn(cy - 160f, cy + 160f), 5f, paint)
        }
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.5f; paint.color = Color.WHITE
        c.drawCircle(cx, cy, 15f, paint)
        text(c, "N", cx - 7f, cy - 198f, 17f, cyan)
        text(c, "E", cx + 196f, cy + 6f, 17f, cyan)
        text(c, "W", cx - 211f, cy + 6f, 17f, cyan)
        text(c, "S", cx - 6f, cy + 218f, 17f, cyan)
        text(c, if (scanning) "LIVE CONTACTS" else "RADAR PAUSED", cx - 65f, cy + 34f, 12f, Color.WHITE)
    }

    private fun panel(c: Canvas, l: Float, t: Float, r: Float, b: Float, title: String) {
        paint.style = Paint.Style.FILL; paint.color = ink
        c.drawRoundRect(RectF(l, t, r, b), 16f, 16f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = cyan
        c.drawRoundRect(RectF(l, t, r, b), 16f, 16f, paint)
        if (title.isNotEmpty()) text(c, title, l + 20f, t + 30f, 18f, cyan)
    }

    private fun text(c: Canvas, value: String, x: Float, y: Float, size: Float, color: Int) {
        paint.style = Paint.Style.FILL; paint.color = color; paint.textSize = size
        paint.typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        c.drawText(value, x, y, paint)
    }

    private fun rule(c: Canvas, l: Float, t: Float, r: Float, b: Float) {
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 1f
        paint.color = Color.argb(85, 0, 210, 255); c.drawLine(l, t, r, b, paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            val x = event.x * 1536f / width
            val y = event.y * 864f / height
            if (y in 790f..860f && x in 190f..350f) { scanning = !scanning; invalidate() }
        }
        return true
    }
}
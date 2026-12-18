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

data class VisionDetection(val label: String, val confidence: Float, val centerX: Float)

class HudOverlayView(context: Context) : View(context) {
    private val cyan = Color.rgb(0, 210, 255)
    private val green = Color.rgb(0, 255, 90)
    private val ink = Color.argb(225, 2, 14, 30)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cameraOnline = false
    private var scanning = false
    private var detections: List<VisionDetection> = emptyList()
    private var detectionError = false
    private var sweep = 0f

    fun setCameraState(value: Boolean) { cameraOnline = value; invalidate() }
    fun setDetections(items: List<VisionDetection>) {
        detections = items
        detectionError = false
        invalidate()
    }
    fun setDetectionError() {
        detectionError = true
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sx = width / 1536f
        val sy = height / 864f
        canvas.save()
        canvas.scale(sx, sy)
        p.style = Paint.Style.FILL
        p.color = Color.argb(105, 0, 7, 22)
        canvas.drawRect(0f, 0f, 1536f, 864f, p)
        grid(canvas)
        header(canvas)
        panel(canvas, 20f, 102f, 438f, 352f, "SYSTEM STATUS")
        listOf("CAMERA" to if (cameraOnline) "ACTIVE" else "WAITING", "AI ENGINE" to "READY", "RADAR" to "ONLINE", "TRACKING" to if (scanning) "ACTIVE" else "STANDBY").forEachIndexed { i, pair ->
            val y = 160f + i * 43f
            txt(canvas, "◈  ${pair.first}", 48f, y, 17f, Color.WHITE)
            txt(canvas, pair.second, 270f, y, 17f, green)
            rule(canvas, 42f, y + 13f, 420f, y + 13f)
        }
        txt(canvas, "PERFORMANCE", 42f, 350f, 18f, cyan)
        for (i in 0..32) { p.color = cyan; canvas.drawRect(45f+i*10f, 405f-(12+(i*17)%42), 51f+i*10f, 405f, p) }
        txt(canvas, "98%", 330f, 423f, 34f, cyan)

        panel(canvas, 20f, 470f, 458f, 610f, "CAMERA VIEW")
        txt(canvas, if (cameraOnline) "LIVE CAMERA PREVIEW" else "CAMERA PERMISSION REQUIRED", 48f, 530f, 17f, cyan)
        txt(canvas, "DETECTION BOXES • AWAITING MODEL", 48f, 566f, 13f, Color.WHITE)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = cyan
        canvas.drawRect(48f, 490f, 430f, 590f, p)
        panel(canvas, 20f, 626f, 458f, 770f, "DEPTH MAP")
        txt(canvas, "DEPTH ESTIMATION • MODEL PENDING", 45f, 690f, 14f, Color.WHITE)
        p.style = Paint.Style.FILL; p.color = Color.argb(130, 0, 150, 255)
        canvas.drawRoundRect(45f, 708f, 430f, 748f, 8f, 8f, p)

        radar(canvas)

        panel(canvas, 1100f, 102f, 1515f, 336f, "DETECTION RESULTS")
        val resultRows = detections.ifEmpty { emptyList() }
        if (detectionError) {
            txt(canvas, "DETECTION ERROR — CHECK MODEL / CAMERA", 1128f, 165f, 15f, Color.YELLOW)
        } else if (resultRows.isEmpty()) {
            txt(canvas, "NO OBJECTS DETECTED", 1128f, 165f, 16f, Color.WHITE)
            txt(canvas, "LIVE ON-DEVICE SCAN ACTIVE", 1128f, 205f, 14f, cyan)
        } else {
            resultRows.forEachIndexed { i, item ->
                val y = 165f + i * 43f
                val direction = when {
                    item.centerX < 0.38f -> "LEFT"
                    item.centerX > 0.62f -> "RIGHT"
                    else -> "CENTER"
                }
                txt(canvas, "▣  \${item.label}", 1128f, y, 17f, Color.WHITE)
                txt(canvas, "\${(item.confidence * 100).toInt()}%  $direction", 1320f, y, 15f, green)
                rule(canvas, 1120f, y + 14f, 1495f, y + 14f)
            }
        }
        panel(canvas, 1080f, 355f, 1515f, 580f, "3D HOLOGRAM")
        for (i in 0..8) {
            val x=1130f+i*40f; val h=40f+(i*37)%115
            p.style=Paint.Style.STROKE; p.strokeWidth=2f; p.color=cyan
            canvas.drawRect(x,540f-h,x+22f,540f,p)
            canvas.drawLine(x,540f-h,x+11f,522f-h,p)
        }
        panel(canvas, 1100f, 598f, 1515f, 770f, "LOG SYSTEM")
        listOf("AI Detection initialized", "Camera service ready", "Vision model pending", "Radar interface online").forEachIndexed { i, v ->
            txt(canvas, "[12:45:${17+i}]  $v", 1120f, 650f+i*28f, 13f, Color.WHITE)
        }

        panel(canvas, 478f, 625f, 650f, 770f, "DISTANCE")
        txt(canvas, "--.- m", 500f, 690f, 26f, cyan); txt(canvas, "SPEED  0.0 m/s", 500f, 742f, 17f, cyan)
        panel(canvas, 895f, 625f, 1070f, 770f, "DIRECTION")
        txt(canvas, "N 15°", 920f, 690f, 25f, cyan); txt(canvas, "ALTITUDE  --.- m", 920f, 742f, 16f, cyan)
        p.style=Paint.Style.STROKE; p.strokeWidth=7f; p.color=Color.BLUE
        canvas.drawCircle(770f,700f,78f,p); p.strokeWidth=2f; p.color=cyan; canvas.drawCircle(770f,700f,94f,p)
        txt(canvas, "AI", 746f,713f,38f,cyan)

        panel(canvas,18f,790f,1518f,850f,"")
        listOf("MENU","SCAN","RADAR","ANALYZE","AI DETECT  v1.0","3D MODE","SETTINGS","EXIT").forEachIndexed { i,v ->
            val x=listOf(45f,205f,365f,525f,685f,960f,1130f,1350f)[i]
            txt(canvas,v,x,829f,if(i==4)22f else 16f,cyan)
        }
        canvas.restore()
        postInvalidateDelayed(80)
    }

    private fun grid(c: Canvas) {
        p.style=Paint.Style.STROKE; p.strokeWidth=1f; p.color=Color.argb(35, Color.red(cyan), Color.green(cyan), Color.blue(cyan))
        for(x in 0..1536 step 48) c.drawLine(x.toFloat(),85f,x.toFloat(),780f,p)
        for(y in 85..780 step 48) c.drawLine(0f,y.toFloat(),1536f,y.toFloat(),p)
    }
    private fun header(c: Canvas) {
        panel(c,18f,16f,1518f,86f,"")
        txt(c,"AI DETECT",55f,55f,34f,Color.WHITE)
        txt(c,"J.A.R.V.I.S  VISION SYSTEM",58f,75f,11f,cyan)
        txt(c,"REAL-TIME OBJECT DETECTION",610f,53f,22f,cyan)
        txt(c,"● ONLINE",1120f,54f,17f,green); txt(c,"AI CORE",1280f,54f,16f,Color.WHITE); txt(c,"▰ 92%",1400f,54f,18f,green)
    }
    private fun radar(c: Canvas) {
        // Compact radar: keeps the central HUD clear and avoids colliding with side panels.
        val cx=770f; val cy=340f
        p.style=Paint.Style.STROKE; p.strokeWidth=2.4f; p.color=cyan
        listOf(42f,84f,126f,168f).forEachIndexed { i, radius ->
            p.alpha = if (i == 3) 230 else 145
            c.drawCircle(cx,cy,radius,p)
        }
        p.alpha=255
        c.drawLine(cx-184f,cy,cx+184f,cy,p)
        c.drawLine(cx,cy-184f,cx,cy+184f,p)
        for(a in 0..345 step 15) {
            val r=Math.toRadians(a.toDouble())
            val inner=if(a%45==0)168f else 176f
            c.drawLine(cx+cos(r).toFloat()*inner,cy+sin(r).toFloat()*inner,
                cx+cos(r).toFloat()*184f,cy+sin(r).toFloat()*184f,p)
        }
        // Animated sweep with a restrained glow.
        p.strokeWidth=9f
        p.color=Color.argb(75, Color.red(cyan), Color.green(cyan), Color.blue(cyan))
        val a=Math.toRadians(sweep.toDouble())
        c.drawLine(cx,cy,cx+cos(a).toFloat()*164f,cy+sin(a).toFloat()*164f,p)
        p.strokeWidth=2.5f
        p.color=cyan
        c.drawLine(cx,cy,cx+cos(a).toFloat()*164f,cy+sin(a).toFloat()*164f,p)
        sweep=(sweep+2f)%360f

        // Radar contacts are derived from live detector horizontal positions.
        p.style=Paint.Style.FILL
        detections.forEach { item ->
            val dx = (item.centerX - 0.5f) * 270f
            val dy = -72f - (item.confidence.coerceIn(0f, 1f) * 35f)
            p.color = green
            c.drawCircle(cx + dx, cy + dy, 5.5f, p)
        }
        p.color=Color.argb(210,0,160,255)
        c.drawCircle(cx,cy,15f,p)
        p.style=Paint.Style.STROKE; p.strokeWidth=1.5f; p.color=Color.WHITE
        c.drawCircle(cx,cy,21f,p)

        txt(c,"N",cx-7f,cy-198f,17f,cyan)
        txt(c,"E",cx+196f,cy+6f,17f,cyan)
        txt(c,"W",cx-211f,cy+6f,17f,cyan)
        txt(c,"S",cx-6f,cy+218f,17f,cyan)
        txt(c,if(scanning) "TARGET LOCK" else "RADAR STANDBY",cx-68f,cy+34f,12f,Color.WHITE)
    }
    private fun panel(c:Canvas,l:Float,t:Float,r:Float,b:Float,title:String) {
        p.style=Paint.Style.FILL; p.color=ink; c.drawRoundRect(RectF(l,t,r,b),16f,16f,p)
        p.style=Paint.Style.STROKE; p.strokeWidth=2.5f; p.color=cyan; c.drawRoundRect(RectF(l,t,r,b),16f,16f,p)
        if(title.isNotEmpty()) txt(c,title,l+20,t+30,19f,cyan)
    }
    private fun txt(c:Canvas,s:String,x:Float,y:Float,size:Float,color:Int) {
        p.style=Paint.Style.FILL; p.color=color; p.textSize=size; p.typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD); c.drawText(s,x,y,p)
    }
    private fun rule(c:Canvas,l:Float,t:Float,r:Float,b:Float) {
        p.style=Paint.Style.STROKE; p.strokeWidth=1f; p.color=Color.argb(85, Color.red(cyan), Color.green(cyan), Color.blue(cyan)); c.drawLine(l,t,r,b,p)
    }
    override fun onTouchEvent(event:MotionEvent):Boolean {
        if(event.action==MotionEvent.ACTION_UP) {
            val x=event.x*1536f/width; val y=event.y*864f/height
            if(y in 790f..860f && x in 190f..350f) { scanning=!scanning; invalidate() }
        }
        return true
    }
}
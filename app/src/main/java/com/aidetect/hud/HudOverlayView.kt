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
    private val green = Color.rgb(0, 255, 90)
    private val ink = Color.argb(225, 2, 14, 30)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var cameraOnline = false
    private var scanning = false
    private var sweep = 0f
    private var hologramAngle = 0f
    private var radioTelemetry = "Wi-Fi telemetry waiting\nCellular telemetry waiting"
    @Volatile private var detectedObjects: List<DetectionBox> = emptyList()

    fun setCameraState(value: Boolean) { cameraOnline = value; invalidate() }
    fun setRadioTelemetry(value: String) { radioTelemetry = value; invalidate() }
    fun setDetectedObjects(value: List<DetectionBox>) { detectedObjects = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.scale(width / 1536f, height / 864f)
        p.style = Paint.Style.FILL
        p.color = Color.argb(105, 0, 7, 22)
        canvas.drawRect(0f, 0f, 1536f, 864f, p)
        grid(canvas)
        header(canvas)

        panel(canvas, 20f, 102f, 438f, 352f, "SYSTEM STATUS")
        listOf("CAMERA" to if (cameraOnline) "ACTIVE" else "WAITING", "AI ENGINE" to "MODEL REQUIRED", "RADIO INPUT" to "TELEMETRY", "TRACKING" to if (scanning) "ACTIVE" else "STANDBY").forEachIndexed { i, pair ->
            val y = 160f + i * 43f
            txt(canvas, "◈  ${pair.first}", 48f, y, 17f, Color.WHITE)
            txt(canvas, pair.second, 270f, y, 15f, green)
            rule(canvas, 42f, y + 13f, 420f, y + 13f)
        }
        txt(canvas, "PERFORMANCE • UI", 42f, 350f, 18f, cyan)
        for (i in 0..32) { p.color = cyan; canvas.drawRect(45f+i*10f, 405f-(12+(i*17)%42), 51f+i*10f, 405f, p) }
        txt(canvas, "HUD", 330f, 423f, 25f, cyan)

        panel(canvas, 20f, 470f, 458f, 610f, "CAMERA VIEW")
        txt(canvas, if (cameraOnline) "LIVE CAMERA PREVIEW" else "CAMERA PERMISSION REQUIRED", 48f, 530f, 16f, cyan)
        txt(canvas, if (detectedObjects.isEmpty()) "NO OBJECT IN CURRENT FRAME" else "${detectedObjects.size} OBJECT(S) DETECTED", 48f, 566f, 13f, Color.WHITE)
        p.style = Paint.Style.STROKE; p.strokeWidth = 3f; p.color = cyan
        canvas.drawRect(48f, 490f, 430f, 590f, p)

        panel(canvas, 20f, 626f, 458f, 770f, "RADIO TELEMETRY")
        val radioLines = radioTelemetry.split("\n")
        txt(canvas, radioLines.getOrElse(0) { "Wi-Fi unavailable" }.take(48), 42f, 690f, 14f, Color.WHITE)
        txt(canvas, radioLines.getOrElse(1) { "Cellular unavailable" }.take(48), 42f, 724f, 14f, cyan)
        txt(canvas, "RSSI IS NOT OBJECT DETECTION", 42f, 750f, 11f, green)

        radar(canvas)

        panel(canvas, 1100f, 102f, 1515f, 336f, "DETECTION RESULTS")
        listOf(
            "CAMERA AI" to if (detectedObjects.isEmpty()) "SCANNING" else "${detectedObjects.size} FOUND",
            "WI-FI RADIO" to "RSSI ONLY",
            "CELLULAR" to "4G / 5G INFO",
            "FUSION" to "CAMERA + RADIO"
        ).forEachIndexed { i, row ->
            val y = 165f+i*43f
            txt(canvas, "▣  ${row.first}", 1128f, y, 15f, Color.WHITE)
            txt(canvas, row.second, 1320f, y, 12f, green)
            rule(canvas, 1120f, y+14f, 1495f, y+14f)
        }
        panel(canvas, 1080f, 355f, 1515f, 580f, "3D HOLOGRAM • VISUALIZATION")
        drawHologram(canvas)

        panel(canvas, 1100f, 598f, 1515f, 770f, "LOG SYSTEM")
        listOf("Radio monitor initialized", "Wi-Fi RSSI / band readout", "Cellular type / signal readout", "Sensing requires supported hardware").forEachIndexed { i, v ->
            txt(canvas, "[RADIO]  $v", 1120f, 650f+i*28f, 13f, Color.WHITE)
        }

        panel(canvas, 478f, 625f, 650f, 770f, "DISTANCE")
        txt(canvas, "--.- m", 500f, 690f, 26f, cyan); txt(canvas, "NO RANGE SENSOR", 500f, 742f, 13f, cyan)
        panel(canvas, 895f, 625f, 1070f, 770f, "DIRECTION")
        txt(canvas, "--°", 920f, 690f, 25f, cyan); txt(canvas, "NO TARGET BEARING", 920f, 742f, 12f, cyan)
        p.style=Paint.Style.STROKE; p.strokeWidth=7f; p.color=Color.BLUE
        canvas.drawCircle(770f,700f,78f,p); p.strokeWidth=2f; p.color=cyan; canvas.drawCircle(770f,700f,94f,p)
        txt(canvas, "AI", 746f,713f,38f,cyan)

        panel(canvas,18f,790f,1518f,850f,"")
        listOf("MENU","SCAN","RADAR","ANALYZE","AI DETECT  v1.1","3D MODE","SETTINGS","EXIT").forEachIndexed { i,v ->
            val x=listOf(45f,205f,365f,525f,685f,960f,1130f,1350f)[i]
            txt(canvas,v,x,829f,if(i==4)22f else 16f,cyan)
        }
        canvas.restore()
        postInvalidateDelayed(250)
    }

    /**
     * Lightweight animated 3D wireframe preview. It visualizes the selected camera
     * label; it is not a photogrammetry reconstruction or a measured 3D scan.
     */
    private fun drawHologram(c: Canvas) {
        val cx = 1297f
        val cy = 455f
        val item = detectedObjects.firstOrNull()
        val label = item?.label?.lowercase().orEmpty()
        val title = item?.label?.uppercase() ?: "WAITING FOR OBJECT"
        // Label-guided proxy proportions: visual aid only, not a reconstructed 3D scan.
        val (halfW, halfH, halfD) = when {
            "person" in label -> Triple(0.48, 1.0, 0.30)
            "bottle" in label || "cup" in label -> Triple(0.34, 0.92, 0.34)
            "phone" in label || "remote" in label -> Triple(0.42, 0.82, 0.13)
            "book" in label || "laptop" in label -> Triple(0.78, 0.58, 0.20)
            else -> Triple(0.68, 0.72, 0.58)
        }
        val angle = Math.toRadians(hologramAngle.toDouble())
        fun project(x: Double, y: Double, z: Double): Pair<Float, Float> {
            val xr = x * cos(angle) - z * sin(angle)
            val zr = x * sin(angle) + z * cos(angle)
            val perspective = 1.0 / (1.0 + zr * 0.20)
            return Pair(cx + (xr * 94.0 * perspective).toFloat(),
                cy + (y * 112.0 * perspective).toFloat())
        }
        val corners = listOf(
            project(-halfW,-halfH,-halfD), project(halfW,-halfH,-halfD),
            project(halfW,halfH,-halfD), project(-halfW,halfH,-halfD),
            project(-halfW,-halfH,halfD), project(halfW,-halfH,halfD),
            project(halfW,halfH,halfD), project(-halfW,halfH,halfD)
        )
        val edges = listOf(0 to 1,1 to 2,2 to 3,3 to 0,4 to 5,5 to 6,6 to 7,7 to 4,
            0 to 4,1 to 5,2 to 6,3 to 7)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 2.2f
        p.color = cyan
        edges.forEach { (a,b) ->
            c.drawLine(corners[a].first,corners[a].second,corners[b].first,corners[b].second,p)
        }
        for (slice in 1..3) {
            val y = -halfH + (2.0 * halfH * slice / 4.0)
            val ring = listOf(
                project(-halfW,y,-halfD), project(halfW,y,-halfD),
                project(halfW,y,halfD), project(-halfW,y,halfD)
            )
            for (i in ring.indices) {
                val a = ring[i]; val b = ring[(i+1)%ring.size]
                c.drawLine(a.first,a.second,b.first,b.second,p)
            }
        }
        p.color = Color.argb(100,0,230,255)
        p.strokeWidth = 1.5f
        c.drawOval(RectF(cx-105f,cy+83f,cx+105f,cy+115f),p)
        c.drawOval(RectF(cx-75f,cy+90f,cx+75f,cy+108f),p)
        val scanY = cy - 112f + ((hologramAngle % 180f) / 180f) * 224f
        p.color = Color.argb(125,0,255,255)
        p.strokeWidth = 3f
        c.drawLine(cx-100f,scanY,cx+100f,scanY,p)
        p.style = Paint.Style.FILL
        p.color = Color.argb(55,0,220,255)
        c.drawCircle(cx,cy,8f,p)
        txt(c,title.take(25),1160f,565f,15f,Color.WHITE)
        val confidence = item?.confidence?.takeIf { it > 0f }?.let { " • ${(it*100).toInt()}%" } ?: ""
        txt(c,"3D WIRE MODEL$confidence",1160f,550f,10f,cyan)
        hologramAngle = (hologramAngle + 2.2f) % 360f
    }

    private fun grid(c: Canvas) {
        p.style=Paint.Style.STROKE; p.strokeWidth=1f; p.color=Color.argb(35, Color.red(cyan), Color.green(cyan), Color.blue(cyan))
        for(x in 0..1536 step 48) c.drawLine(x.toFloat(),85f,x.toFloat(),780f,p)
        for(y in 85..780 step 48) c.drawLine(0f,y.toFloat(),1536f,y.toFloat(),p)
    }
    private fun header(c: Canvas) {
        panel(c,18f,16f,1518f,86f,"")
        txt(c,"AI DETECT",55f,55f,34f,Color.WHITE)
        txt(c,"UNIVERSAL FUSION RADAR",58f,75f,11f,cyan)
        txt(c,"MULTI-RADIO TELEMETRY HUD",610f,53f,22f,cyan)
        txt(c,"● UI ONLINE",1120f,54f,17f,green); txt(c,"RADIO",1280f,54f,16f,Color.WHITE); txt(c,"LIVE",1400f,54f,18f,green)
    }
    private fun radar(c: Canvas) {
        val cx=770f; val cy=340f
        p.style=Paint.Style.STROKE; p.strokeWidth=2.4f; p.color=cyan
        listOf(42f,84f,126f,168f).forEachIndexed { i, radius -> p.alpha=if(i==3)230 else 145; c.drawCircle(cx,cy,radius,p) }
        p.alpha=255
        c.drawLine(cx-184f,cy,cx+184f,cy,p); c.drawLine(cx,cy-184f,cx,cy+184f,p)
        for(a in 0..345 step 15) {
            val r=Math.toRadians(a.toDouble()); val inner=if(a%45==0)168f else 176f
            c.drawLine(cx+cos(r).toFloat()*inner,cy+sin(r).toFloat()*inner,cx+cos(r).toFloat()*184f,cy+sin(r).toFloat()*184f,p)
        }
        p.strokeWidth=9f; p.color=Color.argb(75,Color.red(cyan),Color.green(cyan),Color.blue(cyan))
        val a=Math.toRadians(sweep.toDouble())
        c.drawLine(cx,cy,cx+cos(a).toFloat()*164f,cy+sin(a).toFloat()*164f,p)
        p.strokeWidth=2.5f; p.color=cyan
        c.drawLine(cx,cy,cx+cos(a).toFloat()*164f,cy+sin(a).toFloat()*164f,p)
        sweep=(sweep+2f)%360f
        p.style=Paint.Style.FILL; p.color=Color.argb(210,0,160,255); c.drawCircle(cx,cy,15f,p)
        p.style=Paint.Style.STROKE; p.strokeWidth=1.5f; p.color=Color.WHITE; c.drawCircle(cx,cy,21f,p)
        txt(c,"N",cx-7f,cy-198f,17f,cyan); txt(c,"E",cx+196f,cy+6f,17f,cyan)
        txt(c,"W",cx-211f,cy+6f,17f,cyan); txt(c,"S",cx-6f,cy+218f,17f,cyan)
        // Map camera-frame object centers to relative radar positions. This is not measured range.
        detectedObjects.take(12).forEachIndexed { index, item ->
            val dx = (item.left + item.right) / 2f - 0.5f
            val dy = (item.top + item.bottom) / 2f - 0.5f
            val mx = cx + dx * 260f
            val my = cy + dy * 260f
            p.style = Paint.Style.FILL
            p.color = Color.rgb(255, 190, 35)
            c.drawCircle(mx, my, 7f, p)
            p.style = Paint.Style.STROKE
            p.strokeWidth = 2f
            c.drawCircle(mx, my, 12f, p)
            p.style = Paint.Style.FILL
            txt(c, "${index + 1}", mx + 10f, my - 8f, 12f, Color.WHITE)
        }
        txt(c,if(scanning) "SCAN ACTIVE" else "CAMERA RADAR",cx-75f,cy+34f,12f,Color.WHITE)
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
        p.style=Paint.Style.STROKE; p.strokeWidth=1f; p.color=Color.argb(85,Color.red(cyan),Color.green(cyan),Color.blue(cyan)); c.drawLine(l,t,r,b,p)
    }
    override fun onTouchEvent(event:MotionEvent):Boolean {
        if(event.action==MotionEvent.ACTION_UP) {
            val x=event.x*1536f/width; val y=event.y*864f/height
            if(y in 790f..860f && x in 190f..350f) { scanning=!scanning; invalidate() }
        }
        return true
    }
}
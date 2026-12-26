package com.arise.chessarrows

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.hypot

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var boardLayer: DrawLayer
    private lateinit var boardParams: WindowManager.LayoutParams
    private lateinit var toolbar: LinearLayout
    private lateinit var toolbarParams: WindowManager.LayoutParams
    private var color = Color.rgb(34, 197, 94)
    private var shape = DrawLayer.Shape.ARROW

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!::wm.isInitialized) {
            val channelId = "arise_chess_arrows"
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                val channel = android.app.NotificationChannel(channelId, "Chess arrow overlay", android.app.NotificationManager.IMPORTANCE_LOW)
                (getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager).createNotificationChannel(channel)
            }
            val notification = if (android.os.Build.VERSION.SDK_INT >= 26)
                android.app.Notification.Builder(this, channelId)
            else android.app.Notification.Builder(this)
            notification.setContentTitle("ARISE Chess Arrows").setContentText("Floating chess drawing toolbar is active").setSmallIcon(android.R.drawable.ic_menu_edit)
            startForeground(41, notification.build())
            createOverlay()
        }
        return START_STICKY
    }

    private fun overlayType() = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    private fun createOverlay() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        boardLayer = DrawLayer(this)
        boardParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            overlayType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(boardLayer, boardParams)

        toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(8, 8, 8, 8)
            setBackgroundColor(0xEE17212B.toInt())
        }
        val header = TextView(this).apply { text = "ARISE  ♟"; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(6, 5, 6, 8) }
        toolbar.addView(header)
        val row1 = LinearLayout(this)
        addButton(row1, "DRAW") { setDrawing(true) }
        addButton(row1, "PASS") { setDrawing(false) }
        addButton(row1, "UNDO") { boardLayer.undo() }
        toolbar.addView(row1)
        val row2 = LinearLayout(this)
        addButton(row2, "ARROW") { shape = DrawLayer.Shape.ARROW; boardLayer.shape = shape }
        addButton(row2, "CIRCLE") { shape = DrawLayer.Shape.CIRCLE; boardLayer.shape = shape }
        addButton(row2, "CLEAR") { boardLayer.clear() }
        toolbar.addView(row2)
        val row3 = LinearLayout(this)
        addButton(row3, "GREEN") { setColor(Color.rgb(34,197,94)) }
        addButton(row3, "RED") { setColor(Color.rgb(239,68,68)) }
        addButton(row3, "BLUE") { setColor(Color.rgb(59,130,246)) }
        addButton(row3, "YELLOW") { setColor(Color.rgb(250,204,21)) }
        toolbar.addView(row3)
        val row4 = LinearLayout(this)
        addButton(row4, "CLOSE") { stopSelf() }
        toolbar.addView(row4)
        toolbarParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.END; x = 12; y = 120 }
        wm.addView(toolbar, toolbarParams)
        header.setOnTouchListener(object : View.OnTouchListener {
            var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                if (e.action == MotionEvent.ACTION_DOWN) { sx=e.rawX; sy=e.rawY; ox=toolbarParams.x; oy=toolbarParams.y; return true }
                if (e.action == MotionEvent.ACTION_MOVE) { toolbarParams.x=(ox + sx-e.rawX).toInt(); toolbarParams.y=(oy + e.rawY-sy).toInt(); wm.updateViewLayout(toolbar,toolbarParams); return true }
                return e.action == MotionEvent.ACTION_UP
            }
        })
    }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val b = Button(this).apply { text = label; textSize = 9f; isAllCaps = false; setPadding(5, 2, 5, 2); setOnClickListener { action() } }
        parent.addView(b, LinearLayout.LayoutParams(0, 42, 1f))
    }
    private fun setColor(c: Int) { color=c; boardLayer.strokeColor=c }
    private fun setDrawing(enabled: Boolean) {
        boardParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or (if (enabled) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        wm.updateViewLayout(boardLayer, boardParams)
    }
    override fun onDestroy() {
        if (::wm.isInitialized) {
            try { wm.removeView(boardLayer); wm.removeView(toolbar) } catch (_: Exception) {}
        }
        super.onDestroy()
    }
}

private class DrawLayer(context: android.content.Context) : View(context) {
    enum class Shape { ARROW, CIRCLE }
    data class Mark(val x1:Float,val y1:Float,val x2:Float,val y2:Float,val color:Int,val shape:Shape)
    private val marks = mutableListOf<Mark>()
    private var active: Mark? = null
    var strokeColor: Int = Color.rgb(34,197,94)
    var shape: Shape = Shape.ARROW
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style=Paint.Style.STROKE; strokeWidth=12f; strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        marks.forEach { drawMark(canvas,it) }
        active?.let { drawMark(canvas,it) }
    }
    private fun drawMark(c: Canvas, m: Mark) {
        paint.color=m.color; paint.strokeWidth=12f
        if (m.shape==Shape.CIRCLE) {
            val r=hypot(m.x2-m.x1,m.y2-m.y1)
            c.drawCircle(m.x1,m.y1,r,paint)
        } else {
            c.drawLine(m.x1,m.y1,m.x2,m.y2,paint)
            val angle=atan2(m.y2-m.y1,m.x2-m.x1); val len=34f; val spread=0.55
            val p=Path().apply {
                moveTo(m.x2,m.y2)
                lineTo(m.x2-len*cos(angle-spread).toFloat(),m.y2-len*sin(angle-spread).toFloat())
                moveTo(m.x2,m.y2)
                lineTo(m.x2-len*cos(angle+spread).toFloat(),m.y2-len*sin(angle+spread).toFloat())
            }
            c.drawPath(p,paint)
        }
    }
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when(event.action) {
            MotionEvent.ACTION_DOWN -> { active=Mark(event.x,event.y,event.x,event.y,strokeColor,shape); invalidate(); return true }
            MotionEvent.ACTION_MOVE -> { active=active?.copy(x2=event.x,y2=event.y); invalidate(); return true }
            MotionEvent.ACTION_UP -> { active?.let { marks.add(it.copy(x2=event.x,y2=event.y)) }; active=null; invalidate(); return true }
            MotionEvent.ACTION_CANCEL -> { active=null; invalidate(); return true }
        }
        return true
    }
    fun undo() { if(marks.isNotEmpty()) marks.removeAt(marks.lastIndex); invalidate() }
    fun clear() { marks.clear(); active=null; invalidate() }
}

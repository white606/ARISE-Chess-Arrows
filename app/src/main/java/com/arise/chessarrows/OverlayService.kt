package com.arise.chessarrows

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.view.animation.OvershootInterpolator
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.hypot

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var drawing: DrawLayer
    private lateinit var drawingParams: WindowManager.LayoutParams
    private lateinit var panel: LinearLayout
    private lateinit var bubble: TextView
    private lateinit var root: FrameLayout
    private lateinit var rootParams: WindowManager.LayoutParams
    private var expanded = false
    private var drawingMode = false
    private val prefs by lazy { getSharedPreferences("arise_settings", Context.MODE_PRIVATE) }
    private val accent = Color.rgb(62, 220, 153)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!::wm.isInitialized) {
            val channel = "arise_v2_overlay"
            if (Build.VERSION.SDK_INT >= 26) {
                (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(
                    NotificationChannel(channel, "ARISE floating tools", NotificationManager.IMPORTANCE_LOW)
                )
            }
            val notification = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(this, channel)
                else android.app.Notification.Builder(this)
            notification.setContentTitle("ARISE Chess Arrows V2")
                .setContentText("Floating drawing bubble is active")
                .setSmallIcon(android.R.drawable.ic_menu_edit)
            startForeground(42, notification.build())
            createOverlay()
        }
        return START_STICKY
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun overlayType() = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE

    private fun createOverlay() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        drawing = DrawLayer(this)
        drawingParams = WindowManager.LayoutParams(
            -1, -1, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(drawing, drawingParams)

        root = FrameLayout(this)
        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
            background = rounded(Color.argb(238, 20, 29, 43), 20)
            elevation = dp(12).toFloat()
            visibility = View.GONE
        }
        val title = TextView(this).apply {
            text = "ARISE  ·  DRAW TOOLS"
            textSize = 10f
            letterSpacing = .12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(accent)
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(7))
        }
        panel.addView(title)
        addToolRow("STRAIGHT", "ELBOW", "CURVE") { choice ->
            drawing.shape = when(choice) {
                "ELBOW" -> DrawLayer.Shape.ELBOW
                "CURVE" -> DrawLayer.Shape.CURVE
                else -> DrawLayer.Shape.STRAIGHT
            }
            setDrawing(true)
        }
        addToolRow("CIRCLE", "UNDO", "CLEAR") { choice ->
            when(choice) {
                "CIRCLE" -> {
                    drawing.shape = DrawLayer.Shape.CIRCLE
                    setDrawing(true)
                }
                "UNDO" -> {
                    drawing.undo()
                    collapse()
                }
                "CLEAR" -> {
                    drawing.clear()
                    collapse()
                }
            }
        }
        addToolRow("GREEN", "RED", "BLUE", "YELLOW") { choice ->
            drawing.strokeColor = when(choice) {
                "RED" -> Color.rgb(255, 91, 105)
                "BLUE" -> Color.rgb(75, 155, 255)
                "YELLOW" -> Color.rgb(255, 207, 74)
                else -> accent
            }
            setDrawing(true)
        }
        addToolRow("DRAW", "PASS", "HIDE") { choice ->
            when(choice) {
                "DRAW" -> setDrawing(true)
                "PASS" -> setDrawing(false)
                else -> collapse()
            }
        }

        bubble = TextView(this).apply {
            text = "♞"
            gravity = Gravity.CENTER
            textSize = 27f
            typeface = Typeface.create("serif", Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(20, 34, 48))
                setStroke(dp(2), accent)
            }
            elevation = dp(14).toFloat()
            alpha = (prefs.getInt("bubble_opacity", 92) / 100f).coerceIn(.35f, 1f)
            contentDescription = "Open ARISE drawing tools"
            setOnClickListener { toggleMenu() }
        }
        val bubbleSize = dp(prefs.getInt("bubble_size", 56))
        val bubbleParams = FrameLayout.LayoutParams(bubbleSize, bubbleSize, Gravity.BOTTOM or Gravity.END)
        root.addView(panel, FrameLayout.LayoutParams(dp(224), -2, Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = dp(2)
            bottomMargin = bubbleSize + dp(14)
        })
        root.addView(bubble, bubbleParams)
        rootParams = WindowManager.LayoutParams(
            -2, -2, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.BOTTOM or Gravity.END; x = dp(14); y = dp(150) }
        wm.addView(root, rootParams)

        bubble.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when(e.action) {
                    MotionEvent.ACTION_DOWN -> {
                        downX=e.rawX; downY=e.rawY; startX=rootParams.x; startY=rootParams.y; moved=false
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx=e.rawX-downX; val dy=e.rawY-downY
                        if (hypot(dx,dy)>dp(7)) moved=true
                        if (moved) {
                            rootParams.x=(startX-dx).toInt().coerceAtLeast(0)
                            rootParams.y=(startY-dy).toInt().coerceAtLeast(0)
                            wm.updateViewLayout(root,rootParams)
                        }
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!moved) v.performClick()
                        return true
                    }
                }
                return true
            }
        })
    }

    private fun addToolRow(vararg names: String, action: (String) -> Unit) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        names.forEach { name ->
            val item = TextView(this).apply {
                text = name
                textSize = 9f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = rounded(Color.rgb(43, 57, 73), 12)
                setPadding(dp(5), dp(11), dp(5), dp(11))
                setOnClickListener { action(name) }
            }
            row.addView(item, LinearLayout.LayoutParams(0, dp(38), 1f).apply {
                marginStart = dp(3); marginEnd = dp(3); bottomMargin = dp(5)
            })
        }
        panel.addView(row)
    }

    private fun toggleMenu() {
        expanded = !expanded
        if (expanded) {
            panel.visibility = View.VISIBLE
            if (prefs.getBoolean("animations", true)) {
                panel.alpha = 0f
                panel.scaleX = .82f
                panel.scaleY = .82f
                AnimatorSet().apply {
                    playTogether(ObjectAnimator.ofFloat(panel, View.ALPHA, 1f), ObjectAnimator.ofFloat(panel, View.SCALE_X, 1f), ObjectAnimator.ofFloat(panel, View.SCALE_Y, 1f))
                    duration = 190
                    interpolator = OvershootInterpolator(0.8f)
                    start()
                }
            } else { panel.alpha=1f; panel.scaleX=1f; panel.scaleY=1f }
        } else collapse()
    }

    private fun collapse() {
        expanded = false
        panel.visibility = View.GONE
    }

    private fun setDrawing(enabled: Boolean) {
        drawingMode = enabled
        drawingParams.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            (if (enabled) 0 else WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)
        wm.updateViewLayout(drawing, drawingParams)
        bubble.text = if (enabled) "✎" else "♞"
        collapse()
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    override fun onDestroy() {
        if (::wm.isInitialized) {
            try { wm.removeView(drawing); wm.removeView(root) } catch (_: Exception) {}
        }
        super.onDestroy()
    }
}

private class DrawLayer(context: Context) : View(context) {
    enum class Shape { STRAIGHT, ELBOW, CURVE, CIRCLE }
    data class Mark(val x1:Float,val y1:Float,val x2:Float,val y2:Float,val color:Int,val shape:Shape)
    private val marks = mutableListOf<Mark>()
    private var active: Mark? = null
    var strokeColor = Color.rgb(62,220,153)
    var shape = Shape.STRAIGHT
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style=Paint.Style.STROKE
        strokeWidth=dp(5).toFloat()
        strokeCap=Paint.Cap.ROUND
        strokeJoin=Paint.Join.ROUND
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        marks.forEach { drawMark(canvas,it) }
        active?.let { drawMark(canvas,it) }
    }

    private fun drawMark(c: Canvas, m: Mark) {
        paint.color=m.color
        paint.strokeWidth=dp(5).toFloat()
        if (m.shape == Shape.CIRCLE) {
            c.drawCircle(m.x1,m.y1,hypot(m.x2-m.x1,m.y2-m.y1),paint)
            return
        }
        val path = Path().apply {
            moveTo(m.x1,m.y1)
            when(m.shape) {
                Shape.ELBOW -> { lineTo(m.x2,m.y1); lineTo(m.x2,m.y2) }
                Shape.CURVE -> quadTo((m.x1+m.x2)/2f, minOf(m.y1,m.y2)-dp(70), m.x2,m.y2)
                else -> lineTo(m.x2,m.y2)
            }
        }
        c.drawPath(path,paint)
        val angle = when(m.shape) {
            Shape.ELBOW -> atan2(m.y2-m.y1, 0f)
            Shape.CURVE -> atan2(m.y2-(minOf(m.y1,m.y2)-dp(70)), (m.x2-m.x1)/2f)
            else -> atan2(m.y2-m.y1,m.x2-m.x1)
        }
        val length=dp(17).toFloat()
        val head=Path().apply {
            moveTo(m.x2,m.y2)
            lineTo(m.x2-length*cos(angle-.55).toFloat(),m.y2-length*sin(angle-.55).toFloat())
            moveTo(m.x2,m.y2)
            lineTo(m.x2-length*cos(angle+.55).toFloat(),m.y2-length*sin(angle+.55).toFloat())
        }
        c.drawPath(head,paint)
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

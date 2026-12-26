package com.arise.chessarrows

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("arise_settings", Context.MODE_PRIVATE) }
    private val bg = Color.rgb(12, 18, 28)
    private val card = Color.rgb(25, 34, 48)
    private val green = Color.rgb(58, 210, 142)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    private fun render() {
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(26), dp(22), dp(28))
        }
        scroll.addView(root)
        root.addView(TextView(this).apply {
            text = "♞  ARISE"
            textSize = 30f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }, match())
        root.addView(TextView(this).apply {
            text = "CHESS ARROWS  ·  VERSION 3"
            textSize = 12f
            letterSpacing = .18f
            setTextColor(green)
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(24))
        }, match())

        section(root, "OVERLAY")
        actionButton(root, "START FLOATING BUBBLE", green) {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(Intent(this, OverlayService::class.java)) else startService(Intent(this, OverlayService::class.java))
                finish()
            }
        }
        actionButton(root, "STOP FLOATING BUBBLE", Color.rgb(240, 110, 110)) {
            stopService(Intent(this, OverlayService::class.java))
        }

        section(root, "FLOATING BUBBLE")
        val sizeLabel = label("Bubble size: ${prefs.getInt("bubble_size", 56)} dp")
        root.addView(sizeLabel)
        seek(root, 44, 76, prefs.getInt("bubble_size", 56)) {
            prefs.edit().putInt("bubble_size", it).apply()
            sizeLabel.text = "Bubble size: $it dp"
        }
        val opacityLabel = label("Bubble opacity: ${prefs.getInt("bubble_opacity", 92)}%")
        root.addView(opacityLabel)
        seek(root, 35, 100, prefs.getInt("bubble_opacity", 92)) {
            prefs.edit().putInt("bubble_opacity", it).apply()
            opacityLabel.text = "Bubble opacity: $it%"
        }

        section(root, "LOOK & FEEL")
        actionButton(root, "USE SMOOTH MENU ANIMATIONS  ·  ${if (prefs.getBoolean("animations", true)) "ON" else "OFF"}", card) {
            val enabled = !prefs.getBoolean("animations", true)
            prefs.edit().putBoolean("animations", enabled).apply()
            render()
        }
        actionButton(root, "BATTERY OPTIMIZATION SETTINGS", card) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val pm = getSystemService(POWER_SERVICE) as PowerManager
                if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                    try {
                        startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
                    } catch (_: Exception) {
                        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                } else startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
        root.addView(TextView(this).apply {
            text = "Battery setting is optional. It may help the floating bubble stay active, but Android and Vivo battery controls can still stop background apps."
            textSize = 12f
            setTextColor(Color.rgb(160, 174, 192))
            setPadding(dp(4), dp(4), dp(4), dp(8))
        })
        section(root, "HOW TO USE")
        root.addView(TextView(this).apply {
            text = "1. Allow display over other apps.\n2. Start the floating bubble.\n3. Tap the ♞ bubble to open tools.\n4. Choose a drawing style, then touch and drag on the screen.\n5. Switch to PASS to use Chess.com normally.\n\nTip: Keep the bubble near an edge so it doesn't cover the board."
            textSize = 14f
            setTextColor(Color.WHITE)
            setLineSpacing(dp(5).toFloat(), 1f)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = rounded(card, 18)
        }, match())
        setContentView(scroll)
    }

    private fun section(root: LinearLayout, title: String) {
        root.addView(TextView(this).apply {
            text = title
            textSize = 12f
            letterSpacing = .12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(green)
            setPadding(dp(3), dp(20), 0, dp(9))
        })
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 14f
        setTextColor(Color.WHITE)
        setPadding(dp(3), dp(7), 0, 0)
    }

    private fun seek(root: LinearLayout, min: Int, max: Int, value: Int, changed: (Int) -> Unit) {
        root.addView(SeekBar(this).apply {
            this.max = max - min
            progress = (value - min).coerceIn(0, max - min)
            progressTintList = android.content.res.ColorStateList.valueOf(green)
            thumbTintList = android.content.res.ColorStateList.valueOf(green)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) { if (user) changed(p + min) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        })
    }

    private fun actionButton(root: LinearLayout, text: String, color: Int, action: () -> Unit) {
        root.addView(Button(this).apply {
            this.text = text
            textSize = 12f
            isAllCaps = false
            setTextColor(if (color == green) Color.rgb(8, 25, 22) else Color.WHITE)
            background = rounded(color, 16)
            setOnClickListener { action() }
        }, LinearLayout.LayoutParams(-1, dp(50)).apply { bottomMargin = dp(9) })
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun match() = LinearLayout.LayoutParams(-1, -2)
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}

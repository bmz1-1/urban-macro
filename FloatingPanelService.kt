package com.example.beeswarmaimacro

import android.app.Service
import android.content.Intent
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

class FloatingPanelService : Service() {
    private lateinit var windowManager: WindowManager
    private var panel: LinearLayout? = null
    private var running = false
    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var params: WindowManager.LayoutParams

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (panel == null) showPanel()
        return START_NOT_STICKY
    }

    private fun showPanel() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(24, 37, 56))
        }
        val header = TextView(this).apply {
            text = "🐝 Bee Swarm  •  drag here"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(4, 4, 4, 12)
        }
        header.setOnTouchListener(DragTouchListener())

        startButton = Button(this).apply {
            text = "▶ Start"
            isAllCaps = false
            setOnClickListener {
                // UI state only. No game input automation is connected in this starter build.
                running = !running
                text = if (running) "Ⅱ Pause" else "▶ Start"
                status.text = if (running) "Demo state: ON — automation engine not connected" else "Paused"
            }
        }
        val stop = Button(this).apply {
            text = "■ EMERGENCY STOP"
            isAllCaps = false
            setTextColor(Color.rgb(150, 20, 20))
            setOnClickListener {
                running = false
                startButton.text = "▶ Start"
                status.text = "Stopped safely"
            }
        }
        val settings = Button(this).apply {
            text = "⚙ Settings"
            isAllCaps = false
            setOnClickListener {
                val i = Intent(this@FloatingPanelService, MainActivity::class.java)
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                i.putExtra("show_settings", true)
                startActivity(i)
            }
        }
        val join = Button(this).apply {
            text = "🎮 Join Bee Swarm"
            isAllCaps = false
            setOnClickListener {
                val i = Intent(Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://www.roblox.com/games/1537690962/"))
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
            }
        }
        status = TextView(this).apply {
            text = "Ready"
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(4, 8, 4, 8)
        }
        val close = Button(this).apply {
            text = "✕ Close floating tab"
            isAllCaps = false
            setOnClickListener { stopSelf() }
        }
        root.addView(header)
        root.addView(join)
        root.addView(startButton)
        root.addView(stop)
        root.addView(settings)
        root.addView(status)
        root.addView(close)

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 180
        }
        windowManager.addView(root, params)
        panel = root
    }

    private inner class DragTouchListener : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f
        override fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX - (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    panel?.let { windowManager.updateViewLayout(it, params) }
                    return true
                }
            }
            return false
        }
    }

    override fun onDestroy() {
        running = false
        panel?.let { windowManager.removeView(it) }
        panel = null
        super.onDestroy()
    }
}

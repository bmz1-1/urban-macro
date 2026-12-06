package com.example.beeswarmaimacro

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.os.Looper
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
    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var params: WindowManager.LayoutParams
    private val uiHandler = Handler(Looper.getMainLooper())
    private val refreshStatus = object : Runnable {
        override fun run() {
            updateScanControls()
            if (panel != null) uiHandler.postDelayed(this, STATUS_REFRESH_MS)
        }
    }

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
            text = "▶ Start Screen Scan"
            isAllCaps = false
            setOnClickListener { toggleScreenScan() }
        }
        val postConversionCheck = Button(this).apply {
            text = "🔎 After Convert: Check Tasks"
            isAllCaps = false
            setOnClickListener { requestPostConversionReview() }
        }
        val stop = Button(this).apply {
            text = "■ EMERGENCY STOP"
            isAllCaps = false
            setTextColor(Color.rgb(150, 20, 20))
            setOnClickListener {
                stopScreenScan()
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
        root.addView(postConversionCheck)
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
        uiHandler.post(refreshStatus)
    }

    private fun toggleScreenScan() {
        val prefs = getSharedPreferences(ScreenReaderService.PREFERENCES_NAME, MODE_PRIVATE)
        val active = prefs.getBoolean(ScreenReaderService.PREF_ACTIVE, false)
        if (!active) {
            openMainActivity(requestCapture = true)
            return
        }

        val action = if (prefs.getBoolean(ScreenReaderService.PREF_PAUSED, false)) {
            ScreenReaderService.ACTION_RESUME
        } else {
            ScreenReaderService.ACTION_PAUSE
        }
        startService(Intent(this, ScreenReaderService::class.java).setAction(action))
    }

    private fun requestPostConversionReview() {
        val prefs = getSharedPreferences(ScreenReaderService.PREFERENCES_NAME, MODE_PRIVATE)
        if (prefs.getBoolean(ScreenReaderService.PREF_ACTIVE, false)) {
            startService(
                Intent(this, ScreenReaderService::class.java)
                    .setAction(ScreenReaderService.ACTION_REVIEW_AFTER_CONVERT)
            )
        } else {
            openMainActivity(requestCapture = true, reviewAfterStart = true)
        }
    }

    private fun openMainActivity(requestCapture: Boolean, reviewAfterStart: Boolean = false) {
        val activityIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(MainActivity.EXTRA_REQUEST_SCREEN_CAPTURE, requestCapture)
            putExtra(ScreenReaderService.EXTRA_REVIEW_AFTER_START, reviewAfterStart)
        }
        startActivity(activityIntent)
    }

    private fun stopScreenScan() {
        stopService(Intent(this, ScreenReaderService::class.java))
        getSharedPreferences(ScreenReaderService.PREFERENCES_NAME, MODE_PRIVATE).edit()
            .putBoolean(ScreenReaderService.PREF_ACTIVE, false)
            .putBoolean(ScreenReaderService.PREF_PAUSED, false)
            .putString(ScreenReaderService.PREF_STATUS, "Emergency stop: screen scan stopped.")
            .apply()
        updateScanControls()
    }

    private fun updateScanControls() {
        if (!::status.isInitialized || !::startButton.isInitialized) return
        val prefs = getSharedPreferences(ScreenReaderService.PREFERENCES_NAME, MODE_PRIVATE)
        val active = prefs.getBoolean(ScreenReaderService.PREF_ACTIVE, false)
        val paused = prefs.getBoolean(ScreenReaderService.PREF_PAUSED, false)
        startButton.text = when {
            active && paused -> "▶ Resume Screen Scan"
            active -> "Ⅱ Pause Screen Scan"
            else -> "▶ Start Screen Scan"
        }
        status.text = prefs.getString(
            ScreenReaderService.PREF_STATUS,
            "Ready — game actions remain manual."
        )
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
        uiHandler.removeCallbacks(refreshStatus)
        panel?.let { windowManager.removeView(it) }
        panel = null
        super.onDestroy()
    }

    companion object {
        private const val STATUS_REFRESH_MS = 1_000L
    }
}

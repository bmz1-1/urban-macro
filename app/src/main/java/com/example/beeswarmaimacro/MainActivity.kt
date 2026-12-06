package com.example.beeswarmaimacro

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {
    private val beeSwarmPlaceId = "1537690962"
    private val prefs by lazy {
        getSharedPreferences(ScreenReaderService.PREFERENCES_NAME, MODE_PRIVATE)
    }
    private val scanUiHandler = Handler(Looper.getMainLooper())
    private var scanInfoView: TextView? = null
    private var reviewAfterStart = false
    private val refreshScanInfoRunnable = object : Runnable {
        override fun run() {
            refreshScanInfo()
            if (scanInfoView != null) scanUiHandler.postDelayed(this, SCAN_UI_REFRESH_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        reviewAfterStart = intent.getBooleanExtra(
            ScreenReaderService.EXTRA_REVIEW_AFTER_START,
            false
        )
        if (intent.getBooleanExtra("show_settings", false)) showSettings() else showHome()
        if (intent.getBooleanExtra(EXTRA_REQUEST_SCREEN_CAPTURE, false)) {
            requestScreenCapture(reviewAfterStart)
        }
    }

    override fun onResume() {
        super.onResume()
        if (scanInfoView != null) {
            scanUiHandler.removeCallbacks(refreshScanInfoRunnable)
            scanUiHandler.post(refreshScanInfoRunnable)
        }
    }

    override fun onPause() {
        scanUiHandler.removeCallbacks(refreshScanInfoRunnable)
        super.onPause()
    }

    @Deprecated("Deprecated in Android; retained for compatibility with the current Activity base class.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_SCREEN_CAPTURE) return

        if (resultCode != RESULT_OK || data == null) {
            prefs.edit()
                .putBoolean(ScreenReaderService.PREF_ACTIVE, false)
                .putBoolean(ScreenReaderService.PREF_PAUSED, false)
                .putString(ScreenReaderService.PREF_STATUS, "Screen-capture permission was denied.")
                .apply()
            reviewAfterStart = false
            refreshScanInfo()
            return
        }

        val serviceIntent = Intent(this, ScreenReaderService::class.java)
            .putExtra(ScreenReaderService.EXTRA_RESULT_CODE, resultCode)
            .putExtra(ScreenReaderService.EXTRA_PROJECTION_DATA, data)
            .putExtra(ScreenReaderService.EXTRA_REVIEW_AFTER_START, reviewAfterStart)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        reviewAfterStart = false
    }

    private fun baseLayout(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        setPadding(24, 28, 24, 28)
        setBackgroundColor(Color.rgb(18, 27, 42))
    }

    private fun label(value: String, size: Float, color: Int = Color.WHITE) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            setPadding(8, 10, 8, 10)
        }

    private fun actionButton(parent: LinearLayout, title: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = title
            isAllCaps = false
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
    }

    private fun showHome() {
        val layout = baseLayout()
        layout.addView(label("🐝 Bee Swarm AI Macro", 25f))
        layout.addView(label("Samsung Galaxy A14 • Android", 14f, Color.LTGRAY))
        layout.addView(label(
            "Screen text is scanned on-device and saved locally. Game actions and purchases remain manual.",
            14f, Color.LTGRAY
        ))
        actionButton(layout, "🎮 JOIN BEE SWARM") { joinBeeSwarm() }
        actionButton(layout, "Enable floating tab permission") { enableFloatingTab() }
        actionButton(layout, "Open floating tab") { startFloatingPanel() }
        actionButton(layout, "⚙ Macro settings") { showSettings() }
        addScreenReaderControls(layout)
        layout.addView(label(
            "Tip: allow Display over other apps so the control tab can appear above Roblox.",
            12f, Color.LTGRAY
        ))
        setScrollableContent(layout)
    }

    private fun showSettings() {
        val layout = baseLayout()
        layout.addView(label("⚙ Macro Settings", 24f))
        layout.addView(label(
            "Screen text scanning is available. Movement, quest completion, and game purchases are not automated.",
            13f, Color.LTGRAY
        ))
        addPreference(layout, "Allow on-device screen reading", "screen_reading", true)
        addPreference(layout, "Anti-drift correction (planned)", "anti_drift", true)
        addPreference(layout, "Quest tracking (planned)", "quest_tracking", true)
        addPreference(layout, "Backpack monitoring (planned)", "backpack_monitor", true)
        addPreference(layout, "Upgrade recommendations (planned)", "upgrade_advice", true)
        addPreference(layout, "Battery-friendly mode", "battery_mode", true)
        actionButton(layout, "Save settings") { showHome() }
        actionButton(layout, "Back") { showHome() }
        setScrollableContent(layout)
    }

    private fun addScreenReaderControls(layout: LinearLayout) {
        actionButton(layout, "Start on-device screen scan") {
            requestScreenCapture()
        }
        actionButton(layout, "Stop screen scan") {
            stopScreenCapture()
        }
        actionButton(layout, "After conversion: check quests / upgrades") {
            if (prefs.getBoolean(ScreenReaderService.PREF_ACTIVE, false)) {
                sendScreenReaderCommand(ScreenReaderService.ACTION_REVIEW_AFTER_CONVERT)
            } else {
                requestScreenCapture(reviewAfterCaptureStarts = true)
            }
        }
        actionButton(layout, "Clear saved screen text") {
            prefs.edit()
                .remove(ScreenReaderService.PREF_LAST_SCAN_TEXT)
                .remove(ScreenReaderService.PREF_LAST_SCAN_REVIEW)
                .remove(ScreenReaderService.PREF_LAST_SCAN_TIME)
                .remove(ScreenReaderService.PREF_QUEST_CANDIDATES)
                .remove(ScreenReaderService.PREF_UPGRADE_CANDIDATES)
                .apply()
            refreshScanInfo()
        }

        scanInfoView = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.START
            setPadding(12, 12, 12, 12)
        }
        layout.addView(
            scanInfoView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        refreshScanInfo()
    }

    private fun requestScreenCapture(reviewAfterCaptureStarts: Boolean = false) {
        if (!prefs.getBoolean("screen_reading", true)) {
            Toast.makeText(this, "Enable screen reading in Macro Settings first.", Toast.LENGTH_SHORT)
                .show()
            return
        }
        if (prefs.getBoolean(ScreenReaderService.PREF_ACTIVE, false)) {
            if (reviewAfterCaptureStarts) {
                sendScreenReaderCommand(ScreenReaderService.ACTION_REVIEW_AFTER_CONVERT)
            } else {
                Toast.makeText(this, "Screen scan is already active.", Toast.LENGTH_SHORT).show()
            }
            return
        }

        reviewAfterStart = reviewAfterCaptureStarts
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_SCREEN_CAPTURE)
    }

    private fun sendScreenReaderCommand(action: String) {
        startService(Intent(this, ScreenReaderService::class.java).setAction(action))
    }

    private fun stopScreenCapture() {
        stopService(Intent(this, ScreenReaderService::class.java))
        prefs.edit()
            .putBoolean(ScreenReaderService.PREF_ACTIVE, false)
            .putBoolean(ScreenReaderService.PREF_PAUSED, false)
            .putString(ScreenReaderService.PREF_STATUS, "Screen scan stopped.")
            .apply()
        refreshScanInfo()
    }

    private fun refreshScanInfo() {
        val active = prefs.getBoolean(ScreenReaderService.PREF_ACTIVE, false)
        val paused = prefs.getBoolean(ScreenReaderService.PREF_PAUSED, false)
        val status = prefs.getString(
            ScreenReaderService.PREF_STATUS,
            "Screen scan has not been started."
        )
        val timestamp = prefs.getLong(ScreenReaderService.PREF_LAST_SCAN_TIME, 0L)
        val review = prefs.getString(ScreenReaderService.PREF_LAST_SCAN_REVIEW, null)
        val recognizedText = prefs.getString(ScreenReaderService.PREF_LAST_SCAN_TEXT, null)
        scanInfoView?.text = buildString {
            append("Scanner: ")
            append(if (active && paused) "paused" else if (active) "active" else "stopped")
            append("\n")
            append(status)
            if (timestamp > 0L) {
                append("\nLast scan: ")
                append(DateFormat.getDateTimeInstance().format(Date(timestamp)))
            }
            if (!review.isNullOrBlank()) {
                append("\n\n")
                append(review)
            }
            if (!recognizedText.isNullOrBlank()) {
                append("\n\nRecognized screen text:\n")
                append(recognizedText.take(MAX_DISPLAYED_TEXT_LENGTH))
            }
        }
    }

    private fun setScrollableContent(content: LinearLayout) {
        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }
        setContentView(scrollView)
    }

    private fun addPreference(parent: LinearLayout, title: String, key: String, default: Boolean) {
        val toggle = Switch(this).apply {
            text = title
            textSize = 15f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean(key, default)
            setPadding(8, 8, 8, 8)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, checked).apply()
                if (key == "screen_reading" && !checked) stopScreenCapture()
            }
        }
        parent.addView(toggle, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
    }

    private fun joinBeeSwarm() {
        val deepLink = Uri.parse("https://www.roblox.com/games/$beeSwarmPlaceId/")
        val intent = Intent(Intent.ACTION_VIEW, deepLink).setPackage("com.roblox.client")
        try { startActivity(intent) }
        catch (_: Exception) { startActivity(Intent(Intent.ACTION_VIEW, deepLink)) }
    }

    private fun enableFloatingTab() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        } else startFloatingPanel()
    }

    private fun startFloatingPanel() {
        if (!Settings.canDrawOverlays(this)) {
            enableFloatingTab()
            return
        }
        startService(Intent(this, FloatingPanelService::class.java))
    }

    companion object {
        const val EXTRA_REQUEST_SCREEN_CAPTURE = "request_screen_capture"
        private const val REQUEST_SCREEN_CAPTURE = 4102
        private const val SCAN_UI_REFRESH_MS = 1_500L
        private const val MAX_DISPLAYED_TEXT_LENGTH = 2_500
    }
}

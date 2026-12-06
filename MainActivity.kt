package com.example.beeswarmaimacro

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {
    private val beeSwarmPlaceId = "1537690962"
    private val prefs by lazy { getSharedPreferences("macro_preferences", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra("show_settings", false)) showSettings() else showHome()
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
            "V2 starter: game launch, movable floating controls, emergency stop and saved preferences. Gameplay automation is not connected yet.",
            14f, Color.LTGRAY
        ))
        actionButton(layout, "🎮 JOIN BEE SWARM") { joinBeeSwarm() }
        actionButton(layout, "Enable floating tab permission") { enableFloatingTab() }
        actionButton(layout, "Open floating tab") { startFloatingPanel() }
        actionButton(layout, "⚙ Macro settings") { showSettings() }
        layout.addView(label(
            "Tip: allow Display over other apps so the control tab can appear above Roblox.",
            12f, Color.LTGRAY
        ))
        setContentView(layout)
    }

    private fun showSettings() {
        val layout = baseLayout()
        layout.addView(label("⚙ Macro Settings", 24f))
        layout.addView(label(
            "These are saved preferences for planned modules. Switching them on does not activate game automation in this starter build.",
            13f, Color.LTGRAY
        ))
        addPreference(layout, "Screen reading (planned)", "screen_reading", true)
        addPreference(layout, "Anti-drift correction (planned)", "anti_drift", true)
        addPreference(layout, "Quest tracking (planned)", "quest_tracking", true)
        addPreference(layout, "Backpack monitoring (planned)", "backpack_monitor", true)
        addPreference(layout, "Upgrade recommendations", "upgrade_advice", true)
        addPreference(layout, "Battery-friendly mode", "battery_mode", true)
        actionButton(layout, "Save settings") {
            label("Settings are saved automatically.", 13f, Color.GREEN)
            showHome()
        }
        actionButton(layout, "Back") { showHome() }
        setContentView(layout)
    }

    private fun addPreference(parent: LinearLayout, title: String, key: String, default: Boolean) {
        val toggle = Switch(this).apply {
            text = title
            textSize = 15f
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean(key, default)
            setPadding(8, 8, 8, 8)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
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
}

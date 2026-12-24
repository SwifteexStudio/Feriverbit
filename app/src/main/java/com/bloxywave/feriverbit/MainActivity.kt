package com.bloxywave.feriverbit

import android.app.Activity
import android.content.Intent
import android.content.ComponentName
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var overlayStatus: TextView
    private lateinit var mediaStatus: TextView
    private lateinit var launchButton: Button
    private val prefs by lazy { getSharedPreferences("feriverbit_settings", MODE_PRIVATE) }
    private val ink = 0xFFF4F6FB.toInt()
    private val muted = 0xFF9AA3B5.toInt()
    private val accent = 0xFFB8C5FF.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        if (::overlayStatus.isInitialized) refreshStatus()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF08090D.toInt())
        }
        val scroll = ScrollView(this).apply { clipToPadding = false }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(30), dp(22), dp(34))
        }

        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val mark = TextView(this).apply {
            text = "◉"
            textSize = 26f
            setTextColor(accent)
            gravity = Gravity.CENTER
            background = rounded(0xFF191D2A.toInt(), dp(16))
        }
        top.addView(mark, LinearLayout.LayoutParams(dp(52), dp(52)))
        val heading = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(13), 0, 0, 0) }
        heading.addView(label("FERIVERBIT", 21, true, ink))
        heading.addView(label("A quieter, smarter top bar", 12, false, muted))
        top.addView(heading)
        content.addView(top, params(22))

        val hero = card(0xFF171B28.toInt(), 24)
        hero.addView(label("Your phone, at a glance.", 23, true, ink), params(8))
        hero.addView(body("A clean camera island with live media controls, useful details and fluid interactions."))
        val preview = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(Color.BLACK, dp(28), 0xFF303646.toInt())
            setPadding(dp(18), dp(11), dp(18), dp(11))
        }
        preview.addView(label("●", 11, true, 0xFF1ED760.toInt()))
        preview.addView(label("     9:41       ", 13, true, ink))
        preview.addView(label("◖  ◗", 14, true, muted))
        hero.addView(preview, LinearLayout.LayoutParams(-1, dp(54)).apply { topMargin = dp(18) })
        content.addView(hero, params(18))

        val media = card()
        media.addView(sectionTitle("MEDIA EXPERIENCE"), params(10))
        media.addView(label("Universal playback", 17, true, ink), params(5))
        media.addView(body("Show the artwork, track details and playback controls from Spotify and other apps that publish Android media sessions."), params(13))
        mediaStatus = label("", 12, false, muted)
        media.addView(mediaStatus, params(10))
        val access = button("Enable media access")
        access.setOnClickListener { openMediaSettings() }
        media.addView(access, buttonParams(10))
        content.addView(media, params(16))

        val island = card()
        island.addView(sectionTitle("ISLAND CONTENT"), params(8))
        island.addView(label("What appears when expanded", 17, true, ink), params(4))
        island.addView(body("Keep only the information you actually use."), params(9))
        option(island, "Clock", "show_clock", true)
        option(island, "Weather", "show_weather", false)
        val city = EditText(this).apply {
            setSingleLine(true); textSize = 14f; setTextColor(ink); setHintTextColor(muted)
            hint = "Weather city"; setPadding(dp(13), dp(8), dp(13), dp(8))
            background = rounded(0xFF0B0D13.toInt(), dp(12), 0xFF303646.toInt())
            setText(prefs.getString("weather_city", "Dhaka"))
        }
        island.addView(city, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(5) })
        val save = button("Save location")
        save.setOnClickListener {
            val value = city.text.toString().trim()
            if (value.isNotEmpty()) prefs.edit().putString("weather_city", value).apply()
            Toast.makeText(this, "Weather location saved", Toast.LENGTH_SHORT).show()
        }
        island.addView(save, buttonParams(9))
        content.addView(island, params(16))

        val permissions = card()
        permissions.addView(sectionTitle("REQUIRED ACCESS"), params(10))
        permissions.addView(label("Display over other apps", 16, true, ink), params(4))
        permissions.addView(body("Allows the island to float above your current app."), params(9))
        overlayStatus = label("", 12, false, muted)
        permissions.addView(overlayStatus, params(10))
        val overlay = button("Display permission")
        overlay.setOnClickListener { openOverlaySettings() }
        permissions.addView(overlay, buttonParams(15))
        permissions.addView(label("Notification access", 16, true, ink), params(7))
        permissions.addView(body("Reads active media-session information and artwork. Playback controls are sent to the app currently playing."), params(9))
        val mediaSettings = button("Notification access settings")
        mediaSettings.setOnClickListener { openMediaSettings() }
        permissions.addView(mediaSettings, buttonParams(0))
        content.addView(permissions, params(18))

        launchButton = button("Start FERIVERBIT")
        launchButton.textSize = 16f
        launchButton.background = rounded(accent, dp(17))
        launchButton.setOnClickListener {
            if (Settings.canDrawOverlays(this)) {
                val intent = Intent(this, FloatingService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
                Toast.makeText(this, "Island started", Toast.LENGTH_SHORT).show()
            } else openOverlaySettings()
        }
        content.addView(launchButton, LinearLayout.LayoutParams(-1, dp(56)).apply { topMargin = dp(4) })
        content.addView(label("FERIVERBIT", 10, true, 0xFF596174.toInt()).apply { gravity = Gravity.CENTER }, params(20))

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        refreshStatus()
    }

    private fun refreshStatus() {
        val overlay = Settings.canDrawOverlays(this)
        val media = isMediaAccessEnabled()
        overlayStatus.text = if (overlay) "Granted · island can appear over apps" else "Not enabled"
        mediaStatus.text = if (media) "Media access enabled" else "Media access needed for playback controls"
        launchButton.isEnabled = overlay
        launchButton.alpha = if (overlay) 1f else .55f
    }

    private fun isMediaAccessEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return enabled.contains(ComponentName(this, MediaAccessService::class.java).flattenToString())
    }

    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= 23) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun openMediaSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun option(parent: LinearLayout, title: String, key: String, default: Boolean) {
        val toggle = Switch(this).apply {
            text = title; textSize = 14f; setTextColor(ink)
            thumbTintList = android.content.res.ColorStateList.valueOf(accent)
            isChecked = prefs.getBoolean(key, default)
            setPadding(0, dp(3), 0, dp(3))
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
        }
        parent.addView(toggle, LinearLayout.LayoutParams(-1, dp(48)))
    }

    private fun card(color: Int = 0xFF11141C.toInt(), radius: Int = 20) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(16), dp(17), dp(16))
        background = rounded(color, dp(radius), 0xFF252B38.toInt())
    }

    private fun sectionTitle(value: String) = label(value, 10, true, accent).apply { letterSpacing = .12f }
    private fun label(value: String, size: Int, bold: Boolean, color: Int) = TextView(this).apply {
        text = value; textSize = size.toFloat(); setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }
    private fun body(value: String) = TextView(this).apply {
        text = value; textSize = 13f; setTextColor(muted); setLineSpacing(dp(3).toFloat(), 1f)
    }
    private fun button(value: String) = Button(this).apply {
        text = value; isAllCaps = false; textSize = 14f; setTextColor(Color.BLACK)
        background = rounded(0xFFE8ECF7.toInt(), dp(13)); minHeight = dp(46); stateListAnimator = null
    }
    private fun buttonParams(top: Int) = LinearLayout.LayoutParams(-1, dp(48)).apply { if (top > 0) topMargin = dp(top) }
    private fun rounded(color: Int, radius: Int, stroke: Int = Color.TRANSPARENT) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius.toFloat()
        if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
    }
    private fun params(bottom: Int) = LinearLayout.LayoutParams(-1, -2).apply { if (bottom > 0) bottomMargin = dp(bottom) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

package com.bloxywave.feriverbit

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var statusText: TextView
    private lateinit var startButton: Button
    private val prefs by lazy { getSharedPreferences("feriverbit_settings", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        if (Build.VERSION.SDK_INT >= 29) {
            window.decorView.systemUiVisibility = 0
        }
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        if (::statusText.isInitialized) refreshPermissionState()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(34), dp(22), dp(24))
            setBackgroundColor(Color.BLACK)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        content.addView(text("ANDROID CONTROL SURFACE", 11, Color.WHITE, true), params(16))
        content.addView(text("FERIVERBIT", 34, Color.WHITE, true), params(7))
        content.addView(text("A little island. A lot of possibility.", 16, 0xFFCCCCCC.toInt(), false), params(25))

        val intro = card()
        intro.addView(text("Your camera island", 19, Color.WHITE, true), params(9))
        intro.addView(text("The collapsed island stays clean and text-free. Tap it or drag down to expand. Swipe up anywhere on the island to hide it completely. Launch it again here whenever you want.", 14, 0xFFCCCCCC.toInt(), false))
        content.addView(intro, params(16))

        val gestures = card()
        gestures.addView(text("GESTURES", 11, Color.WHITE, true), params(12))
        gestures.addView(text("↓  Swipe down  •  Expand the island", 14, Color.WHITE, true), params(8))
        gestures.addView(text("↑  Swipe up  •  Hide the island", 14, Color.WHITE, true), params(0))
        content.addView(gestures, params(16))

        val customization = card()
        customization.addView(text("CUSTOMIZE YOUR ISLAND", 11, Color.WHITE, true), params(7))
        customization.addView(text("Choose what appears when the island is expanded.", 13, 0xFFCCCCCC.toInt(), false), params(8))
        addOption(customization, "Brand title", "show_brand", true)
        addOption(customization, "Live indicator", "show_live", true)
        addOption(customization, "Animated visual", "show_visual", true)
        addOption(customization, "Status message", "show_status", true)
        addOption(customization, "Open app shortcut", "show_open_app", true)
        content.addView(customization, params(16))

        val permission = card()
        permission.addView(text("DISPLAY PERMISSION", 11, Color.WHITE, true), params(8))
        permission.addView(text("Android requires display-over-other-apps permission for an island that stays visible above other apps. FERIVERBIT does not need camera access.", 13, 0xFFCCCCCC.toInt(), false), params(14))
        val grant = button("Grant overlay permission")
        grant.setOnClickListener { openOverlaySettings() }
        permission.addView(grant, LinearLayout.LayoutParams(-1, dp(50)))
        content.addView(permission, params(16))

        statusText = text("Checking permission…", 13, 0xFFCCCCCC.toInt(), false)
        content.addView(statusText, params(12))
        startButton = button("Launch camera island")
        startButton.setOnClickListener {
            if (Settings.canDrawOverlays(this)) {
                val intent = Intent(this, FloatingService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(intent) else startService(intent)
                statusText.text = "Island launched. Swipe up on it to hide."
            } else openOverlaySettings()
        }
        content.addView(startButton, params(18))
        content.addView(text("FERIVERBIT  •  CAMERA ISLAND", 10, 0xFF999999.toInt(), true).apply {
            gravity = Gravity.CENTER
        }, params(12))

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun addOption(parent: LinearLayout, label: String, key: String, defaultValue: Boolean) {
        val check = CheckBox(this).apply {
            text = label
            textSize = 14f
            setTextColor(Color.WHITE)
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            isChecked = prefs.getBoolean(key, defaultValue)
            setPadding(0, dp(3), 0, dp(3))
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, checked).apply()
            }
        }
        parent.addView(check, LinearLayout.LayoutParams(-1, dp(42)))
    }

    private fun refreshPermissionState() {
        if (!::statusText.isInitialized) return
        val allowed = Settings.canDrawOverlays(this)
        statusText.text = if (allowed) "Overlay permission ready. Your island can launch." else "Overlay permission is not enabled yet."
        startButton.isEnabled = allowed
        startButton.alpha = if (allowed) 1f else .55f
    }

    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= 23) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = rounded(Color.BLACK, dp(16), 0xFF777777.toInt())
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        setLineSpacing(dp(3).toFloat(), 1f)
    }

    private fun button(value: String) = Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 14f
        setTextColor(Color.BLACK)
        background = rounded(Color.WHITE, dp(13))
        minHeight = dp(50)
        stateListAnimator = null
    }

    private fun rounded(color: Int, radius: Int, stroke: Int = Color.TRANSPARENT) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun params(bottom: Int) = LinearLayout.LayoutParams(-1, -2).apply {
        if (bottom > 0) bottomMargin = dp(bottom)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

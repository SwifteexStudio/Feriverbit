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
import android.view.View
import android.view.Window
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var startButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 11, 20)
        window.navigationBarColor = Color.rgb(9, 11, 20)
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionState()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(34), dp(24), dp(24))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(9, 11, 20), Color.rgb(20, 19, 42), Color.rgb(12, 17, 31))
            )
        }

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val eyebrow = text("FLOATING SYSTEM COMPANION", 11, Color.rgb(166, 151, 255), true)
        eyebrow.letterSpacing = 0.12f
        content.addView(eyebrow, params(bottom = 18))

        val title = text("FERIVERBIT", 34, Color.WHITE, true)
        title.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        content.addView(title, params(bottom = 8))

        content.addView(
            text("Your phone. A new control surface.", 17, Color.rgb(207, 209, 226), false),
            params(bottom = 26)
        )

        val orbCard = card()
        val orbTitle = text("Meet your floating orb", 19, Color.WHITE, true)
        orbCard.addView(orbTitle, params(bottom = 10))
        orbCard.addView(
            text(
                "Drag the orb anywhere on your screen. Tap it to open the quick panel. It stays above other apps until you hide it.",
                14,
                Color.rgb(190, 194, 215),
                false
            )
        )
        content.addView(orbCard, params(bottom = 18))

        val permissionCard = card()
        permissionCard.addView(text("1  •  Display over other apps", 16, Color.WHITE, true), params(bottom = 8))
        permissionCard.addView(
            text(
                "Android requires this permission so FERIVERBIT can draw its orb over other apps. You can revoke it at any time in system settings.",
                13,
                Color.rgb(190, 194, 215),
                false
            ),
            params(bottom = 14)
        )

        val permissionButton = button("Grant overlay permission")
        permissionButton.setOnClickListener { openOverlaySettings() }
        permissionCard.addView(permissionButton, matchParams())
        content.addView(permissionCard, params(bottom = 18))

        statusText = text("Checking permission…", 13, Color.rgb(190, 194, 215), false)
        content.addView(statusText, params(bottom = 12))

        startButton = button("Launch floating orb")
        startButton.setOnClickListener {
            if (Settings.canDrawOverlays(this)) {
                val serviceIntent = Intent(this, FloatingService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(serviceIntent)
                } else {
                    startService(serviceIntent)
                }
                statusText.text = "Orb launched. You can return to your apps."
            } else {
                openOverlaySettings()
            }
        }
        content.addView(startButton, params(bottom = 18))

        val note = text(
            "V1.0 includes the floating orb and quick panel. Notification intelligence, AI, live activities and custom system actions are future modules, not active features yet.",
            12,
            Color.rgb(139, 145, 171),
            false
        )
        content.addView(note, params(bottom = 24))

        val footer = text("BUILT FOR ANDROID  •  VERSION 1.0", 10, Color.rgb(117, 123, 151), true)
        footer.gravity = Gravity.CENTER
        content.addView(footer)

        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun refreshPermissionState() {
        if (!::statusText.isInitialized) return
        val granted = Settings.canDrawOverlays(this)
        statusText.text = if (granted) {
            "Permission ready. FERIVERBIT can display its orb."
        } else {
            "Overlay permission is not enabled yet."
        }
        startButton.isEnabled = granted
        startButton.alpha = if (granted) 1f else 0.55f
    }

    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = rounded(Color.argb(210, 31, 34, 58), dp(18))
        }
    }

    private fun text(value: String, size: Int, color: Int, bold: Boolean): TextView {
        return TextView(this).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setLineSpacing(dp(3).toFloat(), 1f)
        }
    }

    private fun button(label: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = rounded(Color.rgb(104, 79, 230), dp(14))
            minHeight = dp(52)
            stateListAnimator = null
        }
    }

    private fun rounded(color: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
        }
    }

    private fun params(bottom: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, -2).apply {
            if (bottom > 0) bottomMargin = dp(bottom)
        }

    private fun matchParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, dp(52))

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

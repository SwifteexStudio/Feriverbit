package com.bloxywave.feriverbit

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max

class FloatingService : Service() {

    private lateinit var windowManager: WindowManager
    private var orbView: OrbView? = null
    private var panelView: View? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var panelParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        showOrb()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (orbView == null) showOrb()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showOrb() {
        if (!android.provider.Settings.canDrawOverlays(this) || orbView != null) return

        val size = dp(66)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(220)
        }

        val view = OrbView()
        view.setOnTouchListener(OrbTouchListener())
        try {
            windowManager.addView(view, params)
            orbView = view
            orbParams = params
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private inner class OrbTouchListener : View.OnTouchListener {
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var moved = false

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            val params = orbParams ?: return false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) + abs(dy) > dp(5)) moved = true
                    params.x = startX + dx
                    params.y = startY + dy
                    try {
                        windowManager.updateViewLayout(view, params)
                    } catch (_: Exception) {
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) togglePanel()
                    return true
                }
            }
            return false
        }
    }

    private fun togglePanel() {
        if (panelView == null) showPanel() else hidePanel()
    }

    private fun showPanel() {
        if (panelView != null) return

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.rgb(24, 26, 45))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.rgb(91, 83, 153))
            }
        }

        val heading = TextView(this).apply {
            text = "FERIVERBIT"
            textSize = 17f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        panel.addView(heading)

        val subtitle = TextView(this).apply {
            text = "QUICK PANEL  •  V1.0"
            textSize = 10f
            setTextColor(Color.rgb(166, 151, 255))
            setPadding(0, dp(4), 0, dp(12))
        }
        panel.addView(subtitle)

        val description = TextView(this).apply {
            text = "Your floating control surface is active. More engines will arrive in future versions."
            textSize = 13f
            setTextColor(Color.rgb(194, 198, 218))
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, 0, 0, dp(14))
        }
        panel.addView(description)

        val openButton = panelButton("Open FERIVERBIT")
        openButton.setOnClickListener {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launch != null) startActivity(launch)
        }
        panel.addView(openButton)

        val hideButton = panelButton("Hide floating orb")
        hideButton.setOnClickListener { stopSelf() }
        val hideParams = LinearLayout.LayoutParams(-1, dp(44)).apply {
            topMargin = dp(8)
        }
        panel.addView(hideButton, hideParams)

        val closeButton = panelButton("Close panel")
        closeButton.setOnClickListener { hidePanel() }
        val closeParams = LinearLayout.LayoutParams(-1, dp(44)).apply {
            topMargin = dp(8)
        }
        panel.addView(closeButton, closeParams)

        val params = WindowManager.LayoutParams(
            dp(270),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            val orb = orbParams
            x = max(dp(8), (orb?.x ?: dp(18)) - dp(100))
            y = max(dp(60), (orb?.y ?: dp(220)) - dp(270))
        }

        try {
            windowManager.addView(panel, params)
            panelView = panel
            panelParams = params
        } catch (_: Exception) {
            panelView = null
            panelParams = null
        }
    }

    private fun hidePanel() {
        val panel = panelView ?: return
        try {
            windowManager.removeView(panel)
        } catch (_: Exception) {
        }
        panelView = null
        panelParams = null
    }

    private fun panelButton(label: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(83, 67, 177))
                cornerRadius = dp(12).toFloat()
            }
            minHeight = dp(44)
            stateListAnimator = null
        }
    }

    private fun buildNotification(): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = launchIntent?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            PendingIntent.getActivity(
                this,
                0,
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
            )
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        builder.setContentTitle("FERIVERBIT is active")
            .setContentText("Your floating orb is ready.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
        if (pendingIntent != null) builder.setContentIntent(pendingIntent)
        return builder.build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "FERIVERBIT floating service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        hidePanel()
        orbView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        orbView = null
        orbParams = null
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private inner class OrbView : View(this@FloatingService) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = width * 0.34f

            paint.shader = RadialGradient(
                cx, cy, width * 0.49f,
                intArrayOf(
                    Color.argb(90, 142, 119, 255),
                    Color.argb(28, 92, 75, 220),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.45f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, width * 0.49f, paint)

            paint.shader = null
            paint.color = Color.rgb(118, 91, 255)
            paint.setShadowLayer(dp(9).toFloat(), 0f, 0f, Color.argb(150, 105, 79, 255))
            canvas.drawCircle(cx, cy, radius, paint)
            paint.clearShadowLayer()

            paint.color = Color.rgb(205, 195, 255)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2).toFloat()
            canvas.drawCircle(cx, cy, radius - dp(1), paint)
            paint.style = Paint.Style.FILL

            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
            paint.textSize = dp(17).toFloat()
            canvas.drawText("F", cx, cy + dp(6).toFloat(), paint)
        }
    }

    companion object {
        private const val CHANNEL_ID = "feriverbit_floating"
        private const val NOTIFICATION_ID = 4101
    }
}

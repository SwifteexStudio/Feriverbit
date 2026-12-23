package com.bloxywave.feriverbit

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.max

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private var island: FrameLayout? = null
    private var lp: WindowManager.LayoutParams? = null
    private var expanded = false
    private var animating = false
    private var downX = 0f
    private var downY = 0f
    private var slop = 8
    private var collapsedWidth = 0
    private var collapsedHeight = 0
    private var collapsedX = 0
    private var collapsedY = 0

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        slop = ViewConfiguration.get(this).scaledTouchSlop
        createChannel()
        startForeground(4101, notification())
        showIsland()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (island == null) showIsland()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showIsland() {
        if (!Settings.canDrawOverlays(this) || island != null) return
        val root = FrameLayout(this).apply {
            background = pill()
            elevation = dp(12).toFloat()
        }
        // Keep the collapsed camera island completely black and text-free.
        root.addView(View(this), FrameLayout.LayoutParams(-1, -1))
        val panel = expandedPanel().apply {
            alpha = 0f
            visibility = View.GONE
        }
        root.addView(panel, FrameLayout.LayoutParams(-1, -1))

        val geometry = cameraGeometry()
        collapsedWidth = geometry[0]
        collapsedHeight = geometry[1]
        collapsedX = geometry[2]
        collapsedY = geometry[3]
        val params = WindowManager.LayoutParams(
            collapsedWidth,
            collapsedHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = collapsedX
            y = collapsedY
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        root.setOnTouchListener { _, event -> handleGesture(event) }
        panel.setOnTouchListener { _, event -> handleGesture(event) }

        try {
            wm.addView(root, params)
            island = root
            lp = params
        } catch (_: Exception) {
            stopSelf()
        }
    }

    private fun handleGesture(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                if (dy < -dp(28) && abs(dy) > abs(dx)) {
                    // A single upward swipe hides the overlay completely.
                    stopSelf()
                } else if (dy > dp(28) && abs(dy) > abs(dx)) {
                    if (!expanded) expand()
                } else if (abs(dx) < slop && abs(dy) < slop) {
                    if (expanded) collapse() else expand()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> return true
        }
        return true
    }

    // Returns width, height, x and y for an island fitted around the actual display cutout.
    private fun cameraGeometry(): IntArray {
        val screenWidth = resources.displayMetrics.widthPixels
        if (Build.VERSION.SDK_INT >= 30) try {
            val cutout = wm.currentWindowMetrics.windowInsets.displayCutout
            val rect = cutout?.boundingRects?.maxByOrNull { it.width() * it.height() }
            if (rect != null && rect.width() > 0 && rect.height() > 0) {
                val width = max(dp(72), rect.width() + dp(28))
                val height = max(dp(34), rect.height() + dp(12))
                val x = max(0, rect.centerX() - width / 2)
                val y = max(0, rect.top - dp(6))
                return intArrayOf(width, height, x, y)
            }
        } catch (_: Exception) { }
        val width = dp(154)
        val height = dp(44)
        return intArrayOf(width, height, max(0, (screenWidth - width) / 2), dp(8))
    }

    private fun expandedPanel(): View {
        val prefs = getSharedPreferences("feriverbit_settings", MODE_PRIVATE)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(17), dp(20), dp(16))
            background = pill()
        }
        val showBrand = prefs.getBoolean("show_brand", true)
        val showLive = prefs.getBoolean("show_live", true)
        val showVisual = prefs.getBoolean("show_visual", true)
        val showStatus = prefs.getBoolean("show_status", true)
        val showOpenApp = prefs.getBoolean("show_open_app", true)

        if (showBrand || showLive) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            if (showBrand) {
                val heading = TextView(this).apply {
                    text = "FERIVERBIT"
                    textSize = 16f
                    letterSpacing = .08f
                    setTextColor(Color.WHITE)
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                }
                row.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
            } else {
                row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            }
            if (showLive) {
                row.addView(TextView(this).apply {
                    text = "● LIVE"
                    textSize = 9f
                    letterSpacing = .08f
                    setTextColor(Color.WHITE)
                })
            }
            box.addView(row)
        }

        if (showStatus) {
            box.addView(TextView(this).apply {
                text = "YOUR SPACE, ONE GESTURE AWAY"
                textSize = 9f
                letterSpacing = .12f
                setTextColor(0xFFCCCCCC.toInt())
                setPadding(0, dp(5), 0, dp(13))
            })
        }

        if (showVisual) {
            val visual = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.BLACK)
                    cornerRadius = dp(17).toFloat()
                    setStroke(dp(1), 0xFF777777.toInt())
                }
            }
            val star = TextView(this).apply {
                text = "✦"
                textSize = 34f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
            }
            visual.addView(star, FrameLayout.LayoutParams(-1, dp(76)))
            box.addView(visual, LinearLayout.LayoutParams(-1, dp(76)))
            star.animate().translationY(-dp(5).toFloat()).alpha(.72f).setDuration(1100)
                .withEndAction {
                    star.animate().translationY(0f).alpha(1f).setDuration(1100).start()
                }.start()
        }

        if (showOpenApp) {
            val open = chip("OPEN APP")
            open.setOnClickListener {
                val intent = packageManager.getLaunchIntentForPackage(packageName)
                intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent != null) startActivity(intent)
            }
            val buttonRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            buttonRow.addView(open, LinearLayout.LayoutParams(-1, dp(42)))
            box.addView(buttonRow, LinearLayout.LayoutParams(-1, dp(42)).apply {
                topMargin = dp(12)
            })
        }

        if (!showBrand && !showLive && !showVisual && !showStatus && !showOpenApp) {
            box.addView(TextView(this).apply {
                text = "EMPTY ISLAND"
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
            }, LinearLayout.LayoutParams(-1, dp(40)))
        }
        return box
    }

    private fun chip(value: String) = TextView(this).apply {
        text = value
        gravity = Gravity.CENTER
        textSize = 10f
        letterSpacing = .08f
        typeface = Typeface.create("sans-serif-medium", 0)
        setTextColor(Color.BLACK)
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = dp(12).toFloat()
        }
    }

    private fun pill() = GradientDrawable().apply {
        setColor(Color.BLACK)
        cornerRadius = dp(30).toFloat()
        setStroke(dp(1), 0xFF777777.toInt())
    }

    private fun expand() {
        val view = island ?: return
        val params = lp ?: return
        if (expanded || animating) return
        expanded = true
        animating = true
        // Rebuild the expanded content each time so changes made in the app apply immediately.
        view.removeViewAt(1)
        val content = expandedPanel().apply {
            alpha = 0f
            visibility = View.VISIBLE
            setOnTouchListener { _, event -> handleGesture(event) }
        }
        view.addView(content, FrameLayout.LayoutParams(-1, -1))
        val startWidth = params.width
        val startHeight = params.height
        val startX = params.x
        val startY = params.y
        val endWidth = resources.displayMetrics.widthPixels - dp(28)
        val endHeight = dp(276)
        val endX = max(0, (resources.displayMetrics.widthPixels - endWidth) / 2)
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 360
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                params.width = (startWidth + (endWidth - startWidth) * t).toInt()
                params.height = (startHeight + (endHeight - startHeight) * t).toInt()
                params.x = (startX + (endX - startX) * t).toInt()
                params.y = (startY + (dp(8) - startY) * t).toInt()
                try { wm.updateViewLayout(view, params) } catch (_: Exception) { }
                content.alpha = t
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    animating = false
                    view.getChildAt(0).visibility = View.GONE
                }
            })
            start()
        }
    }

    private fun collapse() {
        val view = island ?: return
        val params = lp ?: return
        if (!expanded || animating) return
        animating = true
        val content = view.getChildAt(1)
        val startWidth = params.width
        val startHeight = params.height
        val startX = params.x
        val startY = params.y
        view.getChildAt(0).visibility = View.VISIBLE
        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 280
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                params.width = (collapsedWidth + (startWidth - collapsedWidth) * t).toInt()
                params.height = (collapsedHeight + (startHeight - collapsedHeight) * t).toInt()
                params.x = (collapsedX + (startX - collapsedX) * t).toInt()
                params.y = (collapsedY + (startY - collapsedY) * t).toInt()
                try { wm.updateViewLayout(view, params) } catch (_: Exception) { }
                content.alpha = t
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    content.visibility = View.GONE
                    expanded = false
                    animating = false
                }
            })
            start()
        }
    }

    private fun notification(): Notification {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = intent?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            PendingIntent.getActivity(
                this, 0, it,
                PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
            )
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, "feriverbit_island")
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        builder.setContentTitle("FERIVERBIT island is active")
            .setContentText("Swipe up on the island to hide it.")
            .setOngoing(true)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
        if (pendingIntent != null) builder.setContentIntent(pendingIntent)
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                "feriverbit_island",
                "FERIVERBIT camera island",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        island?.let { try { wm.removeView(it) } catch (_: Exception) { } }
        island = null
        lp = null
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

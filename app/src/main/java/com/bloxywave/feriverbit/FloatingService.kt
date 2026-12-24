package com.bloxywave.feriverbit

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.Path
import android.graphics.drawable.Drawable
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.TextClock
import android.widget.ScrollView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import kotlin.math.abs
import kotlin.math.max

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private var island: FrameLayout? = null
    private var lp: WindowManager.LayoutParams? = null
    private var expanded = false
    private var animating = false
    private var assistantMode = false
    private var downX = 0f
    private var downY = 0f
    private var longPressTriggered = false
    private val longPressAction = Runnable {
        longPressTriggered = true
        assistantMode = true
        if (expanded) replaceExpandedContent() else expand()
    }
    private var lastTapAt = 0L
    private var lastTapX = 0f
    private var lastTapY = 0f
    private val mainHandler = Handler(Looper.getMainLooper())
    private var weatherGeneration = 0
    private var slop = 8
    private var collapsedWidth = 0
    private var collapsedHeight = 0
    private var collapsedX = 0
    private var collapsedY = 0
    private var mediaSlot: LinearLayout? = null
    private var mediaTitle = "Nothing playing"
    private var mediaArtist = "Start music on any player"
    private var mediaPackage = ""
    private var mediaDuration = 0L
    private var mediaPosition = 0L
    private var mediaPlaying = false
    private var mediaArtwork: android.graphics.Bitmap? = null
    private var mediaAvailable = false
    private var mediaReceiverRegistered = false
    private val mediaReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (intent?.action != MediaAccessService.ACTION_MEDIA_UPDATE) return
            mediaAvailable = intent.getBooleanExtra("available", false)
            if (mediaAvailable) {
                mediaTitle = intent.getStringExtra("title") ?: "Unknown track"
                mediaArtist = intent.getStringExtra("artist") ?: "Unknown artist"
                mediaPackage = intent.getStringExtra("package") ?: ""
                mediaDuration = intent.getLongExtra("duration", 0L)
                mediaPosition = intent.getLongExtra("position", 0L)
                mediaPlaying = intent.getBooleanExtra("playing", false)
                mediaArtwork = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra("artwork", android.graphics.Bitmap::class.java) else intent.getParcelableExtra("artwork")
            } else mediaArtwork = null
            refreshMediaCard()
        }
    }

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        slop = ViewConfiguration.get(this).scaledTouchSlop
        createChannel()
        startForeground(4101, notification())
        showIsland()
        val filter = android.content.IntentFilter(MediaAccessService.ACTION_MEDIA_UPDATE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(mediaReceiver, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(mediaReceiver, filter)
        mediaReceiverRegistered = true
        sendBroadcast(Intent(MediaAccessService.ACTION_REFRESH).setPackage(packageName))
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
        // Position the overlay with absolute screen coordinates. Using CENTER_HORIZONTAL
        // together with cutout-aware window coordinates can introduce OEM-specific drift.
        collapsedX = ((screenWidthPx() - collapsedWidth) / 2).coerceAtLeast(0)
        collapsedY = geometry[3]
        val touchPad = dp(12)
        collapsedWidth += touchPad * 2
        collapsedHeight += touchPad
        root.background = android.graphics.drawable.InsetDrawable(curvedCameraShape(), touchPad, 0, touchPad, touchPad)
        val params = WindowManager.LayoutParams(
            collapsedWidth,
            collapsedHeight,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = collapsedX
            y = collapsedY
            if (Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        root.setOnTouchListener { _, event -> handleGesture(event) }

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
                longPressTriggered = false
                mainHandler.removeCallbacks(longPressAction)
                mainHandler.postDelayed(longPressAction, 2000L)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                // Finger drift on a small edge-to-edge island is common.
                // Use a density-aware touch slop with generous tolerance so tiny
                // movements do not silently cancel the two-second hold.
                val holdSlop = dp(28)
                if (abs(event.rawX - downX) > holdSlop || abs(event.rawY - downY) > holdSlop) {
                    mainHandler.removeCallbacks(longPressAction)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                mainHandler.removeCallbacks(longPressAction)
                if (longPressTriggered) {
                    lastTapAt = 0L
                    return true
                }
                val dx=event.rawX-downX
                val dy=event.rawY-downY
                if (dy < -dp(24) && abs(dy) > abs(dx) * 1.15f) {
                    if (expanded) collapse() else stopSelf()
                    lastTapAt = 0L
                    return true
                }
                val tap = abs(dx) < slop * 2 && abs(dy) < slop * 2
                if (tap) {
                    if (expanded) collapse() else expand()
                }
                lastTapAt = 0L
                return true
            }
            MotionEvent.ACTION_CANCEL -> { mainHandler.removeCallbacks(longPressAction); lastTapAt=0L; return true }
        }
        return true
    }

    private fun curvedCameraShape(): Drawable = object : Drawable() {
        private val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{color=Color.BLACK;style=android.graphics.Paint.Style.FILL}
        override fun draw(canvas:android.graphics.Canvas){
            val w=bounds.width().toFloat();val h=bounds.height().toFloat();val r=h*.48f
            val path=Path().apply{
                moveTo(0f,0f);lineTo(w,0f);lineTo(w,h-r)
                cubicTo(w,h-r*.35f,w-r*.35f,h,w-r,h)
                lineTo(r,h);cubicTo(r*.35f,h,0f,h-r*.35f,0f,h-r);close()
            }
            canvas.drawPath(path,paint)
        }
        override fun setAlpha(alpha:Int){paint.alpha=alpha}
        override fun setColorFilter(filter:android.graphics.ColorFilter?){paint.colorFilter=filter}
        @Deprecated("Deprecated in Android")
        override fun getOpacity():Int=android.graphics.PixelFormat.TRANSLUCENT
    }

    // Returns width, height, x and y. The island itself is centered on the display.
    // DisplayCutout rectangles are the source of truth; screen-centering is only a fallback.
    private fun cameraGeometry(): IntArray {
        val metrics = if (Build.VERSION.SDK_INT >= 30) {
            wm.currentWindowMetrics
        } else null

        val screenWidth = metrics?.bounds?.width()
            ?: resources.displayMetrics.widthPixels
        val screenHeight = metrics?.bounds?.height()
            ?: resources.displayMetrics.heightPixels
        val screenLeft = metrics?.bounds?.left ?: 0
        val screenTop = metrics?.bounds?.top ?: 0

        if (Build.VERSION.SDK_INT >= 28) {
            try {
                val cutout = metrics?.windowInsets?.displayCutout

                // Prefer the top-edge cutout. A camera hole can be narrower than the
                // full notch, so center the island on the cutout's actual bounding box.
                val rect = cutout?.boundingRects
                    ?.filter { !it.isEmpty && it.top <= dp(96) }
                    ?.maxByOrNull { it.width() * it.height() }

                if (rect != null) {
                    val width = max(dp(104), rect.width() + dp(42))
                        .coerceAtMost(screenWidth)
                    val height = max(dp(42), rect.height() + dp(14))
                    val x = (screenLeft + (screenWidth - width) / 2)
                        .coerceAtLeast(0)
                    val y = max(0, screenTop + rect.top - dp(4))
                    return intArrayOf(width, height, x, y)
                }
            } catch (_: Exception) {
                // Some OEMs do not expose a DisplayCutout to overlay windows.
                // Fall through to the centered top-edge placement.
            }
        }

        val width = dp(104).coerceAtMost(screenWidth)
        val height = dp(44)
        val x = screenLeft + (screenWidth - width) / 2
        return intArrayOf(width, height, max(0, x), max(0, screenTop))
    }

    private fun screenWidthPx(): Int = if (Build.VERSION.SDK_INT >= 30) {
        wm.currentWindowMetrics.bounds.width()
    } else {
        resources.displayMetrics.widthPixels
    }

    private fun expandedPanel(): View {
        if (assistantMode) {
            mediaSlot = null
            return KrixAssistantPanel(this) {
                assistantMode = false
                replaceExpandedContent()
            }
        }
        val prefs = getSharedPreferences("feriverbit_settings", MODE_PRIVATE)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            clipChildren = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            background = panelShape()
            clipToOutline = true
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(16))
            background = GradientDrawable().apply { setColor(0xFF090A0D.toInt()); cornerRadius = dp(30).toFloat(); setStroke(dp(1), 0xFF252832.toInt()) }
        }
        // Compact, polished panel header keeps the expanded island visually anchored.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), 0, dp(2), dp(4))
        }
        val statusDot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF8B9CFF.toInt())
            }
        }
        header.addView(statusDot, LinearLayout.LayoutParams(dp(7), dp(7)))
        header.addView(label("FERIVERBIT", 11, true).apply {
            letterSpacing = .12f
            setTextColor(0xFFE7EAF3.toInt())
            setPadding(dp(8), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val liveTag = TextView(this).apply {
            text = "LIVE"
            textSize = 9f
            letterSpacing = .08f
            gravity = Gravity.CENTER
            setTextColor(0xFFB9C3FF.toInt())
            setPadding(dp(9), dp(5), dp(9), dp(5))
            background = GradientDrawable().apply {
                setColor(0xFF20263A.toInt())
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0xFF343D5B.toInt())
            }
        }
        header.addView(liveTag)
        box.addView(header, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })

        val assistantCard = panelCard()
        assistantCard.addView(label("KrixAI assistant", 14, true))
        assistantCard.addView(label("Hold the island or open KrixAI here to chat.", 11, false).apply {
            setTextColor(0xFF9BA3B4.toInt())
            setPadding(0, dp(4), 0, dp(8))
        })
        val openAssistant = TextView(this).apply {
            text = "✦  Ask KrixAI"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(0xFF101522.toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFD4DCFF.toInt(), 0xFF8FA2FF.toInt())).apply {
                cornerRadius = dp(14).toFloat()
            }
            setPadding(dp(12), dp(11), dp(12), dp(11))
            setOnClickListener {
                assistantMode = true
                replaceExpandedContent()
            }
        }
        assistantCard.addView(openAssistant, LinearLayout.LayoutParams(-1, -2))
        box.addView(assistantCard, panelMargin())

        mediaSlot = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        box.addView(mediaSlot, LinearLayout.LayoutParams(-1, -2))
        refreshMediaCard()
        if (prefs.getBoolean("show_clock", true)) {
            val clockCard = panelCard()
            val clock = TextClock(this).apply { format12Hour = "h:mm"; format24Hour = "HH:mm"; textSize = 34f; setTextColor(Color.WHITE); typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
            clockCard.addView(clock)
            clockCard.addView(label(android.text.format.DateFormat.format("EEEE, d MMMM", System.currentTimeMillis()).toString(), 12, false).apply { setTextColor(0xFF9BA3B4.toInt()) })
            box.addView(clockCard, panelMargin())
        }
        if (prefs.getBoolean("show_weather", false)) {
            val weatherCard = panelCard()
            val city = prefs.getString("weather_city", "Dhaka") ?: "Dhaka"
            val weatherLine = label("Loading weather for $city…", 14, true)
            weatherLine.setPadding(0, dp(5), 0, dp(5))
            weatherCard.addView(weatherLine)
            box.addView(weatherCard, panelMargin())
            loadWeather(city, weatherLine)
        }
        // Do not make the content container clickable: it would steal taps from controls.
        scroll.addView(box)
        return scroll
    }

    private fun replaceExpandedContent() {
        val view = island ?: return
        if (!expanded || animating || view.childCount < 2) return
        view.removeViewAt(1)
        val content = expandedPanel().apply {
            alpha = 1f
            visibility = View.VISIBLE
        }
        view.addView(content, FrameLayout.LayoutParams(-1, -1))
        val params = lp ?: return
        params.height = if (assistantMode) {
            minOf(dp(560), (resources.displayMetrics.heightPixels - dp(88)).coerceAtLeast(dp(220)))
        } else dp(300)
        params.flags = if (assistantMode) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        params.y = dp(8)
        try { wm.updateViewLayout(view, params) } catch (_: Exception) { }
    }

    private fun panelCard() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(13), dp(15), dp(13))
        background = GradientDrawable().apply { setColor(0xFF141720.toInt()); cornerRadius = dp(22).toFloat(); setStroke(dp(1), 0xFF252B38.toInt()) }
    }

    private fun panelMargin() = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }

    private fun refreshMediaCard() {
        val slot = mediaSlot ?: return
        slot.removeAllViews()
        if (!mediaAvailable) return
        val spotify = mediaPackage.contains("spotify", ignoreCase = true)
        val accent = if (spotify) 0xFF1ED760.toInt() else 0xFFB8C5FF.toInt()
        // Artwork becomes a softly blurred, dimmed backdrop behind the player controls.
        // Keep the foreground controls crisp and readable over the image.
        val card = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(0xFF141720.toInt())
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), 0xFF343B49.toInt())
            }
            clipToOutline = true
        }
        if (mediaArtwork != null) {
            val backdrop = ImageView(this).apply {
                setImageBitmap(mediaArtwork)
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = 0.58f
                if (Build.VERSION.SDK_INT >= 31) {
                    setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                        dp(22).toFloat(), dp(22).toFloat(), android.graphics.Shader.TileMode.CLAMP
                    ))
                }
            }
            card.addView(backdrop, FrameLayout.LayoutParams(-1, -1))
        }
        val shade = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xB9090D16.toInt(), 0xE6090B12.toInt(), 0xF5090A0D.toInt())
            )
        }
        card.addView(shade, FrameLayout.LayoutParams(-1, -1))
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
        }
        card.addView(content, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val art = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            if (mediaArtwork != null) setImageBitmap(mediaArtwork) else {
                setBackground(GradientDrawable().apply { setColor(if (spotify) 0xFF173B29.toInt() else 0xFF293044.toInt()); cornerRadius = dp(16).toFloat() })
                setImageResource(android.R.drawable.ic_media_play)
                setColorFilter(accent)
            }
        }
        top.addView(art, LinearLayout.LayoutParams(dp(66), dp(66)))
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), 0, 0, 0) }
        info.addView(label(mediaTitle, 15, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        info.addView(label(mediaArtist, 12, false).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; setTextColor(0xFF9BA3B4.toInt()); setPadding(0, dp(4), 0, 0) })
        top.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(top)
        val progress = SeekBar(this).apply {
            max = 1000
            progress = if (mediaDuration > 0) ((mediaPosition.toFloat() / mediaDuration) * 1000).toInt().coerceIn(0, 1000) else 0
            isEnabled = false
            progressTintList = android.content.res.ColorStateList.valueOf(accent)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0xFF414653.toInt())
            thumbTintList = android.content.res.ColorStateList.valueOf(accent)
        }
        content.addView(progress, LinearLayout.LayoutParams(-1, dp(22)).apply { topMargin = dp(8) })
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(3), 0, 0) }
        fun control(glyph: String, size: Float, action: String, primary: Boolean = false) {
            val v = TextView(this).apply {
                text = glyph; textSize = size; gravity = Gravity.CENTER
                setTextColor(if (primary) Color.BLACK else Color.WHITE)
                if (primary) background = GradientDrawable().apply { setColor(accent); cornerRadius = dp(24).toFloat() }
                setOnClickListener { MediaAccessService.control(action) }
            }
            controls.addView(v, LinearLayout.LayoutParams(if (primary) dp(48) else dp(54), dp(48)).apply { if (primary) { leftMargin = dp(8); rightMargin = dp(8) } })
        }
        control("⏮", 21f, "previous")
        control(if (mediaPlaying) "Ⅱ" else "▶", 22f, "play_pause", true)
        control("⏭", 21f, "next")
        content.addView(controls)
        val appName = if (spotify) "Spotify" else mediaPackage.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        content.addView(label(appName, 10, true).apply { setTextColor(accent); gravity = Gravity.END; setPadding(0, dp(3), 0, 0) })
        slot.addView(card, LinearLayout.LayoutParams(-1, -2))
    }

    private fun label(value:String,size:Int,bold:Boolean)=TextView(this).apply{text=value;textSize=size.toFloat();setTextColor(Color.WHITE);if(bold)typeface=Typeface.create("sans-serif-medium",Typeface.BOLD)}

    private fun loadWeather(city:String,target:TextView){
        val generation=++weatherGeneration
        Thread{
            var result="Weather unavailable. Check internet or city name."
            try{
                val encoded=URLEncoder.encode(city,"UTF-8")
                val geo=getJson("https://geocoding-api.open-meteo.com/v1/search?name="+encoded+"&count=1&language=en&format=json")
                val place=geo.optJSONArray("results")?.optJSONObject(0)
                if(place!=null){
                    val lat=place.getDouble("latitude");val lon=place.getDouble("longitude")
                    val weather=getJson("https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon+"&current=temperature_2m,weather_code&timezone=auto")
                    val current=weather.optJSONObject("current")
                    if(current!=null)result=weatherDescription(current.optInt("weather_code",-1))+"  •  "+current.optDouble("temperature_2m").toInt()+"°C  •  "+place.optString("name",city)
                }else result="City not found: "+city
            }catch(_:Exception){}
            mainHandler.post{if(generation==weatherGeneration&&target.isAttachedToWindow)target.text=result}
        }.start()
    }

    private fun getJson(address:String):JSONObject{
        val c=URL(address).openConnection() as HttpURLConnection
        c.connectTimeout=8000;c.readTimeout=8000;c.setRequestProperty("User-Agent","FERIVERBIT-Android")
        return try{JSONObject(c.inputStream.bufferedReader().use{it.readText()})}finally{c.disconnect()}
    }

    private fun weatherDescription(code:Int):String=when(code){
        0->"Clear sky";1,2->"Mostly clear";3->"Cloudy";45,48->"Fog";51,53,55->"Drizzle"
        61,63,65->"Rain";71,73,75->"Snow";80,81,82->"Rain showers";95,96,99->"Thunderstorm"
        else->"Current weather"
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

    private fun panelShape() = GradientDrawable().apply {
        setColor(0xFF090A0D.toInt())
        cornerRadius = dp(30).toFloat()
        setStroke(dp(1), 0xFF252832.toInt())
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
        if (assistantMode) {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        }
        expanded = true
        view.background = panelShape()
        view.clipToOutline = true
        // The expanded ScrollView must receive gestures itself. A parent touch listener
        // here would consume swipes before scrolling and taps before buttons can click.
        // Outside taps are delivered as ACTION_OUTSIDE; normal touches continue to
        // the ScrollView and its buttons without being consumed by this listener.
        view.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                collapse()
                true
            } else false
        }
        animating = true
        // Rebuild the expanded content each time so changes made in the app apply immediately.
        view.removeViewAt(1)
        val content = expandedPanel().apply {
            alpha = 0f
            visibility = View.VISIBLE
        }
        view.addView(content, FrameLayout.LayoutParams(-1, -1))
        val startWidth = params.width
        val startHeight = params.height
        val startX = params.x
        val startY = params.y
        val endWidth = (screenWidthPx() - dp(28)).coerceAtLeast(dp(240))
        val endHeight = if (assistantMode) {
            minOf(dp(560), (resources.displayMetrics.heightPixels - dp(88)).coerceAtLeast(dp(220)))
        } else dp(300)
        val endX = ((screenWidthPx() - endWidth) / 2).coerceAtLeast(0)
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
                    val pad = dp(12)
                    view.background = android.graphics.drawable.InsetDrawable(curvedCameraShape(), pad, 0, pad, pad)
                    view.clipToOutline = false
                    view.setOnTouchListener { _, event -> handleGesture(event) }
                    params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    expanded = false
                    assistantMode = false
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
            Notification.Builder(this, "feriverbit_service")
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        // Android requires a foreground-service notification while this overlay
        // service is running. Keep it silent and minimized instead of removing it.
        builder.setContentTitle("FERIVERBIT")
            .setContentText("Running")
            .setOngoing(true)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .setPriority(Notification.PRIORITY_MIN)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setVisibility(Notification.VISIBILITY_SECRET)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
        if (pendingIntent != null) builder.setContentIntent(pendingIntent)
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                "feriverbit_service",
                "FERIVERBIT background service",
                NotificationManager.IMPORTANCE_MIN
            ).apply { lockscreenVisibility = Notification.VISIBILITY_PUBLIC }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        weatherGeneration++
        if (mediaReceiverRegistered) {
            try { unregisterReceiver(mediaReceiver) } catch (_: Exception) { }
            mediaReceiverRegistered = false
        }
        mediaSlot = null
        island?.let { try { wm.removeView(it) } catch (_: Exception) { } }
        island = null
        lp = null
        super.onDestroy()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

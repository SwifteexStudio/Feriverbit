package com.bloxywave.feriverbit

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class KrixAIActivity : Activity() {
    private lateinit var transcript: LinearLayout
    private lateinit var input: EditText
    private lateinit var send: TextView
    private lateinit var screenButton: TextView
    private val captureRequest = 7102
    private val ink = 0xFFF3F5FA.toInt()
    private val muted = 0xFF9AA3B5.toInt()
    private val accent = 0xFFB8C5FF.toInt()

    private val visionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ScreenCaptureService.ACTION_STATE) updateScreenButton()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF08090D.toInt()
        window.navigationBarColor = 0xFF08090D.toInt()
        buildUi()
        val filter = IntentFilter(ScreenCaptureService.ACTION_STATE)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(visionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(visionReceiver, filter)
        }
        updateScreenButton()
        addMessage("KrixAI", "I'm online. Tell me what you want to do.", false)
    }

    override fun onDestroy() {
        try { unregisterReceiver(visionReceiver) } catch (_: Exception) { }
        super.onDestroy()
    }

    private lateinit var chatScroll: ScrollView

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(14))
            setBackgroundColor(0xFF080A12.toInt())
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val orb = TextView(this).apply {
            text = "✦"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(0xFF101321.toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFD4DCFF.toInt(), 0xFF8498FF.toInt())).apply {
                shape = GradientDrawable.OVAL
            }
        }
        header.addView(orb, LinearLayout.LayoutParams(dp(46), dp(46)))
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        heading.addView(TextView(this).apply {
            text = "KrixAI"
            textSize = 23f
            setTextColor(ink)
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
        })
        heading.addView(TextView(this).apply {
            text = "YOUR FERIVERBIT ASSISTANT"
            textSize = 9f
            letterSpacing = .16f
            setTextColor(muted)
        })
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        val close = TextView(this).apply {
            text = "✕"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(ink)
            background = rounded(0xFF171C2A.toInt(), 0xFF2A3145.toInt(), 18)
            setOnClickListener { finish() }
        }
        header.addView(close, LinearLayout.LayoutParams(dp(42), dp(42)))
        root.addView(header)

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF1B2440.toInt(), 0xFF111827.toInt())).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), 0xFF303D62.toInt())
            }
        }
        val heroTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heroTop.addView(TextView(this).apply {
            text = "READY WHEN YOU ARE"
            textSize = 10f
            letterSpacing = .13f
            setTextColor(0xFFC5CEFF.toInt())
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, -2, 1f))
        heroTop.addView(TextView(this).apply {
            text = "●  ONLINE"
            textSize = 9f
            letterSpacing = .08f
            setTextColor(0xFF8EE6BC.toInt())
        })
        hero.addView(heroTop)
        hero.addView(TextView(this).apply {
            text = "What can I help you with?"
            textSize = 19f
            setTextColor(ink)
            typeface = android.graphics.Typeface.create("sans-serif-medium", 0)
            setPadding(0, dp(8), 0, dp(4))
        })
        hero.addView(TextView(this).apply {
            text = "Ask a question, or let me understand what's on your screen."
            textSize = 12f
            setTextColor(0xFFADB7D0.toInt())
        })
        root.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18); bottomMargin = dp(12) })

        val permissions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val access = actionButton("⌁  Screen control", 0xFF20283C.toInt()) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        permissions.addView(access, LinearLayout.LayoutParams(0, dp(46), 1f))
        screenButton = actionButton("◉  Share screen", 0xFF20283C.toInt()) {
            toggleScreenCapture()
        }
        permissions.addView(screenButton, LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(9) })
        root.addView(permissions)

        val chatLabel = TextView(this).apply {
            text = "CONVERSATION"
            textSize = 10f
            letterSpacing = .14f
            setTextColor(muted)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        root.addView(chatLabel, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(19); bottomMargin = dp(7)
        })

        chatScroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, dp(3), 0, dp(8))
        }
        transcript = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        chatScroll.addView(transcript)
        root.addView(chatScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val quick = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        fun promptChip(text: String) = TextView(this).apply {
            this.text = text
            textSize = 11f
            setTextColor(0xFFD4DAF0.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(11), dp(9), dp(11), dp(9))
            background = rounded(0xFF151B2A.toInt(), 0xFF2B344B.toInt(), 18)
            setOnClickListener { input.setText(text); input.setSelection(input.text.length); input.requestFocus() }
        }
        quick.addView(promptChip("What's on my screen?"))
        quick.addView(promptChip("Help me"), LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(7) })
        root.addView(quick, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(6), dp(7), dp(6))
            background = rounded(0xFF151A27.toInt(), 0xFF30394F.toInt(), 22)
        }
        input = EditText(this).apply {
            hint = "Message KrixAI..."
            setHintTextColor(0xFF778198.toInt())
            setTextColor(ink)
            textSize = 14f
            setSingleLine(false)
            maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(11), dp(9), dp(8), dp(9))
            background = null
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = TextView(this).apply {
            text = "➤"
            textSize = 19f
            gravity = Gravity.CENTER
            setTextColor(0xFF101522.toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFD4DCFF.toInt(), 0xFF8FA2FF.toInt())).apply {
                cornerRadius = dp(16).toFloat()
            }
            setOnClickListener { submit() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(48), dp(46)))
        root.addView(composer)
        setContentView(root)
    }

    private fun rounded(color: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun actionButton(label: String, color: Int, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 11f
        gravity = Gravity.CENTER
        setTextColor(ink)
        background = rounded(color, 0xFF343E57.toInt(), 15)
        setOnClickListener { action() }
    }

    private fun submit() {
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty()) return
        input.setText("")
        addMessage("You", prompt, true)
        send.isEnabled = false
        addMessage("KrixAI", "Thinking…", false)

        thread {
            var answer: String
            try {
                val frame = ScreenCaptureService.latestJpeg
                val baseUrl = "https://feriverbit-git-feature-krixa-cd50ec-bloxywaverbx-1577s-projects.vercel.app"
                val endpoint = if (frame != null) "$baseUrl/api/krix/vision" else "$baseUrl/api/krix/chat"
                val payload = JSONObject().put("message", prompt)
                if (frame != null) payload.put("image", Base64.encodeToString(frame, Base64.NO_WRAP))
                val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(body)
                if (status !in 200..299) {
                    throw IllegalStateException(json.optString("error", "Request failed (HTTP $status)"))
                }
                answer = json.optString("text", "I didn't receive a response.")
                val actions = json.optJSONArray("actions")
                if (actions != null && actions.length() > 0) {
                    runOnUiThread { executeActions(actions) }
                }
            } catch (e: Exception) {
                answer = "Connection error: ${e.message ?: "Unknown error"}. Check the KrixAI backend configuration."
            }
            runOnUiThread {
                if (transcript.childCount > 0) transcript.removeViewAt(transcript.childCount - 1)
                addMessage("KrixAI", answer, false)
                send.isEnabled = true
            }
        }
    }

    private fun executeActions(actions: JSONArray) {
        val service = KrixAccessibilityService.active
        if (service == null) {
            addMessage("KrixAI", "Screen interaction is not enabled. Enable the KrixAI Accessibility Service first.", false)
            return
        }
        for (i in 0 until actions.length()) {
            val action = actions.optJSONObject(i) ?: continue
            val name = action.optString("name")
            val args = action.optJSONObject("args") ?: JSONObject()
            when (name) {
                "tap" -> service.tap(args.optDouble("x").toFloat(), args.optDouble("y").toFloat())
                "swipe" -> service.swipe(
                    args.optDouble("x1").toFloat(), args.optDouble("y1").toFloat(),
                    args.optDouble("x2").toFloat(), args.optDouble("y2").toFloat(),
                    args.optLong("duration_ms", 350L)
                )
                "scroll" -> service.scroll(args.optString("direction", "down"))
                "type_text" -> {
                    val value = args.optString("text")
                    AlertDialog.Builder(this)
                        .setTitle("KrixAI wants to enter text")
                        .setMessage("Enter this into the currently focused field?\n\n$value")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Enter") { _, _ ->
                            if (!service.typeText(value)) {
                                Toast.makeText(this, "No editable text field is focused", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .show()
                }
            }
        }
    }

    private fun toggleScreenCapture() {
        if (ScreenCaptureService.isActive) {
            startService(Intent(this, ScreenCaptureService::class.java).setAction(ScreenCaptureService.ACTION_STOP))
            updateScreenButton()
            return
        }
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), captureRequest)
    }

    @Deprecated("Activity result API kept compatible with this project's current Android setup")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequest && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenCaptureService::class.java)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(service) else startService(service)
            addMessage("KrixAI", "Screen sharing is on. Ask me about what is currently displayed.", false)
            updateScreenButton()
        }
    }

    private fun updateScreenButton() {
        if (::screenButton.isInitialized) {
            screenButton.text = if (ScreenCaptureService.isActive) {
                "Stop screen sharing"
            } else {
                "Share screen with KrixAI"
            }
        }
    }

    private fun addMessage(author: String, message: String, user: Boolean) {
        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(11), dp(15), dp(12))
            background = if (user) rounded(0xFF283451.toInt(), 0xFF46577F.toInt(), 19)
                else rounded(0xFF171D2A.toInt(), 0xFF2B3448.toInt(), 19)
        }
        bubble.addView(TextView(this).apply {
            text = if (user) "YOU" else "✦  KRIXAI"
            textSize = 9f
            letterSpacing = .12f
            setTextColor(if (user) 0xFFC4D0FF.toInt() else accent)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })
        bubble.addView(TextView(this).apply {
            text = message
            textSize = 14f
            setTextColor(ink)
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(0, dp(5), 0, 0)
        })
        val params = LinearLayout.LayoutParams(
            if (user) (resources.displayMetrics.widthPixels * .82f).toInt() else -1, -2
        ).apply {
            bottomMargin = dp(10)
            if (user) gravity = Gravity.END
        }
        transcript.addView(bubble, params)
        if (::chatScroll.isInitialized) chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

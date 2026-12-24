package com.bloxywave.feriverbit

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Base64
import android.view.Gravity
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
    private lateinit var send: Button
    private lateinit var screenButton: Button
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

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(12))
            setBackgroundColor(0xFF08090D.toInt())
        }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        val title = TextView(this).apply {
            text = "KrixAI"
            textSize = 24f
            setTextColor(ink)
            typeface = android.graphics.Typeface.create("sans-serif-medium", 1)
        }
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(Button(this).apply {
            text = "Close"
            isAllCaps = false
            setTextColor(ink)
            setOnClickListener { finish() }
        })
        root.addView(header)
        root.addView(TextView(this).apply {
            text = "Gemini assistant · Hold the island for 2 seconds to open"
            textSize = 12f
            setTextColor(muted)
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val scroll = ScrollView(this).apply { isFillViewport = true }
        transcript = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(12))
        }
        scroll.addView(transcript)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val access = Button(this).apply {
            text = "Enable screen interaction"
            isAllCaps = false
            setTextColor(ink)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        controls.addView(access, LinearLayout.LayoutParams(-1, dp(46)))

        screenButton = Button(this).apply {
            isAllCaps = false
            setTextColor(ink)
            setOnClickListener { toggleScreenCapture() }
        }
        controls.addView(screenButton, LinearLayout.LayoutParams(-1, dp(46)))

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        input = EditText(this).apply {
            hint = "Message KrixAI…"
            setHintTextColor(muted)
            setTextColor(ink)
            textSize = 15f
            setSingleLine(false)
            maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setBackgroundColor(0xFF171B25.toInt())
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = Button(this).apply {
            text = "Send"
            isAllCaps = false
            setTextColor(Color.BLACK)
            setBackgroundColor(accent)
            setOnClickListener { submit() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(76), dp(50)).apply {
            leftMargin = dp(8)
        })
        controls.addView(composer, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(8)
        })
        root.addView(controls)
        setContentView(root)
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
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(11), dp(14), dp(11))
            setBackgroundColor(if (user) 0xFF20283A.toInt() else 0xFF151922.toInt())
        }
        card.addView(TextView(this).apply {
            text = author
            textSize = 11f
            setTextColor(accent)
        })
        card.addView(TextView(this).apply {
            text = message
            textSize = 15f
            setTextColor(ink)
            setPadding(0, dp(4), 0, 0)
        })
        transcript.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(9)
        })
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

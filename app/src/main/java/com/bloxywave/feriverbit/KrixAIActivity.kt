package com.bloxywave.feriverbit

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class KrixAIActivity : Activity() {
    private lateinit var transcript: LinearLayout
    private lateinit var input: EditText
    private lateinit var send: Button
    private val ink = 0xFFF3F5FA.toInt()
    private val muted = 0xFF9AA3B5.toInt()
    private val accent = 0xFFB8C5FF.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF08090D.toInt()
        window.navigationBarColor = 0xFF08090D.toInt()
        buildUi()
        addMessage("KrixAI", "I'm online. Tell me what you want to do.", false)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(12))
            setBackgroundColor(0xFF08090D.toInt())
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        val title = TextView(this).apply {
            text = "KrixAI"
            textSize = 24f
            setTextColor(ink)
            typeface = android.graphics.Typeface.create("sans-serif-medium", 1)
        }
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        val close = Button(this).apply {
            text = "Close"; isAllCaps = false; setTextColor(ink)
            setOnClickListener { finish() }
        }
        header.addView(close)
        root.addView(header)
        root.addView(TextView(this).apply {
            text = "Gemini assistant · Hold the island for 2 seconds to open"
            textSize = 12f; setTextColor(muted)
        }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        val scroll = ScrollView(this).apply { isFillViewport = true }
        transcript = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(6), 0, dp(12)) }
        scroll.addView(transcript)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val access = Button(this).apply {
            text = "Enable screen interaction"; isAllCaps = false; setTextColor(ink)
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        controls.addView(access, LinearLayout.LayoutParams(-1, dp(46)))
        val composer = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply {
            hint = "Message KrixAI…"; setHintTextColor(muted); setTextColor(ink)
            textSize = 15f; singleLine = false; maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setBackgroundColor(0xFF171B25.toInt())
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        send = Button(this).apply {
            text = "Send"; isAllCaps = false; setTextColor(Color.BLACK)
            setBackgroundColor(accent)
            setOnClickListener { submit() }
        }
        composer.addView(send, LinearLayout.LayoutParams(dp(76), dp(50)).apply { leftMargin = dp(8) })
        controls.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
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
                val connection = (URL("https://feriverbit.vercel.app/api/krix/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                connection.outputStream.use { it.write(JSONObject().put("message", prompt).toString().toByteArray()) }
                val body = (if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream)
                    .bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (connection.responseCode !in 200..299) throw IllegalStateException(json.optString("error", "Request failed"))
                answer = json.optString("text", "I didn't receive a response.")
                connection.disconnect()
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

    private fun addMessage(author: String, message: String, user: Boolean) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(11), dp(14), dp(11))
            setBackgroundColor(if (user) 0xFF20283A.toInt() else 0xFF151922.toInt())
        }
        card.addView(TextView(this).apply {
            text = author; textSize = 11f; setTextColor(accent)
        })
        card.addView(TextView(this).apply {
            text = message; textSize = 15f; setTextColor(ink)
            setPadding(0, dp(4), 0, 0)
        })
        transcript.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}

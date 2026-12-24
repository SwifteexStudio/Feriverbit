package com.bloxywave.feriverbit

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * KrixAI's compact assistant surface, hosted directly inside FERIVERBIT's
 * floating island. It deliberately does not launch a second chat Activity.
 */
class KrixAssistantPanel(
    context: Context,
    private val onBack: () -> Unit
) : LinearLayout(context) {
    private val ink = 0xFFF3F5FA.toInt()
    private val muted = 0xFF9AA3B5.toInt()
    private val accent = 0xFFB8C5FF.toInt()
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var transcript: LinearLayout
    private lateinit var chatScroll: ScrollView
    private lateinit var input: EditText
    private lateinit var send: TextView
    private var requestInFlight = false

    init {
        orientation = VERTICAL
        setPadding(dp(15), dp(13), dp(15), dp(14))
        background = GradientDrawable().apply {
            setColor(0xFF090A0D.toInt())
            cornerRadius = dp(29).toFloat()
            setStroke(dp(1), 0xFF30394F.toInt())
        }
        buildUi()
        addMessage("KrixAI", "I'm here. What can I help you with?", false)
    }

    private fun buildUi() {
        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val orb = TextView(context).apply {
            text = "✦"
            textSize = 19f
            gravity = Gravity.CENTER
            setTextColor(0xFF101321.toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFD4DCFF.toInt(), 0xFF8498FF.toInt())).apply { shape = GradientDrawable.OVAL }
        }
        header.addView(orb, LayoutParams(dp(38), dp(38)))
        val title = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(10), 0, 0, 0)
        }
        title.addView(TextView(context).apply {
            text = "KrixAI"
            textSize = 17f
            setTextColor(ink)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        })
        title.addView(TextView(context).apply {
            text = "FERIVERBIT ASSISTANT"
            textSize = 8f
            letterSpacing = .13f
            setTextColor(muted)
        })
        header.addView(title, LayoutParams(0, -2, 1f))
        val back = TextView(context).apply {
            text = "‹"
            textSize = 27f
            gravity = Gravity.CENTER
            setTextColor(ink)
            background = rounded(0xFF171C2A.toInt(), 0xFF2A3145.toInt(), 16)
            setOnClickListener { onBack() }
        }
        header.addView(back, LayoutParams(dp(38), dp(38)))
        addView(header, LayoutParams(-1, -2))

        val status = TextView(context).apply {
            text = "●  READY  ·  Ask naturally"
            textSize = 10f
            letterSpacing = .04f
            setTextColor(0xFF9DDFC0.toInt())
            setPadding(dp(3), dp(9), 0, dp(8))
        }
        addView(status)

        chatScroll = ScrollView(context).apply {
            isFillViewport = false
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, dp(2), 0, dp(5))
        }
        transcript = LinearLayout(context).apply {
            orientation = VERTICAL
        }
        chatScroll.addView(transcript)
        addView(chatScroll, LayoutParams(-1, 0, 1f))

        val quick = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        quick.addView(chip("Explain something"))
        quick.addView(chip("Give me ideas"), LayoutParams(-2, -2).apply { leftMargin = dp(7) })
        addView(quick, LayoutParams(-1, -2).apply { bottomMargin = dp(9) })

        val composer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(5), dp(6), dp(5))
            background = rounded(0xFF151A27.toInt(), 0xFF30394F.toInt(), 20)
        }
        input = EditText(context).apply {
            hint = "Message KrixAI..."
            setHintTextColor(0xFF778198.toInt())
            setTextColor(ink)
            textSize = 14f
            maxLines = 3
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(dp(9), dp(8), dp(7), dp(8))
            background = null
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) { submit(); true } else false
            }
        }
        composer.addView(input, LayoutParams(0, -2, 1f))
        send = TextView(context).apply {
            text = "➤"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(0xFF101522.toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFFD4DCFF.toInt(), 0xFF8FA2FF.toInt())).apply {
                cornerRadius = dp(15).toFloat()
            }
            setOnClickListener { submit() }
        }
        composer.addView(send, LayoutParams(dp(44), dp(42)))
        addView(composer, LayoutParams(-1, -2))
    }

    private fun chip(value: String) = TextView(context).apply {
        text = value
        textSize = 10f
        gravity = Gravity.CENTER
        setTextColor(0xFFD4DAF0.toInt())
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = rounded(0xFF151B2A.toInt(), 0xFF2B344B.toInt(), 16)
        setOnClickListener {
            input.setText(value)
            input.setSelection(input.text.length)
            input.requestFocus()
        }
    }

    private fun submit() {
        if (requestInFlight) return
        val prompt = input.text.toString().trim()
        if (prompt.isEmpty()) return
        input.setText("")
        addMessage("You", prompt, true)
        requestInFlight = true
        send.isEnabled = false
        send.alpha = .5f
        val pending = addMessage("KrixAI", "Thinking…", false)

        thread {
            val answer = try {
                val payload = JSONObject().put("message", prompt)
                val connection = (URL(BACKEND_URL + "/api/krix/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 45000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val statusCode = connection.responseCode
                val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
                val body = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                val json = JSONObject(body)
                if (statusCode !in 200..299) {
                    throw IllegalStateException(json.optString("error", "Request failed (HTTP $statusCode)"))
                }
                json.optString("text", "I didn't receive a response.")
            } catch (error: Exception) {
                "Connection error: ${error.message ?: "Unknown error"}. Check the KrixAI backend."
            }
            mainHandler.post {
                if (pending.parent === transcript) transcript.removeView(pending)
                addMessage("KrixAI", answer, false)
                requestInFlight = false
                send.isEnabled = true
                send.alpha = 1f
            }
        }
    }

    private fun addMessage(author: String, message: String, user: Boolean): View {
        val bubble = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(12), dp(9), dp(12), dp(10))
            background = rounded(
                if (user) 0xFF283451.toInt() else 0xFF171D2A.toInt(),
                if (user) 0xFF46577F.toInt() else 0xFF2B3448.toInt(),
                17
            )
        }
        bubble.addView(TextView(context).apply {
            text = if (user) "YOU" else "✦  KRIXAI"
            textSize = 8f
            letterSpacing = .12f
            setTextColor(if (user) 0xFFC4D0FF.toInt() else accent)
            typeface = Typeface.DEFAULT_BOLD
        })
        bubble.addView(TextView(context).apply {
            text = message
            textSize = 13f
            setTextColor(ink)
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(0, dp(4), 0, 0)
        })
        val params = LayoutParams(if (user) (resources.displayMetrics.widthPixels * .72f).toInt() else -1, -2).apply {
            bottomMargin = dp(8)
            if (user) gravity = Gravity.END
        }
        transcript.addView(bubble, params)
        chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }
        return bubble
    }

    private fun rounded(color: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        // This is the same FERIVERBIT deployment used by the existing KrixAI client.
        private const val BACKEND_URL =
            "https://feriverbit-git-feature-krixa-cd50ec-bloxywaverbx-1577s-projects.vercel.app"
    }
}

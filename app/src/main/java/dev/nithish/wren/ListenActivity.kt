package dev.nithish.wren

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * A small card at the bottom of the screen that listens for one request.
 * It is an activity so Android lets it use the microphone.
 */
class ListenActivity : Activity() {

    private var recognizer: SpeechRecognizer? = null
    private lateinit var heard: TextView
    private lateinit var bars: VoiceBars
    private var done = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        bars = VoiceBars(this).apply { layoutParams = LinearLayout.LayoutParams(dp(56), dp(36)); active = true }
        heard = TextView(this).apply {
            text = if (Session.active) "Listening for a follow-up…" else "Listening…"
            setTextColor(Color.WHITE); textSize = 18f
            setPadding(0, dp(12), 0, dp(12))
        }
        val cancel = Button(this).apply {
            text = getString(android.R.string.cancel); isAllCaps = false
            setOnClickListener { finish() }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(20), dp(24), dp(12))
            background = GradientDrawable().apply { cornerRadius = dp(28).toFloat(); setColor(Color.argb(245, 24, 22, 32)) }
            addView(bars); addView(heard); addView(cancel)
        }
        val root = FrameLayout(this).apply {
            setOnClickListener { finish() }
            addView(card, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                setMargins(dp(12), 0, dp(12), dp(24))
            })
        }
        setContentView(root)

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        } else start()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) start()
        else { Toast.makeText(this, "Wren needs the microphone to hear you. You can type instead.", Toast.LENGTH_LONG).show(); finish() }
    }

    private fun start() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech recognition isn't available on this phone.", Toast.LENGTH_LONG).show()
            finish(); return
        }
        ControlService.instance?.overlay?.setListening(true)
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { bars.level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { bars.active = false }
            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't catch that."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs a connection."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Wren needs the microphone permission."
                    else -> "Listening stopped (error $error)."
                }
                Toast.makeText(this@ListenActivity, msg, Toast.LENGTH_SHORT).show()
                finish()
            }
            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                done = true
                if (text.isNotBlank()) {
                    Session.ask(text)?.let { Toast.makeText(this@ListenActivity, it, Toast.LENGTH_LONG).show() }
                }
                finish()
            }
            override fun onPartialResults(partial: Bundle?) {
                partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let { if (it.isNotBlank()) heard.text = it }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        })
    }

    override fun onDestroy() {
        ControlService.instance?.overlay?.setListening(false)
        recognizer?.destroy()
        super.onDestroy()
    }
}

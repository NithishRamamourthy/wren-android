package dev.nithish.wren

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Reads Wren's replies aloud with the phone's own text-to-speech voice. */
class Voice(private val context: Context) {

    private val main = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = ArrayList<Pair<String, (() -> Unit)?>>()
    private val callbacks = ConcurrentHashMap<String, () -> Unit>()
    private var counter = 0

    private fun ensure() {
        if (tts != null) return
        tts = TextToSpeech(context) { status ->
            main.post {
                ready = status == TextToSpeech.SUCCESS
                if (ready) {
                    tts?.language = Locale.getDefault()
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String) {}
                        override fun onDone(id: String) { callbacks.remove(id)?.let { main.post(it) } }
                        @Deprecated("Deprecated in Java") override fun onError(id: String) { callbacks.remove(id)?.let { main.post(it) } }
                    })
                }
                val queued = ArrayList(pending); pending.clear()
                queued.forEach { (t, cb) -> if (ready) say(t, cb) else cb?.invoke() }
            }
        }
    }

    /** Speaks if the person turned replies-aloud on; always calls [onDone] afterwards. */
    fun speak(text: String, onDone: (() -> Unit)?) {
        if (!Session.prefs.speak || text.isBlank()) { onDone?.invoke(); return }
        ensure()
        if (!ready) { pending += text to onDone; return }
        say(text, onDone)
    }

    private fun say(text: String, onDone: (() -> Unit)?) {
        val id = "u${counter++}"
        if (onDone != null) callbacks[id] = onDone
        tts?.speak(text.take(TextToSpeech.getMaxSpeechInputLength()), TextToSpeech.QUEUE_ADD, null, id)
    }

    fun stopSpeaking() {
        callbacks.clear()
        pending.clear()
        tts?.stop()
    }
}

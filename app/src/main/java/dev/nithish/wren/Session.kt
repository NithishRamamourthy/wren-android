package dev.nithish.wren

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.TileService
import android.content.ComponentName
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * One session: from the first request until Stop, the time limit, or the
 * person closing it. Follow-ups in the same session share Claude's memory of it.
 */
object Session {

    enum class State { OFF, WORKING, READY }

    data class Entry(val who: Who, val text: String, val at: Long = System.currentTimeMillis())
    enum class Who { YOU, WREN, STEP, NOTE }

    fun interface Listener { fun changed() }

    private lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<Listener>()
    private var worker: ExecutorService = Executors.newSingleThreadExecutor()

    val log = CopyOnWriteArrayList<Entry>()
    @Volatile var state = State.OFF; private set
    @Volatile var status = ""; private set
    @Volatile var sessionCost = 0.0; private set
    @Volatile private var agent: Agent? = null
    private var deadline = 0L
    lateinit var voice: Voice; private set
    lateinit var prefs: Prefs; private set

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        prefs = Prefs(app)
        voice = Voice(app)
        val nm = app.getSystemService(NotificationManager::class.java)!!
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Wren session", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Shows while Wren is using your phone, with a Stop button"
        })
    }

    val controlsOn: Boolean get() = ControlService.instance != null
    val active: Boolean get() = state != State.OFF

    fun addListener(l: Listener) { listeners += l }
    fun removeListener(l: Listener) { listeners -= l }
    private fun changed() = main.post {
        listeners.forEach { it.changed() }
        TileService.requestListeningState(app, ComponentName(app, StartTile::class.java))
        StartWidget.refresh(app)
    }

    fun onControlsChanged() = changed()

    /** Starts a session with this request, or adds it as a follow-up to the open one. */
    fun ask(request: String): String? {
        val text = request.trim()
        if (text.isEmpty()) return "Say or type what you'd like Wren to do."
        if (prefs.apiKey == null) return "Add your Claude API key in Wren first."
        val service = ControlService.instance ?: return "Turn on Wren Controls in Wren's setup first."
        if (state == State.WORKING) return "Wren is still working. Stop it first, or wait for it to finish."

        if (agent == null) {
            log.clear()
            sessionCost = 0.0
            agent = try { Agent(prefs, agentListener) } catch (e: Exception) { return e.message ?: "Couldn't start." }
            deadline = System.currentTimeMillis() + prefs.sessionMinutes * 60_000L
            main.removeCallbacks(timeUp)
            main.postDelayed(timeUp, prefs.sessionMinutes * 60_000L)
        }
        val a = agent!!
        log += Entry(Who.YOU, text)
        setState(State.WORKING, "Starting")
        service.overlay.showPill("Starting")
        voice.stopSpeaking()

        worker.execute {
            val reply = try {
                a.run(text)
            } catch (e: Agent.StoppedException) {
                return@execute
            } catch (e: UserFacingException) {
                e.message ?: "Something went wrong."
            } catch (e: Exception) {
                "Something went wrong: ${e.javaClass.simpleName} ${e.message ?: ""}".trim()
            }
            if (agent !== a) return@execute
            main.post {
                log += Entry(Who.WREN, reply)
                setState(State.READY, reply)
                ControlService.instance?.overlay?.apply { clearMarks(); showPill(reply.take(120)) }
                voice.speak(reply) { if (prefs.handsFree && state == State.READY) listen(app) }
            }
        }
        return null
    }

    /** Opens the listening screen for a new request or a follow-up. */
    fun listen(context: Context) {
        if (state == State.WORKING) return
        context.startActivity(Intent(context, ListenActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun stop(reason: String) {
        val a = agent ?: return
        a.stopped = true
        agent = null
        main.removeCallbacks(timeUp)
        voice.stopSpeaking()
        ControlService.instance?.overlay?.apply { cancelConfirm(); clearMarks(); finish(reason) }
        log += Entry(Who.NOTE, reason)
        // A fresh worker, so a step that is still finishing can't hold up the next session.
        worker.shutdownNow()
        worker = Executors.newSingleThreadExecutor()
        setState(State.OFF, reason)
    }

    private val timeUp = Runnable { stop("Session ended after ${prefs.sessionMinutes} minutes") }

    fun minutesLeft(): Int = if (!active) 0 else (((deadline - System.currentTimeMillis()) / 60_000L) + 1).toInt().coerceAtLeast(0)

    private fun setState(s: State, text: String) {
        state = s
        status = text
        notifyBar()
        changed()
    }

    private val agentListener = object : Agent.Listener {
        override fun status(text: String) {
            main.post {
                if (state != State.WORKING) return@post
                status = text
                log += Entry(Who.STEP, text)
                ControlService.instance?.overlay?.showPill(text)
                notifyBar()
                changed()
            }
        }
        override fun say(text: String) { main.post { log += Entry(Who.WREN, text); voice.speak(text, null); changed() } }
        override fun cost(dollars: Double) {
            sessionCost += dollars
            prefs.totalCostMicros = prefs.totalCostMicros + (dollars * 1_000_000).toLong()
        }
    }

    // ----- Notification --------------------------------------------------------

    private fun notifyBar() {
        val nm = app.getSystemService(NotificationManager::class.java)!!
        if (state == State.OFF) { nm.cancel(NOTIFICATION); return }
        if (app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getBroadcast(app, 1, Intent(app, StopReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        val talk = PendingIntent.getActivity(app, 2, Intent(app, ListenActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_wren)
            .setContentTitle(if (state == State.WORKING) "Wren is using your phone" else "Wren is ready for a follow-up")
            .setContentText(status.take(120))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
        if (state == State.READY) b.addAction(Notification.Action.Builder(null, "Talk", talk).build())
        nm.notify(NOTIFICATION, b.build())
    }

    private const val CHANNEL = "session"
    private const val NOTIFICATION = 7
}

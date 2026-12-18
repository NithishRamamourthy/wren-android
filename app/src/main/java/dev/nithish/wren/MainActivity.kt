package dev.nithish.wren

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.errors.UnauthorizedException
import java.time.Duration
import kotlin.concurrent.thread

/** Wren's own screen: setup the first time, then a place to type or say what to do. */
class MainActivity : Activity(), Session.Listener {

    private val prefs get() = Session.prefs
    private val d by lazy { resources.displayMetrics.density }
    private fun dp(v: Int) = (v * d).toInt()
    private val accent = Color.rgb(108, 99, 255)

    private var showingSetup = false
    private var statusText: TextView? = null
    private var logBox: LinearLayout? = null
    private var logScroll: ScrollView? = null
    private var costText: TextView? = null
    private var stopButton: Button? = null
    private var goButton: Button? = null
    private var input: EditText? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Session.init(this)
        handleShare(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    /** Text shared to Wren from another app becomes the request. */
    private var sharedText: String? = null
    private fun handleShare(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) sharedText = i.getStringExtra(Intent.EXTRA_TEXT)
    }

    override fun onResume() {
        super.onResume()
        Session.addListener(this)
        render()
    }

    override fun onPause() {
        Session.removeListener(this)
        super.onPause()
    }

    override fun changed() {
        if (showingSetup) render() else refreshMain()
    }

    private fun render() {
        val needSetup = prefs.apiKey == null || !prefs.setupDone
        showingSetup = needSetup
        if (needSetup) setContentView(setupScreen()) else setContentView(mainScreen())
        invalidateOptionsMenu()
    }

    // ----- Setup ---------------------------------------------------------------

    private fun setupScreen(): View {
        val col = column()
        col.addView(title("Set up Wren"))
        col.addView(body("Wren uses Claude to see your screen and tap, type and scroll for you. Four quick steps."))

        // 1. API key
        val keyDone = prefs.apiKey != null
        col.addView(card(
            "1. Connect Claude" + if (keyDone) "  ✓" else "",
            "Paste a Claude API key from the Claude Console. Anthropic doesn't let other apps sign in with a Claude.ai account, so Wren uses a key instead. " +
                "It's billed per use to your Console account, separate from a Claude Pro or Max plan. The key is stored encrypted on this phone."
        ).apply {
            val field = EditText(this@MainActivity).apply {
                hint = if (keyDone) "Key saved. Paste a new one to replace it" else "sk-ant-…"
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                isSingleLine = true
            }
            addView(field)
            val row = row()
            row.addView(button("Get a key", primary = false) { open("https://platform.claude.com/settings/keys") })
            row.addView(button("Save key") {
                val key = field.text.toString().trim()
                if (key.isEmpty()) { toast("Paste your key first."); return@button }
                testKey(key)
            })
            addView(row)
        })

        // 2. Controls
        val controls = Session.controlsOn
        col.addView(card(
            "2. Turn on Wren Controls" + if (controls) "  ✓" else "",
            "Wren reads the screen and taps through an accessibility service. Open Accessibility, find Wren Controls under Installed apps, and turn it on.\n\n" +
                "If Android says the setting is restricted (common for apps installed from a file): open App info for Wren, tap the ⋮ menu at the top right, choose Allow restricted settings, then try again."
        ).apply {
            val row = row()
            row.addView(button("App info", primary = false) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            })
            row.addView(button(if (controls) "Open again" else "Open Accessibility") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            addView(row)
        })

        // 3. Microphone, 4. Notifications
        val mic = has(Manifest.permission.RECORD_AUDIO)
        col.addView(card("3. Microphone (optional)" + if (mic) "  ✓" else "",
            "Lets you talk to Wren. Speech is turned into text by your phone's speech service.").apply {
            if (!mic) addView(button("Allow microphone") { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) })
        })
        val notif = has(Manifest.permission.POST_NOTIFICATIONS)
        col.addView(card("4. Notifications" + if (notif) "  ✓" else "",
            "Shows a notification with a Stop button while Wren is working.").apply {
            if (!notif) addView(button("Allow notifications") { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 2) })
        })

        col.addView(button(if (keyDone && controls) "Start using Wren" else "Finish the steps above") {
            if (!keyDone) { toast("Add your Claude API key first."); return@button }
            if (!Session.controlsOn) toast("Wren Controls is still off. Wren can talk but can't use your phone until it's on.")
            prefs.setupDone = true
            render()
        }.apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(16) } })
        return scroll(col)
    }

    private fun testKey(key: String) {
        toast("Checking the key…")
        thread {
            val error = try {
                AnthropicOkHttpClient.builder().apiKey(key).timeout(Duration.ofSeconds(20)).build()
                    .models().retrieve(prefs.model)
                null
            } catch (e: UnauthorizedException) {
                "Claude didn't accept that key. Check you copied all of it."
            } catch (e: Exception) {
                "Couldn't check the key: ${e.message?.take(120) ?: e.javaClass.simpleName}"
            }
            runOnUiThread {
                if (error == null) { prefs.apiKey = key; toast("Key saved."); render() } else toast(error)
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) = render()

    // ----- Main --------------------------------------------------------------

    private fun mainScreen(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }
        root.addView(title("Wren"))
        statusText = body("").also { root.addView(it) }

        logBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        logScroll = ScrollView(this).apply {
            addView(logBox)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        root.addView(logScroll)

        input = EditText(this).apply {
            hint = "What should I do? For example: turn on Do Not Disturb"
            minLines = 1; maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_GO
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setOnEditorActionListener { _, id, _ -> if (id == EditorInfo.IME_ACTION_GO) { go(); true } else false }
            sharedText?.let { setText(it); sharedText = null }
        }
        root.addView(input)
        val row = row()
        row.addView(button("Talk", primary = false) { Session.listen(this) })
        stopButton = button("Stop", primary = false) { Session.stop("Stopped") }.also { row.addView(it) }
        goButton = button("Go") { go() }.also { row.addView(it) }
        root.addView(row)
        costText = TextView(this).apply { textSize = 12f; alpha = 0.7f; setPadding(0, dp(8), 0, 0) }
        root.addView(costText)
        refreshMain()
        return root
    }

    private fun go() {
        val text = input?.text?.toString().orEmpty()
        val problem = Session.ask(text)
        if (problem != null) { toast(problem); return }
        input?.setText("")
        // Step aside so Wren works on the app you were using.
        moveTaskToBack(true)
    }

    private fun refreshMain() {
        val box = logBox ?: return
        statusText?.text = when {
            !Session.controlsOn -> "Wren Controls is off. Open ⋮ > Setup to turn it on."
            Session.state == Session.State.WORKING -> "Working: ${Session.status}"
            Session.state == Session.State.READY -> "Ready for a follow-up (${Session.minutesLeft()} min left in this session)"
            else -> "Type or say what you'd like done on your phone."
        }
        stopButton?.visibility = if (Session.active) View.VISIBLE else View.GONE
        goButton?.isEnabled = Session.state != Session.State.WORKING
        box.removeAllViews()
        if (Session.log.isEmpty()) {
            box.addView(body("Try:\n• Open Spotify and play my liked songs\n• Turn on the torch\n• Find the cheapest Uber to the airport, but don't book it\n• What's on my screen?").apply { alpha = 0.7f })
        }
        for (e in Session.log) box.addView(entryView(e))
        logScroll?.post { logScroll?.fullScroll(View.FOCUS_DOWN) }
        val m = Models.find(prefs.model)
        costText?.text = "${m.label} · this session \$${"%.3f".format(Session.sessionCost)} · all time \$${"%.2f".format(prefs.totalCostMicros / 1_000_000.0)} (estimated)"
    }

    private fun entryView(e: Session.Entry): View = TextView(this).apply {
        text = e.text
        textSize = if (e.who == Session.Who.STEP) 13f else 16f
        setPadding(dp(12), dp(8), dp(12), dp(8))
        when (e.who) {
            Session.Who.YOU -> { typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.END }
            Session.Who.STEP -> { alpha = 0.6f; text = "· ${e.text}" }
            Session.Who.NOTE -> { alpha = 0.6f; setTypeface(null, Typeface.ITALIC) }
            Session.Who.WREN -> background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(Color.argb(40, 108, 99, 255)) }
        }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) }
    }

    // ----- Menu ----------------------------------------------------------------

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (showingSetup) return false
        menu.add(0, 1, 0, "Settings")
        menu.add(0, 2, 0, "Add Quick Settings tile")
        menu.add(0, 3, 0, "Add home-screen widget")
        menu.add(0, 4, 0, "Setup")
        menu.add(0, 5, 0, "Remove API key")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            1 -> settingsDialog()
            2 -> getSystemService(StatusBarManager::class.java)!!.requestAddTileService(
                ComponentName(this, StartTile::class.java), "Wren", Icon.createWithResource(this, R.drawable.ic_wren), mainExecutor) { }
            3 -> {
                val mgr = AppWidgetManager.getInstance(this)
                if (mgr.isRequestPinAppWidgetSupported) mgr.requestPinAppWidget(ComponentName(this, StartWidget::class.java), null, null)
                else toast("Your launcher doesn't support adding widgets from apps. Long-press the home screen and add Wren from Widgets.")
            }
            4 -> { prefs.setupDone = false; render() }
            5 -> AlertDialog.Builder(this).setTitle("Remove your API key?")
                .setMessage("Wren will stop working until you add a key again. The key itself stays valid in the Claude Console; revoke it there if you no longer want it.")
                .setPositiveButton("Remove") { _, _ -> Session.stop("Signed out"); prefs.signOut(); prefs.setupDone = false; render() }
                .setNegativeButton(android.R.string.cancel, null).show()
        }
        return true
    }

    private fun settingsDialog() {
        val col = column()
        col.addView(label("Model"))
        val group = RadioGroup(this)
        Models.all.forEachIndexed { i, m ->
            group.addView(RadioButton(this).apply {
                id = 100 + i
                text = "${m.label}\n${m.note}"
                isChecked = m.id == prefs.model
            })
        }
        col.addView(group)

        col.addView(label("Effort (how hard Claude thinks)"))
        val efforts = listOf("low", "medium", "high", "xhigh", "max")
        val effort = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, efforts)
            setSelection(efforts.indexOf(prefs.effort).coerceAtLeast(0))
        }
        col.addView(effort)

        fun sw(text: String, on: Boolean) = Switch(this).apply { this.text = text; isChecked = on; setPadding(0, dp(8), 0, dp(8)) }.also { col.addView(it) }
        val speak = sw("Read replies aloud", prefs.speak)
        val handsFree = sw("Hands-free: listen again after each reply", prefs.handsFree)
        val shots = sw("Send screenshots to Claude (better accuracy, costs more)", prefs.useScreenshots)
        val askEvery = sw("Ask me before every step", prefs.askEveryStep)

        col.addView(label("Session length (minutes)"))
        val minutes = NumberPicker(this).apply { minValue = 1; maxValue = 60; value = prefs.sessionMinutes }
        col.addView(minutes)

        AlertDialog.Builder(this).setTitle("Settings").setView(scroll(col))
            .setPositiveButton("Save") { _, _ ->
                prefs.model = Models.all[(group.checkedRadioButtonId - 100).coerceIn(0, Models.all.size - 1)].id
                prefs.effort = efforts[effort.selectedItemPosition]
                prefs.speak = speak.isChecked
                prefs.handsFree = handsFree.isChecked
                prefs.useScreenshots = shots.isChecked
                prefs.askEveryStep = askEvery.isChecked
                prefs.sessionMinutes = minutes.value
                toast("Saved. Changes apply from the next session.")
                refreshMain()
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    // ----- Small view helpers ----------------------------------------------------

    private fun has(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
    private fun open(url: String) = runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(16), dp(20), dp(24))
    }
    private fun scroll(v: View) = ScrollView(this).apply { addView(v) }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }

    private fun title(t: String) = TextView(this).apply {
        text = t; textSize = 28f; typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(8), 0, dp(8))
    }
    private fun label(t: String) = TextView(this).apply {
        text = t; typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(16), 0, dp(4))
    }
    private fun body(t: String) = TextView(this).apply { text = t; textSize = 15f; setPadding(0, dp(4), 0, dp(8)) }

    private fun card(heading: String, text: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(10))
        background = GradientDrawable().apply { cornerRadius = dp(18).toFloat(); setColor(Color.argb(28, 128, 128, 160)) }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
        addView(TextView(this@MainActivity).apply { this.text = heading; textSize = 17f; typeface = Typeface.DEFAULT_BOLD })
        addView(body(text))
    }

    private fun button(t: String, primary: Boolean = true, onTap: () -> Unit) = Button(this).apply {
        text = t; isAllCaps = false
        if (primary) {
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply { cornerRadius = dp(22).toFloat(); setColor(accent) }
        }
        setPadding(dp(18), dp(6), dp(18), dp(6))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8); topMargin = dp(6) }
        setOnClickListener { onTap() }
    }
}

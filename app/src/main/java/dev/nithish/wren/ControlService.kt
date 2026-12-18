package dev.nithish.wren

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.Display
import android.view.KeyEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.EditorInfo
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * "Wren Controls": the accessibility service that reads the screen and taps,
 * swipes and types for Claude. It only acts while a session is running.
 */
class ControlService : AccessibilityService() {

    lateinit var overlay: Overlay
        private set
    private lateinit var reader: ScreenReader
    @Volatile private var lastEventAt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlay = Overlay(this)
        reader = ScreenReader(this)
        instance = this
        Session.onControlsChanged()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        Session.stop("Wren Controls was turned off")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        lastEventAt = System.currentTimeMillis()
    }

    override fun onInterrupt() {}

    // ----- Screen ------------------------------------------------------------

    fun geometry(): Geometry {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val b = wm.maximumWindowMetrics.bounds
        return Geometry(b.width(), b.height())
    }

    fun foregroundPackage(): String? = rootInActiveWindow?.packageName?.toString()

    fun readScreen(g: Geometry): String = reader.read(g)

    /** Waits until the screen has been quiet for a moment (or [maxMs] passes). */
    fun waitForIdle(quietMs: Long = 450, maxMs: Long = 3000) {
        val start = System.currentTimeMillis()
        Thread.sleep(150)
        while (System.currentTimeMillis() - start < maxMs) {
            if (System.currentTimeMillis() - lastEventAt >= quietMs) return
            Thread.sleep(80)
        }
    }

    /** Returns a JPEG of the screen in view space, base64 encoded, or null if Android refused. */
    fun screenshot(g: Geometry): String? {
        overlay.setHiddenBlocking(true)
        try {
            repeat(3) { attempt ->
                val latch = CountDownLatch(1)
                var bitmap: Bitmap? = null
                var error = 0
                takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                        bitmap = hw?.copy(Bitmap.Config.ARGB_8888, false)
                        hw?.recycle()
                        result.hardwareBuffer.close()
                        latch.countDown()
                    }
                    override fun onFailure(errorCode: Int) { error = errorCode; latch.countDown() }
                })
                latch.await(4, TimeUnit.SECONDS)
                val full = bitmap
                if (full != null) {
                    val scaled = Bitmap.createScaledBitmap(full, g.viewWidth, g.viewHeight, true)
                    if (scaled !== full) full.recycle()
                    val bytes = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 72, bytes)
                    scaled.recycle()
                    return Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
                }
                // Android allows about three screenshots a second; wait and try again.
                if (error == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT && attempt < 2) Thread.sleep(400)
                else if (error == ERROR_TAKE_SCREENSHOT_SECURE_WINDOW) return null
            }
            return null
        } finally {
            overlay.setHiddenBlocking(false)
        }
    }

    // ----- Gestures ----------------------------------------------------------

    private fun dispatch(path: Path, durationMs: Long, startMs: Long = 0): Boolean {
        val stroke = GestureDescription.StrokeDescription(path, startMs, durationMs.coerceAtLeast(1))
        return dispatch(GestureDescription.Builder().addStroke(stroke).build(), startMs + durationMs)
    }

    private fun dispatch(gesture: GestureDescription, totalMs: Long): Boolean {
        val latch = CountDownLatch(1)
        var ok = false
        val sent = dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(g: GestureDescription?) { ok = true; latch.countDown() }
            override fun onCancelled(g: GestureDescription?) { ok = false; latch.countDown() }
        }, null)
        if (!sent) return false
        latch.await(totalMs + 3000, TimeUnit.MILLISECONDS)
        return ok
    }

    fun tap(x: Float, y: Float): Boolean {
        overlay.pointAt(x, y)
        return dispatch(Path().apply { moveTo(x, y) }, 60)
    }

    fun longPress(x: Float, y: Float, ms: Long = 700): Boolean {
        overlay.pointAt(x, y)
        return dispatch(Path().apply { moveTo(x, y) }, ms)
    }

    fun doubleTap(x: Float, y: Float): Boolean {
        overlay.pointAt(x, y)
        val p = Path().apply { moveTo(x, y) }
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(p, 0, 50))
            .addStroke(GestureDescription.StrokeDescription(Path().apply { moveTo(x, y) }, 140, 50))
            .build()
        return dispatch(g, 200)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long = 350): Boolean {
        overlay.pointAt(x1, y1)
        return dispatch(Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, ms.coerceIn(80, 4000))
    }

    /** Scrolls a list in a direction: uses the list's own scroll action when it can, else swipes. */
    fun scroll(direction: String, element: ScreenReader.Element?, g: Geometry, amount: Double): Boolean {
        val node = element?.node
        if (node != null && node.isScrollable) {
            val action = when (direction) {
                "down" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_DOWN
                "up" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_UP
                "left" -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_LEFT
                else -> AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_RIGHT
            }
            if (node.performAction(action.id)) return true
            val fallback = if (direction == "down" || direction == "right") AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                           else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            if (node.performAction(fallback)) return true
        }
        val area = element?.bounds ?: Rect(0, 0, g.screenWidth, g.screenHeight)
        val cx = area.exactCenterX(); val cy = area.exactCenterY()
        val span = (amount.coerceIn(0.1, 0.9)).toFloat()
        val dy = area.height() * span / 2; val dx = area.width() * span / 2
        // Content moves opposite to the finger: to see what is below, drag up.
        return when (direction) {
            "down" -> swipe(cx, cy + dy, cx, cy - dy)
            "up" -> swipe(cx, cy - dy, cx, cy + dy)
            "left" -> swipe(cx - dx, cy, cx + dx, cy)
            else -> swipe(cx + dx, cy, cx - dx, cy)
        }
    }

    fun element(id: Int): ScreenReader.Element? = reader.elements[id]

    /** Taps an element from the last screen read, through its click action when it has one. */
    fun tapElement(e: ScreenReader.Element, long: Boolean): Boolean {
        overlay.pointAt(e.bounds.exactCenterX(), e.bounds.exactCenterY())
        var n: AccessibilityNodeInfo? = e.node
        // Text inside a button is often not clickable itself; climb to the clickable parent.
        var hops = 0
        while (n != null && hops < 4) {
            val ok = if (long) n.isLongClickable && n.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)
                     else n.isClickable && n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            if (ok) return true
            n = n.parent; hops++
        }
        return if (long) longPress(e.bounds.exactCenterX(), e.bounds.exactCenterY())
               else tap(e.bounds.exactCenterX(), e.bounds.exactCenterY())
    }

    fun highlight(e: ScreenReader.Element, label: String?) = overlay.highlight(RectF(e.bounds), label)

    // ----- Typing ------------------------------------------------------------

    sealed class TypeResult {
        object Ok : TypeResult()
        data class Failed(val why: String) : TypeResult()
    }

    fun typeText(text: String, target: ScreenReader.Element?, replace: Boolean): TypeResult {
        val node = target?.node ?: findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (node != null && node.isPassword)
            return TypeResult.Failed("That is a password field. Passwords are typed by the person, never by Wren.")
        if (node != null && node.isEditable) {
            if (!node.isFocused) node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val existing = if (replace || node.isShowingHintText) "" else node.text?.toString() ?: ""
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, existing + text)
            }
            if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                // Put the cursor at the end so the next typing continues from there.
                val end = (existing + text).length
                node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, Bundle().apply {
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, end)
                    putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, end)
                })
                return TypeResult.Ok
            }
        }
        // Fields drawn by games, browsers or custom editors: type through the keyboard connection.
        val ic = inputMethod?.currentInputConnection
        if (ic != null) {
            if (replace) {
                ic.performContextMenuAction(android.R.id.selectAll)
                ic.commitText("", 1, null)
            }
            ic.commitText(text, 1, null)
            return TypeResult.Ok
        }
        return TypeResult.Failed("No text field is focused. Tap the field first, then type.")
    }

    /** Presses a key or a system button. */
    fun pressKey(key: String): Boolean {
        return when (key.lowercase()) {
            "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
            "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
            "recents", "recent_apps", "app_switch" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            "notifications" -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            "quick_settings" -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            "power_dialog" -> performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
            "lock_screen" -> performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            "screenshot" -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            "dismiss_notifications" -> performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
            "enter", "search", "send", "done", "go" -> enter()
            "backspace", "delete" -> keyEvent(KeyEvent.KEYCODE_DEL)
            "tab" -> keyEvent(KeyEvent.KEYCODE_TAB)
            "space" -> withConnection { it.commitText(" ", 1, null) }
            "select_all" -> withConnection { it.performContextMenuAction(android.R.id.selectAll) }
            "copy" -> withConnection { it.performContextMenuAction(android.R.id.copy) }
            "paste" -> withConnection { it.performContextMenuAction(android.R.id.paste) }
            "cut" -> withConnection { it.performContextMenuAction(android.R.id.cut) }
            "dpad_up" -> keyEvent(KeyEvent.KEYCODE_DPAD_UP)
            "dpad_down" -> keyEvent(KeyEvent.KEYCODE_DPAD_DOWN)
            "dpad_left" -> keyEvent(KeyEvent.KEYCODE_DPAD_LEFT)
            "dpad_right" -> keyEvent(KeyEvent.KEYCODE_DPAD_RIGHT)
            else -> false
        }
    }

    private fun enter(): Boolean {
        val focused = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused != null && focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)) return true
        val ic = inputMethod?.currentInputConnection ?: return false
        val action = inputMethod?.currentInputEditorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_UNSPECIFIED
        if (action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) { ic.performEditorAction(action); return true }
        return keyEvent(KeyEvent.KEYCODE_ENTER)
    }

    /** Runs an edit through the keyboard connection; false when no field is focused. */
    private fun withConnection(block: (android.accessibilityservice.InputMethod.AccessibilityInputConnection) -> Unit): Boolean {
        val ic = inputMethod?.currentInputConnection ?: return false
        block(ic); return true
    }

    private fun keyEvent(code: Int): Boolean = withConnection {
        it.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        it.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    // ----- Apps and links ----------------------------------------------------

    data class App(val label: String, val pkg: String)

    fun installedApps(): List<App> {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(launcher, PackageManager.ResolveInfoFlags.of(0))
            .map { App(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.pkg != packageName }
            .distinctBy { it.pkg }
            .sortedBy { it.label.lowercase() }
    }

    /** Opens an app by its name or package. Returns the app it opened, or null. */
    fun openApp(name: String): App? {
        val apps = installedApps()
        val q = name.trim().lowercase()
        val match = apps.firstOrNull { it.pkg.lowercase() == q }
            ?: apps.firstOrNull { it.label.lowercase() == q }
            ?: apps.firstOrNull { it.label.lowercase().startsWith(q) }
            ?: apps.firstOrNull { it.label.lowercase().contains(q) }
            ?: return null
        val intent = packageManager.getLaunchIntentForPackage(match.pkg) ?: return null
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        return try { startActivity(intent); match } catch (e: Exception) { null }
    }

    fun openUrl(url: String): Boolean {
        val uri = Uri.parse(url)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http" && scheme != "geo" && scheme != "mailto" && scheme != "tel")
            return false
        val action = if (scheme == "tel") Intent.ACTION_DIAL else Intent.ACTION_VIEW // dial, never call
        return try {
            startActivity(Intent(action, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } catch (e: ActivityNotFoundException) { false }
    }

    /** Brings Wren's own screen back, for example when a session ends. */
    fun openWren() {
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }

    companion object {
        @Volatile var instance: ControlService? = null
            private set
    }
}

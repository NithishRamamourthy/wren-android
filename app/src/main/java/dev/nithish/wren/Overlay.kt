package dev.nithish.wren

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Everything Wren draws over other apps: the status pill with its Stop button,
 * the pointer that shows where it taps, highlights, and the Allow / Don't allow card.
 * Uses accessibility overlays, so no "draw over other apps" permission is needed.
 */
class Overlay(private val service: AccessibilityService) {
    private val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val main = Handler(Looper.getMainLooper())
    private val density = service.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    private var pill: LinearLayout? = null
    private var pillText: TextView? = null
    private var bars: VoiceBars? = null
    private var canvasLayer: MarkLayer? = null
    private var confirmView: View? = null
    private var hidden = false

    // ----- Pill -------------------------------------------------------------

    fun showPill(status: String) = main.post {
        if (pill == null) createPill()
        pillText?.text = status
        pill?.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
    }

    fun setListening(on: Boolean) = main.post { bars?.active = on }

    fun hidePill() = main.post {
        pill?.let { runCatching { wm.removeView(it) } }
        pill = null; pillText = null; bars = null
        clearMarks()
    }

    /** Shows a short closing message, then removes the pill. */
    fun finish(message: String) = main.post {
        if (pill == null) createPill()
        pillText?.text = message
        bars?.active = false
        main.postDelayed({ hidePill() }, 4000)
    }

    private fun createPill() {
        val p = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(Color.argb(235, 24, 22, 32))
                setStroke(dp(1), Color.argb(90, 255, 255, 255))
            }
            elevation = dp(8).toFloat()
        }
        val b = VoiceBars(service).apply { layoutParams = LinearLayout.LayoutParams(dp(26), dp(22)) }
        val t = TextView(service).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            maxLines = 2
            maxWidth = dp(220)
            setPadding(dp(10), 0, dp(10), 0)
            // Tap the pill to say a follow-up.
            setOnClickListener { Session.listen(service) }
        }
        val stop = Button(service).apply {
            text = service.getString(R.string.stop)
            setTextColor(Color.WHITE)
            isAllCaps = false
            textSize = 13f
            minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(Color.rgb(214, 64, 69)) }
            setOnClickListener { Session.stop("Stopped") }
        }
        p.addView(b); p.addView(t); p.addView(stop)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(36) }
        wm.addView(p, lp)
        pill = p; pillText = t; bars = b
    }

    /** Hides overlays so they don't appear in a screenshot. Call from a worker thread. */
    fun setHiddenBlocking(hide: Boolean) {
        val latch = CountDownLatch(1)
        main.post {
            hidden = hide
            val v = if (hide) View.INVISIBLE else View.VISIBLE
            pill?.visibility = v
            canvasLayer?.visibility = v
            confirmView?.visibility = v
            latch.countDown()
        }
        latch.await(1, TimeUnit.SECONDS)
        if (hide) Thread.sleep(80) // let the frame without overlays reach the screen
    }

    // ----- Pointer and highlights -------------------------------------------

    private fun ensureLayer(): MarkLayer {
        canvasLayer?.let { return it }
        val layer = MarkLayer(service)
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(layer, lp)
        canvasLayer = layer
        return layer
    }

    /** Shows a pointer ripple at a screen position (real pixels). */
    fun pointAt(x: Float, y: Float) = main.post {
        if (!hidden) ensureLayer().ripple(x, y)
    }

    /** Draws a labelled box around a screen rectangle (real pixels) for a few seconds. */
    fun highlight(rect: RectF, label: String?) = main.post {
        ensureLayer().addBox(rect, label)
        main.postDelayed({ canvasLayer?.removeBox(rect) }, 6000)
    }

    fun clearMarks() = main.post {
        canvasLayer?.let { runCatching { wm.removeView(it) } }
        canvasLayer = null
    }

    // ----- Confirmation card -------------------------------------------------

    /**
     * Asks the person before a risky step. Blocks the calling worker thread
     * until they answer, the session stops, or [timeoutSec] passes (counts as no).
     */
    fun confirm(title: String, detail: String, allowLabel: String, timeoutSec: Long = 90): Boolean {
        val latch = CountDownLatch(1)
        var allowed = false
        main.post {
            val card = LinearLayout(service).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(20), dp(18), dp(20), dp(14))
                background = GradientDrawable().apply {
                    cornerRadius = dp(22).toFloat(); setColor(Color.rgb(28, 26, 38))
                    setStroke(dp(1), Color.argb(110, 255, 255, 255))
                }
                elevation = dp(12).toFloat()
            }
            card.addView(TextView(service).apply {
                text = title; setTextColor(Color.WHITE); textSize = 17f; setTypeface(typeface, Typeface.BOLD)
            })
            card.addView(TextView(service).apply {
                text = detail; setTextColor(Color.rgb(210, 208, 222)); textSize = 14f
                setPadding(0, dp(8), 0, dp(14))
            })
            val row = LinearLayout(service).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
            fun button(label: String, color: Int, onTap: () -> Unit) = Button(service).apply {
                text = label; isAllCaps = false; setTextColor(Color.WHITE)
                background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(color) }
                setPadding(dp(18), dp(8), dp(18), dp(8))
                setOnClickListener { onTap() }
            }
            val done = {
                confirmView?.let { runCatching { wm.removeView(it) } }
                confirmView = null
                latch.countDown()
            }
            row.addView(button(service.getString(R.string.deny), Color.rgb(70, 68, 84)) { allowed = false; done() })
            row.addView(View(service), LinearLayout.LayoutParams(dp(10), 1))
            row.addView(button(allowLabel, Color.rgb(84, 92, 232)) { allowed = true; done() })
            card.addView(row)
            val holder = FrameLayout(service).apply { setPadding(dp(16), 0, dp(16), dp(28)); addView(card) }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.BOTTOM }
            wm.addView(holder, lp)
            confirmView = holder
            pendingDeny = { allowed = false; done() }
        }
        val answered = latch.await(timeoutSec, TimeUnit.SECONDS)
        if (!answered) main.post { pendingDeny?.invoke() }
        pendingDeny = null
        return answered && allowed
    }

    @Volatile private var pendingDeny: (() -> Unit)? = null

    /** Closes an open confirmation card as a "no", for example when the session stops. */
    fun cancelConfirm() = main.post { pendingDeny?.invoke() }

    fun removeAll() {
        cancelConfirm(); hidePill(); clearMarks()
    }
}

/** Full-screen, touch-through layer for the pointer ripple and highlight boxes. */
private class MarkLayer(context: Context) : View(context) {
    private val density = context.resources.displayMetrics.density
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4 * density; color = Color.rgb(110, 120, 255) }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(200, 110, 120, 255) }
    private val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3 * density; color = Color.rgb(255, 196, 61) }
    private val labelBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 196, 61) }
    private val labelText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 14 * density; typeface = Typeface.DEFAULT_BOLD }
    private var rx = -1f; private var ry = -1f; private var progress = 1f
    private val boxes = LinkedHashMap<RectF, String?>()

    fun ripple(x: Float, y: Float) {
        rx = x; ry = y
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 650; interpolator = DecelerateInterpolator()
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    fun addBox(r: RectF, label: String?) { boxes[r] = label; invalidate() }
    fun removeBox(r: RectF) { boxes.remove(r); invalidate() }

    override fun onDraw(c: Canvas) {
        for ((r, label) in boxes) {
            c.drawRoundRect(r, 10 * density, 10 * density, boxPaint)
            if (!label.isNullOrBlank()) {
                val w = labelText.measureText(label) + 16 * density
                val top = (r.top - 26 * density).coerceAtLeast(0f)
                c.drawRoundRect(RectF(r.left, top, r.left + w, top + 24 * density), 8 * density, 8 * density, labelBg)
                c.drawText(label, r.left + 8 * density, top + 17 * density, labelText)
            }
        }
        if (rx >= 0 && progress < 1f) {
            ring.alpha = ((1f - progress) * 255).toInt()
            c.drawCircle(rx, ry, (10 + 30 * progress) * density, ring)
            dot.alpha = ((1f - progress) * 200).toInt()
            c.drawCircle(rx, ry, 9 * density, dot)
        }
    }
}

/** Five bars that move while Wren is listening. */
class VoiceBars(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(140, 150, 255) }
    private var phase = 0f
    var level = 0f
    var active = false
        set(v) { field = v; invalidate() }

    override fun onDraw(c: Canvas) {
        val n = 5
        val gap = width / (n * 2f)
        for (i in 0 until n) {
            val amp = if (active) (0.35f + 0.65f * Math.abs(Math.sin((phase + i * 0.7f).toDouble())).toFloat() * (0.5f + level))
                      else 0.25f
            val h = (height * amp.coerceIn(0.15f, 1f))
            val x = gap / 2 + i * gap * 2
            c.drawRoundRect(RectF(x, (height - h) / 2, x + gap, (height + h) / 2), gap / 2, gap / 2, paint)
        }
        if (active) { phase += 0.25f; postInvalidateOnAnimation() }
    }
}

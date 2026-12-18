package dev.nithish.wren

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

/**
 * Turns the accessibility tree of the windows on screen into a compact text
 * outline that Claude can read, numbering every element worth acting on.
 * Coordinates are in "view space": the screen scaled so its long edge is
 * [Geometry.LONG_EDGE] pixels, the same space the screenshots use.
 */
class ScreenReader(private val service: AccessibilityService) {

    class Element(val id: Int, val node: AccessibilityNodeInfo, val bounds: Rect)

    /** Elements from the most recent read, by number. */
    @Volatile var elements: Map<Int, Element> = emptyMap()
        private set

    fun read(geometry: Geometry): String {
        val out = StringBuilder()
        val found = HashMap<Int, Element>()
        var next = 1
        val windows = try { service.windows } catch (e: Exception) { emptyList<AccessibilityWindowInfo>() }
        val focusedPkg = service.rootInActiveWindow?.packageName?.toString()
        out.append("Screen ").append(geometry.viewWidth).append('x').append(geometry.viewHeight)
            .append(", foreground app: ").append(focusedPkg ?: "unknown").append('\n')
        val ordered = windows.sortedByDescending { it.layer }
        for (w in ordered) {
            val root = w.root ?: continue
            val pkg = root.packageName?.toString() ?: ""
            if (pkg == service.packageName) continue // never read our own overlay
            out.append("\n# Window: ").append(windowType(w.type))
            w.title?.let { out.append(" \"").append(it).append('"') }
            if (w.isActive) out.append(" (active)")
            out.append(" app=").append(pkg).append('\n')
            next = walk(root, 0, geometry, out, found, next)
            if (out.length > MAX_CHARS) { out.append("…(screen text cut short)\n"); break }
        }
        elements = found
        return out.toString()
    }

    private fun walk(n: AccessibilityNodeInfo, depth: Int, g: Geometry, out: StringBuilder,
                     found: HashMap<Int, Element>, start: Int): Int {
        var next = start
        if (!n.isVisibleToUser) return next
        val r = Rect(); n.getBoundsInScreen(r)
        if (r.width() <= 0 || r.height() <= 0) return next
        val text = label(n)
        val actionable = n.isClickable || n.isLongClickable || n.isEditable || n.isCheckable ||
            n.isScrollable || n.isFocusable && text.isNotEmpty()
        if (actionable || text.isNotEmpty()) {
            val id = next++
            found[id] = Element(id, n, r)
            out.append("  ".repeat(depth.coerceAtMost(12)))
            out.append('[').append(id).append("] ").append(kind(n))
            if (text.isNotEmpty()) out.append(" \"").append(text).append('"')
            val c = g.toView(r.exactCenterX(), r.exactCenterY())
            out.append(" @").append(c.first).append(',').append(c.second)
            val flags = ArrayList<String>()
            if (n.isClickable) flags += "tap"
            if (n.isLongClickable) flags += "long-press"
            if (n.isEditable) flags += "editable"
            if (n.isPassword) flags += "password"
            if (n.isScrollable) flags += "scrollable"
            if (n.isCheckable) flags += if (n.isChecked) "checked" else "unchecked"
            if (n.isSelected) flags += "selected"
            if (n.isFocused) flags += "focused"
            if (!n.isEnabled) flags += "disabled"
            if (flags.isNotEmpty()) out.append(" {").append(flags.joinToString(" ")).append('}')
            out.append('\n')
        }
        for (i in 0 until n.childCount) {
            val child = n.getChild(i) ?: continue
            next = walk(child, depth + 1, g, out, found, next)
            if (out.length > MAX_CHARS) break
        }
        return next
    }

    private fun label(n: AccessibilityNodeInfo): String {
        val parts = LinkedHashSet<String>()
        if (n.isPassword) {
            parts += "(password field)"
        } else {
            n.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += it }
        }
        n.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += it }
        n.hintText?.toString()?.trim()?.takeIf { it.isNotEmpty() && n.text.isNullOrEmpty() }?.let { parts += "hint: $it" }
        n.stateDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += it }
        return parts.joinToString(" | ").replace('\n', ' ').take(160)
    }

    private fun kind(n: AccessibilityNodeInfo): String {
        val cls = n.className?.toString()?.substringAfterLast('.') ?: "View"
        return when {
            n.isEditable -> "TextField"
            cls.contains("Button") -> "Button"
            cls.contains("Switch") -> "Switch"
            cls.contains("CheckBox") -> "CheckBox"
            cls.contains("Image") -> if (n.isClickable) "ImageButton" else "Image"
            cls.contains("TextView") -> if (n.isClickable) "Link" else "Text"
            cls.contains("RecyclerView") || cls.contains("ListView") || cls.contains("ScrollView") -> "List"
            else -> cls
        }
    }

    private fun windowType(t: Int) = when (t) {
        AccessibilityWindowInfo.TYPE_APPLICATION -> "app"
        AccessibilityWindowInfo.TYPE_INPUT_METHOD -> "keyboard"
        AccessibilityWindowInfo.TYPE_SYSTEM -> "system"
        AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER -> "divider"
        else -> "other"
    }

    companion object {
        const val MAX_CHARS = 24_000
    }
}

/** Maps between real screen pixels and the scaled "view space" Claude sees. */
class Geometry(val screenWidth: Int, val screenHeight: Int) {
    val scale: Double = LONG_EDGE.toDouble() / maxOf(screenWidth, screenHeight)
    val viewWidth: Int = Math.round(screenWidth * scale).toInt()
    val viewHeight: Int = Math.round(screenHeight * scale).toInt()

    fun toView(x: Float, y: Float): Pair<Int, Int> =
        Pair(Math.round(x * scale).toInt(), Math.round(y * scale).toInt())

    fun toScreenX(x: Number): Float = (x.toDouble().coerceIn(0.0, viewWidth - 1.0) / scale).toFloat()
    fun toScreenY(y: Number): Float = (y.toDouble().coerceIn(0.0, viewHeight - 1.0) / scale).toFloat()

    companion object {
        /** Keeps a phone screenshot near 1,000 image tokens, inside every model's limits. */
        const val LONG_EDGE = 1260
    }
}

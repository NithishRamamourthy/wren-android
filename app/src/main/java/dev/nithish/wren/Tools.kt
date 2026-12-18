package dev.nithish.wren

import com.anthropic.core.JsonValue
import com.anthropic.models.beta.messages.BetaTool

/** The tools Claude can call to use the phone. Coordinates are in view space. */
object Tools {

    private fun prop(type: String, description: String, extra: Map<String, Any> = emptyMap()): JsonValue =
        JsonValue.from(mapOf("type" to type, "description" to description) + extra)

    private fun tool(name: String, description: String, props: Map<String, JsonValue>, required: List<String> = emptyList()): BetaTool {
        val properties = BetaTool.InputSchema.Properties.builder()
        props.forEach { (k, v) -> properties.putAdditionalProperty(k, v) }
        return BetaTool.builder()
            .name(name)
            .description(description)
            .inputSchema(
                BetaTool.InputSchema.builder()
                    .properties(properties.build())
                    .required(required)
                    .build()
            )
            .build()
    }

    private val element = prop("integer", "Number of an element from the latest screen outline, like 12 for [12]. Prefer this over x and y.")
    private val x = prop("integer", "Horizontal position in screenshot pixels, used when no element number fits.")
    private val y = prop("integer", "Vertical position in screenshot pixels.")

    val all: List<BetaTool> = listOf(
        tool("look", "Get a fresh view of the screen: the numbered outline of what is on it, and a screenshot when screenshots are on. Every action already returns a fresh view, so call this only after waiting or when you are unsure.", emptyMap()),
        tool("tap", "Tap an element or a point on the screen.", mapOf("element" to element, "x" to x, "y" to y)),
        tool("long_press", "Touch and hold an element or a point, for menus, selecting text or dragging icons.", mapOf("element" to element, "x" to x, "y" to y)),
        tool("double_tap", "Double-tap an element or a point, for example to zoom a photo or map.", mapOf("element" to element, "x" to x, "y" to y)),
        tool("swipe", "Drag a finger in a straight line from one point to another. Use for sliders, drag and drop, dismissing cards or carousels. For lists, use scroll.",
            mapOf(
                "from_x" to prop("integer", "Start x."), "from_y" to prop("integer", "Start y."),
                "to_x" to prop("integer", "End x."), "to_y" to prop("integer", "End y."),
                "duration_ms" to prop("integer", "How long the drag lasts, 80 to 4000. Longer drags move more precisely; default 350."),
            ), listOf("from_x", "from_y", "to_x", "to_y")),
        tool("scroll", "Scroll the screen or one list to reveal more. 'down' shows what is further down the page.",
            mapOf(
                "direction" to prop("string", "Which way to move the view.", mapOf("enum" to listOf("up", "down", "left", "right"))),
                "element" to prop("integer", "A scrollable list to scroll. Leave out to scroll the whole screen."),
                "amount" to prop("number", "How far, as a share of the list's height, 0.1 to 0.9. Default 0.6."),
            ), listOf("direction")),
        tool("type_text", "Type text into a text field. Targets the given field, or the focused field if none is given. Never use this for passwords, card numbers or one-time codes.",
            mapOf(
                "text" to prop("string", "The text to type."),
                "element" to prop("integer", "The text field to type into."),
                "replace" to prop("boolean", "True to replace what is already in the field instead of adding to it."),
                "press_enter" to prop("boolean", "True to press Enter (search, send on keyboards that use Enter, go) after typing. Sending a message still needs ask_permission first."),
            ), listOf("text")),
        tool("press_key", "Press a system button or a keyboard key.",
            mapOf("key" to prop("string", "The key.", mapOf("enum" to listOf(
                "back", "home", "recents", "notifications", "quick_settings", "dismiss_notifications",
                "enter", "backspace", "tab", "space", "select_all", "copy", "paste", "cut",
                "dpad_up", "dpad_down", "dpad_left", "dpad_right", "screenshot", "lock_screen")))),
            listOf("key")),
        tool("open_app", "Open an installed app by its name, such as 'Gmail' or 'Spotify'.",
            mapOf("name" to prop("string", "App name as shown on the home screen, or its package name.")), listOf("name")),
        tool("list_apps", "List the apps installed on this phone, by name.", emptyMap()),
        tool("open_link", "Open a web address (https), a map location (geo:), an email draft (mailto:) or a phone number in the dialer (tel:, which only dials, never calls).",
            mapOf("url" to prop("string", "The address to open.")), listOf("url")),
        tool("wait", "Wait for something to load, then look at the screen again.",
            mapOf("seconds" to prop("number", "Seconds to wait, 0.5 to 10.")), listOf("seconds")),
        tool("point_to", "Show the person where something is by drawing a labelled box around it, without tapping it. Use when they ask where something is or how to do something themselves.",
            mapOf("element" to element, "x" to x, "y" to y, "label" to prop("string", "A short label to show beside the box."))),
        tool("ask_permission", "Ask the person to approve one step before you take it. Required before anything that sends, posts, shares, buys, pays, books, deletes, calls, changes an account or setting that matters, or accepts terms. Describe exactly what will happen. Returns allowed or declined.",
            mapOf(
                "action" to prop("string", "The step, as a short button label, like 'Send message' or 'Delete 3 photos'."),
                "details" to prop("string", "One or two sentences saying exactly what will happen: who it goes to, what it says, what it costs."),
            ), listOf("action", "details")),
        tool("say", "Tell the person something while you keep working, such as a short progress note. The final answer goes in your last message, not here.",
            mapOf("text" to prop("string", "What to say, one short sentence.")), listOf("text")),
    )
}

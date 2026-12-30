package dev.nithish.wren;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * What the user does while they teach a routine (Teach), as a routine's steps (Routines). It never gets what was typed:
 * only that something was, and in which field, which becomes a blank. Plain Java: tools/teach-test.sh runs it on a
 * computer. One thread at a time.
 */
final class TeachSteps {
    /** A routine's most steps. */
    static final int MAX = 60;
    /** A step looks this far for something the user scrolled to. */
    private static final int LOOK = 25;

    private final List<JSONObject> steps = new ArrayList<>();
    /** What was left out, for the user: SECRET, or an app's name. */
    final Set<String> leftOut = new LinkedHashSet<>();
    static final String SECRET = "";
    /** Scrolls since the last step, one way (down, up): the next thing touched says how far they were meant to go. */
    private String way = "", wayApp = "";
    private int scrolls;
    /** The last step was a tap into a text field: typing in it says that too. */
    private boolean field;

    int size() {
        return steps.size();
    }

    boolean full() {
        return steps.size() >= MAX;
    }

    private void add(JSONObject st) {
        if (!full()) steps.add(st);
    }

    private JSONObject last() {
        return steps.isEmpty() ? null : steps.get(steps.size() - 1);
    }

    /** The user opened this app (not by something they tapped in another one). */
    void open(String pkg) throws JSONException {
        scrolls = 0;
        field = false;
        JSONObject l = last();
        if (l != null && "open_app".equals(l.optString("action"))) steps.remove(steps.size() - 1); // (only passed through)
        l = last();
        // (home and back into the same app, with nothing done elsewhere, is still a step: it may have been left on purpose)
        add(new JSONObject().put("action", "open_app").put("app", pkg));
    }

    /** A tap or a long press, as ScreenTools describes it. inField: into a text field. */
    void touch(JSONObject st, boolean inField) throws JSONException {
        String text = st.optString("text");
        if (scrolls > 0) {
            if (!text.isEmpty() && !key(text)) add(new JSONObject().put("action", "find").put("text", text).put("direction", way)
                    .put("max_scrolls", LOOK).put("app", wayApp));
            else scrolled();
        }
        scrolls = 0;
        field = inField;
        keys = key(text) ? keys + 1 : 0;
        if (keys == KEYS) for (int i = 1; i < KEYS; i++) steps.remove(steps.size() - 1);
        if (keys >= KEYS) leftOut.add(SECRET);
        else add(st);
    }

    /** This many one-letter or one-digit buttons in a row are typing: a PIN pad, a phone number, an app's own keyboard. */
    private static final int KEYS = 3;
    private int keys;

    private static boolean key(String text) {
        return text.length() == 1 && Character.isLetterOrDigit(text.charAt(0));
    }

    /** The scrolls as they were, where nothing says what they were for. */
    private void scrolled() throws JSONException {
        for (int i = 0; i < Math.min(scrolls, LOOK); i++)
            add(new JSONObject().put("action", "scroll").put("direction", way).put("app", wayApp));
        scrolls = 0;
    }

    void scroll(String direction, String app) throws JSONException {
        if (scrolls > 0 && !(way.equals(direction) && wayApp.equals(app))) scrolls = 0; // (there and back again)
        way = direction;
        wayApp = app;
        scrolls++;
        field = false;
    }

    void swipe(JSONObject st) throws JSONException {
        scrolled();
        add(st);
        field = false;
    }

    void back() throws JSONException {
        scrolls = 0;
        field = false;
        if (!steps.isEmpty()) add(new JSONObject().put("action", "press").put("button", "back"));
    }

    /** Something was typed in a field with this name (null: it has none, so the step types where the last tap went). */
    void typed(String target, String app) throws JSONException {
        JSONObject l = last();
        if (l == null) return;
        if ("type".equals(l.optString("action")) && l.optString("target").equals(target == null ? "" : target)
                && l.optString("app").equals(app)) return; // (the next letter)
        if (field && target != null && app.equals(l.optString("app"))) steps.remove(steps.size() - 1);
        field = false;
        scrolls = 0;
        JSONObject st = new JSONObject().put("action", "type").put("text", "{" + blank(target) + "}").put("app", app);
        if (target != null) st.put("target", target);
        add(st);
    }

    /** A blank's name from the field's: what Routines takes for one, and not one that is there already. */
    private String blank(String field) {
        String name = blankName(field);
        Set<String> there = new LinkedHashSet<>();
        for (JSONObject st : steps) if ("type".equals(st.optString("action"))) there.add(st.optString("text"));
        String base = name;
        for (int i = 2; there.contains("{" + name + "}"); i++) name = base.substring(0, Math.min(base.length(), 26)).trim() + " " + i;
        return name;
    }

    static String blankName(String from) {
        String s = from == null ? "" : from.replaceAll("[^A-Za-z0-9 _-]+", " ").replaceAll(" +", " ").trim().toLowerCase(Locale.ROOT);
        if (s.length() > 30) s = s.substring(0, 30).trim();
        return s.isEmpty() ? "text" : s;
    }

    /** The steps for the user to check: a routine's, with nothing left hanging. */
    JSONArray done() throws JSONException {
        scrolled();
        // (an app opened last, with nothing done in it, is where they went to stop)
        while (steps.size() > 1 && "open_app".equals(last().optString("action"))) steps.remove(steps.size() - 1);
        JSONArray out = new JSONArray();
        for (JSONObject st : steps) out.put(st);
        return out;
    }

    /**
     * The text this step types or looks for is asked for at each run (which chat, which song): Routines' "ask". The step that
     * scrolls to it goes with it.
     */
    static void ask(JSONArray steps, int i, String name) throws JSONException {
        JSONObject st = steps.getJSONObject(i), before = i > 0 ? steps.getJSONObject(i - 1) : null;
        if (before != null && "find".equals(before.optString("action")) && before.optString("text").equals(st.optString("text")))
            before.put("ask", name).put("text", "{" + name + "}");
        st.put("text", "{" + name + "}");
        if ("type".equals(st.optString("action"))) return;
        st.put("ask", name);
        st.remove("nth");
        st.remove("of");
        st.remove("at");
    }

    /** Takes a step out, and the one that only scrolled to what it touched. The first one stays: a routine starts there. */
    static void remove(JSONArray steps, int i) throws JSONException {
        JSONObject st = steps.getJSONObject(i), before = i > 1 ? steps.getJSONObject(i - 1) : null;
        steps.remove(i);
        if (before != null && "find".equals(before.optString("action")) && !st.optString("text").isEmpty()
                && before.optString("text").equals(st.optString("text"))) steps.remove(i - 1);
    }

    /**
     * Password managers, sign-in codes, and banks that the word "bank" isn't in: what is done there is never noted (beside
     * Guard.moneyApp, which knows money apps by their names). An app this doesn't know has its password fields left out
     * all the same.
     */
    private static final Pattern PRIVATE = Pattern.compile("(?i)(bitwarden|1password|onepassword|lastpass|dashlane|keepass|nordpass"
            + "|proton\\.?pass|enpass|keeper|roboform|samsungpass|password|authenticator|authy|\\.mfa|okta|\\bduo\\b|duosecurity"
            + "|money|\\banz\\b|\\.nab\\b|\\bnab\\b|westpac|ingdirect|netbank|commsec|transferwise|\\bwise\\b|revolut|monzo|\\bn26\\b|starling"
            + "|klarna|coinbase|binance|kraken|robinhood|stake|etoro|mygov|medicare)");

    static boolean isPrivate(String pkg, CharSequence label) {
        return pkg == null || PRIVATE.matcher(pkg).find() || label != null && PRIVATE.matcher(label).find();
    }
}

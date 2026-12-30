package dev.nithish.wren;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Teach a routine by doing it: Settings → Routines → Teach a routine. From the user's Start until their Stop (or the phone
 * locks, an agent needs the screen, ten minutes or a routine's most steps are up), Wren notes what they do as a routine's
 * steps, and shows so in a pill that stays on the screen. They check, trim and name the steps before anything is saved
 * (TeachActivity).
 *
 * Android tells an accessibility service of taps only in apps built the older way; many of today's say nothing when a
 * finger touches them. So while this runs a clear window takes each touch, looks up what is under it, as it is before the
 * touch changes it, and then passes the touch on. A tap comes through a moment later than usual, and a scroll moves once
 * the finger has lifted. The keyboard, the status and navigation bars, the home screen and the apps in closed() get their
 * touches straight away, and nothing of them is noted.
 *
 * Never what is typed: only that something was, in which field (TeachSteps.typed). Nothing at all in password, code and
 * card fields. Everything is in memory until the user saves it, and outside a recording Wren gets none of these events.
 * Main thread, but for the worker, which has the steps.
 */
final class Teach {
    private static final long LONGEST_MS = 10 * 60_000L, TICK_MS = 1000;
    /** An app that comes to the front this soon after a touch was opened by it. */
    private static final long BY_TOUCH_MS = 4000;

    private static Teach now;
    /** The last recording, until it is saved or thrown away: {"steps": […], "left": […]}. */
    static JSONObject result;

    private final ScreenService svc;
    private final WindowManager wm;
    private final TeachSteps steps = new TeachSteps();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Set<String> homes = new HashSet<>();
    private final long began = SystemClock.uptimeMillis();
    private View glass;
    private WindowManager.LayoutParams glassAt, pillAt;
    private LinearLayout pill;
    private TextView count, said;
    /** The app in front, and whether its touches are noted. */
    private String front;
    private boolean noting;
    /** From Home, Recents or a private app: the next app was opened by the user, not by a step. */
    private boolean fromHome = true;
    private int keyboardTop;
    private volatile long touchedAt;
    /** A touch is being passed on: the glass lets it through. */
    private boolean passing;
    private volatile boolean ended;

    private Teach(ScreenService svc) {
        this.svc = svc;
        wm = svc.getSystemService(WindowManager.class);
        for (ResolveInfo r : svc.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0))
            if (!"com.android.settings".equals(r.activityInfo.packageName)) homes.add(r.activityInfo.packageName);
    }

    static boolean on() {
        return now != null;
    }

    /** Starts at the home screen. 0: it runs; else the text that says why not. */
    static int start() {
        ScreenService svc = ScreenService.get();
        if (svc == null) return R.string.routines_need_access;
        if (now != null) return 0;
        if (svc.controlActive() || Routines.RUNNING.get() != null || ScreenHost.get().runsActive()) return R.string.teach_busy;
        AccessibilityManager am = svc.getSystemService(AccessibilityManager.class);
        if (am.isTouchExplorationEnabled()) return R.string.teach_talkback;
        Teach t = new Teach(svc);
        try {
            t.show();
        } catch (RuntimeException e) { // (Android refuses the windows)
            android.util.Log.w("Wren", "teach", e);
            t.remove();
            return R.string.teach_failed;
        }
        result = null;
        now = t;
        svc.teachEvents(true);
        svc.passThrough(true); // (the bubble is out of the way: it isn't part of any routine)
        svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME);
        svc.main.postDelayed(t.tick, TICK_MS);
        return 0;
    }

    /** What is done in this app is never noted, nor its touches held. */
    static boolean closed(Context c, String pkg) {
        return Guard.moneyApp(c, pkg) || TeachSteps.isPrivate(pkg, label(c, pkg));
    }

    private static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
        } catch (Exception e) {
            return pkg;
        }
    }

    // ------------------------------------------------------------------ what the service tells it

    /** The app in front, asked at each change of the windows; keyboard: where it starts, 0 without one. */
    static void screen(CharSequence pkg, int keyboard) {
        if (now != null) now.look(pkg == null ? null : pkg.toString(), keyboard);
    }

    private void look(String pkg, int keyboard) {
        keyboardTop = keyboard;
        if (pkg != null && !pkg.equals(front)) {
            front = pkg;
            boolean home = homes.contains(pkg), ours = Ids.ours(pkg), shut = !home && !ours && closed(svc, pkg);
            noting = !home && !ours && !shut;
            if (shut) {
                String name = label(svc, pkg);
                worker.execute(() -> steps.leftOut.add(name));
                say(svc.getString(R.string.teach_not_here));
            }
            if (noting && svc.getPackageManager().getLaunchIntentForPackage(pkg) != null) {
                if (fromHome || SystemClock.uptimeMillis() - touchedAt > BY_TOUCH_MS) {
                    String name = label(svc, pkg);
                    note(() -> steps.open(pkg), svc.getString(R.string.routines_step_open, name));
                }
                fromHome = false;
            } else if (!noting) fromHome = true;
        }
        place();
    }

    /** One of the events it asked for (teachEvents), and only while it runs. */
    static void event(AccessibilityEvent e) {
        if (now != null) now.heard(e);
    }

    private void heard(AccessibilityEvent e) {
        String pkg = String.valueOf(e.getPackageName());
        AccessibilityNodeInfo n = e.getSource();
        if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_CLICKED) { // only the navigation bar's Back is listened for
            String id = n == null ? null : n.getViewIdResourceName();
            if ("com.android.systemui".equals(pkg) && id != null && id.endsWith(":id/back") && noting) back();
            return;
        }
        // typing: which field, never what (the event has the text: it isn't looked at)
        if (!noting || !pkg.equals(front) || e.getAddedCount() <= 0) return;
        if (e.isPassword() || n != null && ScreenTools.secret(n)) {
            worker.execute(() -> steps.leftOut.add(TeachSteps.SECRET));
            return;
        }
        if (n == null || !n.isEditable() || !n.isFocused()) return; // (the app filled it in itself)
        String field = ScreenTools.fieldName(n);
        note(() -> steps.typed(field, pkg), svc.getString(R.string.teach_typing));
    }

    private void back() {
        touchedAt = SystemClock.uptimeMillis();
        note(steps::back, svc.getString(R.string.routines_step_back));
    }

    /** The phone locks, or the service goes. */
    static void end() {
        if (now != null) now.finish();
    }

    // ------------------------------------------------------------------ touches

    private interface Step {
        void run() throws JSONException;
    }

    /** Adds to the steps, in the order things happened, and says so in the pill. */
    private void note(Step s, String line) {
        worker.execute(() -> noteNow(s, line));
    }

    private void noteNow(Step s, String line) {
        try {
            s.run();
        } catch (JSONException impossible) {
            return;
        }
        int n = steps.size();
        boolean full = steps.full();
        svc.main.post(() -> {
            if (ended) return;
            count.setText(svc.getString(R.string.teach_count, n));
            say(line);
            if (full) finish();
        });
    }

    private void say(String line) {
        if (said != null) said.setText(line);
    }

    private final float[][] path = new float[400][];
    private int points;
    private long downAt;
    private boolean twoFingers;

    @SuppressLint("ClickableViewAccessibility")
    private boolean onTouch(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                points = 0;
                twoFingers = false;
                downAt = e.getEventTime();
                point(e);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                twoFingers = true;
                break;
            case MotionEvent.ACTION_MOVE:
                point(e);
                break;
            case MotionEvent.ACTION_CANCEL: { // the system took it: a swipe in from the side is Back
                if (points == 0) break;
                int edge = Ui.dp(svc, 48), w = wm.getCurrentWindowMetrics().getBounds().width();
                float x = path[0][0];
                if ((x < edge || x > w - edge) && noting) back();
                points = 0;
                break;
            }
            case MotionEvent.ACTION_UP: {
                point(e);
                if (twoFingers) {
                    say(svc.getString(R.string.teach_two_fingers));
                    break;
                }
                final float[][] way = java.util.Arrays.copyOf(path, points);
                final long ms = e.getEventTime() - downAt;
                final String app = front;
                worker.execute(() -> touched(way, ms, app));
                break;
            }
            default:
        }
        return true;
    }

    private void point(MotionEvent e) {
        float[] p = {e.getRawX(), e.getRawY()};
        if (points < path.length) path[points++] = p;
        else path[points - 1] = p; // (a long doodle: its end counts)
    }

    /** The user's finger has lifted (worker): what it touched, then the touch goes on, then the step counts. */
    private void touched(float[][] way, long ms, String app) {
        try {
            float x = way[0][0], y = way[0][1], dx = way[way.length - 1][0] - x, dy = way[way.length - 1][1] - y;
            float far = 0;
            for (float[] p : way) far = Math.max(far, (float) Math.hypot(p[0] - x, p[1] - y));
            final boolean tap = far < ViewConfiguration.get(svc).getScaledTouchSlop() * 2, hold = tap && ms >= ViewConfiguration.getLongPressTimeout();
            final boolean[] field = {false};
            JSONObject on = svc.tools().taught((int) x, (int) y, hold, steps.leftOut, field);
            final JSONObject st = tap || on == null ? on : new JSONObject().put("action", "swipe").put("x1", (int) x).put("y1", (int) y).put("x2", (int) (x + dx))
                    .put("y2", (int) (y + dy)).put("duration_ms", Math.max(100, Math.min(ms, 1500))).put("app", app);
            touchedAt = SystemClock.uptimeMillis();
            if (!pass(way, tap, tap ? hold ? Math.max(ms, ViewConfiguration.getLongPressTimeout() + 150L) : 60 : Math.max(100, ms))) {
                svc.main.post(() -> say(svc.getString(R.string.teach_again)));
                return; // (nothing happened in the app, so there is no step)
            }
            touchedAt = SystemClock.uptimeMillis();
            if (st == null) return;
            if (tap) noteNow(() -> steps.touch(st, field[0]), RoutinesActivity.describe(svc, st, false));
            else if (Math.abs(dy) >= Math.abs(dx)) noteNow(() -> steps.scroll(dy < 0 ? "down" : "up", app), svc.getString(R.string.routines_step_scroll));
            else noteNow(() -> steps.swipe(st), svc.getString(R.string.routines_step_swipe));
        } catch (JSONException | RuntimeException e) { // (a window that went while it was read)
            android.util.Log.w("Wren", "teach", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** The same touch again, for the app under the glass. A touch of the user's in between ends it: tried twice. */
    private boolean pass(float[][] way, boolean tap, long ms) throws InterruptedException {
        Path p = new Path();
        p.moveTo(Math.max(0, way[0][0]), Math.max(0, way[0][1]));
        if (!tap) for (int i = 1; i < way.length; i++) p.lineTo(Math.max(0, way[i][0]), Math.max(0, way[i][1]));
        final GestureDescription g = new GestureDescription.Builder()
                .addStroke(new GestureDescription.StrokeDescription(p, 0, Math.min(ms, 10_000))).build();
        passing(true);
        try {
            for (int go = 0; go < 2 && !ended; go++) {
                final CountDownLatch done = new CountDownLatch(1);
                final boolean[] ok = {false};
                boolean sent = svc.dispatchGesture(g, new AccessibilityService.GestureResultCallback() {
                    @Override
                    public void onCompleted(GestureDescription d) {
                        ok[0] = true;
                        done.countDown();
                    }

                    @Override
                    public void onCancelled(GestureDescription d) {
                        done.countDown();
                    }
                }, svc.main);
                if (sent && done.await(ms + 3000, TimeUnit.MILLISECONDS) && ok[0]) return true;
                Thread.sleep(150);
            }
            return false;
        } finally {
            passing(false);
        }
    }

    private void passing(boolean on) throws InterruptedException {
        final CountDownLatch done = new CountDownLatch(1);
        svc.main.post(() -> {
            passing = on;
            place();
            done.countDown();
        });
        done.await(1, TimeUnit.SECONDS);
        if (on) Thread.sleep(80); // (until the window's change has reached the touches)
    }

    // ------------------------------------------------------------------ the glass and the pill

    @SuppressLint("ClickableViewAccessibility")
    private void show() {
        glass = new View(svc);
        glass.setOnTouchListener((v, e) -> onTouch(e));
        glass.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        glassAt = params(WindowManager.LayoutParams.MATCH_PARENT, 1);
        glassAt.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        wm.addView(glass, glassAt);

        pill = Ui.row(svc);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPaddingRelative(Ui.dp(svc, 14), Ui.dp(svc, 6), Ui.dp(svc, 6), Ui.dp(svc, 6));
        pill.setBackground(Ui.outlined(svc, Ui.CARD, 26, Ui.OUTLINE, 1));
        pill.addView(Ui.dot(svc, Ui.ERR, 10));
        LinearLayout texts = Ui.column(svc);
        texts.setPaddingRelative(Ui.dp(svc, 10), 0, Ui.dp(svc, 10), 0);
        count = Ui.title(svc, svc.getString(R.string.teach_count, 0), 14);
        said = Ui.single(Ui.text(svc, svc.getString(R.string.teach_open_app), 12, Ui.MUTED));
        said.setMaxWidth(Ui.dp(svc, 190));
        texts.addView(count);
        texts.addView(said);
        pill.addView(texts);
        Button stop = Ui.button(svc, svc.getString(R.string.wren_stop), true);
        stop.setOnClickListener(v -> finish());
        pill.addView(stop, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(svc, 40)));
        pillAt = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT);
        pillAt.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        pillAt.y = bars().top + Ui.dp(svc, 8);
        texts.setOnTouchListener(new View.OnTouchListener() { // (up and down, off what it covers)
            private float from;
            private int at;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    from = e.getRawY();
                    at = pillAt.y;
                } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    int most = wm.getCurrentWindowMetrics().getBounds().height() - bars().bottom - pill.getHeight();
                    pillAt.y = Math.max(bars().top, Math.min(most, at + Math.round(e.getRawY() - from)));
                    wm.updateViewLayout(pill, pillAt);
                }
                return true;
            }
        });
        pillAt.setTitle("Wren recording"); // (tools/smoke_teach.sh looks for it)
        wm.addView(pill, pillAt);
    }

    private static WindowManager.LayoutParams params(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        return p;
    }

    /** The status and navigation bars: their touches are the system's. */
    private Insets bars() {
        WindowMetrics m = wm.getCurrentWindowMetrics();
        return m.getWindowInsets().getInsetsIgnoringVisibility(WindowInsets.Type.systemBars());
    }

    /** The glass lies over the app, down to the keyboard when there is one, and takes touches only where they are noted. */
    private void place() {
        if (ended || glass == null) return;
        Insets bars = bars();
        Rect all = wm.getCurrentWindowMetrics().getBounds();
        int bottom = keyboardTop > bars.top ? Math.min(keyboardTop, all.height() - bars.bottom) : all.height() - bars.bottom;
        int flags = noting && !passing ? glassAt.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                : glassAt.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        int h = Math.max(1, bottom - bars.top);
        if (glassAt.y == bars.top && glassAt.height == h && glassAt.flags == flags) return;
        glassAt.y = bars.top;
        glassAt.height = h;
        glassAt.flags = flags;
        wm.updateViewLayout(glass, glassAt);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (ended) return;
            // (an agent that starts now needs the screen, and its cards have to be seen)
            if (svc.controlActive() || Routines.RUNNING.get() != null || ScreenHost.get().cardWaiting(null)) finish(false);
            else if (SystemClock.uptimeMillis() - began > LONGEST_MS) finish();
            else svc.main.postDelayed(this, TICK_MS);
        }
    };

    private void remove() {
        for (View v : new View[]{glass, pill}) try {
            if (v != null) wm.removeViewImmediate(v);
        } catch (RuntimeException ignored) { // (never shown, or gone with the service)
        }
    }

    private void finish() {
        finish(true);
    }

    /** show: open the page to check it; not over an agent's work or card, where it waits in Settings → Routines. */
    private void finish(boolean show) {
        if (ended) return;
        ended = true;
        now = null;
        svc.main.removeCallbacks(tick);
        remove();
        svc.teachEvents(false);
        svc.passThrough(false);
        worker.execute(() -> { // (after the steps still on their way)
            JSONObject got;
            try {
                got = new JSONObject().put("steps", steps.done()).put("left", new JSONArray(steps.leftOut));
            } catch (JSONException impossible) {
                return;
            }
            svc.main.post(() -> {
                if (got.optJSONArray("steps").length() < 2) {
                    Toast.makeText(svc, R.string.teach_nothing, Toast.LENGTH_LONG).show();
                    return;
                }
                result = got;
                if (!show) Toast.makeText(svc, R.string.teach_waits, Toast.LENGTH_LONG).show();
                else svc.startActivity(new Intent(svc, TeachActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            });
        });
        worker.shutdown();
    }
}

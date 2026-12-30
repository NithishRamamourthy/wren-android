package dev.nithish.wren;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The speed check (Settings → Backup and about), off until the user switches it on: how long each part of their own
 * requests takes (SpeedRun, which says what is kept: times and counts, no words). The last few stay in memory until
 * Wren closes; nothing is written or sent. While it is off, each of these does nothing. Any thread.
 */
final class Speed {
    private static final int KEEP = 20;
    /** Words written down this recently are the message that is sent now. */
    private static final long JUST_HEARD_MS = 3000;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final Map<String, SpeedRun> going = new HashMap<>();
    private static final List<SpeedRun> done = new ArrayList<>();
    private static volatile boolean on;
    private static long heardAt, heardMs = -1;

    private Speed() {
    }

    static boolean on() {
        return on;
    }

    static synchronized void set(boolean v) {
        on = v;
        going.clear();
        if (v) done.clear();
        heardAt = 0;
    }

    static synchronized int count() {
        return done.size();
    }

    static synchronized String summary() {
        return SpeedRun.summary(done, BuildInfo.VERSION);
    }

    private static long now() {
        return SystemClock.elapsedRealtime();
    }

    // ------------------------------------------------------------------ hearing

    /** One listening, or null while the check is off. */
    static Ear ear() {
        return on ? new Ear() : null;
    }

    /** When the user was last heard in it: by the loudness, or by new words. */
    static final class Ear {
        private final EndOfSpeech level = new EndOfSpeech(0, now());
        private String words = "";

        void level(float v) {
            level.feed(v, now());
        }

        void words(String t) {
            if (t == null || t.equals(words)) return;
            words = t;
            level.words(now());
        }

        void over() {
            synchronized (Speed.class) {
                heardAt = now();
                heardMs = level.heardAt() == 0 ? -1 : heardAt - level.heardAt();
            }
        }
    }

    // ------------------------------------------------------------------ a request

    /** The user's message goes to the chat's agent (or, instant, is done here). */
    static synchronized void sent(Sessions.Session s, boolean instant) {
        if (!on) return;
        SpeedRun r = new SpeedRun(now());
        if (heardAt != 0 && now() - heardAt < JUST_HEARD_MS) {
            r.how = "spoken";
            r.heard = heardMs;
        }
        heardAt = 0;
        if (instant) r.how = "instant";
        r.agent = instant ? "Wren" : Account.nameOf(s.backend);
        going.put(s.id, r);
    }

    /** It came to nothing: the message goes to the agent instead. */
    static synchronized void dropped(String chat) {
        going.remove(chat);
    }

    private static synchronized SpeedRun of(String chat) {
        return on && chat != null ? going.get(chat) : null;
    }

    static void ready(String chat) {
        SpeedRun r = of(chat);
        if (r != null) synchronized (Speed.class) {
            r.ready(now());
        }
    }

    static void words(String chat) {
        SpeedRun r = of(chat);
        if (r != null) synchronized (Speed.class) {
            r.words(now());
        }
    }

    static void hook(String chat) {
        SpeedRun r = of(chat);
        if (r != null) synchronized (Speed.class) {
            r.hook(now());
        }
    }

    static void over(Sessions.Session s, String outcome) {
        SpeedRun r = of(s.id);
        if (r == null) return;
        synchronized (Speed.class) {
            if (!"instant".equals(r.how)) {
                String m = s.actualModel == null || s.actualModel.isEmpty() ? Models.effective(s) : s.actualModel;
                r.model = m == null ? "" : m.substring(m.lastIndexOf('/') + 1); // (without the name the user gave a service)
                r.effort = s.effort == null ? "" : s.effort;
            }
            r.over(now(), outcome);
            going.remove(s.id);
            done.add(r);
            while (done.size() > KEEP) done.remove(0);
        }
    }

    // ------------------------------------------------------------------ a tool's call, on its own thread

    /** {checks, their ms, cards, their ms} of the call on this thread. */
    private static final ThreadLocal<long[]> WAITS = new ThreadLocal<>();

    /** Its start: what to hand to callEnds, or 0 when it isn't timed. */
    static long callBegins(String chat) {
        SpeedRun r = of(chat);
        if (r == null) return 0;
        WAITS.set(new long[4]);
        long t = now();
        synchronized (Speed.class) {
            r.callBegins(t);
        }
        return t;
    }

    static void callEnds(String chat, String tool, long began) {
        if (began == 0) return;
        long[] w = WAITS.get();
        WAITS.remove();
        SpeedRun r = of(chat);
        if (r == null || w == null) return;
        synchronized (Speed.class) {
            r.callEnds(now(), kind(tool), now() - began, (int) w[0], w[1], (int) w[2], w[3]);
        }
    }

    private static SpeedRun.Call kind(String tool) {
        switch (tool) {
            case "read_screen": case "screenshot": case "find": case "collect": case "browser_read": case "browser_screenshot":
                return SpeedRun.Call.LOOK;
            case "tap": case "long_press": case "type_text": case "scroll": case "swipe": case "press": case "do_steps":
            case "open_app": case "open_url": case "routine": case "browser_open": case "browser_click": case "browser_type":
            case "browser_scroll": case "browser_back":
                return SpeedRun.Call.ACT;
            default:
                return SpeedRun.Call.OTHER;
        }
    }

    /** Smart's second check of a tap took this long. */
    static void checked(long since) {
        waited(0, since);
    }

    /** The user took this long to answer a card. */
    static void carded(long since) {
        waited(2, since);
    }

    private static void waited(int at, long since) {
        long[] w = WAITS.get();
        if (w == null) return;
        w[at]++;
        w[at + 1] += now() - since;
    }

    // ------------------------------------------------------------------ the reply read aloud

    /**
     * A reply is about to be read aloud: how long until something sounds, whichever voice reads it. Android says how many
     * players sound now; one more than before is the voice (media that is paused for it lowers the count first).
     */
    static void speaking(Context c, String chat) {
        final SpeedRun r = of(chat);
        if (r == null || r.voice >= 0) return;
        final AudioManager am = c.getSystemService(AudioManager.class);
        final long t0 = now();
        final int[] least = {am.getActivePlaybackConfigurations().size()};
        main.post(new Runnable() {
            @Override
            public void run() {
                int n = am.getActivePlaybackConfigurations().size();
                if (n > least[0]) {
                    synchronized (Speed.class) {
                        if (r.voice < 0) r.voice = now() - t0;
                    }
                    return;
                }
                least[0] = Math.min(least[0], n);
                if (now() - t0 < 20_000) main.postDelayed(this, 25);
            }
        });
    }
}

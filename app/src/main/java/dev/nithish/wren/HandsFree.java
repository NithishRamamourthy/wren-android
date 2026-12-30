package dev.nithish.wren;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/**
 * Hands-free chat (Settings → Voice, off at first): a spoken conversation in any agent's chat, with the voice input and
 * the voice that are set up there, whatever they are (live voice, CodexLive, needs a ChatGPT plan). Wren listens, sends
 * what was said when the user pauses, reads the reply aloud, and listens again.
 *
 * It listens only in the user's turn: not while a reply is read (it would hear itself), while the agent works, or while
 * a card waits. A card is read aloud and answered as ever: by hand, or out loud only with "Answer cards by voice" on,
 * which is the bubble's (Bubble.speakCard). Nothing said here is ever taken for an approval.
 *
 * It ends with End (the chat's bar, the notification), "goodbye", a while with nothing said, the screen going off, or a
 * pause or Stop. What it does next is decided four times a second from what goes on (HandsFreeRules), so an event that
 * never comes can't leave it hanging. Main thread, but for agentSaid.
 */
final class HandsFree {
    static final String ACTION_END = "dev.nithish.wren.END_HANDS_FREE";
    private static final int NOTIFICATION_ID = 9;
    private static final long TICK_MS = 250;
    /** Asked for again this soon, a conversation goes on in the chat it had. */
    private static final long SAME_CHAT_MS = 10 * 60_000;
    /** Its microphone's holder in CoreService, without phone control. */
    private static final String HOLDER = "hands-free";

    private static final Handler main = new Handler(Looper.getMainLooper());
    private static final List<CodexLive.Ui> uis = new ArrayList<>();
    private static Context app;
    private static Sessions.Session ses;
    /** The chat was made for this conversation: one in which nothing was said goes again. */
    private static boolean made;
    private static HandsFreeRules.Step step = HandsFreeRules.Step.LISTEN;
    private static long started, stepAt, lastSound, lastActive, sentAt, heldAt;
    private static boolean awaiting, chimed, fromWake;
    /** What the agent said, not read aloud yet. */
    private static final List<String> toSay = new ArrayList<>();
    private static Ear ear;
    private static final MicRules.Retries retries = new MicRules.Retries();
    private static String statusText;
    private static BroadcastReceiver screenOff;
    private static String lastChat;
    private static long lastEnd;

    private HandsFree() {
    }

    static void addUi(CodexLive.Ui u) {
        if (!uis.contains(u)) uis.add(u);
    }

    static void removeUi(CodexLive.Ui u) {
        uis.remove(u);
    }

    static boolean on() {
        return ses != null;
    }

    static boolean on(Sessions.Session s) {
        return s != null && s == ses;
    }

    static Sessions.Session session() {
        return ses;
    }

    static long started() {
        return started;
    }

    static String statusText() {
        return ses == null ? null : statusText;
    }

    /** The microphone is this conversation's now. */
    static boolean hearing() {
        return ear != null;
    }

    /** The user's words go to the agent, or it works on them: the chat's own steps say more than a status. */
    static boolean working() {
        return ses != null && step == HandsFreeRules.Step.WORK;
    }

    /** Whether the phone's screen stays on for it (KeepAwake). */
    static boolean holdsScreen() {
        return ses != null && HandsFreeRules.holdsScreen(step, now() - stepAt);
    }

    private static long now() {
        return SystemClock.elapsedRealtime();
    }

    // ------------------------------------------------------------------ start and end

    /**
     * The chat of a conversation that isn't started in one (the wake word, the bubble's menu, the power button): the
     * last one's, soon after it, else a new one with the default agent.
     */
    static Sessions.Session chat(Context c) {
        ChatHub hub = ChatHub.get(c);
        Sessions.Session s = lastChat == null || now() - lastEnd > SAME_CHAT_MS ? null : hub.sessions.find(lastChat);
        if (s != null && !s.running && !s.archived && !s.incognito) return s;
        s = hub.create(Prefs.backend(c));
        fresh = s;
        return s;
    }

    /** Made by chat() for a conversation about to start. */
    private static Sessions.Session fresh;

    /** Starts it in this chat. wake: after the wake word. Returns an error message, or null. */
    static String start(Context c, Sessions.Session s, boolean wake) {
        if (!Voice.micAllowed(c)) return c.getString(R.string.voice_mic_needed);
        if (CodexLive.on()) return c.getString(R.string.live_mic_busy);
        if (ses != null) end(null);
        WakeWord.letGo();
        Voice.stopListening();
        Voice.stopSpeaking();
        app = c.getApplicationContext();
        ses = s;
        made = s == fresh;
        fresh = null;
        fromWake = wake;
        awaiting = chimed = false;
        toSay.clear();
        retries.reset();
        long t = now();
        started = lastActive = stepAt = t;
        lastSound = t - HandsFreeRules.SETTLE_MS;
        heldAt = 0;
        step = HandsFreeRules.Step.LISTEN;
        // without phone control only a service with the microphone's type hears the user in other apps (as CodexLive)
        if (WrenCore.get().localScreen() == null && !Prefs.accessWanted(app))
            CoreService.need(app, CoreService.Why.LIVE, HOLDER, title());
        screenOff = new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) {
                end(null);
            }
        };
        app.registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        notice();
        tick.run();
        ChatHub.get(app).changed(); // (the bar in the chat's screens)
        return null;
    }

    /** Ends it. why: shown to the user, or null. */
    static void end(String why) {
        final Sessions.Session s = ses;
        if (s == null) return;
        ses = null;
        main.removeCallbacks(tick);
        main.removeCallbacks(listen);
        toSay.clear();
        Ear e = ear;
        ear = null;
        if (e != null) {
            keep(s, e.heard); // (what was said so far waits in the message box)
            Voice.stopListening();
        }
        Voice.stopSpeaking();
        CoreService.release(app, CoreService.Why.LIVE, HOLDER);
        if (screenOff != null) {
            try {
                app.unregisterReceiver(screenOff);
            } catch (Exception ignored) {
            }
            screenOff = null;
        }
        try {
            app.getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
        } catch (Exception ignored) {
        }
        lastChat = s.id;
        lastEnd = now();
        statusText = null;
        ChatHub hub = ChatHub.get(app);
        boolean empty = made && s.messages.isEmpty() && !s.running && (s.unsent == null || s.unsent.isEmpty()) && !hub.viewing(s);
        if (empty && hub.sessions.find(s.id) == s) hub.delete(s); // (a false alarm of the wake word leaves no empty chat)
        for (CodexLive.Ui u : new ArrayList<>(uis)) {
            u.onLine("");
            u.onStatus(null);
        }
        hub.changed();
        screenHold();
        if (why != null) android.widget.Toast.makeText(app, why, android.widget.Toast.LENGTH_LONG).show();
    }

    /** Words that weren't sent wait in the chat's message box, as typed ones would. */
    private static void keep(Sessions.Session s, String words) {
        String w = words == null ? "" : words.trim();
        if (w.isEmpty()) return;
        s.unsent = s.unsent == null || s.unsent.isEmpty() ? w : s.unsent + "\n" + w;
    }

    /** A tap while a reply is read: it stops, and it's the user's turn. False: nothing was being read. */
    static boolean interrupt() {
        if (ses == null || !Voice.isSpeaking() && toSay.isEmpty()) return false;
        toSay.clear();
        Voice.stopSpeaking();
        return true;
    }

    private static void screenHold() {
        ScreenLayer screen = WrenCore.get().localScreen();
        if (screen != null) screen.holdScreenChanged();
        else ChatActivity.holdScreens();
    }

    // ------------------------------------------------------------------ what comes next

    private static final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (ses == null) return;
            look();
            if (ses != null) main.postDelayed(this, TICK_MS);
        }
    };

    private static void look() {
        final long t = now();
        ChatHub hub = ChatHub.get(app);
        if (hub.sessions.find(ses.id) != ses) { // its chat was deleted
            end(null);
            return;
        }
        // the engine ended without a word to its listener (another app took the microphone, issue #71)
        if (ear != null && !Voice.engineListening() && t - ear.at > 1500) {
            long ran = t - ear.at;
            earOver(ear, false, true);
            if (!retries.again(false, ran)) {
                end(app.getString(R.string.hands_ended_mic));
                return;
            }
        }
        if (ear != null) quietRound(t);
        // (never over the user's voice: Voice.speak drops what comes while Wren listens)
        if (ear == null && !toSay.isEmpty() && !Voice.listening()) {
            List<String> now = new ArrayList<>(toSay);
            toSay.clear();
            Speed.speaking(app, ses.id);
            for (String s : now) Voice.speak(app, s);
            lastSound = lastActive = t;
        }
        HandsFreeRules.Now n = new HandsFreeRules.Now();
        Cards cards = WrenCore.get().cards();
        n.card = cards != null && cards.confirming();
        n.working = ses.running || Team.working(hub, ses);
        // it isn't the user's turn any more, and they haven't begun: a card is read aloud now, or its answer listened for
        if ((n.card || n.working) && unused()) dropEar();
        n.ear = ear != null;
        n.otherMic = ear == null && Voice.listening() || CodexLive.on();
        n.speaking = Voice.isSpeaking();
        if (n.speaking) lastSound = t;
        if (n.speaking || n.working) lastActive = t;
        if (n.working) awaiting = false;
        if (n.card || n.otherMic) {
            if (heldAt == 0) heldAt = t;
            lastActive = t;
        } else heldAt = 0;
        n.awaiting = awaiting;
        n.sinceSent = t - sentAt;
        n.sinceSound = t - lastSound;
        n.sinceActive = t - lastActive;
        n.sinceHeld = heldAt == 0 ? 0 : t - heldAt;
        HandsFreeRules.Step next = HandsFreeRules.next(n);
        if (next == HandsFreeRules.Step.END) {
            end(app.getString(R.string.hands_ended_idle));
            return;
        }
        boolean held = holdsScreen();
        if (next != step) {
            step = next;
            stepAt = t;
            if (next != HandsFreeRules.Step.LISTEN) chimed = false;
        }
        if (step == HandsFreeRules.Step.LISTEN && ear == null && !main.hasCallbacks(listen)) {
            // a sound says that it's the user's turn: before the microphone opens, which would hear it
            long wait = 0;
            if (!chimed) {
                chimed = true;
                chime();
                wait = CHIME_MS + 80;
            }
            main.postDelayed(listen, wait);
        }
        if (held != holdsScreen()) screenHold();
        status();
    }

    private static final int CHIME_MS = 90;

    private static void chime() {
        try {
            final android.media.ToneGenerator g = new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 40);
            g.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, CHIME_MS);
            main.postDelayed(g::release, CHIME_MS + 400);
        } catch (RuntimeException ignored) { // (no tone to be had: the bar and the bubble say it)
        }
    }

    // ------------------------------------------------------------------ the user's turn

    private static final Runnable listen = HandsFree::listenNow;

    private static void listenNow() {
        if (ses == null || ear != null || step != HandsFreeRules.Step.LISTEN) return;
        if (Voice.listening() || Voice.isSpeaking()) return; // (the next look says what it is)
        Ear e = new Ear();
        ear = e;
        String err = Voice.listenForAnswer(app, e); // (a pause ends the user's turn, whatever the setting for the mic says)
        if (err == null) {
            status();
            return;
        }
        if (ear == e) ear = null;
        end(err); // (no recognizer, not signed in: trying again wouldn't help)
    }

    /** Nothing was said in this round: a new one, before the engine writes out the silence. */
    private static void quietRound(long t) {
        if (!Voice.endsByItself(app) && t - ear.at >= HandsFreeRules.QUIET_ROUND_MS && unused()) dropEar();
    }

    /** It listens, and the user hasn't said anything yet. */
    private static boolean unused() {
        return ear != null && !ear.finishing && ear.heard.isEmpty() && !ear.level.spoke();
    }

    private static void dropEar() {
        Ear e = ear;
        ear = null;
        e.over = true;
        Voice.stopListening();
    }

    /** One round of listening. */
    private static final class Ear implements Voice.Listener {
        final long at = now();
        /** Whether anyone spoke: the engines' own check, against the room's noise. */
        final EndOfSpeech level = new EndOfSpeech(0);
        String heard = "", state;
        boolean finishing, over;

        private boolean mine() {
            return ses != null && ear == this && !over;
        }

        @Override
        public void onPartial(String text) {
            if (!mine()) return;
            heard = text == null ? "" : text.trim();
            if (!heard.isEmpty()) lastActive = now();
            for (CodexLive.Ui u : new ArrayList<>(uis)) u.onLine(heard);
        }

        @Override
        public void onFinal(String text) {
            if (!mine()) return;
            Voice.takeInterrupted(); // (consumed: a very long dictation goes out as it is)
            earOver(this, true, false);
            said(text);
        }

        @Override
        public void onEnd(String message) {
            if (!mine()) return;
            Voice.takeInterrupted();
            boolean silent = message == null || message.equals(app.getString(R.string.voice_didnt_catch))
                    || message.equals(app.getString(R.string.dictation_no_speech));
            earOver(this, false, !silent);
            if (ses != null && !retries.again(silent, now() - at))
                end(silent ? app.getString(R.string.hands_ended_mic) : message);
        }

        @Override
        public void onLevel(float v) {
            if (!mine()) return;
            level.feed(v);
            for (CodexLive.Ui u : new ArrayList<>(uis)) u.onLevel(v);
        }

        @Override
        public void onStatus(String status) {
            if (!mine()) return;
            state = status;
            finishing = status != null && status.equals(app.getString(R.string.dictation_transcribing));
            status();
        }
    }

    /** That round is over. failed: it broke off rather than heard nothing. */
    private static void earOver(Ear e, boolean words, boolean failed) {
        e.over = true;
        if (ear == e) ear = null;
        if (words) retries.reset();
        if (words || failed) for (CodexLive.Ui u : new ArrayList<>(uis)) u.onLine("");
    }

    /** What the user said: it goes to the chat as if typed; cards and Guard work as always. */
    private static void said(String text) {
        String words = text == null ? "" : text.trim();
        if (fromWake) words = HandsFreeRules.withoutName(words); // (the end of "Hey Wren", in the first words after it)
        fromWake = false;
        if (words.isEmpty()) return;
        lastActive = now();
        if (HandsFreeRules.goodbye(words)) {
            end(null);
            return;
        }
        final Sessions.Session s = ses;
        awaiting = true;
        sentAt = lastActive;
        chimed = false;
        step = HandsFreeRules.Step.WORK;
        stepAt = lastActive;
        String err = ChatHub.get(app).sendSpoken(s, words);
        if (err != null) { // it can't start: said once, and over, rather than asked again and again
            keep(s, words);
            ChatHub.get(app).note(s, Kind.ERROR, err);
            end(err);
            return;
        }
        status();
    }

    // ------------------------------------------------------------------ the agent's turn

    /** Something the chat's agent said: read aloud, whether "Read replies aloud" is on or not. */
    static void agentSaid(Sessions.Session s, String text) {
        if (!on(s) || text == null || text.trim().isEmpty()) return;
        final String t = text.trim();
        Runnable r = () -> {
            if (!on(s)) return;
            awaiting = false;
            toSay.add(t);
            if (unused()) dropEar(); // (the user hasn't begun: it goes first)
            look();
        };
        if (Looper.myLooper() == Looper.getMainLooper()) r.run();
        else main.post(r);
    }

    /** The agent's run ended (main thread); outcome as in Sessions.Session. */
    static void agentDone(Sessions.Session s, String outcome, boolean said) {
        if (!on(s)) return;
        awaiting = false;
        lastActive = now();
        if (!said && !"stopped".equals(outcome))
            toSay.add(app.getString("failed".equals(outcome) ? R.string.hands_failed : R.string.hands_done));
    }

    // ------------------------------------------------------------------ what shows

    /** The chat started or stopped working: Working on it… comes and goes with it. */
    static void refresh() {
        if (ses != null) main.post(() -> {
            if (ses != null) status();
        });
    }

    private static void status() {
        if (ses == null) return;
        String t;
        switch (step) {
            case HOLD:
                t = app.getString(CodexLive.on() || Voice.listening() ? R.string.hands_status_waiting : R.string.hands_status_card);
                break;
            case SPEAK:
                t = app.getString(R.string.live_status_speaking);
                break;
            case WORK:
                t = app.getString(ses.running ? R.string.live_status_working : R.string.live_status_thinking);
                break;
            default:
                // (between two rounds nothing is recorded for a moment: it still is the user's turn)
                t = ear != null && ear.state != null ? ear.state : app.getString(R.string.live_status_listening);
        }
        statusText = t;
        for (CodexLive.Ui u : new ArrayList<>(uis)) u.onStatus(t);
    }

    private static String title() {
        return app.getString(R.string.hands_notification, ses.brainName());
    }

    /** Its notification, with End: also where the bubble is hidden and the chat closed. */
    private static void notice() {
        RunNotices.channel(app);
        PendingIntent open = PendingIntent.getActivity(app, NOTIFICATION_ID, new Intent(app, ChatActivity.class)
                        .putExtra("id", ses.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getBroadcast(app, NOTIFICATION_ID,
                new Intent(app, CoreNotice.class).setAction(ACTION_END),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(app, RunNotices.CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title())
                .setContentText(app.getString(R.string.hands_notification_text))
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, app.getString(R.string.live_end), stop).build())
                .setOngoing(true)
                .setUsesChronometer(true)
                .setWhen(System.currentTimeMillis())
                .build();
        try {
            app.getSystemService(NotificationManager.class).notify(NOTIFICATION_ID, n);
        } catch (SecurityException ignored) { // notifications off: the chat's bar and the bubble still show it
        }
    }
}

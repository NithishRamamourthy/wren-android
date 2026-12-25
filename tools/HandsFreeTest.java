package dev.nithish.wren;

import dev.nithish.wren.HandsFreeRules.Now;
import dev.nithish.wren.HandsFreeRules.Step;
import dev.nithish.wren.WakeRules.Rest;

/** Hands-free chat's and "Hey Wren"'s plain rules: tools/handsfree-test.sh. */
public final class HandsFreeTest {
    private static int n, failed;

    private static void is(String what, Object want, Object got) {
        n++;
        if (want.equals(got)) return;
        failed++;
        System.out.println("FAIL " + what + ": wanted " + want + ", got " + got);
    }

    /** The user's turn, nothing going on. */
    private static Now quiet() {
        Now w = new Now();
        w.sinceSound = w.sinceActive = 5000;
        w.sinceSent = Long.MAX_VALUE;
        return w;
    }

    public static void main(String[] a) {
        flow();
        conversation();
        goodbye();
        name();
        wake();
        System.out.println("hands-free: " + n + " cases, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void flow() {
        is("listens in the user's turn", Step.LISTEN, HandsFreeRules.next(quiet()));
        Now w = quiet();
        w.speaking = true;
        is("never while a reply is read", Step.SPEAK, HandsFreeRules.next(w));
        w = quiet();
        w.sinceSound = HandsFreeRules.SETTLE_MS - 1;
        is("nor right after it (a gap between two pieces)", Step.SPEAK, HandsFreeRules.next(w));
        w.sinceSound = HandsFreeRules.SETTLE_MS;
        is("then it listens", Step.LISTEN, HandsFreeRules.next(w));
        w = quiet();
        w.working = true;
        is("not while the agent works", Step.WORK, HandsFreeRules.next(w));
        w.speaking = true;
        is("what the agent says meanwhile is read", Step.SPEAK, HandsFreeRules.next(w));
        w.card = true;
        is("a card comes first", Step.HOLD, HandsFreeRules.next(w));
        w.sinceHeld = HandsFreeRules.HOLD_MAX_MS + 1;
        is("a card nobody answers ends it", Step.END, HandsFreeRules.next(w));
        w = quiet();
        w.otherMic = true;
        is("another listening keeps the microphone", Step.HOLD, HandsFreeRules.next(w));
        w = quiet();
        w.awaiting = true;
        w.sinceSent = 1000;
        is("the run is on its way", Step.WORK, HandsFreeRules.next(w));
        w.sinceSent = HandsFreeRules.BEGIN_MS;
        is("a run that never begins doesn't hang it", Step.LISTEN, HandsFreeRules.next(w));
        w = quiet();
        w.sinceActive = HandsFreeRules.IDLE_MS + 1;
        is("nobody there", Step.END, HandsFreeRules.next(w));
        w.ear = true;
        is("but never while a round still listens", Step.LISTEN, HandsFreeRules.next(w));
        w.card = w.speaking = w.working = true;
        is("nor are words cut off by what comes meanwhile", Step.LISTEN, HandsFreeRules.next(w));
        is("screen on in the user's turn", true, HandsFreeRules.holdsScreen(Step.LISTEN, 60 * 60_000));
        is("screen on for a short task", true, HandsFreeRules.holdsScreen(Step.WORK, 60_000));
        is("not through a long one", false, HandsFreeRules.holdsScreen(Step.WORK, HandsFreeRules.WORK_AWAKE_MS));
        is("a quiet round ends before the engines' own end", true, HandsFreeRules.QUIET_ROUND_MS < EndOfSpeech.NOTHING_SAID_MS);
    }

    /**
     * Two turns, a look every 250 ms: the words go at 4 s, the agent works till 9 s, its reply is read from 9 to 14 s
     * with a gap of 0.4 s in it (a voice that failed, the phone's taking over), and nobody says anything after that.
     */
    private static void conversation() {
        StringBuilder steps = new StringBuilder();
        long sound = -10_000, active = 0, end = -1;
        Step last = null;
        for (long t = 0; t < 120_000 && end < 0; t += 250) {
            Now w = new Now();
            w.ear = t > 0 && t < 4000;
            w.awaiting = t >= 4000 && t < 4500;
            w.sinceSent = t - 4000;
            w.working = t >= 4500 && t < 9000;
            w.speaking = t >= 9000 && t < 11_000 || t >= 11_400 && t < 14_000;
            if (w.speaking) sound = t;
            if (w.speaking || w.working || w.ear) active = t;
            w.sinceSound = t - sound;
            w.sinceActive = t - active;
            Step s = HandsFreeRules.next(w);
            if (s != last) steps.append(steps.length() == 0 ? "" : " ").append(s);
            last = s;
            if (s == Step.END) end = t;
        }
        is("a conversation's steps", "LISTEN WORK SPEAK LISTEN END", steps.toString());
        is("it ends some 45 s after the last sound", true, end > 13_750 + 45_000 && end < 13_750 + 46_000);
    }

    private static void goodbye() {
        for (String s : new String[]{"Goodbye.", "goodbye Wren", "Okay, stop.", "Stop listening, please", "That's all, thanks!", "Bye bye",
                "No thanks, that's all", "Never mind.", "End the conversation"})
            is("ends it: " + s, true, HandsFreeRules.goodbye(s));
        for (String s : new String[]{"", null, "Stop the timer", "Say goodbye to Sam", "Thanks", "Wren", "Yes", "Stop sending those",
                "That's all wrong", "end the call"})
            is("is for the agent: " + s, false, HandsFreeRules.goodbye(s));
    }

    private static void name() {
        is("the wake word's end", "what's the time?", HandsFreeRules.withoutName("Hey Wren, what's the time?"));
        is("another spelling", "call Mum", HandsFreeRules.withoutName("hey ren call Mum"));
        is("nothing else said", "", HandsFreeRules.withoutName(" Hey Wren. "));
        is("someone's name stays", "Hey Renee is here", HandsFreeRules.withoutName("Hey Renee is here"));
        is("not at the start", "say hey Wren", HandsFreeRules.withoutName("say hey Wren"));
        is("none", "", HandsFreeRules.withoutName(null));
    }

    private static WakeRules.Now awake() {
        WakeRules.Now w = new WakeRules.Now();
        w.on = w.model = w.allowed = w.control = w.screenOn = true;
        return w;
    }

    private static void wake() {
        is("off at first", Rest.OFF, WakeRules.rest(new WakeRules.Now()));
        is("listens", Rest.NONE, WakeRules.rest(awake()));
        WakeRules.Now w = awake();
        w.on = false;
        is("switched off", Rest.OFF, WakeRules.rest(w));
        w = awake();
        w.model = false;
        is("no model", Rest.MODEL, WakeRules.rest(w));
        w = awake();
        w.allowed = false;
        is("no permission", Rest.PERMISSION, WakeRules.rest(w));
        w = awake();
        w.control = false;
        is("no phone control", Rest.CONTROL, WakeRules.rest(w));
        w = awake();
        w.locked = true;
        is("not locked", Rest.LOCKED, WakeRules.rest(w));
        w.alsoLocked = true;
        is("unless the user chose that", Rest.NONE, WakeRules.rest(w));
        w.screenOn = false;
        is("the screen off too", Rest.NONE, WakeRules.rest(w));
        w.unlockedOnly = true;
        is("\"Only when unlocked\" wins", Rest.LOCKED, WakeRules.rest(w));
        w = awake();
        w.screenOn = false;
        is("not in the dark", Rest.LOCKED, WakeRules.rest(w));
        w = awake();
        w.saver = true;
        is("battery saver", Rest.SAVER, WakeRules.rest(w));
        w = awake();
        w.call = true;
        is("a call", Rest.CALL, WakeRules.rest(w));
        w = awake();
        w.busy = true;
        is("Wren listens or speaks", Rest.BUSY, WakeRules.rest(w));
        w = awake();
        w.other = true;
        is("another app records", Rest.OTHER, WakeRules.rest(w));
        is("again soon", 2000L, WakeRules.again(1));
        is("then later", 16_000L, WakeRules.again(4));
        is("then not", -1L, WakeRules.again(5));
    }
}

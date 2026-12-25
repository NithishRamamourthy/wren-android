package dev.nithish.wren;

/**
 * Hands-free chat's plain rules (HandsFree): what it does next, and which words end it. Plain Java
 * (tools/handsfree-test.sh runs it on a computer).
 */
final class HandsFreeRules {
    private HandsFreeRules() {
    }

    enum Step {
        /** A card waits for the user, or something else has the microphone: not listening. */
        HOLD,
        /** A reply is read aloud: not listening, or Wren would hear itself. */
        SPEAK,
        /** What was said is with the agent. */
        WORK,
        /** The user's turn. */
        LISTEN,
        /** Nothing was said for a while: over. */
        END
    }

    /** How long it must be quiet after the last sound of a reply before Wren listens: the pieces of one leave gaps.
     *  (Looked at 4 times a second, so this covers a gap of half a second.) */
    static final long SETTLE_MS = 750;
    /** Nobody spoke for this long in the user's turn: the conversation is over. */
    static final long IDLE_MS = 45_000;
    /** A card nobody answers holds the conversation (and the phone's screen) this long. */
    static final long HOLD_MAX_MS = 2 * 60_000;
    /** The agent's run may take this long to begin after the words went to it. */
    static final long BEGIN_MS = 30_000;
    /** While the agent works, the phone's screen is kept on this long; after that it may go off, which ends it. */
    static final long WORK_AWAKE_MS = 5 * 60_000;
    /**
     * A turn with nothing said is cut here and begun anew, just before the engines' own end (EndOfSpeech's 8 s): theirs
     * writes the silence out first, and what the user says in those seconds would be lost.
     */
    static final long QUIET_ROUND_MS = 7_000;

    /** What goes on now, as HandsFree sees it. */
    static final class Now {
        /** A card waits for the user's answer. */
        boolean card;
        /** Something that isn't this conversation listens (the mic by hand, a card's answer, live voice). */
        boolean otherMic;
        /** Something is being read aloud, or is about to be. */
        boolean speaking;
        /** This conversation's own listening is on, or its words are being written. */
        boolean ear;
        /** The chat's agent (or its team) works. */
        boolean working;
        /** Words went to the agent, and nothing came of it yet. */
        boolean awaiting;
        long sinceSent, sinceSound, sinceActive, sinceHeld;
    }

    static Step next(Now n) {
        // the user's words are never cut off by what comes meanwhile (a card, a line of a team's member)
        if (n.ear) return Step.LISTEN;
        if (n.card || n.otherMic) return n.sinceHeld > HOLD_MAX_MS ? Step.END : Step.HOLD;
        if (n.speaking) return Step.SPEAK;
        if (n.working || (n.awaiting && n.sinceSent < BEGIN_MS)) return Step.WORK;
        if (n.sinceSound < SETTLE_MS) return Step.SPEAK;
        return n.sinceActive > IDLE_MS ? Step.END : Step.LISTEN;
    }

    /** Whether the phone's screen stays on for the conversation: not through a long task. */
    static boolean holdsScreen(Step step, long inStep) {
        return step != Step.END && (step != Step.WORK || inStep < WORK_AWAKE_MS);
    }

    private static final java.util.Set<String> GOODBYE = new java.util.HashSet<>(java.util.Arrays.asList(
            "stop", "stop listening", "goodbye", "good bye", "bye", "bye bye", "that s all", "thats all", "that is all",
            "end chat", "end the chat", "end conversation", "end the conversation", "never mind", "nevermind"));

    /**
     * The user ended the conversation out loud: the whole of what they said is one of a few phrases, with or without
     * Wren's name or a word of thanks. "Stop the timer" is for the agent.
     */
    static boolean goodbye(String words) {
        String w = plain(words);
        for (boolean cut = true; cut; ) {
            cut = false;
            for (String s : new String[]{"ok ", "okay ", "no ", "hey ", "wren ", "thanks ", "thank you "})
                if (w.startsWith(s)) {
                    w = w.substring(s.length());
                    cut = true;
                }
            for (String s : new String[]{" wren", " please", " thanks", " thank you", " now"})
                if (w.endsWith(s)) {
                    w = w.substring(0, w.length() - s.length());
                    cut = true;
                }
        }
        return GOODBYE.contains(w);
    }

    /**
     * The words after a wake word heard twice: the end of "Hey Wren" can still be in the first recording. "" when
     * nothing else was said.
     */
    static String withoutName(String words) {
        if (words == null) return "";
        String t = words.trim();
        return t.replaceFirst("(?i)^(?:hey|hay|hi)[,.!]?\\s+(?:wren|ren|renn|wrenn)\\b[,.!?]*\\s*", "").trim();
    }

    private static String plain(String s) {
        return s == null ? "" : s.toLowerCase(java.util.Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}

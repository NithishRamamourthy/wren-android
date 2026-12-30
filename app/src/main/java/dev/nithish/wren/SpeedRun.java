package dev.nithish.wren;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Where the time of one request went, for the speed check (Speed). It holds times, counts, and the agent's, model's and
 * effort's names: nothing of what was said, read or done. Times are in ms; -1: not known. Plain Java
 * (tools/speed-test.sh runs it on a computer).
 */
final class SpeedRun {
    /** What a call of a tool is counted as. */
    enum Call { LOOK, ACT, OTHER }

    /** "typed", "spoken" or "instant". */
    String how = "typed";
    String agent = "", model = "", effort = "", end = "";
    /** From the user's last word (or the pause after it) to the words written down. */
    long heard = -1;
    /** From the message to the agent being ready; from there to its first word or step. */
    long start = -1, first = -1;
    /** Each wait for the model after that, until its next step or its answer. */
    final List<Long> thinks = new ArrayList<>();
    /** By Call: how many, and how long they took in all, without the two below. */
    final int[] calls = new int[3];
    final long[] callMs = new long[3];
    /** Smart's second check of a tap; the user's answer to a card. */
    int checks, cards;
    long checkMs, cardMs;
    /** The agent's look for added messages after a step: how long until it asked Wren (part of the waits above). */
    int hooks;
    long hookMs;
    /** From its last words to its end; from the reply to the first sound; from the message to the last words. */
    long finish = -1, voice = -1, total = -1;

    // while it goes on
    private final long sent;
    private long ready = -1, idle = -1, lastEnd = -1, lastText = -1;
    private int open;

    SpeedRun(long now) {
        sent = now;
    }

    /** The agent's program runs, and is about to ask its model. */
    void ready(long now) {
        if (ready >= 0) return;
        ready = idle = now;
        start = now - sent;
    }

    /** The model gave something: a step or words. */
    private void answered(long now) {
        if (ready < 0) ready(now); // (an agent that doesn't say when it is ready: its start holds the first answer too)
        if (idle < 0) return;
        if (first < 0) first = now - idle;
        else thinks.add(now - idle);
        idle = -1;
    }

    void words(long now) {
        if (open == 0) answered(now);
        lastText = now;
    }

    void callBegins(long now) {
        if (open++ == 0) answered(now);
    }

    void callEnds(long now, Call kind, long took, int checked, long checkedMs, int carded, long cardedMs) {
        calls[kind.ordinal()]++;
        callMs[kind.ordinal()] += Math.max(0, took - checkedMs - cardedMs);
        checks += checked;
        checkMs += checkedMs;
        cards += carded;
        cardMs += cardedMs;
        if (open > 0 && --open == 0) idle = lastEnd = now;
    }

    void hook(long now) {
        if (lastEnd < 0) return;
        hooks++;
        hookMs += now - lastEnd;
        lastEnd = -1;
    }

    void over(long now, String outcome) {
        end = outcome == null ? "" : outcome;
        total = (lastText >= 0 ? lastText : now) - sent;
        if (lastText >= 0) finish = now - lastText;
    }

    // ------------------------------------------------------------------ in words

    static String secs(long ms) {
        return ms < 0 ? "?" : String.format(Locale.ROOT, "%.1f s", ms / 1000.0);
    }

    private static long sum(List<Long> l) {
        long s = 0;
        for (long v : l) s += v;
        return s;
    }

    /** The middle one of them (0: none). */
    static long typical(List<Long> l) {
        if (l.isEmpty()) return 0;
        List<Long> s = new ArrayList<>(l);
        Collections.sort(s);
        return s.get(s.size() / 2);
    }

    private static final String[] PARTS = {"Hearing you", "Starting the agent", "First answer", "Thinking between steps", "Looking at the screen",
            "Taps and typing", "Other phone tools", "Smart's check", "Waiting for you", "Ending the agent", "Starting to speak"};

    /** The parts by PARTS' order. */
    private long[] parts() {
        return new long[]{heard, start, first, sum(thinks), callMs[0], callMs[1], callMs[2], checkMs, cardMs, finish, voice};
    }

    private int[] counts() {
        return new int[]{1, 1, 1, thinks.size(), calls[0], calls[1], calls[2], checks, cards, 1, 1};
    }

    private String text() {
        StringBuilder b = new StringBuilder(how).append(", ").append(agent);
        if (!model.isEmpty()) b.append(' ').append(model);
        if (!effort.isEmpty()) b.append(", effort ").append(effort);
        if (!end.isEmpty()) b.append(", ").append(end);
        b.append(": ").append(secs(total));
        long[] p = parts();
        int[] n = counts();
        for (int i = 0; i < p.length; i++) {
            if (p[i] < 0 || n[i] == 0) continue;
            b.append("\n  ").append(PARTS[i]).append(": ").append(secs(p[i]));
            if (n[i] > 1) b.append(" in ").append(n[i]).append(i == 3 ? ", typically " + secs(typical(thinks)) : "");
        }
        if (hooks > 0) b.append("\n  Of the thinking, asking for added messages: at least ").append(secs(hookMs)).append(" in ").append(hooks);
        return b.toString();
    }

    /** What the user can send on: each request, and where most of the time went over all of them. */
    static String summary(List<SpeedRun> runs, String version) {
        StringBuilder b = new StringBuilder("Wren ").append(version).append(" speed check: ").append(runs.size())
                .append(runs.size() == 1 ? " request" : " requests");
        long[] all = new long[PARTS.length];
        long whole = 0;
        for (SpeedRun r : runs) {
            if ("instant".equals(r.how)) continue;
            long[] p = r.parts();
            for (int i = 0; i < p.length; i++) if (i != 8 && p[i] > 0) { // (the user's own time is no wait for Wren)
                all[i] += p[i];
                whole += p[i];
            }
        }
        int most = 0;
        for (int i = 1; i < all.length; i++) if (all[i] > all[most]) most = i;
        if (whole > 0) b.append("\nMost time: ").append(PARTS[most].toLowerCase(Locale.ROOT)).append(", ")
                .append(all[most] * 100 / whole).append("% of the wait");
        for (int i = 0; i < runs.size(); i++) b.append("\n\n").append(i + 1).append(". ").append(runs.get(i).text());
        return b.toString();
    }
}

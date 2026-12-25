package dev.nithish.wren;

/** When "Hey Wren" is listened for (WakeWord). Plain Java (tools/handsfree-test.sh runs it on a computer). */
final class WakeRules {
    private WakeRules() {
    }

    /** Why the microphone rests, or NONE: it listens. */
    enum Rest {
        NONE,
        /** Switched off. */
        OFF,
        /** The model isn't on the phone. */
        MODEL,
        /** The microphone isn't allowed. */
        PERMISSION,
        /** Phone control's service isn't there, which hears and answers over other apps. */
        CONTROL,
        /** The phone is locked or its screen is off. */
        LOCKED,
        /** Battery saver is on. */
        SAVER,
        /** A call. */
        CALL,
        /** Wren itself listens, speaks or is in a conversation. */
        BUSY,
        /** Another app records. */
        OTHER
    }

    static final class Now {
        boolean on, model, allowed, control, screenOn, locked, saver, call, busy, other;
        /** The user's choices: also with the phone locked or dark; the assistant only while unlocked (which wins). */
        boolean alsoLocked, unlockedOnly;
    }

    static Rest rest(Now n) {
        if (!n.on) return Rest.OFF;
        if (!n.model) return Rest.MODEL;
        if (!n.allowed) return Rest.PERMISSION;
        if (!n.control) return Rest.CONTROL;
        if ((n.locked || !n.screenOn) && !whileLocked(n.alsoLocked, n.unlockedOnly)) return Rest.LOCKED;
        if (n.saver) return Rest.SAVER;
        if (n.call) return Rest.CALL;
        if (n.busy) return Rest.BUSY;
        return n.other ? Rest.OTHER : Rest.NONE;
    }

    static boolean whileLocked(boolean alsoLocked, boolean unlockedOnly) {
        return alsoLocked && !unlockedOnly;
    }

    /** The helper that broke off is started again after this long (ms), or -1: it has failed too often. */
    static long again(int fails) {
        return fails > 4 ? -1 : 2000L << Math.max(0, fails - 1);
    }
}

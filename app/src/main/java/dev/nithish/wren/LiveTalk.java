package dev.nithish.wren;

import android.content.Context;

/**
 * A spoken conversation, whichever goes on: live voice (CodexLive) or hands-free chat (HandsFree). At most one does.
 * What the screens and the bubble ask about it: whether it is on, its chat, its bar's line, its end.
 */
final class LiveTalk {
    private LiveTalk() {
    }

    /** A chat can have one: live voice, or hands-free chat once it is switched on in Settings. */
    static boolean available(Context c, Sessions.Session s) {
        return CodexLive.available(c, s) || s != null && Prefs.handsFree(c);
    }

    static boolean on() {
        return CodexLive.on() || HandsFree.on();
    }

    static boolean on(Sessions.Session s) {
        return CodexLive.on(s) || HandsFree.on(s);
    }

    static Sessions.Session session() {
        return CodexLive.on() ? CodexLive.session() : HandsFree.session();
    }

    static String statusText() {
        return CodexLive.on() ? CodexLive.statusText() : HandsFree.statusText();
    }

    static long started() {
        return CodexLive.on() ? CodexLive.started() : HandsFree.started();
    }

    static void end(String why) {
        CodexLive.end(why);
        HandsFree.end(null); // (whoever ends it says why)
    }

    static void addUi(CodexLive.Ui u) {
        CodexLive.addUi(u);
        HandsFree.addUi(u);
    }

    static void removeUi(CodexLive.Ui u) {
        CodexLive.removeUi(u);
        HandsFree.removeUi(u);
    }
}

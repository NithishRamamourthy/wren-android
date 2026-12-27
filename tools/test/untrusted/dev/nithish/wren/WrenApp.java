// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

/** Stand-ins for what Untrusted names of the rest of Wren (tools/chat-words-test.sh). */
final class WrenApp {
    static android.content.Context context() {
        return null;
    }
}

final class Prefs {
    static String token(android.content.Context c) {
        return "";
    }
}

final class Linux {
    static java.io.File root(android.content.Context c) {
        return new java.io.File("none");
    }
}

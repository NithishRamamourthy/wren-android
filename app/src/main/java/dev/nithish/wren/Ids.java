// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

/**
 * Which apps are Wren's own. The full Wren, Wren Code and Wren MCP can be installed side by side, so the screen
 * control must count every one of them as Wren: an agent must not tap another Wren app's approval card, allow it
 * without asking, or take its call notification for a phone call. Windows, nodes and notifications carry the
 * application id, which differs per app; the Java package (dev.nithish.wren everywhere) says nothing about it.
 */
final class Ids {
    private Ids() {
    }

    /** Is pkg (a window's, node's, notification's or app's package) one of Wren's apps (Edition.OWN_APPS)? */
    static boolean ours(CharSequence pkg) {
        if (pkg == null) return false;
        for (String own : Edition.OWN_APPS) {
            if (own.contentEquals(pkg)) return true;
        }
        return false;
    }
}

// Changed for Wren from Buddy 3.0.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

import java.util.regex.Pattern;

/**
 * Phone commands (phone_shell) that touch the screen or one of Wren's apps: the phone tools do the first with Wren's
 * checks (a raw touch could tap an approval card), and the second is the user's alone, for Wren Code and Wren MCP
 * installed beside this app too. A tripwire for the plain cases, not a wall: a command line can hide what it does, which
 * is why each one goes to the user first unless they turned that off.
 */
final class ShellGuard {
    private ShellGuard() {
    }

    private static final Pattern NO = Pattern.compile(
            "(?:^|[\\s;&|(`])(?:/system/bin/)?(?:input|sendevent|monkey|uiautomator)(?:\\s|$)|cmd\\s+input"
                    + "|enabled_accessibility_services|accessibility_enabled" + own());

    private static String own() {
        StringBuilder b = new StringBuilder();
        for (String app : Edition.OWN_APPS) b.append('|').append(Pattern.quote(app));
        return b.toString();
    }

    static boolean blocked(String cmd) {
        return NO.matcher(cmd).find();
    }
}

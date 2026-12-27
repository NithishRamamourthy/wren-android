// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

/** See tools/shell-guard-test.sh. */
public final class ShellGuardTest {
    private static int bad;

    private static void is(boolean want, String cmd) {
        if (ShellGuard.blocked(cmd) == want) return;
        bad++;
        System.out.println("FAIL " + (want ? "not blocked: " : "blocked: ") + cmd);
    }

    public static void main(String[] a) {
        for (String app : new String[]{"dev.nithish.wren"}) {
            if (!Ids.ours(app)) { bad++; System.out.println("FAIL not Wren's: " + app); }
            for (String c : new String[]{"pm clear ", "am force-stop ", "pm uninstall --user 0 ", "am start -n ", "pm revoke "})
                is(true, c + app);
            is(true, "sleep 1; am start " + app + "/dev.nithish.wren.MainActivity");
        }
        if (Ids.ours("com.example.notes") || Ids.ours(null) || Ids.ours("")) { bad++; System.out.println("FAIL a stranger counts as Wren"); }
        for (String c : new String[]{"input tap 1 2", "ls; input text a", "/system/bin/input tap 1 2", "cmd  input tap 1 2",
                "uiautomator dump", "settings put secure enabled_accessibility_services x", "settings get secure accessibility_enabled"})
            is(true, c);
        for (String c : new String[]{"pm list packages", "pm clear com.example.notes", "am force-stop devXnithishXwren",
                "getprop ro.product.cpu.abi", "ls /sdcard/input", "dumpsys battery", "logcat -d"})
            is(false, c);
        System.out.println(bad == 0 ? "ShellGuardTest: OK" : "ShellGuardTest: " + bad + " FAILED");
        if (bad > 0) System.exit(1);
    }
}

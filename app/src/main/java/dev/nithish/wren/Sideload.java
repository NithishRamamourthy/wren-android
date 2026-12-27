// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

import android.app.Activity;
import android.content.Context;

/**
 * What Google Play allows no app: Wren's own updates, downloaded and installed by Wren itself, and the agents' tools
 * that install apps, run commands on the phone and read its calls and SMS. Only the full Wren has it.
 */
interface Sideload {
    /** This app's; null in Wren Code and Wren MCP, so every caller handles null. */
    static Sideload get() {
        FullFeatures full = Edition.full();
        return full == null ? null : full.sideload();
    }

    /** Asks for a newer Wren at most once a day, and only while Update notices is on: a notice for each new version. */
    void maybeCheck(Context c);

    /** Looks for a newer Wren now, then shows what's new with Update, or says there is none. False: it can't here. */
    boolean openUpdateSheet(Activity a);

    /** The user switched Update notices: Off takes a waiting notice away, On also tells again of a version told before. */
    void setNotices(Context c, boolean on);

    /** A newer Wren, {version, what's new}, or null when this is the newest one (network: not the main thread). */
    String[] newer() throws Exception;

    /** The tools phone_shell, install_apk, wait_for_install, update_wren, call_log and sms_list. */
    ToolProvider tools();
}

// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Arrays;
import java.util.List;

import static dev.nithish.wren.Ui.*;

/**
 * What Settings has only in the full Wren (FullFeatures.settingsRows): phone control, the bubble, the voice settings
 * that need the bubble, background mode, routines and Wren's own updates. SetupActivity asks for each at its place and
 * lends its cards, rows and gaps, so a page reads as one.
 */
final class FullSettings {
    /** Draws what goes to one place. into: the card its rows go to; a card of its own goes to the end of the page. */
    static void rows(SetupActivity a, String place, LinearLayout into) {
        switch (place) {
            case "phone control":
                phoneControl(a);
                break;
            case "bubble page":
                bubbleSection(a);
                break;
            case "assist":
                assistMode(a, into);
                break;
            case "voice":
                liveVoice(a);
                break;
            case "hands":
                handsFree(a);
                break;
            case "voice cards":
                voiceCards(a, into);
                break;
            case "new apps":
                askNewApps(a, into);
                everyTap(a, into);
                break;
            case "agents tap":
                agentsTap(a);
                break;
            case "background":
                backgroundMode(a, into);
                break;
            case "routines":
                routines(a, into);
                break;
            case "outside":
                outsideBackground(a, into);
                break;
            case "face":
                faceAnimation(a, into);
                break;
            case "updates":
                updates(a, into);
                break;
            default: // a place nothing was written for, rather than rows that are quietly missing
                throw new IllegalArgumentException(place);
        }
    }

    /** How a page stands, for the Settings menu (see FullFeatures.settingsLine). */
    static String line(Context c, String page) {
        if ("background".equals(page)) return !Background.setUp(c) ? null
                : c.getString(Background.alive(c) ? R.string.settings_background_ready : R.string.settings_background_asleep);
        if (!Prefs.bubbleEnabled(c)) return c.getString(R.string.settings_bubble_off);
        String tap = Prefs.tapAction(c);
        return c.getString("talk".equals(tap) ? R.string.settings_bubble_talk : "app".equals(tap) ? R.string.settings_bubble_app
                : R.string.settings_bubble_panel);
    }

    /** The setup card's first step: the accessibility service phone control works through. */
    static SetupActivity.Step accessStep(SetupActivity a) {
        boolean a11y = Prefs.accessWanted(a) && SetupState.accessibilityEnabled(a);
        String a11yText = a.getString(R.string.setup_step_a11y_body);
        if (!a11y && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            a11yText += "\n\n" + a.getString(R.string.setup_step_a11y_restricted);
        }
        return a.step(a.getString(R.string.setup_step_a11y_title), a11yText, a11y,
                a11y ? null : a.getString(R.string.setup_open_settings), v -> FullUi.openAccessibilitySettings(a, null),
                a11y || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ? null : a.getString(R.string.setup_app_info),
                v -> FullUi.openAppInfo(a));
    }

    /** The Settings menu's first card: phone control. */
    private static void phoneControl(SetupActivity a) {
        LinearLayout control = a.card();
        control.addView(protect(infoSwitchRow(a, a.getString(R.string.phone_control), a.getString(R.string.phone_control_short),
                a.getString(R.string.phone_control_info), Prefs.accessWanted(a), on -> PhoneControl.set(a, on))), full());
        a.addCard(control);
    }

    /** Bubble and chat: the bubble itself, what a tap on it does, the panel's size. */
    private static void bubbleSection(SetupActivity a) {
        LinearLayout ex = a.section(null, 16);
        ex.addView(switchRow(a, a.getString(R.string.setup_chat_bubble), a.getString(R.string.setup_chat_bubble_info),
                Prefs.bubbleEnabled(a), on -> {
            Prefs.setBubbleEnabled(a, on);
            if (on) HiddenNotice.cancel(a);
            ScreenLayer screen = WrenCore.get().screen();
            if (screen != null) screen.uiSettingsChanged();
        }));
        // not over Wren's own screens (issue #73); this screen is one of them, so the change shows at once
        ex.addView(switchRow(a, a.getString(R.string.setup_bubble_hide_in_app), a.getString(R.string.setup_bubble_hide_in_app_info),
                Prefs.bubbleHideInApp(a), on -> {
            Prefs.setBubbleHideInApp(a, on);
            ScreenLayer screen = WrenCore.get().screen();
            if (screen != null) screen.uiSettingsChanged();
        }));
        // what a tap on the bubble does, and how big the chat panel is (issue #3)
        LinearLayout tap = a.padded(ex);
        tap.addView(title(a, a.getString(R.string.setup_tap_action), 15));
        String action = Prefs.tapAction(a);
        tap.addView(segmented(a, new String[][]{{"panel", a.getString(R.string.setup_tap_panel)},
                {"talk", a.getString(R.string.setup_tap_talk)}, {"app", a.getString(R.string.setup_tap_app)}}, action, false, v -> {
            Prefs.setTapAction(a, v);
            a.render();
        }), a.topGap(10));
        tap.addView(text(a, a.getString("talk".equals(action) ? R.string.setup_tap_to_talk_info : "app".equals(action)
                ? R.string.setup_tap_app_info : R.string.setup_tap_panel_info), 13, MUTED), a.topGap(8));
        LinearLayout size = a.padded(ex);
        size.addView(title(a, a.getString(R.string.setup_panel_size), 15));
        size.addView(segmented(a, new String[][]{{"full", a.getString(R.string.setup_panel_full)},
                {"compact", a.getString(R.string.setup_panel_compact)}}, Prefs.panelSize(a), false, v -> {
            Prefs.setPanelSize(a, v);
            a.render();
        }), a.topGap(10));
        size.addView(text(a, a.getString(R.string.setup_panel_size_info), 13, MUTED), a.topGap(8));
    }

    /** What long-pressing power starts: Talk (the bubble listens) or live voice (the bubble's call). */
    private static void assistMode(SetupActivity a, LinearLayout g) {
        a.pickRow(g, R.string.setup_assist_opens, null, a.getString(R.string.setup_assist_info), assistModes(a), assistNow(a),
                v -> Prefs.setAssistMode(a, v));
        g.addView(infoSwitchRow(a, a.getString(R.string.setup_assist_unlocked), a.getString(R.string.setup_assist_unlocked_short),
                a.getString(R.string.setup_assist_unlocked_info), Prefs.assistUnlockedOnly(a), on -> Prefs.setAssistUnlockedOnly(a, on)));
    }

    /** The power button's choices: hands-free chat too, once that is switched on. */
    static String[][] assistModes(android.content.Context c) {
        String[] talk = {"talk", c.getString(R.string.bubble_talk)}, live = {"live", c.getString(R.string.live_option)};
        return Prefs.handsFree(c) ? new String[][]{talk, live, {"hands", c.getString(R.string.hands_menu)}} : new String[][]{talk, live};
    }

    /** What it does now: "hands" is Talk while hands-free chat is switched off. */
    static String assistNow(android.content.Context c) {
        String m = Prefs.assistMode(c);
        return "hands".equals(m) && !Prefs.handsFree(c) ? "talk" : m;
    }

    /** Hands-free chat and "Hey Wren", each off until the user switches it on. */
    private static void handsFree(SetupActivity a) {
        LinearLayout c = a.section(a.getString(R.string.hands_section), 16);
        c.addView(switchRow(a, a.getString(R.string.hands_option), a.getString(R.string.hands_setting_info), Prefs.handsFree(a), on -> {
            Prefs.setHandsFree(a, on);
            if (!on) HandsFree.end(null);
            if (on && !Voice.micAllowed(a)) Voice.askMic(a, 5);
            a.render();
        }), full());
        final boolean wake = Prefs.wakeWord(a), have = WakeWord.downloaded(a);
        LinearLayout own = column(a); // (one row: what is under the switch goes with it)
        own.addView(protect(switchRow(a, a.getString(R.string.wake_setting), a.getString(R.string.wake_setting_info), wake, on -> {
            if (on && WrenCore.get().localScreen() == null) {
                Toast.makeText(a, R.string.wake_needs_control, Toast.LENGTH_LONG).show();
                a.render();
                return;
            }
            Prefs.setWakeWord(a, on);
            if (on && !Voice.micAllowed(a)) Voice.askMic(a, 5);
            WakeWord.sync(a);
            a.render();
        })), full());
        c.addView(own, full());
        if (wake || have) wakeRows(a, c, own, wake, have);
    }

    /** Under the "Hey Wren" switch: its download, whether it listens now, and the choice to go on in the dark. */
    private static void wakeRows(SetupActivity a, LinearLayout c, LinearLayout own, boolean wake, boolean have) {
        LinearLayout box = column(a);
        box.setPaddingRelative(dp(a, 16), 0, dp(a, 16), dp(a, 14));
        if (wake && have) {
            WakeWord.sync(a); // (a permission given meanwhile)
            final TextView state = text(a, wakeState(a), 13, WakeWord.state() == WakeRules.Rest.NONE ? OK : MUTED);
            box.addView(state, full());
            state.postDelayed(new Runnable() { // (it changes while the user looks: a call, another app's recording)
                @Override
                public void run() {
                    if (!state.isAttachedToWindow()) return;
                    state.setText(wakeState(a));
                    state.setTextColor(WakeWord.state() == WakeRules.Rest.NONE ? OK : MUTED);
                    state.postDelayed(this, 1000);
                }
            }, 1000);
        }
        if (!have) {
            boolean busy = WakeWord.busy;
            android.widget.Button b = button(a, a.getString(busy ? R.string.wake_downloading : R.string.onphone_download), !busy);
            b.setEnabled(!busy);
            b.setOnClickListener(v -> wakeDownload(a));
            box.addView(b, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(a, 44)));
            box.addView(text(a, a.getString(R.string.wake_download_info,
                    android.text.format.Formatter.formatShortFileSize(a, WakeWord.missing(a)), WakeWord.LICENSE), 12, MUTED), a.topGap(8));
            if (WakeWord.failed != null) box.addView(text(a, a.getString(R.string.onphone_failed, WakeWord.failed), 12, ERR), a.topGap(6));
            if (busy) b.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!b.isAttachedToWindow()) return;
                    if (WakeWord.busy) b.postDelayed(this, 1000);
                    else a.render();
                }
            }, 1000);
        } else if (!wake) {
            android.widget.Button b = button(a, a.getString(R.string.wake_remove), false);
            b.setOnClickListener(v -> WakeWord.delete(a, () -> {
                if (!a.isDestroyed()) a.render();
            }));
            box.addView(b, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(a, 44)));
        }
        own.addView(box, full());
        if (!wake || !have) return;
        // the assistant that only answers unlocked wins: this then has no say, and shows so
        boolean may = !Prefs.assistUnlockedOnly(a);
        LinearLayout dark = switchRow(a, a.getString(R.string.wake_locked), a.getString(may ? R.string.wake_locked_info
                : R.string.wake_locked_off_info), may && Prefs.wakeLocked(a), on -> {
            Prefs.setWakeLocked(a, on);
            WakeWord.sync(a);
            a.render();
        });
        a.onlyWhileSpeaking(dark, may);
        c.addView(protect(dark), full());
    }

    private static String wakeState(SetupActivity a) {
        if (WakeWord.problem != null) return a.getString(R.string.wake_problem, WakeWord.problem);
        switch (WakeWord.state()) {
            case NONE:
                return a.getString(R.string.wake_on);
            case PERMISSION:
                return a.getString(R.string.voice_mic_needed);
            case CONTROL:
                return a.getString(R.string.wake_needs_control);
            case SAVER:
                return a.getString(R.string.wake_rest_saver);
            case CALL:
                return a.getString(R.string.wake_rest_call);
            case OTHER:
                return a.getString(R.string.wake_rest_other);
            case BUSY:
                return a.getString(R.string.wake_rest_busy);
            default:
                return a.getString(R.string.wake_rest_locked);
        }
    }

    /** Before the download: Wren's Linux, enough room, and a word first when it would go over mobile data. */
    private static void wakeDownload(SetupActivity a) {
        if (!Linux.installed(a)) {
            Toast.makeText(a, R.string.helper_linux_missing, Toast.LENGTH_LONG).show();
            return;
        }
        String size = android.text.format.Formatter.formatShortFileSize(a, WakeWord.missing(a));
        Runnable go = () -> {
            WakeWord.download(a, () -> {
                if (!a.isDestroyed()) a.render();
            });
            a.render();
        };
        android.net.ConnectivityManager cm = a.getSystemService(android.net.ConnectivityManager.class);
        if (cm != null && cm.isActiveNetworkMetered())
            confirmSheet(a, a.getString(R.string.onphone_metered_title), a.getString(R.string.onphone_metered_text, a.getString(R.string.wake_setting), size),
                    a.getString(R.string.onphone_download), false, go);
        else go.run();
    }

    /** The agents live voice can start a chat with. */
    private static final List<Account> LIVE = Arrays.asList(Account.CLAUDE, Account.CODEX, Account.OPENCODE, Account.AGY,
            Account.GROK, Account.COPILOT, Account.PI);

    private static void liveVoice(SetupActivity a) {
        LinearLayout g = a.section(a.getString(R.string.live_option), 16);
        // the agent of the new chat that live voice starts from the hold menu or the power button
        String now = Prefs.liveAgent(a), title = a.getString(R.string.setup_live_agent), ownDefault = a.getString(R.string.setup_live_agent_default);
        g.addView(linkRow(a, title, null, now.isEmpty() ? ownDefault : Account.nameOf(now), v -> PickSheet.agent(a, title,
                a.getString(R.string.setup_live_agent_info, Account.nameOf(Prefs.backend(a))), LIVE, now,
                ownDefault + " (" + Account.nameOf(Prefs.backend(a)) + ")", false, picked -> {
                    Prefs.setLiveAgent(a, picked);
                    a.render();
                })));
        g.addView(switchRow(a, a.getString(R.string.setup_live_continue), a.getString(R.string.setup_live_continue_info),
                Prefs.liveContinue(a), on -> Prefs.setLiveContinue(a, on)));
    }

    /** Approval cards answered by voice: the bubble reads a card aloud and listens for the answer. */
    private static void voiceCards(SetupActivity a, LinearLayout g) {
        final boolean speak = Prefs.speakReplies(a);
        LinearLayout voiceCards = infoSwitchRow(a, a.getString(R.string.setup_voice_cards), a.getString(R.string.setup_voice_cards_short),
                a.getString(R.string.setup_voice_cards_info), speak && Prefs.voiceCards(a), on -> Prefs.setVoiceCards(a, on));
        a.onlyWhileSpeaking(voiceCards, speak);
        g.addView(voiceCards);
    }

    private static void askNewApps(SetupActivity a, LinearLayout g) {
        g.addView(protect(infoSwitchRow(a, a.getString(R.string.setup_ask_new_apps), a.getString(R.string.setup_ask_new_apps_short),
                a.getString(R.string.setup_ask_new_apps_info, a.getString(R.string.perms_title)),
                Prefs.askNewApps(a), on -> Prefs.setAskNewApps(a, on))));
    }

    private static void everyTap(SetupActivity a, LinearLayout g) {
        g.addView(protect(infoSwitchRow(a, a.getString(R.string.wren_every_tap), a.getString(R.string.wren_every_tap_short),
                a.getString(R.string.wren_every_tap_info), Prefs.askEveryTap(a), on -> Prefs.setAskEveryTap(a, on))));
    }

    private static void agentsTap(SetupActivity a) {
        a.section(a.getString(R.string.safety_testing), 16).addView(protect(infoSwitchRow(a, a.getString(R.string.setup_agents_tap),
                a.getString(R.string.setup_agents_tap_short), a.getString(R.string.setup_agents_tap_info), Prefs.agentsTapWren(a), on -> {
            Prefs.setAgentsTapWren(a, on);
            a.render();
        })));
    }

    private static void backgroundMode(SetupActivity a, LinearLayout g) {
        g.addView(lead(linkRow(a, a.getString(R.string.background_title), a.getString(R.string.background_row), null,
                v -> a.startActivity(new Intent(a, BackgroundActivity.class))), iconTile(a, R.drawable.ms_layers)));
    }

    private static void routines(SetupActivity a, LinearLayout g) {
        int saved = Routines.all(a).size();
        g.addView(lead(linkRow(a, a.getString(R.string.routines_title), saved == 0 ? a.getString(R.string.routines_row)
                : a.getResources().getQuantityString(R.plurals.routines_row_saved, saved, saved), null,
                v -> a.startActivity(new Intent(a, RoutinesActivity.class))), iconTile(a, R.drawable.ms_replay)));
    }

    private static void outsideBackground(SetupActivity a, LinearLayout mcp) {
        // those sessions on a hidden screen of their own, as a chat in background mode (issue #48)
        LinearLayout r = infoSwitchRow(a, a.getString(R.string.setup_outside_background), a.getString(R.string.setup_outside_background_short),
                a.getString(R.string.setup_outside_background_info), Prefs.outsideBackground(a),
                on -> Prefs.setOutsideBackground(a, on));
        r.setPaddingRelative(0, dp(a, 14), 0, 0); // (the card has the room at the sides)
        mcp.addView(protect(r), a.topGap(4));
    }

    /** How an animated picture plays on the bubble (issue #68). */
    private static void faceAnimation(SetupActivity a, LinearLayout ap) {
        ap.addView(a.fieldLabel(a.getString(R.string.setup_face_anim), null), a.topGap(14));
        ap.addView(segmented(a, new String[][]{{"loop", a.getString(R.string.setup_face_anim_loop)},
                {"once", a.getString(R.string.setup_face_anim_once)}, {"off", a.getString(R.string.setup_face_anim_off)}},
                Prefs.faceAnim(a), false, v -> {
                    Prefs.setFaceAnim(a, v);
                    a.faceChanged();
                }), a.topGap(8));
        ap.addView(text(a, a.getString(R.string.setup_face_anim_note), 13, MUTED), a.topGap(8));
    }

    private static void updates(SetupActivity a, LinearLayout ex) {
        Sideload updates = Sideload.get();
        if (!Flavor.FDROID && updates != null) { // (F-Droid updates its build itself)
            ex.addView(switchRow(a, a.getString(R.string.setup_update_notices), a.getString(R.string.setup_update_notices_info),
                    Prefs.updateNotices(a), on -> updates.setNotices(a, on)));
            ex.addView(linkRow(a, a.getString(R.string.setup_check_updates), a.getString(R.string.setup_check_updates_info, BuildInfo.VERSION),
                    null, v -> updates.openUpdateSheet(a)));
        }
    }

    private FullSettings() {
    }
}

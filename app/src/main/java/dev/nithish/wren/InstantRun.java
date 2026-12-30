package dev.nithish.wren;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.provider.Settings;

import org.json.JSONObject;

import java.util.Calendar;

/**
 * Does an instant command (Instant) on the phone, and says in a short line what came of it: what it saw, not what it
 * hoped for. The clock and the volume go through the tools an agent has for them (PhoneTools), so their switches hold.
 * Android lets no app switch Wi-Fi or Bluetooth, so those go through background mode's helper while it runs; without it
 * the phone's own switch opens for the user's tap.
 */
final class InstantRun {
    private InstantRun() {
    }

    /** May Wren do this one itself in this chat now? Else the agent gets it, as it would without instant commands. */
    static boolean may(Context c, Sessions.Session s, Instant.Act a) {
        switch (a.kind) {
            case TIMER:
                return ToolSwitch.on(c, "set_timer", s) && !Triggers.locked(c);
            case ALARM:
                return ToolSwitch.on(c, "set_alarm", s) && !Triggers.locked(c);
            case TORCH:
                return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH);
            case WIFI:
            case BLUETOOTH: // (locked, whoever holds the phone could take it offline: "Hey Wren" can listen then)
                return !Triggers.locked(c);
            default:
                return ToolSwitch.on(c, "media", s);
        }
    }

    /** Does it: the line for the chat, or null when it couldn't and the agent is to try. Not on the main thread. */
    static String run(Context c, String chat, Instant.Act a) {
        McpServer.CALLER_CHAT.set(chat); // (a card for the user's tap goes to this chat)
        McpServer.CALLER_KEY.set(chat);
        try {
            switch (a.kind) {
                case TIMER:
                    return clock("set_timer", new JSONObject().put("seconds", a.value), "Timer started",
                            "Timer set for " + Instant.length(a.value) + ".");
                case ALARM:
                    return alarm(c, a);
                case TORCH:
                    return torch(c, a.value == 1);
                case WIFI:
                case BLUETOOTH:
                    return radio(c, chat, a.kind == Instant.Kind.WIFI, a.value == 1);
                default:
                    return volume(c, a);
            }
        } catch (Exception e) {
            android.util.Log.w("Wren", "instant command failed", e);
            return null;
        } finally {
            McpServer.CALLER_CHAT.remove();
            McpServer.CALLER_KEY.remove();
        }
    }

    private static String clock(String tool, JSONObject in, String worked, String said) throws Exception {
        String got = new PhoneTools(WrenCore.get()).call(tool, in, false).getJSONArray("content").getJSONObject(0).optString("text");
        if (got.startsWith(worked)) return said;
        return got.startsWith(WrenCore.NOT_STARTED) ? "Not set: it needed your tap." : null;
    }

    private static String alarm(Context c, Instant.Act a) throws Exception {
        Calendar now = Calendar.getInstance(), at = Calendar.getInstance();
        at.set(Calendar.HOUR_OF_DAY, a.value / 60);
        at.set(Calendar.MINUTE, a.value % 60);
        at.set(Calendar.SECOND, 0);
        String when = "mon,tue,wed,thu,fri".equals(a.days) ? ", every weekday" : "sat,sun".equals(a.days) ? ", every weekend"
                : a.days.length() > 23 ? ", every day" : !a.days.isEmpty() ? ", repeating on " + a.days.replace(",", ", ")
                : at.after(now) ? " today" : " tomorrow";
        JSONObject in = new JSONObject().put("time", String.format(java.util.Locale.ROOT, "%02d:%02d", a.value / 60, a.value % 60));
        if (!a.days.isEmpty()) in.put("days", a.days);
        return clock("set_alarm", in, "Alarm set", "Alarm set for "
                + android.text.format.DateFormat.getTimeFormat(c).format(at.getTime()) + when + ".");
    }

    private static String torch(Context c, boolean on) throws CameraAccessException {
        CameraManager m = c.getSystemService(CameraManager.class);
        for (String id : m.getCameraIdList()) {
            CameraCharacteristics k = m.getCameraCharacteristics(id);
            Integer facing = k.get(CameraCharacteristics.LENS_FACING);
            if (!Boolean.TRUE.equals(k.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))
                    || facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) continue;
            try {
                m.setTorchMode(id, on);
            } catch (CameraAccessException e) {
                if (e.getReason() != CameraAccessException.CAMERA_IN_USE && e.getReason() != CameraAccessException.MAX_CAMERAS_IN_USE) throw e;
                return "The camera is in use, so the torch can't be switched now.";
            }
            return on ? "Torch on." : "Torch off.";
        }
        return null;
    }

    private static String volume(Context c, Instant.Act a) {
        AudioManager am = c.getSystemService(AudioManager.class);
        final int stream = AudioManager.STREAM_MUSIC, max = Math.max(1, am.getStreamMaxVolume(stream));
        if (am.isVolumeFixed()) return null;
        if (a.kind == Instant.Kind.MUTE) {
            am.adjustStreamVolume(stream, a.value == 1 ? AudioManager.ADJUST_MUTE : AudioManager.ADJUST_UNMUTE, 0);
            return am.isStreamMute(stream) ? "Media sound off." : "Media sound on.";
        }
        int step = Math.max(1, Math.round(max / 10f));
        int want = a.kind == Instant.Kind.VOLUME ? Math.round(a.value * max / 100f) : am.getStreamVolume(stream) + a.value * step;
        want = Math.max(am.getStreamMinVolume(stream), Math.min(max, want));
        am.setStreamVolume(stream, want, 0);
        int got = am.getStreamVolume(stream); // (Android may hold it lower, to spare the ears with headphones)
        return "Media volume " + (got == want && a.kind == Instant.Kind.VOLUME ? a.value : Math.round(got * 100f / max)) + "%.";
    }

    // ------------------------------------------------------------------ Wi-Fi and Bluetooth

    private static String radio(Context c, String chat, boolean wifi, boolean on) throws Exception {
        final String name = wifi ? "Wi-Fi" : "Bluetooth", now = on ? " on." : " off.";
        if (isOn(c, wifi) == on) return name + " is already" + now;
        boolean helper = Hidden.setUp(c) && Hidden.alive(c); // (never started for this: that can take a while, and needs Wi-Fi)
        if (helper) {
            String to = on ? "enable" : "disable";
            Hidden.exec(c, wifi ? "cmd wifi set-wifi-enabled " + to + "d || svc wifi " + to
                    : "cmd bluetooth_manager " + to + " || svc bluetooth " + to, 10);
            for (int i = 0; i < 50 && isOn(c, wifi) != on; i++) Thread.sleep(100);
            if (isOn(c, wifi) == on) return name + now;
        }
        Intent i = new Intent(wifi ? Settings.Panel.ACTION_WIFI : on && Events.bluetoothAllowed(c)
                ? BluetoothAdapter.ACTION_REQUEST_ENABLE : Settings.ACTION_BLUETOOTH_SETTINGS);
        if (i.resolveActivity(c.getPackageManager()) == null) i = new Intent(wifi ? Settings.ACTION_WIFI_SETTINGS : Settings.ACTION_BLUETOOTH_SETTINGS);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        String not = Foreground.launch(c, i, "Open the " + name + " switch", chat);
        if (not != null) return name + " wasn't switched: it needed your tap.";
        return "Android has you switch " + name + " yourself, so here it is." + (helper ? "" : Hidden.setUp(c)
                ? " Background mode isn't running now; once it is, I can do it at once."
                : " With background mode set up in Settings, I can do it at once.");
    }

    private static boolean isOn(Context c, boolean wifi) {
        if (wifi) return c.getSystemService(WifiManager.class).isWifiEnabled();
        BluetoothManager m = c.getSystemService(BluetoothManager.class);
        BluetoothAdapter b = m == null ? null : m.getAdapter();
        return b != null && b.isEnabled();
    }
}

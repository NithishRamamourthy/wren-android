package dev.nithish.wren;

import android.annotation.SuppressLint;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioRecordingConfiguration;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * "Hey Wren" (Settings → Voice, off at first): heard on the phone itself, by a small keyword model (Zipformer, 3.3 M
 * parameters, Apache-2.0) that sherpa-onnx runs in a helper of its own (native/wake.c, in the APK as libwrenwake.so).
 * No sound leaves the phone for it, and none is kept: the helper has about a second of it in memory, and answers only
 * "heard" or nothing. What is said after it goes to the voice input chosen in Settings, as when the mic is tapped.
 *
 * It needs phone control: Android lets an app that isn't in front use the microphone only through such a service, and
 * the bubble is where the answer shows. The microphone is open only while it can be meant for Wren (WakeRules): not
 * while Wren listens or speaks, in a call, while another app records, in battery saver, or, unless the user chose
 * that too, with the phone locked or dark. For that last one CoreService runs with the microphone's type, since
 * Android gives phone control's service the microphone only while the screen is on.
 *
 * sherpa-onnx's libraries are Parakeet's (Parakeet.libs), downloaded once for both; the model lies beside them, out of
 * reach of the agents' Linux, each file checked against its own SHA-256.
 */
final class WakeWord {
    static final String LICENSE = "Apache-2.0";
    private static final String MODEL_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/kws-models/"
            + "sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01.tar.bz2";
    private static final String MODEL_SHA = "f170013b4716e41b62b9bfd809687c207cef798ef9bc6534d524e17af9b6561a";
    private static final long MODEL_SIZE = 17626723L;
    /** The files the helper loads, from that archive: name, SHA-256. */
    private static final String[][] FILES = {
            {"encoder.int8.onnx", "1e721676515bcd42a186979733981213c66c80db680e1cc582dfedf3be76e678"},
            {"decoder.int8.onnx", "e40ff43297abe815e8898494c17e71bba2152d9d40fa3eb803f75d0f7533329a"},
            {"joiner.int8.onnx", "eae9da0c7e1e6c6a3f4cc42d167899c388f6c6701b94cb96320e4f55df79624c"},
            {"tokens.txt", "fd2ded4050a55d2b1578870ba8697d02371980217806b7558bd0a5cc60f3ba53"}};
    /**
     * "Hey Wren" the ways the model may write it down (its own word pieces; "wren" sounds like "ren"). Measured with
     * 400 computer-made voices: with these five it heard about four in five, and nothing else in an hour of speech.
     */
    private static final String KEYWORDS = "\u2581HE Y \u2581W RE N\n\u2581HE Y \u2581RE N\n\u2581HE Y \u2581RI N\n"
            + "\u2581HE Y \u2581RE N N\n\u2581HE Y \u2581W RE N N";
    private static final String THRESHOLD = "0.05";
    /** What is looked at once in a while anyway: nothing tells when Wren's own voice or a call has ended. */
    private static final long LOOK_MS = 1000;
    /** CoreService's holder, while it is also listened for with the screen off. */
    private static final String HOLDER = "wake";
    private static final int RATE = 16000, BLOCK = 2560; // 80 ms

    private static final Handler main = new Handler(Looper.getMainLooper());

    private WakeWord() {
    }

    // ------------------------------------------------------------------ files

    private static File dir(Context c) {
        return new File(c.getNoBackupFilesDir(), "wake");
    }

    static boolean modelReady(Context c) {
        for (String[] f : FILES) if (!new File(dir(c), f[0]).isFile()) return false;
        return true;
    }

    static boolean downloaded(Context c) {
        return modelReady(c) && Parakeet.libsReady(c);
    }

    /** What is still to download. */
    static long missing(Context c) {
        return (modelReady(c) ? 0 : MODEL_SIZE) + (Parakeet.libsReady(c) ? 0 : Parakeet.LIB_SIZE);
    }

    /** A download goes on, and how the last one ended; they outlive the screen. */
    static volatile boolean busy;
    static volatile String failed;

    /** Fetches what is missing, then done (main thread), whatever came of it (failed). */
    static void download(Context c, Runnable done) {
        if (busy) return;
        busy = true;
        failed = null;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            String err;
            synchronized (OnPhone.DOWNLOADS) { // (one download at a time, Parakeet's and the models' included)
                err = Parakeet.getLibs(app);
                if (err == null && !modelReady(app)) {
                    err = OnPhone.get(app, "wake-model", MODEL_URL, MODEL_SHA);
                    if (err == null) err = take(app);
                }
            }
            failed = err;
            busy = false;
            main.post(() -> {
                fails = 0;
                sync(app);
                done.run();
            });
        }, "wake-download").start();
    }

    /** Moves the model out of Linux's reach, each file checked on the way. */
    private static String take(Context c) {
        File from = new File(Linux.root(c), "root/.wren/onphone/wake/model"), to = dir(c), fresh = new File(to.getParentFile(), "wake.new");
        Linux.deleteTree(fresh);
        try {
            if (!fresh.mkdirs()) return c.getString(R.string.parakeet_model_mismatch);
            for (String[] f : FILES) {
                java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
                try (InputStream in = new FileInputStream(new File(from, f[0]));
                     OutputStream out = new FileOutputStream(new File(fresh, f[0]))) {
                    byte[] b = new byte[65536];
                    int n;
                    while ((n = in.read(b)) > 0) {
                        md.update(b, 0, n);
                        out.write(b, 0, n);
                    }
                }
                StringBuilder hex = new StringBuilder();
                for (byte x : md.digest()) hex.append(String.format("%02x", x));
                if (!hex.toString().equals(f[1])) return c.getString(R.string.parakeet_model_mismatch);
            }
            Linux.deleteTree(to);
            return fresh.renameTo(to) ? null : c.getString(R.string.parakeet_model_mismatch);
        } catch (Exception e) {
            return String.valueOf(e.getMessage());
        } finally {
            Linux.deleteTree(fresh);
            Linux.deleteTree(from.getParentFile());
        }
    }

    /** Switched off and removed (main thread). The libraries stay while Parakeet's model needs them. */
    static void delete(Context c, Runnable done) {
        final Context app = c.getApplicationContext();
        Prefs.setWakeWord(app, false);
        sync(app);
        new Thread(() -> {
            Linux.deleteTree(dir(app));
            if (!Parakeet.downloaded(app)) Parakeet.deleteLibs(app);
            failed = null;
            main.post(done);
        }, "wake-delete").start();
    }

    // ------------------------------------------------------------------ whether it listens

    private static Context app;
    private static BroadcastReceiver changes;
    private static AudioManager.AudioRecordingCallback recorders;
    private static WakeRules.Rest rest = WakeRules.Rest.OFF;
    /** Switched on, and everything it needs is on the phone (as of the last sync). */
    private static boolean ready;
    private static volatile Hearing hearing;
    private static int fails;
    private static long heardAt, failedUntil;
    /** The helper's last words when it broke off, for the settings; null: none. */
    static volatile String problem;

    /** Why it doesn't listen now (NONE: it does), for the settings. */
    static WakeRules.Rest state() {
        return rest;
    }

    /** The setting, phone control or a permission changed, or Wren started: listens, or stops (main thread). */
    static void sync(Context c) {
        app = c.getApplicationContext();
        ready = Prefs.wakeWord(app) && downloaded(app);
        boolean want = ready && Voice.micAllowed(app) && control();
        if (want) watch();
        else unwatch();
        hold(want && WakeRules.whileLocked(Prefs.wakeLocked(app), Prefs.assistUnlockedOnly(app)));
        look();
    }

    private static boolean control() {
        return WrenCore.get().localScreen() != null;
    }

    private static void watch() {
        if (changes != null) return;
        changes = new BroadcastReceiver() {
            @Override
            public void onReceive(Context x, Intent i) {
                look();
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        app.registerReceiver(changes, f); // (system broadcasts only)
        recorders = new AudioManager.AudioRecordingCallback() {
            @Override
            public void onRecordingConfigChanged(java.util.List<AudioRecordingConfiguration> all) {
                look();
            }
        };
        app.getSystemService(AudioManager.class).registerAudioRecordingCallback(recorders, main);
    }

    private static void unwatch() {
        main.removeCallbacks(LOOK);
        fails = 0;
        failedUntil = 0;
        if (changes == null) return;
        try {
            app.unregisterReceiver(changes);
        } catch (Exception ignored) {
        }
        changes = null;
        app.getSystemService(AudioManager.class).unregisterAudioRecordingCallback(recorders);
        recorders = null;
    }

    /** With the screen off only a service of the microphone's type hears; its notice says what for. */
    private static void hold(boolean on) {
        if (on) CoreService.need(app, CoreService.Why.LIVE, HOLDER, app.getString(R.string.wake_notice));
        else CoreService.release(app, CoreService.Why.LIVE, HOLDER);
    }

    /** CoreService runs for this: its notice says so. */
    static boolean held() {
        return CoreService.holders(CoreService.Why.LIVE).contains(HOLDER);
    }

    private static final Runnable LOOK = WakeWord::look;

    private static void look() {
        main.removeCallbacks(LOOK);
        if (app == null) return;
        final PowerManager power = app.getSystemService(PowerManager.class);
        final AudioManager audio = app.getSystemService(AudioManager.class);
        final Hearing h = hearing;
        WakeRules.Now n = new WakeRules.Now();
        n.on = Prefs.wakeWord(app);
        if (n.on) {
            n.model = ready;
            n.allowed = Voice.micAllowed(app);
            n.control = control();
            n.screenOn = power.isInteractive();
            n.locked = app.getSystemService(KeyguardManager.class).isKeyguardLocked();
            n.saver = power.isPowerSaveMode();
            n.call = audio.getMode() != AudioManager.MODE_NORMAL;
            // (remote: the user talks to their watch, and those words aren't for the phone)
            n.busy = Voice.listening() || Voice.remote || Voice.isSpeaking() || LiveTalk.on() || MicServer.recording();
            n.other = othersRecord(audio, h);
            n.alsoLocked = Prefs.wakeLocked(app);
            n.unlockedOnly = Prefs.assistUnlockedOnly(app);
            if (held() && !WakeRules.whileLocked(n.alsoLocked, n.unlockedOnly)) hold(false); // ("only when unlocked" came on)
        }
        rest = WakeRules.rest(n);
        if (rest == WakeRules.Rest.NONE) {
            if (h == null && SystemClock.elapsedRealtime() >= failedUntil) {
                hearing = new Hearing(!n.screenOn);
                hearing.start();
            }
        } else letGo();
        // (dark, and not listened for then: the screen coming on is a broadcast)
        if (changes != null && (n.screenOn || rest != WakeRules.Rest.LOCKED)) main.postDelayed(LOOK, LOOK_MS);
    }

    /** Another app has the microphone: Android would give one of the two silence. */
    private static boolean othersRecord(AudioManager audio, Hearing h) {
        int mine = h == null ? 0 : h.session;
        for (AudioRecordingConfiguration r : audio.getActiveRecordingConfigurations()) {
            if (h != null && r.getClientAudioSessionId() == mine) continue;
            if (r.getClientAudioSource() == HOTWORD) continue; // (the phone's own assistant waiting for its word, always)
            return true;
        }
        return false;
    }

    /** MediaRecorder.AudioSource.HOTWORD, which isn't in the public API. */
    private static final int HOTWORD = 1999;

    /** Lets go of the microphone at once: something else in Wren is about to listen. look() takes it again (main thread). */
    static void letGo() {
        Hearing h = hearing;
        hearing = null;
        if (h != null) h.end();
    }

    /** "Hey Wren" was heard (main thread). */
    private static void heard(Hearing h) {
        if (hearing != h) return; // (let go meanwhile)
        long now = SystemClock.elapsedRealtime();
        if (now - heardAt < 2000) return;
        heardAt = now;
        look(); // (as things stand now, not at the last look)
        final ScreenLayer screen = WrenCore.get().localScreen();
        if (rest != WakeRules.Rest.NONE || screen == null) return;
        letGo();
        PowerManager power = app.getSystemService(PowerManager.class);
        long wait = 0;
        if (!power.isInteractive()) { // the screen comes on, as for any assistant: the bubble shows that it listens
            @SuppressWarnings("deprecation")
            PowerManager.WakeLock on = power.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                    | PowerManager.ACQUIRE_CAUSES_WAKEUP, "wren:wake");
            on.acquire(5000);
            wait = 400;
        }
        try {
            app.getSystemService(android.os.Vibrator.class).vibrate(android.os.VibrationEffect.createOneShot(30,
                    android.os.VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (RuntimeException ignored) {
        }
        main.postDelayed(screen::wake, wait);
    }

    /** The helper broke off (main thread): again in a while, a few times. */
    private static void broke(Hearing h, String why) {
        if (hearing != h) return;
        hearing = null;
        problem = why;
        long wait = WakeRules.again(++fails);
        failedUntil = wait < 0 ? Long.MAX_VALUE : SystemClock.elapsedRealtime() + wait;
    }

    // ------------------------------------------------------------------ the microphone and the helper

    /** One stretch of listening: the microphone's sound goes to the helper, on a thread of its own. */
    private static final class Hearing extends Thread {
        private volatile boolean on = true;
        private volatile AudioRecord mic;
        private volatile Process helper;
        volatile int session;
        private final boolean dark;

        Hearing(boolean dark) {
            super("wake-word");
            this.dark = dark;
        }

        void end() {
            on = false;
            AudioRecord r = mic;
            if (r != null) try {
                r.stop(); // (a read that waits returns)
            } catch (IllegalStateException ignored) {
            }
            Process p = helper;
            if (p != null) p.destroy();
        }

        @Override
        public void run() {
            String why = null;
            PowerManager.WakeLock awake = null;
            try {
                File log = new File(app.getCacheDir(), "wake.log");
                ProcessBuilder pb = new ProcessBuilder(app.getApplicationInfo().nativeLibraryDir + "/libwrenwake.so",
                        dir(app).getAbsolutePath(), Parakeet.SHERPA, THRESHOLD, KEYWORDS, Parakeet.libDir(app).getAbsolutePath()).redirectError(log);
                pb.environment().put("LD_LIBRARY_PATH", Parakeet.libDir(app).getAbsolutePath() + ":/system/lib64");
                final Process p = pb.start();
                helper = p;
                final BufferedReader said = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8));
                String first = said.readLine();
                if (!on) return;
                if (first == null || !first.startsWith("READY")) {
                    why = first == null ? OnPhone.tail(log) : first.replaceFirst("^ERROR ", "");
                    return;
                }
                Thread ears = new Thread(() -> {
                    try {
                        for (String l; (l = said.readLine()) != null; ) if (l.equals("WAKE")) main.post(() -> heard(this));
                    } catch (java.io.IOException ignored) { // (it ended)
                    }
                }, "wake-heard");
                ears.start();
                if (dark) { // (the screen is off: the phone would doze off between two reads)
                    awake = app.getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wren:wake-word");
                    awake.acquire(6 * 60 * 60_000L);
                }
                why = pump(p.getOutputStream());
            } catch (Exception e) {
                why = String.valueOf(e.getMessage());
            } finally {
                AudioRecord r = mic;
                mic = null;
                if (r != null) r.release();
                Process p = helper;
                if (p != null) p.destroy();
                if (awake != null && awake.isHeld()) awake.release();
                final String w = why;
                if (on) main.post(() -> broke(this, w == null || w.isEmpty() ? "?" : w));
            }
        }

        @SuppressLint("MissingPermission") // (looked at before: a permission taken away since is an exception)
        private String pump(OutputStream out) throws java.io.IOException {
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            AudioRecord r = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, RATE * 2)); // (a second: the CPU may sleep through most of it)
            mic = r;
            if (r.getState() != AudioRecord.STATE_INITIALIZED) return "microphone";
            session = r.getAudioSessionId();
            r.startRecording();
            byte[] b = new byte[BLOCK];
            long good = SystemClock.elapsedRealtime() + 60_000;
            while (on) {
                int n = r.read(b, 0, BLOCK);
                if (!on) break;
                if (n < 0) return "microphone " + n;
                out.write(b, 0, n);
                out.flush();
                if (good != 0 && SystemClock.elapsedRealtime() > good) { // it goes well: earlier failures don't count
                    good = 0;
                    main.post(() -> {
                        if (hearing != this) return;
                        fails = 0;
                        problem = null;
                    });
                }
            }
            return null;
        }
    }
}

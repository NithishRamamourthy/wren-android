package dev.nithish.wren;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.InputStreamReader;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Replies read aloud by George, on this phone: a British voice of Kokoro 1.0 (Apache-2.0), run by sherpa-onnx. Free, with
 * no account, and what is read never leaves the phone. English only: a reply in another language is read by the phone's
 * voice. As with Parakeet, Wren downloads the voice and sherpa-onnx's libraries (the same ones, once for all), copies them
 * out of the agents' Linux, each file checked against its own SHA-256, and runs them in a helper of its own (native/tts.c,
 * in the APK as libwrentts.so): its 0.6 GB and a crash stay out of Wren's process.
 *
 * Kokoro makes a piece whole before any of it can be heard. So the first piece is short, and the ones after it grow, each
 * made while the one before it plays (CloudSpeech, which does the playing and Stop too).
 */
final class George implements CloudSpeech.Source {
    static final George VOICE = new George();
    static final String NAME = "George", LICENSE = "Apache-2.0";
    private static final String URL = "https://huggingface.co/csukuangfj/kokoro-multi-lang-v1_0/resolve/8da34122463e59320677a45b8b86ff182ba07c82/";
    /** The voice's files: name, size, SHA-256. (The small int8 model isn't faster on a phone's cores, and he sounds less like himself.) */
    private static final String[][] FILES = {
            {"tokens.txt", "687", "6ebb6bb288f20f3ae8d004d3c2ca27697da27c037d75e81a60e2a6a663f95425"},
            {"lexicon-gb-en.txt", "6366635", "c4cbb37316f62210dff52718a7afcaae24f50c032cc75ab47ae67b831d1049e7"},
            {"voices.bin", "28200960", "1c5a5b983d3d50d8586d437a51f3faa2da7919ce76a013c081e65671a3447c29"},
            {"model.onnx", "325560556", "b40f62b166ac8164b0627ef48a0b358eda0985e272fb03ef5252e7206305da11"}};
    /** George among Kokoro's voices, and his pace: as in WingMode. */
    private static final String SPEAKER = "26", SPEED = "0.95", THREADS = "4";
    /** Unloaded this long after its last use. */
    private static final long IDLE_MS = 5 * 60_000;

    private static final Handler main = new Handler(Looper.getMainLooper());

    private George() {
    }

    // ------------------------------------------------------------------ files

    /** Where the downloads land, in Wren's Linux. */
    private static File dir(Context c) {
        try {
            return LinuxPath.file(Linux.root(c), OnPhone.DIR + "/george");
        } catch (java.io.IOException e) { // (a link: what it leads to is no download of ours)
            return new File(c.getNoBackupFilesDir(), "no-george");
        }
    }

    /** The files the helper loads, out of Linux's reach (and out of Android's backups). */
    static File modelDir(Context c) {
        return new File(c.getNoBackupFilesDir(), "george");
    }

    static boolean modelReady(Context c) {
        for (String[] f : FILES) if (!new File(modelDir(c), f[0]).isFile()) return false;
        return true;
    }

    static boolean downloaded(Context c) {
        return modelReady(c) && Parakeet.libsReady(c);
    }

    static long size() {
        long n = Parakeet.LIB_SIZE;
        for (String[] f : FILES) n += Long.parseLong(f[1]);
        return n;
    }

    /** Bytes downloaded so far, of size(). */
    static long progress(Context c) {
        long n = Parakeet.libProgress(c);
        for (String[] f : FILES) {
            if (new File(modelDir(c), f[0]).isFile()) n += Long.parseLong(f[1]);
            else n += Math.max(new File(dir(c), f[0]).length(), new File(dir(c), f[0] + ".part").length());
        }
        return n;
    }

    /** Room the download needs on top of what it fetches: the largest file is there twice while it's copied. */
    static long copyRoom() {
        return Long.parseLong(FILES[3][1]);
    }

    /** The download in progress, and how the last one ended; they outlive the screen. */
    static volatile boolean busy, cancelled;
    static volatile String failed;

    /** Fetches what's missing, in the background. One download on the phone at a time: it waits for the others'. */
    static void download(Context c) {
        if (busy) return;
        busy = true;
        failed = null;
        cancelled = false;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            String err = fetch(app);
            if (err != null && !cancelled) failed = err;
            busy = false;
        }, "george-download").start();
    }

    private static String fetch(Context c) {
        synchronized (OnPhone.DOWNLOADS) {
            if (cancelled) return null;
            String err = Parakeet.getLibs(c);
            for (String[] f : FILES) {
                if (err != null || cancelled) return err;
                File to = new File(modelDir(c), f[0]), got = new File(dir(c), f[0]);
                if (to.isFile()) continue;
                if (!got.isFile()) err = OnPhone.get(c, "george", URL + f[0], f[2], f[0]);
                if (err == null) err = Parakeet.take(c, got, to, f, () -> cancelled);
            }
            return err;
        }
    }

    /** Stops the download (in the background: it waits on Wren's Linux); what is there already stays for the next try. */
    static void cancelDownload(Context c) {
        cancelled = true;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try { // (as Parakeet's: curl first, then the script; the [x] keeps each pattern from matching this command)
                Linux.exec(app, "pkill -f '[c]url -sSfL --retry 3 .*/onphone/george/' ; pkill -f '[o]nphone-get george'", 10);
            } catch (Exception ignored) {
            }
        }, "george-cancel").start();
    }

    /** Remove: the helper stops and his files go; the phone's voice reads from then on. The libraries stay while something needs them. */
    static void delete(Context c, Runnable done) {
        final Context app = c.getApplicationContext();
        if ("george".equals(Prefs.speechEngine(app))) {
            Voice.stopSpeaking();
            Prefs.setSpeechEngine(app, "phone");
        }
        new Thread(() -> {
            synchronized (HELPER) {
                stop();
                Linux.deleteTree(dir(app));
                Linux.deleteTree(modelDir(app));
                Parakeet.dropLibs(app);
            }
            failed = null;
            main.post(done);
        }, "george-delete").start();
    }

    // ------------------------------------------------------------------ the helper

    /** Its pipe is used by one piece at a time: whoever talks to it or ends it holds this. */
    private static final Object HELPER = new Object();
    private static Process proc;
    private static DataOutputStream toHelper;
    private static DataInputStream fromHelper;
    private static volatile English english;
    private static volatile boolean preparing;
    private static volatile long lastUsed;

    private static File log(Context c) {
        return new File(c.getCacheDir(), "george.log");
    }

    private static English english(Context c) throws Exception {
        English e = english;
        if (e == null) synchronized (George.class) {
            e = english;
            if (e == null) english = e = new English(new InputStreamReader(
                    new FileInputStream(new File(modelDir(c), "lexicon-gb-en.txt")), StandardCharsets.UTF_8));
        }
        return e;
    }

    /** The helper running with the voice loaded; throws with its own words when it can't. Holds HELPER. */
    private static void ensure(Context c) throws Exception {
        if (proc != null && proc.isAlive()) return;
        stop();
        ProcessBuilder pb = new ProcessBuilder(c.getApplicationInfo().nativeLibraryDir + "/libwrentts.so", modelDir(c).getAbsolutePath(),
                THREADS, Parakeet.SHERPA, SPEAKER, SPEED, Parakeet.libDir(c).getAbsolutePath()).redirectError(log(c)); // (a fresh log each start)
        pb.environment().put("LD_LIBRARY_PATH", Parakeet.libDir(c).getAbsolutePath() + ":/system/lib64");
        proc = pb.start();
        toHelper = new DataOutputStream(new BufferedOutputStream(proc.getOutputStream()));
        fromHelper = new DataInputStream(new java.io.BufferedInputStream(proc.getInputStream(), 65536));
        String first = line(c, 60);
        if (!first.startsWith("READY")) throw broke(c, first);
    }

    /** The helper's next line; one that hangs is ended after that long, and then says nothing more. */
    @SuppressWarnings("deprecation") // (readLine: these lines are ASCII)
    private static String line(Context c, int seconds) throws Exception {
        final Process p = proc;
        final Runnable late = p::destroyForcibly;
        main.postDelayed(late, seconds * 1000L);
        try {
            String l = fromHelper.readLine();
            return l == null ? "" : l;
        } finally {
            main.removeCallbacks(late);
        }
    }

    private static Exception broke(Context c, String said) {
        String why = (said.replaceFirst("^ERROR ", "") + " " + OnPhone.tail(log(c))).trim();
        stop();
        return new Exception(why.isEmpty() ? "it stopped" : why);
    }

    /** The helper ends (its stdin closed is its sign), and its memory is free again. Holds HELPER. */
    private static void stop() {
        Process p = proc;
        proc = null;
        english = null;
        if (p == null) return;
        try {
            toHelper.close();
        } catch (Exception ignored) {
        }
        try {
            if (!p.waitFor(2, TimeUnit.SECONDS)) p.destroyForcibly();
        } catch (InterruptedException e) {
            p.destroyForcibly();
        }
    }

    private static final Runnable IDLE = () -> {
        if (SystemClock.elapsedRealtime() - lastUsed < IDLE_MS) return;
        new Thread(() -> {
            synchronized (HELPER) {
                if (SystemClock.elapsedRealtime() - lastUsed >= IDLE_MS) stop();
            }
        }, "george-stop").start();
    };

    private static void touch() {
        lastUsed = SystemClock.elapsedRealtime();
        main.removeCallbacks(IDLE);
        main.postDelayed(IDLE, IDLE_MS + 1000);
    }

    /** Loads the voice ahead of the reply (the user has begun to talk, say), so that he starts sooner. */
    static void prepare(Context c) {
        if (preparing || !"george".equals(Prefs.speechEngine(c)) || !downloaded(c)) return;
        preparing = true;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                english(app);
                synchronized (HELPER) {
                    ensure(app);
                }
            } catch (Exception ignored) { // (it shows when there is something to read)
            } finally {
                preparing = false;
                touch();
            }
        }, "george-prepare").start();
    }

    // ------------------------------------------------------------------ speaking (CloudSpeech)

    /** English is his; anything else is the phone's. After what the phone's voice still reads: he doesn't talk over it. */
    @Override
    public boolean reads(Context c, String text) throws Exception {
        for (int quiet = 0; quiet < 2; ) {
            final boolean[] phone = {false};
            final CountDownLatch asked = new CountDownLatch(1);
            main.post(() -> {
                phone[0] = Voice.phoneSpeaking();
                asked.countDown();
            });
            asked.await();
            quiet = phone[0] ? 0 : quiet + 1;
            if (quiet < 2) Thread.sleep(phone[0] ? 200 : 60);
        }
        if (english(c).mostlyEnglish(text)) return true;
        java.util.Locale l = Voice.detectLanguage(c, text); // (names, say: English after all, or too short to tell)
        return l == null || "en".equals(l.getLanguage());
    }

    @Override
    public List<String> pieces(String text) {
        return SpeechText.growing(text);
    }

    @Override
    public byte[] audio(Context c, String text) throws Exception {
        byte[] sounds = english(c).sounds(text).getBytes(StandardCharsets.UTF_8);
        synchronized (HELPER) {
            touch();
            try {
                ensure(c);
                toHelper.writeInt(Math.max(1, sounds.length));
                if (sounds.length == 0) toHelper.write('\n'); // (nothing to say in it, a line of signs: silence)
                toHelper.write(sounds);
                toHelper.flush();
                String[] said = line(c, 120).split(" ");
                if (said.length != 3 || !said[0].equals("PCM")) throw broke(c, String.join(" ", said));
                byte[] pcm = new byte[Integer.parseInt(said[2])];
                fromHelper.readFully(pcm);
                return SpeechText.wav(pcm, Integer.parseInt(said[1]));
            } catch (java.io.IOException e) { // (a broken pipe: it ended)
                throw broke(c, "");
            } finally {
                touch();
            }
        }
    }

    @Override
    public int failed() {
        return R.string.george_failed;
    }
}

package dev.nithish.wren;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.StringJoiner;

/** Cases for English (George's words to sounds). Run by tools/english-test.sh; with Kokoro's folder given, on its real list too. */
public final class EnglishTest {
    private static int failed, n;

    private static void is(String what, Object got, Object want) {
        n++;
        if (got.equals(want)) return;
        failed++;
        System.out.println("FAIL " + what + ": " + got + ", not " + want);
    }

    private static String said(String text) {
        StringJoiner j = new StringJoiner(" ");
        for (Object p : English.parts(text)) j.add(p.toString());
        return j.toString();
    }

    public static void main(String[] args) throws Exception {
        String[][] numbers = {{"It costs $51.25.", "It costs fifty one dollars and twenty five ."}, {"$1", "one dollar"},
                {"£1.05", "one pound and five"}, {"$20.00", "twenty dollars"}, {"at 3:45 PM", "at three forty five PM"}, {"at 9:05", "at nine oh five"},
                {"at 3:00 pm", "at three pm"}, {"at 7:00", "at seven o'clock"}, {"12 January 2027", "twelve January twenty twenty seven"},
                {"in 1905", "in nineteen oh five"}, {"in 2000", "in two thousand"}, {"1,234 files", "one thousand two hundred and thirty four files"},
                {"version 0.2.1", "version zero point two dot one"}, {"the 21st", "the twenty first"}, {"30th", "thirtieth"}, {"50%", "fifty percent"},
                {"24°C", "twenty four degrees C"}, {"007", "zero zero seven"}, {"9999999999999", "nine nine nine nine nine nine nine nine nine nine nine nine nine"},
                {"zakupy.txt", "zakupy dot txt"}, {"Open WhatsApp, GitHub", "Open Whats App , Git Hub"}, {"me@site.com", "me at site dot com"},
                {"Done - it’s saved", "Done — it's saved"}, {"One.\nTwo\nthree", "One . Two , three"}, {"All set 🎉👍🏽!", "All set !"}, {"", ""}};
        for (String[] c : numbers) is(c[0], said(c[0]), c[1]);

        English e = new English(new StringReader("wing w ˈ ɪ ŋ\nmode m ˈ Q d\nrename ɹ i ː n ˈ A m\nwhat w ˈ ɒ t\nt t ˈ i ː\nx ˈ ɛ k s\n"));
        String[][] words = {{"Wingmode", "wˈɪŋmˌQd"}, {"renamed", "ɹiːnˈAmd"}, {"whats", "wˈɒts"}, {"txt!", "tˈiː ˈɛks tˈiː!"}, {"Spotify", "spˈɒtɪfi"},
                {"Marta", "mˈɑːtə"}, {"Rithish", "ɹˈɪθɪʃ"}, {", what", "wˈɒt"}, {"'s", ""}};
        for (String[] c : words) is(c[0], e.sounds(c[0]), c[1]);
        for (String w : new String[]{"Zażółć", "Xiomara", "Kubernetes", "naïve", "Oyelaran", "Marta's"}) is(w + " has a sound", e.sounds(w).length() > 2, true);
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < 40; i++) digits.append("99999999999999999 rename ");
        for (String line : e.sounds(digits.toString()).split("\n")) is("a line fits the voice", line.length() <= English.MOST, true);
        is("nothing English", e.mostlyEnglish("Oui, bien reçu"), false);

        if (args.length > 0) real(args[0]);
        System.out.println(failed == 0 ? "English: all passed (" + n + ")" : failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    /** With the list George really uses: every sound is one the voice knows, and which languages are taken for English. */
    private static void real(String dir) throws Exception {
        long t = System.nanoTime();
        English e = new English(Files.newBufferedReader(Paths.get(dir, "lexicon-gb-en.txt"), StandardCharsets.UTF_8));
        System.out.println("the list loads in " + (System.nanoTime() - t) / 1_000_000 + " ms");
        java.util.Set<Integer> known = new java.util.HashSet<>();
        for (String l : Files.readAllLines(Paths.get(dir, "tokens.txt"), StandardCharsets.UTF_8)) known.add(l.codePointAt(0));
        for (String s : new String[]{"Nithish, Wingmode built fine: cargo test passed; 32 tests, 0 failed!", "Xylophone Czech schnitzel, Vijay Ghosh & Zoë's café…",
                "Priya's train (platform 3) leaves at 6:05 — hurry?", "Quokka Woolloomooloo Parramatta Oyelaran wrench yacht Jörg"}) {
            String got = e.sounds(s);
            System.out.println(s + "\n   " + got);
            got.codePoints().forEach(p -> is("known sound " + new String(Character.toChars(p)), known.contains(p), true));
        }
        for (String s : new String[]{"Your next ferry leaves at 4:10 PM from Circular Quay.", "Done.", "OK", "I sent the message to Priya on WhatsApp."})
            is(s, e.mostlyEnglish(s), true);
        for (String s : new String[]{"Bonjour, votre train part à dix heures.", "Ich habe die Nachricht an Anna geschickt.", "He enviado el mensaje a tu madre.",
                "Wysłałem wiadomość do Marty.", "Pesan sudah dikirim ke ibu kamu.", "Ho inviato il messaggio a tua madre, tutto a posto.", "次の電車は十時です。", "செய்தி அனுப்பப்பட்டது"})
            is(s, e.mostlyEnglish(s), false);
    }
}

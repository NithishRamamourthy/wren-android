package dev.nithish.wren;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * English text to the sounds Kokoro speaks, for George. Kokoro's own word list leaves out what it doesn't know, without
 * a word: names, numbers, "Spotify". A question such as "Pay $51.25 to Marta?" must not lose the part that matters, so
 * here every word gets some sound. Made for WingMode first (crates/wingmode-voice/src/english.rs, Apache-2.0).
 * Plain Java (tools/english-test.sh runs it).
 */
final class English {
    /** Words the list has wrong or misses, and the rules below wouldn't find. */
    private static final String[][] OWN = {{"a", "ɐ"}, {"gmail", "ʤˈiːmˌAl"}, {"json", "ʤˈAsən"}, {"wifi", "wˈIfˌI"},
            {"iphone", "ˈIfˌQn"}};
    /** Kokoro takes at most 510 sounds at once; longer ones are cut between words. */
    static final int MOST = 400;

    private final Map<String, String> words = new HashMap<>(1 << 18);

    /** Kokoro's word list: on each line a word, then its sounds with spaces between them. */
    English(Reader list) throws IOException {
        try (BufferedReader r = new BufferedReader(list, 1 << 16)) {
            for (String l; (l = r.readLine()) != null; ) {
                int s = l.indexOf(' ');
                if (s > 0) words.put(l.substring(0, s), l.substring(s + 1).replace(" ", ""));
            }
        }
        for (String[] o : OWN) words.put(o[0], o[1]);
    }

    /**
     * Whether most words are English ones. "true" can be relied on; a short text full of names is "false" too, so
     * that one is for something else to settle.
     */
    boolean mostlyEnglish(String text) {
        int all = 0, known = 0;
        for (Object p : parts(text)) {
            if (!(p instanceof String)) continue;
            all++;
            if (words.containsKey(((String) p).toLowerCase(Locale.ROOT))) known++;
        }
        return known * 10 >= all * 7;
    }

    /** How text sounds, with the punctuation that makes the pauses; in lines no longer than the voice takes. */
    String sounds(String text) {
        StringBuilder out = new StringBuilder();
        int line = 0;
        for (Object p : parts(text)) {
            if (p instanceof Character) {
                if (out.length() > 0) out.append(p); // (a pause before the first word is none)
                continue;
            }
            String s = word((String) p);
            if (s.isEmpty()) continue;
            if (out.length() > 0) {
                if (out.length() - line + s.length() < MOST) out.append(' ');
                else {
                    out.append('\n');
                    line = out.length();
                }
            }
            out.append(s);
        }
        return out.toString();
    }

    private String word(String word) {
        String low = word.toLowerCase(Locale.ROOT);
        String s = words.get(low);
        if (s == null) s = ending(low);
        if (s != null) return s;
        int letters = 0;
        boolean small = false, vowel = false;
        for (int i = 0; i < low.length(); i++) {
            if (Character.isLetter(low.charAt(i))) letters++;
            vowel |= isVowel(low.charAt(i));
        }
        for (int i = 0; i < word.length(); i++) small |= Character.isLowerCase(word.charAt(i));
        if (letters <= 3 || letters <= 5 && !small || !vowel) return spelled(low);
        s = twoWords(low);
        return s != null ? s : byLetters(low);
    }

    private String known(String stem) {
        return stem.length() > 2 ? words.get(stem) : null;
    }

    /** "renamed", "downloads", "Marta's": a known word and an ending. Null: it isn't. */
    private String ending(String w) {
        if (w.endsWith("s")) {
            boolean own = w.endsWith("'s");
            String stem = w.substring(0, w.length() - (own ? 2 : 1)), s = known(stem);
            if (s == null && own && !stem.isEmpty()) s = word(stem);
            if (s == null) return null;
            return s + (endsIn(s, "szʃʒʧʤ") ? "ɪz" : endsIn(s, "ptkfθ") ? "s" : "z");
        }
        if (w.endsWith("ed")) {
            String s = known(w.substring(0, w.length() - 2));
            if (s == null) s = known(w.substring(0, w.length() - 1));
            if (s == null) return null;
            return s + (endsIn(s, "td") ? "ɪd" : endsIn(s, "pkfsʃʧθ") ? "t" : "d");
        }
        if (!w.endsWith("ing")) return null;
        String stem = w.substring(0, w.length() - 3), s = known(stem);
        if (s == null) s = known(stem + "e");
        return s == null ? null : s + "ɪŋ";
    }

    private static boolean endsIn(String s, String any) {
        return !s.isEmpty() && any.indexOf(s.charAt(s.length() - 1)) >= 0;
    }

    /** "wingmode": two known words written as one; the most even cut wins. */
    private String twoWords(String w) {
        for (int off = 0; off <= w.length(); off++) {
            for (int i : new int[]{w.length() / 2 - off, w.length() / 2 + off}) {
                if (i < 3 || w.length() - i < 3) continue;
                String a = words.get(w.substring(0, i)), b = words.get(w.substring(i));
                if (a != null && b != null) return a + b.replace('ˈ', 'ˌ');
            }
        }
        return null;
    }

    private String spelled(String w) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < w.length(); i++) {
            String s = w.charAt(i) == 'a' ? "ˈA" : words.get(w.substring(i, i + 1)); // (the list has the article, not the letter)
            if (s != null) out.append(out.length() > 0 ? " " : "").append(s);
        }
        return out.toString();
    }

    // ------------------------------------------------------------------ the text as it is said

    /** The words of text as they are said (String), and its pauses (Character). */
    static List<Object> parts(String text) {
        char[] c = new char[text.length()];
        for (int i = 0; i < c.length; i++) c[i] = plain(text.charAt(i));
        List<Object> out = new ArrayList<>();
        for (int i = 0; i < c.length; ) {
            char x = c[i], next = i + 1 < c.length ? c[i + 1] : ' ';
            boolean inside = i > 0 && Character.isLetterOrDigit(c[i - 1]) && Character.isLetterOrDigit(next);
            if (digit(x)) {
                i = number(c, i, "", out);
            } else if ("$£€₹".indexOf(x) >= 0 && digit(next)) {
                i = number(c, i + 1, x == '$' ? "dollar" : x == '£' ? "pound" : x == '€' ? "euro" : "rupee", out);
            } else if (Character.isLetter(x)) {
                int from = i++;
                while (i < c.length && (Character.isLetter(c[i]) || c[i] == '\'' && i + 1 < c.length && Character.isLetter(c[i + 1]))
                        && !(Character.isUpperCase(c[i]) && Character.isLowerCase(c[i - 1]))) i++; // ("WhatsApp": two words)
                out.add(new String(c, from, i - from));
            } else {
                if (x == '.' && inside) out.add("dot");
                else if (".,!?;:…—".indexOf(x) >= 0) out.add(x);
                else if (x == '\n' || x == '(' || x == ')') pause(out, ',');
                else if ((x == '–' || x == '-') && !inside && next == ' ') pause(out, '—');
                else if (x == '@') out.add("at");
                else if (x == '&') out.add("and");
                else if (x == '+') out.add("plus");
                else if (x == '=') out.add("equals");
                else if (x == '%') out.add("percent");
                else if (x == '°') out.add("degrees");
                else if (x == '#') out.add("number");
                else if ((x == '/' || x == '\\') && inside) out.add("slash");
                i++;
            }
        }
        return out;
    }

    /** A pause that isn't written as one, unless there is one already. */
    private static void pause(List<Object> out, char c) {
        if (!out.isEmpty() && out.get(out.size() - 1) instanceof String) out.add(c);
    }

    private static boolean digit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean digitAt(char[] c, int i) {
        return i < c.length && digit(c[i]);
    }

    private static int digitsEnd(char[] c, int i) {
        while (digitAt(c, i)) i++;
        return i;
    }

    /** Says the number at i, an amount of unit if there is one. Returns where it ends. */
    private static int number(char[] c, int start, String unit, List<Object> out) {
        int i = digitsEnd(c, start);
        String whole = new String(c, start, i - start);
        boolean grouped = false;
        while (i < c.length && c[i] == ',' && digitAt(c, i + 1) && digitAt(c, i + 2) && digitAt(c, i + 3) && !digitAt(c, i + 4)) {
            whole += new String(c, i + 1, 3);
            i += 4;
            grouped = true;
        }
        boolean alone = start == 0 || ".:-/".indexOf(c[start - 1]) < 0;
        String said;
        if (unit.isEmpty() && i < c.length && c[i] == ':' && digitAt(c, i + 1) && digitAt(c, i + 2)) {
            int end = digitsEnd(c, i + 1);
            String minutes = new String(c, i + 1, end - i - 1);
            i = end;
            // "3:00 PM" isn't "three o'clock PM"
            String rest = new String(c, i, Math.min(3, c.length - i)).trim().toLowerCase(Locale.ROOT);
            said = spoken(whole) + (!minutes.equals("00") ? minutes.startsWith("0") ? " oh " + spoken(minutes.substring(1)) : " " + spoken(minutes)
                    : rest.startsWith("a") || rest.startsWith("p") ? "" : " o'clock");
        } else if (i < c.length && c[i] == '.' && digitAt(c, i + 1)) {
            int end = digitsEnd(c, i + 1);
            String after = new String(c, i + 1, end - i - 1);
            i = end;
            if (!unit.isEmpty() && after.length() == 2) {
                said = amount(whole, unit);
                if (!after.equals("00")) said += " and " + spoken(after.replaceFirst("^0", ""));
            } else said = spoken(whole) + " point " + oneByOne(after) + (unit.isEmpty() ? "" : " " + unit + "s");
        } else if (!unit.isEmpty()) {
            said = amount(whole, unit);
        } else {
            String ending = new String(c, i, Math.min(2, c.length - i)).toLowerCase(Locale.ROOT);
            boolean endsThere = i + 2 >= c.length || !Character.isLetterOrDigit(c[i + 2]);
            if (endsThere && ending.matches("st|nd|rd|th")) {
                i += 2;
                said = ordinal(whole);
            } else if (alone && !grouped && whole.matches("[12]\\d{3}")) said = year(whole);
            else said = spoken(whole);
        }
        for (String w : said.split(" ")) if (!w.isEmpty()) out.add(w);
        return i;
    }

    private static String amount(String n, String unit) {
        return spoken(n) + " " + unit + (n.equals("1") ? "" : "s");
    }

    private static final String[] ONES = {"zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten",
            "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen"};
    private static final String[] TENS = {"", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"};

    /** A number in words. Very long ones, and those that begin with a zero, digit by digit. */
    private static String spoken(String n) {
        return n.length() > 12 || n.startsWith("0") && !n.equals("0") ? oneByOne(n) : inWords(Long.parseLong(n));
    }

    private static String oneByOne(String n) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n.length(); i++) out.append(i > 0 ? " " : "").append(ONES[n.charAt(i) - '0']);
        return out.toString();
    }

    private static String inWords(long n) {
        if (n < 20) return ONES[(int) n];
        if (n < 100) return and(TENS[(int) n / 10], n % 10, " ");
        if (n < 1000) return and(inWords(n / 100) + " hundred", n % 100, " and ");
        long size = n < 1_000_000 ? 1000 : n < 1_000_000_000 ? 1_000_000 : 1_000_000_000;
        String name = size == 1000 ? " thousand" : size == 1_000_000 ? " million" : " billion";
        return and(inWords(n / size) + name, n % size, n % size < 100 ? " and " : " ");
    }

    private static String and(String head, long rest, String link) {
        return rest == 0 ? head : head + link + inWords(rest);
    }

    private static String year(String n) {
        String a = n.substring(0, 2), b = n.substring(2);
        if (b.equals("00")) return a.endsWith("0") ? spoken(n) : spoken(a) + " hundred";
        if (b.startsWith("0")) return a.equals("20") ? spoken(n) : spoken(a) + " oh " + spoken(b.substring(1));
        return spoken(a) + " " + spoken(b);
    }

    private static String ordinal(String n) {
        String words = spoken(n);
        int cut = words.lastIndexOf(' ') + 1;
        String last = words.substring(cut);
        switch (last) {
            case "one": last = "first"; break;
            case "two": last = "second"; break;
            case "three": last = "third"; break;
            case "five": last = "fifth"; break;
            case "eight": last = "eighth"; break;
            case "nine": last = "ninth"; break;
            case "twelve": last = "twelfth"; break;
            default: last = last.endsWith("y") ? last.substring(0, last.length() - 1) + "ieth" : last + "th";
        }
        return words.substring(0, cut) + last;
    }

    private static boolean isVowel(char c) {
        return "aeiouy".indexOf(c) >= 0;
    }

    private static final String FROM = "áàâäãåāéèêëēėíìîïīóòôöõøōúùûüūñńçćčšśžźżýÿłďťřğşßÁÀÂÄÃÅÉÈÊËÍÎÓÒÔÖÕØÚÙÛÜÑÇČŠŚŽŹŻŁ’";
    private static final String TO = "aaaaaaaeeeeeeiiiiiooooooouuuuunncccsszzzyyldtrgssAAAAAAEEEEIIOOOOOOUUUUNCCSSZZZL'";

    /** The letter without its accent, and a typographic apostrophe as a plain one. */
    private static char plain(char c) {
        int i = c < 0x80 ? -1 : FROM.indexOf(c);
        return i < 0 ? c : TO.charAt(i);
    }

    // ------------------------------------------------------------------ a word nobody listed

    /** Longer spellings first. The sounds of vowels begin with one of VOWELS. */
    private static final String[][] RULES = {{"tion", "ʃən"}, {"igh", "I"}, {"sch", "ʃ"}, {"sh", "ʃ"}, {"ch", "ʧ"}, {"th", "θ"},
            {"ph", "f"}, {"ck", "k"}, {"ng", "ŋ"}, {"qu", "kw"}, {"wh", "w"}, {"gh", "ɡ"}, {"kh", "k"}, {"dh", "d"}, {"bh", "b"},
            {"ee", "iː"}, {"ea", "iː"}, {"ie", "iː"}, {"oo", "uː"}, {"ou", "uː"}, {"ow", "Q"}, {"ai", "A"}, {"ay", "A"}, {"ei", "A"},
            {"ey", "A"}, {"oi", "Y"}, {"oy", "Y"}, {"au", "ɔː"}, {"aw", "ɔː"}, {"ar", "ɑː"}, {"or", "ɔː"}, {"er", "ə"}, {"ir", "ɜː"},
            {"ur", "ɜː"}, {"aa", "ɑː"}, {"a", "a"}, {"b", "b"}, {"d", "d"}, {"e", "ɛ"}, {"f", "f"}, {"g", "ɡ"}, {"h", "h"}, {"i", "ɪ"},
            {"j", "ʤ"}, {"k", "k"}, {"l", "l"}, {"m", "m"}, {"n", "n"}, {"o", "ɒ"}, {"p", "p"}, {"q", "k"}, {"r", "ɹ"}, {"s", "s"},
            {"t", "t"}, {"u", "ʊ"}, {"v", "v"}};
    private static final String VOWELS = "aAeɛiɪIɒɔQɑuʊəɜY";

    /** A name nobody listed, by the usual sound of its letters. */
    private static String byLetters(String w) {
        List<String> sounds = new ArrayList<>();
        int vowels = 0;
        for (int i = 0; i < w.length(); ) {
            char c = w.charAt(i), after = i + 1 < w.length() ? w.charAt(i + 1) : 0;
            int len = 1;
            String s = "";
            if (c == after && !isVowel(c)) { // ("ll", "tt": once)
                i++;
                continue;
            }
            if (c == 'e' && after == 0 && vowels > 0 && !isVowel(w.charAt(i - 1))) break; // (a silent one)
            if (after == 0 && "aiou".indexOf(c) >= 0) s = c == 'a' ? "ə" : c == 'i' ? "i" : c == 'o' ? "Q" : "uː";
            else if (c == 'y') s = after != 0 && isVowel(after) ? "j" : "i";
            else if (c == 'c') {
                if (after == 'h' || after == 'k') len = 2;
                s = after == 'h' ? "ʧ" : after != 0 && "eiy".indexOf(after) >= 0 ? "s" : "k";
            } else if (c == 'w') s = "w";
            else if (c == 'x') s = "ks";
            else if (c == 'z') s = "z";
            else for (String[] r : RULES) {
                if (!w.startsWith(r[0], i)) continue;
                len = r[0].length();
                s = r[1];
                break;
            }
            if (!s.isEmpty()) {
                sounds.add(s);
                if (VOWELS.indexOf(s.charAt(0)) >= 0) vowels++;
            }
            i += len;
        }
        // the stress: the last vowel but one, or but two before a y at the end; else the first
        int stressed = Math.max(0, vowels - (w.endsWith("y") ? 3 : 2)), v = 0;
        StringBuilder out = new StringBuilder();
        for (String s : sounds) {
            if (VOWELS.indexOf(s.charAt(0)) >= 0 && v++ == stressed) out.append('ˈ');
            out.append(s);
        }
        return out.toString();
    }
}

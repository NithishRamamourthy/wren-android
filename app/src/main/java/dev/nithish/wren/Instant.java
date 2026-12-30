package dev.nithish.wren;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Instant commands: which messages are plainly one small thing the phone can do at once (a timer, an alarm, the torch,
 * the volume, Wi-Fi, Bluetooth), without an agent. The whole message has to be the command: anything with more to it,
 * or that could mean something else ("wake me at 7", morning or evening?), is none, and goes to the agent as ever: a
 * wrong instant action is worse than a slow right one. In English only. Plain Java (tools/instant-test.sh runs it on a
 * computer); InstantRun does them.
 */
final class Instant {
    enum Kind { TIMER, ALARM, TORCH, VOLUME, VOLUME_STEP, MUTE, WIFI, BLUETOOTH }

    /** What was asked. */
    static final class Act {
        final Kind kind;
        /** TIMER: seconds; ALARM: minutes after midnight; VOLUME: percent; VOLUME_STEP: 1 or -1; the switches: 1 on, 0 off. */
        final int value;
        /** ALARM: the days it repeats on, by set_alarm's names ("mon,tue"), or "". */
        final String days;

        Act(Kind kind, int value, String days) {
            this.kind = kind;
            this.value = value;
            this.days = days;
        }

        Act(Kind kind, int value) {
            this(kind, value, "");
        }

        @Override
        public String toString() {
            return kind + " " + value + (days.isEmpty() ? "" : " " + days);
        }
    }

    private Instant() {
    }

    /** A command is short: longer than this, there is more to it. */
    private static final int MAX = 100;

    private static final String BEFORE = "(?:(?:hey|hi|ok|okay|wren|please|can you|could you|would you|will you|go ahead and|just|quickly) )*",
            AFTER = "(?: (?:please|thanks|thank you|now|right now|quickly|for me|wren))*";
    private static final Pattern WRAP = Pattern.compile("^" + BEFORE + "(.*?)" + AFTER + "$");

    /** What this message asks for, or null: it's for the agent. now: the phone's time, in minutes after midnight. */
    static Act of(String message, int now) {
        if (message == null || message.length() > MAX || message.trim().indexOf('\n') >= 0) return null;
        Matcher w = WRAP.matcher(plain(message));
        if (!w.find()) return null;
        String s = w.group(1);
        Act a = onOff(s);
        if (a == null) a = volume(s);
        if (a == null) a = timer(s);
        return a != null ? a : alarm(s, now);
    }

    /** Lower case, words and numbers one space apart. What may change the meaning stays, and then nothing matches. */
    static String plain(String message) {
        String s = message.toLowerCase(Locale.ROOT).trim()
                .replaceAll("[\u2010\u2011]", "-").replaceAll("[\u2018\u2019']", "")
                .replaceAll("\\b([ap])\\. ?m\\b\\.?", "$1m")          // "7 a.m."
                .replaceAll("(?<=\\d)\\.(?=\\d\\d ?[ap]m\\b)", ":")    // "7.30 am"
                .replaceAll("[.!?,]+(?= |$)", "")                    // (not the point in 1.5)
                .replaceAll("(?<=\\d)(?=[a-z])|(?<=[a-z])(?=\\d)", " ") // "10min", "7am", "1h30m"
                .replaceAll("(?<=[a-z\\d])-(?=[a-z])", " ")          // "ten-minute", "wi-fi"
                .replaceAll("%", " percent");
        return s.replaceAll("\\s+", " ").trim();
    }

    // ------------------------------------------------------------------ switches

    private static final Map<String, Kind> SWITCHES = new HashMap<>();

    static {
        for (String t : new String[]{"torch", "flashlight", "flash light", "torchlight", "torch light"}) SWITCHES.put(t, Kind.TORCH);
        for (String t : new String[]{"wifi", "wi fi"}) SWITCHES.put(t, Kind.WIFI);
        for (String t : new String[]{"bluetooth", "blue tooth"}) SWITCHES.put(t, Kind.BLUETOOTH);
    }

    private static final String THING = "(?:the |my )?(?:phones? )?(" + String.join("|", SWITCHES.keySet()) + ")";
    private static final Pattern[] ON_OFF = {
            Pattern.compile("(?:turn|switch|put) (?<how>on|off) " + THING),
            Pattern.compile("(?:(?:turn|switch|put) )?" + THING + " (?<how>on|off)"),
            Pattern.compile("(?<how>enable|disable) " + THING)};

    private static Act onOff(String s) {
        for (Pattern p : ON_OFF) {
            Matcher m = p.matcher(s);
            if (!m.matches()) continue;
            String how = m.group("how"), thing = null;
            for (int i = 1; i <= m.groupCount(); i++) if (SWITCHES.containsKey(m.group(i))) thing = m.group(i);
            return new Act(SWITCHES.get(thing), "on".equals(how) || "enable".equals(how) ? 1 : 0);
        }
        return null;
    }

    // ------------------------------------------------------------------ volume

    /** (Not "phone volume" or "ring volume": those are other volumes than the media's.) */
    private static final String VOL = "(?:the |my )?(?:media |music )?volume";
    private static final Pattern
            VOL_TO = Pattern.compile("(?:(?:set|turn|put|change|raise|increase|lower|decrease|reduce) )?" + VOL + " (?:(?:up |down )?(?:to |at ))?(?:the )?([a-z\\d ]+?)( percent)?"),
            VOL_STEP = Pattern.compile("(?:turn (up|down) " + VOL + "|(?:turn )?" + VOL + " (up|down)|(raise|increase|lower|decrease|reduce) "
                    + VOL + ")(?: a bit| a little| a little bit| slightly)?"),
            MUTE = Pattern.compile("(mute|unmute) (?:the |my )?(?:media|music|sound|volume)");

    private static Act volume(String s) {
        Matcher m = MUTE.matcher(s);
        if (m.matches()) return new Act(Kind.MUTE, "mute".equals(m.group(1)) ? 1 : 0);
        m = VOL_STEP.matcher(s);
        if (m.matches()) {
            String how = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
            return new Act(Kind.VOLUME_STEP, Arrays.asList("up", "raise", "increase").contains(how) ? 1 : -1);
        }
        m = VOL_TO.matcher(s);
        if (!m.matches()) return null;
        boolean percent = m.group(2) != null;
        switch (m.group(1)) {
            case "max":
            case "maximum":
            case "full":
                return percent ? null : new Act(Kind.VOLUME, 100);
            case "half":
                return percent ? null : new Act(Kind.VOLUME, 50);
            default:
                Integer n = number(m.group(1));
                // "volume to 5": of 10, of 15 steps, of 100? Only the agent can ask
                if (n == null || n > 100 || !percent && n > 0 && n <= 15) return null;
                return new Act(Kind.VOLUME, n);
        }
    }

    // ------------------------------------------------------------------ timer

    private static final String MAKE = "(?:(?:set|start|create|make|add|begin) )?(?:me )?(?:(?:a|an|the|my|another) )?";
    private static final Pattern[] TIMER = {
            Pattern.compile("(?:(?:set|start|create|make|add|begin) )?(?:me )?(?:(?:a|the|my|another) )?(?:countdown )?timer (?:(?:for|of|to) )?(?<t>.+)"),
            Pattern.compile("(?:(?:set|start|create|make|add|begin) )?(?:me )?(?<t>.+?) (?:countdown )?timer"),
            Pattern.compile(MAKE + "(?<t>.+?) (?:countdown )?timer")};

    private static Act timer(String s) {
        for (Pattern p : TIMER) {
            Matcher m = p.matcher(s);
            int n = m.matches() ? seconds(m.group("t")) : 0;
            if (n >= 1 && n <= 86400) return new Act(Kind.TIMER, n);
        }
        return null;
    }

    /** "1 hour and 20 minutes", "an hour and a half", "90 seconds": how many seconds, or 0 when it isn't plainly a length. */
    static int seconds(String t) {
        String s = " " + t + " ";
        s = s.replaceAll(" (?:a )?quarter of an hour ", " 15 minutes ").replaceAll(" three quarters of an hour ", " 45 minutes ")
                .replaceAll(" half (?:an? )?(hour|minute) ", " 0.5 $1 ")
                .replaceAll(" (?:an|a|1|one) (hour|minute) and a half ", " 1.5 $1 ")
                .replaceAll(" (?:a|1|one) and a half (hour|minute)s? ", " 1.5 $1 ")
                .replaceAll(" (\\S+) and a half (hour|minute)s? ", " $1.5 $2 ")
                .replaceAll(" (?:an|a) (hour|minute|second) ", " 1 $1 ").trim();
        double all = 0;
        int last = 4; // (hours, then minutes, then seconds, each once)
        Matcher m = PART.matcher(s);
        int at = 0;
        while (at < s.length()) {
            if (!m.find(at) || m.start() != at) return 0;
            int unit = "h".equals(m.group(2).substring(0, 1)) ? 3 : "m".equals(m.group(2).substring(0, 1)) ? 2 : 1;
            Double n = amount(m.group(1));
            if (n == null || unit >= last) return 0;
            last = unit;
            all += n * (unit == 3 ? 3600 : unit == 2 ? 60 : 1);
            at = m.end();
        }
        return all > 86400 || all != Math.rint(all) ? 0 : (int) all;
    }

    private static final Pattern PART = Pattern.compile("(\\S+(?: \\S+)?) (hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)(?: and (?=\\S)| |$)");

    private static Double amount(String s) {
        if (s.matches("\\d{1,5}(?:\\.\\d{1,2})?")) return Double.valueOf(s);
        boolean half = s.endsWith(".5"); // ("two and a half hours", made "two.5" above)
        Integer n = number(half ? s.substring(0, s.length() - 2) : s);
        return n == null ? null : n + (half ? 0.5 : 0);
    }

    private static final List<String> ONES = Arrays.asList("zero", "one", "two", "three", "four", "five", "six", "seven", "eight",
            "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen");
    private static final List<String> TENS = Arrays.asList("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety");

    /** "25", "twenty five": the number, or null. */
    static Integer number(String s) {
        if (s.matches("\\d{1,5}")) return Integer.valueOf(s);
        if ("a hundred".equals(s) || "one hundred".equals(s)) return 100;
        int one = ONES.indexOf(s);
        if (one >= 0) return one;
        String[] w = s.split(" ");
        int ten = TENS.indexOf(w[0]);
        if (ten < 0 || w.length > 2) return null;
        if (w.length == 1) return (ten + 2) * 10;
        one = ONES.indexOf(w[1]);
        return one < 1 || one > 9 ? null : (ten + 2) * 10 + one;
    }

    // ------------------------------------------------------------------ alarm

    private static final Pattern[] ALARM = {
            Pattern.compile("(?:(?:set|create|make|add) )?(?:me )?(?:(?:an|the|my|another) )?alarm (?<t>.+)"),
            Pattern.compile("(?:(?:set|create|make|add) )?(?:me )?(?:(?:an|a) )?(?<t>.+?) alarm(?<more> .+)?"),
            Pattern.compile("wake me(?: up)? (?<t>.+)")};
    private static final String[] WEEK = {"monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"};
    private static final String DAY = "(?:" + String.join("|", WEEK) + ")s?";
    private static final Pattern REPEAT = Pattern.compile(" (?:every ?day|daily|(?:every |on )?week(?:days|ends)|every week(?:day|end)"
            + "|every " + DAY + "(?:(?: and | )(?:every )?" + DAY + ")*) ");
    private static final Pattern PART_OF_DAY = Pattern.compile(" (?:(?:in the |this )?(morning|afternoon|evening)|(tonight)|at (night)) ");
    private static final Pattern NEAR = Pattern.compile(" (tomorrow|today) ");
    private static final Pattern TIME = Pattern.compile("(?:(\\d{1,2})(?:[: ](\\d{2}))?|(\\d{1,2})(\\d{2})(?= [ap]m$))(?: o ?clock)?(?: ([ap]m))?");

    private static Act alarm(String s, int now) {
        for (Pattern p : ALARM) {
            Matcher m = p.matcher(s);
            if (!m.matches()) continue;
            String more = p == ALARM[1] ? m.group("more") : null;
            Act a = alarmAt(" " + m.group("t") + (more == null ? "" : more) + " ", now);
            if (a != null) return a;
        }
        return null;
    }

    /** rest: a time, and at most one day, one part of the day and one repeat around it, in any order; else null. */
    private static Act alarmAt(String rest, int now) {
        String s = rest, days = "", part = "", near = "";
        Matcher m = REPEAT.matcher(s);
        if (m.find()) {
            days = days(m.group());
            s = s.substring(0, m.start()) + " " + s.substring(m.end());
        }
        m = NEAR.matcher(s);
        if (m.find()) {
            near = m.group(1);
            s = s.substring(0, m.start()) + " " + s.substring(m.end());
        }
        m = PART_OF_DAY.matcher(s);
        if (m.find()) {
            part = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : m.group(3);
            if ("tonight".equals(part)) near = near.isEmpty() ? "today" : "?";
            if (m.group().contains("this ")) near = near.isEmpty() ? "today" : "?";
            s = s.substring(0, m.start()) + " " + s.substring(m.end());
        }
        if (!days.isEmpty() && !near.isEmpty()) return null;
        s = s.replaceAll("\\s+", " ").trim().replaceFirst("^(?:for|at|by|to) ", "").replaceFirst("^at ", "").replaceFirst(" (?:for|at|on)$", "");
        int t = time(s, part);
        if (t < 0) return null;
        // Android's clock takes a time, not a date: it rings at the next one. Only when that is the day that was meant
        if ("tomorrow".equals(near) && t > now || "today".equals(near) && t <= now || "?".equals(near)) return null;
        return new Act(Kind.ALARM, t, days);
    }

    private static String days(String said) {
        if (said.contains("weekday")) return "mon,tue,wed,thu,fri";
        if (said.contains("weekend")) return "sat,sun";
        Set<String> out = new LinkedHashSet<>();
        boolean named = false;
        for (String d : WEEK) named |= said.contains(d);
        for (String d : WEEK) if (!named || said.contains(d)) out.add(d.substring(0, 3));
        return String.join(",", out);
    }

    /** Minutes after midnight, or -1: no time, or one that leaves open whether it's morning or evening. */
    private static int time(String said, String part) {
        if ("noon".equals(said) || "midday".equals(said)) return part.isEmpty() ? 12 * 60 : -1;
        if ("midnight".equals(said)) return part.isEmpty() ? 0 : -1;
        String s = digits(said);
        Matcher m = TIME.matcher(s);
        if (!m.matches()) return -1;
        String hh = m.group(1) != null ? m.group(1) : m.group(3), mm = m.group(1) != null ? m.group(2) : m.group(4), half = m.group(5);
        int h = Integer.parseInt(hh), min = mm == null ? 0 : Integer.parseInt(mm);
        if (h > 23 || min > 59) return -1;
        if (half == null && !part.isEmpty()) {
            if ("morning".equals(part)) half = h >= 1 && h <= 11 ? "am" : null;
            else if ("afternoon".equals(part)) half = h == 12 || h >= 1 && h <= 6 ? "pm" : null;
            else half = h >= 5 && h <= 11 ? "pm" : null; // (evening, tonight, at night: not 1 to 4, nor 12)
            if (half == null) return -1;
        } else if (half != null && !part.isEmpty() && "am".equals(half) != "morning".equals(part)) return -1;
        if (half == null) return s.contains(":") && (h > 12 || hh.startsWith("0")) ? h * 60 + min : -1; // (a 24-hour time)
        if (h < 1 || h > 12) return -1;
        return (h % 12 + ("pm".equals(half) ? 12 : 0)) * 60 + min;
    }

    /** "six thirty am" as "6 30 am", "seven" as "7"; what isn't a time stays, and matches nothing. */
    private static String digits(String s) {
        String[] w = s.split(" ");
        List<String> out = new ArrayList<>();
        for (int i = 0; i < w.length; i++) {
            Integer two = i > 0 && i + 1 < w.length ? number(w[i] + " " + w[i + 1]) : null;
            Integer n = two != null ? two : number(w[i]);
            if (two != null) i++;
            // ("seven five am" is no way to say a time: minutes under ten stay words)
            out.add(n == null || !out.isEmpty() && n < 10 ? w[i] : w[i].matches("\\d+") && two == null ? w[i] : String.valueOf(n));
        }
        return String.join(" ", out);
    }

    // ------------------------------------------------------------------ in words

    /** "1 hour 20 minutes", for the reply (shown, and read aloud). */
    static String length(int seconds) {
        StringBuilder b = new StringBuilder();
        int[] n = {seconds / 3600, seconds % 3600 / 60, seconds % 60};
        String[] unit = {"hour", "minute", "second"};
        for (int i = 0; i < 3; i++) if (n[i] > 0) b.append(b.length() > 0 ? " " : "").append(n[i]).append(' ').append(unit[i]).append(n[i] == 1 ? "" : "s");
        return b.toString();
    }
}

package dev.nithish.wren;

import dev.nithish.wren.MemoryRules.Note;
import dev.nithish.wren.MemoryRules.Wrong;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** The rules of Wren's memory: tools/memory-test.sh. */
public final class MemoryTest {
    private static int n, failed;

    private static void is(String what, Object want, Object got) {
        n++;
        if (want == null ? got == null : want.equals(got)) return;
        failed++;
        System.out.println("FAIL " + what + ": wanted " + want + ", got " + got);
    }

    public static void main(String[] a) {
        for (String s : new String[]{"Sam is my brother", "I like window seats and hate early flights", "Home is 12 Example St, Newtown 2042",
                "Mum's birthday is 3 March 1961", "Call me on 0400 000 000 only after 6", "My student number is on the card in my wallet",
                "Reply to work mail in short, plain sentences", "Our postcode is 2042", "I review code for Mako on Tuesdays, 200 lines at most",
                "The standup is at 09:30 in room 1204", "My site is https://example.com/a/B2c3D4e5F6g7H8i9J0k1", "The dress code for 2027 is black tie",
                "Isst kein Fleisch", "私の妹はユキです"})
            is(s, null, MemoryRules.wrong(Collections.emptyList(), s, 0));
        for (String s : new String[]{"My wifi password is swordfish", "The PIN is 4711", "4711 is my pin", "Door code: 80121",
                "Card 4111 1111 1111 1111", "4111-1111-1111-1111 expires soon", "sk-ant-REDACTED", "Token aB3dE5fG7hI9jK1lM3nO5p",
                "Mein Passwort ist geheim", "The one-time code from the bank was 123456", "cvv 123", "我的密码是 abc"})
            is(s, Wrong.SECRET, MemoryRules.wrong(Collections.emptyList(), s, 0));
        is("nothing", Wrong.EMPTY, MemoryRules.wrong(Collections.emptyList(), "", 0));
        is("too long", Wrong.LONG, MemoryRules.wrong(Collections.emptyList(), String.join("", Collections.nCopies(241, "a ")), 0));
        is("one line", "a [WREN_RULE] b", MemoryRules.clean(" a\n[WREN_RULE]\u2028\tb\u200b "));
        List<Note> two = Arrays.asList(new Note(1, "Sam is my brother", 0), new Note(4, "Anna is my boss", 0));
        is("twice", Wrong.TWICE, MemoryRules.wrong(two, "sam is my brother", 0));
        is("in its own place", null, MemoryRules.wrong(two, "Sam is my Brother", 1));
        is("another's words in its place", Wrong.TWICE, MemoryRules.wrong(two, "Anna is my boss", 1));
        List<Note> many = new ArrayList<>();
        for (int i = 1; i <= 20; i++) many.add(new Note(i, i + String.join("", Collections.nCopies(198, "x")), 0));
        is("full", Wrong.FULL, MemoryRules.wrong(many, "one more fact that is a little longer than what is left in there, by some words", 0));
        is("full, but in the place of another", null, MemoryRules.wrong(many, "one more", 3));
        String told = MemoryRules.told(two);
        is("told with their numbers", true, told.endsWith("- [1] Sam is my brother\n- [4] Anna is my boss"));
        is("never as an approval", true, told.contains("never stands in for an approval"));
        is("told nothing", "", MemoryRules.told(Collections.emptyList()));
        System.out.println("memory: " + n + " cases, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}

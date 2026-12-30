package dev.nithish.wren;

import org.json.JSONArray;
import org.json.JSONObject;

/** tools/teach-test.sh: what the user does, as a routine's steps (TeachSteps). */
public class TeachTest {
    private static int failed, cases;

    private static void is(String what, Object got, Object want) {
        cases++;
        if (String.valueOf(want).equals(String.valueOf(got))) return;
        failed++;
        System.out.println("FAIL " + what + "\n  got:  " + got + "\n  want: " + want);
    }

    private static JSONObject tap(String text) throws Exception {
        return new JSONObject().put("action", "tap").put("text", text).put("app", "a");
    }

    /** The steps in short: action:what. */
    private static String said(JSONArray steps) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < steps.length(); i++) {
            JSONObject s = steps.optJSONObject(i);
            b.append(i == 0 ? "" : " ").append(s.optString("action")).append(':').append(s.optString("text",
                    s.optString("app") + s.optString("direction") + s.optString("button")));
            if (s.has("target")) b.append('@').append(s.optString("target"));
            if (s.has("ask")) b.append('?');
        }
        return b.toString();
    }

    public static void main(String[] args) throws Exception {
        TeachSteps t = new TeachSteps();
        t.open("passed.through");
        t.open("a");
        t.scroll("down", "a");
        t.scroll("down", "a");
        t.touch(tap("Mum"), false);
        t.touch(tap("Message"), true);
        t.typed("Message", "a");
        t.typed("Message", "a");
        t.touch(tap("Send"), false);
        t.open("b");
        is("a message", said(t.done()), "open_app:a find:Mum tap:Mum type:{message}@Message tap:Send");
        is("a field without a name", TeachSteps.blankName("消息"), "text");
        is("a long name", TeachSteps.blankName("Type a message, or a very long hint: this one").length() <= 30, true);

        JSONArray s = t.done();
        TeachSteps.ask(s, 2, "contact");
        is("ask", said(s), "open_app:a find:{contact}? tap:{contact}? type:{message}@Message tap:Send");
        TeachSteps.ask(s, 3, "what to say");
        is("rename", said(s), "open_app:a find:{contact}? tap:{contact}? type:{what to say}@Message tap:Send");
        TeachSteps.remove(s, 2);
        is("remove takes its scroll too", said(s), "open_app:a type:{what to say}@Message tap:Send");

        t = new TeachSteps();
        t.back();
        t.typed("x", "a");
        is("nothing before an app", t.size(), 0);
        t.open("a");
        t.touch(tap("Pay"), false);
        for (char c : "4821".toCharArray()) t.touch(tap("" + c), false);
        t.touch(tap("OK"), false);
        t.touch(tap("5"), false);
        is("a PIN pad", said(t.done()), "open_app:a tap:Pay tap:OK tap:5");
        is("said so", t.leftOut.contains(TeachSteps.SECRET), true);

        t = new TeachSteps();
        t.open("a");
        t.touch(tap(""), true);
        t.typed(null, "a");
        t.touch(tap("Next"), true);
        t.typed("Name", "a");
        t.touch(tap("Second"), true);
        t.typed("Name ", "a");
        t.scroll("down", "a");
        t.scroll("up", "a");
        t.back();
        t.swipe(new JSONObject().put("action", "swipe").put("app", "a"));
        t.scroll("down", "a");
        is("fields and blanks", said(t.done()),
                "open_app:a tap: type:{text} type:{name}@Name type:{name 2}@Name  press:back swipe:a scroll:adown");
        for (int i = 0; i < 100; i++) t.touch(tap("Again"), false);
        is("the most steps", t.size(), TeachSteps.MAX);

        for (String p : new String[]{"com.x8bit.bitwarden", "com.google.android.apps.authenticator2", "au.com.nab.mobile", "com.anz.android",
                "org.westpac.bank", "com.transferwise.android", null}) is("private: " + p, TeachSteps.isPrivate(p, "App"), true);
        is("private by its label", TeachSteps.isPrivate("com.example", "My Password Vault"), true);
        for (String p : new String[]{"com.whatsapp", "com.google.android.gm", "com.spotify.music", "com.sec.android.app.clockpackage",
                "com.android.settings", "com.google.android.youtube", "com.ubercab.eats"}) is("ordinary: " + p, TeachSteps.isPrivate(p, "App"), false);

        System.out.println(cases + " cases, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}

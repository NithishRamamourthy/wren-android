// Changed for Wren from Buddy 3.1.0 by Hamdi Ghorbel (Apache-2.0); see NOTICE.
package dev.nithish.wren;

public class WebPolicyTest {
    public static void main(String[] args) {
        for (String[] choices : new String[][]{{"smart","hard","trust"}, {"strict","","routine"}, {"ask","countdown","now"}}) {
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
                if (WebPolicy.weaker(choices[i], choices[j], choices[0], choices[1], choices[2]) != (j > i))
                    throw new AssertionError(choices[i] + " to " + choices[j]);
            }
        }
        for (String h : new String[]{"100.64.0.7:8785", "my-phone:8785", "My-Phone:8785", "my-phone.tail1234.ts.net:8785"})
            check(WebPolicy.phoneHost(h, "100.64.0.7", 8785));
        for (String h : new String[]{null, "", "100.64.0.7", "100.64.0.7:80", "100.64.0.8:8785", "example.com:8785", "ts.net.example.com:8785",
                "xts.net:8785", "127.0.0.1:8785", "1681915911:8785", "a/b.ts.net:8785"})
            check(!WebPolicy.phoneHost(h, "100.64.0.7", 8785));
        check(WebPolicy.weaker("unknown", "trust", "smart", "hard", "trust"));
        check(WebPolicy.rule("ask", "now", 30, 30, 20, 20));
        check(WebPolicy.rule("countdown", "countdown", 30, 10, 20, 20));
        check(!WebPolicy.rule("now", "ask", 30, 10, 0, 5));
        check(!WebPolicy.rule("countdown", "countdown", 10, 30, 50, 20));
        check(WebPolicy.rule("ask", "ask", 30, 30, 50, 0));
        check(WebPolicy.rule("ask", "ask", 30, 30, 5, 20));
        check(WebPolicy.pageStart(0, 300, i -> true) == 0);
        check(WebPolicy.pageStart(300, 300, i -> i == 10) == 0);
        check(WebPolicy.pageStart(400, 300, i -> i == 100) == 100);
        check(WebPolicy.pageStart(400, 300, i -> i == 80 || i == 115 || i == 120) == 115);
        check(WebPolicy.pageStart(401, 300, i -> i == 0) == 101);
        check(WebPolicy.pageStart(401, 300, i -> i == 400) == 400);
        int[] both = {540, 990}, morning = {540};
        check(!WebPolicy.moreTimes(127, both, 62, morning));
        check(WebPolicy.moreTimes(62, both, 127, morning));
        check(WebPolicy.moreTimes(127, morning, 62, both));
        check(!WebPolicy.moreTimes(127, both, 127, new int[]{990, 540}));
        for (String p : new String[]{"/root/.wren/work/.claude", "/root/.wren/work/app/.claude/settings.json", "/root/.wren/work/a/.mcp.json",
                "/root/.wren/work/opencode.json", "/root/.wren/work/x/.agents/hooks.json"}) check(WebPolicy.agentSetting(p));
        for (String p : new String[]{"/root/.wren/work/app", "/root/.wren/work/app/CLAUDE.md", "/root/.wren/work/.github/x.yml",
                "/root/.wren/work/claude/settings.json", "/root/.wren/sessions/c/incoming/a.txt"}) check(!WebPolicy.agentSetting(p));
        System.out.println("Web policy passed");
    }

    private static void check(boolean yes) {
        if (!yes) throw new AssertionError();
    }
}

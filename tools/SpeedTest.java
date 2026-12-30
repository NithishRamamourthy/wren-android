package dev.nithish.wren;

import java.util.Arrays;

/** The speed check's sums: tools/speed-test.sh. */
public final class SpeedTest {
    private static int n, failed;

    private static void is(String what, Object want, Object got) {
        n++;
        if (want.equals(got)) return;
        failed++;
        System.out.println("FAIL " + what + ": wanted " + want + ", got " + got);
    }

    public static void main(String[] a) {
        SpeedRun r = new SpeedRun(1000);
        r.how = "spoken";
        r.heard = 1900;
        r.agent = "Claude Code";
        r.model = "claude-haiku-4-5";
        r.effort = "low";
        r.ready(4000);                                             // 3.0 to start
        r.ready(4500);                                             // (said twice: the first counts)
        r.callBegins(5500);                                        // 1.5 to the first step
        r.callEnds(5900, SpeedRun.Call.LOOK, 400, 0, 0, 0, 0);
        r.hook(6000);
        r.callBegins(6900);                                        // 1.0 of thinking
        r.callEnds(12900, SpeedRun.Call.ACT, 6000, 1, 3000, 1, 2500); // half a second of it is the tap's own
        r.callBegins(13400);                                       // 0.5; two at once: the wait is not over between them
        r.callBegins(13500);
        r.callEnds(13800, SpeedRun.Call.LOOK, 400, 0, 0, 0, 0);
        r.callEnds(14000, SpeedRun.Call.OTHER, 500, 0, 0, 0, 0);
        r.words(16000);                                            // 2.0
        r.over(16800, null);
        is("start", 3000L, r.start);
        is("first", 1500L, r.first);
        is("thinking", Arrays.asList(1000L, 500L, 2000L), r.thinks);
        is("typical", 1000L, SpeedRun.typical(r.thinks));
        is("looks", 800L, r.callMs[0]);
        is("the tap without its check and card", 500L, r.callMs[1]);
        is("check", 3000L, r.checkMs);
        is("card", 2500L, r.cardMs);
        is("hook", 100L, r.hookMs);
        is("total, to the last words", 15000L, r.total);
        is("ending", 800L, r.finish);

        SpeedRun i = new SpeedRun(0);
        i.how = "instant";
        i.agent = "Wren";
        i.over(300, null);
        SpeedRun f = new SpeedRun(0);
        f.agent = "Codex";
        f.words(2000);                                             // (an agent that doesn't say when it is ready)
        f.over(2100, "failed");
        is("start with the first answer in it", 2000L, f.start);
        is("nothing said", "Wren 1 speed check: 0 requests", SpeedRun.summary(new java.util.ArrayList<>(), "1"));
        is("the summary", String.join("\n",
                "Wren 0.5.0 speed check: 3 requests",
                "Most time: starting the agent, 28% of the wait",
                "",
                "1. spoken, Claude Code claude-haiku-4-5, effort low: 15.0 s",
                "  Hearing you: 1.9 s",
                "  Starting the agent: 3.0 s",
                "  First answer: 1.5 s",
                "  Thinking between steps: 3.5 s in 3, typically 1.0 s",
                "  Looking at the screen: 0.8 s in 2",
                "  Taps and typing: 0.5 s",
                "  Other phone tools: 0.5 s",
                "  Smart's check: 3.0 s",
                "  Waiting for you: 2.5 s",
                "  Ending the agent: 0.8 s",
                "  Of the thinking, asking for added messages: at least 0.1 s in 1",
                "",
                "2. instant, Wren: 0.3 s",
                "",
                "3. typed, Codex, failed: 2.0 s",
                "  Starting the agent: 2.0 s",
                "  First answer: 0.0 s",
                "  Ending the agent: 0.1 s"), SpeedRun.summary(Arrays.asList(r, i, f), "0.5.0"));
        System.out.println("speed: " + n + " cases, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }
}

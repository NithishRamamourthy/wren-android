package dev.nithish.wren;

/** Which messages are instant commands, and which aren't: tools/instant-test.sh. */
public final class InstantTest {
    private static int n, failed;
    /** 14:00 */
    private static final int NOW = 14 * 60;

    private static void is(String want, String... said) {
        for (String s : said) at(NOW, want, s);
    }

    private static void at(int now, String want, String said) {
        n++;
        String got = String.valueOf(Instant.of(said, now));
        if (want.equals(got)) return;
        failed++;
        System.out.println("FAIL \"" + said + "\": wanted " + want + ", got " + got);
    }

    /** Not one of them, or not surely: the agent gets it. */
    private static void agent(String... said) {
        is("null", said);
    }

    public static void main(String[] a) {
        timers();
        alarms();
        switches();
        volume();
        others();
        if (!"1 hour 20 minutes".equals(Instant.length(4800)) || !"1 minute 1 second".equals(Instant.length(61))) {
            failed++;
            System.out.println("FAIL length: " + Instant.length(4800) + ", " + Instant.length(61));
        }
        System.out.println("instant: " + n + " cases, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void timers() {
        is("TIMER 600", "Set a timer for 10 minutes", "set a timer for ten minutes.", "10 minute timer", "Ten-minute timer please",
                "timer 10 minutes", "timer for 10 min", "Hey Wren, set a 10 minute timer", "Can you set a timer for 10 minutes?",
                "could you please start a 10 minute timer for me", "start a timer for 10 mins", "Start the timer for 10 minutes",
                "set another timer for 10 minutes", "OK, set a timer for 10 minutes, thanks!", "10min timer", "set timer 10m",
                "Set a countdown timer for 10 minutes", "set me a 10 minute timer now");
        is("TIMER 90", "90 second timer", "set a timer for a minute and a half", "set a timer for one and a half minutes",
                "set a timer for 1 minute 30 seconds", "set a timer for 1 minute and 30 seconds", "timer 1.5 minutes");
        is("TIMER 5400", "set a timer for an hour and a half", "set a timer for 1.5 hours", "1h30m timer", "set a timer for one hour thirty minutes",
                "set a timer for one hour and thirty minutes");
        is("TIMER 1800", "set a timer for half an hour", "half hour timer", "set a half an hour timer");
        is("TIMER 3600", "set a timer for an hour", "set an hour timer", "one hour timer");
        is("TIMER 9000", "set a timer for two and a half hours", "set a timer for 2 and a half hours");
        is("TIMER 1500", "set a timer for twenty five minutes", "set a twenty-five minute timer", "25 minute timer");
        is("TIMER 900", "set a timer for a quarter of an hour");
        is("TIMER 45", "45 sec timer", "set a timer for forty five seconds");
        agent("set a timer", "start the timer", "set a timer for 10", "timer 5", "set a timer for 10 minutes and text Sam",
                "set a timer for 10 minutes then turn off the wifi", "set two timers for 5 minutes", "set a timer for 5 to 10 minutes",
                "set a timer for 5 or 10 minutes", "how do I set a timer for 10 minutes", "don't set a timer for 10 minutes",
                "set a timer for 10 minutes called pasta", "set a pasta timer for 10 minutes", "cancel the timer", "stop the timer",
                "pause the 10 minute timer", "add 10 minutes to the timer", "how long is left on the 10 minute timer",
                "set a timer for a few minutes", "set a timer for 0 minutes", "set a timer for 25 hours", "set a timer for 2 days",
                "set a timer for 10 minutes when I get home", "remind me in 10 minutes", "build a 10 minute timer app",
                "write a timer for 10 minutes in python", "set a timer for minutes", "set a timer for 10 minutes 20 minutes",
                "set a timer for 30 seconds 10 minutes", "set a timer for 1 hour 30", "did you set a timer for 10 minutes",
                "set a timer for 10 minutes\nand another for 5", "set a sleep timer for 10 minutes on Spotify", "timer for eggs",
                "delete the timer for 10 minutes", "change the timer to 10 minutes", "set the oven timer to 10 minutes");
    }

    private static void alarms() {
        is("ALARM 420", "set an alarm for 7 am", "Set an alarm for 7 a.m.", "set an alarm for 7am tomorrow", "wake me up at 7am",
                "wake me at 7 in the morning", "set a 7 am alarm", "set a 7am alarm for tomorrow", "alarm 7 am", "set my alarm for seven am",
                "set an alarm for tomorrow at 7am", "set an alarm for tomorrow morning at 7", "wake me up tomorrow at 7am please",
                "set an alarm for 07:00", "Can you wake me up at 7 a.m. tomorrow?", "set an alarm for 7 o'clock in the morning",
                "set an alarm at 7 tomorrow morning");
        is("ALARM 390", "set an alarm for 6:30 am", "set an alarm for 6.30am", "set an alarm for six thirty am", "set an alarm for 630 am",
                "set an alarm for 6 30 a.m.", "alarm at 06:30");
        is("ALARM 405", "set an alarm for six forty five am", "wake me up at 6:45am");
        is("ALARM 1065", "set an alarm for 17:45", "set an alarm for 5:45 pm", "set an alarm for 5:45 this afternoon", "set an alarm for 5:45 pm today");
        is("ALARM 1260", "set an alarm for 9 pm", "set an alarm for 9 tonight", "set an alarm for tonight at 9", "set an alarm for 9 at night");
        is("ALARM 720", "set an alarm for noon", "set an alarm for 12 pm");
        is("ALARM 0", "set an alarm for midnight", "set an alarm for 12 am");
        is("ALARM 420 mon,tue,wed,thu,fri", "set an alarm for 7am every weekday", "wake me up at 7 am on weekdays", "set an alarm for every weekday at 7am");
        is("ALARM 480 sat,sun", "set an alarm for 8am on weekends", "wake me up at 8am every weekend");
        is("ALARM 420 mon,tue,wed,thu,fri,sat,sun", "set an alarm for 7 am every day", "set a daily alarm for 7am");
        is("ALARM 420 mon,fri", "set an alarm for 7 am every Monday and Friday", "wake me up every monday and friday at 7am");
        // morning or evening? a day the clock can't be told? more than one? the agent's
        agent("set an alarm for 7", "wake me up at 7", "set an alarm for 7:30", "set an alarm for 12", "set an alarm for 12:30",
                "wake me up at 7 tomorrow", "set an alarm for 7 am on Monday", "set an alarm for 7am next week",
                "set an alarm for 7 am and 8 am", "set two alarms for 7am", "set an alarm for 7 am and check the weather",
                "set an alarm", "set an alarm for 7am called gym", "wake me up in 20 minutes", "wake me up before 7am",
                "wake me up at 7am if it rains", "turn off the alarm", "delete my 7 am alarm", "cancel the 7am alarm", "snooze the alarm",
                "turn off my 7 am alarm", "what time is my alarm", "is there an alarm for 7 am", "set an alarm for 25:00",
                "set an alarm for 13 pm", "set an alarm for 7:75 am", "remind me at 7am", "set an alarm for 1 pm today",
                "set an alarm for 7 am today", "set an alarm for 3pm tomorrow", "set an alarm for 7 pm in the morning",
                "set an alarm for 3 at night", "change my 7 am alarm to 8 am", "set an alarm for every other day at 7am",
                "set an alarm for 7 am tomorrow and every day", "wake me up at 7am tonight", "play music at 7 am",
                "set an alarm 30 minutes before 7 am", "set an alarm between 7 am and 8 am");
        at(60, "null", "set an alarm for 7 am tomorrow");  // (at 1:00, 7 am comes today)
        at(60, "ALARM 420", "set an alarm for 7 am");
        at(60, "ALARM 420", "set an alarm for 7 this morning");
        at(23 * 60, "null", "set an alarm for 9 pm tonight");
        at(420, "ALARM 420", "wake me up at 7 am tomorrow");
    }

    private static void switches() {
        is("TORCH 1", "turn on the torch", "Turn the torch on.", "torch on", "switch on the flashlight", "turn on my phone's flashlight",
                "flashlight on please", "Hey Wren turn on the flash light", "can you turn on the torch?", "enable the torch");
        is("TORCH 0", "turn off the torch", "torch off", "switch the flashlight off", "turn off the flashlight now");
        is("WIFI 1", "turn on Wi-Fi", "turn on the wifi", "Wi-Fi on", "turn wifi on", "enable wifi", "switch the Wi-Fi on", "Turn on WiFi, please.",
                "turn on wi fi", "could you turn my wifi on");
        is("WIFI 0", "turn off wifi", "turn off the Wi\u2011Fi", "disable Wi-Fi", "wifi off");
        is("BLUETOOTH 1", "turn on Bluetooth", "bluetooth on", "enable bluetooth", "turn on my phone's bluetooth");
        is("BLUETOOTH 0", "turn off bluetooth", "switch bluetooth off", "disable the Bluetooth");
        agent("is the wifi on", "turn on wifi and bluetooth", "turn off the wifi in 10 minutes", "turn on wifi calling", "turn on the wifi hotspot",
                "connect to the wifi", "what's the wifi password", "don't turn off the wifi", "turn off wifi when I leave", "turn on the light",
                "turn on the lights", "turn off the tv", "why is wifi off", "turn off the wifi on my laptop", "did you turn on the torch",
                "turn off wifi tonight", "forget this wifi", "turn on mobile data", "turn on airplane mode", "wifi", "bluetooth", "torch",
                "turn on wifi to download the update", "turn wifi off and on", "restart the wifi", "toggle wifi", "pair a bluetooth speaker",
                "turn on bluetooth and connect my headphones", "turn off", "turn it on", "turn on the torch for 10 seconds", "turn off the wifi?? no wait",
                "the wifi turned off", "turn on the bluetooth speaker", "how do I turn on the torch", "turn on torch mode in the camera app");
    }

    private static void volume() {
        is("VOLUME 50", "set the volume to 50%", "volume 50%", "volume to fifty percent", "set media volume to 50", "turn the volume up to 50 percent",
                "volume 50", "set volume to half", "lower the volume to 50%", "Can you set the volume to 50 percent?");
        is("VOLUME 100", "volume to max", "set the volume to maximum", "turn the volume to full", "set volume to 100");
        is("VOLUME 0", "set the volume to 0", "volume zero");
        is("VOLUME 5", "set the volume to 5%");
        is("VOLUME_STEP 1", "volume up", "turn up the volume", "turn the volume up", "raise the volume", "increase the volume a bit", "turn the volume up a little");
        is("VOLUME_STEP -1", "volume down", "turn down the volume", "lower the volume", "reduce the volume slightly", "turn the music volume down");
        is("MUTE 1", "mute the volume", "mute the music");
        is("MUTE 0", "unmute the sound");
        agent("set the volume to 5", "volume 10", "volume 150", "set the volume to 101%", "set the ring volume to 50%", "set the alarm volume to 50%",
                "phone volume 50%", "mute", "mute the phone", "mute this chat", "mute Sam", "turn it up", "turn it down", "louder", "volume",
                "what's the volume", "turn the volume down by 20%", "turn the volume up on the tv", "turn the volume up and play music",
                "turn down the volume when someone calls", "volume of a sphere", "volume 2 of the book", "set the volume to low", "turn down the call");
    }

    private static void others() {
        agent("", "   ", "hello", "please", "hey wren", "text Sam I'm late", "open Spotify", "what time is it", "thanks", "on", "off",
                "Fix the timer in the app so that it runs for 10 minutes", "turn on dark mode", "delete everything", "yes", "ok",
                "Send \"turn off the wifi\" to Mum", "say turn on the torch", "translate turn on the torch into French",
                "Allume la lampe", "stelle einen Timer auf 10 Minuten", "/timer 10 minutes", "> turn on wifi\n\nwhat does this mean",
                "turn on wifi turn on wifi", "set a timer for 10 minutes set a timer for 5 minutes");
    }
}

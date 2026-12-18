# Wren

Wren is an Android app that uses Claude to operate your phone for you. Type or say what you want ("turn on Do Not Disturb", "find the cheapest ride to the airport but don't book it") and Wren reads the screen, then taps, types, scrolls and opens apps until it's done. It asks before anything that sends, buys, deletes or posts.

## What it does

- **Sees the screen** through an accessibility service (Wren Controls): a numbered outline of every element, plus optional screenshots.
- **Acts**: tap, long press, double tap, swipe, scroll, type (also into apps with custom editors), keys (back, home, recents, notifications, quick settings, enter, copy and paste), open apps by name, open links (phone numbers only dial).
- **Shows what it's doing**: a status pill with a Stop button, a ripple where it taps, highlights when it points something out.
- **Asks first**: an Allow / Don't allow card before risky steps. Claude is told to ask, and Wren itself also asks before any tap on a button labelled send, pay, buy, delete, post and similar. An optional mode asks before every step.
- **Voice**: talk to it (phone speech recognition), hear replies (phone text-to-speech), hands-free follow-ups.
- **Shortcuts**: Quick Settings tile, home-screen widget, notification with Stop and Talk, and "Share to Wren" from other apps.
- **Sessions**: follow-ups keep context until you press Stop or the session time limit runs out (10 minutes by default, adjustable).
- **Cost meter**: an estimate of what each session cost.

Wren never types passwords, PINs, card numbers or one-time codes. It stops and lets you enter them.

## Claude sign-in

Anthropic doesn't allow other apps to sign in with a Claude.ai account or use a Pro or Max plan, so Wren uses a Claude API key from the Claude Console (https://platform.claude.com/settings/keys). Usage is billed per token to your Console account. With Claude Opus 5.5 a typical step costs around 1 to 3 US cents; Claude Sonnet 5.5 is about half that and Claude Haiku 5.5 much less. You can pick the model and the effort level in Settings.

The key is stored on the phone, encrypted with a key held in Android's keystore.

## Install

1. On the phone, open the latest release in this repository and download `Wren-x.y.z.apk`.
2. Open it and allow installing from your browser or Files app when asked.
3. Open Wren and follow the four setup steps.
4. If Android says Wren Controls is a restricted setting: open App info for Wren, tap ⋮ at the top right, choose **Allow restricted settings**, then turn on Wren Controls again.

## Build

GitHub Actions builds and signs the APK on every push to `main` and attaches it to a release. Locally: `./gradlew assembleRelease` (Android SDK 35, JDK 17+); without the signing secrets it is signed with the debug key.

Code: `app/src/main/java/dev/nithish/wren/`, with `Agent.kt` (the Claude loop), `Tools.kt` (what Claude can do), `ControlService.kt` (gestures, typing, apps), `ScreenReader.kt` (screen outline), `Overlay.kt` (pill, highlights, consent card), `Session.kt`, `MainActivity.kt`, `ListenActivity.kt`, `StartTile.kt`, `StartWidget.kt`.

# Wren

Wren is an Android app that lets an AI agent use your phone for you. Type or say what you want ("turn on Do Not Disturb", "find the cheapest ride to the airport but don't book it") and it reads the screen, taps, types and opens apps until it's done. It asks before anything is sent, posted, bought or deleted.

The agent runs inside the app, on your own account: Claude Code with your Claude plan, Codex with your ChatGPT plan, Antigravity, Grok, Copilot, Pi, Mistral Vibe, Muse Code or Hermes, or OpenCode with free models and no account at all. **No API key is needed.**

Wren is built on [Buddy](https://github.com/ghorbelhamdi/buddy-android) by Hamdi Ghorbel (Apache-2.0). [What is in, what differs and what was left out](docs/FEATURES.md).

> **0.3.0 adds hands-free chat and “Hey Wren”**, both off until you switch them on in Settings → Voice. They were tested on a computer and in an emulator, not on a real phone. Start with small things and read the approval cards.

## What it does

- **Uses your apps**, and shows you how: it can point at each step instead of tapping.
- **Asks first:** Approve, Deny or Change. The app enforces this, not the agent. It never types passwords, codes or card details.
- **Background mode:** works on a hidden screen while you use the phone.
- **Notification rules, routines and scheduled tasks.**
- **Teams** of agents in one chat, and a **background browser**.
- **Voice** in and out, [hands-free chat](docs/GUIDE.md#hands-free) and “Hey Wren”, a Quick Settings tile, a home-screen widget, the assistant gesture.
- **Linux tools:** files, projects, commands, and Android apps built on the phone.
- **On your computer:** the chats in a browser over Tailscale, and approved commands over SSH.
- **Models on the phone** or on your own server.

The details are in the [guide](docs/GUIDE.md), and what data goes where in [privacy](docs/PRIVACY.md).

## Install

You need a 64-bit phone with Android 11 or newer.

1. **Uninstall an earlier Wren first**, if you have one: without a [signing key](#signing) each build is signed with its own, so Android won't install this over it. Before that, save your chats and settings under Settings → Backup and about. Sign-ins and keys aren't in the backup.
2. Signed in to GitHub in the phone's browser, open the [releases](https://github.com/NithishRamamourthy/wren-android/releases) and download `wren.apk`.
3. Open it and follow the setup guide: pick an agent, turn on **Wren assistant** under Accessibility, install the agent and sign in.

If *Wren assistant* is greyed out: App info → ⋮ → **Allow restricted settings**, then try again. More under [Setup in detail](docs/GUIDE.md#setup-in-detail).

## Signing in to Claude

Wren installs Anthropic's own Claude Code, and you sign in to it on Anthropic's page with your Claude plan. Wren doesn't see or keep that sign-in. Anthropic's terms allow this for your own use. Giving Wren to other people is another matter: see [the notes](docs/FEATURES.md#signing-in-to-claude).

Wren is an independent project, not made by or affiliated with Anthropic, OpenAI, Google, xAI, GitHub, Mistral AI or Meta.

## Signing

Android installs an update only over an app signed with the same key. Without a key of its own, each build here is signed with a new one, and every update means uninstalling Wren and setting it up again.

To fix that for good, make a key once on a computer with Java, and keep the file and its password somewhere safe (a lost key can't be replaced):

```bash
keytool -genkeypair -keystore wren.jks -alias wren -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Wren"
base64 -w0 wren.jks > wren.b64    # on a Mac: base64 -i wren.jks -o wren.b64
```

Then add two secrets under the repository's Settings → Secrets and variables → Actions: `WREN_KEYSTORE_B64` with the text of `wren.b64`, and `WREN_KEYSTORE_PASSWORD`. Never commit either file.

## Build

GitHub Actions builds the APK. A pull request gets a preview on the releases page; a push to `main` releases the version in `BuildInfo.java`, if it isn't out yet. To release a new one, raise `VERSION` and `VERSION_CODE` there.

On a computer with JDK 21, the Android SDK (platform 36) and NDK 27:

```bash
git submodule update --init
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/<27.x>
native/build.sh                  # proot and the other native programs
tools/engine_for_gradle.sh       # optional: the engine that runs Qwen4
tools/run_tests.sh               # what can be tested without a phone
./gradlew assembleRelease        # app/build/outputs/apk/full/release/
```

Where things are: `app/src/main` (chats, agents, Linux), `app/src/screen` (using the screen), `app/src/full` (bubble, background mode, updates, tile, widget), `linux` (the scripts that run the agents), `native` and `third_party` (proot and the rest).

## Licence

Buddy's code is under the [Apache License 2.0](third_party/buddy/LICENSE), credited in [NOTICE](NOTICE). proot is GPL-2.0, and the other parts have licences of their own: [third_party](third_party/README.md).

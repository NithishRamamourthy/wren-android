# Wren

Wren is an Android app that lets an AI agent use your phone for you. Type or say what you want ("turn on Do Not Disturb", "find the cheapest ride to the airport but don't book it") and it reads the screen, taps, types and opens apps until it's done. It asks before anything is sent, posted, bought or deleted.

The agent runs inside the app, on your own account: Claude Code with your Claude plan, Codex with your ChatGPT plan, or one of eight others. **No API key is needed**, and OpenCode's free models need no account at all.

<table>
<tr><td width="25%"><img src="docs/pictures/chats.png" alt="The Chats tab with three chats"></td><td width="25%"><img src="docs/pictures/chat.png" alt="A chat in which the agent turned on Do Not Disturb and typed a message"></td><td width="25%"><img src="docs/pictures/approval.png" alt="A card over the Messages app asking to approve a tap on Send, with Deny, Change and Approve"></td><td width="25%"><img src="docs/pictures/hands-free.png" alt="A hands-free chat listening, with sound waves and an End button"></td></tr>
<tr><td align="center" valign="top"><b>Chats</b><br>each with its own agent</td><td align="center" valign="top"><b>A chat</b><br>what it did, step by step</td><td align="center" valign="top"><b>Approvals</b><br>nothing is sent without you</td><td align="center" valign="top"><b>Hands-free</b><br>talk back and forth</td></tr>
</table>

<sub>Screenshots of Wren 0.4.0 in an Android emulator, before an agent was installed. The chats are samples written for the pictures. The approval card is a real one: a test program asked Wren to tap Send.</sub>

**[Download](https://github.com/NithishRamamourthy/wren-android/releases/latest)** · [Install](#install) · [Watch](docs/WATCH.md) · [Guide](docs/GUIDE.md) · [All features](docs/FEATURES.md) · [What's new](CHANGELOG.md) · [Privacy](docs/PRIVACY.md) · Built on [Buddy](https://github.com/ghorbelhamdi/buddy-android) by Hamdi Ghorbel (Apache-2.0)

## What it does

| | |
|---|---|
| **Uses your apps** | Reads the screen, taps, types and scrolls, or points at each step so you can do it yourself |
| **Asks first** | Approve, Deny or Change, before anything is sent, posted, bought or deleted |
| **Ten agents** | Claude Code, Codex, OpenCode, Antigravity, Grok, Copilot, Pi, Mistral Vibe, Muse Code and Hermes, alone or as a team in one chat |
| **Voice** | Talk to it and hear the replies, [hands-free](#hands-free-chat-and-hey-wren) if you like, in the phone's voice, in George's, which runs on the phone, ElevenLabs or others |
| **Background mode** | Works on a hidden screen while you use the phone |
| **Automation** | Notification rules, scheduled tasks, and routines that repeat a task without the agent: saved from an agent's work, or [taught by doing the task once](docs/GUIDE.md#teach) |
| **Memory** | [Short notes about you](docs/GUIDE.md#memory) that every chat gets, in a list you can edit; each change from a chat needs your OK |
| **Models on the phone** | Gemma 4 or Qwen3.5, which work offline once downloaded, or a server of your own |
| **Linux tools** | Files, projects and commands, even Android apps built on the phone |
| **On your watch** | Talk to it from a Galaxy Watch, follow a chat, stop it and answer its questions: [how to set it up](docs/WATCH.md) |
| **Other devices** | Your chats in a computer's browser over Tailscale, and approved commands over SSH |
| **Within reach** | A floating bubble, a Quick Settings tile, a home-screen widget and the assistant gesture |

<table>
<tr><td width="25%"><img src="docs/pictures/voice.png" alt="Voice settings with the Hands-free chat and Hey Wren switches"></td><td width="25%"><img src="docs/pictures/app-permissions.png" alt="A list of apps, each set to Trust, Ask first or Smart"></td><td width="25%"><img src="docs/pictures/tools.png" alt="The list of tools agents can use, in eight groups"></td><td width="25%"><img src="docs/pictures/settings.png" alt="The Settings menu, from Bubble and chat to Backup and about"></td></tr>
<tr><td align="center" valign="top"><b>Voice</b><br>hands-free chat and “Hey Wren”</td><td align="center" valign="top"><b>App permissions</b><br>how much it may do in each app</td><td align="center" valign="top"><b>Tools</b><br>switch off what it shouldn't use</td><td align="center" valign="top"><b>Settings</b><br>each part on its own page</td></tr>
</table>

## Install

You need a 64-bit phone with Android 11 or newer, and Wi-Fi for the first download (about 370 MB with Claude Code).

1. **Have an earlier Wren?** [Back it up and uninstall it](#updating) first.
2. Signed in to GitHub in the phone's browser, open the [latest release](https://github.com/NithishRamamourthy/wren-android/releases/latest) and download `wren.apk`. This repository is private, so the link works only for people who have access to it.
3. Open the file and let Android install it. If Play Protect stops it, tap **More details → Install anyway**.

### First set-up

Wren's own guide leads you through it:

1. **Pick an agent.**
2. **Turn on *Wren assistant*** under Accessibility, so it can see and use the screen. If it's greyed out: App info → ⋮ → **Allow restricted settings**, then try again.
3. **Install the agent and sign in** on its maker's own page. For Claude Code, that's Anthropic's page and your Claude plan.
4. **Let Wren run in the background** (battery: unrestricted).
5. **Try it** with something small.

Optional: a better voice for the replies, under Settings → Voice → When Wren speaks → **Voice**. [George](docs/GUIDE.md#george) runs on the phone, free and in English; ElevenLabs needs your own ElevenLabs account.

More in [Setup in detail](docs/GUIDE.md#setup-in-detail).

### On a watch

Optional, for a Galaxy Watch 4 or later or another watch with Wear OS 3 or newer. Install `wren-watch.apk` from the same release on the watch, then add the watch on the phone under Settings → Tools and connections → **Other devices → Add a watch**. A computer makes it easier, but the phone alone should do: [step by step](docs/WATCH.md#install-it).

<table>
<tr><td width="25%"><img src="docs/pictures/watch-home.png" alt="Wren's face on a round watch, with Tap to talk"></td><td width="25%"><img src="docs/pictures/watch-chats.png" alt="A list of chats on the watch"></td><td width="25%"><img src="docs/pictures/watch-working.png" alt="A chat at work on the watch: what it does, its step and a Stop button"></td><td width="25%"><img src="docs/pictures/watch-question.png" alt="Claude Code asks on the watch whether to send a message, with Deny and Approve"></td></tr>
<tr><td align="center" valign="top"><b>Talk</b><br>tap the face</td><td align="center" valign="top"><b>Chats</b><br>the ones on your phone</td><td align="center" valign="top"><b>Follow</b><br>or stop it</td><td align="center" valign="top"><b>Answer</b><br>its questions</td></tr>
</table>

<sub>The watch app in a Wear OS emulator, with sample chats.</sub>

### Signing in to Claude

Wren installs Anthropic's own Claude Code, unmodified, and you sign in to it on Anthropic's page. Wren doesn't see or keep that sign-in. Anthropic's terms allow this for your own use. Giving Wren to other people is another matter: see [the notes](docs/FEATURES.md#signing-in-to-claude).

## Hands-free chat and “Hey Wren”

Both are off until you switch them on in Settings → Voice.

- **Hands-free chat:** Wren listens, reads the reply aloud, then listens again. It works with any agent and with the voice you've set up. Start it with the sound-wave button beside the mic, or hold the bubble. Say “goodbye” or tap **End** to finish.
- **“Hey Wren”:** say it, in English, to start a hands-free chat, or a single request if hands-free chat is off. It needs phone control and a download of up to 63 MB. The phone itself listens for the two words, and nothing is recorded or sent before them. While it's on, Android shows its microphone dot, and it uses some battery.

Nothing you say in a hands-free chat approves a card. That takes a tap, unless you turn on both **Read replies aloud** and **Answer cards by voice**. [More in the guide](docs/GUIDE.md#hands-free).

## Safety

- **The app enforces the approvals, not the agent.** Messaging, email, shopping and money apps start on **Ask first**: Wren itself stops at buttons like Send, Pay and Delete until you approve.
- **You choose for each app:** *Trust* (no cards from Wren, so asking is left to the agent), *Ask first*, or *Smart* (a second AI checks each tap). **Ask before every tap** is there too.
- **It never types passwords, codes or card details.** Those steps are yours.
- **It can't approve for you.** Agents can't tap Wren's cards or change what they're allowed to do.
- **The main risk is text on the screen that tries to trick the agent**, in an email or on a web page. Read the cards before you approve.
- **Your screen goes to your agent's AI service** while it works, unless the model runs on the phone. Wren has no servers of its own. See [privacy](docs/PRIVACY.md).

## Updating

Once this repository has [a signing key of its own](#signing), install the new `wren.apk` over the old one, or tap Update in Wren. Nothing is lost.

Until then every build has a new key, and Android installs an update only over an app signed with the same one. So each update, and the first one with your own key, means:

1. **Back up:** Settings → Backup and about → **Backup and move** saves your chats, settings, rules and projects to Downloads/Wren.
2. **Uninstall** Wren, then install the new `wren.apk`.
3. **Restore** the backup in the same place.
4. **Sign in again.** Sign-ins, API keys, the ElevenLabs key, the accessibility switch, the “Hey Wren” switch and your watch aren't in the backup, nor are downloads such as George.
5. **Have a watch?** Remove Wren there, install the new `wren-watch.apk` and add the watch again.

## Limits

- **What has been tried:** 0.2.0 has been used on a Galaxy S25 Ultra. What 0.3.0 and 0.4.0 added was tested on a computer and in emulators before release, not with real voices, a real phone or a real watch. [The details](docs/FEATURES.md#what-was-tested-without-a-phone).
- **Screens that apps hide**, as many banking and payment apps do, are blank to it too.
- **Games and maps** without readable text often fail.
- **The lock screen, captchas and passwords** stay yours.
- **Live voice** needs Codex with a ChatGPT plan. Hands-free chat doesn't.
- **On the watch,** nothing listens by itself: it takes a tap. Payments, sign-ins and incognito chats stay on the phone.
- **“Hey Wren”** is English only, and similar-sounding words can set it off.
- **Models on the phone** suit simple, short tasks.

## Signing

Android installs an update only over an app signed with the same key. Without a key of its own, each build here is signed with a new one, and every update means uninstalling Wren and setting it up again. Make a key once, and that ends: previews, releases and the watch app are then all signed with it.

**1. Get Java**, which brings `keytool`. On Windows, in PowerShell; close PowerShell afterwards and open it again:

```powershell
winget install -e --id EclipseAdoptium.Temurin.21.JDK
```

**2. Make the key.** It asks for a new password twice (letters and digits, and nothing shows while you type):

```powershell
cd $HOME
keytool -genkeypair -keystore wren.jks -alias wren -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Wren"
```

**3. Copy it as text:**

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\wren.jks")) | Set-Clipboard
```

On Linux that is `base64 -w0 wren.jks`, on a Mac `base64 -i wren.jks | pbcopy`.

**4. Add two secrets** in this repository under Settings → Secrets and variables → Actions → **New repository secret**: `WREN_KEYSTORE_B64` (paste) and `WREN_KEYSTORE_PASSWORD` (the password).

**5. Keep `wren.jks` and its password** somewhere safe that isn't only this computer. A lost key can't be replaced, and GitHub doesn't show a secret again. Never commit the file or give it to anyone: whoever has both can sign an app that installs over your Wren.

The first Wren signed with the key still needs [one last uninstall](#updating), on the phone and on the watch. Every one after it installs over the last, and keeps your chats, sign-ins and settings. If a build fails at “Restore the signing key”, its message says which secret is wrong.

## Build

GitHub Actions builds both APKs. A pull request gets a preview on the releases page; a push to `main` releases the version in `BuildInfo.java`, if it isn't out yet. To release a new one, raise `VERSION` and `VERSION_CODE` there.

On a computer with JDK 21, the Android SDK (platform 36) and NDK 27:

```bash
git submodule update --init
export ANDROID_NDK_HOME=$ANDROID_HOME/ndk/<27.x>
native/build.sh                  # proot and the other native programs
tools/engine_for_gradle.sh       # optional: the engine that runs Qwen4
tools/run_tests.sh               # what can be tested without a phone
./gradlew assembleRelease        # app/build/outputs/apk/full/release/ and watch-app/build/outputs/apk/release/
```

Where things are: `app/src/main` (chats, agents, Linux), `app/src/screen` (using the screen), `app/src/full` (bubble, background mode, updates, tile, widget), `watch-app` (the watch), `app/src/watch` (how the two talk), `linux` (the scripts that run the agents), `native` and `third_party` (proot and the rest).

## Credits and licences

Wren is built on [Buddy](https://github.com/ghorbelhamdi/buddy-android) 3.1.0 by Hamdi Ghorbel, under the [Apache License 2.0](third_party/buddy/LICENSE). [NOTICE](NOTICE) says what was changed, and [the feature list](docs/FEATURES.md) what differs. proot is GPL-2.0, and the other parts have licences of their own: [third-party components](third_party/README.md).

Wren is an independent project, not made by or affiliated with Anthropic, OpenAI, Google, xAI, GitHub, Mistral AI, Meta or ElevenLabs.

# Buddy's features in Wren

Every feature of [Buddy](https://github.com/ghorbelhamdi/buddy-android) 3.1.0, and where it stands in Wren 0.4.0.

**In** means the code is in the app and compiles. There was no phone where this was made, so nothing here was tested on one before its release. What was tested without one, an emulator included, is at the end. The [guide](GUIDE.md) says how to use each.

## Agents

| Feature | Wren | Notes |
|---|---|---|
| Claude Code, on your own Claude plan or an API key | In | See [Signing in to Claude](#signing-in-to-claude) |
| Codex, on a ChatGPT plan or key | In | |
| OpenCode, with free models and no account | In | |
| Antigravity, Grok, Copilot, Mistral Vibe, Muse Code | In | Each with its own maker's sign-in |
| Pi and Hermes | In, without a Claude plan | Each with an API key, a ChatGPT plan (Pi also a Copilot plan) or a service you add. Buddy also offers a Claude plan here; Anthropic keeps that to its own apps |
| Auto: free agents one after the other | In | |
| OpenRouter sign-in, other services, API keys | In | |
| Models, effort levels, usage and limits | In | |
| Remote Control and Codex sessions from another device | In | |
| Send now: a message that interrupts what the agent does | In | Not in a chat with a team |

## Using the phone

| Feature | Wren | Notes |
|---|---|---|
| Read the screen, tap, type, scroll, open apps, screenshots | In | |
| Double tap | Added | From Wren 0.1; Buddy doesn't have it |
| Floating bubble, steps shown as they happen, Stop | In | With Wren's bird |
| Approve, deny or change cards, enforced by the app | In | |
| Ask before every tap | Added | From Wren 0.1: Settings → Safety and approvals |
| Permissions for each app, safety reviewer, money apps set to Ask first | In | |
| Never types passwords, codes or card details | In | |
| "Show me how": points at each step | In | |
| Notification rules, replies with a countdown | In | |
| Background mode on a hidden screen (Wireless debugging) | In | |
| Approved `adb shell` commands | In | |
| Calls, texts, calendar, location, clipboard, alarms | In | Calls and texts are off until you turn them on |
| Assistant gesture, headset button, sharing, home shortcuts | In | |
| Quick Settings tile and home-screen widget | Added | From Wren 0.1 |

## Working in chats

| Feature | Wren | Notes |
|---|---|---|
| Chats with search, archive, incognito, attachments, formulas | In | |
| Teams of agents | In | |
| Background browser | In | |
| Routines and scheduled tasks, also on events and beside other chats | In | |
| Teach a routine by doing it yourself | Added | Wren 0.5. Not for games, maps or two-finger gestures: [guide](GUIDE.md#teach) |
| Memory across chats, for every agent | Added | Wren 0.5. Each change waits for your OK: [guide](GUIDE.md#memory) |
| Voice in and out, Parakeet on the phone, live voice | In | Buddy's choice of the pause that ends voice input is in too. In a hands-free chat a pause always ends your turn |
| Hands-free chat: listens again after each reply, with any agent and voice | Added | Wren 0.3. Off until switched on: [guide](GUIDE.md#hands-free) |
| Instant commands: timers, alarms, torch, volume, Wi-Fi and Bluetooth without the agent | Added | Wren 0.5. In English: [guide](GUIDE.md#instant) |
| Speed check: where the time of a request goes | Added | Wren 0.5. Off until switched on: [guide](GUIDE.md#speed-check) |
| George, a voice for the replies that runs on the phone | Added | Wren 0.5. English only, after a download: [guide](GUIDE.md#george) |
| “Hey Wren”, heard on the phone itself | Added | Wren 0.3. Off until switched on. English only |
| Skills and MCP servers, also ones that run on the phone as a command | In | |
| Cost of a run | Added | From Wren 0.1, for Claude Code on your own Anthropic API key |
| Backup and restore, storage, themes, setup guide | In | Wren starts on its own violet. A backup made by Buddy isn't read |
| 20 languages | In | What Wren adds itself (tile, widget, update messages, hands-free chat, “Hey Wren”) is in English only |

## On a watch

| Feature | Wren | Notes |
|---|---|---|
| The watch app: talk, type, follow and stop chats, approve and answer, routines, rules, usage | In | With Wren's bird and violet, as `dev.nithish.wren.watch`. For Wear OS 3 or newer; Buddy's also runs on Android 6 watches. [Guide](WATCH.md) |
| Pairing by a six-digit code, encrypted over Bluetooth, no internet permission | In | On Bluetooth services of its own, so a watch never reaches a Buddy on the same phone by mistake |
| Approve while the phone is locked, show the phone's screen | In | Both off until switched on, for each watch |

## Linux, files and computers

| Feature | Wren | Notes |
|---|---|---|
| Linux tools, terminal, project folders, file browser | In | |
| Building Android apps on the phone and installing them | In | |
| Chats in a computer's browser over Tailscale | In | |
| Commands on a computer over SSH, approved first | In | |
| SSH from Termux | In | |
| Phone tools as a local MCP server, with a token | In | On its own ports, so Wren and Buddy can be installed side by side |
| The stdio bridge (`mcp-bridge/`) | Partly | Run from a clone of this repository. Buddy's is on npm; publishing Wren's is a choice for its owner |

## Models without a cloud

| Feature | Wren | Notes |
|---|---|---|
| Gemma 4 and Qwen3.5 on the phone (llama.cpp) | In | |
| Qwen4 35B-A3B on the phone (Buddy Engine) | In | A 31 GB download. Buddy tested it on one phone, a Snapdragon 8 Gen 3 with 16 GB |
| Your own server: Ollama, LM Studio, llama.cpp | In | |

## Updating

| Feature | Wren | Notes |
|---|---|---|
| Checks for updates and updates itself | Differently | From this repository. While it is private, through the GitHub sign-in in Wren. It needs one signing key for all versions: see the [README](../README.md#signing) |

## Left out

| Feature | Why |
|---|---|
| Buddy Code and Buddy MCP | Two more apps, made for Google Play's rules, and the watch app's version for them. Everything they do is in the full app |
| The F-Droid build, Obtainium instructions | They need a public repository |
| Pasting a Claude `setup-token`, a Claude plan in Pi and Hermes, reading Claude's sign-in code off the screen | Anthropic's terms: a Claude plan is for Claude Code's own sign-in, and other apps may not collect it |
| Reporting problems to Buddy's makers, its website and its MCP listings | They are Buddy's. "Report a problem" opens an issue in this repository |
| The model benchmark | A tool for Buddy's website, not part of the app |

## Signing in to Claude

Wren installs Anthropic's own Claude Code, unmodified, with Anthropic's installer, and you sign in to it on Anthropic's page with your Claude plan. Wren doesn't see or keep that sign-in. Anthropic's [legal page for Claude Code](https://code.claude.com/docs/en/legal-and-compliance), read on 25 December 2026, allows a person to use their own plan this way, also where another app runs Claude Code. It doesn't allow an app's maker to offer a Claude sign-in of their own, to pass plan credentials on, or to run Claude Code for other people without Anthropic's commercial terms. So: fine for your own phone; read that page again before giving Wren to others.

With no Claude plan either, OpenCode's free models work with no account.

## What was tested without a phone

- The whole app compiles, and the tests in `tools/run_tests.sh` pass: the approval rules, the shell guard, what each agent's recorded output turns into, limits and retries, drafts, voice, notices, teams, the page for other devices, the strings in all 20 languages.
- The workflow builds both APKs. It checks that the phone app's native programs, assets and licences are inside, and that the watch app has no permission beyond its five, none of them for the internet.
- In GitHub's Android 14 emulator, the APK installs, the setup guide opens, the accessibility service starts, and all 36 screens and the Quick Settings tile open without a crash (`tools/smoke_test.sh`). The pictures it takes are kept with the workflow run. No agent was installed or signed in there.
- There too, `tools/smoke_voice.sh`: with both voice features off Wren doesn't touch the microphone; with them on, the keyword helper runs, hears words in recordings and rests with the screen off, and a hands-free chat starts, listens and ends, also after phone control was switched off and on. The emulator has no sound, and runs the helper as an x86_64 program: the phone's arm64 one was run on a computer with qemu.
- There too, `tools/smoke_george.sh`: George's files come from where Wren fetches them and match their checksums, “Hear George” plays sound and ends, and Remove brings the phone's voice back. The emulator runs his helper as an x86_64 program too. On a computer, a speech recognizer wrote down what he said word for word, but for the spelling of one name; how soon he starts on a phone isn't known.
- There too, `tools/smoke_instant.sh`: a timer, an alarm, the volume and the torch typed in a chat are done without an agent, and Android agrees; Wi-Fi and Bluetooth switch at once through background mode's helper, and without it Android's own switch opens; the speed check times a made-up agent and holds none of its words. How Samsung's Clock and One UI take them isn't known. On a computer, `tools/instant-test.sh` tries over 300 phrases, among them those that must go to the agent.
- There too, `tools/smoke_teach.sh`: a note is added to the memory page and a password refused; a routine is taught by tapping and typing in the phone's own apps, what was typed is nowhere in Wren's files, and the saved routine runs to its end. A made-up agent asks to remember something: the card shows the words, and only Approve keeps them. Other apps, a real finger and a signed-in agent weren't tried.
- There too, `tools/smoke_move.sh`: a chat, its look and the hands-free switch, made in the last release, open in this version, both from its backup and from its own files.
- In a Wear OS 5 emulator with a round screen, `tools/smoke_watch.sh`: the watch app asks for the phone and for its permission, and with a made-up phone inside it lists chats, shows one at work and a finished one, takes a message and answers a question.
- With a phone emulator beside it, over a Bluetooth the two share, `tools/pair_test.sh`: the watch is added on the phone, both show the same six digits, the watch reads a chat, says so when the phone is out of reach, and connects again.
- “Hey Wren” on a computer, with 200 computer-made American and British voices: 83% heard when clear, 77 to 78% when quiet or noisy, 7% of sound-alikes such as “Hey rent” and “Hey Renee” taken for it, and no false alarm in an hour of other speech. Real voices and rooms will differ.

## What needs a phone or a watch

Everything on screen: installing an agent and signing in, the accessibility service, taps and typing in real apps, the bubble, background mode, notifications, voice, the browser, models on the phone, the tile and the widget.

On the watch: a real Galaxy Watch, its microphone and speech into words, its battery, and installing the app over Wi-Fi.

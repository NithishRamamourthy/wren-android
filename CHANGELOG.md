# What's new in Wren

The APKs are on the [releases page](https://github.com/hawk0x/wren-android/releases). Up to 0.4.0 each one was signed with a key of its own, so [back up and uninstall](README.md#updating) the old Wren before installing a newer one. From the first one with [this repository's own key](README.md#signing), a new version installs over the old one.

## 0.5.1 (31 December 2026)

- **Updates work again:** this repository moved to [hawk0x](https://github.com/hawk0x/wren-android) on GitHub, and Wren only takes updates from the address it knows. **On 0.5.0, install this one by hand once:** download `wren.apk` and install it over the old one. Nothing is lost, and later versions update from inside Wren again.
- Links in the app and the guides lead to the new address.

## 0.5.0 (30 December 2026)

- **George:** a British voice for the replies that runs on the phone itself, free and with no account. Download him under Settings → Voice → When Wren speaks → Voice. He speaks English; other languages stay with the phone's voice. [More](docs/GUIDE.md#george).
- **Instant commands:** Wren does timers, alarms, the torch, the volume, Wi-Fi and Bluetooth itself, at once, without your agent. Wi-Fi and Bluetooth need background mode, or your tap on Android's own switch. [More](docs/GUIDE.md#instant).
- **Speed check:** times each part of your requests and gives a summary to send on, without your words in it. [More](docs/GUIDE.md#speed-check).
- **Updates without uninstalling:** [how to give the repository a signing key](README.md#signing), tried out step by step on Windows. A build says which part is wrong when the key doesn't fit.
- **Memory across chats:** short notes about you that every chat gets, whichever agent it is. Say “remember that…” or “forget that…” and approve the card, or edit the list under Settings → Tools and connections → Memory. [More](docs/GUIDE.md#memory).
- **Teach a routine by doing it:** Settings → Background and automation → Routines → Teach a routine, then do the task once yourself. You check, trim and name the steps before they're saved. [More](docs/GUIDE.md#teach).

## 0.4.0 (27 December 2026)

A watch app, and everything new in [Buddy](https://github.com/ghorbelhamdi/buddy-android) 3.1.0 by Hamdi Ghorbel (Apache-2.0).

- **Wren on your Galaxy Watch:** talk to it, follow a chat, stop it, and approve or answer its questions from the wrist. It's a second file, `wren-watch.apk`: [how to set it up](docs/WATCH.md).
- **A new look** for chats, settings and the bubble. Wren's bird and violet stay.
- **Send now:** hold a message you added while the agent works, and it stops what it's doing and reads that first.
- **Longer voice input:** choose after how long a pause it stops listening, or never.
- **MCP servers that run on the phone,** as a command, beside those with an address.
- **Scheduled tasks** no longer wait for other chats to finish.
- **Stricter approvals:** more checks around cards, background mode and the phone tools.
- **Qwen4 on the phone** reads faster, on phones that can run it.
- Many fixes.

Hands-free chat and “Hey Wren” work as before, and a pause still ends your turn there, whatever you choose for the mic.

Tested on a computer and in phone and watch emulators, not on a real watch: [what was tested](docs/FEATURES.md#what-was-tested-without-a-phone).

## 0.3.0 (25 December 2026)

Hands-free chat and “Hey Wren”, both off until you switch them on in Settings → Voice.

- **Hands-free chat:** Wren listens, reads the reply aloud, then listens again. It works with any agent and the voice you've set up, and needs no ChatGPT plan. [How to use it](docs/GUIDE.md#hands-free).
- **“Hey Wren”:** say it to start talking. The phone itself listens for the two words, in English only.
- With both off, Wren uses the microphone just as 0.2.0 did.

Tested on a computer and in an Android 14 emulator before release, but not with real voices on a phone.

## 0.2.0 (25 December 2026)

Wren, rebuilt on [Buddy](https://github.com/ghorbelhamdi/buddy-android) 3.0.0 by Hamdi Ghorbel (Apache-2.0).

- **No API key needed:** ten agents run inside the app on your own account, such as Claude Code with a Claude plan. OpenCode's free models need no account.
- **Approval cards** before anything is sent, posted, bought or deleted, and permissions for each app.
- **Background mode,** notification rules, scheduled tasks and routines.
- **Teams** of agents, a background browser and Linux tools.
- **Voice** in and out, and models that run on the phone.
- **Kept from 0.1:** the Quick Settings tile, the home-screen widget, double tap and “Ask before every tap”.

[Every feature, and what was left out](docs/FEATURES.md). Tested in an Android 14 emulator before release: every screen opens without a crash.

## 0.1.2 (18 December 2026)

The first Wren. It used the phone with Claude, through a Claude API key.

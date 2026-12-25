# What's new in Wren

The APKs are on the [releases page](https://github.com/NithishRamamourthy/wren-android/releases). Each one so far is signed with a key of its own, so [back up and uninstall](README.md#updating) the old Wren before installing a newer one.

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

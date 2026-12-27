# Wren on your watch

A small app for your Galaxy Watch, or another watch with Wear OS. Tap Wren's face and say what you want, follow a chat while its agent works, stop it, and answer its questions, with the phone in your pocket. The agents run on the phone as before: the watch talks only to your own phone, over Bluetooth.

<table>
<tr><td width="25%"><img src="pictures/watch-home.png" alt="Wren's face on a round watch, with Tap to talk"></td><td width="25%"><img src="pictures/watch-chats.png" alt="A list of chats on the watch"></td><td width="25%"><img src="pictures/watch-working.png" alt="A chat at work on the watch: what it does, its step and a Stop button"></td><td width="25%"><img src="pictures/watch-question.png" alt="Claude Code asks on the watch whether to send a message, with Deny and Approve"></td></tr>
<tr><td align="center" valign="top"><b>Talk</b><br>tap the face</td><td align="center" valign="top"><b>Chats</b><br>the ones on your phone</td><td align="center" valign="top"><b>Follow</b><br>or stop it</td><td align="center" valign="top"><b>Answer</b><br>its questions</td></tr>
</table>

<sub>The watch app in a Wear OS emulator, with sample chats.</sub>

- [Before you start](#before-you-start)
- [Install it](#install-it)
- [Connect it](#connect-it)
- [What you can do from the watch](#what-you-can-do-from-the-watch)
- [What stays on the phone](#what-stays-on-the-phone)
- [Two switches for each watch](#two-switches-for-each-watch)
- [Privacy](#privacy)
- [Battery](#battery)
- [When it doesn't connect](#when-it-doesnt-connect)

## Before you start

| | |
|---|---|
| **Watch** | Wear OS 3 or newer: a Galaxy Watch 4 or later, such as the Galaxy Watch 7, or a Pixel Watch. **Nobody has tried it on a Galaxy Watch yet.** [What was tested](FEATURES.md#what-was-tested-without-a-phone) |
| **Phone** | Wren 0.4.0 or newer. The watch must be paired with this phone in the usual way (Galaxy Wearable) |
| **To install it** | A computer with [adb](https://developer.android.com/tools/releases/platform-tools), or [the phone alone](#without-a-computer) |

Install Wren 0.4.0 [on the phone](../README.md#install) first.

## Install it

The watch app is `wren-watch.apk`, beside `wren.apk` on the [releases page](https://github.com/NithishRamamourthy/wren-android/releases/latest). Download it signed in to GitHub, as this repository is private. It isn't on Google Play, so the watch takes it over Wi-Fi debugging, which you turn on once.

### 1. Prepare the watch

1. Join the watch to the same Wi-Fi as the computer or phone you install from: **Settings → Connections → Wi-Fi**.
2. **Settings → About watch → Software information**: tap **Software version** five times. A message says that developer mode is on.
3. **Settings → Developer options**: turn on **ADB debugging**, then **Wireless debugging**, and allow it on this Wi-Fi.
4. If there is **Turn off automatic Wi-Fi**, turn that on too. Otherwise the watch may leave the Wi-Fi while your phone is near.

(On other watches it's **Settings → System → About**, and **Build number** seven times.)

### 2. Install from a computer

In **Wireless debugging** on the watch, tap **Pair new device**. It shows a code, an address and a port. On the computer, in the folder with the file:

```
adb pair ADDRESS:PAIRING_PORT
adb connect ADDRESS:PORT
adb -s ADDRESS:PORT install wren-watch.apk
```

The first command asks for the code. For the other two, go back one page on the watch: the port on the Wireless debugging page is a different one.

<a id="without-a-computer"></a>
### Or without a computer

The phone can run the same commands, on the same Wi-Fi as the watch. This should work but hasn't been tried with Wren.

1. Install [Termux](https://f-droid.org/packages/com.termux/) from F-Droid, and download `wren-watch.apk` in the phone's browser.
2. In Termux, get adb and let Termux see your downloads:

```
pkg install android-tools
termux-setup-storage
cd ~/storage/downloads
```

3. Run the three `adb` commands above there.

There are also file managers for the watch on Google Play that install an APK sent from the phone's browser. Those are other people's apps, some of them paid, and weren't tried either.

### 3. Tidy up

Turn **Wireless debugging** and **ADB debugging** off again.

**To update it,** first look at how your Wren is signed. With [a signing key of the repository's own](../README.md#signing), install the newer file over it with `install -r`: the connection and settings stay. Without one, remove Wren from the watch, install the new file and connect it again. It can't look for updates itself.

## Connect it

1. **On the phone,** open Wren → **Settings → Tools and connections → Other devices** and tap **Add a watch**. Android may ask for *Nearby devices*. You have three minutes, and leaving this page ends the try.
2. **On the watch,** open Wren and tap the phone button. Allow *Nearby devices*. If the watch knows several phones, pick yours.
3. **Compare the code.** Each shows six digits, and they must be the same. If they differ, tap **Deny** on the phone.
4. **If they are the same,** tap **Approve** on the phone and the check mark (*Same code*) on the watch.

From then on the watch connects by itself when you open the app.

## What you can do from the watch

- **Talk:** tap Wren's face for a new chat, or the microphone in a chat. The first time, allow the microphone. If Wren on the phone has never used its own, tap the microphone in a chat there first and allow it. Tap the check mark when you're done: it listens for two minutes at most, and words that were cut off there wait for a tap on Send. The others show first and go by themselves after two seconds, unless you tap the round arrow (*Say it again*) or swipe the screen away. To send them with a tap instead, turn off **Send by itself** in the app's settings on the watch (**Controls → Settings**).
- **Type** with the watch's own keyboard, or tap a ready answer such as *Yes* or *Go on*. An old watch may have no keyboard: the button for it shows once you have installed one.
- **Follow a chat:** what its agent does now, its step and the time, then the answer. The list has up to 20 chats: those at work, then pinned and recent ones. A chat shows its last messages.
- **Stop** a chat, a team, or everything at once (**Controls → Stop all**).
- **Answer questions:** the watch vibrates and shows what is asked. Approve, deny, pick an answer, or say your own. When a question goes ahead by itself after a countdown, a tap makes it wait.
- **Start a chat your way** (**Chats → New chat**): with its agent, model, thinking, Linux tools and background mode. Under **More** in a chat you can change these and its approvals, make a team, and pin, archive or delete it. What your Wren doesn't have isn't listed.
- **Controls:** switch notification rules, see how much of your plans is used, and open **Routines**. That lists the chats with a schedule, to run now or to switch on and off, and the phone's own routines, to run. Those work on the phone's screen, so it has to be unlocked, and the ones with blanks to fill in aren't listed.

A question that comes while the app is closed shows when you open it. When a task you started on the watch asks something or ends meanwhile, the phone posts a notification, which Wear OS shows on the wrist like your others. What only the phone may show stays there.

If your watch lets you choose its assistant app, you can pick Wren: it then listens at once, and what it heard waits for your tap.

Hands-free chat and “Hey Wren” are the phone's: the watch listens only after a tap.

## What stays on the phone

- **Money.** For a question about paying, buying or ordering, and for a step in a bank or payment app that needs your OK, the watch says only *Finish on your phone*, not what it is about. Wren goes by the app's name and by a list of words in English, German, French, Spanish, Portuguese and Italian: a question it doesn't recognize, say in another language, shows on the watch like any other.
- **Incognito chats.** They never show on the watch, nor does it say that one is asking something.
- **Signing in, and steps for your own hand.** You sign in to agents on the phone. When an agent needs you to do something on its screen, the watch says *Finish on your phone*.
- **Long approvals.** A step whose text is longer than 1,500 characters can be denied on the watch, but only approved on the phone.
- **Giving agents more.** When you make a chat ask less, turn on Linux tools or background mode for it, or switch on a schedule or a notification rule, the phone asks you first. Making it ask more, or switching these off, works at once.
- **Files and pictures.** Chats are text only on the watch.

## Two switches for each watch

Both are off at first, under the watch's name in **Other devices** on the phone.

- **Approve while the phone is locked.** With the phone locked you can still read, write, stop, deny and answer questions from the watch, but approving needs the phone unlocked. With this on, a yes on this watch also counts while the phone is locked, for steps that need no screen.
- **Show the phone's screen.** While an agent works, the phone button in its chat, or **Controls → Screen**, shows what it sees, one picture after the other, to look at only. Never while a money app or Wren itself is in front, nor while a question waits that only the phone shows: the watch then says that there's no picture, and goes on when there is one again.

## Privacy

- **What you say** goes from the watch to your phone over Bluetooth, only while the watch shows that it listens. On the phone it is turned into words by the voice engine you chose in **Settings → Voice**, as when you talk to the phone: Claude's and ChatGPT's dictation send the sound to that service, the phone's own recognizer is often Google's, and Parakeet keeps it on the phone. For a language that Claude's dictation or Parakeet doesn't know, Wren uses the phone's recognizer.
- **No internet from the watch.** The app has no internet permission: Bluetooth to your phone is its only connection.
- **Its own key.** Each watch gets a key when you add it. The key is never sent, everything between the two is encrypted with it on top of Bluetooth, and both sides store it encrypted, outside backups.
- **On the watch** the app keeps the key, your phone's name and address, and its own settings. It saves none of your chats.
- **Set a lock on the watch.** While the watch is locked, Wren there shows only its face, and nothing can be done with it. Without a lock, whoever holds the watch can use it.
- **Remove** a watch, for example a lost one, under **Other devices** on the phone: it's out at once. **Forget this phone**, in the app's settings on the watch, deletes the key there.

What you type goes through the watch's own keyboard, and **Read aloud** (off at first, in the app's settings on the watch) uses the watch's own voice. Those aren't part of Wren.

More in [the privacy page](PRIVACY.md).

## Battery

**On the watch,** the app is connected only while it's open and for up to a minute after. Otherwise nothing of it runs. Close the phone's screen there when you've seen enough: the pictures keep coming while the agent works, and the watch's display stays on for a minute after your last touch.

**On the phone,** let Wren run without battery limits: if the Other devices page shows **Battery optimization**, tap **Fix**. Otherwise Android may stop Wren while the phone sleeps, and the watch can't reach it. The phone stays awake while a task you started on the watch goes on.

## When it doesn't connect

| The watch says | What to do |
|---|---|
| Phone out of reach | Bring the phone closer, check that its Bluetooth is on and that Wren may use *Nearby devices* (Android 12 and newer), unlock it and open Wren there once. If it keeps happening, see [Battery](#battery). The small button opens the app's settings, where you can forget that phone |
| Your phone isn't ready | Tap **Add a watch** on the phone first, and stay on that page |
| Wren didn't answer | Wren 0.4.0 or newer must be on the phone. Tap **Add a watch** on the phone, then try again on the watch. If you have several phones, check that you picked the right one |
| No phone found | Pair the watch with the phone over Bluetooth first |
| Your phone doesn't know this watch | It was removed on the phone, or its key no longer fits. Connect it again |
| Bluetooth is off, Bluetooth isn't allowed | Turn it on or allow it, with the button below or in the watch's own settings |
| Update Wren | The two apps are too far apart. Update both |
| This app belongs on your watch | It was installed on the phone. Remove it there and [install it](#install-it) on the watch |

**It connects, but doesn't understand you?** The watch says why. If the phone's voice engine can't hear the watch, pick another one in Wren on the phone, under **Settings → Voice**: the phone's own recognizer can do it only from Android 13 on, and not on every phone.

**No Add a watch on the phone?** Update Wren there. Something else, or a watch that isn't named here? Open an [issue](https://github.com/NithishRamamourthy/wren-android/issues) with your watch's name, its Wear OS or Android version, and what worked.

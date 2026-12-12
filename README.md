<h1 align="center">Are We Still On?</h1>

<p align="center">
  Picks the plans out of your WhatsApp, Instagram, Messenger and text chats (plus Telegram, Signal and Discord), so "drinks Friday at 7?" doesn't get lost under 200 memes.
</p>

<p align="center">
  <a href="https://github.com/wellsey001/are-we-still-on/releases/latest"><img src="https://img.shields.io/github/v/release/wellsey001/are-we-still-on?label=download&color=FF7A59" alt="Latest release"></a>
  <a href="https://github.com/wellsey001/are-we-still-on/actions/workflows/build-apk.yml"><img src="https://github.com/wellsey001/are-we-still-on/actions/workflows/build-apk.yml/badge.svg" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white" alt="Android 12+">
  <img src="https://img.shields.io/badge/internet-none-555" alt="No internet">
</p>

---

## What it does

- **Spots plans.** When a message has a day or time ("Friday", "tomorrow", "half 7", "the 19th") *and* something to do or plan-ish words ("drinks", "cinema", "let's", "fancy", "booked"), it becomes a card under *Just spotted*, and you get a notification.
- **Reads a few messages together.** "fancy the cinema?" followed by "thursday 7.30?" is one plan.
- **Keeps up with changes.** "Make it 8 instead" moves the plan (and its calendar event). "Can't make it, sorry" marks it *Might be off* and asks you: are we still on? "Sounds good, see you then" marks it *Confirmed*.
- **Who's coming.** In group chats, each card shows who's in, who's a maybe and who's out ("Dave, Sam ✓ · Jo ? · Max ✗"). One person dropping out doesn't call the plan off; only whoever suggested it can.
- **Reminders on the day.** A few hours before a plan you've kept, you get "Are we still on?" with buttons to open the chat or mark it off. Choose how far ahead (or switch it off) in Settings.
- **Home-screen widget.** *Coming up* shows your next three plans; tap one to jump to it.
- **One card per time.** Everything said about the same day and time (within an hour), in any chat, goes on one card.
- **Checks your calendar first.** If you've already got something on at that time, it asks: *Replace* that event with the plan, or *Ignore* the plan. Either way, nothing else for that time gets picked up.
- **One-tap calendar.** *Add to calendar* works straight from the notification once calendar access is on, so plans show up in Sundial or any calendar app.
- **Your group's lingo.** *Settings → My words* lets you teach it your own names: "spoons" means Wetherspoons (and usually drinks), "the usual" means curry, "you out?" means someone's making plans, or "standup" means it's never a plan.
- **Pick your apps.** WhatsApp, Instagram DMs, Messenger, texts, Telegram, Signal and Discord, each with its own switch in Settings. For Instagram it only reads direct messages, not likes or comments.
- **Private.** No internet permission at all. Everything is worked out on the phone with plain rules, not AI.

## Install

1. On your phone, open the **[latest release](https://github.com/wellsey001/are-we-still-on/releases/latest)** and tap **AreWeStillOn.apk**.
2. Open the app and tap **Allow notification access**, then switch on *Are We Still On?*.
3. **If the switch is greyed out** or you see "Restricted setting": Android blocks this for apps installed from a download. Go back, tap **Open App info**, tap **⋮** at the top right, choose **Allow restricted settings**, and try step 2 again.
4. Allow notifications. Calendar access is optional: it's asked for the first time you tap *Add to calendar*.

**Updating:** *Settings → Updates → Check for updates* shows your version and opens the latest release here, so you can compare and tap the APK if there's a newer one. The app never goes online itself.

**On Oppo / ColorOS:** if plans stop appearing after a while, go to *Settings → Battery → Are We Still On?* and allow background activity.

## Good to know

- It can only see messages that arrive as notifications **after** you switch it on. Muted chats, and chats you have open on screen while messages arrive, don't make notifications, so it won't see those.
- *Settings → Try a message* shows exactly what it makes of any text, which helps when a plan was missed or something silly was picked up.
- "At 7" is read as 7pm unless the message mentions breakfast, brunch or the morning. "Next Friday" means the Friday of next week; "Friday week" works too.

## How it's built

Kotlin + Jetpack Compose, no third-party libraries. A `NotificationListenerService` reads chat notifications, `PlanDetector` (plain Kotlin, with tests in `app/src/test`) finds the days, times, places and plan words, and `PlanEngine` decides whether a message is a new plan, a change, a call-off or a "yes". GitHub Actions runs the tests, builds the APK and publishes it to Releases on every push to `main`.

The workflow signs the APK with the key in the `SIGNING_KEYSTORE_BASE64` and `SIGNING_PASSWORD` repository secrets (the same ones as the other apps). Without them, each build uses a temporary key and won't install over the last one.

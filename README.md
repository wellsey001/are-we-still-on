<p align="center">
  <img src="docs/icon.png" width="128" height="128" alt="Are We Still On? icon: a coral question bubble and a white tick bubble">
</p>

<h1 align="center">Are We Still On?</h1>

<p align="center">
  Picks the plans out of your group chats, so "drinks Friday at 7?" doesn't get lost under 200 memes.<br>
  Then it keeps track of who's coming, what's changed, and whether it's still happening.
</p>

<p align="center">
  <a href="https://github.com/wellsey001/are-we-still-on/releases/latest"><img src="https://img.shields.io/github/v/release/wellsey001/are-we-still-on?label=download&color=FF7A59" alt="Latest release"></a>
  <a href="https://github.com/wellsey001/are-we-still-on/actions/workflows/build-apk.yml"><img src="https://github.com/wellsey001/are-we-still-on/actions/workflows/build-apk.yml/badge.svg" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white" alt="Android 12+">
  <img src="https://img.shields.io/badge/internet-none-555" alt="No internet">
</p>

---

## What it does

### Finds plans
- **Reads your chats as they arrive:** WhatsApp, Instagram DMs, Messenger, text messages, Telegram, Signal and Discord. Each app has its own switch, and for Instagram, Telegram, Signal and Discord it only reads real chat messages, not likes, comments or follows.
- **Spots a plan** when a message has a day or time ("Friday", "tomorrow", "half 7", "the 19th") *and* something to do or plan-ish words ("drinks", "cinema", "let's", "fancy", "booked"). It turns up under *Just spotted*, with a notification.
- **Reads a few messages together:** "fancy the cinema?" followed by "thursday 7.30?" is one plan.
- **One card per time:** everything said about the same day and time (within an hour), in any chat, goes on one card.
- **Knows a night out from a plan:** "great to see you tonight, don't feel too bad tomorrow, see you soon!" isn't a plan; "great seeing you, same again Friday?" is.
- **Learns your group's lingo:** *Settings → My words* teaches it your own names. "spoons" means Wetherspoons (and usually drinks), "the usual" means curry, "you out?" means someone's making plans, and "standup" means it's never a plan.

### Keeps up with it
- **Changes:** "make it 8 instead" moves the plan, and its calendar event and reminder with it.
- **Call-offs:** "can't make it, sorry" marks the plan *Might be off* and asks you: are we still on? 🤔
- **Who's coming:** in group chats, each card shows who's in, who's a maybe and who's out, like *Dave, Sam ✓ · Jo ? · Max ✗*. One person dropping out gets a notification, but only whoever suggested the plan can call it off.
- **Tidies up after itself:** once a plan's finished (its start time plus the event length in Settings, or the end of the day if it has no time), it moves to the **Archive** and its notifications clear themselves.
- **Reminders on the day:** a few hours before a plan you've kept, you get *"Are we still on?"* with buttons to open the chat or mark it off.

### Your calendar
- **Check, then add:** *Add to calendar* (on the card or the notification) first shows the plan's name, place, day, **start and end time**, so you can fix anything before it goes into Sundial or any calendar app. The end time starts at the event length from Settings; moving the start keeps the same length, and *All day* clears the times.
- **Checks for clashes first:** if you've already got something on at that time, it asks whether to *Replace* that event with the plan or *Ignore* the plan. Either way, nothing else for that time gets picked up.
- **Never deletes by accident:** deleting a card leaves its calendar event alone. Only *More → Remove from calendar* takes an event out.

### On your home screen
- **Coming up widget:** your next three plans, with time, place and how many are in. Plans that might be off show in red. Tap one to jump to it.

### Private
- **No internet permission at all.** Everything is worked out on the phone with plain rules, not AI, and nothing is sent anywhere.

## Install

1. On your phone, open the **[latest release](https://github.com/wellsey001/are-we-still-on/releases/latest)** and tap **AreWeStillOn.apk**.
2. Open the app and tap **Allow notification access**, then switch on *Are We Still On?*.
3. **If the switch is greyed out** or you see "Restricted setting": Android blocks this for apps installed from a download. Go back, tap **Open App info**, tap **⋮** at the top right, choose **Allow restricted settings**, and try step 2 again.
4. Allow notifications. Calendar access is asked for the first time you tap *Add to calendar*; it's also what lets the app check for clashes.
5. Optional: long-press your home screen, choose *Widgets*, and add **Coming up**.

**On Oppo / ColorOS:** if plans or reminders stop appearing after a while, go to *Settings → Battery → Are We Still On?* and allow background activity.

## Updating

*Settings → Updates → Check for updates* shows the version you have and opens the latest release here. If its number is higher, tap **AreWeStillOn.apk** and it installs over the top, keeping your plans, words and settings. The app never goes online itself.

## Settings

| Section | What's in it |
| --- | --- |
| **Try a message** | Type any message and see exactly what the app makes of it: the day, time, place, and why it is or isn't a plan. |
| **My words** | Your group's own names for places, activities and plans, plus words that mean "never a plan". |
| **Chats to read** | A switch for each chat app, and whether notification access is on. |
| **Tell me when** | Notifications for new plans and for changes or call-offs, and how long before a plan to remind you (1, 2, 3 or 5 hours, or off). |
| **Calendar** | Which calendar plans go into, and how long events last. |
| **Look** | Match system, *Night out* (dark) or *Daytime* (light). |
| **Tidy up** | Forget binned plans, or everything. Calendar events always stay. Finished plans are in the **Archive** at the bottom of the main screen. |
| **Updates** | Your version, and a link to the latest release. |

## Good to know

- It only sees messages that arrive as notifications **after** you switch it on. Muted chats, and chats you have open on screen while messages arrive, don't make notifications, so it won't see those.
- Chat apps repeat earlier messages with each new one; the app only looks at messages newer than the last one it read from that chat, so old messages don't turn into new plans.
- "At 7" is read as 7pm unless the message mentions breakfast, brunch or the morning. "Next Friday" means the Friday of next week; "Friday week" works too. Plans with no time are reminded about at 10am.
- Something picked up wrongly, or missed? Paste it into *Try a message* to see why, then add a word in *My words*, or open an issue with the message.

## How it's built

Kotlin + Jetpack Compose, no third-party libraries.

| Part | Job |
| --- | --- |
| `listen/ChatListener` | A `NotificationListenerService` that hands over chat notifications. |
| `listen/MessageReader` | Pulls the messages out of each notification: who sent them, which chat, and when. |
| `detect/PlanDetector` | Plain Kotlin rules for days, times, places, activities and plan words, with tests in `app/src/test`. |
| `listen/PlanEngine` | Decides whether a message is a new plan, a change, a call-off, a "maybe" or a "yes". |
| `calendar/Calendars` | Adds, moves and checks events in the phone's calendar. |
| `notify/` | Plan notifications, their buttons, and the reminders on the day. |
| `widget/PlanWidget` | The *Coming up* home-screen widget. |

GitHub Actions runs the tests, builds the APK, signs it with the key in the `SIGNING_KEYSTORE_BASE64` and `SIGNING_PASSWORD` secrets, and publishes it to [Releases](https://github.com/wellsey001/are-we-still-on/releases) on every push to `main`. Changes to the README and `docs/` don't trigger a build.

# Push notifications

Status: built in the app; needs a Firebase project and the server's half
(`docs/server-contract.md`, section 9) before a phone can receive one.

The first notification is **"A change is waiting for your approval"**: the
assistant parked a reply at a change (a Slack message, a calendar event)
that only its driver can approve. Then **"A question is waiting for your
answer"**, when a connected service asks the person something while its
tool runs. The server also sends **"Your answer is ready"**, "A chat
couldn't finish its answer" and "A bot handed a conversation to your team",
which the person chooses in Settings › Notifications. Tapping one opens
that chat, in Chats, inside the right organization.

## What the app does

- **Asked once, when it's worth it.** Not after signing in: the first time
  a page sends `notification-token`'s `offer` (the server sends it when a
  chat shows a change or question waiting for the person, or an answer
  still working after 15 seconds), the app shows a short explanation,
  "Want a nudge when it's ready?", worded for the reason, with Continue and
  Not now. On Android 13 and later Continue shows Android's permission
  prompt; on earlier versions, which have no prompt, it turns push on. The
  app remembers that it offered (`push` preferences, kept when someone
  signs out, so once per install) and never offers again after a decision,
  here or in Android's prompt. "Turn on" in Settings › Notifications still
  asks anyone who chose Not now.
- **Nothing reaches Firebase until the person allows it.** Firebase's token
  auto-init and analytics are off in the manifest. The app registers with
  Firebase only when a page asks for a token after the person allowed
  notifications.
- **Pages hear about it at once.** When the person allows notifications,
  every `notification-token` on screen gets its latest `connect` answered
  again with the token, so the page registers it without waiting for
  another page (Hotwire Native's bridge keeps the page's callback).
- **The page registers the token, not the app.** The bridge component
  replies with the token; the page posts it to `/native/push_registrations`
  with its own session and CSRF token, and posts it again at most once a
  day while push is on, so a token Firebase rotated reaches the server.
- **Signing out forgets the device.** When the app sees a sign-out (or a
  session that ended), it drops the token, unregisters from Firebase, and
  turns push off until someone turns it on again. The server deletes the
  registration when it signs the person out.
- **Data-only messages.** The server sends `kind`, `path`, `thread`,
  `title` and `body` as FCM data, never content from the chat, and
  `notification_id`, an id the app can't read. The app checks them
  (`Push.from`: a known kind, a path on this app's server), fetches the
  chat's words from the server with the id and the phone's notification key
  (`NotificationWords`, at most 5 seconds, the push's own words otherwise),
  and writes the notification itself:
  - approvals and questions on the "Approvals and questions" channel (high
    importance), answers, failures and hand-offs on "Answers" (default
    importance), which the person can silence in Android's settings apart;
  - one per chat (`thread` is the notification's tag), so a newer one
    replaces it;
  - tapping it opens the page in the app, as an App Link would;
  - the chat's title and the answer's start, or what waits and what's to
    decide, privately: a lock screen set to hide sensitive content shows
    the public version, which says only the push's own words;
  - `kind: resolved` removes the chat's notification, for a change approved
    or a question answered somewhere else.
- **The notification key.** The page registers the token and hands the app
  the key the server answered with (`notification-token`'s `key`); the app
  keeps it with its token in the `push` preferences and forgets it on
  sign-out. Until it has one for the current token it says `needsKey`, and
  the page registers at once.
- **Live Updates with steps.** Leaving a chat that's answering posts a Live
  Update (`LiveUpdates`) and asks the server to follow the chat; the server
  then sends `progress` data with each step ("Searching Todoist", how many
  steps) and the end, never the chat's words. The step shows as the Live
  Update's headline, and the end
  turns it into a quiet notification until the push for it takes its place.
  `LiveRuns` keeps each chat's run apart from its card: its start, newest
  revision and whether the person dismissed it (`LiveUpdateDismissed`), so
  a late message for another answer is dropped, the timer doesn't restart,
  and a dismissed run stays gone while a later one shows.
  The card is **Open Road**, the iOS Lock Screen card on every version:
  organization, steps, the words and the clock, the road, and a band when the
  person is needed, dark in both themes on purpose. A bot stands on a road it
  lays as it works, and only a finished answer has an end: no percentage, no
  estimate, no planned stages. `LiveArtwork` is a port of iOS's `RoadView.swift`
  in the same points, `LivePresentation` of what `OpenRoad.swift` works out, and
  `LiveCard` lays it out in RemoteViews under `DecoratedCustomViewStyle`.
  A tick per step, its height from `pace` (one digit, 1 to 4, per `trail`
  letter; even heights if it's absent or the wrong length), the bot in its
  pose, three bots then `+n` for agents. For a decision or a question the bot
  asks, its question mark beside it, and holds up an amber card with the
  service's logo, and the amber band has Review or Reply, which only open the
  chat. Failed is flat eyes beside a cracked road, stopped the same flat eyes
  at a wall, and a phase this build doesn't know a quiet dashed road.
  **The bot's poses** are the web's (`BotMark::Pose` in crmne/chatwithwork,
  its docs/ui/native-apps.md, "What a bot is doing, on the phones"): nine
  little scenes of the bot with the thing it works with in front of it
  (thinking, searching, reading, using, writing, planning, asking, done,
  failed), drawn in place of the bot, never beside it. Their squares are the
  server's own `BotMark::Pose.export`, bundled as `res/raw/bot_poses.json`;
  `script/bot-poses` writes it again from a checkout of the Rails app
  (`CHATWITHWORK=~/Work/chatwithwork script/bot-poses`) whenever the server's
  poses change, and its `source` names the commit. `LivePoses` reads and draws
  them as the web does: the bot's squares on its paper (`paper`, white for the
  assistant), a thing's paper white, faded ink black at 30%, ink black, the
  same in both themes. Each step's pose is the server's (`BotMark::Pose::STEPS`,
  `LivePresentation.STEP_POSES`, which a test holds to the JSON): `answer` and
  `run` think, `search` searches, `list` and `read` read, `use` uses, `write`
  and `make` write, `plan` plans, `ask` asks; before the first step and while
  agents run it thinks, a wait asks, ready is done, and failed, stopped and an
  unknown phase are failed's flat eyes. The card's bot (42.7dp) and the
  template's picture (48dp) draw the whole scene, which reaches past the bot to
  its right (up to 22 squares, `using`), so what follows it moves along; below
  40dp (the agents' bots, the template's tracker at 24dp) it's the pose's
  `small`, the bot alone with its eyes. **First frame only**: a notification
  can't animate, and the card and the template hold each pose's first frame,
  as iOS's Lock Screen does; the agents' three bots hold thinking's frames
  0, 2 and 4, so they don't look alike. Stepping by posting the card again at
  the pose's pace would only run while the app's process does (Android
  freezes a cached app within seconds), so it isn't done. An end message carries no steps, trail or
  services, so the card keeps them in its extras and draws its end from them.
  Finished and stopped cards show how long it took, from `heard_at` minus
  `started_at`, fixed.
  **Android 16 and later: the system's own Live Update.** Android promotes
  only standard templates (`Notification.hasPromotableCharacteristics`: asks
  with `setRequestPromotedOngoing`, ongoing, a title, a standard style, no
  custom views, not colorized, not a group summary, a channel above MIN, and
  `POST_PROMOTED_NOTIFICATIONS` in the manifest). So from API 36 the card
  isn't drawn: `LiveTemplate` dresses the same notification in
  Android's own template (`ProgressStyle` while it works), and the system promotes it to the status bar chip, the top
  of the lock screen and shade, and what phone makers build on it (OxygenOS 16
  and ColorOS 16's Live Alerts and Fluid Cloud, One UI's Now Bar). The chip is
  the bot mark's face (`BotMark::FACES`, `live_mark_*`) and a word of seven
  letters at most (`LivePresentation.chip`: Think, Search, Write, Review,
  Reply...). Laid out like a ride's Live Update: a bold line of what it's
  doing, the steps under it, the road with the bot walking it (its pose's
  `small`), and the bot in its pose on its own paper (`paper`, `Bot::Colours`)
  as the picture on the right. The road is
  `ProgressStyle`'s segments, one per step, as long as its `pace` tick is tall,
  so length is time spent; refused steps grey. The bot (the tracker) always
  stands two thirds along with the open road ahead of it, never creeping
  towards an end: as steps come, those behind it get shorter. So it never
  reads as how far along it is, the reason the first road (a bar of time
  already spent, its head at the right end) gave way to the moving bar on
  2026-11-07. Android draws a plain bar for more than 10 segments, so the
  oldest steps join into the first. Before the first step the bot stands at
  the start. A wait for the person turns the road ahead amber, says "Waiting
  for you" before the steps (Android drops colour from a promoted
  notification's text, so the amber is the road's and the chip's word), and
  carries Review or Reply. A finished road is green and walked to its end
  in the done pose; a failed or stopped one is flat grey, the bot where it
  stopped. In a person's chat Chat with Work's mark (`ic_mark`) walks the road
  and there's no picture, as the header already has the logo. The header's clock is the system
  chronometer. An end isn't ongoing, so it isn't promoted, and says its steps
  and time in words. Checked on the API 36.1 emulator (BE4B.251210.005): `PROMOTED_ONGOING`,
  the chip, lock screen and shade. The 36.0 image (BE2A) never promotes.
  On OxygenOS 16 each person turns on "Show Live Updates on Live Alerts" for
  the app (Notifications & Quick Settings > Live Alerts), off by default.
  So on OnePlus and OPPO phones from Android 16 (`LiveAlertsTip`), coming
  back from the first chat left answering, with notifications on, offers it once: "Follow answers
  in Live Alerts?", with Open settings (the app's notification settings,
  where the switch is) and Not now. Never on other phones: stock Android
  shows the chip unasked, and Samsung's Now Bar switch is in its lock screen
  settings, which no intent opens.
  From Android 16 the Live Update is posted in `onPause`, as the person
  starts to leave, not in `onStop`. Android shows an app's chip only once
  the app is off screen, so the chip can't show before the leaving
  animation ends, about half a second, whether the notification was posted
  long before or as the app left, and there's no morph into the chip like
  the Dynamic Island's. That part is the system's. Posting in `onPause`
  saves what's ours: on the API 36.1 emulator against the playground, the
  chip went from about 630 ms after the app began to leave to 480 ms. A
  pause that never leaves (a system dialog over the app) takes it away
  again in `onResume`, and `onStop` still posts it when `onPause` found no
  answer running yet (one sent just before leaving). Below Android 16 the drawn card waits for `onStop`,
  as encoding its pictures in `onPause` would hold the animation up.
  Below Android 16 the drawn card stays.
  To keep it visible the channel is `live_update` at default importance with no
  sound or vibration (it replaced `answering`, low, whose cards sat collapsed
  under Silent): it sits with current notifications, expands when it's first,
  and shows the bot's face in the status bar. Lower down the shade it's
  collapsed, to its words and clock, until tapped.
  Views in a notification can't load the app's fonts (`@font` is ignored), so
  the words are small pictures in Geist with content descriptions, which shrink
  to fit rather than cut off. The running clock is a real `Chronometer`, so it
  counts by itself: system font, and `05:16`, not iOS's Unbounded `5:16`.
  Every picture goes as PNG data (`Icon.createWithData`), not a bitmap: a
  notification is a few tens of kilobytes where the road alone would be half a
  megabyte as a bitmap. Updates only come with steps, and Android drops what
  passes 5 a second, so a burst loses frames, never the last state's truth for
  long. The road's width is worked out from the screen (the indent differs on
  Android 16); a shade that's narrower scales it down.
  The headline is the chat's title, or a bot's name and the title, which
  no push carries: each message's `title_ref` is asked for at
  `/native/live_titles/` with the notification key (`LiveTitles`,
  docs/server-contract.md, "The chat's title"), and the step's words go
  under it. Android 16's template wraps a long title to two lines in the
  expanded card and cuts it after that; collapsed it's one line.
  Below Android 16 the collapsed card's one line is the title, then the
  step's words, cut at the end. At large text sizes the drawn card cuts the
  title short at its end rather than shrinking it, and where the steps count
  would leave it only a few letters the count gives way (the road's ticks
  show the steps); the step's words beside the clock shrink to 60% of their
  size at most, then are cut at the end; and a logo that would leave the
  step's words a few letters goes, the words reading plain. TalkBack
  hears the title first in every state (starting, working, agents, writing, a
  decision, a question, finished, failed, stopped, a phase this build doesn't
  know), through the notification's ticker and the drawn card's
  descriptions (`LivePresentation.spoken`); without a title, as for someone
  who keeps words out of notifications, it hears the organization and the
  step, as the card shows. Android has no stale card: a Live Update the
  server stops updating times out after 30 minutes (the heartbeat comes every
  4), so there's no "Open to check" line to keep.
  The status bar masks (`live_mark_*` on Android 16, `live_chip_*` below)
  are the bot mark drawn on a 24dp canvas, the bubble's 16 squares scaled
  1.2 and centred on the circle around it, so the whole bot sits inside the
  circle a phone maker's capsule crops the icon to. Drawn edge to edge on a
  16dp canvas, as they were until 2026-11-18, OxygenOS's capsule cut the
  bubble's corners and the tail (Carmine: "the bot icon gets cut on
  Android's island at the top. Chat with Work icon fits"), while the round
  logo fits. Stock Android 16's chip never cropped it, and draws the bot at
  the logo's size now.
  Missing or blank activity labels fall back to the stable step kind.
  `answer` means thinking between steps; `write` means streaming the answer.
  Only the logos in `LiveServices` show; any other `service` shows none.
  A server-validated stale failure is dropped, and server timestamps survive
  following the same chat again so an old end cannot overwrite newer work.

The code: `push/PushNotifications.kt` (permission, opt-in, token, the
notification key, showing notifications), `push/PushMessagingService.kt`
(Firebase's callbacks), `push/Push.kt` (the payload), `push/NotificationWords.kt`
(fetching a notification's words), `push/LiveUpdates.kt` and
`push/LiveProgress.kt`, `push/LiveRuns.kt`, `push/LiveUpdateDismissed.kt` (Live Updates, their steps and runs), `push/LiveTitles.kt` (their chat's title), `push/LivePresentation.kt`
(state, pose, ticks), `push/LivePoses.kt` (the bot's poses, from `res/raw/bot_poses.json`), `push/LiveCard.kt` (the views), `push/LiveArtwork.kt` (the road and the words as pictures), `push/LiveServices.kt` (logos),
`push/LiveArtwork.kt` (the road as a picture below Android 16), and
`bridge/NotificationTokenComponent.kt`.

## Setting up Firebase

1. Create a Firebase project (it can be dedicated to the apps), and add
   three Android apps to it: `com.chatwithwork.app`,
   `com.chatwithwork.app.staging` and `com.chatwithwork.app.debug`.
2. Download `google-services.json` (one file covers all three) into
   `app/`. It's git-ignored: this repository is public. The build applies
   the Google Services plugin only when the file is there; without it,
   `BuildConfig.FIREBASE_CONFIGURED` is false, Firebase never starts, and
   the app reports push as on without a token, so pages register nothing.
3. For release builds in CI, keep the file as a secret (for example
   base64-encoded in `GOOGLE_SERVICES_JSON`) and write it to
   `app/google-services.json` before building.
4. For the server, create a service account with the Firebase Cloud
   Messaging API Admin role and give its JSON key to the Rails app
   (`firebase.service_account`, with `firebase.project_id`). The server
   contract says how to send.

## Trying it

Without Firebase, development builds show a push from adb, as if FCM had
delivered it (`app/src/debug/.../DebugPushReceiver.kt`; only the shell can
send it):

```sh
adb shell am broadcast -n com.chatwithwork.app.debug/com.chatwithwork.app.push.DebugPushReceiver \
  --es kind approval_waiting --es path /1000001/chats/42 --es thread chat-1000001-42 \
  --es title Acme --es body "'A change is waiting for your approval in Slack.'"

adb shell am broadcast -n com.chatwithwork.app.debug/com.chatwithwork.app.push.DebugPushReceiver \
  --es kind resolved --es path /1000001/chats/42 --es thread chat-1000001-42

# A Live Update's step (leave a chat while it answers first), then its end
adb shell am broadcast -n com.chatwithwork.app.debug/com.chatwithwork.app.push.DebugPushReceiver \
  --es kind progress --es path /1000001/chats/42 --es thread chat-1000001-42 \
  --es phase answering --es message "'Searching Todoist'" --es step search --es steps 3 --es sent_at $(date +%s%3N)
adb shell am broadcast -n com.chatwithwork.app.debug/com.chatwithwork.app.push.DebugPushReceiver \
  --es kind progress --es path /1000001/chats/42 --es thread chat-1000001-42 \
  --es phase answered --es message "'Your answer is ready.'" --es sent_at $(date +%s%3N)
```

The road's fields go the same way: `--es trail srrss --es pace 12341 --es
service google_drive --es services "'[\"slack\",\"google_drive\"]'"`, with `--es agents 3`, `--es
waiting_since <s>` or `--es heard_at <s>` where they apply.

For a synthetic card without a server, use the same broadcast with
`--es kind live_preview` (and `--es chat_title "'Acme renewal'"`, `--es
chat_bot "'Morning plan'"` for its headline). Debug builds create a Northwind Studio Live
Update before applying that progress; production has no such receiver.

A push with `--es notification_id <id>` fetches its words from the server
like FCM's would, with the key the page handed over; an id the server
doesn't know shows the push's own words.

Grant the permission first if the app hasn't asked yet:
`adb shell pm grant com.chatwithwork.app.debug android.permission.POST_NOTIFICATIONS`.
A granted permission also keeps the offer from showing,
which is how UI tests skip it (or `GrantPermissionRule` in an instrumented
test). To see the prompt again, clear the app's data
(`adb shell pm clear com.chatwithwork.app.debug`).
Against the iOS repository's playground (`server.py`), `/1000001/chats/42`
is a chat waiting for an approval.

For visual checks, capture Starting, a few steps, a deep trail, agents, writing,
a decision, a question, finished, failed, stopped and an old server's card in
both system themes. To check the lifecycle,
start with `live_preview` and send the end as ordinary `progress` with a
newer `sent_at` and no `steps`: the same card keeps its last count, stops its
timer and draws its end from the road it kept. After swiping away the
card, a later ordinary progress update must not bring it back. The normal
30-minute no-update timeout remains; no new timer estimates completion.
Android publishes notifications asynchronously. Automated captures must wait
for the initial ongoing card in `dumpsys notification`, send the desired
ordinary `progress`, then verify its exact title, count and ongoing flag
before capturing the system UI. The immediate update in `live_preview` alone
can arrive before Android has published the initial card.

With Firebase configured, allow notifications when the app asks (or turn
push on in Settings › Notifications), copy
the token the page registered (the server's `PushRegistration`), and send a
data message with the HTTP v1 API (`docs/server-contract.md`), or from the
Firebase console's messaging test with the same data keys.

## Not yet

- **Actions on the notification** (Approve, Deny): an approval needs the
  preview of what will be written, so it stays in the chat.
- **Other kinds of notification.** Add a setting for each in Settings ›
  Notifications first, as the server contract says, a kind in `Push.Kind`
  (unknown kinds are dropped), and a channel in
  `PushNotifications.createChannels` where people should silence it apart.
- **OEM islands below Android 16, and Xiaomi's.** OxygenOS 15 and ColorOS 15
  take third-party apps into Live Alerts only through OPPO's partner push
  integration (a `serviceId` OPPO approves), and HyperOS's focus notifications
  (`miui.focus.param`) need Xiaomi's review and a whitelist. Neither is
  public, so neither is wired in. Android 16's promoted template is the one
  route, and it isn't tried on a real Samsung, Xiaomi, OPPO or OnePlus phone
  yet.

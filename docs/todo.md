# What is left

The short list: what to do next, what is still to build, and what is built but not yet seen
working. The history of each item (what was found, where it was checked) stays in
[roadmap.md](roadmap.md#what-is-left); this file only says what remains. Last updated 2026-11-27.

Remove a line when it is built **and** seen working, and note where in the roadmap.

## Next, in this order

1. **Finish checking what is built** (the list [below](#built-not-yet-seen-working)). Most needs
   only the phone and the lab, and ten minutes. This is the gate to new features.
2. **The MVP options that are one switch each** (see [Options](#options)): they are what the
   phase 3 "done when" still lacks most visibly.
3. **The call screen's small things**: *End and answer*, the timer's format, haptics.
4. **A signed release APK run on a phone**: R8 passes, but Linphone under it was never started.
5. **Re-register on a network change**: see first what Wi-Fi off and on does.

Done on 2026-11-11: committed; remote at github.com/BobbyESP/Sona; CI green there (format, lint,
unit tests, both debug builds); `SOURCE_URL` correct.

## Still to build

### Call screen

- [ ] *End and answer* beside *Hold and answer*.
- [ ] *Reconnecting…* when the network changes during a call.
- [ ] The timer's format from the platform, not `"%d:%02d"`.
- [ ] Haptics: connected, ended, failed.
- [ ] Landscape and tabletop layouts; nothing truncated at 200% font scale.
- [ ] `CallActionProvider`, so the controls are contributions; *More* with call info.

### Keypad and Recents

- [ ] The split call button with the account picker (one account: the round button).
- [ ] Recents filters for incoming, outgoing and each account (today: All, Missed).
- [ ] Swipe to call back; selecting several by long press.
- [ ] Sona's calls in the phone app's history, and `ACTION_CALL_BACK`.
- [ ] Codec and quality in a call's details.

### Options

Each needs its declaration, its item with keywords, and whatever reads it.

- [ ] Calls: account for calls (default or ask), auto-answer (delay, speaker), full screen or
      banner when unlocked, answer by swipe, vibrate when ringing, the proximity sensor's switch.
- [ ] Audio: start calls on speaker, the dialpad haptics' switch. (Dialpad tones: built and heard on the phone 2026-11-12.)
- [ ] Network: start on boot (it always does).
- [ ] Privacy: hide caller on the lock screen.
- [ ] Contacts and history: only contacts with an address or number, name and sort order.
- [ ] Appearance: high contrast, the seed color's picker, dialpad letters, addresses under names,
      app language.
- [ ] Diagnostics: *Show SIP details*, reset everything.
- [ ] Accounts: choosing the color, a ringtone per account.

### Diagnostics

- [ ] The logs screen.
- [ ] The overview's network part (type, addresses, VPN, transport, ports) and the expiry
      countdown.
- [ ] Sharing a bundle: logs, trace, configuration without passwords.
- [ ] Linphone's own log (logcat, at *Every SIP message*) still prints `Authorization` headers.

### Shell

- [ ] `tel:` and `sip:` links open Sona.
- [ ] `PartyActionProvider` on a keypad suggestion (Contacts and Recents host them, 2026-11-27).
- [ ] List-detail on wide windows; the keypad as a supporting pane.
- [ ] The fast scroller in Contacts.
- [ ] The readiness step also after a first account added from the chip, not only the welcome.

### Under the surface

- [ ] Re-register on a network change (`NetworkMonitor`): first see what Wi-Fi off and on does,
      Linphone may already do it.
- [ ] A call in progress when the process dies is recorded at the next start.
- [ ] With *Always reachable* off, unregister a minute after leaving the app.
- [ ] Remote surfaces (headset, watch) answered within 5 seconds; a refused hold told to Telecom.
- [ ] TLS against the lab: a certificate in `lab/`, and a way for Linphone to accept it.
- [ ] Linphone plays tones of its own, and asks for a `CoreService` that is not in the app.
- [x] `CallMachine`: the docs now say the decisions are in `CallCoordinator`, scenario-tested.

## Built, not yet seen working

Built on 2026-11-11 and tested on the JVM where that is possible; these still need a phone. The
rest of that day's work was seen on the Pixel the same evening (see the roadmap).

- [ ] An account's own DTMF method (the default, RFC 4733, was seen working against `*97` on
      2026-11-12, voice and keys on the full flavor; try SIP INFO and in-band); echo cancellation off and on.
- [ ] *Use mobile data* off: registration drops on mobile data, returns on Wi-Fi.
- [ ] An SRTP key redacted in the trace (needs an encrypted call, phase 4).
- [ ] Call readiness: each check turning to a warning, each fix landing on the right system
      screen (only the battery one was pressed), a permission refused for good, the step after a
      first account, the rows' look.

## Video calls

Built 2026-11-27 ([video.md](video.md)), tested on the JVM only; nothing seen on a phone yet.

- [ ] A video call through the lab, VP8 and H.264, both ways; *Answer with video*, *Answer audio
      only*, the camera on and off mid-call, the other side adding video (taken receive-only).
- [ ] Linphone's camera names: the front camera picked first (`… Front`), *Switch camera* to the
      back one, and the `null` update not sending a re-INVITE.
- [ ] `deviceRotation`: the angle Linphone expects for each display rotation, the picture sent
      upright at 0, 90, 180 and 270.
- [ ] The local preview: behind a ringing video call, on the tile while sent, stopped when no view
      shows it.
- [ ] The preview on Linphone's `CaptureTextureView` (`PreviewTextureView`): upright at 0, 90 and
      270, the front camera mirrored and the back one not, filling the tile cropped. If the front
      one is not mirrored, mirror it in `:sip:linphone` (`scaleX = -1`, front only).
- [ ] The call screen's stage going back to the caller when neither side sends a picture (a
      client that keeps `sendrecv` with its camera off), and to the pictures on the first frame.
- [ ] Telecom's `requestCallType` and the video call type on a watch or a car; the speaker taken
      once when video starts on the earpiece.
- [ ] The `camera` foreground type: granted with the camera on, dropped when it goes off, a
      refusal leaving the call going.
- [ ] The frost of the controls over a `TextureView` (blur may not see it).
- [ ] Picture-in-Picture: entering on leaving (below and from Android 12), the picture's shape,
      *Mute* and *Hang up* from it, and coming back.
- [ ] The bandwidth limits on Wi-Fi and mobile data, and the weak connection banner on a poor
      network.

## Messaging

Built 2026-11-27 ([messaging.md](messaging.md)), tested on the JVM only; nothing seen on a phone
yet.

- [ ] Texts between two phones through the lab, and to a plain SIP phone; a long text in parts.
- [ ] Asterisk answers `202` before delivering: a text to a plain peer stays *Sent*, never
      *Delivered*; one to an extension not registered is lost without a word. Known, to confirm.
- [ ] Two Sona phones become Sona peers only after a file (or another envelope) went between them;
      until then no receipts or typing. Known; see whether a first `hi` is worth sending.
- [ ] A picture and a file: offer, automatic download under the limit, *Download* above it,
      progress, repair after chunks lost, the SHA-256 check, opening it in another app through
      `MessageFileProvider`, *Save a copy*.
- [ ] A transfer across an app restart, both sides; *Cancel* and *Retry*.
- [ ] A body near 1300 bytes over UDP (PJSIP moves it to TCP), and the larger size limits on
      another server.
- [ ] Notifications: one per conversation, *Reply* and *Mark as read* from the lock screen, taken
      down once read.
- [ ] Linphone's history empty after messages came (`deleteMessage`), and nothing stored from what
      was sent.
- [ ] The camera's picture (`CameraCaptures`) sent after the permission.

## Never checked on a phone

From phases 1 and 2.

- [ ] Bluetooth and wired headsets: routes, and answer, mute, hang up from the headset.
- [ ] Two phones calling each other; call waiting with two real calls.
- [ ] TCP; two accounts on two servers; Wi-Fi off and on; Wi-Fi to mobile data during a call.
- [ ] The ringtone heard until the call is answered, declined, cancelled or missed, and stopping at
      once on each (it was cut off at the start, docs/calling.md, Notifications); silent and vibrate
      modes; a call within three seconds of another's end.
- [ ] Ringing full screen after an hour asleep, with the phone's own do not disturb off.
- [ ] Answering from the notification (the microphone foreground type); *Call back* on a missed
      call's notification.
- [ ] The whole [call matrix](roadmap.md#the-call-matrix) on the `full` flavor.
- [ ] Android 10 to 13, on emulators at least.

## Release

- [ ] A signing configuration; the release APK run on a device; `proguard-rules.pro` for Linphone.
- [ ] Device tests: the Room migrations (1 to 2, 2 to 3, 3 to 4), the device contacts query,
      Core-Telecom.
- [x] Screenshots of the screens on the fake engine, in Spanish, light and dark: `scripts/screenshots.sh`
      ([releasing.md](releasing.md#screenshots)).
- [ ] The same screenshots in large font.
- [ ] Previews in large font and right-to-left.
- [ ] A translation, if the course wants one.
- [ ] Before Google Play only: the battery exemption request against Play's policy.

## Docs

- [ ] architecture.md and calling.md may still name a back stack inside `CallActivity` as built;
      check. (`CallMachine`, `PermissionHost`, `ForegroundNeed` fixed 2026-11-11; the two
      providers and `NetworkMonitor` are marked planned.)
- [ ] The options catalogue in [ux.md](ux.md#the-options-catalogue) has no row for the SIP trace
      screen's share, nor says which options exist yet.

Phases 4 and 5 of the roadmap are untouched, as planned.

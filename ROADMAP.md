# MotoPack roadmap

A running record of what MotoPack does today and what comes next.

**How to use this file**

- Features are built in Google AI Studio with Gemini, then synced to GitHub and pulled locally.
- Each planned feature has a ready-to-paste prompt. Run one prompt at a time in AI Studio.
- When a feature lands, tick its checklist, move it to [Implemented](#implemented) and add the date.

Last updated: 3 December 2026

## Status at a glance

| # | Item | Type | Status |
| --- | --- | --- | --- |
| F1 | [Passport: stamp only in range, and allow unstamping](#f1-passport-stamp-only-in-range-and-allow-unstamping) | Fix | To do |
| F2 | [Guest mode map shows Sheffield, not the rider](#f2-guest-mode-map-shows-sheffield-not-the-rider) | Fix | To do |
| F3 | [AI scenic route suggester spins for ages](#f3-ai-scenic-route-suggester-spins-for-ages) | Fix | To do |
| F4 | [Tabs and labels wrap and overlap; remove counters](#f4-tabs-and-labels-wrap-and-overlap-remove-counters) | Fix | To do |
| F5 | [Events buttons misaligned](#f5-events-buttons-misaligned) | Fix | To do |
| F6 | [Large text toggle](#f6-large-text-toggle) | Fix | To do |
| F7 | [Route entry like Google Maps, with suggestions as you type](#f7-route-entry-like-google-maps-with-suggestions-as-you-type) | Fix | To do |
| F8 | [Simpler AI copilot: type or talk](#f8-simpler-ai-copilot-type-or-talk) | Fix | To do |
| 1 | Haptic turn-by-turn navigation cues | Feature | Planned |
| 2 | Smart battery saver | Feature | Planned (manual eco mode exists) |
| 3 | Auto-Night mode for the Rider HUD | Feature | Planned (manual night theme exists) |
| 4 | [Settings: units and full customisation](#4-settings-units-and-full-customisation) | Feature | Planned |
| 5 | [Guest mode for 3 days](#5-guest-mode-for-3-days) | Feature | Planned |
| 6 | [Samsung Galaxy, Galaxy A and OnePlus 15: smooth, fast, battery-friendly GPS](#6-samsung-galaxy-galaxy-a-and-oneplus-15-smooth-fast-battery-friendly-gps) | Feature | Planned |
| 7 | [iOS app for iPhone and iPad](#7-ios-app-for-iphone-and-ipad) | Feature | Later (see [iOS handover guide](docs/IOS_HANDOVER.md)) |

**Suggested order:** item 4 (Settings) first, because F6 and several other items put their options there.
Then F2 with item 5 (both rework guest mode), F3, F4, F5, F6, F1, F7, F8, item 6, and then items 1 to 3.

## Fixes

Problems reported in the current app. Each one lists the cause found in the code, so Gemini fixes the right
thing. Line numbers are approximate, as of commit `330b8d9`.

### F1. Passport: stamp only in range, and allow unstamping

**Problem:** once a Brew Passport stop is stamped there is no way to remove the stamp. Stamping also works
from anywhere.

**Cause**

- `stampPassportStop` in `RiderGarageEventsFeatureDelegate.kt` saves a stamp at any distance. Outside
  `CHECK_IN_RADIUS_KM` (2.5 km, in `BikerEventsModels.kt`) it is only tagged "Check-in Logged" instead of
  "GPS Verified".
- `BikerEventsRepository.kt` has no function to remove a stamp, and `firestore.rules` has no `allow delete`
  rule on `users/{userId}/passport_stamps`.
- The distance is measured from `myGpsFix`, which starts at a made-up position until the first real fix (see
  F2).

**Scope**

- [ ] The Stamp button is enabled only when the rider is within **0.25 km** of the stop, measured from a real
      GPS fix
- [ ] Once enabled, it stays enabled until the rider is more than **0.5 km** away, so GPS jitter at the edge
      does not flick it on and off. (This is how the 0.25 km and 0.5 km figures from the request have been read.
      Change it here if a single 0.5 km radius was meant.)
- [ ] When disabled, the button says why, for example "Get within 0.25 km to stamp (1.4 km away)"
- [ ] The distance is checked again when saving, not only in the UI
- [ ] Stamped stops show a "Remove stamp" action with a confirmation dialog
- [ ] `removePassportStamp` in `BikerEventsRepository.kt`, an owner-only `allow delete` rule in
      `firestore.rules`, and a rules test in `firestore.test.js`
- [ ] The same behaviour in guest mode
- [ ] Unit tests for the 0.25 km and 0.5 km thresholds

**Prompt for Gemini**

> Fix the Brew Passport in EventsAndPassportScreen.kt, RiderGarageEventsFeatureDelegate.kt and
> BikerEventsRepository.kt. Only allow stamping when the rider's real GPS fix is within 0.25 km of the stop.
> Once the button is enabled, keep it enabled until the rider is more than 0.5 km away, so it does not flicker.
> When disabled, show the distance and why. Check the distance again before saving. Add a "Remove stamp" action
> with a confirmation dialog on stamped stops, a removePassportStamp repository function, an owner-only delete
> rule for users/{userId}/passport_stamps in firestore.rules, and a rules test. Do the same in guest mode. Add
> unit tests for the thresholds.

### F2. Guest mode map shows Sheffield, not the rider

**Problem:** in guest mode the map shows a location in Sheffield instead of the rider's position. Guest mode
should work the same as signed-in mode.

**Cause**

- `GuestMotoPackShell` in `GuestPreviewComponents.kt` (around line 304) hard-codes
  `LiveGpsFix(lat = 53.3811, lng = -1.4701)`, which is Sheffield, and never reads the device location.
- Guest mode is a separate, cut-down copy of the app with its own tabs (Routes, Events, Garage, Summary) and no
  Map tab, so every fix has to be made twice.
- The signed-in view model starts `_myGpsFix` at the same Sheffield point (`MotoPackViewModel.kt`, around
  line 208) until the first real fix arrives.

**Scope**

- [ ] Guest mode asks for location permission and uses the same location stream (`DeviceTelemetryMonitor`) as
      signed-in mode
- [ ] The map centres on the rider and shows the "my location" dot, in both modes
- [ ] No made-up positions: use the last known location while waiting, and if there is none show "Finding your
      location…". Distance-based features (passport, scenic routes, nearby events) wait for a real fix.
- [ ] Guest mode gets the same tabs and screens as signed-in mode, with only cloud features locked (pack radar,
      cloud sync, push-to-talk). The cleanest way is to run guest mode through the main app and view model with
      an `isGuest` flag, and retire the separate `GuestMotoPackShell`
- [ ] Remove the Sheffield default from `MotoPackViewModel.kt` too

**Prompt for Gemini**

> In guest mode the map shows Sheffield because GuestMotoPackShell in GuestPreviewComponents.kt hard-codes a
> LiveGpsFix at 53.3811, -1.4701. Make guest mode use the same location stream (DeviceTelemetryMonitor) and the
> same screens as signed-in mode, including the Map tab, by running it through the main app and view model with
> an isGuest flag. Lock only pack radar, cloud sync and push-to-talk for guests. Remove the hard-coded Sheffield
> start position in both guest mode and MotoPackViewModel: show the last known location while waiting, or
> "Finding your location…" if there is none, and make distance-based features wait for a real fix.

### F3. AI scenic route suggester spins for ages

**Problem:** Routes → AI Scenic Route Suggester shows "analysing roads, weather and traffic" with a spinner
for a long time and never finishes.

**Cause**

- `suggestScenicRoutes` in `ScenicRouteSuggesterService.kt` wraps the Gemini call in `withTimeout(30_000L)`.
  On timeout this throws `TimeoutCancellationException`, which is a subclass of `CancellationException`.
- In guest mode (`GuestPreviewComponents.kt`, around line 536) the code catches `CancellationException` and
  rethrows it, so the state never leaves `Loading` and the spinner runs forever.
- Signed in (`RiderGarageEventsFeatureDelegate.kt`, around line 129) the timeout is caught as a cancel and the
  card quietly resets with no message.
- The rider waits up to 2 s for weather plus 30 s for the model, with no sign of progress.
- In guest mode the suggestions are for Sheffield, not where the rider is (F2).

**Scope**

- [ ] Handle the timeout before the cancel (or use `withTimeoutOrNull`) in both places, so the card always
      ends in results or an error and never stays on the spinner
- [ ] Limit the whole request, weather included, to 15 seconds
- [ ] Show a plain error with a Retry button. Keep Cancel visible while loading.
- [ ] If Gemini fails or times out, show nearby preset passes and curated roads instead, so the rider always
      gets something useful
- [ ] Use the rider's real location (F2)
- [ ] Confirm that the model `gemini-3.5-flash-lite` set in `ScenicRouteSuggesterService.kt` is enabled for the
      Firebase AI Logic project and that App Check is not rejecting requests
- [ ] A unit test showing that a timed-out request ends in the error state

**Prompt for Gemini**

> The AI Scenic Route Suggester spinner never stops. withTimeout in ScenicRouteSuggesterService throws
> TimeoutCancellationException, which is a CancellationException: GuestPreviewComponents.kt rethrows it, so the
> state stays Loading forever, and RiderGarageEventsFeatureDelegate.kt treats it as a cancel and resets to Idle
> with no message. Fix both so a timeout always ends in an error state with a Retry button. Cap the whole
> request, including the weather fetch, at 15 seconds. If Gemini fails, fall back to nearby preset passes so the
> rider still gets suggestions. Use the rider's real location. Add a unit test for the timeout case.

### F4. Tabs and labels wrap and overlap; remove counters

**Problem:** tabs and buttons wrap onto a second line and overlap each other, made worse by the counters in
their labels.

**Cause:** several labels have no single-line limit and include live counts. On narrow phones and with large
system font sizes (common on Samsung phones) they wrap and push into their neighbours.

- Bottom navigation labels in `MotoPackApp.kt` (six tabs: Map, Route, Pack, Events, Garage, Awards) and the
  guest bottom bar in `GuestPreviewComponents.kt`
- Route result chips "Fuel (n)" and "Weather (n)" in `RoutePlannerScreen.kt`
- The "Events (n)" tab and the "n events • n/6 passport stamps" line in `EventsAndPassportScreen.kt`
- The guest banner "Guest Preview • 26:12 left", which wraps "left" onto its own line (see
  `docs/screenshots/events.png`)

**Scope**

- [ ] Remove counts from tab, chip and segmented button labels ("Events", "Fuel", "Weather"). Where a count
      matters, show it in the content, not the label.
- [ ] Every tab, chip and button label is one line (`maxLines = 1`, no soft wrap, ellipsis)
- [ ] Bottom bar: if six tabs do not fit at large text sizes, show the label on the selected tab only
- [ ] Rows of filter chips scroll sideways with edge padding instead of being cut off
- [ ] Check every screen at 360 dp wide, at the largest system font size and with large text on (F6)
- [ ] Compose UI tests for the bottom bar and Events tabs at font scale 1.0 and 1.5

**Prompt for Gemini**

> Tabs and buttons wrap onto two lines and overlap. Remove the counts from labels: "Events (n)" in
> EventsAndPassportScreen.kt, "Fuel (n)" and "Weather (n)" in RoutePlannerScreen.kt, and shorten the guest
> countdown banner. Make every tab, chip, segmented button and bottom navigation label single line with an
> ellipsis, in MotoPackApp.kt and GuestPreviewComponents.kt too. If the six bottom tabs do not fit at large font
> sizes, show only the selected tab's label. Make chip rows scroll horizontally with padding. Check all screens at
> 360 dp width with the largest system font, and add UI tests at font scale 1.0 and 1.5.

### F5. Events buttons misaligned

**Problem:** buttons on the Events screen are not aligned properly.

**Cause:** in `EventsAndPassportScreen.kt` the buttons have a fixed `.height(48.dp)` with an icon and text and
no single-line limit. When the text needs more room it wraps inside the fixed height and gets clipped, so
buttons in the same row no longer line up. The screen also mixes styles: 12 dp and 14 dp corners, 16 dp and
18 dp icons, 8 dp and 10 dp gaps. The "Host Event" button squeezes the title next to it.

**Scope**

- [ ] `heightIn(min = 48.dp)` instead of a fixed height, with single-line labels
- [ ] One button style across the Events screen: the same corners, icon size, spacing and height
- [ ] Button pairs (Join Event / Route Here, Route / Stamp) are equal width, centred and on the same baseline
- [ ] "Host Event" moves under the title when space is tight. At large text sizes, button pairs stack
      vertically.
- [ ] Check at 360 dp wide and with large text on

**Prompt for Gemini**

> Buttons on the Events screen (EventsAndPassportScreen.kt) are misaligned. Replace the fixed .height(48.dp)
> with heightIn(min = 48.dp), make labels single line, and use one consistent button style across the screen
> (corner radius, icon size, spacing). Make each pair of buttons (Join Event / Route Here, Route / Stamp) equal
> width with centred content. Move "Host Event" under the title when space is tight, and stack button pairs
> vertically at large font sizes. Check at 360 dp width.

### F6. Large text toggle

**Problem:** text is too small for some riders. Older riders want bigger text, and others prefer the normal
size.

**What exists today:** fixed font sizes in `Type.kt` and no in-app text size option.

**Scope**

- [ ] A "Large text" switch in Settings (item 4), off by default, saved in DataStore and applied straight away
      without a restart
- [ ] A one-time "Make text bigger?" prompt on first launch
- [ ] Applies everywhere: the HUD, map overlays, dialogs, sheets and the bottom bar
- [ ] Scales the app's typography by about 1.3×, on top of the phone's own font size setting, capped so the two
      together do not break layouts
- [ ] Bigger touch targets in large mode (at least 56 dp)
- [ ] Needs the layout fixes in F4 and F5
- [ ] UI tests at both sizes

**Prompt for Gemini**

> Add a "Large text" switch to Settings, saved in DataStore and applied immediately. When on, scale the whole
> app's typography (Type.kt) by about 1.3x on top of the system font size, with a cap so very large system fonts
> do not break layouts, and raise minimum touch targets to 56 dp. It must apply to the Rider HUD, map overlays,
> dialogs, bottom sheets and navigation bar. Show a one-time "Make text bigger?" prompt on first launch. Add UI
> tests at both sizes.

### F7. Route entry like Google Maps, with suggestions as you type

**Problem:** riders can only pick a destination or a preset pass. They should be able to type a start and a
destination, as in Google Maps, with suggestions while they type.

**What exists today:** `RoutePlannerScreen.kt` has a single "Destination or Mountain Pass" field, and the start
is always the current GPS position. There are no suggestions while typing; `places:searchText` is only used to
search for offline map areas.

**Scope**

- [ ] Two fields, "From" (defaults to "Your location", editable) and "To", with a swap button
- [ ] "Add stop" for up to 3 stops, sent to the Routes API as intermediate waypoints
- [ ] Suggestions while typing: after 2 characters, debounced by about 300 ms, using Places Autocomplete (New)
      biased to the rider's location, with session tokens (cheaper than a text search on every keystroke)
- [ ] When a field is focused and empty: "Your location", recent searches and past routes
- [ ] While typing: matching recent searches and past routes first, then place predictions, with the matched
      text highlighted
- [ ] Recent searches stored locally in Room (last 20, with "Clear history"). They still show offline.
- [ ] Picking a suggestion calculates the route straight away
- [ ] Long-press on the map to set a destination
- [ ] Preset passes and AI scenic routes stay as extra options below the fields
- [ ] Distances and times follow the units setting (item 4)
- [ ] Tests for the debounce and for how recents and predictions are ranked

**Prompt for Gemini**

> Rework route entry in RoutePlannerScreen.kt to work like Google Maps. Add "From" (default "Your location") and
> "To" fields with a swap button and an "Add stop" option (up to 3 stops, sent to the Routes API as
> intermediates). As the rider types (after 2 characters, debounced 300 ms) show suggestions from Places
> Autocomplete (New), biased to the rider's location and using session tokens. Show matching recent searches
> and past routes above the predictions, and show recents when a field is focused but empty. Store the last 20
> searches in Room with a clear-history option. Picking a suggestion calculates the route. Long-press on the map
> sets the destination. Keep preset passes and AI scenic routes as extra options. Add tests.

### F8. Simpler AI copilot: type or talk

**Problem:** the AI copilot is too complicated. Riders should be able to ask it anything by typing or by
voice.

**What exists today:** `AiCopilotSheet.kt` shows a weather card, a "Pre-Ride Safety Briefing" with an Analyze
button, quick prompt chips and one answer at a time. There is no voice input and no conversation history.

**Scope**

- [ ] One simple chat screen: the conversation, a text box, a microphone button and a send button. Nothing else
      on first view.
- [ ] Ask anything. Follow-up questions keep the conversation's context. The ride context (location, weather,
      route, bike) is added quietly in the background.
- [ ] Dictation: tap the mic, speak, the words appear in the box to edit and send
- [ ] Voice chat: a hands-free mode that listens, sends when the rider stops talking, reads the answer aloud and
      listens again, with a large Stop button. Works with a helmet headset over Bluetooth. (Android
      SpeechRecognizer and TextToSpeech, or the Gemini Live API through Firebase AI Logic.)
- [ ] The safety briefing and quick prompts become 3 or 4 starter suggestions shown only in an empty chat
- [ ] Plain-language loading and error messages
- [ ] Microphone permission is asked for the first time the mic is tapped
- [ ] While the bike is moving, typing is disabled and voice is offered instead
- [ ] Tests for the chat state and voice mode switching

**Prompt for Gemini**

> Simplify the AI copilot (AiCopilotSheet.kt and MotoAiCopilotService.kt) into one plain chat screen: a message
> list, a text box, a microphone button and a send button. Keep the conversation history so follow-up questions
> work, and pass ride context (location, weather, route, bike) in the background. Add dictation (tap the mic,
> speech fills the text box) and a hands-free voice chat mode that listens, sends when the rider stops talking,
> reads the reply aloud with text-to-speech and listens again, with a big Stop button and Bluetooth headset
> support. Turn the safety briefing and quick prompts into 3 or 4 starter suggestions shown only in an empty
> chat. Ask for microphone permission on first use. Disable typing while moving. Add tests.

## Planned

### 1. Haptic turn-by-turn navigation cues

**Goal:** riders feel navigation cues through the phone on its bike mount, so they do not need to look at the
screen.

**What exists today**

- The Rider HUD already tracks the current manoeuvre, the next one and the distance to the next turn
  (`currentManeuver`, `thenManeuver`, `distanceToNextTurnMeters` in `MotoPackViewModel.kt`).
- The `VIBRATE` permission is declared, and `MotoPackNotificationHelper.kt` already plays one vibration
  waveform for urgent alerts.
- There are no vibration patterns tied to navigation.

**Scope**

- [ ] A haptics engine with a distinct pattern per cue: turn left, turn right, U-turn, roundabout, keep
      straight, off route and arrived
- [ ] Patterns strong and long enough to feel through a handlebar mount and gloves
- [ ] A pre-warning cue at a distance and a second cue at the turn, with distances that scale with speed
- [ ] A setting to turn haptics on or off and choose intensity, saved in DataStore
- [ ] A "test patterns" screen so riders can learn the cues before riding
- [ ] Works with the screen off while ride tracking is running
- [ ] Unit tests for the manoeuvre-to-pattern mapping and trigger distances

**Prompt for Gemini**

> Integrate haptic feedback patterns (varying vibrations) for turn-by-turn navigation, allowing riders to
> receive navigation cues through their phone-mounted device without needing to look at the screen. Use a
> distinct vibration pattern for each manoeuvre (left, right, U-turn, roundabout, straight, off route,
> arrived), with a pre-warning before the turn and a second cue at the turn. Drive it from the existing Rider
> HUD navigation state in MotoPackViewModel. Add a settings toggle, an intensity option and a screen to test
> each pattern. Add unit tests.

### 2. Smart battery saver

**Goal:** the app protects the phone's battery on long rides by itself, so the rider is never left without
navigation or SOS.

**What exists today**

- A manual eco ride mode (the "BATT ECO" toggle on the map). It slows GPS fixes from every 5 seconds to every
  20, weather scans from every 5 minutes to every 10, and widens the separation alert threshold.
- The theme switches to the dark OLED palette when the battery is at 20% or below.
- Nothing turns eco mode on automatically.

**Scope** (the original request was brief, so this is a proposed definition to confirm)

- [ ] Turn eco mode on automatically below a battery threshold, and off again when charging
- [ ] Tiered behaviour, for example normal, saver below 30% and critical below 15%
- [ ] In critical tier, pause non-essential work (photo gallery sync, AI callouts, map animations) and keep
      location, SOS and navigation running
- [ ] Estimate remaining ride time on battery and warn when it is shorter than the route's remaining time
- [ ] A setting to choose automatic, always on or off, with the thresholds adjustable
- [ ] A clear indicator on the HUD and map showing which tier is active and why
- [ ] Unit tests for tier changes, including charging and unplugging

**Prompt for Gemini**

> Add a smart battery saver. Build on the existing manual eco ride mode so it switches on automatically based
> on battery level and charging state, with tiers (normal, saver below 30%, critical below 15%). In saver
> tiers reduce GPS, weather scan and sync frequency and pause non-essential work, but always keep location,
> navigation and SOS running. Estimate remaining battery time and warn when it is shorter than the remaining
> route time. Add a setting for automatic, always on or off, show the active tier on the Rider HUD and map,
> and add unit tests.

### 3. Auto-Night mode for the Rider HUD

**Goal:** the HUD shifts to deep blacks and low-intensity reds in the dark, to cut glare and eye strain when
riding at night.

**What exists today**

- Three theme modes: `AUTO`, `DAYLIGHT` and `NIGHT_HUD` (`Theme.kt`).
- `AUTO` follows the system dark theme, low battery and eco mode. It does not read the ambient light sensor.
- The night palette is amber, emerald and cyan on near-black, with no red-shifted palette.

**Scope**

- [ ] Read the ambient light sensor while the HUD is open and stop reading when it closes
- [ ] A new night palette: true black background, low-intensity reds, high contrast, checked for legibility
- [ ] Smooth the sensor readings and use separate on and off thresholds, so tunnels, street lights and
      headlights do not make the HUD flicker between themes
- [ ] Fall back to sunset and sunrise times when the device has no light sensor
- [ ] A manual override, plus an "Auto-Night" option in the existing theme setting
- [ ] Unit tests for the threshold and smoothing logic

**Prompt for Gemini**

> Implement an 'Auto-Night' mode for the Rider HUD that shifts the color palette to high-contrast deep blacks
> and low-intensity reds based on ambient light sensor data to reduce eye strain for night riding. Add it as a
> new option alongside the existing HudThemeMode values. Smooth the light sensor readings and use separate
> thresholds for switching on and off so the theme does not flicker under street lights or in tunnels. Only
> read the sensor while the HUD is visible, fall back to sunset and sunrise times when there is no light
> sensor, keep a manual override, and add unit tests.

### 4. Settings: units and full customisation

**Goal:** riders can change units and preferences easily, from one Settings screen reachable from anywhere in
the app.

**What exists today**

- `MotoPackPreferences.kt` stores eco mode, offline mode, mesh options, push-to-talk auto-play and weather
  push. The HUD theme has its own setting.
- Everything is shown in metric (km/h, km, °C, metres). There are no unit options.

**Scope**

- [ ] A Settings screen one tap away from every main screen (a gear icon in the top bar) and from the HUD
- [ ] Units, each changeable on its own:
  - Speed: km/h or mph
  - Distance: km or miles
  - Temperature: °C or °F
  - Elevation: metres or feet
  - Tyre pressure: psi or bar
  - Fuel economy: L/100 km, mpg (UK) or mpg (US)
  - Time: 24-hour or 12-hour
- [ ] Presets (UK, Metric, US) as a quick start, then individual changes. The first-run default comes from the
      phone's region, for example UK gives mph, miles and °C.
- [ ] Display: large text (F6), theme (Auto, Day, Night, plus Auto-Night from item 3), keep screen on while
      riding, map type
- [ ] Riding: haptics (item 1), battery saver (item 2), GPS accuracy (Best, Balanced or Battery saver),
      separation alert distance
- [ ] Alerts and sound: weather alerts, push-to-talk auto-play, spoken navigation, copilot reads answers aloud
- [ ] Account: guest status, sign out and delete account (Google Play and the App Store both require in-app
      account deletion)
- [ ] Reset to defaults
- [ ] Data stays metric internally and is converted only for display, through one shared formatter. Every
      screen uses it: HUD, map, route planner, elevation graph, weather, garage, challenges and the trip PDF.
- [ ] AI prompts are given the rider's units, so spoken and written advice matches
- [ ] Unit tests for every conversion and the formatter

**Prompt for Gemini**

> Add a Settings screen reachable from a gear icon on every main screen and from the Rider HUD. Include units
> that can each be changed: speed (km/h or mph), distance (km or miles), temperature (°C or °F), elevation (m or
> ft), tyre pressure (psi or bar), fuel economy (L/100 km, UK mpg or US mpg) and 12 or 24-hour time, with UK,
> Metric and US presets and a default from the device region. Add display, riding, alert and account sections
> (including sign out and delete account) and a reset option. Save everything in DataStore. Keep data metric
> internally and convert only for display through one shared formatter used by every screen, including the HUD,
> elevation graph, garage and trip PDF export. Pass the rider's units to the AI prompts. Add unit tests for all
> conversions.

### 5. Guest mode for 3 days

**Goal:** people can try the full app for 3 days before signing in.

**What exists today**

- `GUEST_PREVIEW_DURATION_MS` in `MotoPackPreferences.kt` is 30 minutes. The start time is saved in DataStore.
- The guest countdown updates every second, which redraws the whole guest app every second
  (`GuestPreviewComponents.kt`, around line 288).
- Guest data (bikes, stamps, events) is kept only in memory and is lost when the app restarts.
- The lock screen text says "30-minute guest preview".

**Scope**

- [ ] The guest period lasts 3 days (72 hours) from the first guest start
- [ ] The banner shows days and hours left ("Guest • 2 days left"), updated once a minute. It is small and can
      be dismissed, and comes back on the last day.
- [ ] Guest mode uses the same app as signed-in mode (F2). Only pack radar, cloud sync and push-to-talk are
      locked.
- [ ] Guest data is saved on the device so it lasts through the 3 days, and is offered for import when the
      rider signs in with Google
- [ ] Update the lock screen text and the README
- [ ] Known limit: the timer is stored on the phone, so clearing app data or reinstalling restarts the trial. If
      that matters later, check the start time on the server with Firebase anonymous sign-in.
- [ ] Tests for expiry at exactly 72 hours and for the phone's clock being moved back

**Prompt for Gemini**

> Change the guest preview from 30 minutes to 3 days (GUEST_PREVIEW_DURATION_MS in MotoPackPreferences.kt). Show
> the time left as days and hours in a small dismissible banner that updates once a minute instead of every
> second, and returns on the last day. Save guest data (bikes, reminders, stamps, events, recent searches) on the
> device so it survives restarts, and offer to import it when the rider signs in with Google. Update the lock
> screen text. Add tests for the 72-hour expiry and for the device clock being moved backwards.

### 6. Samsung Galaxy, Galaxy A and OnePlus 15: smooth, fast, battery-friendly GPS

**Goal:** the app runs smoothly on Samsung Galaxy phones (including the budget and mid-range Galaxy A series)
and the OnePlus 15, and the map follows the rider without draining the battery.

**What exists today**

- `observeLocationAndSync` in `MotoPackViewModel.kt` (around line 747) keeps collecting location whenever
  permission is granted: high accuracy every 5 seconds, even with no ride running and the app in the
  background. This is the main battery drain.
- Release builds have code shrinking turned off (`isMinifyEnabled = false` in `app/build.gradle.kts`) and
  there is no Baseline Profile, so the app is larger and slower to start than it needs to be.
- `MotoPackViewModel.kt` is about 2,800 lines with one large state, so small changes redraw a lot of the screen.
- The guest countdown redraws the guest app every second (item 5).
- Samsung and OnePlus phones stop background apps aggressively. Ride tracking runs as a foreground service,
  but riders are not told how to stop the phone from putting MotoPack to sleep.

**Scope: GPS that follows the rider without draining the battery**

- [ ] Ask for location only when it is needed: a map, route or HUD screen is open, or a ride or navigation is
      running. With the app in the background and no ride, there are no location requests at all.
- [ ] Match accuracy to the situation:
  - Looking at the map, not riding: balanced accuracy, every 10 to 15 seconds
  - Riding without navigation: high accuracy, every 3 to 5 seconds
  - Turn-by-turn navigation: high accuracy, every second
  - Stopped for 2 minutes: every 30 seconds until the bike moves again
  - Battery saver tiers (item 2) slow it down further
- [ ] Batch updates when the screen is off and there is no navigation
- [ ] The map camera follows the rider smoothly, pointing the way they are heading. The rider can pan away, and
      a "Re-centre" button brings it back.
- [ ] Show the last known position straight away when the map opens, while a fresh fix comes in
- [ ] Measure battery use per hour (map open, riding, navigating) on each test phone and record it here

**Scope: smooth and fast**

- [ ] Turn on R8 code shrinking and resource shrinking for release builds, with keep rules for Firebase, Moshi,
      kotlinx.serialization and Room
- [ ] Add a Baseline Profile for start-up, the map, the route planner and the HUD
- [ ] Split `MotoPackViewModel.kt` into feature view models so each screen only watches the state it shows
- [ ] Remove unnecessary redraws (the guest timer and any others found with Layout Inspector)
- [ ] Map: cluster rider markers for big packs and reuse marker icons
- [ ] Targets, measured with Macrobenchmark: cold start under 2 seconds on a Galaxy A series phone, and no
      dropped frames while scrolling or panning the map on high refresh rate screens (Galaxy S series and
      OnePlus 15)

**Scope: device specifics**

- [ ] Samsung ("Sleeping apps" and "Deep sleeping apps") and OnePlus (battery optimisation) can stop ride
      tracking. Detect when MotoPack is battery-optimised and show a one-time card explaining how to set it to
      "Unrestricted", with a button that opens the right settings page.
- [ ] Edge-to-edge layout (enforced on Android 15 and later): check the status bar, punch-hole camera and
      gesture bar on each phone
- [ ] Works with Samsung's large system font sizes (together with F4 and F6)
- [ ] Galaxy Z Fold and Flip: check the navigation rail layout on the large inner screen
- [ ] 16 KB memory page support, which Google Play requires for apps targeting Android 15 and later: check that
      every native library is 16 KB aligned (APK Analyzer shows this)
- [ ] Test matrix, with results recorded here: a recent Galaxy S, a low-end Galaxy A (for example an A1x model),
      a mid-range Galaxy A (A3x or A5x) and a OnePlus 15. Use Firebase Test Lab for any phone not to hand.

**Prompt for Gemini**

> Make MotoPack smooth and battery-friendly on Samsung Galaxy (S and A series) and OnePlus 15 phones. In
> MotoPackViewModel.observeLocationAndSync, stop collecting location when no map, route or HUD screen is visible
> and no ride is active (lifecycle-aware collection). Adapt the location request: balanced every 10 to 15 s when
> just viewing the map, high accuracy every 3 to 5 s when riding, every 1 s during navigation, and every 30 s
> when stopped for 2 minutes. Batch updates when the screen is off. Make the map camera follow the rider smoothly
> with heading, with a Re-centre button after panning, and show the last known location immediately. Turn on R8
> and resource shrinking for release with the needed keep rules, add a Baseline Profile, and split
> MotoPackViewModel into feature view models. Detect battery optimisation and show a one-time card explaining
> how to set MotoPack to Unrestricted on Samsung and OnePlus. Add Macrobenchmark tests for start-up and map
> scrolling.

### 7. iOS app for iPhone and iPad

**Goal:** a MotoPack app for iPhone and iPad that shares the same accounts, packs and data as Android.

Not started. Everything a developer or AI assistant needs to begin is in the
[iOS handover guide](docs/IOS_HANDOVER.md): the recommended approach, what carries over unchanged, how each
Android feature maps to iOS, the pack encryption format, iPad specifics and App Store requirements.

Finish the fixes above on Android first, so the iOS app starts from the corrected behaviour.

## Implemented

Everything below is in the codebase as of the initial commit (November 2026).

### Riding and navigation

- [x] Live rider radar on Google Maps: position, speed, heading and altitude for each pack member
- [x] Separation alerts when a rider falls behind the pack
- [x] Route planner using the Google Routes API, with preset passes
- [x] Elevation and grade profile for a route
- [x] Fuel stops along a route from the Places API
- [x] Turn-by-turn step data, with a geometric fallback when the Routes API gives none
- [x] Rider HUD: a glanceable riding screen with night and daylight themes
- [x] Manual eco ride mode to save battery
- [x] Foreground ride tracking that keeps running with the screen off

### Weather

- [x] Live rain and high-wind alerts from OpenWeatherMap
- [x] Proactive weather shield: scans the route corridor for thunderstorms, heavy rain, crosswinds and ice
- [x] Weather notifications with one-tap "route to safe stop" and "detour around hazard" actions
- [x] Route corridor radar showing conditions at the start, midpoint and destination

### AI

- [x] AI copilot chat for convoy and riding advice (Gemini through Firebase AI Logic)
- [x] Structured safety briefings with a risk level and tactical advice
- [x] Smart HUD callouts with a short spoken tip
- [x] AI scenic route suggester with four riding styles, a range limit and a motorway filter

### Packs and communication

- [x] Create and join packs with an invite code (up to 30 members)
- [x] Encrypted pack telemetry and chat (AES-256-GCM)
- [x] Push-to-talk voice clips with auto-play
- [x] Urgent ring and ping alerts
- [x] Shared map pins and a pack photo gallery
- [x] Pack challenges and pack events
- [x] Emergency SOS sheet with a locale-aware emergency number
- [x] Experimental peer-to-peer convoy mesh over Wi-Fi Direct, with a mesh VPN service

### Offline

- [x] Downloadable offline map areas
- [x] Cached routes, riders, pins and trip elevations in Room
- [x] Queued GPS breadcrumbs and voice clips that sync on reconnect

### Garage, events and trips

- [x] Garage: bikes, odometer, maintenance reminders with health status and service history
- [x] Biker events with hosting, joining and routing to the venue
- [x] Biker & Brew Passport with stamps and ranks
- [x] Awards and milestones for distance and elevation
- [x] Trip summary dashboard with PDF export and social sharing

### Accounts and platform

- [x] Google Sign-In through Credential Manager
- [x] 30-minute guest preview without an account
- [x] Firestore security rules with field-level validation, plus rules tests
- [x] Firebase App Check (reCAPTCHA in release, debug provider in debug)
- [x] Layout that adapts between a bottom bar on phones and a navigation rail on wider screens

## Ideas and technical debt

Not scheduled. Promote an item to [Planned](#planned) when it is ready to be built.

- Add the Gradle wrapper, a `package.json` for the rules tests and a CI workflow
- Rename the `com.example` namespace
- Strengthen pack encryption: a proper key derivation function and keys that stay on members' devices
- Offline map areas download tiles from `tile.openstreetmap.org` (`OfflineMapAreaManager.kt`). The
  OpenStreetMap tile usage policy does not allow bulk downloading for offline use, so move to a provider that
  licenses offline tiles
- Record push-to-talk clips in AAC only (not AMR), so a future iOS app can play them
- Test the peer-to-peer mesh on real devices
- Add a licence

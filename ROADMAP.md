# MotoPack roadmap

A running record of what MotoPack does today and what comes next.

**How to use this file**

- Features are built in Google AI Studio with Gemini, then synced to GitHub and pulled locally.
- Each planned feature has a ready-to-paste prompt. Run one prompt at a time in AI Studio.
- When a feature lands, tick its checklist, move it to [Implemented](#implemented) and add the date.

Last updated: 3 December 2026

## Status at a glance

| Feature | Status |
| --- | --- |
| Haptic turn-by-turn navigation cues | Mostly done (see follow-ups) |
| Smart battery saver | Basic version done (tiers and range warning still to do) |
| Auto-Night mode for the Rider HUD | Mostly done (no sunset fallback yet) |
| Full-screen 3D Rider HUD | Done |
| Unlimited guest mode with live GPS | Done |
| Google Maps-style route search | Done |
| Simplified Ask Moto AI (voice and text) | Done |
| Units and large text settings | Done |
| Passport range gate and unstamp | Done |
| Samsung and OnePlus 15 support, iOS handover guide | Done |

## Planned

The three features below landed on 3 December 2026 (commits `b016d81` and `ea5daab`). Ticked items were checked
in the code. Unticked items are the follow-ups still to build, with a prompt for each.

### 1. Haptic turn-by-turn navigation cues

**Goal:** riders feel navigation cues through the phone on its bike mount, so they do not need to look at the
screen.

**What exists now:** `TurnHapticFeedbackManager.kt` maps each manoeuvre to a vibration pattern and fires from the
Rider HUD. Haptics can be switched on or off from the HUD, Quick Settings and Pack Hub.

**Scope**

- [x] A haptics engine with distinct patterns for left, right, sharp turn or U-turn, roundabout, straight and
      arrived
- [ ] An off-route pattern
- [x] A pre-warning cue at 450 m and a final cue at 120 m
- [ ] Trigger distances that scale with speed (they are fixed today)
- [x] An on/off setting saved in DataStore, with lighter patterns when the battery saver is on
- [ ] An intensity setting
- [ ] A "test patterns" screen (`triggerHapticPreview` exists but nothing calls it yet)
- [ ] Cues with the screen off during ride tracking (today they only fire while the HUD is open)
- [x] Unit tests for the manoeuvre-to-pattern mapping

**Prompt for Gemini (follow-ups)**

> Finish the turn-by-turn haptics in TurnHapticFeedbackManager. Add an off-route vibration pattern. Scale the
> approach and final trigger distances with current speed instead of the fixed 450 m and 120 m. Add a haptic
> intensity setting (low, medium, high) saved in DataStore. Add a "Test haptic patterns" screen, reachable from
> Quick Settings, that plays each pattern using triggerHapticPreview. Make the cues fire from the foreground
> ride tracking service so they work with the screen off. Add unit tests.

### 2. Smart battery saver

**Goal:** the app protects the phone's battery on long rides by itself, so the rider is never left without
navigation or SOS.

**What exists now:** a Smart Battery Saver toggle. The saver is active when the toggle is on, when eco ride mode
is on, or automatically when the battery is at 20% or below and not charging. It switches GPS to eco intervals
and shows a pill on the Rider HUD.

**Scope**

- [x] Turn on automatically below a battery threshold (20%), and off again when charging
- [ ] Tiers, for example saver below 30% and critical below 15%
- [ ] In the critical tier, pause non-essential work (photo sync, AI callouts, map animations) while keeping
      location, SOS and navigation running
- [ ] Estimate remaining ride time on battery and warn when it is shorter than the route's remaining time
- [ ] A setting for automatic, always on or off, with adjustable thresholds
- [x] An indicator on the Rider HUD when the saver is active
- [ ] The same indicator on the map screen, showing which tier is active and why
- [ ] Unit tests for tier changes, including charging and unplugging

**Prompt for Gemini (follow-ups)**

> Extend the Smart Battery Saver in MotoPackViewModel into tiers: normal, saver below 30% and critical below
> 15%, leaving saver mode when charging. In the critical tier pause photo gallery sync, AI callouts and map
> animations, but always keep location, navigation and SOS running. Estimate remaining battery time and warn
> when it is shorter than the remaining route time. Replace the single toggle with automatic, always on or off,
> and make the thresholds adjustable. Show the active tier and the reason on the Rider HUD and the map screen.
> Add unit tests for tier changes, including charging and unplugging.

### 3. Auto-Night mode for the Rider HUD

**Goal:** the HUD shifts to deep blacks and low-intensity reds in the dark, to cut glare and eye strain when
riding at night.

**What exists now:** a fourth theme mode, `AUTO_NIGHT` ("Red NV" in Quick Settings), alongside `AUTO`,
`DAYLIGHT` and `NIGHT_HUD`. `DeviceTelemetryMonitor.kt` reads the ambient light sensor, and the HUD and its map
switch to a true black and red palette in low light. The default `AUTO` mode follows the phone's dark or light
theme and ignores the sensor, which fixed the flicker reported earlier.

**Scope**

- [x] Read the ambient light sensor, registered only while the screen is collecting it
- [x] A night palette with true black, low-intensity reds and a matching red map style
- [x] Separate on and off thresholds plus a dwell time, so street lights and tunnels do not cause flicker
- [ ] Fall back to sunset and sunrise times when the device has no light sensor
- [x] A manual override and an "Auto-Night" option in the theme setting
- [x] Unit tests for the palette, thresholds and debounce

**Prompt for Gemini (follow-ups)**

> In Auto-Night mode, when the device has no ambient light sensor, fall back to local sunset and sunrise times
> calculated from the rider's GPS position, so the red night palette still switches on after dark. Add unit
> tests for the fallback.

## Implemented

Everything below is in the codebase. Items added on 3 December 2026 are marked *(Dec 2026)*; the rest date from
the initial commit in November 2026.

### Riding and navigation

- [x] Live rider radar on Google Maps: position, speed, heading and altitude for each pack member
- [x] Separation alerts when a rider falls behind the pack
- [x] Google Maps-style route planner: editable start and destination, swap, and suggestions from recent, past
      and live searches as you type *(Dec 2026)*
- [x] Elevation and grade profile for a route
- [x] Fuel stops along a route from the Places API
- [x] Turn-by-turn step data, with a geometric fallback when the Routes API gives none
- [x] Full-screen 3D Rider HUD with a moving motorcycle marker, 3D chase and 2D north-up views, a glanceable turn
      card, speed, speed limit sign, distance and ETA *(Dec 2026)*
- [x] Haptic turn cues and Auto-Night red palette on the HUD (see [Planned](#planned) for follow-ups) *(Dec 2026)*
- [x] Road hazard banner that only expands when the road ahead is dangerous *(Dec 2026)*
- [x] Manual eco ride mode, plus a Smart Battery Saver that turns on at 20% battery *(Dec 2026)*
- [x] Foreground ride tracking that keeps running with the screen off
- [x] Samsung and OnePlus 15 support: display cutouts, GPS resilience and a battery optimisation shortcut *(Dec 2026)*

### Weather

- [x] Live rain and high-wind alerts from OpenWeatherMap
- [x] Proactive weather shield: scans the route corridor for thunderstorms, heavy rain, crosswinds and ice
- [x] Weather notifications with one-tap "route to safe stop" and "detour around hazard" actions
- [x] Route corridor radar showing conditions at the start, midpoint and destination

### AI

- [x] Simplified Ask Moto AI: type or dictate a question, with optional spoken replies *(Dec 2026)*
- [x] Structured safety briefings with a risk level and tactical advice
- [x] Smart HUD callouts with a short spoken tip
- [x] AI scenic route suggester with four riding styles, a range limit, a motorway filter, a fallback model and a
      timeout so it no longer spins forever *(Dec 2026)*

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

- [x] Garage: bikes, odometer, maintenance reminders with health status and service history, with fixed button
      layout *(Dec 2026)*
- [x] Biker events with hosting, joining and routing to the venue, with aligned action buttons *(Dec 2026)*
- [x] Biker & Brew Passport with stamps and ranks
- [x] Passport stamping only within 0.5 km, exact GPS check within 0.25 km, and unstamping *(Dec 2026)*
- [x] Awards and milestones for distance and elevation
- [x] Trip summary dashboard with PDF export and social sharing

### Accounts, accessibility and platform

- [x] Google Sign-In through Credential Manager
- [x] Guest mode with no time limit, using the rider's live GPS location *(Dec 2026)*
- [x] Quick Settings: large text toggle, units (mph or km/h, miles or km, °C or °F), HUD theme, haptics and
      battery saver *(Dec 2026)*
- [x] Firestore security rules with field-level validation, plus rules tests
- [x] Firebase App Check (reCAPTCHA in release, debug provider in debug)
- [x] Layout that adapts between a bottom bar on phones and a navigation rail on wider screens
- [x] [iOS and iPadOS handover guide](IOS_HANDOVER_GUIDE.md) *(Dec 2026)*

## Ideas and technical debt

Not scheduled. Promote an item to [Planned](#planned) when it is ready to be built.

- Add a `package.json` for the rules tests and a CI workflow (the Gradle wrapper was added in December 2026)
- Rename the `com.example` namespace
- Strengthen pack encryption: a proper key derivation function and keys that stay on members' devices
- Turn on code shrinking for release builds
- Split `MotoPackViewModel.kt` (about 2,900 lines) into feature view models
- Test the peer-to-peer mesh on real devices
- Add a licence
- Get the built APK out of AI Studio, or set up a local build, so the app can be sideloaded without USB
- Re-take the README screenshots to show the new HUD, Quick Settings and route search

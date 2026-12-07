# MotoPack iOS & iPadOS Engineering Handover Guide

**Target Platforms:** iOS 18+ (iPhone), iPadOS 18+ (iPad handle-bar / tank-bag / pillion tablet layouts)  
**Shared Backend:** Firebase Project & `motopack_db` Firestore database shared with the Android app (`com.aistudio.motopack.rvkzmw`)  
**Last Updated:** 03 December 2026

---

## 1. Product Parity Overview

MotoPack is a dual-mode (Unrestricted Guest Preview + Google-Authenticated Pack Sync) motorcycle navigation, telemetry, weather shield, garage maintenance, and community ride app. Every core Android module has a direct iOS/iPadOS counterpart sharing the exact same Firestore schema, encryption envelope, AI prompts, and safety thresholds.

| Capability | Android Implementation | iOS / iPadOS Target Counterpart |
| --- | --- | --- |
| UI Framework & Adaptive Layout | Jetpack Compose + Material 3 (`NavigationBar` / `NavigationRail`) | SwiftUI (`TabView` on compact iPhone width; `NavigationSplitView` sidebar + detail on iPadOS & landscape Plus/Max iPhones) |
| Live Map & Radar | Google Maps Compose + `TileOverlay` offline cache | `MapKit` (`Map` / `MKMapView` with `MKTileOverlay` for cached corridors) or Google Maps iOS SDK |
| Route Search & Autocomplete | Editable Start (`Your Location`) + Destination + Swap + debounced Places/Geocoder + Recent/Past routes | `MKLocalSearchCompleter` + `GMSAutocompleteSessionToken` merged with `@AppStorage` recent queries and SwiftData past routes |
| Rider Telemetry & GPS | `FusedLocationProviderClient` + foreground `RideTrackingService` | `CoreLocation` (`CLLocationManager` with `kCLLocationAccuracyBestForNavigation`, `allowsBackgroundLocationUpdates = true`, `pausesLocationUpdatesAutomatically = false`) |
| Bike-Mount Rider HUD | Full-screen 3D HUD + Auto-Night red-shifted palette + Speed/Limit sign + `RiderUnits` | Full-screen HUD (`UIApplication.shared.isIdleTimerDisabled = true`) + Dark Red NV shader/palette + Live Activity (`ActivityKit`) turn banner |
| Voice & AI Copilot | Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`) + `SpeechRecognizer` + `TextToSpeech` | Firebase AI Logic Swift SDK (`FirebaseAI`) + `SFSpeechRecognizer` dictation + `AVSpeechSynthesizer` optional spoken replies |
| AI Scenic Route Suggester | Structured JSON output + split timeout & `TimeoutCancellationException` error handling | `withThrowingTaskGroup` timeout guard + `Codable` JSON decoder with explicit retry/error state |
| Community Passport & Events | 0.50 km check-in radius, 0.25 km exact GPS badge, stamp & unstamp CRUD | Same exact thresholds (`<= 0.50 km` stamp enabled, `<= 0.25 km` `verifiedGps = true`) and Firestore `unstamp` delete/filter |
| Units & Accessibility | Persistent `Large Text` toggle (`1.24x`), `km/h`/`mph`, `km`/`mi`, `°C`/`°F` | `@AppStorage` `SpeedUnit`, `DistanceUnit`, `TemperatureUnit`, `largeTextMode` (`dynamicTypeSize(.xxxLarge)` override + standard iOS Dynamic Type) |
| Encrypted Pack Chat & P2P | AES-256-GCM + Wi-Fi Direct / Mesh VPN | `CryptoKit` (`AES.GCM`) with identical pack salt + MultipeerConnectivity (`MCSession` / `MCNearbyServiceBrowser`) |
| Trip Reports | Android `PdfDocument` vector export + Share Sheet | `UIGraphicsPDFRenderer` + `ShareLink` / `UIActivityViewController` |

---

## 2. Backend & Firebase Integration Parity

1. **Firestore Database ID:** Connect to `motopack_db` (not `(default)`) via `Firestore.firestore(database: "motopack_db")`.
2. **Authentication:**
   - Apple App Store Guideline 4.8 requires **Sign in with Apple** (`ASAuthorizationAppleIDProvider`) alongside **Google Sign-In** (`GIDSignIn`).
   - Do **not** use `signInAnonymously()` (anonymous auth is disabled in Firestore Security Rules). Guest Mode runs strictly in local memory + `UserDefaults`/`SwiftData` without requiring Firebase writes.
3. **Collections & Field Schemas:**
   - `users/{uid}`: profile, bike model, phone number, lifetime distance/elevation.
   - `packs/{packId}`: invite code, encryption salt, route metadata, `members/{uid}`, `messages/{msgId}`, `pins/{pinId}`, `gallery/{photoId}`, `events/{eventId}`, `pings/{pingId}`.
   - `users/{uid}/passport_stamps/{locationId}`: `stampCode`, `brewNote`, `lat`, `lng`, `verifiedGps` (`true` when `<= 0.25 km`), stamped `<= 0.50 km`. Support **Unstamp** by deleting the document (`locationId`).
   - `users/{uid}/garage_bikes`, `garage_reminders`, `garage_service_logs`, and `trips`.
4. **App Check:** Enable `DeviceCheckProviderFactory` / `AppAttestProviderFactory` in release builds and `AppCheckDebugProviderFactory` in `#if DEBUG`.
5. **Firebase AI Logic (Gemini):**
   - Use `FirebaseAI.firebaseAI(backend: .googleAI())`.
   - Use `gemini-4-hydrogen` (low thinking budget) with automatic fallback to `gemini-3.5-flash-lite` on transient errors or timeout, enforcing strict client-side timeouts (`10s` scenic / `12s` briefing) so spinners never hang indefinitely.

---

## 3. Core UX Flows & Safety Thresholds to Preserve

### A. Route Planner (Google Maps–Style Experience)
- Always show editable **Starting Point** (defaulting to live `"Your Location"` GPS fix with a 1-tap reset pin) and **Destination**, plus a **Swap** button between them.
- Render **live suggestions while typing**:
  1. `"Your Location"` when editing start point.
  2. Recent searches (up to 10 persisted locally).
  3. Past & offline saved routes.
  4. Curated Biker & Brew hubs + scenic mountain passes sorted by prefix match and haversine distance from rider GPS.
  5. Live `MKLocalSearch` / Google Places results after 2+ characters.

### B. Guest Mode GPS Telemetry
- Guest Mode **must** request `WhenInUse` CoreLocation permission immediately on first load (`requestWhenInUseAuthorization()`) and bind live `CLLocation` fixes into the Route Planner, Map, Weather alerts, Events distance badges, and Rider HUD—never pin the rider permanently to a hardcoded city unless location permission is denied or unavailable.

### C. Biker & Brew Passport Stamping Rules
- Keep constants synced with `BikerBrewCatalog`:
  - `CHECK_IN_RADIUS_KM = 0.50` -> Stamp button disabled (`"Too Far"`) when distance exceeds `0.50 km`.
  - `VERIFIED_CHECK_IN_RADIUS_KM = 0.25` -> Within `0.25 km`, mark `verifiedGps = true` ("Exact GPS Verified").
- Stamped locations remain interactive so riders can edit notes or tap **Unstamp**.

### D. Simplified "Ask Moto AI" (Type + Voice)
- Present a single friendly sheet ("Ask Moto AI"):
  - Direct text box + **Microphone** button (`SFSpeechRecognizer` live dictation with waveform/status pill) + optional **Voice Replies** toggle (`AVSpeechSynthesizer`) + 1-tap question chips + collapsible **Quick Safety Briefing**.

---

## 4. iPhone & iPadOS Layout Guidelines

- **iPhone (`horizontalSizeClass == .compact`):**
  - 5-tab bottom bar when signed in (`Map`, `Route`, `Events`, `Garage`, `Pack`); 4-tab bar in Guest Mode (`Route`, `Events`, `Garage`, `Summary`).
  - Header controls and card buttons (`Host Event`, `Join Event`, `Route Here`, `Route`, `Stamp`) must use `lineLimit(1)` + `minimumScaleFactor(0.85)` + `minHeight: 48` so labels stay aligned on a single line even when **Large Text** mode is ON.
  - Omit dynamic item counters inside tight segmented controls/tabs to avoid line wrapping.
- **iPad (`horizontalSizeClass == .regular`):**
  - Use `NavigationSplitView` for dual-pane Route Planner + Map, Events List + Passport Details, and Pack Radar + Chat.
  - Anchor Speedometer / Next-Turn / Weather HUD telemetry in floating translucent cards (`ultraThinMaterial`) with `44–48pt` minimum glove-friendly hit targets.

---

## 5. Android OEM Hardware Notes & Cross-Platform Alignment

- **Samsung Galaxy (One UI 6/7/8) & OnePlus 15 (OxygenOS 15):**
  - Both OEMs aggressively throttle background GPS when battery optimization is enabled (`"Sleeping apps"` on One UI / `"Battery optimization"` on OxygenOS) and feature deep curved/punch-hole display cutouts.
  - Android now configures `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` and uses Play-compliant `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` shortcuts inside **Settings**, plus `setWaitForAccurateLocation(false)` with hardware-cached fallback in `DeviceTelemetryMonitor`.
  - **iOS Equivalent:** Enable `"Location updates"` + `"Audio, AirPlay, and Picture in Picture"` background capabilities in `Info.plist`, set `showsBackgroundLocationIndicator = true`, and avoid blocking on ultra-high-accuracy fixes when `horizontalAccuracy <= 35m` already suffices.

---

## 6. Suggested iOS Project Directory Structure

```text
MotoPack-iOS/
├── App/
│   ├── MotoPackApp.swift
│   └── AppPreferences.swift          # SpeedUnit, DistanceUnit, TemperatureUnit, LargeText, ThemeMode
├── Core/
│   ├── Location/RiderLocationService.swift
│   ├── Network/WeatherService.swift
│   ├── AI/MotoAIService.swift        # Gemini copilot + Scenic route suggester + timeout guards
│   ├── Crypto/PackCrypto.swift       # AES-GCM parity with Android PackCrypto.kt
│   └── Mesh/MultipeerMeshManager.swift
├── Features/
│   ├── Auth/SignInView.swift
│   ├── MapRadar/PackRadarView.swift
│   ├── Routes/RoutePlannerView.swift # Start/Destination/Swap/Autocomplete + Scenic AI
│   ├── Hud/RiderHudView.swift        # Full-screen 3D HUD, Red NV mode, Speed limit sign
│   ├── Events/EventsPassportView.swift # 0.50km gate, 0.25km GPS verify, Unstamp
│   ├── Garage/GarageView.swift
│   └── Settings/QuickSettingsSheet.swift
└── Tests/
    ├── UnitFormatterTests.swift
    ├── PassportDistanceTests.swift
    └── ScenicSuggesterTimeoutTests.swift
```

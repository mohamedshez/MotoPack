# MotoPack handover guide: iPhone and iPad

This guide is for the developer (or AI coding assistant) who builds MotoPack for iPhone and iPad. It explains
how the project works today, what carries over to iOS unchanged, how each Android feature maps to Apple's
frameworks, and the traps that would stop an iPhone rider and an Android rider from sharing a pack.

Written 3 December 2026, against commit `330b8d9` of the Android app. Nothing has been built for iOS yet.

> **Newer information wins.** Most of the Android fixes and features this guide calls "planned" (F1 to F8, units
> and guest mode) have since been built, some with different rules: guest mode has no time limit, and passport
> stamping works within 0.5 km. Where this guide differs from [ROADMAP.md](../ROADMAP.md) or the shorter
> [iOS handover guide](../IOS_HANDOVER_GUIDE.md), follow those.

## Contents

1. [The project at a glance](#1-the-project-at-a-glance)
2. [Recommended approach](#2-recommended-approach)
3. [What you need before starting](#3-what-you-need-before-starting)
4. [What carries over unchanged](#4-what-carries-over-unchanged)
5. [Setting up Firebase and Google Cloud for iOS](#5-setting-up-firebase-and-google-cloud-for-ios)
6. [Android to iOS feature map](#6-android-to-ios-feature-map)
7. [Pack encryption must match byte for byte](#7-pack-encryption-must-match-byte-for-byte)
8. [Cross-platform traps](#8-cross-platform-traps)
9. [iPhone specifics](#9-iphone-specifics)
10. [iPad specifics](#10-ipad-specifics)
11. [App Store requirements](#11-app-store-requirements)
12. [Build these right first time](#12-build-these-right-first-time)
13. [Suggested milestones](#13-suggested-milestones)
14. [Testing](#14-testing)
15. [Open questions for the owner](#15-open-questions-for-the-owner)
16. [Android files worth reading](#16-android-files-worth-reading)

## 1. The project at a glance

- **What it is:** a group-riding app for motorcyclists. Riders join a "pack" and see each other live on a map,
  with encrypted telemetry and chat, push-to-talk voice, route planning with elevation and weather, an AI
  copilot, a garage, events and a Brew Passport. The [README](../README.md) has the full feature list and
  screenshots.
- **Android app:** Kotlin and Jetpack Compose, in this repository. Package `com.aistudio.motopack.rvkzmw`, code
  namespace `com.example`.
- **Backend:** Firebase (Auth, Cloud Firestore with a named database, Firebase AI Logic for Gemini, App Check)
  plus Google Maps Platform REST APIs and OpenWeatherMap. There is no custom server.
- **How Android work is done:** features are written in Google AI Studio with Gemini, pushed to GitHub and pulled
  locally. Planned work and ready-to-paste prompts are in [ROADMAP.md](../ROADMAP.md). AI Studio only builds the
  Android app, so iOS work happens in Xcode.
- **Known problems:** ROADMAP.md lists eight fixes (F1 to F8) and new features (settings and units, 3-day guest
  mode, performance and GPS battery use). Build the iOS app to the corrected behaviour, not to today's Android
  behaviour (see [section 12](#12-build-these-right-first-time)).

## 2. Recommended approach

**Build a native SwiftUI app in a separate repository** (for example `MotoPack-iOS`), sharing the same Firebase
project and Google Cloud keys.

- **Native SwiftUI:** location in the background, notifications, haptics, voice, CarPlay and the App Store
  review all go through Apple frameworks, so a native app is the simplest way to get them right. The Android
  code is tied closely to Android APIs (Compose, a single large view model, foreground services), so little of
  it could be shared directly.
- **Separate repository:** AI Studio pushes the Android project to this repository. Keeping iOS separate means
  an AI Studio push can never touch the iOS code. Link the two READMEs to each other.
- **Minimum iOS 17, universal app (iPhone and iPad).** iOS 17 brings `CLLocationUpdate.liveUpdates()`,
  `CLBackgroundActivitySession`, SwiftData and the Observation framework, which together cover most of what
  MotoPack needs.
- **Same map provider as Android:** use the Google Maps SDK for iOS, so routes, styling and Places results look
  the same on both platforms and the same Google Cloud project is used. MapKit is a reasonable alternative if
  cost matters, but the Routes, Elevation and Places REST calls would stay on Google.

Kotlin Multiplatform could later share the plain logic (unit formatting, route parsing, the weather engine and
encryption). It is not recommended for the first version, because it means restructuring the Android project
that AI Studio generates.

## 3. What you need before starting

**Accounts and access** (ask the owner)

- [ ] An Apple Developer Program membership. An organisation account needs a D-U-N-S number, which can take a
      couple of weeks to arrive.
- [ ] Access to the Firebase project used by the Android app (Editor or Owner)
- [ ] Access to the Google Cloud project that holds the Maps Platform key
- [ ] An OpenWeatherMap API key
- [ ] Read access to this repository
- [ ] An Android phone with MotoPack installed, to test mixed packs

**Tools**

- A Mac with the current stable Xcode
- Swift Package Manager dependencies: the Firebase Apple SDK (`FirebaseAuth`, `FirebaseFirestore`,
  `FirebaseAI`, `FirebaseAppCheck`), Google Sign-In for iOS and the Google Maps SDK for iOS
- At least one real iPhone. Background location, haptics, the microphone and push notifications cannot be
  tested properly in the Simulator.

## 4. What carries over unchanged

| Item | Where it is | Notes |
| --- | --- | --- |
| Firestore data model | [firebase-blueprint.json](../firebase-blueprint.json), `data/model/` | Same collections and fields. See the tree in the README. |
| Security rules | [firestore.rules](../firestore.rules) | Rules validate every field, so iOS must write exactly the same shapes as Android, or writes fail with a permission error. |
| Named Firestore database | `app/src/main/res/values/firebase_applet_config.xml` | The app does not use `(default)`. On iOS, open it with `Firestore.firestore(database: "<id>")`. |
| Routes API, Elevation API, Places API (New) | `data/remote/MapsAndWeatherService.kt` | Plain REST calls. Port the request and response models as they are. |
| OpenWeatherMap and Open-Meteo | `data/remote/OpenWeatherService.kt`, `MapsAndWeatherService.kt` | Plain REST. Open-Meteo needs no key. |
| Gemini prompts and JSON schemas | `ai/MotoAiCopilotService.kt`, `ai/ScenicRouteSuggesterService.kt` | Copy the system instructions, model names and response schemas, so answers match on both platforms. |
| Weather hazard logic | `weather/ProactiveRouteWeatherEngine.kt` | Pure logic with unit tests. Port it together with its tests from `ProactiveRouteWeatherTest.kt`. |
| Garage maintenance logic | `data/model/GarageModels.kt` | Pure logic (service intervals, health status). |
| Brew Passport stops and events | `data/model/BikerEventsModels.kt` | The curated stop list and check-in radius. Use the new radius from roadmap item F1. |

## 5. Setting up Firebase and Google Cloud for iOS

1. In the Firebase console, add an **iOS app** to the existing project with your chosen bundle ID, then download
   `GoogleService-Info.plist` into the Xcode project. Never commit it to a public repository.
2. **Google Sign-In:** add the reversed client ID from the plist as a URL scheme in the target's Info settings.
3. **Sign in with Apple:** turn on the Apple provider in Firebase Authentication and add the capability in
   Xcode (see [section 11](#11-app-store-requirements)).
4. **App Check:** register the iOS app with the **App Attest** provider. Use the debug provider in the Simulator
   and register its debug token in the console, as on Android.
5. **Firebase AI Logic:** nothing new to turn on; the iOS app uses the same project. Check that the model names
   copied from Android are enabled.
6. **Maps key:** create a separate API key restricted to **iOS apps** with your bundle ID. For the Routes,
   Elevation and Places REST calls made with that key, send the `X-Ios-Bundle-Identifier` header, or the
   restriction rejects them.
7. **Firestore rules:** if iOS adds any field or collection, change `firestore.rules`,
   `firebase-blueprint.json` and `firestore.test.js` in this repository at the same time, so Android keeps
   working.

## 6. Android to iOS feature map

| Feature | Android today | iOS equivalent | Notes |
| --- | --- | --- | --- |
| UI and navigation | Jetpack Compose, bottom bar on phones, navigation rail at 600 dp and wider | SwiftUI: `TabView` on iPhone, `NavigationSplitView` sidebar on iPad | |
| State | One `MotoPackViewModel` (about 2,800 lines) | One `@Observable` model per feature | Do not copy the single large view model. |
| Sign-in | Credential Manager with Google | Google Sign-In for iOS, plus Sign in with Apple | Both go through Firebase Auth. |
| Location | Fused Location Provider in `DeviceTelemetryMonitor.kt` | Core Location: `CLLocationUpdate.liveUpdates()`, `CLBackgroundActivitySession` | See [section 9](#9-iphone-specifics) for battery-friendly settings. |
| Ride tracking with the screen off | Foreground service (`RideTrackingService`) | Location background mode (`UIBackgroundModes: location`) | |
| Local cache and offline queues | Room | SwiftData (or GRDB) | Firestore's own offline cache also works on iOS. |
| Preferences | DataStore | `UserDefaults` / `@AppStorage` | |
| Maps | Maps Compose | Google Maps SDK for iOS | |
| Offline map areas | Downloads OpenStreetMap tiles in `OfflineMapAreaManager.kt` | Needs a decision | Neither Google Maps SDK for iOS nor MapKit offers an offline download API, and the OpenStreetMap tile policy does not allow bulk downloading for offline use. Choose a tile provider that licenses offline use for both platforms. |
| Weather notifications with action buttons | Notification actions into `RouteWeatherActionBus` | `UNNotificationCategory` with `UNNotificationAction` | |
| Background weather checks | `RouteWeatherPushService` | During a ride, run inside the location background session. When not riding, iOS does not allow reliable periodic work, so use server-side push (Cloud Functions with FCM and APNs). | |
| Urgent pack ring and ping | Firestore listener in the running app | Push notification (Cloud Functions with FCM and APNs) | iOS suspends Firestore listeners in the background unless a ride is running. |
| AI copilot and scenic routes | Firebase AI Logic | `FirebaseAI` module of the Firebase Apple SDK | |
| Voice input and spoken answers | SpeechRecognizer, TextToSpeech | Speech framework (`SFSpeechRecognizer`, or `SpeechAnalyzer` on newer iOS), `AVSpeechSynthesizer` | Needs microphone and speech recognition purpose strings. |
| Push-to-talk clips | `MediaRecorder`, AMR-NB with AAC fallback | `AVAudioRecorder` with AAC (`.m4a`) | See [section 8](#8-cross-platform-traps): AMR is a problem. Apple's PushToTalk framework is an option later. It needs a special entitlement. |
| Haptic navigation cues (roadmap item 1) | `Vibrator` waveforms | Core Haptics | iPads have no haptic engine. An Apple Watch option would suit riders. |
| Auto-Night (roadmap item 3) | Ambient light sensor | No public light sensor API on iOS | Use sunrise and sunset times, with a manual override. |
| Battery saver (roadmap item 2) | `BatteryManager` | `UIDevice.batteryLevel` and `batteryState`, `ProcessInfo.isLowPowerModeEnabled` | Turn on battery monitoring first. |
| Peer-to-peer mesh and mesh VPN | Wi-Fi Direct, `VpnService` | Leave out of the first version | iOS's MultipeerConnectivity does not talk to Android's Wi-Fi Direct. A shared Bluetooth LE protocol would be needed on both platforms. |
| Trip PDF and sharing | `PdfDocument`, share sheet | `UIGraphicsPDFRenderer`, `ShareLink` | |
| Emergency SOS | Locale-aware number, dialler | The same list of numbers, `tel://` URL | |
| App Check | Play Integrity and reCAPTCHA, debug provider | App Attest, debug provider | |

## 7. Pack encryption must match byte for byte

Telemetry and chat are encrypted on the device before they reach Firestore
([PackCrypto.kt](../app/src/main/java/com/example/data/crypto/PackCrypto.kt)). An iPhone in a mixed pack must
produce and read exactly the same format.

- **Key:** SHA-256 of the UTF-8 string `"<INVITE CODE trimmed and upper-cased>:<salt>:MotoPackE2E"`, used as
  a 256-bit AES key. The salt is the `encryptionSalt` field on the pack document.
- **Cipher:** AES-256-GCM, a random 12-byte nonce for each message and a 16-byte tag.
- **Wire format:** standard Base64 (no line breaks) of `nonce ‖ ciphertext ‖ tag`.

That layout is exactly CryptoKit's `AES.GCM.SealedBox.combined`, so the Swift version is short:

```swift
import CryptoKit
import Foundation

enum PackCrypto {
    static func packKey(inviteCode: String, salt: String) -> SymmetricKey {
        let code = inviteCode.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        let material = "\(code):\(salt):MotoPackE2E"
        return SymmetricKey(data: SHA256.hash(data: Data(material.utf8)))
    }

    static func encrypt(_ plainText: String, key: SymmetricKey) throws -> String {
        let box = try AES.GCM.seal(Data(plainText.utf8), using: key) // random 12-byte nonce
        return box.combined!.base64EncodedString()                // nonce + ciphertext + tag
    }

    static func decrypt(_ base64: String, key: SymmetricKey) -> String? {
        guard let data = Data(base64Encoded: base64),
              let box = try? AES.GCM.SealedBox(combined: data),
              let plain = try? AES.GCM.open(box, using: key) else { return nil }
        return String(data: plain, encoding: .utf8)
    }
}
```

The decrypted telemetry is JSON with `lat`, `lng`, `speedKmh`, `headingDeg`, `altitudeM`, `isOfflineQueued`
and `timestampMs` (epoch milliseconds). Android leaves out fields that equal their default value, so treat
everything except `lat` and `lng` as optional when decoding.

Test this first: encrypt on iOS and decrypt on Android, and the other way round, with a real pack. The
README's security notes explain the limits of this scheme. If the scheme is strengthened later (roadmap
technical debt), both apps must change together.

## 8. Cross-platform traps

- **Push-to-talk audio:** Android records AMR-NB first and AAC only as a fallback
  ([PttVoiceEngine.kt](../app/src/main/java/com/example/audio/PttVoiceEngine.kt)). iOS does not play AMR out of
  the box. Before iOS launches, switch Android to AAC (`.m4a`) for every clip, or bundle an AMR decoder in iOS.
  AAC is the simpler choice.
- **Units on the wire:** speeds are km/h, distances km and heights metres in Firestore. Keep it that way, and
  convert only for display, following the units setting (roadmap item 4).
- **Field-level rules:** a missing field, an extra field or a wrong type is rejected by `firestore.rules`. Copy
  the Android write payloads exactly, and check them with the rules emulator.
- **Timestamps:** Android writes `FieldValue.serverTimestamp()` in several places. Use
  `FieldValue.serverTimestamp()` on iOS too, not the phone's clock.
- **Identifiers:** pack membership is keyed by Firebase Auth UID. A rider who signs in with Apple on iPhone and
  with Google on Android gets two different UIDs unless the accounts are linked. Offer account linking in
  Settings.
- **Guest data:** guest mode keeps data on the device only. Nothing syncs between a guest's iPhone and
  Android phone.

## 9. iPhone specifics

**Location that follows the rider without draining the battery**

- Ask for **When In Use** permission. Start a `CLBackgroundActivitySession` when a ride starts, so tracking
  continues with the screen off and the blue status bar pill shows. "Always" permission is not needed.
- Match accuracy to the situation, as in roadmap item 6:
  - Viewing the map, not riding: `kCLLocationAccuracyNearestTenMeters`, `distanceFilter` of about 20 m
  - Riding: `kCLLocationAccuracyBest`, `distanceFilter` of about 10 m
  - Turn-by-turn navigation: `kCLLocationAccuracyBestForNavigation` while plugged in, otherwise
    `kCLLocationAccuracyBest`
- Set `activityType = .automotiveNavigation` while riding.
- Stop location updates when the rider leaves the map and no ride is active.
- Keep the screen on during a ride with `UIApplication.shared.isIdleTimerDisabled`, and turn it off again when
  the ride ends.

**Other**

- **Haptics:** the Taptic Engine is subtle, and may be hard to feel through a handlebar mount and gloves. Pair
  each haptic cue with an optional audio cue through the helmet headset.
- **Live Activities:** a Lock Screen and Dynamic Island view showing the next turn, the distance and the pack
  status would suit riders well. Optional, after the first version.
- **CarPlay:** some motorcycles support CarPlay. Navigation apps need Apple's CarPlay navigation entitlement,
  which you have to apply for. Later.
- **Text size:** support Dynamic Type, and also offer the in-app "Large text" switch (roadmap F6), so it works
  the same way as Android.

## 10. iPad specifics

- **GPS:** Wi-Fi-only iPads have no GPS chip, so their location comes from nearby Wi-Fi and is poor on the
  road. Wi-Fi + Cellular iPads have GPS. When the accuracy is poor, say so on the map, and treat the iPad as a
  planning device (routes, events, garage, trip reports) rather than a riding one.
- **Haptics:** iPads have no haptic engine. Check `CHHapticEngine.capabilitiesForHardware().supportsHaptics`
  and fall back to audio cues.
- **Layout:** use a `NavigationSplitView` sidebar in place of the bottom tabs, as the Android navigation rail
  does at 600 dp and wider. Show the map alongside the route planner or pack list in landscape.
- **Multitasking:** support every orientation, Split View, Slide Over and Stage Manager (do not set
  `UIRequiresFullScreen`). Check the layout at the narrowest Split View width.
- **Keyboard and pointer:** basic keyboard shortcuts (new route, search, open copilot) and pointer hover
  states.

## 11. App Store requirements

- **Sign in with Apple (guideline 4.8):** apps that offer Google Sign-In must also offer an equivalent private
  login option. Sign in with Apple is the straightforward way to meet it.
- **Account deletion (guideline 5.1.1(v)):** riders must be able to delete their account and data from inside
  the app (roadmap item 4 adds this to Android too).
- **Purpose strings in Info.plist:** `NSLocationWhenInUseUsageDescription`, `NSMicrophoneUsageDescription`,
  `NSSpeechRecognitionUsageDescription`, plus `NSPhotoLibraryAddUsageDescription` if trip images are saved to
  Photos and `NSLocalNetworkUsageDescription` if a mesh is ever added. (Picking pack gallery photos with
  `PhotosPicker` needs no permission.) Write them in plain English that says why.
- **Background modes:** declare only `location` (and `audio` if voice plays with the screen off). Apple rejects
  apps that declare background modes they do not need.
- **Privacy manifest:** include `PrivacyInfo.xcprivacy`, declaring the data collected (location, user ID,
  audio) and the reasons for any required-reason APIs such as `UserDefaults`.
- **App Privacy labels** in App Store Connect must match what the app collects: precise location, user ID,
  audio clips and AI prompts.
- **Guest mode:** a 3-day guest preview (roadmap item 5) is fine, as long as the app is usable without an
  account during that time.

## 12. Build these right first time

The Android app has known problems that are scheduled for fixing (see [ROADMAP.md](../ROADMAP.md)). Do not
copy them across:

- **No made-up location.** Android starts at a hard-coded Sheffield position (F2). Show "Finding your
  location…" until a real fix arrives.
- **Guest mode is the full app with cloud features locked,** not a separate cut-down copy (F2, item 5). It
  lasts 3 days.
- **Every AI request ends in results or an error, never an endless spinner** (F3). Use a 15-second limit and a
  fallback list.
- **Single-line labels, no counters in tabs or buttons,** buttons with a minimum height rather than a fixed one,
  and layouts checked at the largest text size (F4, F5, F6).
- **Brew Passport:** stamping only within 0.25 km, and stamps can be removed (F1).
- **Route entry like Google Maps:** From and To fields, stops, suggestions while typing and recent searches
  (F7).
- **Copilot:** one chat screen with typing, dictation and hands-free voice (F8).
- **Settings and units from day one** (item 4), with one display formatter used everywhere.
- **Location only when needed** (item 6).

## 13. Suggested milestones

| Milestone | Contents | Done when |
| --- | --- | --- |
| 1. Foundations | Xcode project, Firebase, Google and Apple sign-in, guest mode, settings and units, named Firestore database | A rider signs in on iPhone and sees their Android profile |
| 2. Map and packs | Live map following the rider, join a pack by invite code, encrypted telemetry and chat | An iPhone and an Android phone ride together and see each other |
| 3. Routes | Route entry with suggestions, Routes API, elevation profile, fuel stops, weather corridor | Same route and ETA as Android for the same trip |
| 4. Riding | Ride tracking with the screen off, HUD, notifications with actions, battery-friendly location | A one-hour ride uses a reasonable amount of battery, measured and written down |
| 5. AI and voice | Copilot chat with voice, scenic suggestions, push-to-talk in AAC | Voice clips play on both platforms |
| 6. Garage, events and trips | Garage, events, Brew Passport, awards, trip PDF | Parity with Android |
| 7. iPad and release | iPad layout, accessibility, privacy manifest, TestFlight, App Store review | Approved on the App Store |

## 14. Testing

- **Unit tests:** port the Android tests for the weather engine, garage maintenance and scenic JSON parsing,
  and add tests for encryption compatibility and unit conversion.
- **Rules:** run `firestore.test.js` against the emulator after any change to the data shape.
- **Mixed pack test:** at least one iPhone and one Android phone in the same pack, checking telemetry, chat,
  voice clips, pins, pings and SOS in both directions.
- **Devices:** a recent iPhone, an older supported iPhone, a Wi-Fi-only iPad and a cellular iPad.
- **TestFlight:** run a beta with real riders before submitting. Background location problems usually show up
  only on real rides.

## 15. Open questions for the owner

- App name and bundle ID, and whether the Apple developer account is personal or a company one
- Google Maps SDK or MapKit on iOS (Google Maps is recommended for parity)
- Which provider to use for offline map tiles on both platforms
- Whether the peer-to-peer mesh is needed on iOS at all
- Whether to add Cloud Functions for push notifications (needed for pings and weather alerts while the iPhone
  app is closed)
- Who maintains the iOS app, since AI Studio only builds the Android app

## 16. Android files worth reading

| File | Why |
| --- | --- |
| [README.md](../README.md) | Features, setup, configuration and the Firestore tree |
| [ROADMAP.md](../ROADMAP.md) | Fixes and features in progress, with the agreed behaviour |
| [firebase-blueprint.json](../firebase-blueprint.json) and [firestore.rules](../firestore.rules) | The exact data shapes iOS must write |
| `data/repository/MotoPackRepository.kt` | Pack create and join, telemetry, chat, pings, pins and how they are written |
| `data/crypto/PackCrypto.kt` | Encryption ([section 7](#7-pack-encryption-must-match-byte-for-byte)) |
| `data/remote/MapsAndWeatherService.kt` | Routes, Elevation, Places and weather requests |
| `ai/MotoAiCopilotService.kt`, `ai/ScenicRouteSuggesterService.kt` | Gemini prompts, models and schemas |
| `weather/ProactiveRouteWeatherEngine.kt` | Weather hazard rules |
| `location/DeviceTelemetryMonitor.kt`, `location/RideTrackingService.kt` | How location and ride tracking work today |
| `ui/MotoPackApp.kt` | Screens and navigation |

All paths under `app/src/main/java/com/example/` unless shown otherwise.

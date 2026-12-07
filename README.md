<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="MotoPack logo" width="112">

# MotoPack 🏍️

**Ride together. Stay together.** An Android app for motorcyclists riding in a group: see everyone on a live map, talk without stopping, and know what weather is ahead.

![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-f5b301?style=for-the-badge&labelColor=121212&logo=android&logoColor=white)
![Kotlin 2.2](https://img.shields.io/badge/Kotlin-2.2-f5b301?style=for-the-badge&labelColor=121212&logo=kotlin&logoColor=white)
![Gradle 9.3](https://img.shields.io/badge/Gradle-9.3-f5b301?style=for-the-badge&labelColor=121212&logo=gradle&logoColor=white)
![Firebase BoM 34](https://img.shields.io/badge/Firebase_BoM-34-f5b301?style=for-the-badge&labelColor=121212&logo=firebase&logoColor=white)

</div>

<p align="center">
  <img src="docs/screenshots/route-planner.png" alt="Route planner with Snake Pass route" width="24%">
  <img src="docs/screenshots/ai-scenic-routes.png" alt="AI scenic route suggester" width="24%">
  <img src="docs/screenshots/weather-shield.png" alt="Weather shield and route corridor radar" width="24%">
  <img src="docs/screenshots/garage.png" alt="Garage with maintenance reminders" width="24%">
</p>

<p align="center"><sub>Screens from an earlier build. Guest preview no longer has a time limit.</sub></p>

[Project page](https://www.shez.app/projects/MotoPack) · [Roadmap](ROADMAP.md)

## The ride

### 🌅 Before you set off

- **Plan a route** with an elevation and grade profile and fuel stops, from the Google Routes and Places APIs.
- **Or ask for one.** The AI suggester offers twisties, scenic views, a café cruise or smooth flow.
- **Gather the pack.** Share an invite code, chat, set challenges and plan events. Up to 30 riders.
- **Check the bike.** The garage keeps your bikes, maintenance reminders with health status, and service history.

### 🛣️ On the road

- **Pack radar.** Position, speed, heading and altitude of every rider, and an alert when someone drops off the back. Shared pins and a pack photo gallery too.
- **Rider HUD.** Full-screen 3D map with a moving motorcycle marker, turn banner, speed limit sign, turn haptics, Light/Dark theme, red Auto-Night mode and Smart Battery Saver.
- **Push to talk.** Voice clips of up to 20 seconds (AMR or AAC) that play automatically.
- **AI copilot.** Gemini gives convoy advice, safety briefings and short spoken callouts, through Firebase AI Logic.

### ⛈️ When it goes wrong

- **Weather shield.** Scans the road ahead for thunderstorms, heavy rain, crosswinds and ice risk. One tap routes you to a safe stop or around the hazard.
- **No signal.** Maps, routes, riders and pins are stored on the phone. Breadcrumbs and voice clips wait until signal returns.
- **No signal at all.** An experimental Wi-Fi Direct mesh passes telemetry, chat, voice and SOS between nearby riders.
- **SOS.** Alerts the pack with your position and offers the local emergency number. "Ring / ping" alerts cover anything less serious.

### ☕ Back at the café

<img src="docs/screenshots/events.png" alt="Events and Brew Passport" width="200" align="right">

- **Biker & Brew Passport.** Find biker events, collect stamps and climb the ranks.
- **Trip report.** A summary dashboard, a PDF export and a caption to share.

**Just looking?** Guest preview opens routes, the HUD, events, the garage and trip reports with no account or time limit. Pack radar, cloud sync and voice need Google Sign-In.

<br clear="right">

<details>
<summary><b>📸 Two more screens: sign-in and trip summary</b></summary>

<img src="docs/screenshots/sign-in.png" alt="Sign-in screen" width="230"> <img src="docs/screenshots/guest-preview-summary.png" alt="Guest preview, trip summary tab" width="230">

</details>

---

# In the workshop

## Build it on your computer

This project was created in Google AI Studio, which supplies a few build files itself. A fresh clone needs
those files added before it will build locally. The steps below cover each one.

### Prerequisites

- [Android Studio](https://developer.android.com/studio) (latest stable), which bundles a suitable JDK and the Android SDK. Command-line builds need JDK 17 or newer.
- Android SDK Platform 36
- A Firebase project with **Authentication (Google)**, **Cloud Firestore**, **AI Logic** and **App Check** enabled
- Optional: a Google Maps Platform API key and an OpenWeatherMap API key (see [What works without API keys](#what-works-without-api-keys))
- Node.js 20 or newer, only if you want to run the Firestore rules tests

### 1. Clone

```bash
git clone https://github.com/mohamedshez/MotoPack.git
cd MotoPack
```

### 2. Create a debug keystore

The debug build is signed with `debug.keystore` in the project root, which is git-ignored. Create one:

```bash
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

Print its SHA-1 so you can register it in Firebase (Google Sign-In fails without it):

```bash
keytool -list -v -keystore debug.keystore -storepass android -alias androiddebugkey
```

### 3. Add `google-services.json`

In the Firebase console, register an Android app with package name `com.aistudio.motopack.rvkzmw`, add the
SHA-1 from step 2, then download `google-services.json` into `app/`.

This file is required. The sign-in code reads `R.string.default_web_client_id`, which the Google Services
plugin generates from it, so the app does not compile without it. Git does not ignore this file, so take care
not to commit it.

### 4. Add your API keys

```bash
cp .env.example .env
```

Then edit `.env` (see [Configuration](#configuration)). The file is git-ignored.

### 5. Build and run

```bash
./gradlew installDebug
```

Or press **Run** in Android Studio. Use an emulator image with Google Play services, or a physical device.

## What works without API keys

The app needs `google-services.json` to build, but the keys in `.env` are optional.

| Part | Without the key |
| --- | --- |
| Google map (`MAPS_API_KEY`) | The map tiles do not load. |
| Route planner (`MAPS_API_KEY`) | Shows estimated routes, times and fuel stops instead of live ones. Elevation comes from Open-Meteo. |
| Rider weather alerts (`OPENWEATHER_API_KEY`) | Use Open-Meteo, which needs no key. |

## Breakdown cover

| Problem | Fix |
| --- | --- |
| `Unresolved reference: default_web_client_id` | `app/google-services.json` is missing. See step 3. |
| The build can't find `debug.keystore` | Create it in the project root. See step 2. |
| Google Sign-In fails | Register your keystore's SHA-1 in Firebase, then download `google-services.json` again. |
| The map is blank | Check `MAPS_API_KEY` in `.env` and that Maps SDK for Android is enabled on the key. |
| `./gradlew` can't find Java | Install JDK 17 or newer, or build from Android Studio. |
| Repository rule tests fail to connect | Run them inside the Firebase emulators, as shown in [Check your changes](#check-your-changes). |

## Check your changes

**Unit and UI tests** (Robolectric, 61 tests). The two repository rule tests talk to the Firebase emulators
on `127.0.0.1` (Firestore on 8085, Auth on 9099), so run the suite inside them:

```bash
npx firebase-tools emulators:exec --only firestore,auth --project demo-no-project "./gradlew testDebugUnitTest"
```

**Firestore security rules** (Node test runner, 12 tests in [firestore.test.js](firestore.test.js)). There is
no `package.json`, so install the two dependencies first:

```bash
npm install --no-save @firebase/rules-unit-testing firebase
```

```bash
npx firebase-tools emulators:exec --only firestore --project demo-no-project "node --test firestore.test.js"
```

Each test task fails fast and times out after two minutes.

<details>
<summary><b>🔧 Configuration: API keys, Firebase and release signing</b></summary>

<a name="configuration"></a>

### API keys (`.env`)

The [Secrets Gradle Plugin](https://github.com/google/secrets-gradle-plugin) reads `.env` and falls back to
`.env.example`, exposing each key through `BuildConfig`.

| Key | Used for | Where to get it |
| --- | --- | --- |
| `MAPS_API_KEY` | Maps SDK for Android, Routes API, Elevation API, Places API (New) | [Google Cloud console](https://console.cloud.google.com/google/maps-apis). Enable all four APIs on the key. |
| `OPENWEATHER_API_KEY` | Live rain and high-wind rider alerts | [OpenWeatherMap](https://openweathermap.org/api) |

Open-Meteo, used for forecasts and fallback elevation, needs no key.

### Firebase

- **Firestore database:** the app uses a named database, not `(default)`. The ID is in
  [firebase_applet_config.xml](app/src/main/res/values/firebase_applet_config.xml) and
  [firebase.json](firebase.json). Change both if you point the app at your own project.
- **Security rules:** deploy [firestore.rules](firestore.rules) with `firebase deploy --only firestore:rules`.
- **App Check:** release builds use reCAPTCHA (site key in `firebase_applet_config.xml`). Debug builds use the
  debug provider and take the token from an intent extra. Register a debug token in the Firebase console,
  then launch with:

  ```bash
  adb shell am start -n com.aistudio.motopack.rvkzmw/com.example.MainActivity --es FIREBASE_APPCHECK_DEBUG_TOKEN "<your-debug-token>"
  ```

- **Gemini models:** model names are set in
  [MotoAiCopilotService.kt](app/src/main/java/com/example/ai/MotoAiCopilotService.kt) and
  [ScenicRouteSuggesterService.kt](app/src/main/java/com/example/ai/ScenicRouteSuggesterService.kt).

### Release signing

Release builds read `KEYSTORE_PATH` (default `my-upload-key.jks`), `STORE_PASSWORD` and `KEY_PASSWORD` from
the environment, with key alias `upload`.

</details>

<details>
<summary><b>🧰 Tech stack</b></summary>

- **Language and UI:** Kotlin 2.2, Jetpack Compose (Material 3), Navigation Compose with type-safe routes
- **Build:** Gradle 9.3.1, Android Gradle Plugin 9.1.1, KSP, version catalog in [gradle/libs.versions.toml](gradle/libs.versions.toml)
- **Android targets:** `minSdk` 24, `targetSdk` 36, Java 11 bytecode
- **Backend:** Firebase Auth (Google Sign-In through Credential Manager), Cloud Firestore, Firebase AI Logic (Gemini), App Check
- **Maps and data:** Google Maps Compose, Routes API, Elevation API, Places API (New), OpenWeatherMap, Open-Meteo
- **Local storage:** Room (offline cache and queues), DataStore (preferences)
- **Networking:** Retrofit, OkHttp, Moshi, kotlinx.serialization
- **Testing:** JUnit 4, Robolectric, Compose UI tests, Firebase Emulator Suite, `@firebase/rules-unit-testing`

</details>

## Under the tank

```mermaid
flowchart TD
    UI["Compose screens<br/>Map, Route, Events, Garage, Pack, HUD"] --> VM["MotoPackViewModel<br/>+ RiderGarageEventsFeatureDelegate"]
    VM --> Repo["Repositories<br/>Pack, Garage, Events"]
    VM --> Remote["Remote clients<br/>Routes, Elevation, Places, Weather"]
    VM --> AI["Gemini services<br/>Copilot, Scenic routes"]
    VM --> Local["Room + DataStore<br/>offline cache and queues"]
    VM --> Mesh["P2P mesh manager"]
    Repo --> Crypto["PackCrypto<br/>AES-256-GCM"]
    Crypto --> FS[("Cloud Firestore")]
    Mesh --> Crypto
    Track["RideTrackingService<br/>foreground location"] --> VM
    Weather["RouteWeatherPushService<br/>+ ProactiveRouteWeatherEngine"] --> Notif["Notifications"]
    Notif --> Bus["RouteWeatherActionBus"] --> VM
```

- **Single activity.** [MainActivity.kt](app/src/main/java/com/example/MainActivity.kt) hosts `MotoPackRoot` in
  [MotoPackApp.kt](app/src/main/java/com/example/ui/MotoPackApp.kt), which owns navigation. Phones get a bottom
  bar and screens 600 dp or wider get a navigation rail.
- **One view model.** [MotoPackViewModel.kt](app/src/main/java/com/example/ui/viewmodel/MotoPackViewModel.kt)
  holds app state as `StateFlow`s and coordinates repositories, services and the offline queue.
- **Online first, offline capable.** Telemetry and messages go to Firestore when connected. Without signal they
  are queued in Room and can be relayed over the local mesh.
- **Foreground services.** `RideTrackingService` (location), `RouteWeatherPushService` (data sync) and
  `MotoPackMeshVpnService` (VPN) keep rides running with the screen off.

<details>
<summary><b>🗂️ What is in this repository</b></summary>

| Path | What it is |
| --- | --- |
| `app/build.gradle.kts` | The app module: SDK levels, signing and dependencies. |
| `app/src/main/AndroidManifest.xml` | Permissions, services and the file provider. |
| `app/src/main/java/com/example/` | The app code, in the packages below. |
| `app/src/main/res/` | Icons, fonts, strings and themes. |
| `app/src/test/` | Robolectric unit and UI tests, and the emulator rule tests. |
| `app/src/androidTest/` | A stub for tests that run on a device. |
| `gradle/libs.versions.toml` | The version of every dependency. |
| `firestore.rules`, `firestore.test.js` | The security rules (deny by default) and their tests. |
| `firebase.json` | The Firestore database and emulator ports. |
| `firebase-blueprint.json` | JSON schema of the Firestore entities. |
| `.env.example` | The API key template. |
| `docs/screenshots/` | The images in this README. |
| `ROADMAP.md`, `IOS_HANDOVER_GUIDE.md` | What is built and planned, and the guide for an iPhone and iPad version. |

| Package | What it does |
| --- | --- |
| `MainActivity.kt` | Entry point. Routes weather notification actions. |
| `ai/` | Gemini copilot, scenic route suggester and App Check setup. |
| `audio/` | Push-to-talk recording and playback. |
| `auth/` | Google Sign-In with Credential Manager. |
| `data/crypto/` | AES-GCM pack encryption. |
| `data/local/` | Room database, DataStore and offline map areas. |
| `data/model/` | Firestore, garage and event models. |
| `data/remote/` | Routes, Elevation, Places and weather clients. |
| `data/repository/` | Pack, garage and events repositories. |
| `export/` | Trip report PDF and sharing. |
| `location/` | Foreground ride tracking, telemetry, turn haptics and notifications. |
| `mesh/` | Wi-Fi Direct mesh and VPN service. |
| `ui/` | Navigation, screens, theme and view model. |
| `util/` | Unit formatting. |
| `weather/` | Proactive route weather engine. |

The code lives in the `com.example` namespace. The installed application ID is `com.aistudio.motopack.rvkzmw`.

</details>

<details>
<summary><b>🗄️ Firestore data model</b></summary>

Everything is denied by default, then opened per collection with field-level validation. The full schema is in
[firebase-blueprint.json](firebase-blueprint.json).

```text
users/{userId}
├── trips/{tripId}
├── passport_stamps/{stampId}
├── biker_events/{eventId}
├── garage_bikes/{bikeId}
├── maintenance_items/{itemId}
└── service_logs/{logId}

pack_invites/{inviteCode}

packs/{packId}
├── members/{memberUid}        encrypted telemetry
├── messages/{messageId}       encrypted chat and voice
├── pings/{pingId}
├── challenges/{challengeId}
├── markers/{markerId}
├── photos/{photoId}
└── events/{eventId}
```

</details>

<details>
<summary><b>🤖 Working with AI assistants</b></summary>

Tips for using Claude, ChatGPT or another coding assistant on this repository:

- Point the assistant at this README first, then at the specific package you are changing.
- A few files are large. Ask for targeted reads of
  [MotoPackViewModel.kt](app/src/main/java/com/example/ui/viewmodel/MotoPackViewModel.kt) (about 3,000 lines) and
  [MapRadarScreen.kt](app/src/main/java/com/example/ui/screens/MapRadarScreen.kt) (about 1,600 lines) instead of
  whole-file dumps.
- When a change touches a Firestore document shape, update the model in `data/model/`,
  [firestore.rules](firestore.rules), [firebase-blueprint.json](firebase-blueprint.json) and the rules tests
  together. The rules validate every field, so a missed update shows up as a permission error at runtime.
- The comments in [app/build.gradle.kts](app/build.gradle.kts) that say "do not remove or modify" protect the
  signing setup AI Studio relies on. Leave them in place if you still build there.

</details>

## Security notes

- Pack telemetry and messages are encrypted on the device with AES-256-GCM and a random 12-byte IV per message
  before they are written to Firestore. See [PackCrypto.kt](app/src/main/java/com/example/data/crypto/PackCrypto.kt).
- **Limitation:** the pack key is a single SHA-256 hash of the invite code and a salt, and both are stored in
  Firestore. That keeps data private from non-members, but anyone with database access can derive the key, so
  this is not end-to-end encryption in the strict sense. A proper key derivation function and a key that never
  leaves members' devices would close the gap.
- Never commit `.env`, `google-services.json`, `debug.keystore` or any release keystore. Restrict the Maps key
  to this app's package name and SHA-1 in the Google Cloud console.
- Background ride tracking runs in a foreground service with a visible notification.

## Known gaps

- No debug keystore or `google-services.json` in the repository (see
  [Build it on your computer](#build-it-on-your-computer)), and no Windows `gradlew.bat`.
- No `package.json` for the rules tests and no CI workflow.
- No licence file. Until one is added, all rights are reserved by the author.
- The namespace is still the template default, `com.example`.
- Release builds have minification turned off.
- The Wi-Fi Direct mesh and mesh VPN are experimental and need real devices to test.

## Roadmap

Planned features and a checklist of everything built so far are in [ROADMAP.md](ROADMAP.md). Notes for an iPhone and iPad version
are in the [iOS handover guide](IOS_HANDOVER_GUIDE.md), with more detail in [docs/IOS_HANDOVER.md](docs/IOS_HANDOVER.md).

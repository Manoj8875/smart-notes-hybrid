# Smart Notes — Hybrid AI (Android)

The Android edition of **Smart Notes**, built for **#BuildHybridAI 2026**.
Same product as the [web version](../smart-notes): a notes app whose AI
**runs on your device when it can, and in the cloud when it can't** — powered
by **Firebase AI Logic hybrid inference**.

Write a note, then **Summarize** it, extract **Action items**, **Rewrite** it
clearly, or **Ask** questions about it. Every answer carries a badge showing
which engine produced it:

- 📱 **ON-DEVICE — Gemini Nano** (ML Kit Prompt API via AICore): private,
  free, works offline — your note never leaves the phone
- ☁️ **CLOUD — Gemini** (Gemini Developer API): the automatic fallback

## Why this app, and why hybrid?

Meeting notes, medical details, journal entries, half-formed business ideas —
the notes people most want summarized are often the ones they least want to
upload anywhere. On-device inference keeps that text on the phone, costs
nothing, and works in airplane mode. But Gemini Nano only exists on certain
devices (recent Pixels and other AICore devices), so an on-device-only app
would shut most people out.

Smart Notes uses Firebase AI Logic's `PREFER_ON_DEVICE` hybrid mode so **one
code path serves everyone the best engine they can actually use** — and the
UI is honest about which engine answered, via the response's
`inferenceSource`. A mode switch lets you force Hybrid, On-device only, or
Cloud only, and a live status pill reports whether Gemini Nano is ready on
this phone (and downloads the model early, as the Firebase docs recommend).

## Features

- Notes editor with on-device persistence (JSON store in the app's private
  files — notes never leave the device by themselves); the same two sample
  notes as the web version are preloaded on first run
- AI: Summarize · Action items · Rewrite clearly · Ask-about-this-note
- Engine mode switch: **Hybrid** (`PREFER_ON_DEVICE`), **On-device only**
  (`ONLY_ON_DEVICE`), **Cloud only** (`ONLY_IN_CLOUD`)
- Live on-device availability pill
  (`GenerativeModel.onDeviceExtension.checkStatus()`), with automatic model
  download + progress when the model is downloadable
- Per-answer badge (engine + response time in ms); on-device answers are
  marked "private · works offline"
- Friendly, actionable errors — e.g. in On-device only mode on a phone
  without Gemini Nano you get a plain explanation and the way out, not a
  stack trace or a silent failure
- Kotlin + Jetpack Compose (Material 3), single activity, MVVM with StateFlow

## How hybrid inference works here

All of it lives in
[`app/src/main/java/com/manoj/smartnotes/ai/HybridAiService.kt`](app/src/main/java/com/manoj/smartnotes/ai/HybridAiService.kt):

```kotlin
val model = Firebase.ai(
    backend = GenerativeBackend.googleAI(),
    useLimitedUseAppCheckTokens = true,   // fresh App Check tokens per call
).generativeModel(
    modelName = "gemini-3.8-flash",       // cloud model (current stable Flash)
    onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_ON_DEVICE),
)
val response = model.generateContent(prompt)
response.text             // the answer
response.inferenceSource  // ON_DEVICE or IN_CLOUD → drives the badge
```

- SDKs (versions exactly as in the
  [official hybrid get-started guide](https://firebase.google.com/docs/ai-logic/hybrid/android/get-started)):
  `firebase-ai:18.2.0`, `firebase-ai-ondevice:16.0.0-beta08`,
  `firebase-appcheck-debug:20.1.0`
- Status checks and model download use `model.onDeviceExtension`
  (`checkStatus()` / `download()`) — the current API in firebase-ai 18.x;
  the guide's older `FirebaseAIOnDevice` helper is deprecated in its favour.
- One build note: ML Kit GenAI (a transitive dependency of
  firebase-ai-ondevice) ships Kotlin 2.4 metadata, so `app/build.gradle.kts`
  passes `-Xskip-metadata-version-check` to this project's Kotlin 2.2
  compiler. Harmless; remove it once the project moves to Kotlin 2.4+.
- The prompts are verbatim copies of the web app's prompts, so both platforms
  behave identically.
- **App Check:** provisioning AI Logic enforces App Check to protect the
  Gemini API. Release builds rely on Play Integrity; debug builds install the
  App Check *debug* provider in
  [`SmartNotesApp.kt`](app/src/main/java/com/manoj/smartnotes/SmartNotesApp.kt)
  (guarded by `BuildConfig.DEBUG`). On first debug run, copy the debug token
  from Logcat and register it in Firebase console → App Check → Apps →
  Manage debug tokens. Never commit a debug token.

## Firebase setup — status

- ✅ **`app/google-services.json` is the REAL file** from the Firebase
  console for project `smart-notes-hybrid-f7c76`, Android app
  `com.manoj.smartnotes`. (An API key for a Firebase client app is a public
  identifier, not a secret — access is governed by Firebase rules/App Check.)
- ✅ **AI Logic is provisioned** for the project (Gemini Developer API,
  free Spark tier) — a config file alone does *not* enable the service;
  if you fork this to a new project, run
  `npx -y firebase-tools@latest init ailogic` or console → AI Logic →
  Get started, or requests fail with PERMISSION_DENIED.
- ⬜ **App Check:** register the app in the console (Play Integrity for
  release). For development, on first debug run copy the debug token from
  Logcat and register it under App Check → Apps → Manage debug tokens.
  Never commit a debug token.

## Build & run

Requirements: JDK 17+, Android SDK with platform 35 and build-tools 35.0.0.

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Then install on a device/emulator (`adb install …`) or open the project in
Android Studio and Run. On-device inference needs a Gemini Nano–capable
device; everywhere else the app transparently answers from the cloud in
Hybrid mode.

### Verification status (2026-11-27)

The Kotlin sources were compile-verified end-to-end against the real
published artifacts (firebase-ai 18.2.0, firebase-ai-ondevice
16.0.0-beta08, Compose BOM 2025.10.01, android-35) with the Compose
compiler plugin — **zero errors, zero warnings** — and the manifest +
resources link cleanly with `aapt2`. In the sandbox where this was built,
the full Gradle build itself could not run: the sandbox blocks raw TCP
(the Gradle daemon's loopback channel) unless the user enables
**Muse settings → Permissions → Direct network protocols → other_tcp**.
On any normal machine, `./gradlew assembleDebug` above is all that's
needed.

## Project layout

```
app/src/main/java/com/manoj/smartnotes/
├── SmartNotesApp.kt        Application: Firebase init + App Check debug provider
├── MainActivity.kt         Single Compose activity
├── ai/HybridAiService.kt   ★ All hybrid inference: modes, prompts, status, errors
├── data/                   Note model + on-device JSON NotesStore (+ sample notes)
└── ui/                     NotesViewModel (StateFlow) + Compose screens + theme
```

## License

MIT — see the repository root license.

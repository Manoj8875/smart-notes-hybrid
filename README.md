# Smart Notes — Hybrid AI

A notes app whose AI **runs on your device when it can, and in the cloud when it can't** —
built with **Firebase AI Logic hybrid inference** for the #BuildHybridAI 2026 hackathon.

Write a note, then **Summarize** it, extract **Action items**, **Rewrite** it clearly, or
**Ask** questions about it. Every answer carries a badge showing which engine produced it:

- 📱 **ON-DEVICE — Gemini Nano** (Chrome Prompt API): private, free, works offline
- ☁️ **CLOUD — Gemini** (via the Gemini Developer API): the automatic fallback

## Why hybrid?

On-device inference is fast, private and free, but Gemini Nano only exists on supported
Chrome desktop setups. Cloud inference reaches everyone but needs connectivity and quota.
Smart Notes uses Firebase AI Logic's `PREFER_ON_DEVICE` mode so a single code path gives
100% of users a working AI feature — and the UI is honest about which engine answered,
using the response's `inferenceSource` property.

## Features

- Notes editor with browser-local storage (your notes never leave the device by themselves)
- AI: Summarize · Action items · Rewrite clearly · Ask-about-this-note
- Engine mode switch: **Hybrid** (`PREFER_ON_DEVICE`), **On-device only**
  (`ONLY_ON_DEVICE`), **Cloud only** (`ONLY_IN_CLOUD`)
- Live on-device availability pill (via `LanguageModel.availability()`)
- Per-answer badge with engine + response time
- Plain, dependency-light front end: no build step, just ES modules

## Run it locally

Any static server works, e.g.:

```bash
npx serve .
# or
python3 -m http.server 8080
```

Then open http://localhost:8080.

## Connect your Firebase project (free, ~2 minutes)

1. Create a project at https://console.firebase.google.com (no Google Analytics needed).
2. In the project sidebar open **AI Logic** → **Get started** → choose the
   **Gemini Developer API** (free tier). Do **not** paste the Gemini API key into code —
   the client SDK does not need it.
3. Project settings → **Your apps** → add a **Web app** and copy its `firebaseConfig`.
4. Paste the values into [`firebase-config.js`](firebase-config.js) — locally only.
   Never commit a real API key: the repo copy keeps the placeholder
   `YOUR_FIREBASE_WEB_API_KEY`; inject the real key at deploy time.
5. (Production) Register the app for **App Check** in the console; debug tokens are
   accepted while developing.

On-device inference additionally needs Chrome 139+ on desktop with the Prompt API
available (see the Chrome flag `chrome://flags/#prompt-api-for-gemini-nano-multimodal-input`
during development). For public end-users on a custom origin, enroll the origin in the
Prompt API Chrome Origin Trial and add the token meta tag — see the
[Firebase hybrid get-started guide](https://firebase.google.com/docs/ai-logic/hybrid/web/get-started).
Where on-device is unavailable, hybrid mode falls back to cloud Gemini automatically.

## How it works (code tour)

- [`app.js`](app.js) — notes CRUD + all AI calls.
  The model is created **after a user click** (a Firebase AI Logic requirement when a
  mode is set): `getGenerativeModel(ai, { mode: InferenceMode.PREFER_ON_DEVICE })`.
  After `generateContent()`, `result.response.inferenceSource` (`ON_DEVICE` / `IN_CLOUD`)
  drives the badge.
- [`firebase-config.js`](firebase-config.js) — project config (placeholders only —
  real keys are injected at deploy time; access is governed by App Check and
  console API restrictions).
- [`index.html`](index.html) / [`styles.css`](styles.css) — UI, no framework.

## Deploy

Any static host works. For Firebase Hosting: `firebase init hosting`, set the public
directory to this folder, then `firebase deploy`. Before deploying, inject the real
API key into `firebase-config.js` and the real App Check debug token into
`index.html` — the repo copies are placeholders, and a deploy with placeholders
will show the setup banner instead of working AI features.

## License

MIT — see [LICENSE](LICENSE).

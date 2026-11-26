// ─────────────────────────────────────────────────────────────────────────────
// Firebase project configuration for Smart Notes (Hybrid AI).
//
// HOW TO FILL THIS IN (2 minutes, free):
//   1. Go to https://console.firebase.google.com and create a project.
//   2. In the project, open "AI Logic" in the left sidebar and click
//      "Get started" — choose the Gemini Developer API (free tier).
//   3. Register a Web app in Project settings → "Your apps" → </> (Web).
//   4. Copy the firebaseConfig values it shows into the object below.
//
// The apiKey here is a project identifier, not a secret — Firebase web
// config is designed to ship in client code. Access is controlled by
// Firebase App Check and API restrictions in the console.
// ─────────────────────────────────────────────────────────────────────────────

export const firebaseConfig = {
  apiKey: "YOUR_API_KEY",
  authDomain: "YOUR_PROJECT_ID.firebaseapp.com",
  projectId: "YOUR_PROJECT_ID",
  storageBucket: "YOUR_PROJECT_ID.firebasestorage.app",
  messagingSenderId: "YOUR_SENDER_ID",
  appId: "YOUR_APP_ID",
};

export function isConfigured() {
  return !firebaseConfig.apiKey.startsWith("YOUR_");
}

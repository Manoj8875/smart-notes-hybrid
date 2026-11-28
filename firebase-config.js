// ─────────────────────────────────────────────────────────────────────────────
// Firebase project configuration for Smart Notes (Hybrid AI).
// Project: smart-notes-hybrid (ID: smart-notes-hybrid-f7c76), Spark (free) plan.
// Values copied from Firebase console → Project settings → "Smart Notes Web".
//
// SECURITY (28 Nov 2026): the apiKey in this repo is a placeholder
// ("YOUR_FIREBASE_WEB_API_KEY") — never commit a real key here. The real
// key lives only in the Firebase console / deployment environment and is
// injected at deploy time. A real key was exposed in git history before
// this change; rotate it in Google Cloud Console (APIs & Services →
// Credentials) and restrict it (HTTP referrers + API restrictions).
// Access is additionally controlled by Firebase App Check.
// ─────────────────────────────────────────────────────────────────────────────

export const firebaseConfig = {
  apiKey: "YOUR_FIREBASE_WEB_API_KEY",
  authDomain: "smart-notes-hybrid-f7c76.firebaseapp.com",
  projectId: "smart-notes-hybrid-f7c76",
  storageBucket: "smart-notes-hybrid-f7c76.firebasestorage.app",
  messagingSenderId: "152994183637",
  appId: "1:152994183637:web:bcf0c5448f55538396a55c",
};

export function isConfigured() {
  return !firebaseConfig.apiKey.startsWith("YOUR_");
}

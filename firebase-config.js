// ─────────────────────────────────────────────────────────────────────────────
// Firebase project configuration for Smart Notes (Hybrid AI).
// Project: smart-notes-hybrid (ID: smart-notes-hybrid-f7c76), Spark (free) plan.
// Values copied from Firebase console → Project settings → "Smart Notes Web".
//
// The apiKey here is a project identifier, not a secret — Firebase web
// config is designed to ship in client code. Access is controlled by
// Firebase App Check and API restrictions in the console.
// ─────────────────────────────────────────────────────────────────────────────

export const firebaseConfig = {
  apiKey: "AIzaSyAmiK-4fgoJTpeQVjXWIQQYaKD_gd34TTs",
  authDomain: "smart-notes-hybrid-f7c76.firebaseapp.com",
  projectId: "smart-notes-hybrid-f7c76",
  storageBucket: "smart-notes-hybrid-f7c76.firebasestorage.app",
  messagingSenderId: "152994183637",
  appId: "1:152994183637:web:bcf0c5448f55538396a55c",
};

export function isConfigured() {
  return !firebaseConfig.apiKey.startsWith("YOUR_");
}

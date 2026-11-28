// Smart Notes — Hybrid AI
// Every AI feature runs through Firebase AI Logic with hybrid inference:
// the model prefers the on-device Gemini Nano (Chrome Prompt API) and
// falls back to cloud Gemini automatically. The response's
// `inferenceSource` property tells us which engine actually answered,
// and the UI shows it on every result.

import { initializeApp } from "firebase/app";
import { initializeAppCheck, ReCaptchaEnterpriseProvider } from "firebase/app-check";
import { getAI, getGenerativeModel, GoogleAIBackend, InferenceMode } from "firebase/ai";
import { firebaseConfig, isConfigured } from "./firebase-config.js";

// ── Notes storage (browser-local) ────────────────────────────────────────────
const STORE_KEY = "smartnotes.notes.v1";
const SAMPLE_NOTES = [
  {
    id: "sample-1",
    title: "Team meeting — Nov 25",
    body: "Marketing launch moves to Dec 12 because the landing page is not ready. Priya owns the new page and needs the final screenshots by Friday. Budget: we agreed to shift 2,000 from ads to video production. Rahul will check with the vendor about the invoice — it was due last week and still has not arrived. Next review meeting is on Monday at 10:30. Everyone must bring their updated numbers.",
    updated: Date.now(),
  },
  {
    id: "sample-2",
    title: "Ideas for the winter trip",
    body: "Thinking of 4 days in the hills in January. Options: Manali (snow, long drive), Shimla (easier, less snow), or Kasol (quiet, good cafes). Need to book trains before prices go up. Packing: heavy jacket, gloves, power bank, medicines. Budget target is 15,000 per person including stay and food. Ask Neha if she wants to join — she mentioned leave around Jan 15.",
    updated: Date.now(),
  },
];

function loadNotes() {
  try {
    const raw = localStorage.getItem(STORE_KEY);
    if (raw) return JSON.parse(raw);
  } catch { /* fall through to samples */ }
  localStorage.setItem(STORE_KEY, JSON.stringify(SAMPLE_NOTES));
  return [...SAMPLE_NOTES];
}
function saveNotes() {
  localStorage.setItem(STORE_KEY, JSON.stringify(notes));
}

let notes = loadNotes();
let currentId = notes.length ? notes[0].id : null;

// ── DOM ──────────────────────────────────────────────────────────────────────
const $ = (id) => document.getElementById(id);
const noteListEl = $("noteList"), titleEl = $("noteTitle"), bodyEl = $("noteBody");
const resultCard = $("resultCard"), resultBody = $("resultBody"),
      resultBadge = $("resultBadge"), resultMeta = $("resultMeta"),
      errorBox = $("errorBox"), saveState = $("saveState");

function esc(s) {
  return s.replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
}
function renderText(s) {
  // minimal, safe rendering: bullets and line breaks only
  return esc(s).split("\n").map((line) => {
    const t = line.trim();
    if (t.startsWith("- ") || t.startsWith("• ")) return `<div class="li">• ${t.slice(2)}</div>`;
    if (/^\[[ x]\]\s/i.test(t)) return `<div class="li">☑ ${t.slice(3)}</div>`;
    return t ? `<div>${t}</div>` : `<div class="sp"></div>`;
  }).join("");
}

function renderList() {
  noteListEl.innerHTML = notes.map((n) => `
    <button class="note-item ${n.id === currentId ? "active" : ""}" data-id="${n.id}">
      <span class="note-item-title">${esc(n.title || "Untitled")}</span>
      <span class="note-item-snip">${esc((n.body || "").slice(0, 60))}…</span>
    </button>`).join("") || `<p class="hint">No notes yet — create one.</p>`;
  noteListEl.querySelectorAll(".note-item").forEach((el) =>
    el.addEventListener("click", () => selectNote(el.dataset.id)));
}
function current() { return notes.find((n) => n.id === currentId) || null; }
function selectNote(id) {
  currentId = id;
  const n = current();
  titleEl.value = n ? n.title : "";
  bodyEl.value = n ? n.body : "";
  resultCard.classList.add("hidden");
  errorBox.classList.add("hidden");
  renderList();
}
function persistFromEditor(showMsg) {
  const n = current();
  if (!n) return;
  n.title = titleEl.value;
  n.body = bodyEl.value;
  n.updated = Date.now();
  saveNotes();
  renderList();
  if (showMsg) {
    saveState.textContent = "Saved ✓";
    setTimeout(() => (saveState.textContent = ""), 1500);
  }
}

$("newNoteBtn").addEventListener("click", () => {
  const n = { id: "n" + Date.now(), title: "", body: "", updated: Date.now() };
  notes.unshift(n);
  saveNotes();
  selectNote(n.id);
  titleEl.focus();
});
$("saveBtn").addEventListener("click", () => persistFromEditor(true));
$("deleteBtn").addEventListener("click", () => {
  if (!currentId) return;
  notes = notes.filter((n) => n.id !== currentId);
  saveNotes();
  selectNote(notes.length ? notes[0].id : null);
});
titleEl.addEventListener("input", () => persistFromEditor(false));
bodyEl.addEventListener("input", () => persistFromEditor(false));

// ── On-device availability (for the status pill) ─────────────────────────────
async function checkOnDevice() {
  const dot = document.querySelector("#engineStatus .dot");
  const text = $("engineText");
  try {
    if (!("LanguageModel" in window)) {
      dot.className = "dot dot-cloud";
      text.textContent = "On-device AI not offered by this browser — hybrid will use cloud";
      return;
    }
    const a = await window.LanguageModel.availability();
    if (a === "available") {
      dot.className = "dot dot-on";
      text.textContent = "Gemini Nano on-device: ready";
    } else if (a === "downloadable" || a === "downloading") {
      dot.className = "dot dot-wait";
      text.textContent = "Gemini Nano on-device: model downloading…";
    } else {
      dot.className = "dot dot-cloud";
      text.textContent = "Gemini Nano unavailable here — hybrid will use cloud";
    }
  } catch {
    dot.className = "dot dot-cloud";
    text.textContent = "On-device status unknown — hybrid will decide per request";
  }
}

// ── Firebase AI Logic (hybrid) ───────────────────────────────────────────────
let aiService = null;
function getAIService() {
  if (!aiService) {
    const app = initializeApp(firebaseConfig);
    try {
      // App Check is enforced for AI Logic in this project. This build uses
      // a registered App Check debug token (set on window in index.html and
      // registered in the Firebase console under App Check → Manage debug
      // tokens); the #BuildHybridAI rules accept debug tokens in
      // submissions. With the debug token present, the SDK exchanges it for
      // an App Check token instead of running the reCAPTCHA provider.
      initializeAppCheck(app, {
        provider: new ReCaptchaEnterpriseProvider("debug-token-flow"),
        isTokenAutoRefreshEnabled: true,
      });
    } catch (e) {
      console.warn("App Check init skipped:", e);
    }
    aiService = getAI(app, { backend: new GoogleAIBackend() });
  }
  return aiService;
}

const PROMPTS = {
  summarize: (note) =>
    `Summarize the following note in at most 3 short bullet points (start each with "- "). Keep every name, date and number that matters.\n\nNOTE:\n${note}`,
  actions: (note) =>
    `Extract every task or action item from this note. Reply with one task per line, each line starting with "[ ] ". If there are no tasks, reply exactly: No action items found.\n\nNOTE:\n${note}`,
  rewrite: (note) =>
    `Rewrite this note so it is clear, tidy and easy to scan. Keep all facts, names, dates and numbers. Use short lines.\n\nNOTE:\n${note}`,
  ask: (note, q) =>
    `Answer this question using only the note below. If the note does not contain the answer, say so plainly.\n\nQUESTION: ${q}\n\nNOTE:\n${note}`,
};

async function runAI(action, question) {
  errorBox.classList.add("hidden");
  const note = (bodyEl.value || "").trim();
  if (!note) {
    showError("Write or paste a note first, then ask the AI.");
    return;
  }
  if (!isConfigured()) {
    showError("This copy is not connected to a Firebase project yet — add your config in firebase-config.js (see README).");
    return;
  }
  const modeName = $("modeSelect").value;
  const mode = InferenceMode[modeName] ?? InferenceMode.PREFER_ON_DEVICE;

  resultCard.classList.remove("hidden");
  resultBadge.className = "badge badge-wait";
  resultBadge.textContent = "Thinking…";
  resultMeta.textContent = "";
  resultBody.innerHTML = `<div class="thinking">Asking the ${modeName === "ONLY_IN_CLOUD" ? "cloud" : modeName === "ONLY_ON_DEVICE" ? "on-device" : "hybrid"} engine…</div>`;

  const t0 = performance.now();
  try {
    // Per the Firebase AI Logic docs, create the model after a user interaction.
    // Cloud model pinned via inCloudParams: when a hybrid `mode` is set,
    // the SDK takes the cloud model from inCloudParams and otherwise
    // defaults to gemini-2.0-flash-lite — which Google has retired (404).
    // The API now recommends gemini-3.5-flash-lite. On-device requests
    // ignore this and use Gemini Nano via the Chrome Prompt API.
    const model = getGenerativeModel(getAIService(), {
      mode,
      inCloudParams: { model: "gemini-3.5-flash-lite" },
    });
    const prompt = PROMPTS[action](note, question);
    const result = await model.generateContent(prompt);
    const secs = ((performance.now() - t0) / 1000).toFixed(1);
    const source = result.response.inferenceSource; // 'ON_DEVICE' | 'IN_CLOUD'
    if (source === "ON_DEVICE") {
      resultBadge.className = "badge badge-device";
      resultBadge.textContent = "📱 Answered ON-DEVICE — Gemini Nano";
      resultMeta.textContent = `${secs}s · private · works offline`;
    } else {
      resultBadge.className = "badge badge-cloud";
      resultBadge.textContent = "☁️ Answered in the CLOUD — Gemini";
      resultMeta.textContent = `${secs}s`;
    }
    resultBody.innerHTML = renderText(result.response.text());
  } catch (err) {
    resultCard.classList.add("hidden");
    showError(friendlyError(err, modeName));
  }
}

function friendlyError(err, modeName) {
  const msg = String(err && err.message ? err.message : err);
  if (modeName === "ONLY_ON_DEVICE" && /on-device|ondevice|not available|unavailable/i.test(msg)) {
    return "On-device model is not available in this browser/device, and the mode is set to on-device only. Switch to Hybrid mode to use the cloud fallback.";
  }
  if (/appcheck|app-check|app check/i.test(msg)) {
    return "Firebase App Check blocked the request. In the Firebase console, register this app for App Check (debug tokens are accepted for development).";
  }
  if (/api key|api-key|permission|403/i.test(msg)) {
    return "The cloud request was rejected — check that AI Logic is enabled in your Firebase project and the config in firebase-config.js is correct.";
  }
  return "Something went wrong: " + msg;
}
function showError(msg) {
  errorBox.textContent = msg;
  errorBox.classList.remove("hidden");
}

document.querySelectorAll("[data-action]").forEach((btn) =>
  btn.addEventListener("click", () => runAI(btn.dataset.action)));
$("askBtn").addEventListener("click", () => {
  const q = $("askInput").value.trim();
  if (!q) { showError("Type a question about the note first."); return; }
  runAI("ask", q);
});
$("askInput").addEventListener("keydown", (e) => { if (e.key === "Enter") $("askBtn").click(); });

// ── Boot ─────────────────────────────────────────────────────────────────────
if (!isConfigured()) $("setupBanner").classList.remove("hidden");
renderList();
selectNote(currentId);
checkOnDevice();

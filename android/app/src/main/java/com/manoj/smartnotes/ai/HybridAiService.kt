package com.manoj.smartnotes.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.DownloadStatus
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelStatus
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** The four things the AI can do with a note — identical to the web app. */
enum class AiAction { SUMMARIZE, ACTIONS, REWRITE, ASK }

/**
 * Everything hybrid in this app lives here.
 *
 * Smart Notes runs every AI request through **Firebase AI Logic hybrid
 * inference**: a single `GenerativeModel` created with an [OnDeviceConfig]
 * whose [InferenceMode] decides where the prompt runs —
 *
 *  - [InferenceMode.PREFER_ON_DEVICE] (Hybrid): Gemini Nano on this phone via
 *    the ML Kit Prompt API / AICore when the device offers it, with an
 *    automatic fallback to cloud Gemini when it doesn't.
 *  - [InferenceMode.ONLY_ON_DEVICE]: on-device or an exception — private and
 *    offline by construction.
 *  - [InferenceMode.ONLY_IN_CLOUD]: cloud Gemini only.
 *
 * After each call, `GenerateContentResponse.inferenceSource` reports which
 * engine actually answered (`ON_DEVICE` / `IN_CLOUD`), and the UI shows it as
 * a badge on every result — the app never guesses or hides it.
 *
 * API surface follows the official guide:
 * https://firebase.google.com/docs/ai-logic/hybrid/android/get-started
 * On-device status/download use `GenerativeModel.onDeviceExtension` — the
 * current API in firebase-ai 18.x (the guide's older `FirebaseAIOnDevice`
 * helper is deprecated in its favour).
 */
@OptIn(PublicPreviewAPI::class) // hybrid/on-device APIs are a public preview
object HybridAiService {

    /**
     * Cloud model used whenever a request runs (or falls back) in the cloud.
     * Current stable Gemini Flash per the Firebase AI Logic models doc —
     * fast, low-cost, and available on the Gemini Developer API free tier.
     * (In production this could be switched remotely with Firebase Remote
     * Config; it is a constant here so the demo is self-contained.)
     */
    const val CLOUD_MODEL_NAME = "gemini-3.8-flash"

    // ── Prompts — verbatim copies of the web app's prompts (app.js) ──────────

    fun promptFor(action: AiAction, note: String, question: String? = null): String =
        when (action) {
            AiAction.SUMMARIZE ->
                "Summarize the following note in at most 3 short bullet points (start each with \"- \"). Keep every name, date and number that matters.\n\nNOTE:\n$note"

            AiAction.ACTIONS ->
                "Extract every task or action item from this note. Reply with one task per line, each line starting with \"[ ] \". If there are no tasks, reply exactly: No action items found.\n\nNOTE:\n$note"

            AiAction.REWRITE ->
                "Rewrite this note so it is clear, tidy and easy to scan. Keep all facts, names, dates and numbers. Use short lines.\n\nNOTE:\n$note"

            AiAction.ASK ->
                "Answer this question using only the note below. If the note does not contain the answer, say so plainly.\n\nQUESTION: $question\n\nNOTE:\n$note"
        }

    // ── Model factory ────────────────────────────────────────────────────────

    /**
     * Create a hybrid-capable model for [mode]. App Check note:
     * `useLimitedUseAppCheckTokens = true` makes the SDK request fresh,
     * short-lived App Check tokens per call — required by models that
     * enforce App Check replay protection.
     */
    private fun createModel(mode: InferenceMode) =
        Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true,
        ).generativeModel(
            modelName = CLOUD_MODEL_NAME,
            onDeviceConfig = OnDeviceConfig(mode = mode),
        )

    /** A Hybrid-mode model kept around for status checks and downloads. */
    private val statusModel by lazy { createModel(InferenceMode.PREFER_ON_DEVICE) }

    // ── On-device availability (drives the status pill) ──────────────────────

    /**
     * Ask AICore whether the on-device Gemini Nano model can run here.
     * Mirrors the web app's `LanguageModel.availability()` check.
     * (`onDeviceExtension` is null when no on-device provider is linked —
     * that simply means UNAVAILABLE.)
     */
    suspend fun checkOnDeviceStatus(): OnDeviceModelStatus =
        statusModel.onDeviceExtension?.checkStatus() ?: OnDeviceModelStatus.UNAVAILABLE

    /**
     * Download the on-device model (the docs recommend doing this early in
     * the app's lifecycle so the model is ready before the first request).
     * Emits [DownloadStatus] progress events.
     */
    fun downloadOnDeviceModel(): Flow<DownloadStatus> =
        statusModel.onDeviceExtension?.download() ?: emptyFlow()

    // ── Inference ────────────────────────────────────────────────────────────

    /** A finished AI answer plus the engine that produced it. */
    data class AiAnswer(val text: String, val source: InferenceSource)

    /**
     * Run one prompt in the given [mode]. The model instance is created per
     * request (after a user tap), exactly as the Firebase docs prescribe, so
     * the currently selected mode is always honored.
     */
    suspend fun run(mode: InferenceMode, prompt: String): AiAnswer {
        val response = createModel(mode).generateContent(prompt)
        return AiAnswer(
            text = response.text?.trim().orEmpty(),
            source = response.inferenceSource,
        )
    }
}

/**
 * Turn an inference failure into a message a person can act on.
 * Mirrors the web app's friendlyError() — same cases, same order.
 */
@OptIn(PublicPreviewAPI::class) // InferenceMode is a public-preview API
fun friendlyAiError(error: Throwable, mode: InferenceMode): String {
    val msg = error.message ?: error.toString()
    val isOnDeviceUnavailable =
        error is com.google.firebase.ai.type.FirebaseAIOnDeviceNotAvailableException ||
            Regex("on-device|ondevice|not available|unavailable", RegexOption.IGNORE_CASE)
                .containsMatchIn(msg)

    if (mode == InferenceMode.ONLY_ON_DEVICE && isOnDeviceUnavailable) {
        return "On-device AI isn't available on this phone. Gemini Nano only runs on " +
            "certain devices (for example recent Pixel phones), and this device doesn't " +
            "offer it — so in On-device only mode there is no engine that can answer. " +
            "Switch to Hybrid mode and cloud Gemini will answer instead."
    }
    if (Regex("appcheck|app-check|app check", RegexOption.IGNORE_CASE).containsMatchIn(msg)) {
        return "Firebase App Check blocked the request. In the Firebase console, register " +
            "this app for App Check (debug tokens are accepted for development)."
    }
    if (Regex("api key|api-key|permission|403", RegexOption.IGNORE_CASE).containsMatchIn(msg)) {
        return "The cloud request was rejected — check that AI Logic is enabled in your " +
            "Firebase project and that google-services.json is the real file from the console."
    }
    return "Something went wrong: $msg"
}

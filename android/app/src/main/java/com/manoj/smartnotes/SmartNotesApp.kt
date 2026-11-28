package com.manoj.smartnotes

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * App entry point: initializes Firebase and — in debug builds only — installs
 * the App Check *debug* provider.
 *
 * Why: provisioning AI Logic in the Firebase console automatically enforces
 * App Check to protect the Gemini API from unauthorized clients. On a real
 * device the Play Integrity provider attests the app; in an emulator or a
 * local debug run there is no attestation, so the debug provider is used
 * instead (see the official hybrid get-started guide, Step 3).
 *
 * The debug provider prints a debug token to Logcat on first run; register
 * that token in Firebase console → App Check → Apps → Manage debug tokens.
 * Never hardcode a debug token in source — it is a secret.
 */
class SmartNotesApp : Application() {

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        if (BuildConfig.DEBUG) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        }
    }
}

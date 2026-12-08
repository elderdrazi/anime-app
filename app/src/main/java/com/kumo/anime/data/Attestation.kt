package com.kumo.anime.data

import com.google.firebase.appcheck.FirebaseAppCheck
import com.kumo.anime.BuildConfig

/**
 * Proves to Firebase that a request comes from a real copy of Kumo (Firebase App Check).
 *
 * Google enforces this for Gemini through Firebase AI Logic in every project, so without it each
 * "Describe it" search is turned away with "App Check token is invalid". The release build is
 * vouched for by Play Integrity, which checks the phone and the key the APK is signed with; the
 * debug build uses a debug token instead, because an emulator can't pass Play Integrity. Which of
 * the two is used comes from [attestationProvider], defined once per build type.
 *
 * The app also has to be registered under App Check in the Firebase console; the README has the steps.
 */
object Attestation {
    /** Must run before anything else touches Firebase. */
    fun start() {
        if (!BuildConfig.HAS_FIREBASE) return
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(attestationProvider())
    }
}

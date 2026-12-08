package com.kumo.anime.data

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug builds use a debug token, since an emulator can't pass Play Integrity. The token is printed
 * to logcat (tag DebugAppCheckProvider) the first time the app runs, and works once it's added under
 * App Check > Apps > Manage debug tokens in the Firebase console. Keep it private.
 */
internal fun attestationProvider(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()

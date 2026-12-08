package com.kumo.anime.data

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** Release builds are vouched for by Play Integrity. */
internal fun attestationProvider(): AppCheckProviderFactory = PlayIntegrityAppCheckProviderFactory.getInstance()

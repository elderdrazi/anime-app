package com.kumo.anime.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The short walk through the app that someone sees right after making their account.
 *
 * It's owed from the moment a username is claimed until it's finished or skipped, and that's kept
 * on the phone, so closing the app halfway brings it back next time. People who were already using
 * Kumo, or who sign back in to an account they had, aren't shown it; they can open it from the
 * Profile tab instead.
 */
object Tour {
    private const val PREFS = "tour"
    private const val OWED = "owed"
    private var app: Context? = null
    private val _showing = MutableStateFlow(false)
    val showing: StateFlow<Boolean> = _showing.asStateFlow()

    fun init(ctx: Context) {
        app = ctx.applicationContext
        _showing.value = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(OWED, false)
    }

    /** Starts the tour: for a brand-new account, or when it's asked for from the Profile tab. */
    fun begin() = set(true)

    /** Finished or skipped; either way it doesn't come back by itself. */
    fun finish() = set(false)

    private fun set(owed: Boolean) {
        _showing.value = owed
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean(OWED, owed)?.apply()
    }
}

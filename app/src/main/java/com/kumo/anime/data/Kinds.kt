package com.kumo.anime.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The two halves of the app. Lists, ratings and browsing are kept apart for each. */
enum class Kind(val key: String, val label: String) {
    ANIME("anime", "Anime"),
    MANGA("manga", "Manga"),
}

/** A list's name in the words that fit: you watch anime, you read manga. */
fun WatchStatus.label(kind: Kind): String = if (kind == Kind.ANIME) label else when (this) {
    WatchStatus.PLANNED -> "Want to read"
    WatchStatus.WATCHING -> "Reading"
    WatchStatus.WATCHED -> "Read"
}

/** Which half of the app is showing. Chosen with the switch at the top and remembered between runs. */
object Section {
    private var app: Context? = null
    private val _kind = MutableStateFlow(Kind.ANIME)
    val kind: StateFlow<Kind> = _kind.asStateFlow()

    fun init(ctx: Context) {
        app = ctx.applicationContext
        val saved = ctx.getSharedPreferences("section", Context.MODE_PRIVATE).getString("kind", null)
        _kind.value = Kind.entries.firstOrNull { it.key == saved } ?: Kind.ANIME
    }

    fun set(kind: Kind) {
        _kind.value = kind
        app?.getSharedPreferences("section", Context.MODE_PRIVATE)?.edit()?.putString("kind", kind.key)?.apply()
    }
}

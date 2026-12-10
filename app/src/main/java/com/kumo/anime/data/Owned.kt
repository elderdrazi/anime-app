package com.kumo.anime.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What a copy you own comes on. Anime and manga each offer the ones that make sense for them. */
enum class Format(val key: String, val label: String) {
    VHS("vhs", "VHS"),
    DVD("dvd", "DVD"),
    BLU_RAY("bluray", "Blu-ray"),
    PRINT("print", "Print"),
    DIGITAL("digital", "Digital");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key }

        /** The choices offered for a show, or for a manga. */
        fun choicesFor(kind: Kind): List<Format> =
            if (kind == Kind.MANGA) listOf(PRINT, DIGITAL) else listOf(VHS, DVD, BLU_RAY, DIGITAL)
    }
}

/**
 * Something on your shelf: a show or manga you own a copy of, what it's on, and your own notes.
 * Separate from your watch list, since you can own what you haven't watched and watch what you don't own.
 */
data class Owned(
    /** The show's id, or the manga's when [kind] is manga. */
    val id: Int,
    val kind: Kind,
    val title: String,
    val cover: String?,
    /** In the order they're offered, never empty. */
    val formats: List<Format>,
    val note: String = "",
    val updatedAt: Long = 0,
) {
    /** "DVD · Blu-ray", for under a cover or beside the button. */
    val summary: String get() = formats.joinToString(" · ") { it.label }

    companion object {
        const val NOTE_MAX = 500

        /** The id a copy is saved under. Manga get an "m" in front, the same way list entries do. */
        fun docId(kind: Kind, id: Int) = if (kind == Kind.MANGA) "m$id" else id.toString()

        /** A note as it's saved: trimmed and no longer than [NOTE_MAX]. */
        fun cleanNote(raw: String) = raw.trim().take(NOTE_MAX)

        /** The formats that are real choices for [kind], each once, in the order they're offered. */
        fun cleanFormats(kind: Kind, picked: Collection<Format>): List<Format> =
            Format.choicesFor(kind).filter { it in picked }

        /** How a copy is written to the database. */
        fun fields(o: Owned): Map<String, Any?> = mapOf(
            "mediaId" to o.id, "kind" to o.kind.key, "title" to o.title, "cover" to o.cover,
            "formats" to o.formats.map { it.key }, "note" to o.note.ifEmpty { null }, "updatedAt" to o.updatedAt,
        )

        /**
         * Reads a saved copy back. Lenient about anything unexpected: an unknown format is skipped,
         * and a record with no id or no format left is treated as not there.
         */
        fun from(data: Map<String, Any?>): Owned? {
            val id = (data["mediaId"] as? Number)?.toInt() ?: return null
            val kind = Kind.entries.firstOrNull { it.key == data["kind"] } ?: Kind.ANIME
            val formats = cleanFormats(kind, (data["formats"] as? List<*>).orEmpty().mapNotNull { Format.of(it as? String) })
            if (formats.isEmpty()) return null
            return Owned(
                id = id, kind = kind,
                title = data["title"] as? String ?: "",
                cover = data["cover"] as? String,
                formats = formats,
                note = (data["note"] as? String).orEmpty(),
                updatedAt = (data["updatedAt"] as? Number)?.toLong() ?: 0,
            )
        }
    }
}

/**
 * Whether "Track what I own" is switched on. It's off until someone turns it on from the Profile
 * tab. The choice is kept on the phone; on a phone where no choice has been made yet (a new phone,
 * or after a reinstall) it comes on by itself if the account already has copies saved.
 */
object Ownership {
    private const val PREFS = "ownership"
    private const val ON = "on"
    private var app: Context? = null
    private val _choice = MutableStateFlow<Boolean?>(null)
    /** What was chosen on this phone, or null if nothing has been yet. */
    val choice: StateFlow<Boolean?> = _choice.asStateFlow()

    fun init(ctx: Context) {
        app = ctx.applicationContext
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _choice.value = if (prefs.contains(ON)) prefs.getBoolean(ON, false) else null
    }

    fun set(on: Boolean) {
        _choice.value = on
        app?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean(ON, on)?.apply()
    }

    /** On if chosen so; with no choice made, on only when there's already something saved. */
    fun isOn(choice: Boolean?, saved: Int) = choice ?: (saved > 0)
}

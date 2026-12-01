package com.kumo.anime.notify

import android.content.Context
import com.kumo.anime.Graph
import android.util.Log
import com.kumo.anime.data.AniList
import com.kumo.anime.data.Kind
import com.kumo.anime.data.WatchStatus
import com.kumo.anime.data.partLabel
import kotlinx.coroutines.withTimeoutOrNull

/**
 * New-episode alerts: when an episode airs for a show on your Watching or Watched list, your phone
 * says so. On by default; the switch is on the Profile tab.
 *
 * The background check asks AniList what has aired since it last looked and matches each episode
 * to its show, so a brand-new season of something you finished counts too. The time used is the
 * broadcast in Japan; a streaming service may carry the episode a little later.
 */
object Episodes {
    private const val TAG = "Episodes"
    private const val PREFS = "episodes"
    private const val KEY_ON = "on"
    private const val KEY_TO = "checkedTo"
    /** Don't ask AniList more often than this (in seconds), however often the background check runs. */
    private const val EVERY = 25 * 60L
    /** After a long gap (phone off, alerts switched back on), only look this far back. */
    private const val LOOK_BACK = 36 * 3600L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ON, true)

    fun setEnabled(ctx: Context, on: Boolean) {
        // Turning it on starts from now, so nothing that aired while it was off is announced late.
        prefs(ctx).edit().putBoolean(KEY_ON, on).putLong(KEY_TO, System.currentTimeMillis() / 1000).apply()
    }

    /** Looks for episodes aired since the last look and posts one notification per show. Throws if AniList can't be reached. */
    suspend fun check(ctx: Context) {
        if (!enabled(ctx)) return
        val prefs = prefs(ctx)
        val now = System.currentTimeMillis() / 1000
        val last = prefs.getLong(KEY_TO, 0)
        if (last == 0L) {
            // First run: start the clock rather than announcing the past day's episodes.
            prefs.edit().putLong(KEY_TO, now).apply()
            return
        }
        if (now - last < EVERY) return
        val social = Graph.social
        if (!social.enabled) return
        val lists = withTimeoutOrNull(20_000) { social.entriesNow() } ?: return
        val mine = lists.filter { it.kind == Kind.ANIME && it.status != WatchStatus.PLANNED }.associateBy { it.animeId }
        Log.i(TAG, "checking ${mine.size} shows for episodes since ${now - maxOf(last, now - LOOK_BACK)}s ago")
        if (mine.isNotEmpty()) {
            val aired = AniList.aired(maxOf(last, now - LOOK_BACK), now)
            if (aired.isNotEmpty()) {
                val showOf = AniList.rootsOf(aired.map { it.mediaId }.distinct())
                aired.groupBy { showOf[it.mediaId] ?: it.mediaId }.forEach { (showId, episodes) ->
                    val entry = mine[showId] ?: return@forEach
                    val latest = episodes.maxBy { it.at }
                    // Name the season when the episode belongs to a later one.
                    val show = AniList.cachedEntry(showId)
                    val part = AniList.cachedEntry(latest.mediaId)
                    val season = if (latest.mediaId != showId && show != null && part != null) partLabel(show, part) else null
                    val what = listOfNotNull(season, "Episode ${latest.episode}").joinToString(" · ")
                    Notifier.showEpisode(ctx, showId, entry.title, "$what is out")
                }
            }
        }
        prefs.edit().putLong(KEY_TO, now).apply()
    }
}

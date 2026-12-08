package com.kumo.anime.data

import java.text.Normalizer

// AniList's search only finds a title when every word typed is spelled the way AniList spells it.
// These helpers measure how close a misspelled search is to a real title, so the nearest ones can
// be offered instead of an empty page.

/** A title AniList knows, under each name it goes by. */
data class TitleRef(val id: Int, val names: List<String>)

/** How alike a search and a title must be, from 0 to 1, to count as the same thing misspelled. */
const val CLOSE_ENOUGH = 0.75

private val MARKS = Regex("\\p{M}+")
private val BREAKS = Regex("[^\\p{L}\\p{N}]+")

/** Words too common in titles to be worth looking up on their own. */
private val FILLER = setOf(
    "the", "and", "for", "from", "with", "that", "this", "you", "your", "season", "part", "movie", "film",
)

/** The words of a title, lower-cased, with accents and punctuation dropped. */
fun titleWords(text: String): List<String> =
    Normalizer.normalize(text.lowercase(), Normalizer.Form.NFKD).replace(MARKS, "").split(BREAKS).filter { it.isNotEmpty() }

/** The words of a search worth looking up one at a time, longest first. */
fun probeWords(search: String, count: Int = 3): List<String> =
    titleWords(search).filter { it.length >= 4 && it !in FILLER }.distinct().sortedByDescending { it.length }.take(count)

/** Edits needed to turn [a] into [b]: a letter added, dropped or changed, or two neighbours swapped. */
internal fun edits(a: String, b: String): Int {
    var before = IntArray(b.length + 1)
    var prev = IntArray(b.length + 1) { it }
    var cur = IntArray(b.length + 1)
    for (i in 1..a.length) {
        cur[0] = i
        for (j in 1..b.length) {
            val same = a[i - 1] == b[j - 1]
            var best = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (same) 0 else 1)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) best = minOf(best, before[j - 2] + 1)
            cur[j] = best
        }
        val spare = before
        before = prev
        prev = cur
        cur = spare
    }
    return prev[b.length]
}

/** 1 for the same word, falling towards 0 as more of it differs. Words of three letters or fewer must match exactly. */
private fun alike(a: String, b: String): Double {
    if (a == b) return 1.0
    if (minOf(a.length, b.length) <= 3) return 0.0
    return 1.0 - edits(a, b).toDouble() / maxOf(a.length, b.length)
}

/**
 * How well a search fits a title, from 0 to 1. Each word typed is paired with the title word
 * nearest to it, so part of a long title is enough and the order doesn't matter. The two are also
 * compared with their spaces closed up, which is what makes "dandadan" fit "Dan Da Dan".
 */
fun closeness(search: String, title: String): Double {
    val typed = titleWords(search)
    val words = titleWords(title)
    if (typed.isEmpty() || words.isEmpty()) return 0.0
    val whole = alike(typed.joinToString(""), words.joinToString(""))
    val byWord = typed.sumOf { t -> t.length * words.maxOf { alike(t, it) } } / typed.sumOf { it.length }
    return maxOf(whole, byWord)
}

/** The titles nearest to a search, nearest first. Ties keep the order they came in, which is by popularity. */
fun closestTitles(search: String, titles: Collection<TitleRef>, count: Int = 12): List<Int> =
    titles.distinctBy { it.id }
        .map { ref -> ref.id to (ref.names.maxOfOrNull { closeness(search, it) } ?: 0.0) }
        .filter { it.second >= CLOSE_ENOUGH }
        .sortedByDescending { it.second }
        .take(count)
        .map { it.first }

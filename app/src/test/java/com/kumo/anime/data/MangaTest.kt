package com.kumo.anime.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MangaTest {
    private fun row(status: String, progress: Int = 0, score: Int = 0, chapters: Int? = 100, at: Long = 50, adult: Boolean = false, repeat: Int = 0) =
        MangaRow(ListRow(7, status, progress, score, repeat, at, adult), "Series", "cover", chapters)

    private fun entry(status: WatchStatus, progress: Int, rating: Int? = null) =
        Entry(7, "Series", "cover", status, progress, 100, 1_000, whole = true, rating = rating, kind = Kind.MANGA)

    @Test fun `reading on AniList comes in as reading at the same chapter`() {
        val plan = planMangaImport(row("CURRENT", 42, 80), null)!!
        assertEquals(WatchStatus.WATCHING, plan.status)
        assertEquals(mapOf(7 to 42), plan.seen)
        assertEquals(80, plan.rating)
        assertEquals(50_000L, plan.updatedAt)
    }

    @Test fun `completed counts every chapter, and an ongoing series keeps the chapter reached`() {
        assertEquals(mapOf(7 to 100), planMangaImport(row("COMPLETED", 3), null)!!.seen)
        val ongoing = planMangaImport(row("CURRENT", 250, chapters = null), null)!!
        assertEquals(mapOf(7 to 250), ongoing.seen)
        assertEquals(WatchStatus.WATCHING, ongoing.status)
    }

    @Test fun `planning goes on want to read, dropped and adult are left out`() {
        assertEquals(WatchStatus.PLANNED, planMangaImport(row("PLANNING"), null)!!.status)
        assertNull(planMangaImport(row("DROPPED", 12), null))
        assertNull(planMangaImport(row("CURRENT", 12, adult = true), null))
    }

    @Test fun `chapters in Kumo are never set back and its rating is kept`() {
        assertNull(planMangaImport(row("CURRENT", 30, 95), entry(WatchStatus.WATCHING, 60, rating = 70)))
        val ahead = planMangaImport(row("CURRENT", 75, 95), entry(WatchStatus.WATCHING, 60, rating = 70))!!
        assertEquals(mapOf(7 to 75), ahead.seen)
        assertEquals(70, ahead.rating)
    }

    @Test fun `reaching the last chapter marks it read`() {
        assertEquals(WatchStatus.WATCHED, planMangaImport(row("CURRENT", 100), entry(WatchStatus.WATCHING, 99))!!.status)
    }

    @Test fun `each kind of series is named the way readers name it`() {
        fun manga(format: String, country: String) = Manga(
            1, "T", null, null, null, null, null, emptyList(), null, null, null, null, 2020, format, "RELEASING", country, null, null, false,
        )
        assertEquals("Manga", manga("MANGA", "JP").type)
        assertEquals("Manhwa", manga("MANGA", "KR").type)
        assertEquals("Manhua", manga("MANGA", "CN").type)
        assertEquals("Light novel", manga("NOVEL", "JP").type)
        assertEquals("Manhwa · 2020 · Ongoing", manga("MANGA", "KR").meta)
    }

    @Test fun `lists are named for reading in the manga half`() {
        assertEquals("Want to read", WatchStatus.PLANNED.label(Kind.MANGA))
        assertEquals("Reading", WatchStatus.WATCHING.label(Kind.MANGA))
        assertEquals("Watched", WatchStatus.WATCHED.label(Kind.ANIME))
    }

    @Test fun `manga adds to the level without touching the anime achievements`() {
        val manga = listOf(entry(WatchStatus.WATCHED, 100, rating = 90), entry(WatchStatus.PLANNED, 0))
        val stats = statsOf(emptyList(), emptyMap(), 0, 0, Tracked(), false, false, false, 2026, manga)
        val now = evaluate(stats, emptySet())
        assertEquals(100 * XP_PER_CHAPTER + XP_PER_MANGA + XP_PER_RATING, now.xp)
        assertEquals(emptySet<String>(), now.unlocked)
    }
}

package com.kumo.anime.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellingTest {
    private val titles = listOf(
        TitleRef(1, listOf("Attack on Titan", "Shingeki no Kyojin")),
        TitleRef(2, listOf("Death Note", "DEATH NOTE")),
        TitleRef(3, listOf("Naruto", "NARUTO")),
        TitleRef(4, listOf("Tokyo Ghoul", "Tokyo Ghoul")),
        TitleRef(5, listOf("Tokyo Revengers", "Tokyo Revengers")),
        TitleRef(6, listOf("Steins;Gate", "Steins;Gate")),
        TitleRef(7, listOf("Hunter x Hunter (2011)", "HUNTER×HUNTER (2011)")),
        TitleRef(8, listOf("Frieren: Beyond Journey’s End", "Sousou no Frieren")),
        TitleRef(9, listOf("DAN DA DAN", "Dandadan")),
        TitleRef(10, listOf("Neon Genesis Evangelion", "Shin Seiki Evangelion")),
        TitleRef(11, listOf("Death Parade", "Death Parade")),
        TitleRef(12, listOf("Mob Psycho 100", "Mob Psycho 100")),
    )

    private fun closest(search: String) = closestTitles(search, titles)

    @Test fun `a swapped, missing or wrong letter still finds the title`() {
        assertEquals(listOf(3), closest("naurto"))
        assertEquals(listOf(3), closest("narutoo"))
        assertEquals(listOf(2), closest("deth note"))
        assertEquals(listOf(6), closest("stiens gate"))
        assertEquals(listOf(8), closest("freiren"))
        assertEquals(listOf(10), closest("evangelian"))
        assertEquals(listOf(1), closest("atack on titan"))
        assertEquals(listOf(12), closest("mob physco 100"))
    }

    @Test fun `the romanised name counts as much as the English one`() {
        assertEquals(listOf(1), closest("shingeki no kyojn"))
        assertEquals(listOf(8), closest("sousou no freiren"))
    }

    @Test fun `words run together or split apart still match`() {
        assertEquals(listOf(7), closest("hunterxhunter"))
        assertEquals(9, closest("dan da dan").first())
        assertEquals(9, closest("dandadn").first())
    }

    @Test fun `one right word isn't enough when the other is nothing like the title`() {
        // "Tokyo Revengers" shares a word with "tokyo goul" but isn't what was meant.
        assertEquals(listOf(4), closest("tokyo goul"))
        assertEquals(listOf(2), closest("death nte"))
    }

    @Test fun `nonsense and short words match nothing`() {
        assertTrue(closest("xyzzyq").isEmpty())
        assertTrue(closest("zzz").isEmpty())
        assertTrue(closest("").isEmpty())
    }

    @Test fun `the nearest comes first and ties keep the order they came in`() {
        val seasons = listOf(TitleRef(21, listOf("Bleach")), TitleRef(22, listOf("Bleach: Thousand-Year Blood War")), TitleRef(23, listOf("Beach Boys")))
        assertEquals(listOf(21, 22), closestTitles("bleech", seasons))
        assertEquals(listOf(21), closestTitles("bleech", seasons, count = 1))
    }

    @Test fun `accents, case and punctuation are ignored`() {
        assertEquals(listOf("steins", "gate"), titleWords("Steins;Gate"))
        assertEquals(listOf("pokemon"), titleWords("Pokémon"))
        assertEquals(1.0, closeness("re zero", "Re:ZERO -Starting Life in Another World-"), 0.0)
    }

    @Test fun `only the longer, less common words are looked up on their own`() {
        assertEquals(listOf("kimetsu", "yiaba"), probeWords("kimetsu no yiaba"))
        assertEquals(listOf("goul"), probeWords("the goul"))
        assertTrue(probeWords("re no wa").isEmpty())
        assertEquals(3, probeWords("alpha bravo charlie delta echoes").size)
    }

    @Test fun `swapping two neighbouring letters is one edit`() {
        assertEquals(1, edits("naurto", "naruto"))
        assertEquals(1, edits("goul", "ghoul"))
        assertEquals(2, edits("bleech", "beach"))
        assertEquals(0, edits("same", "same"))
    }
}

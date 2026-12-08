package com.kumo.anime.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TriviaTest {
    private fun fact(id: Int, title: String, year: Int?, studio: String?, lead: String?, film: Boolean = false) =
        TriviaFact(id, title, year, listOfNotNull(studio), lead, null, film)

    private val shows = listOf(
        fact(1, "Parasyte", 2014, "MADHOUSE", "Shinichi Izumi"),
        fact(2, "Cowboy Bebop", 1998, "Sunrise", "Spike Spiegel"),
        fact(3, "Spirited Away", 2001, "Studio Ghibli", "Chihiro Ogino", film = true),
        fact(4, "Fire Force", 2019, "david production", "Shinra Kusakabe"),
        fact(5, "Blue Exorcist", 2011, "A-1 Pictures", "Rin Okumura"),
        fact(6, "Death Parade", 2015, "MADHOUSE", "Decim"),
        fact(7, "Frieren", 2023, "MADHOUSE", "Frieren"),
    )

    @Test fun `the same day always gives the same question`() {
        val a = buildQuestion(20261208, shows)
        assertNotNull(a)
        assertEquals(a, buildQuestion(20261208, shows.reversed()))
    }

    @Test fun `every question has four different choices and the right one among them`() {
        val asked = HashSet<String>()
        for (day in 20260101..20260131) {
            val q = buildQuestion(day, shows)!!
            assertEquals(4, q.options.size)
            assertEquals(4, q.options.toSet().size)
            assertTrue(q.answer in 0..3)
            assertEquals(day, q.day)
            asked += q.text.substringBefore(' ') + q.text.substringAfterLast(' ')
            val subject = shows.first { it.id == q.showId }
            when {
                q.text.startsWith("Which anime is") -> assertEquals(subject.title, q.options[q.answer])
                q.text.startsWith("Which studio") -> assertEquals(subject.studios.single(), q.options[q.answer])
                q.text.startsWith("What year") -> assertEquals(subject.year.toString(), q.options[q.answer])
                else -> {
                    assertEquals(subject.title, q.options[q.answer])
                    val years = q.options.map { title -> shows.first { it.title == title }.year!! }
                    assertEquals(years.min(), subject.year)
                }
            }
        }
        // A month of days asks more than one kind of question.
        assertTrue(asked.size > 3)
    }

    @Test fun `a character named in the title is never the question`() {
        for (day in 20260101..20260228) {
            val q = buildQuestion(day, shows)!!
            if (q.text.startsWith("Which anime is")) assertTrue(q.text, "Frieren" !in q.text)
        }
    }

    @Test fun `a show made by two studios is never asked about by studio, and years don't run into the future`() {
        val two = shows + TriviaFact(8, "Evangelion", 1995, listOf("GAINAX", "Tatsunoko"), "Shinji Ikari", null, false)
        for (day in 20260101..20260228) {
            val q = buildQuestion(day, two)!!
            if (q.text.startsWith("Which studio")) assertTrue(q.showId != 8)
            if (q.text.startsWith("What year")) assertTrue(q.options.all { it.toInt() <= 2026 })
        }
    }

    @Test fun `too few shows make no question`() {
        assertNull(buildQuestion(20261208, shows.take(3)))
        assertNull(buildQuestion(20261208, emptyList()))
    }

    @Test fun `right answers add to the score and a run`() {
        var s = TriviaScore().answered(20261207, 2, true)
        assertEquals(TriviaScore(20261207, 2, right = 1, played = 1, streak = 1, best = 1), s)
        s = s.answered(20261208, 0, true)
        assertEquals(2, s.right)
        assertEquals(2, s.streak)
        assertEquals(2, s.runOn(20261208))
        assertEquals(2, s.runOn(20261209))
        assertEquals(0, s.runOn(20261210))
    }

    @Test fun `a wrong answer or a missed day starts the run again but keeps the best`() {
        val two = TriviaScore().answered(20261207, 1, true).answered(20261208, 1, true)
        val wrong = two.answered(20261209, 3, false)
        assertEquals(2, wrong.right)
        assertEquals(3, wrong.played)
        assertEquals(0, wrong.streak)
        assertEquals(2, wrong.best)
        val afterGap = two.answered(20261211, 1, true)
        assertEquals(1, afterGap.streak)
        assertEquals(2, afterGap.best)
    }

    @Test fun `a day only counts once`() {
        val s = TriviaScore().answered(20261208, 1, false)
        assertEquals(s, s.answered(20261208, 2, true))
    }

    @Test fun `runs carry across the end of a month and a year`() {
        assertEquals(20261130, dayBefore(20261201))
        assertEquals(20251231, dayBefore(20260101))
        assertEquals(20240229, dayBefore(20240301))
        assertEquals(2, TriviaScore().answered(20261231, 0, true).answered(20270101, 0, true).streak)
    }
}

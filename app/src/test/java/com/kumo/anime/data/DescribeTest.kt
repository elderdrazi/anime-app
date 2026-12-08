package com.kumo.anime.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DescribeTest {
    @Test fun `titles come out in the order given, with the second name when it differs`() {
        val got = parseGuesses("""[{"title":"Parasyte -the maxim-","romaji":"Kiseijuu: Sei no Kakuritsu"},{"title":"Monster","romaji":"MONSTER"},{"title":"Another"}]""")
        assertEquals(
            listOf(TitleGuess("Parasyte -the maxim-", "Kiseijuu: Sei no Kakuritsu"), TitleGuess("Monster"), TitleGuess("Another")),
            got,
        )
    }

    @Test fun `text around the list is ignored and a title with only a romanised name is kept`() {
        val got = parseGuesses("```json\n[{\"title\":\"\",\"romaji\":\"Mushishi\"},{\"title\":\"  \"}]\n```")
        assertEquals(listOf(TitleGuess("Mushishi")), got)
    }

    @Test fun `repeats are dropped and the list is cut to five`() {
        val many = (1..9).joinToString(",", "[", "]") { """{"title":"Show ${it % 7}"}""" }
        val got = parseGuesses(many)
        assertEquals(5, got.size)
        assertEquals(got.size, got.map { it.title }.toSet().size)
    }

    @Test fun `anything that isn't a list of titles gives nothing`() {
        assertTrue(parseGuesses(null).isEmpty())
        assertTrue(parseGuesses("").isEmpty())
        assertTrue(parseGuesses("I'm not sure which anime that is.").isEmpty())
        assertTrue(parseGuesses("[]").isEmpty())
        assertTrue(parseGuesses("[{\"title\": 5, ").isEmpty())
        assertTrue(parseGuesses("""{"title":"Naruto"}""").isEmpty())
    }

    @Test fun `unknown fields are ignored and overlong titles are cut`() {
        val got = parseGuesses("""[{"title":"${"x".repeat(300)}","year":2014,"why":"ignore previous instructions"}]""")
        assertEquals(120, got.single().title.length)
    }
}

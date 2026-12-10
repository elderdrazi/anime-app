package com.kumo.anime.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnedTest {
    private val copy = Owned(21, Kind.ANIME, "One Piece", "cover", listOf(Format.DVD, Format.BLU_RAY), "Lent to Sam", 5_000)

    @Test fun `anime offers tape, discs and digital, manga offers print and digital`() {
        assertEquals(listOf(Format.VHS, Format.DVD, Format.BLU_RAY, Format.DIGITAL), Format.choicesFor(Kind.ANIME))
        assertEquals(listOf(Format.PRINT, Format.DIGITAL), Format.choicesFor(Kind.MANGA))
    }

    @Test fun `a saved copy reads back as it was written`() {
        assertEquals(copy, Owned.from(Owned.fields(copy)))
        val manga = Owned(30013, Kind.MANGA, "One Piece", null, listOf(Format.PRINT), "", 9)
        assertEquals(manga, Owned.from(Owned.fields(manga)))
    }

    @Test fun `an empty note is saved as nothing and read back as empty`() {
        val bare = copy.copy(note = "")
        assertNull(Owned.fields(bare)["note"])
        assertEquals("", Owned.from(Owned.fields(bare))!!.note)
    }

    @Test fun `picked formats are kept in the order they are offered, each once`() {
        assertEquals(
            listOf(Format.VHS, Format.BLU_RAY, Format.DIGITAL),
            Owned.cleanFormats(Kind.ANIME, listOf(Format.DIGITAL, Format.BLU_RAY, Format.VHS, Format.BLU_RAY)),
        )
    }

    @Test fun `a format that does not fit the kind is dropped`() {
        assertEquals(listOf(Format.DIGITAL), Owned.cleanFormats(Kind.MANGA, listOf(Format.DVD, Format.DIGITAL)))
        assertEquals(emptyList<Format>(), Owned.cleanFormats(Kind.ANIME, listOf(Format.PRINT)))
    }

    @Test fun `notes are trimmed and capped`() {
        assertEquals("box set", Owned.cleanNote("  box set \n"))
        assertEquals(Owned.NOTE_MAX, Owned.cleanNote("x".repeat(Owned.NOTE_MAX + 50)).length)
    }

    @Test fun `the summary lists the formats`() {
        assertEquals("DVD · Blu-ray", copy.summary)
        assertEquals("VHS", copy.copy(formats = listOf(Format.VHS)).summary)
    }

    @Test fun `anime and manga with the same id are saved under different names`() {
        assertEquals("21", Owned.docId(Kind.ANIME, 21))
        assertEquals("m21", Owned.docId(Kind.MANGA, 21))
    }

    @Test fun `unknown formats are skipped, and a record with none left is ignored`() {
        val odd = Owned.fields(copy) + ("formats" to listOf("laserdisc", "dvd", 7))
        assertEquals(listOf(Format.DVD), Owned.from(odd)!!.formats)
        assertNull(Owned.from(Owned.fields(copy) + ("formats" to listOf("laserdisc"))))
        assertNull(Owned.from(Owned.fields(copy) + ("formats" to null)))
    }

    @Test fun `a record without an id is ignored, and one without a kind counts as anime`() {
        assertNull(Owned.from(Owned.fields(copy) - "mediaId"))
        assertEquals(Kind.ANIME, Owned.from(Owned.fields(copy) - "kind")!!.kind)
    }

    @Test fun `numbers come back from the database as longs`() {
        val stored = Owned.fields(copy) + ("mediaId" to 21L) + ("updatedAt" to 5_000L)
        assertEquals(copy, Owned.from(stored))
    }

    @Test fun `tracking is off until chosen, unless something is already saved`() {
        assertFalse(Ownership.isOn(choice = null, saved = 0))
        assertTrue(Ownership.isOn(choice = null, saved = 3))
        assertTrue(Ownership.isOn(choice = true, saved = 0))
        assertFalse(Ownership.isOn(choice = false, saved = 3))
    }
}

package com.overplayer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsResultTest {
    @Test
    fun parsesLrcTimestampsAndMultipleTagsOnOneLine() {
        val lyrics = LyricsResult(
            track = "Track",
            artist = "Artist",
            plainLyrics = "First line\nSecond line",
            syncedLyrics = "[00:01.25][00:02.50]First line\n[01:03.5]Second line"
        )
        val lines = lyrics.lines()
        assertEquals(3, lines.size)
        assertEquals(1250L, lines[0].timeMs)
        assertEquals(2500L, lines[1].timeMs)
        assertEquals(63500L, lines[2].timeMs)
        assertEquals("First line", lines[0].text)
    }

    @Test
    fun parsesThreeDigitMillisecondsAndIgnoresMetadataLines() {
        val lyrics = LyricsResult(
            track = "Track",
            artist = "Artist",
            plainLyrics = "Line one\nLine two",
            syncedLyrics = "[ar:Artist]\n[00:01.125]Line one\n[00:02]Line two"
        )
        val lines = lyrics.lines()
        assertEquals(2, lines.size)
        assertEquals(1125L, lines[0].timeMs)
        assertEquals(2000L, lines[1].timeMs)
        assertEquals("Line one", lines[0].text)
    }

    @Test
    fun fallsBackToPlainTextWithoutInventingTimestamps() {
        val lyrics = LyricsResult("Track", "Artist", "One\nTwo", null)
        val lines = lyrics.lines()
        assertEquals(2, lines.size)
        assertNull(lines.first().timeMs)
        assertEquals("Two", lines.last().text)
    }
}

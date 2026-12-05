package com.overplayer.app

data class LyricLine(val timeMs: Long?, val text: String)
data class LyricsResult(
    val track: String,
    val artist: String,
    val plainLyrics: String,
    val syncedLyrics: String?,
    val source: String = "LRCLIB",
    val cached: Boolean = false
) {
    fun lines(): List<LyricLine> {
        val synced = syncedLyrics
        if (!synced.isNullOrBlank()) {
            val timestamp = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")
            val parsed = synced.lineSequence().flatMap { rawLine ->
                val matches = timestamp.findAll(rawLine).toList()
                if (matches.isEmpty()) emptySequence() else {
                    val text = rawLine.substring(matches.last().range.last + 1).trim()
                    matches.asSequence().map { match ->
                        val min = match.groupValues[1].toLongOrNull() ?: 0L
                        val sec = match.groupValues[2].toLongOrNull() ?: 0L
                        val fraction = match.groupValues[3]
                        val millis = when (fraction.length) { 1 -> (fraction.toLongOrNull() ?: 0L) * 100L; 2 -> (fraction.toLongOrNull() ?: 0L) * 10L; else -> fraction.toLongOrNull() ?: 0L }
                        LyricLine((min * 60L + sec) * 1000L + millis, text)
                    }
                }
            }.toList().sortedBy { it.timeMs }
            if (parsed.isNotEmpty()) return parsed
        }
        return plainLyrics.lines().map { LyricLine(null, it) }.filter { it.text.isNotBlank() }
    }
}

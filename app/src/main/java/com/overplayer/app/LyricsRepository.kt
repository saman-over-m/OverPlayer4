package com.overplayer.app

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import android.text.Html
import android.os.Build

/** Online-first lyrics lookup using LRCLIB; successful results are cached for offline use. */
class LyricsRepository(context: Context) {
    private val prefs = context.getSharedPreferences("overplayer_lyrics_cache", Context.MODE_PRIVATE)

    suspend fun find(track: String, artist: String, album: String, durationMs: Long): LyricsResult = withContext(Dispatchers.IO) {
        val key = "${track.trim().lowercase()}|${artist.trim().lowercase()}|${durationMs / 1000L}"
        val cacheKey = "lyrics_${digest(key)}"
        val relaxedCacheKey = "lyrics_${digest("${track.trim().lowercase()}|${artist.trim().lowercase()}")}"
        try {
            val query = "track_name=${Uri.encode(track)}&artist_name=${Uri.encode(artist)}" +
                (if (album.isNotBlank()) "&album_name=${Uri.encode(album)}" else "") +
                (if (durationMs > 0) "&duration=${durationMs / 1000L}" else "")
            val obj = try {
                JSONObject(request("https://lrclib.net/api/get?$query"))
            } catch (_: Exception) {
                val searchQuery = "track_name=${Uri.encode(track)}&artist_name=${Uri.encode(artist)}"
                val matches = JSONArray(request("https://lrclib.net/api/search?$searchQuery"))
                val candidates = (0 until matches.length()).mapNotNull { matches.optJSONObject(it) }
                    .filter { candidate ->
                        candidate.optString("plainLyrics").isNotBlank() || candidate.optString("syncedLyrics").isNotBlank()
                    }
                candidates.maxByOrNull { candidate ->
                    val candidateTrack = candidate.optString("trackName").trim()
                    val candidateArtist = candidate.optString("artistName").trim()
                    val candidateAlbum = candidate.optString("albumName").trim()
                    val candidateDuration = candidate.optDouble("duration", -1.0)
                    var score = 0
                    if (candidateTrack.equals(track.trim(), ignoreCase = true)) score += 5
                    if (candidateArtist.equals(artist.trim(), ignoreCase = true)) score += 5
                    if (album.isNotBlank() && candidateAlbum.equals(album.trim(), ignoreCase = true)) score += 2
                    if (durationMs > 0 && candidateDuration >= 0) {
                        val difference = kotlin.math.abs(candidateDuration - durationMs / 1000.0)
                        score += when {
                            difference <= 3.0 -> 3
                            difference <= 8.0 -> 1
                            difference >= 30.0 -> -3
                            else -> 0
                        }
                    }
                    score
                } ?: throw IllegalStateException("No lyrics were found for this song")
            }
            val plainFromApi = obj.optString("plainLyrics", "").trim().takeUnless { it.isBlank() || it == "null" }.orEmpty()
            val synced = obj.optString("syncedLyrics", "").trim().takeUnless { it.isBlank() || it == "null" }
            val plain = plainFromApi.ifBlank { synced?.replace(Regex("\\[\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?]"), "")?.trim().orEmpty() }
            if (plain.isBlank() && synced.isNullOrBlank()) throw IllegalStateException("No lyrics were returned for this track")
            val result = LyricsResult(
                obj.optString("trackName", track).takeUnless { it.isBlank() || it == "null" } ?: track,
                obj.optString("artistName", artist).takeUnless { it.isBlank() || it == "null" } ?: artist,
                plain, synced
            )
            val serialized = JSONObject().apply {
                put("track", result.track)
                put("artist", result.artist)
                put("plain", result.plainLyrics)
                put("synced", result.syncedLyrics ?: "")
            }.toString()
            prefs.edit().putString(cacheKey, serialized).putString(relaxedCacheKey, serialized).apply()
            result
        } catch (networkError: Exception) {
            val cachedRaw = prefs.getString(cacheKey, null) ?: prefs.getString(relaxedCacheKey, null)
            val cached = cachedRaw?.let { raw -> runCatching {
                val obj = JSONObject(raw)
                LyricsResult(
                    obj.optString("track", track),
                    obj.optString("artist", artist),
                    obj.optString("plain", ""),
                    obj.optString("synced", "").takeIf { it.isNotBlank() },
                    cached = true
                )
            }.getOrNull() }
            cached ?: throw networkError
        }
    }

    /** MyMemory is a best-effort free translation endpoint; it may throttle or be unreachable in some regions. */
    suspend fun translateToPersian(text: String): String = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext ""
        val cacheKey = "translation_${digest(text)}"
        val cached = prefs.getString(cacheKey, null)
        if (!cached.isNullOrBlank()) return@withContext cached
        val chunks = text.lines().chunked(5).map { it.joinToString("\n") }.flatMap { chunk ->
            if (chunk.length <= 450) listOf(chunk) else chunk.chunked(450)
        }
        val translatedAll = chunks.joinToString("\n") { chunk ->
            val response = request("https://api.mymemory.translated.net/get?q=${Uri.encode(chunk)}&langpair=en%7Cfa")
            val translationJson = JSONObject(response)
            if (translationJson.optInt("responseStatus", 200) != 200) throw IllegalStateException("Translation service is temporarily unavailable")
            val translated = translationJson.optJSONObject("responseData")?.optString("translatedText", "")?.trim().orEmpty()
            if (translated.isBlank()) throw IllegalStateException("Translation provider returned an empty result")
            if (Build.VERSION.SDK_INT >= 24) Html.fromHtml(translated, Html.FROM_HTML_MODE_LEGACY).toString() else Html.fromHtml(translated).toString()
        }
        prefs.edit().putString(cacheKey, translatedAll).apply()
        translatedAll
    }

    private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

    private fun request(address: String): String {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 18000
            setRequestProperty("User-Agent", "OverPlayer/1.0 (Android music player)")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("Lyrics/translation service returned HTTP $code")
            return body
        } finally { connection.disconnect() }
    }
}

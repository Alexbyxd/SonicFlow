package com.alexbyxd.sonicflow.data.lyrics.providers

import android.util.Log
import com.alexbyxd.sonicflow.data.lyrics.EmbeddedLyricsReader
import com.alexbyxd.sonicflow.data.lyrics.LyricsResult
import com.alexbyxd.sonicflow.data.lyrics.TrackMetadata

/**
 * Reads lyrics from local sources before any network provider is consulted:
 * a same-basename `.lrc` sidecar, then embedded ID3v2 (USLT/SYLT/TXXX) and
 * Vorbis comments (FLAC/OGG). Highest trust level since the lyrics come from
 * the file itself and work offline.
 */
class EmbeddedLyricsProvider : LyricsProvider {

    companion object {
        private const val TAG = "EmbeddedLyricsProvider"
    }

    override fun getName(): String = "EmbeddedID3"

    override fun getPriority(): Int = 0 // Absolute highest priority — local file, no network needed

    override fun search(track: TrackMetadata): LyricsResult? {
        if (track.filePath.isEmpty()) return null
        return try {
            val found = EmbeddedLyricsReader.read(track.filePath) ?: return null
            val result = EmbeddedLyricsReader.toLyricsResult(found, track)
            Log.d(
                TAG,
                "Found local lyrics for ${track.cleanedTitle} via ${found.source} " +
                    "(synced=${result.isSynced}, wordByWord=${result.isWordByWord})"
            )
            result
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading local lyrics from ${track.filePath}: ${e.message}")
            null
        }
    }
}

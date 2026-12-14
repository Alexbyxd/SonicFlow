package com.alexbyxd.sonicflow.data.lyrics

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Lyrics found inside the audio file itself or in a same-basename `.lrc`
 * sidecar. [source] names the exact container/tag that produced [text] (for
 * logs and provider attribution); [isSynced] is true only when [text] carries
 * real timestamps according to [LrcParser].
 */
data class EmbeddedLyrics(
    val text: String,
    val source: String,
    val isSynced: Boolean
)

/**
 * Pure-Kotlin local lyrics reader (no Android framework types), so it runs on
 * the JVM in unit tests and on a background thread on device.
 *
 * Supported sources, in order:
 *  1. Same-basename `.lrc` sidecar next to the audio file.
 *  2. ID3v2.2/2.3/2.4 tags in MP3 files: `SYLT` (timestamps → LRC),
 *     `USLT` (unsynced, or LRC text inside it), `TXXX` descriptions
 *     `LYRICS` / `UNSYNCEDLYRICS` / `SYNCEDLYRICS` / `LRC`.
 *  3. Vorbis comments in FLAC and OGG (Vorbis packet and OpusTags):
 *     `SYNCEDLYRICS`, `LRC`, `LYRICS`, `UNSYNCEDLYRICS`.
 *
 * Any other container or a malformed/truncated tag is a clean `null`.
 */
object EmbeddedLyricsReader {

    private const val MAX_TAG_BYTES = 16 * 1024 * 1024
    private const val MAX_SIDECAR_BYTES = 1 * 1024 * 1024
    private const val MAX_OGG_BYTES = 256 * 1024
    private const val MAX_VORBIS_COMMENTS = 100_000

    private val ISO_8859_1: Charset = StandardCharsets.ISO_8859_1
    private val UTF_8: Charset = StandardCharsets.UTF_8
    private val UTF_16: Charset = StandardCharsets.UTF_16
    private val UTF_16BE: Charset = StandardCharsets.UTF_16BE
    private val UTF_16LE: Charset = StandardCharsets.UTF_16LE

    private val VORBIS_LYRIC_KEYS = listOf(
        "SYNCEDLYRICS",
        "LRC",
        "LYRICS",
        "UNSYNCEDLYRICS"
    )

    private val TXXX_LYRIC_DESCRIPTIONS = setOf(
        "LYRICS",
        "UNSYNCEDLYRICS",
        "SYNCEDLYRICS",
        "LRC"
    )

    /** Reads the local lyrics for [filePath] (sidecar first, then tags). */
    @JvmStatic
    fun read(filePath: String): EmbeddedLyrics? {
        if (filePath.isBlank()) return null
        return read(File(filePath))
    }

    /** Reads the local lyrics for [file] (sidecar first, then tags). */
    @JvmStatic
    fun read(file: File): EmbeddedLyrics? {
        if (!file.isFile) return null
        readSidecar(file)?.let { return it }
        return runCatching { readEmbeddedFromFile(file) }.getOrNull()
    }

    /**
     * Same-basename `.lrc` next to [audioFile]. Matching is case-insensitive so
     * `Song.MP3` + `Song.lrc` works on case-sensitive filesystems.
     */
    @JvmStatic
    fun readSidecar(audioFile: File): EmbeddedLyrics? {
        return runCatching {
            val parent = audioFile.parentFile ?: return@runCatching null
            val baseName = audioFile.nameWithoutExtension
            if (baseName.isBlank()) return@runCatching null

            val direct = File(parent, "$baseName.lrc")
            val candidates = if (direct.isFile) {
                listOf(direct)
            } else {
                parent.listFiles()?.asSequence()
                    ?.filter { candidate ->
                        candidate.isFile &&
                            candidate.extension.equals("lrc", ignoreCase = true) &&
                            candidate.nameWithoutExtension.equals(baseName, ignoreCase = true)
                    }
                    ?.toList()
                    .orEmpty()
            }

            for (candidate in candidates) {
                if (candidate.length() > MAX_SIDECAR_BYTES) continue
                val text = cleanText(candidate.readText(UTF_8))
                if (text.isBlank()) continue
                val parsed = LrcParser.parseResult(text)
                if (parsed.isEmpty) continue
                return@runCatching EmbeddedLyrics(
                    text = text,
                    source = "SidecarLRC",
                    isSynced = parsed.isSynced
                )
            }
            null
        }.getOrNull()
    }

    /** Parses ID3v2 / FLAC / OGG bytes into local lyrics, or null. Never throws. */
    @JvmStatic
    fun parse(bytes: ByteArray): EmbeddedLyrics? {
        if (bytes.isEmpty()) return null
        return runCatching {
            when {
                startsWith(bytes, 0, "ID3") -> parseId3v2(bytes)
                startsWith(bytes, 0, "fLaC") -> parseFlac(bytes)
                startsWith(bytes, 0, "OggS") -> parseOgg(bytes)
                else -> null
            }
        }.getOrNull()
    }

    /** Converts local lyrics into the provider [LyricsResult] shape. */
    @JvmStatic
    fun toLyricsResult(
        found: EmbeddedLyrics,
        track: TrackMetadata,
        confidence: Float = 0.98f
    ): LyricsResult {
        val parsed = LrcParser.parseResult(found.text)
        val providerName = if (found.source.startsWith("Sidecar", ignoreCase = true)) {
            "LocalLrc"
        } else {
            "EmbeddedID3"
        }
        val result = LyricsResult(
            providerName = providerName,
            confidence = confidence,
            matchedTitle = track.cleanedTitle,
            matchedArtist = track.cleanedArtist,
            matchedDuration = track.durationMs / 1000f
        )
        if (parsed.isSynced) {
            result.syncedLyrics = found.text
            result.isSynced = true
            result.isWordByWord = parsed.isWordByWord
        } else {
            result.plainLyrics = found.text
            result.isSynced = false
        }
        return result
    }

    // ---------- File reading ----------

    private fun readEmbeddedFromFile(file: File): EmbeddedLyrics? {
        RandomAccessFile(file, "r").use { raf ->
            val head = ByteArray(10)
            val headRead = readUpTo(raf, head)
            if (headRead < 4) return null

            if (startsWith(head, 0, "ID3")) {
                if (headRead < 10) return null
                val tagSize = synchsafeAt(head, 6)
                if (tagSize <= 0) return null
                val total = (10L + tagSize).coerceAtMost(MAX_TAG_BYTES.toLong()).toInt()
                val bytes = ByteArray(total)
                raf.seek(0)
                val read = readUpTo(raf, bytes)
                return parseId3v2(bytes.copyOf(read))
            }

            if (startsWith(head, 0, "fLaC")) {
                raf.seek(4)
                return readFlacVorbisFromRaf(raf)
            }

            if (startsWith(head, 0, "OggS")) {
                val length = file.length().coerceAtMost(MAX_OGG_BYTES.toLong()).toInt()
                val bytes = ByteArray(length)
                raf.seek(0)
                val read = readUpTo(raf, bytes)
                return parseOgg(bytes.copyOf(read))
            }
            return null
        }
    }

    private fun readUpTo(raf: RandomAccessFile, target: ByteArray): Int {
        var total = 0
        while (total < target.size) {
            val read = raf.read(target, total, target.size - total)
            if (read <= 0) break
            total += read
        }
        return total
    }

    private fun readFlacVorbisFromRaf(raf: RandomAccessFile): EmbeddedLyrics? {
        val header = ByteArray(4)
        var blocks = 0
        while (blocks < 64 && raf.read(header) == 4) {
            val first = header[0].toInt() and 0xff
            val isLast = first and 0x80 != 0
            val type = first and 0x7f
            val size = ((header[1].toInt() and 0xff) shl 16) or
                ((header[2].toInt() and 0xff) shl 8) or
                (header[3].toInt() and 0xff)

            if (type == 4) {
                if (size < 0 || size > MAX_TAG_BYTES) return null
                val block = ByteArray(size)
                val read = readUpTo(raf, block)
                return parseVorbisCommentBlock(block, 0, read)
            }

            val next = raf.filePointer + size.toLong()
            if (next > raf.length()) return null
            raf.seek(next)
            if (isLast) return null
            blocks++
        }
        return null
    }

    // ---------- ID3v2 ----------

    private data class LyricCandidate(
        val text: String,
        val source: String,
        val forceSynced: Boolean = false
    )

    private fun parseId3v2(bytes: ByteArray): EmbeddedLyrics? {
        if (bytes.size < 10 || !startsWith(bytes, 0, "ID3")) return null
        val major = bytes[3].toInt() and 0xff
        if (major !in 2..4) return null
        val headerFlags = bytes[5].toInt() and 0xff
        val tagUnsync = headerFlags and 0x80 != 0
        val hasExtendedHeader = headerFlags and 0x40 != 0
        val tagSize = synchsafeAt(bytes, 6)
        if (tagSize <= 0) return null

        val bodyEnd = minOf(bytes.size, 10 + tagSize)
        var offset = 10
        if (offset >= bodyEnd) return null

        if (hasExtendedHeader) {
            if (offset + 4 > bodyEnd) return null
            offset = if (major == 4) {
                val extSize = synchsafeAt(bytes, offset)
                if (extSize < 4) return null
                offset + extSize
            } else {
                val extSize = be32At(bytes, offset)
                if (extSize < 0) return null
                offset + 4 + extSize
            }
            if (offset !in 0..bodyEnd) return null
        }

        val candidates = mutableListOf<LyricCandidate>()
        while (offset < bodyEnd) {
            if (bytes[offset] == 0.toByte()) break // padding
            val idLen = if (major == 2) 3 else 4
            val frameHeaderLen = if (major == 2) 6 else 10
            if (offset + frameHeaderLen > bodyEnd) break

            val frameId = String(bytes, offset, idLen, ISO_8859_1)
            if (!frameId.all { it in 'A'..'Z' || it in '0'..'9' }) break

            val size = when (major) {
                2 -> ((bytes[offset + 3].toInt() and 0xff) shl 16) or
                    ((bytes[offset + 4].toInt() and 0xff) shl 8) or
                    (bytes[offset + 5].toInt() and 0xff)
                3 -> be32At(bytes, offset + 4)
                else -> synchsafeAt(bytes, offset + 4)
            }
            val dataStart = offset + frameHeaderLen
            val dataEnd = dataStart + size
            if (size <= 0 || dataEnd > bodyEnd || dataEnd < dataStart) break

            val normalizedId = when (frameId.uppercase(Locale.ROOT)) {
                "ULT" -> "USLT"
                "SLT" -> "SYLT"
                "TXX" -> "TXXX"
                else -> frameId.uppercase(Locale.ROOT)
            }

            var payloadStart = dataStart
            var frameUnsync = tagUnsync
            var skipFrame = false
            if (major >= 3) {
                val formatFlags = bytes[offset + 9].toInt() and 0xff
                if (major == 3) {
                    if (formatFlags and 0x80 != 0 || formatFlags and 0x40 != 0) skipFrame = true
                    if (formatFlags and 0x20 != 0) payloadStart += 1
                } else {
                    if (formatFlags and 0x08 != 0 || formatFlags and 0x04 != 0) skipFrame = true
                    if (formatFlags and 0x40 != 0) payloadStart += 1
                    if (formatFlags and 0x02 != 0) frameUnsync = true
                    if (formatFlags and 0x01 != 0) payloadStart += 4
                }
            }
            if (!skipFrame && payloadStart in dataStart..dataEnd) {
                var frameBytes = bytes.copyOfRange(payloadStart, dataEnd)
                if (frameUnsync) frameBytes = deUnsync(frameBytes)

                when (normalizedId) {
                    "USLT" -> parseUslt(frameBytes)?.let {
                        candidates.add(LyricCandidate(it, if (major == 2) "ID3:ULT" else "ID3:USLT"))
                    }
                    "SYLT" -> parseSylt(frameBytes)?.let {
                        candidates.add(LyricCandidate(it, "ID3:SYLT", forceSynced = true))
                    }
                    "TXXX" -> parseTxxx(frameBytes)?.let { (description, value) ->
                        candidates.add(LyricCandidate(value, "ID3:TXXX:$description"))
                    }
                }
            }
            offset = dataEnd
        }
        return chooseCandidate(candidates)
    }

    private fun parseUslt(data: ByteArray): String? {
        if (data.size < 4) return null
        val encoding = data[0].toInt() and 0xff
        // bytes 1..3 are the ISO-639-2 language code
        val (_, afterDescriptor) = readTerminatedString(data, 4, data.size, encoding)
        val text = cleanText(decodeId3String(data, afterDescriptor, data.size, encoding))
        return text.takeIf { it.isNotBlank() }
    }

    private fun parseSylt(data: ByteArray): String? {
        if (data.size < 6) return null
        val encoding = data[0].toInt() and 0xff
        val timeFormat = data[4].toInt() and 0xff
        if (timeFormat != 2) return null // 1 = MPEG frames, cannot map without stream timing
        val (_, afterDescriptor) = readTerminatedString(data, 6, data.size, encoding)

        val entries = mutableListOf<Pair<Long, String>>()
        var cursor = afterDescriptor
        while (cursor < data.size) {
            val (text, afterText) = readTerminatedString(data, cursor, data.size, encoding)
            if (afterText + 4 > data.size) break
            val timestamp = be32At(data, afterText).toLong() and 0xffffffffL
            cursor = afterText + 4
            val cleaned = cleanText(text).replace('\n', ' ').replace('\r', ' ')
            if (cleaned.isNotBlank()) entries.add(timestamp to cleaned)
        }
        if (entries.isEmpty()) return null

        return entries.sortedBy { it.first }.joinToString("\n") { (timestamp, text) ->
            val minutes = timestamp / 60_000L
            val seconds = (timestamp % 60_000L) / 1000L
            val millis = timestamp % 1000L
            String.format(Locale.US, "[%02d:%02d.%03d]%s", minutes, seconds, millis, text)
        }.takeIf { it.isNotBlank() }
    }

    private fun parseTxxx(data: ByteArray): Pair<String, String>? {
        if (data.isEmpty()) return null
        val encoding = data[0].toInt() and 0xff
        val (rawDescription, afterDescription) = readTerminatedString(data, 1, data.size, encoding)
        val description = cleanText(rawDescription).uppercase(Locale.ROOT)
        if (description !in TXXX_LYRIC_DESCRIPTIONS) return null
        val value = cleanText(decodeId3String(data, afterDescription, data.size, encoding))
        if (value.isBlank()) return null
        return description to value
    }

    private fun decodeId3String(data: ByteArray, start: Int, end: Int, encoding: Int): String {
        if (start >= end) return ""
        val length = end - start
        val charset = when (encoding) {
            0 -> ISO_8859_1
            1 -> {
                if (length >= 2 && data[start] == 0xFE.toByte() && data[start + 1] == 0xFF.toByte()) {
                    UTF_16BE
                } else if (length >= 2 && data[start] == 0xFF.toByte() && data[start + 1] == 0xFE.toByte()) {
                    UTF_16LE
                } else {
                    UTF_16
                }
            }
            2 -> UTF_16BE
            3 -> UTF_8
            else -> UTF_8
        }
        return runCatching {
            String(data, start, length, charset).removePrefix("\uFEFF").removeSuffix("\uFEFF")
        }.getOrDefault("")
    }

    private fun readTerminatedString(
        data: ByteArray,
        start: Int,
        end: Int,
        encoding: Int
    ): Pair<String, Int> {
        if (start >= end) return "" to end
        val isUtf16 = encoding == 1 || encoding == 2
        if (isUtf16) {
            var i = start
            while (i + 1 < end) {
                if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) {
                    return decodeId3String(data, start, i, encoding) to (i + 2).coerceAtMost(end)
                }
                i += 2
            }
            return decodeId3String(data, start, end, encoding) to end
        }
        var i = start
        while (i < end) {
            if (data[i] == 0.toByte()) {
                return decodeId3String(data, start, i, encoding) to (i + 1).coerceAtMost(end)
            }
            i++
        }
        return decodeId3String(data, start, end, encoding) to end
    }

    private fun deUnsync(data: ByteArray): ByteArray {
        if (data.isEmpty()) return data
        val out = ByteArrayOutputStream(data.size)
        var i = 0
        while (i < data.size) {
            val b = data[i]
            out.write(b.toInt())
            if (b == 0xFF.toByte() && i + 1 < data.size && data[i + 1] == 0x00.toByte()) {
                i += 2
            } else {
                i++
            }
        }
        return out.toByteArray()
    }

    // ---------- FLAC / Vorbis comments ----------

    private fun parseFlac(bytes: ByteArray): EmbeddedLyrics? {
        if (bytes.size < 8 || !startsWith(bytes, 0, "fLaC")) return null
        var pos = 4
        var blocks = 0
        while (pos + 4 <= bytes.size && blocks < 64) {
            val first = bytes[pos].toInt() and 0xff
            val isLast = first and 0x80 != 0
            val type = first and 0x7f
            val size = ((bytes[pos + 1].toInt() and 0xff) shl 16) or
                ((bytes[pos + 2].toInt() and 0xff) shl 8) or
                (bytes[pos + 3].toInt() and 0xff)
            pos += 4
            val blockEnd = pos + size
            if (type == 4) {
                if (pos > bytes.size) return null
                return parseVorbisCommentBlock(bytes, pos, minOf(bytes.size, blockEnd))
            }
            if (blockEnd > bytes.size || blockEnd < pos) break
            pos = blockEnd
            if (isLast) break
            blocks++
        }
        return null
    }

    private fun parseOgg(bytes: ByteArray): EmbeddedLyrics? {
        var pos = 0
        var pages = 0
        var packetCount = 0
        val packet = ByteArrayOutputStream()
        while (pos + 27 <= bytes.size && pages < 64) {
            if (!startsWith(bytes, pos, "OggS")) return null
            val segmentCount = bytes[pos + 26].toInt() and 0xff
            val segmentTableStart = pos + 27
            val bodyStart = segmentTableStart + segmentCount
            if (bodyStart > bytes.size) break

            var bodySize = 0
            for (i in 0 until segmentCount) {
                bodySize += bytes[segmentTableStart + i].toInt() and 0xff
            }
            val bodyEnd = bodyStart + bodySize
            if (bodyEnd > bytes.size || bodyEnd < bodyStart) break

            var cursor = bodyStart
            for (i in 0 until segmentCount) {
                val segmentLength = bytes[segmentTableStart + i].toInt() and 0xff
                if (cursor + segmentLength > bodyEnd) break
                packet.write(bytes, cursor, segmentLength)
                cursor += segmentLength
                if (segmentLength < 255) {
                    val complete = packet.toByteArray()
                    packet.reset()
                    packetCount++
                    val found = parseOggCommentPacket(complete)
                    if (found != null) return found
                    if (packetCount >= 4) return null
                }
            }
            pos = bodyEnd
            pages++
        }
        return null
    }

    private fun parseOggCommentPacket(packet: ByteArray): EmbeddedLyrics? {
        if (packet.size > 7 && packet[0] == 0x03.toByte() && startsWith(packet, 1, "vorbis")) {
            return parseVorbisCommentBlock(packet, 7, packet.size)
        }
        if (packet.size > 8 && startsWith(packet, 0, "OpusTags")) {
            return parseVorbisCommentBlock(packet, 8, packet.size)
        }
        return null
    }

    private fun parseVorbisCommentBlock(bytes: ByteArray, start: Int, end: Int): EmbeddedLyrics? {
        if (start < 0 || end > bytes.size || start + 8 > end) return null
        var pos = start
        val vendorLength = le32At(bytes, pos)
        pos += 4
        if (vendorLength < 0 || pos + vendorLength > end) return null
        pos += vendorLength
        if (pos + 4 > end) return null
        val count = le32At(bytes, pos)
        pos += 4
        if (count < 0 || count > MAX_VORBIS_COMMENTS) return null

        val comments = mutableListOf<Pair<String, String>>()
        for (i in 0 until count) {
            if (pos + 4 > end) break
            val length = le32At(bytes, pos)
            pos += 4
            if (length < 0 || pos + length > end || length > MAX_TAG_BYTES) break
            val line = String(bytes, pos, length, UTF_8)
            pos += length
            val equals = line.indexOf('=')
            if (equals > 0) {
                val key = line.substring(0, equals).trim().uppercase(Locale.ROOT)
                if (key in VORBIS_LYRIC_KEYS) {
                    comments.add(key to line.substring(equals + 1))
                }
            }
        }

        val ordered = VORBIS_LYRIC_KEYS.flatMap { key ->
            comments.filter { it.first == key }
                .mapNotNull { (k, value) ->
                    val cleaned = cleanText(value)
                    if (cleaned.isBlank()) null else k to cleaned
                }
        }
        if (ordered.isEmpty()) return null

        val synced = ordered.firstOrNull { LrcParser.parseResult(it.second).isSynced }
        val chosen = synced ?: ordered.first()
        val isSynced = chosen === synced || LrcParser.parseResult(chosen.second).isSynced
        return EmbeddedLyrics(
            text = chosen.second,
            source = "VORBIS:${chosen.first}",
            isSynced = isSynced
        )
    }

    // ---------- Shared helpers ----------

    private fun chooseCandidate(candidates: List<LyricCandidate>): EmbeddedLyrics? {
        val cleaned = candidates.mapNotNull { candidate ->
            val text = cleanText(candidate.text)
            if (text.isBlank()) null else candidate.copy(text = text)
        }
        if (cleaned.isEmpty()) return null
        val synced = cleaned.firstOrNull {
            it.forceSynced || LrcParser.parseResult(it.text).isSynced
        }
        val chosen = synced ?: cleaned.first()
        val isSynced = synced != null || LrcParser.parseResult(chosen.text).isSynced
        return EmbeddedLyrics(
            text = chosen.text,
            source = chosen.source,
            isSynced = isSynced
        )
    }

    /** Removes leftover NUL padding and surrounding whitespace without touching inner lines. */
    private fun cleanText(raw: String): String =
        raw.replace("\u0000", "").trim()

    private fun startsWith(bytes: ByteArray, offset: Int, text: String): Boolean {
        if (offset < 0 || offset + text.length > bytes.size) return false
        for (i in text.indices) {
            if (bytes[offset + i] != text[i].code.toByte()) return false
        }
        return true
    }

    private fun synchsafeAt(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 4 > bytes.size) return 0
        return ((bytes[offset].toInt() and 0x7f) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7f) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7f) shl 7) or
            (bytes[offset + 3].toInt() and 0x7f)
    }

    private fun be32At(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 4 > bytes.size) return 0
        return ((bytes[offset].toInt() and 0xff) shl 24) or
            ((bytes[offset + 1].toInt() and 0xff) shl 16) or
            ((bytes[offset + 2].toInt() and 0xff) shl 8) or
            (bytes[offset + 3].toInt() and 0xff)
    }

    private fun le32At(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 4 > bytes.size) return -1
        return (bytes[offset].toInt() and 0xff) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8) or
            ((bytes[offset + 2].toInt() and 0xff) shl 16) or
            ((bytes[offset + 3].toInt() and 0xff) shl 24)
    }
}

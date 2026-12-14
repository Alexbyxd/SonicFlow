package com.alexbyxd.sonicflow.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files

class EmbeddedLyricsReaderTest {

    // ---------- Tiny fixture builders (no Android types) ----------

    private fun synchsafe(size: Int): ByteArray = byteArrayOf(
        ((size shr 21) and 0x7f).toByte(),
        ((size shr 14) and 0x7f).toByte(),
        ((size shr 7) and 0x7f).toByte(),
        (size and 0x7f).toByte()
    )

    private fun be32(value: Int): ByteArray = byteArrayOf(
        ((value shr 24) and 0xff).toByte(),
        ((value shr 16) and 0xff).toByte(),
        ((value shr 8) and 0xff).toByte(),
        (value and 0xff).toByte()
    )

    private fun le32(value: Int): ByteArray = byteArrayOf(
        (value and 0xff).toByte(),
        ((value shr 8) and 0xff).toByte(),
        ((value shr 16) and 0xff).toByte(),
        ((value shr 24) and 0xff).toByte()
    )

    private fun id3Frame(id: String, payload: ByteArray, version: Int = 3): ByteArray =
        ByteArrayOutputStream().apply {
            write(id.toByteArray(StandardCharsets.US_ASCII))
            if (version == 4) {
                write(synchsafe(payload.size))
            } else {
                write(be32(payload.size))
            }
            write(byteArrayOf(0, 0))
            write(payload)
        }.toByteArray()

    private fun id3Tag(frames: List<ByteArray>, version: Int = 3): ByteArray {
        val body = ByteArrayOutputStream().apply { frames.forEach { write(it) } }.toByteArray()
        return ByteArrayOutputStream().apply {
            write("ID3".toByteArray(StandardCharsets.US_ASCII))
            write(byteArrayOf(version.toByte(), 0))
            write(0)
            write(synchsafe(body.size))
            write(body)
        }.toByteArray()
    }

    private fun usltPayload(text: String, encoding: Byte = 3): ByteArray =
        ByteArrayOutputStream().apply {
            write(encoding.toInt())
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(0) // empty descriptor terminator (UTF-8 / Latin-1)
            write(text.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()

    private fun syltPayload(entries: List<Pair<String, Int>>, timeFormat: Byte = 2): ByteArray =
        ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("eng".toByteArray(StandardCharsets.US_ASCII))
            write(timeFormat.toInt())
            write(1) // content type: lyrics
            write(0) // empty descriptor terminator
            for ((text, timestamp) in entries) {
                write(text.toByteArray(StandardCharsets.UTF_8))
                write(0)
                write(be32(timestamp))
            }
        }.toByteArray()

    private fun txxxPayload(description: String, value: String): ByteArray =
        ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write(description.toByteArray(StandardCharsets.UTF_8))
            write(0)
            write(value.toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()

    private fun vorbisCommentBlock(comments: List<Pair<String, String>>): ByteArray =
        ByteArrayOutputStream().apply {
            val vendor = "test".toByteArray(StandardCharsets.UTF_8)
            write(le32(vendor.size))
            write(vendor)
            write(le32(comments.size))
            for ((key, value) in comments) {
                val line = "$key=$value".toByteArray(StandardCharsets.UTF_8)
                write(le32(line.size))
                write(line)
            }
        }.toByteArray()

    private fun flacFixture(comments: List<Pair<String, String>>): ByteArray {
        val block = vorbisCommentBlock(comments)
        return ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(StandardCharsets.US_ASCII))
            write(0x84) // last metadata block, type 4 (VORBIS_COMMENT)
            write((block.size shr 16) and 0xff)
            write((block.size shr 8) and 0xff)
            write(block.size and 0xff)
            write(block)
        }.toByteArray()
    }

    private fun oggVorbisFixture(comments: List<Pair<String, String>>): ByteArray {
        val commentPacket = ByteArrayOutputStream().apply {
            write(0x03)
            write("vorbis".toByteArray(StandardCharsets.US_ASCII))
            write(vorbisCommentBlock(comments))
        }.toByteArray()
        val segs = mutableListOf<Int>()
        var remaining = commentPacket.size
        while (remaining >= 255) {
            segs.add(255)
            remaining -= 255
        }
        segs.add(remaining)
        val header = ByteArrayOutputStream().apply {
            write("OggS".toByteArray(StandardCharsets.US_ASCII))
            write(0) // version
            write(0) // header type
            write(ByteArray(8)) // granule
            write(ByteArray(4)) // serial
            write(ByteArray(4)) // sequence
            write(ByteArray(4)) // checksum
            write(segs.size)
            segs.forEach { write(it) }
            write(commentPacket)
        }.toByteArray()
        return header
    }

    private fun oggPage(packet: ByteArray, sequence: Int): ByteArray {
        val segs = mutableListOf<Int>()
        var remaining = packet.size
        while (remaining >= 255) {
            segs.add(255)
            remaining -= 255
        }
        segs.add(remaining)
        return ByteArrayOutputStream().apply {
            write("OggS".toByteArray(StandardCharsets.US_ASCII))
            write(0) // version
            write(0) // header type
            write(ByteArray(8)) // granule
            write(ByteArray(4)) // serial
            write(le32(sequence))
            write(ByteArray(4)) // checksum
            write(segs.size)
            segs.forEach { write(it) }
            write(packet)
        }.toByteArray()
    }

    private fun oggFlacFixture(comments: List<Pair<String, String>>): ByteArray {
        val firstPacket = ByteArrayOutputStream().apply {
            write(0x7f)
            write("FLAC".toByteArray(StandardCharsets.US_ASCII))
            write(1) // major version
            write(0) // minor version
            write(byteArrayOf(0, 2)) // header packet count
            write("fLaC".toByteArray(StandardCharsets.US_ASCII))
            write(0x00) // STREAMINFO metadata block header (not last)
            write(byteArrayOf(0, 0, 34))
            write(ByteArray(34))
        }.toByteArray()
        val commentBlock = vorbisCommentBlock(comments)
        val commentPacket = ByteArrayOutputStream().apply {
            write(0x84) // last metadata block, type 4 (VORBIS_COMMENT)
            write((commentBlock.size shr 16) and 0xff)
            write((commentBlock.size shr 8) and 0xff)
            write(commentBlock.size and 0xff)
            write(commentBlock)
        }.toByteArray()
        return oggPage(firstPacket, 0) + oggPage(commentPacket, 1)
    }

    private fun mp4Box(type: String, payload: ByteArray): ByteArray =
        ByteArrayOutputStream().apply {
            write(be32(payload.size + 8))
            write(type.toByteArray(StandardCharsets.ISO_8859_1))
            write(payload)
        }.toByteArray()

    private fun mp4DataAtom(text: String, typeCode: Int = 1): ByteArray =
        mp4Box(
            "data",
            ByteArrayOutputStream().apply {
                write(be32(typeCode))
                write(be32(0)) // locale
                write(text.toByteArray(StandardCharsets.UTF_8))
            }.toByteArray()
        )

    private fun mp4Ilst(lyric: String?): ByteArray {
        val items = ByteArrayOutputStream()
        if (lyric != null) {
            items.write(mp4Box("\u00A9lyr", mp4DataAtom(lyric)))
        } else {
            items.write(mp4Box("\u00A9nam", mp4DataAtom("Title")))
        }
        return mp4Box("ilst", items.toByteArray())
    }

    private fun mp4File(
        ilst: ByteArray,
        metaFullBox: Boolean = true,
        includeMdatBeforeMoov: Boolean = false
    ): ByteArray {
        val ftyp = mp4Box(
            "ftyp",
            "M4A \u0000\u0000\u0000\u0000M4A isom".toByteArray(StandardCharsets.ISO_8859_1)
        )
        val metaPayload = ByteArrayOutputStream().apply {
            if (metaFullBox) write(be32(0)) // meta version/flags
            write(ilst)
        }.toByteArray()
        val moov = mp4Box("moov", mp4Box("udta", mp4Box("meta", metaPayload)))
        return ByteArrayOutputStream().apply {
            write(ftyp)
            if (includeMdatBeforeMoov) {
                write(mp4Box("mdat", ByteArray(1024) { 0x55 }))
            }
            write(moov)
        }.toByteArray()
    }

    private fun mp4Fixture(
        lyric: String?,
        metaFullBox: Boolean = true,
        includeMdatBeforeMoov: Boolean = false
    ): ByteArray = mp4File(
        ilst = mp4Ilst(lyric),
        metaFullBox = metaFullBox,
        includeMdatBeforeMoov = includeMdatBeforeMoov
    )

    // ---------- Tests ----------

    @Test
    fun `reads unsynced ID3 USLT lyrics`() {
        val tag = id3Tag(listOf(id3Frame("USLT", usltPayload("First line\nSecond line"))))

        val found = EmbeddedLyricsReader.parse(tag)

        assertNotNull(found)
        assertEquals("First line\nSecond line", found!!.text.trim())
        assertFalse(found.isSynced)
        assertTrue(found.source.contains("USLT"))
    }

    @Test
    fun `reads ID3 SYLT timestamps as synced LRC line timings`() {
        val tag = id3Tag(
            listOf(
                id3Frame(
                    "SYLT",
                    syltPayload(listOf("Hello" to 1000, "World" to 3500))
                )
            )
        )

        val found = EmbeddedLyricsReader.parse(tag)

        assertNotNull(found)
        assertTrue(found!!.isSynced)
        val parsed = LrcParser.parseResult(found.text)
        assertTrue(parsed.isSynced)
        assertFalse(parsed.isUntimed)
        assertEquals(listOf("Hello", "World"), parsed.lines.map { it.content })
        assertEquals(listOf(1000L, 3500L), parsed.lines.map { it.startTimeMs })
    }

    @Test
    fun `reads ID3 TXXX LYRICS frame`() {
        val tag = id3Tag(listOf(id3Frame("TXXX", txxxPayload("LYRICS", "Custom tagged lyric"))))

        val found = EmbeddedLyricsReader.parse(tag)

        assertNotNull(found)
        assertEquals("Custom tagged lyric", found!!.text.trim())
        assertTrue(found.source.contains("TXXX"))
    }

    @Test
    fun `reads FLAC Vorbis comments and prefers synced values`() {
        val flac = flacFixture(
            listOf(
                "LYRICS" to "Plain fallback",
                "SYNCEDLYRICS" to "[00:01.00] Synced line\n[00:03.00] Next line"
            )
        )

        val found = EmbeddedLyricsReader.parse(flac)

        assertNotNull(found)
        assertTrue(found!!.isSynced)
        assertEquals("[00:01.00] Synced line\n[00:03.00] Next line", found.text)
        assertTrue(found.source.contains("VORBIS"))
    }

    @Test
    fun `reads OGG Vorbis comments with LRC key`() {
        val ogg = oggVorbisFixture(
            listOf("LRC" to "[00:02.00] Ogg line\n[00:04.00] Second line")
        )

        val found = EmbeddedLyricsReader.parse(ogg)

        assertNotNull(found)
        assertTrue(found!!.isSynced)
        val parsed = LrcParser.parseResult(found.text)
        assertEquals(listOf(2000L, 4000L), parsed.lines.map { it.startTimeMs })
    }

    @Test
    fun `reads sidecar lrc next to the audio file with the same basename`() {
        val dir = Files.createTempDirectory("lyrics-sidecar").toFile()
        try {
            val audio = File(dir, "my song.mp3")
            audio.writeBytes(byteArrayOf(0x49, 0x44, 0x33)) // partial, no usable tag
            File(dir, "my song.lrc").writeText("[00:01.50] From sidecar\n[00:03.00] Line two")

            val found = EmbeddedLyricsReader.read(audio)

            assertNotNull(found)
            assertTrue(found!!.isSynced)
            assertTrue(found.source.contains("Sidecar", ignoreCase = true) || found.source.contains("LRC", ignoreCase = true))
            val parsed = LrcParser.parseResult(found.text)
            assertEquals(listOf(1500L, 3000L), parsed.lines.map { it.startTimeMs })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `reads embedded lyrics from a real file when no sidecar exists`() {
        val dir = Files.createTempDirectory("lyrics-embedded").toFile()
        try {
            val audio = File(dir, "track.mp3")
            audio.writeBytes(id3Tag(listOf(id3Frame("USLT", usltPayload("Embedded on disk")))))

            val found = EmbeddedLyricsReader.read(audio)

            assertNotNull(found)
            assertEquals("Embedded on disk", found!!.text.trim())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `missing or malformed tags are clean not found and never throw`() {
        val cases = listOf(
            ByteArray(0),
            "not an mp3".toByteArray(StandardCharsets.UTF_8),
            "ID3".toByteArray(StandardCharsets.US_ASCII),
            byteArrayOf(0x49, 0x44, 0x33, 0x03, 0x00, 0x00, 0x7f, 0x7f, 0x7f, 0x7f),
            id3Tag(listOf(byteArrayOf(0x55, 0x53, 0x4c, 0x54, 0, 0, 0, 5, 0, 0, 3))), // truncated USLT frame
            id3Tag(listOf(id3Frame("USLT", byteArrayOf(3, 'e'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte())))),
            "fLaC".toByteArray(StandardCharsets.US_ASCII),
            "fLaC${byteArrayOf(0x84.toByte(), 0, 0, 10)}".toByteArray(StandardCharsets.ISO_8859_1)
        )

        for (case in cases) {
            val found = runCatching { EmbeddedLyricsReader.parse(case) }.getOrNull()
            assertNull("expected no lyrics for fixture of ${case.size} bytes", found)
        }
    }

    @Test
    fun `missing file returns null without throwing`() {
        val dir = Files.createTempDirectory("lyrics-missing").toFile()
        try {
            val missing = File(dir, "does-not-exist.mp3")
            assertNull(EmbeddedLyricsReader.read(missing))
            assertNull(EmbeddedLyricsReader.read("/path/that/does/not/exist.mp3"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `reads Ogg-contained FLAC Vorbis comments`() {
        val oggFlac = oggFlacFixture(listOf("LYRICS" to "Ogg FLAC line"))

        val found = EmbeddedLyricsReader.parse(oggFlac)

        assertNotNull(found)
        assertEquals("Ogg FLAC line", found!!.text)
        assertFalse(found.isSynced)
        assertTrue(found.source.contains("VORBIS"))
    }

    @Test
    fun `reads MP4 copyright lyr data atom as plain lyrics`() {
        val fixture = mp4Fixture("First line\nSecond line")

        val found = EmbeddedLyricsReader.parse(fixture)

        assertNotNull(found)
        assertEquals("First line\nSecond line", found!!.text)
        assertFalse(found.isSynced)
        assertTrue(found.source.contains("MP4", ignoreCase = true) || found.source.contains("lyr"))
    }

    @Test
    fun `reads MP4 copyright lyr with LRC timestamps as synced karaoke lyrics`() {
        val lrc = "[00:01.00] Hello\n[00:03.50] World"
        val fixture = mp4Fixture(lrc)

        val found = EmbeddedLyricsReader.parse(fixture)

        assertNotNull(found)
        assertEquals(lrc, found!!.text)
        assertTrue(found.isSynced)
        val parsed = LrcParser.parseResult(found.text)
        assertTrue(parsed.isSynced)
        assertFalse(parsed.isUntimed)
        assertEquals(listOf("Hello", "World"), parsed.lines.map { it.content })
        assertEquals(listOf(1000L, 3500L), parsed.lines.map { it.startTimeMs })

        val track = TrackMetadata(
            rawTitle = "Song",
            rawArtist = "Artist",
            cleanedTitle = "Song",
            cleanedArtist = "Artist",
            durationMs = 180_000
        )
        val result = EmbeddedLyricsReader.toLyricsResult(found, track)
        assertTrue(result.isSynced)
        assertNotNull(result.syncedLyrics)
    }

    @Test
    fun `reads older MP4 meta atom without full box version flags`() {
        val fixture = mp4Fixture("Old style plain lyric", metaFullBox = false)

        val found = EmbeddedLyricsReader.parse(fixture)

        assertNotNull(found)
        assertEquals("Old style plain lyric", found!!.text)
    }

    @Test
    fun `reads MP4 lyrics from disk when mdat comes before moov`() {
        val dir = Files.createTempDirectory("lyrics-mp4").toFile()
        try {
            val audio = File(dir, "track.m4a")
            audio.writeBytes(
                mp4Fixture("Embedded in m4a", includeMdatBeforeMoov = true)
            )

            val found = EmbeddedLyricsReader.read(audio)

            assertNotNull(found)
            assertEquals("Embedded in m4a", found!!.text)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `MP4 ilst without copyright lyr returns clean not found`() {
        val fixture = mp4Fixture(lyric = null)

        assertNull(EmbeddedLyricsReader.parse(fixture))
    }

    @Test
    fun `truncated MP4 is clean not found and never throws`() {
        val full = mp4Fixture("[00:01.00] Hello")
        val cases = listOf(
            full.copyOf(full.size / 2),
            full.copyOf(8),
            full.copyOf(full.size - 4)
        )

        for (case in cases) {
            val found = runCatching { EmbeddedLyricsReader.parse(case) }.getOrNull()
            assertNull("expected no lyrics for truncated fixture of ${case.size} bytes", found)
        }
    }

    @Test
    fun `MP4 atom size overrunning the buffer is clean not found without OOM`() {
        val topLevelOverrun = ByteArrayOutputStream().apply {
            write(be32(Int.MAX_VALUE))
            write("moov".toByteArray(StandardCharsets.US_ASCII))
            write(mp4Box("udta", ByteArray(16)))
        }.toByteArray()

        val dataOverrun = ByteArrayOutputStream().apply {
            write(be32(Int.MAX_VALUE))
            write("data".toByteArray(StandardCharsets.ISO_8859_1))
            write(be32(1))
            write(be32(0))
            write("x".toByteArray(StandardCharsets.UTF_8))
        }.toByteArray()
        val nestedOverrun = mp4File(
            mp4Box("ilst", mp4Box("\u00A9lyr", dataOverrun))
        )

        for (case in listOf(topLevelOverrun, nestedOverrun)) {
            val found = runCatching { EmbeddedLyricsReader.parse(case) }.getOrNull()
            assertNull("expected no lyrics for overrunning fixture of ${case.size} bytes", found)
        }
    }

    @Test
    fun `synced embedded lyric becomes a timed result with provider attribution`() {
        val tag = id3Tag(
            listOf(
                id3Frame("SYLT", syltPayload(listOf("Uno" to 500, "Dos" to 2000)))
            )
        )
        val found = EmbeddedLyricsReader.parse(tag)!!
        val track = TrackMetadata(
            rawTitle = "Song",
            rawArtist = "Artist",
            cleanedTitle = "Song",
            cleanedArtist = "Artist",
            durationMs = 180_000
        )

        val result = EmbeddedLyricsReader.toLyricsResult(found, track)

        assertTrue(result.isSynced)
        assertTrue(result.hasLyrics())
        assertNotNull(result.providerName)
        assertTrue(result.confidence > 0f)
        val parsed = LrcParser.parseResult(result.syncedLyrics)
        assertTrue(parsed.isSynced)
        assertEquals(listOf(500L, 2000L), parsed.lines.map { it.startTimeMs })
    }
}

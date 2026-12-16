package com.alexbyxd.sonicflow.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryCatalogTest {

    private fun song(
        id: Long,
        title: String,
        artist: String,
        albumId: Long = 0L,
        duration: Long = 60_000L,
        dateAdded: Long = 0L
    ) = CatalogSong(
        id = id,
        title = title,
        artist = artist,
        albumId = albumId,
        durationMs = duration,
        dateAdded = dateAdded
    )

    @Test
    fun `albums group songs by album id with resolved names sorted by name`() {
        val songs = listOf(
            song(1, "Beta", "Artist B", albumId = 10, duration = 30_000L),
            song(2, "Alpha", "Artist B", albumId = 10, duration = 45_000L),
            song(3, "Gamma", "Artist A", albumId = 20, duration = 60_000L),
            song(4, "Orphan", "Artist C", albumId = 30),
            song(5, "Single", "Artist D", albumId = 0)
        )
        val albumNames = mapOf(
            10L to "Beta Album",
            20L to "Alpha Album",
            30L to "   ",
            0L to "Bad Id"
        )

        val albums = LibraryCatalog.groupAlbums(songs, albumNames)

        assertEquals(listOf("Alpha Album", "Beta Album"), albums.map { it.name })
        assertEquals(listOf(20L, 10L), albums.map { it.albumId })

        val alpha = albums[0]
        assertEquals("Artist A", alpha.artist)
        assertEquals(1, alpha.songCount)
        assertEquals(60_000L, alpha.totalDurationMs)
        assertEquals(3L, alpha.coverSongId)

        val beta = albums[1]
        assertEquals("Artist B", beta.artist)
        assertEquals(2, beta.songCount)
        assertEquals(75_000L, beta.totalDurationMs)
        assertEquals(listOf("Alpha", "Beta"), beta.songs.map { it.title })
        assertEquals(2L, beta.coverSongId)
    }

    @Test
    fun `albums are empty when no album name resolves`() {
        val songs = listOf(
            song(1, "One", "Artist", albumId = 10),
            song(2, "Two", "Artist", albumId = 20)
        )

        assertTrue(LibraryCatalog.groupAlbums(songs, emptyMap()).isEmpty())
        assertTrue(LibraryCatalog.groupAlbums(songs, mapOf(10L to "")).isEmpty())
    }

    @Test
    fun `artists group songs by trimmed artist and skip blank artists`() {
        val songs = listOf(
            song(1, "Song B", " Zed ", duration = 10_000L),
            song(2, "Song A", "Zed", duration = 20_000L),
            song(3, "Other", "Alpha", duration = 5_000L),
            song(4, "Ghost", "   ")
        )

        val artists = LibraryCatalog.groupArtists(songs)

        assertEquals(listOf("Alpha", "Zed"), artists.map { it.name })
        val zed = artists[1]
        assertEquals(2, zed.songCount)
        assertEquals(listOf("Song A", "Song B"), zed.songs.map { it.title })
        assertEquals(2L, zed.coverSongId)
        assertEquals(1, artists[0].songCount)
    }

    @Test
    fun `search matches title artist and album case insensitively`() {
        val songs = listOf(
            song(1, "Yellow", "Coldplay", albumId = 7),
            song(2, "Abrázame", "Ángela Aguilar", albumId = 8),
            song(3, "Loose", "Somebody", albumId = 0),
            song(4, "Parachutes Track", "Coldplay", albumId = 7)
        )
        val albumNames = mapOf(7L to "Parachutes", 8L to "Abrázame")

        val byTitle = LibraryCatalog.search(songs, albumNames, "yellow")
        assertEquals(listOf(1L), byTitle.map { it.song.id })
        assertEquals("Parachutes", byTitle.first().albumName)

        val byArtist = LibraryCatalog.search(songs, albumNames, "COLDPLAY")
        assertEquals(listOf(4L, 1L), byArtist.map { it.song.id })

        val byAlbum = LibraryCatalog.search(songs, albumNames, "parach")
        assertEquals(listOf(4L, 1L), byAlbum.map { it.song.id })
        assertTrue(byAlbum.all { it.albumName == "Parachutes" })

        val albumless = LibraryCatalog.search(songs, albumNames, "  loose ")
        assertEquals(listOf(3L), albumless.map { it.song.id })
        assertNull(albumless.first().albumName)

        assertTrue(LibraryCatalog.search(songs, albumNames, "   ").isEmpty())
        assertTrue(LibraryCatalog.search(songs, albumNames, "zzz").isEmpty())
    }

    @Test
    fun `search returns one hit per song id preferring the resolved album name`() {
        val loose = song(1, "Yellow", "Coldplay", albumId = 0)
        val inAlbum = song(1, "Yellow", "Coldplay", albumId = 7)
        val albumNames = mapOf(7L to "Parachutes")

        val looseFirst = LibraryCatalog.search(listOf(loose, inAlbum), albumNames, "yellow")
        assertEquals(listOf(1L), looseFirst.map { it.song.id })
        assertEquals("Parachutes", looseFirst.single().albumName)

        val albumFirst = LibraryCatalog.search(listOf(inAlbum, loose), albumNames, "yellow")
        assertEquals(listOf(1L), albumFirst.map { it.song.id })
        assertEquals("Parachutes", albumFirst.single().albumName)
    }

    @Test
    fun `search ignores album names for invalid album ids`() {
        val invalidId = song(1, "Loose", "Somebody", albumId = 0)
        val negativeId = song(2, "Negative", "Somebody", albumId = -1)
        val validId = song(3, "In Album", "Somebody", albumId = 7)
        val albumNames = mapOf(
            0L to "Bad Id",
            -1L to "Bad Id",
            7L to "Real Album"
        )

        assertTrue(
            LibraryCatalog.search(listOf(invalidId, negativeId), albumNames, "bad id").isEmpty()
        )

        val byAlbum = LibraryCatalog.search(listOf(validId), albumNames, "real")
        assertEquals(listOf(3L), byAlbum.map { it.song.id })
        assertEquals("Real Album", byAlbum.single().albumName)

        val byTitle = LibraryCatalog.search(listOf(invalidId), albumNames, "loose")
        assertEquals(listOf(1L), byTitle.map { it.song.id })
        assertNull(byTitle.single().albumName)
    }

    @Test
    fun `dominant album artist breaks a case-only tie by raw name so input order does not matter`() {
        val albumNames = mapOf(10L to "Shared Album")
        val zedFirst = listOf(
            song(1, "One", "Zed", albumId = 10),
            song(2, "Two", "ZED", albumId = 10)
        )
        val zedUpperFirst = zedFirst.reversed()

        val fromLowerFirst = LibraryCatalog.groupAlbums(zedFirst, albumNames).single()
        val fromUpperFirst = LibraryCatalog.groupAlbums(zedUpperFirst, albumNames).single()

        assertEquals("ZED", fromLowerFirst.artist)
        assertEquals(fromLowerFirst.artist, fromUpperFirst.artist)
    }

    @Test
    fun `playlist duration totals sum songs and split hours and minutes`() {
        val durations = listOf(185_000L, 240_000L, -10_000L)
        assertEquals(425_000L, LibraryCatalog.playlistDurationMs(durations))

        val songs = listOf(
            song(1, "One", "Artist", duration = 120_000L),
            song(2, "Two", "Artist", duration = 180_000L)
        )
        assertEquals(300_000L, LibraryCatalog.totalDurationMs(songs))

        val parts = LibraryCatalog.durationParts(8_040_000L) // 2 h 14 min
        assertEquals(2L, parts.hours)
        assertEquals(14L, parts.minutes)
        assertEquals(0L, parts.seconds)

        assertEquals("4:12", LibraryCatalog.formatDurationMs(252_000L))
        assertEquals("1:02:03", LibraryCatalog.formatDurationMs(3_723_000L))
        assertEquals("0:00", LibraryCatalog.formatDurationMs(-5_000L))
    }
}

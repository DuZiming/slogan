package com.slogan.tv.app.ui.home

import com.slogan.tv.library.model.LibraryEntry
import com.slogan.tv.library.model.MediaFile
import com.slogan.tv.library.parser.ParsedFileName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PosterMappingTest {


    private fun parsed() = ParsedFileName(
        title = "t", year = null, season = null, episodes = null,
        qualityTokens = emptySet(), isTvShow = false, usedFallback = false,
    )

    private fun file(poster: String?) = MediaFile(
        sourceId = "nas",
        path = "电影/whatever.mkv",
        name = "whatever.mkv",
        sizeBytes = 1L,
        lastModifiedEpochMs = 0L,
        relativePath = "电影/whatever.mkv",
        posterRelPath = poster,
    )

    @Test
    fun `movie poster from its file`() {
        val movie = LibraryEntry.Movie(
            file = file("电影/推荐/poster.jpg"),
            parsed = parsed(),
        )
        assertEquals(PosterRef("nas", "电影/推荐/poster.jpg"), entryPoster(movie))
    }

    @Test
    fun `series poster from first episode that has one`() {
        val e1 = LibraryEntry.Episode(file = file(null), parsed = parsed(), season = 1, episode = 1)
        val e2 = LibraryEntry.Episode(
            file = file("电影/剧/poster.png"),
            parsed = parsed(),
            season = 1,
            episode = 2,
        )
        val series = LibraryEntry.Series("t", mapOf(1 to listOf(e1, e2)))
        assertEquals(PosterRef("nas", "电影/剧/poster.png"), entryPoster(series))
    }

    @Test
    fun `no poster anywhere yields null`() {
        val movie = LibraryEntry.Movie(
            file = file(null),
            parsed = parsed(),
        )
        assertNull(entryPoster(movie))
        assertNull(entryPoster(LibraryEntry.Series("t", emptyMap())))
    }
}

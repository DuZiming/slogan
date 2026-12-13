package com.slogan.tv.app.ui.search

import com.slogan.tv.library.model.LibraryEntry
import com.slogan.tv.library.model.MediaFile
import com.slogan.tv.library.parser.ParsedFileName
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchMatchTest {

    private fun parsed(title: String) = ParsedFileName(
        title = title, year = null, season = null, episodes = null,
        qualityTokens = emptySet(), isTvShow = false, usedFallback = false,
    )

    private fun file(name: String, rel: String) = MediaFile(
        sourceId = "nas", path = rel, name = name, sizeBytes = 1L,
        lastModifiedEpochMs = 0L, relativePath = rel,
    )

    @Test
    fun `matches parsed title`() {
        val m = LibraryEntry.Movie(file("a.mkv", "电影/a.mkv"), parsed("沙丘"))
        assertTrue(matchesQuery(m, "沙丘"))
        assertFalse(matchesQuery(m, "星际"))
    }

    @Test
    fun `case insensitive`() {
        val m = LibraryEntry.Movie(file("Dune.2024.mkv", "x/Dune.2024.mkv"), parsed("Dune"))
        assertTrue(matchesQuery(m, "dune"))
    }

    @Test
    fun `matches raw filename when title misses`() {
        // 解析标题"三体"，但用户输入的是文件名里的质量token
        val m = LibraryEntry.Movie(file("三体.2160p.WEB-DL.mkv", "剧/三体.2160p.WEB-DL.mkv"), parsed("三体"))
        assertTrue(matchesQuery(m, "2160p"))
    }

    @Test
    fun `matches folder path segment`() {
        // 剧集文件标题不含文件夹名，路径应能命中
        val e = LibraryEntry.Episode(
            file = file("S02E05.mkv", "探陰山/第2季/S02E05.mkv"),
            parsed = parsed("S02E05"),
            season = 2, episode = 5,
        )
        assertTrue(matchesQuery(e, "探陰山"))
    }

    @Test
    fun `series matches title`() {
        val s = LibraryEntry.Series("三体", emptyMap())
        assertTrue(matchesQuery(s, "三体"))
    }

    @Test
    fun `blank query matches nothing`() {
        val m = LibraryEntry.Movie(file("a.mkv", "a.mkv"), parsed("x"))
        assertFalse(matchesQuery(m, ""))
        assertFalse(matchesQuery(m, "  "))
    }

    @Test
    fun `leading trailing spaces trimmed`() {
        // 虚拟键盘误触空格是常态：匹配前 trim
        val m = LibraryEntry.Movie(file("020.第04單元.mkv", "x/020.第04單元.mkv"), parsed("第04單元"))
        assertTrue(matchesQuery(m, " 020 "))
    }
}

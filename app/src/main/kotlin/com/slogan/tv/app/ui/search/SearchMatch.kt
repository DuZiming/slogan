package com.slogan.tv.app.ui.search

import com.slogan.tv.library.model.LibraryEntry

/**
 * 搜索匹配（spec §5.3 实时联想：片名/文件名/文件夹路径三路命中，大小写不敏感）。
 * 从 AppViewModel.search 提出纯函数便于单测（评审 F3）。
 */
fun matchesQuery(entry: LibraryEntry, rawQuery: String): Boolean {
    val query = rawQuery.trim() // 虚拟键盘误触空格是常态
    if (query.isEmpty()) return false
    return when (entry) {
        is LibraryEntry.Movie ->
            entry.parsed.title.hit(query) ||
                entry.file.name.hit(query) ||
                (entry.file.relativePath ?: entry.file.path).hit(query)
        is LibraryEntry.Series ->
            entry.title.hit(query) ||
                entry.seasons.values.flatten().any {
                    it.file.name.hit(query) || (it.file.relativePath ?: it.file.path).hit(query)
                }
        is LibraryEntry.Episode ->
            entry.parsed.title.hit(query) ||
                entry.file.name.hit(query) ||
                (entry.file.relativePath ?: entry.file.path).hit(query)
    }
}

private fun String.hit(query: String): Boolean = contains(query, ignoreCase = true)

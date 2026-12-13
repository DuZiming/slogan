package com.slogan.tv.app.ui.home

import com.slogan.tv.library.model.LibraryEntry

/** Coil 加载模型：源 id + 海报相对路径（含共享名前缀，与 MediaFile.path 同约定）。 */
data class PosterRef(
    val sourceId: String,
    val relPath: String,
)

/** 条目 → 海报模型（spec §5.4 封面链第一级：poster.jpg；无则 null 用渐变占位）。 */
fun entryPoster(entry: LibraryEntry): PosterRef? {
    val filePoster = when (entry) {
        is LibraryEntry.Movie -> entry.file.posterRelPath?.let { entry.file.sourceId to it }
        is LibraryEntry.Series ->
            entry.seasons.values.flatten()
                .firstNotNullOfOrNull { it.file.posterRelPath?.let { p -> it.file.sourceId to p } }
        is LibraryEntry.Episode -> entry.file.posterRelPath?.let { entry.file.sourceId to it }
    }
    return filePoster?.let { (sourceId, path) -> PosterRef(sourceId, path) }
}

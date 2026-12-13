package com.slogan.tv.library.source

import com.slogan.tv.library.model.MediaFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * 本地目录媒体源（spec §6：minSdk 23 → 全部使用 java.io.File，禁用 java.nio.file）。
 * 跳过隐藏目录/文件、系统目录（回收站等）、BDMV 整棵子树、0 字节文件。
 * 扫描在 Dispatchers.IO 上执行并协作取消（spec §5.4 可取消的后台扫描）。
 */
class LocalMediaSource(
    override val id: String,
    override val name: String,
    val root: File,
) : MediaSource {

    override suspend fun scan(callback: (ScanUpdate) -> Unit): ScanResult =
        withContext(Dispatchers.IO) {
            val files = mutableListOf<MediaFile>()
            val bdmvDirs = mutableListOf<MediaFile>()
            var skipped = 0
            var scanned = 0

            if (!root.exists()) {
                callback(ScanUpdate.ErrorHint(root.path, "path does not exist"))
                return@withContext ScanResult(files, bdmvDirs, skipped)
            }

            // dir(absolutePath) -> 封面相对路径（与 SmbMediaSource 同规则：本级或父级一级）
            val posters = mutableMapOf<String, String>()
            root.walkTopDown()
                .onEnter { dir ->
                    when {
                        dir == root -> true
                        dir.name.equals("BDMV", ignoreCase = true) -> {
                            val parent = dir.parentFile ?: dir
                            bdmvDirs += MediaFile(
                                sourceId = id,
                                path = parent.absolutePath,
                                name = parent.name + "/BDMV",
                                sizeBytes = 0L,
                                lastModifiedEpochMs = dir.lastModified(),
                                relativePath = rel(parent) + "/BDMV",
                            )
                            skipped++
                            false
                        }
                        ScanRules.isSkippedDir(dir.name) -> {
                            skipped++
                            false
                        }
                        else -> {
                            // onEnter 先于目录内任何文件：本级海报在此登记，
                            // 保证同目录视频（无论列表顺序）都能取到
                            dir.listFiles()?.firstOrNull { it.isFile && ScanRules.isPosterFile(it.name) }
                                ?.let { posters[dir.absolutePath] = rel(it) }
                            true
                        }
                    }
                }
                .forEach { f ->
                    if (!f.isFile) return@forEach
                    scanned++
                    when {
                        f.name.startsWith(".") -> skipped++
                        ScanRules.isVideoFile(f.name) -> {
                            if (f.length() == 0L) {
                                skipped++ // 白名单扩展但 0 字节：残缺下载，跳过
                            } else {
                                val videoDir = f.parentFile
                                // 剧集根布局：父目录海报继承一级，但不越过源根（根海报会刷满全库）
                                val inherited = videoDir?.parentFile
                                    ?.takeIf { it != root }
                                    ?.let { posters[it.absolutePath] }
                                files += MediaFile(
                                    sourceId = id,
                                    path = f.absolutePath,
                                    name = f.name,
                                    sizeBytes = f.length(),
                                    lastModifiedEpochMs = f.lastModified(),
                                    relativePath = rel(f),
                                    posterRelPath = posters[videoDir.absolutePath] ?: inherited,
                                )
                            }
                        }
                        // 非白名单扩展（txt/jpg 等）：静默忽略，不计 skipped
                    }
                    if (scanned % PROGRESS_EVERY == 0) {
                        coroutineContext.ensureActive()
                        callback(ScanUpdate.Progress(scanned, files.size))
                    }
                }

            callback(ScanUpdate.Progress(scanned, files.size))
            ScanResult(files = files, bdmvDirs = bdmvDirs, skippedCount = skipped)
        }

    /** f 相对源根的路径。注意参数方向：relativeToOrSelf(base) 的 receiver 是目标、
     *  参数是基准——此前写成 root.relativeToOrSelf(f)（方向反了，产出 "../../.."，
     *  由海报链测试暴露的存量 bug）。 */
    private fun rel(f: File): String = f.relativeToOrSelf(root).invariantSeparatorsPath

    private companion object {
        const val PROGRESS_EVERY = 100
    }
}

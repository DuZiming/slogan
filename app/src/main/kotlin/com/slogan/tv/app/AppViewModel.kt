package com.slogan.tv.app

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.slogan.tv.library.model.LibraryEntry
import com.slogan.tv.library.repo.LibraryRepository
import com.slogan.tv.library.repo.LibrarySnapshot
import com.slogan.tv.library.source.CredentialCipher
import com.slogan.tv.library.source.MediaSourceConfig
import com.slogan.tv.library.source.PlainCredentialCipher
import com.slogan.tv.library.source.SourceFactory
import com.slogan.tv.library.source.SourceType
import com.slogan.tv.library.source.ScanUpdate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 全局 App ViewModel：管理媒体库的扫描与快照。
 * TODO: 从 LibraryStore 持久化读取源配置；v1 先硬编码用户的 SMB 共享。
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val _snapshot = MutableStateFlow<LibrarySnapshot?>(null)
    val snapshot: StateFlow<LibrarySnapshot?> = _snapshot

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    private val _status = MutableStateFlow("就绪")
    val status: StateFlow<String> = _status

    private lateinit var repository: LibraryRepository

    init {
        viewModelScope.launch {
            // v1: 用户的 SMB 测试共享（TODO: 从设置页配置）
            val config = MediaSourceConfig(
                id = "nas",
                name = "NAS 电影",
                type = SourceType.SMB,
                host = "192.168.1.188",
                shareRoot = "电影",
                username = "admin",
            )
            val factory = SourceFactory(
                credentialCipher = PlainCredentialCipher,
                passwordStore = { "passwd" },
            )
            val source = factory.create(config)
            repository = LibraryRepository(listOf(source))

            _scanning.value = true
            _status.value = "正在扫描 NAS..."
            try {
                val snap = repository.refresh { update ->
                    when (update) {
                        is ScanUpdate.Progress ->
                            _status.value = "扫描中... ${update.found} 个文件"
                        is ScanUpdate.ErrorHint -> {
                            Log.w("SloganScan", "path=${update.path} error=${update.message}")
                            _status.value = "警告: ${update.message}"
                        }
                    }
                }
                _snapshot.value = snap
                _status.value = "就绪 (${snap.entries.size} 个条目)"
            } catch (e: Exception) {
                _status.value = "扫描失败: ${e.message}"
            } finally {
                _scanning.value = false
            }
        }
    }

    /** 所有电影 */
    fun movies(): List<LibraryEntry.Movie> = _snapshot.value?.movies() ?: emptyList()

    /** 所有剧集 */
    fun series(): List<LibraryEntry.Series> = _snapshot.value?.series() ?: emptyList()

    /** 继续观看（TODO: 接播放进度记录；v1 显示最近的） */
    fun recentlyAdded(): List<LibraryEntry> = _snapshot.value?.recentlyAdded(20) ?: emptyList()

    /** 搜索 */
    fun search(query: String): List<LibraryEntry> {
        if (query.isBlank()) return emptyList()
        val entries = _snapshot.value?.entries ?: emptyList()
        return entries.filter { entry ->
            when (entry) {
                is LibraryEntry.Movie -> entry.parsed.title.contains(query, ignoreCase = true)
                is LibraryEntry.Series -> entry.title.contains(query, ignoreCase = true)
                is LibraryEntry.Episode -> entry.parsed.title.contains(query, ignoreCase = true)
            }
        }
    }

    /** 根据 ID 查找条目 */
    fun findEntry(id: String): LibraryEntry? {
        return _snapshot.value?.entries?.find { entry ->
            when (entry) {
                is LibraryEntry.Movie -> "${entry.parsed.title}:${entry.file.path}" == id
                is LibraryEntry.Series -> entry.title == id
                is LibraryEntry.Episode -> "${entry.parsed.title}:${entry.file.path}" == id
            }
        }
    }

    /** 生成条目的稳定 ID */
    companion object {
        fun entryId(entry: LibraryEntry): String = when (entry) {
            is LibraryEntry.Movie -> "${entry.parsed.title}:${entry.file.path}"
            is LibraryEntry.Series -> entry.title
            is LibraryEntry.Episode -> "${entry.parsed.title}:${entry.file.path}"
        }
    }
}

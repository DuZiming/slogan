package com.slogan.tv.app.ui.player

import android.util.Log
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2CreateOptions
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.share.DiskShare
import com.slogan.tv.library.stream.LoopbackStreamServer
import com.slogan.tv.library.stream.SmbStreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.util.concurrent.TimeUnit

private const val TAG = "SmbPlaybackHelper"

/**
 * SMB 播放辅助：将 SMB 文件注册到回环流服务器，生成 mpv 可播放的 HTTP URL。
 *
 * 连接生命周期（A55 实证修复）：整个播放页共享一条 SMB 链路（连接/会话/共享），
 * 每次.seek/重开只 openFile——此前每次 open 都新建全套连接且从不关闭，
 * NAS 端 tree connect 数饱和后返回 STATUS_REQUEST_NOT_ACCEPTED。stop() 关闭全部。
 */
class SmbPlaybackHelper(
    private val host: String,
    private val share: String,
    private val user: String?,
    private val password: String?,
) {
    private var server: LoopbackStreamServer? = null
    private var connection: Connection? = null
    private var diskShare: DiskShare? = null

    /**
     * 将 SMB 文件路径转为可播放的回环 HTTP URL。
     * @param filePath 文件在共享内的路径
     * @return http://127.0.0.1:PORT/id 或原始路径（本地文件）
     */
    suspend fun resolveToUrl(filePath: String): String = withContext(Dispatchers.IO) {
        if (filePath.startsWith("/") || filePath.startsWith("http")) {
            return@withContext filePath
        }

        try {
            Log.d(TAG, "resolving SMB: $host/$share/$filePath")
            if (server == null) server = LoopbackStreamServer()
            val srv = server!!

            // 文件大小必须在注册时给出：服务器才能响应 Range（moov 在尾部的
            // MP4 需要 seek 到接近末尾，无 Content-Length 时 mpv 报 moov not found）
            val inSharePath = filePath.removePrefix("$share/")
            val size = fileLength(inSharePath)

            val source = SmbStreamSource(
                lengthBytes = size,
                openAt = { offset -> openSmbStream(offset, inSharePath) },
            )
            val url = srv.register(filePath, source)
            Log.d(TAG, "resolved: $url (size=$size)")
            url
        } catch (e: Exception) {
            Log.e(TAG, "resolve failed", e)
            filePath
        }
    }

    private fun fileLength(inSharePath: String): Long? = runCatching {
        openFile(inSharePath).use { f ->
            f.fileInformation.standardInformation?.endOfFile
        }
    }.getOrNull()

    private fun openFile(inSharePath: String): com.hierynomus.smbj.share.File =
        openShare().openFile(
            inSharePath,
            setOf(AccessMask.GENERIC_READ),
            java.util.EnumSet.noneOf(com.hierynomus.msfscc.FileAttributes::class.java),
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OPEN,
            java.util.EnumSet.noneOf(SMB2CreateOptions::class.java),
        )

    /** 打开 SMB 文件流（复用共享链路；服务器负责关流）。
     *  注意一：fileAttributes/createOptions 必须用 EnumSet——普通空集合会让
     *  smbj 的 EnumSet.copyOf 抛 "Collection is empty"（A55/桌面均实证）。
     *  注意二：媒体库的 path 带共享名前缀（"电影/xxx.mkv"，见 SmbjClient 路径映射），
     *  openFile 要共享内路径——剥掉前缀。
     *  注意三：定位读（SmbFileInputStream）——Range seek 到 GB 级偏移不能顺序 skip。 */
    private fun openSmbStream(offset: Long, inSharePath: String): InputStream {
        val file = openFile(inSharePath)
        val size = file.fileInformation.standardInformation?.endOfFile ?: 0L
        return com.slogan.tv.library.stream.SmbFileInputStream(file, offset, size)
    }

    @Synchronized
    private fun openShare(): DiskShare {
        diskShare?.let { return it }
        val conn = SMB_CLIENT.connect(host)
        val auth = AuthenticationContext(user ?: "", (password ?: "").toCharArray(), "")
        val session = conn.authenticate(auth)
        val disk = session.connectShare(share) as DiskShare
        connection = conn
        diskShare = disk
        Log.d(TAG, "SMB link established to $host/$share")
        return disk
    }

    /** 读整个 SMB 文件为字节（封面图用；复用共享链路，失败返回 null 走渐变占位）。 */
    suspend fun readBytes(libraryPath: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val inSharePath = libraryPath.removePrefix("$share/")
            val file = openFile(inSharePath)
            val size = file.fileInformation.standardInformation?.endOfFile ?: 0L
            com.slogan.tv.library.stream.SmbFileInputStream(file, 0L, size).use { it.readBytes() }
        }.getOrNull()
    }

    fun stop() {
        server?.stop()
        server = null
        runCatching { diskShare?.close() }
        runCatching { connection?.close() }
        diskShare = null
        connection = null
        Log.d(TAG, "SMB link closed")
    }

    companion object {
        private val SMB_CLIENT = SMBClient(
            SmbConfig.builder()
                .withTimeout(10, TimeUnit.SECONDS)
                .withSoTimeout(10, TimeUnit.SECONDS)
                .build(),
        )
    }
}

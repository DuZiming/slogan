package com.slogan.tv.app.ui.player

import android.util.Log
import com.slogan.tv.library.stream.LoopbackStreamServer
import com.slogan.tv.library.stream.SmbStreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

private const val TAG = "SmbPlaybackHelper"

/**
 * SMB 播放辅助：将 SMB 文件注册到回环流服务器，生成 mpv 可播放的 HTTP URL。
 */
class SmbPlaybackHelper(
    private val host: String,
    private val share: String,
    private val user: String?,
    private val password: String?,
) {
    private var server: LoopbackStreamServer? = null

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

            val source = SmbStreamSource(
                lengthBytes = null,
                openAt = { offset -> openSmbStream(offset, filePath) },
            )
            val url = srv.register(filePath, source)
            Log.d(TAG, "resolved: $url")
            url
        } catch (e: Exception) {
            Log.e(TAG, "resolve failed", e)
            filePath
        }
    }

    /** 打开 SMB 文件流（smbj 实现） */
    private fun openSmbStream(offset: Long, filePath: String): InputStream {
        val connection = SMB_CLIENT.connect(host)
        val auth = com.hierynomus.smbj.auth.AuthenticationContext(
            user ?: "", (password ?: "").toCharArray(), "",
        )
        val session = connection.authenticate(auth)
        val disk = session.connectShare(share) as com.hierynomus.smbj.share.DiskShare
        val file = disk.openFile(
            filePath,
            setOf(com.hierynomus.msdtyp.AccessMask.GENERIC_READ),
            emptySet(),
            com.hierynomus.mssmb2.SMB2ShareAccess.ALL,
            com.hierynomus.mssmb2.SMB2CreateDisposition.FILE_OPEN,
            emptySet(),
        )
        val stream: InputStream = file.inputStream
        // 跳到指定偏移
        var remaining = offset
        val buf = ByteArray(64 * 1024)
        while (remaining > 0) {
            val skipped = stream.skip(minOf(remaining, buf.size.toLong()))
            if (skipped <= 0) break
            remaining -= skipped
        }
        return stream
    }

    fun stop() {
        server?.stop()
        server = null
    }

    companion object {
        private val SMB_CLIENT = com.hierynomus.smbj.SMBClient(
            com.hierynomus.smbj.SmbConfig.builder()
                .withTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .withSoTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .build(),
        )
    }
}

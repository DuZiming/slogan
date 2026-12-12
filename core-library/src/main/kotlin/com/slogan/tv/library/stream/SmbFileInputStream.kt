package com.slogan.tv.library.stream

import com.hierynomus.smbj.share.File
import java.io.InputStream

/**
 * 基于 smbj 定位读的文件流：从任意偏移直接读（SMB2 READ @ offset），
 * 供回环流服务器响应 Range 请求——moov 在文件尾的 MP4 需要 seek 到 GB 级偏移，
 * 用顺序流 skip 会真读掉整个前段。
 */
class SmbFileInputStream(
    private val file: File,
    startOffset: Long,
    private val sizeBytes: Long,
) : InputStream() {

    private var pos = startOffset

    override fun read(): Int {
        val b = ByteArray(1)
        val n = read(b, 0, 1)
        return if (n <= 0) -1 else b[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (pos >= sizeBytes) return -1
        val want = minOf(len.toLong(), sizeBytes - pos).toInt()
        val n = if (off == 0 && want == b.size) {
            file.read(b, pos)
        } else {
            val tmp = ByteArray(want)
            val r = file.read(tmp, pos)
            if (r > 0) System.arraycopy(tmp, 0, b, off, r)
            r
        }
        if (n <= 0) return -1
        pos += n
        return n
    }

    override fun close() {
        runCatching { file.close() }
    }
}

package com.slogan.tv.library.stream

import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File
import java.util.Properties
import kotlin.test.Test

/** 诊断（临时）：模拟 SmbPlaybackHelper 的 SMB open→loopback 全链路，桌面端复现 A55 I/O error。 */
class LoopbackSmbOpenDiagTest {
    private val config: Properties? = run {
        var dir: File? = File(System.getProperty("user.dir"))
        var found: File? = null
        repeat(3) {
            val c = dir?.resolve("local.smb-test.properties")
            if (c?.exists() == true) { found = c; return@repeat }
            dir = dir?.parentFile
        }
        found?.inputStream()?.reader(Charsets.UTF_8)?.use { Properties().apply { load(it) } }
    }

    @Test
    fun `open smb file through loopback like player does`() = runBlocking<Unit> {
        assumeTrue("set SMB_DIAG=1 to run", System.getenv("SMB_DIAG") == "1")
        val host = "192.168.1.188"
        val share = "电影"
        val user = "admin"
        val pass = "passwd"

        // 直接读：验证 smbj 流本身
        val connection = com.hierynomus.smbj.SMBClient().connect(host)
        val auth = com.hierynomus.smbj.auth.AuthenticationContext(user, pass.toCharArray(), "")
        val session = connection.authenticate(auth)
        val disk = session.connectShare(share) as com.hierynomus.smbj.share.DiskShare
        val f = disk.openFile(
            "023  第05單元 探陰山 02.mp4",
            setOf(com.hierynomus.msdtyp.AccessMask.GENERIC_READ),
            java.util.EnumSet.noneOf(com.hierynomus.msfscc.FileAttributes::class.java),
            com.hierynomus.mssmb2.SMB2ShareAccess.ALL,
            com.hierynomus.mssmb2.SMB2CreateDisposition.FILE_OPEN,
            java.util.EnumSet.noneOf(com.hierynomus.mssmb2.SMB2CreateOptions::class.java),
        )
        println("DIAG: file opened, size=${f.fileInformation.standardInformation?.endOfFile}")
        f.inputStream.use { s ->
            val buf = ByteArray(16)
            val n = s.read(buf)
            println("DIAG: direct read n=$n bytes=${buf.take(n).map { it.toString() }}")
        }


        val server = LoopbackStreamServer(onError = { e -> println("DIAG server error: ${e.javaClass.simpleName}: ${e.message}") })
        val src = SmbStreamSource(lengthBytes = null, openAt = { offset ->
            // 复用同一条链路（与 SmbPlaybackHelper 一致；NAS 拒绝并发第二条 tree connect）
            val f2 = disk.openFile(
                "023  第05單元 探陰山 02.mp4",
                setOf(com.hierynomus.msdtyp.AccessMask.GENERIC_READ),
                java.util.EnumSet.noneOf(com.hierynomus.msfscc.FileAttributes::class.java),
                com.hierynomus.mssmb2.SMB2ShareAccess.ALL,
                com.hierynomus.mssmb2.SMB2CreateDisposition.FILE_OPEN,
                java.util.EnumSet.noneOf(com.hierynomus.mssmb2.SMB2CreateOptions::class.java),
            )
            f2.inputStream
        })
        val url = server.register("023  第05單元 探陰山 02.mp4", src)
        println("DIAG: url=$url")

        // 原始 socket 客户端：绕开 HttpURLConnection，看服务器到底发了什么
        val port = url.substringAfterLast(":").substringBefore("/").toInt()
        java.net.Socket("127.0.0.1", port).use { sock ->
            sock.soTimeout = 15_000
            val path = url.substringAfter("127.0.0.1:$port")
            sock.getOutputStream().apply {
                write("GET $path HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n".toByteArray())
                flush()
            }
            val head = java.io.ByteArrayOutputStream()
            val input = sock.getInputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (total < 256) {
                val n = input.read(buf)
                if (n <= 0) break
                head.write(buf, 0, n)
                total += n
            }
            println("DIAG raw total=$total head=${String(head.toByteArray().copyOfRange(0, minOf(80, total)))}")
        }

        val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        val bytes = conn.inputStream.readNBytes(64)
        println("DIAG: http=${conn.responseCode} first bytes=${bytes.joinToString(",") { it.toString() }}")
        server.stop()
    }
}

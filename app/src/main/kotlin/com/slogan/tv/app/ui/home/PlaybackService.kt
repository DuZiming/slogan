package com.slogan.tv.app.ui.home

import android.content.Context
import android.util.Log
import coil.ImageLoader
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.memory.MemoryCache
import coil.request.Options
import com.slogan.tv.app.ui.player.SmbPlaybackHelper
import okio.Buffer

/**
 * App 级播放/封面服务（v1：源配置硬编码 TODO 已在 AppViewModel 记录）。
 * 单例 SmbPlaybackHelper：NAS 拒绝同一客户端的第二条并发 tree connect
 * （A55 实证 STATUS_REQUEST_NOT_ACCEPTED）——播放与封面读取必须共用一条链路。
 * 生命周期：随进程存活，不主动 stop（进程退出由 OS 回收）。
 */
object PlaybackService {

    /** v1 硬编码 NAS 测试共享（TODO: 设置页可配）。 */
    val helper: SmbPlaybackHelper = SmbPlaybackHelper(
        host = "192.168.1.188",
        share = "电影",
        user = "admin",
        password = "passwd",
    )

    @Volatile
    private var loader: ImageLoader? = null

    /** 封面 ImageLoader：SMB Fetcher + 内存/磁盘缓存（spec §5.4 封面链）。 */
    fun imageLoader(context: Context): ImageLoader =
        loader ?: synchronized(this) {
            loader ?: ImageLoader.Builder(context.applicationContext)
                .components { add(SmbPosterFetcher.Factory(helper)) }
                .memoryCache {
                    MemoryCache.Builder(context).maxSizePercent(0.10).build()
                }
                .crossfade(true)
                .build()
                .also { loader = it }
        }
}

/**
 * 海报解码采样（评审 F7：全分辨率 ARGB_8888 在 2GB A55 上会 OOM/掉帧）。
 * 标准 inSampleSize 规则：2 的幂，保证采样后仍 ≥ 目标（不会放大）。
 */
internal fun posterInSampleSize(srcW: Int, srcH: Int, targetW: Int, targetH: Int): Int {
    if (srcW <= 0 || srcH <= 0 || targetW <= 0 || targetH <= 0) return 1
    var sample = 1
    while (srcH / (sample * 2) >= targetH && srcW / (sample * 2) >= targetW) {
        sample *= 2
    }
    return sample
}

/**
 * PosterRef → SMB 字节流（Coil 2.7 Fetcher）。缓存键取 PosterRef.toString；
 * 读取失败返回 null → Coil 记为失败 → 卡片露出渐变占位。
 * 注：Coil 2.7 的 ImageSource 是 sealed（内存源无法构造 SourceResult），
 * 故在 fetcher 内解码并返回 DrawableResult——内存缓存仍由 Coil 按 key 管理；
 * 磁盘缓存不适用（冷启动重读 SMB，海报量小可接受，ledger 记录）。
 */
class SmbPosterFetcher(
    private val helper: SmbPlaybackHelper,
    private val ref: PosterRef,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): coil.fetch.FetchResult? {
        val bytes = helper.readBytes(ref.relPath)
            ?: return null
        // 先量边再按目标尺寸采样解码（F7：禁止全分辨率位图进内存）
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val target = options.size.let { size ->
            // Dimension 可能是 px 或 Undefined（Size(210,315) 兜底与卡片实际 dp 尺寸同量级）
            if (size.width is coil.size.Dimension.Pixels && size.height is coil.size.Dimension.Pixels) {
                (size.width as coil.size.Dimension.Pixels).px to (size.height as coil.size.Dimension.Pixels).px
            } else {
                210 to 315
            }
        }
        val sample = posterInSampleSize(
            bounds.outWidth, bounds.outHeight,
            target.first, target.second,
        )
        val opts = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565 // 海报无 alpha，省一半内存
        }
        val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            ?: return null
        Log.d("SmbPoster", "loaded ${bytes.size}B ${ref.relPath} -> ${bmp.width}x${bmp.height} (sample=$sample)")
        return coil.fetch.DrawableResult(
            drawable = android.graphics.drawable.BitmapDrawable(options.context.resources, bmp),
            isSampled = sample > 1,
            dataSource = coil.decode.DataSource.NETWORK,
        )
    }

    class Factory(private val helper: SmbPlaybackHelper) : Fetcher.Factory<PosterRef> {
        override fun create(data: PosterRef, options: Options, imageLoader: ImageLoader): Fetcher =
            SmbPosterFetcher(helper, data, options)
    }
}

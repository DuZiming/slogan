package com.slogan.tv.app.ui.player

import android.annotation.SuppressLint
import android.graphics.SurfaceTexture
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.slogan.tv.app.playback.EngineHandle
import com.slogan.tv.app.playback.PlaybackSession
import com.slogan.tv.app.playback.PlaybackStatus
import com.slogan.tv.app.ui.theme.SloganWhite
import com.slogan.tv.player.engine.EngineState
import com.slogan.tv.player.engine.MpvEngine
import com.slogan.tv.player.engine.PlaybackOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "PlayerScreen"

/** MpvEngine → EngineHandle 适配（Surface 的 Any 在这里落回真实类型）。 */
private fun MpvEngine.asHandle(): EngineHandle = object : EngineHandle {
    override val state get() = this@asHandle.state
    override fun attach(surface: Any) = this@asHandle.attach(surface as Surface)
    override fun detach() = this@asHandle.detach()
    override fun load(url: String, options: PlaybackOptions) = this@asHandle.load(url, options)
    override fun play() = this@asHandle.play()
    override fun pause() = this@asHandle.pause()
    override fun seekTo(positionMs: Long) = this@asHandle.seekTo(positionMs)
    override fun release() = this@asHandle.release()
}

/**
 * 播放页：全屏视频 + OSD 控件（spec §5.6）。
 * 渲染：TextureView（Compose AndroidView 嵌入，A55 实测 surface 回调可用）。
 * 生命周期由 [PlaybackSession] 编排：引擎在 IO 线程懒创建，引擎+Surface 双就绪
 * 后 attach→resolve→load 各一次；退出即释放（快速进出不泄漏 native 引擎）。
 */
@SuppressLint("ViewConstructor")
@Composable
fun PlayerScreen(
    playUrl: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    // SMB 播放辅助（在 LaunchedEffect 之前定义）
    val smbHelper = remember { SmbPlaybackHelper("192.168.1.188", "电影", "admin", "passwd") }

    val session = remember {
        PlaybackSession(
            bgDispatcher = Dispatchers.IO,
            createEngine = { MpvEngine(context).asHandle() },
            resolveUrl = { path -> smbHelper.resolveToUrl(path) },
            options = PlaybackOptions(hwdec = true),
        )
    }

    var engineState by remember { mutableStateOf<EngineState>(EngineState.Idle) }
    var osdVisible by remember { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf("初始化引擎...") }

    LaunchedEffect(session) {
        launch {
            session.status.collect { st ->
                statusMessage = when (st) {
                    PlaybackStatus.Idle -> "..."
                    PlaybackStatus.CreatingEngine -> "初始化引擎..."
                    PlaybackStatus.WaitingSurface -> "准备画面..."
                    PlaybackStatus.Starting -> "打开文件..."
                    PlaybackStatus.Started -> ""
                    is PlaybackStatus.Error -> "播放失败: ${st.message}"
                }
            }
        }
        launch {
            session.engineState.collect { engineState = it }
        }
        session.start(playUrl)
    }

    DisposableEffect(session) {
        onDispose {
            Log.d(TAG, "disposing player screen")
            session.close()
            smbHelper.stop()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // 视频渲染层：TextureView
        AndroidView(
            factory = { ctx ->
                Log.d(TAG, "creating TextureView...")
                TextureView(ctx).apply {
                    layoutParams = android.view.ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                            Log.d(TAG, "surface available: ${w}x${h}")
                            session.onSurfaceAvailable(Surface(st))
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            Log.d(TAG, "surface destroyed")
                            session.onSurfaceDestroyed()
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // OSD 覆盖层
        if (osdVisible) {
            PlayerOsd(
                state = engineState,
                onPlayPause = {
                    if (engineState is EngineState.Playing) session.pause() else session.play()
                },
                onSeek = { deltaMs ->
                    val pos = when (val s = engineState) {
                        is EngineState.Playing -> s.positionMs
                        is EngineState.Paused -> s.positionMs
                        is EngineState.Buffering -> s.positionMs
                        else -> 0L
                    }
                    session.seekTo(pos + deltaMs)
                },
                onBack = onBack,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // 状态提示（非播放中时居中显示）
        if (statusMessage.isNotEmpty()) {
            Text(
                text = statusMessage,
                color = SloganWhite,
                fontSize = 18.sp,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    }
}

/**
 * 播放页 OSD 控件（spec §5.6）：
 * 进度条 + 底栏（±10s/播放暂停/时间/返回）
 */
@Composable
fun PlayerOsd(
    state: EngineState,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val positionMs = when (state) {
        is EngineState.Playing -> state.positionMs
        is EngineState.Paused -> state.positionMs
        is EngineState.Buffering -> state.positionMs
        else -> 0L
    }
    val durationMs = when (state) {
        is EngineState.Playing -> state.durationMs
        is EngineState.Paused -> state.durationMs
        else -> 0L
    }
    val isPlaying = state is EngineState.Playing

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0xCC000000)),
                ),
            )
            .padding(horizontal = 48.dp, vertical = 24.dp),
    ) {
        // 进度条
        if (durationMs > 0) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(Color(0x33FFFFFF)),
            ) {
                val progress = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f
                Box(
                    modifier = Modifier
                        .width(maxWidth * progress.coerceIn(0f, 1f))
                        .height(4.dp)
                        .background(Color(0xFFE50914)),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左：控制按钮
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OsdButton("⏪", "后退 10s") { onSeek(-10_000L) }
                OsdButton(if (isPlaying) "⏸" else "▶", if (isPlaying) "暂停" else "播放") { onPlayPause() }
                OsdButton("⏩", "前进 10s") { onSeek(10_000L) }
            }

            // 时间
            Text(
                text = formatTime(positionMs) + if (durationMs > 0) " / ${formatTime(durationMs)}" else "",
                color = SloganWhite,
                fontSize = 14.sp,
            )

            // 返回
            OsdButton("←", "返回") { onBack() }
        }
    }
}

@Composable
private fun OsdButton(icon: String, label: String, onClick: () -> Unit) {
    com.slogan.tv.app.ui.components.TvsFocusable(
        onClick = onClick,
    ) { isFocused ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = icon,
                color = Color.White,
                fontSize = 24.sp,
            )
            Text(
                text = label,
                color = if (isFocused) SloganWhite else Color(0xFF888888),
                fontSize = 10.sp,
            )
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

package com.slogan.tv.app

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.slogan.tv.app.playback.EngineHandle
import com.slogan.tv.app.playback.PlaybackSession
import com.slogan.tv.app.playback.PlaybackStatus
import com.slogan.tv.app.ui.player.SmbPlaybackHelper
import com.slogan.tv.player.engine.EngineState
import com.slogan.tv.player.engine.MpvEngine
import com.slogan.tv.player.engine.PlaybackOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 全屏播放页（经典 View 层级，非 Compose）。
 *
 * 2026-12-13 A55 实证裁定：mpv 的 wid+vo=gpu 渲染在经典 View 层级出画，
 * 同配置在 Compose AndroidView 里黑屏（AndroidViewHolder/RenderNode 疑云，
 * API 28）。Compose 负责其余全部页面；本页 = SurfaceView + 状态条，
 * 生命周期由 PlaybackSession 编排（引擎懒建/双就绪/退出释放）。
 */
class PlayerActivity : ComponentActivity() {

    private lateinit var session: PlaybackSession
    private lateinit var smbHelper: SmbPlaybackHelper
    private lateinit var statusText: TextView
    private var osdJob: Job? = null

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A55（Android 9）实测配方：强制窗口背景 → 首帧可绘制 → surface 可创建
        window.setBackgroundDrawableResource(android.R.color.black)

        val playUrl = intent.getStringExtra(EXTRA_URL)
            ?: "file:///sdcard/sample.mp4"

        val surfaceView = android.view.SurfaceView(this).apply {
            setZOrderMediaOverlay(true)
            holder.setFormat(android.graphics.PixelFormat.OPAQUE)
        }
        statusText = TextView(this).apply {
            setTextColor(Color.WHITE)
            setBackgroundColor(0x66000000)
            textSize = 16f
            setPadding(24, 16, 24, 16)
            text = "初始化引擎..."
        }
        val statusParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
        )
        statusParams.gravity = Gravity.TOP or Gravity.START
        setContentView(
            FrameLayout(this).apply {
                setBackgroundColor(Color.BLACK)
                addView(
                    surfaceView,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT,
                    ),
                )
                addView(statusText, statusParams)
            },
        )

        // 共享单例 helper：封面读取与播放共用一条 SMB 链路（NAS 拒绝并发第二条
        // tree connect，A55 实证）；生命周期随进程，不由本 Activity 关闭
        smbHelper = com.slogan.tv.app.ui.home.PlaybackService.helper
        session = PlaybackSession(
            bgDispatcher = Dispatchers.IO,
            createEngine = { MpvEngine(this).asEngineHandle() },
            resolveUrl = { path -> smbHelper.resolveToUrl(path) },
            options = PlaybackOptions(hwdec = true),
        )
        surfaceView.holder.addCallback(object : android.view.SurfaceHolder.Callback {
            override fun surfaceCreated(holder: android.view.SurfaceHolder) {
                // 延迟交给 session：窗口入场动画/compositor 就绪前 attach，
                // mpv 的 EGL 会建在随后被重建的 surface 上 → 黑屏
                // （DebugPlayerActivity 的 engine-ready 轮询天然带 ~300ms 延迟，实证有效）
                lifecycleScope.launch {
                    delay(400)
                    session.onSurfaceAvailable(holder.surface)
                }
            }

            override fun surfaceChanged(holder: android.view.SurfaceHolder, format: Int, w: Int, h: Int) = Unit

            override fun surfaceDestroyed(holder: android.view.SurfaceHolder) {
                session.onSurfaceDestroyed()
            }
        })

        lifecycleScope.launch {
            session.status.collect { st ->
                statusText.text = when (st) {
                    PlaybackStatus.Idle -> "..."
                    PlaybackStatus.CreatingEngine -> "初始化引擎..."
                    PlaybackStatus.WaitingSurface -> "准备画面..."
                    PlaybackStatus.Starting -> "打开文件..."
                    PlaybackStatus.Started -> ""
                    is PlaybackStatus.Error -> "播放失败: ${st.message}"
                }
            }
        }
        lifecycleScope.launch {
            session.engineState.collect { state ->
                if (state is EngineState.Error) {
                    statusText.text = "播放失败: ${state.message}"
                }
            }
        }
        session.start(playUrl)
    }

    /** 遥控按键：返回=退出；OK=播放/暂停；左右=±10s；任意键亮状态条 5s。 */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_B -> {
                finish()
                true
            }
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                val st = session.engineState.value
                if (st is EngineState.Playing) session.pause() else session.play()
                showOsd()
                true
            }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> {
                seekBy(-10_000L)
                true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                seekBy(10_000L)
                true
            }
            else -> {
                showOsd()
                super.onKeyDown(keyCode, event)
            }
        }
    }

    private fun seekBy(deltaMs: Long) {
        val pos = when (val s = session.engineState.value) {
            is EngineState.Playing -> s.positionMs
            is EngineState.Paused -> s.positionMs
            is EngineState.Buffering -> s.positionMs
            else -> 0L
        }
        session.seekTo(pos + deltaMs)
        showOsd()
    }

    /** 状态条显示当前进度，5 秒无操作隐藏。 */
    @SuppressLint("SetTextI18n")
    private fun showOsd() {
        val s = session.engineState.value
        val pos = when (s) {
            is EngineState.Playing -> s.positionMs
            is EngineState.Paused -> s.positionMs
            is EngineState.Buffering -> s.positionMs
            else -> 0L
        }
        val dur = when (s) {
            is EngineState.Playing -> s.durationMs
            is EngineState.Paused -> s.durationMs
            else -> 0L
        }
        statusText.text = "${formatTime(pos)}" + if (dur > 0) " / ${formatTime(dur)}" else ""
        osdJob?.cancel()
        osdJob = lifecycleScope.launch {
            delay(5_000)
            statusText.text = ""
        }
    }

    override fun onDestroy() {
        session.close()
        // smbHelper 为进程级共享（PlaybackService），此处不 stop
        super.onDestroy()
    }

    private fun MpvEngine.asEngineHandle(): EngineHandle = object : EngineHandle {
        override val state get() = this@asEngineHandle.state
        override fun attach(surface: Any) = this@asEngineHandle.attach(surface as android.view.Surface)
        override fun detach() = this@asEngineHandle.detach()
        override fun load(url: String, options: PlaybackOptions) = this@asEngineHandle.load(url, options)
        override fun play() = this@asEngineHandle.play()
        override fun pause() = this@asEngineHandle.pause()
        override fun seekTo(positionMs: Long) = this@asEngineHandle.seekTo(positionMs)
        override fun release() = this@asEngineHandle.release()
    }

    private fun formatTime(ms: Long): String {
        val totalSec = ms / 1000
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    companion object {
        const val EXTRA_URL = "url"

        fun intentArgs(url: String) = url
    }
}

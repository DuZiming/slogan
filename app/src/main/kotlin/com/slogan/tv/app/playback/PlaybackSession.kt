package com.slogan.tv.app.playback

import android.util.Log
import com.slogan.tv.player.engine.EngineState
import com.slogan.tv.player.engine.PlaybackOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "PlaybackSession"

/**
 * 播放会话状态（UI 引导文案的数据源；Started 之后由 EngineState 接管）。
 */
sealed interface PlaybackStatus {
    data object Idle : PlaybackStatus
    data object CreatingEngine : PlaybackStatus
    data object WaitingSurface : PlaybackStatus
    data object Starting : PlaybackStatus
    data object Started : PlaybackStatus
    data class Error(val message: String) : PlaybackStatus
}

/**
 * 引擎操作端口：生产实现适配 MpvEngine（attach 的 Any 在 Compose 层就是 Surface），
 * 测试用 Fake。把 Surface 抽象成 Any 使编排逻辑可纯 JVM 测试。
 */
interface EngineHandle {
    val state: StateFlow<EngineState>
    fun attach(surface: Any)
    fun detach()
    fun load(url: String, options: PlaybackOptions)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun release()
}

/**
 * 一次播放的生命周期编排（A55 资源竞争修复的核心）：
 *
 * - 引擎创建在后台线程（不占主线程，Compose 首帧/重组不被阻塞）；
 * - 引擎与 Surface 双就绪（无论先后）才 attach → resolve → load，各恰好一次；
 * - Surface 销毁/重建只 detach/重附，不重复 load；
 * - close() 之后才完成创建的引擎立即释放——native 引擎绝不泄漏（快速进出播放页）。
 *
 * 线程模型：`logicDispatcher = bgDispatcher.limitedParallelism(1)` 单线程串行持有
 * 全部可变状态；引擎创建跑在独立 rootScope（close 不取消它，靠 NonCancellable
 * 注册/释放收尾）。每阶段打点耗时日志，供 A55 实测定位。
 */
class PlaybackSession(
    bgDispatcher: CoroutineDispatcher,
    private val createEngine: suspend () -> EngineHandle,
    private val resolveUrl: suspend (String) -> String,
    private val options: PlaybackOptions,
) {
    private val logicDispatcher = bgDispatcher.limitedParallelism(1)
    private val rootScope = CoroutineScope(SupervisorJob() + bgDispatcher)
    private val logicScope = CoroutineScope(SupervisorJob() + logicDispatcher)

    private val _status = MutableStateFlow<PlaybackStatus>(PlaybackStatus.Idle)
    val status: StateFlow<PlaybackStatus> = _status.asStateFlow()

    private val _engineState = MutableStateFlow<EngineState>(EngineState.Idle)
    val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    // 以下字段只在 logicDispatcher 上读写（start 在任何 launch 之前赋值，借助
    // launch 的 happens-before 保证可见）
    private var engine: EngineHandle? = null
    private var surface: Any? = null
    private var playUrl: String? = null
    private var loadedOnce = false
    private var closed = false
    private var startAtMs = 0L

    /** 开始一次播放。立即返回；引导过程经 [status] 观察。 */
    fun start(playUrl: String) {
        this.playUrl = playUrl
        this.startAtMs = System.currentTimeMillis()
        _status.value = PlaybackStatus.CreatingEngine

        rootScope.launch {
            val handle = try {
                Log.d(TAG, "engine creation begin")
                val t = System.currentTimeMillis()
                val h = createEngine()
                Log.d(TAG, "engine created in ${System.currentTimeMillis() - t}ms")
                h
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _status.value = PlaybackStatus.Error(e.message ?: "引擎创建失败")
                return@launch
            }
            // 引擎已创建：注册或释放必须二选一地执行（防 native 泄漏），不可被取消打断
            withContext(logicDispatcher + NonCancellable) {
                if (closed) {
                    runCatching { handle.release() }
                    Log.d(TAG, "engine released (closed during creation)")
                } else {
                    engine = handle
                    Log.d(TAG, "engine ready ${System.currentTimeMillis() - startAtMs}ms after start")
                    logicScope.launch {
                        handle.state.collect { _engineState.value = it }
                    }
                    maybeStartLocked()
                }
            }
        }
    }

    /** Surface 可用（TextureView 回调）。可早于或晚于引擎就绪。 */
    fun onSurfaceAvailable(surface: Any) {
        logicScope.launch {
            if (closed) return@launch
            this@PlaybackSession.surface = surface
            val eng = engine ?: return@launch
            if (loadedOnce) {
                Log.d(TAG, "surface recreated -> re-attach")
                eng.attach(surface)
            } else {
                maybeStartLocked()
            }
        }
    }

    /** Surface 销毁：detach 但保持装载状态。 */
    fun onSurfaceDestroyed() {
        logicScope.launch {
            if (closed || surface == null) return@launch
            surface = null
            engine?.detach()
        }
    }

    /** OSD 操作（主线程安全）。 */
    fun play() = logicScope.launch { engine?.play() }

    fun pause() = logicScope.launch { engine?.pause() }

    fun seekTo(positionMs: Long) = logicScope.launch { engine?.seekTo(positionMs) }

    /** 结束会话：释放引擎、停后续工作。之后才完成创建的引擎会在完成瞬间自我释放。 */
    fun close() {
        logicScope.launch {
            if (closed) return@launch
            closed = true
            engine?.let { runCatching { it.release() } }
            engine = null
            logicScope.cancel()
            Log.d(TAG, "session closed")
        }
    }

    /** 只在 logicDispatcher 上调用。双就绪则发车。 */
    private fun maybeStartLocked() {
        val eng = engine ?: return
        val srf = surface ?: run {
            _status.value = PlaybackStatus.WaitingSurface
            return
        }
        val url0 = playUrl ?: return
        logicScope.launch {
            if (closed || loadedOnce) return@launch
            _status.value = PlaybackStatus.Starting
            Log.d(TAG, "attach surface")
            eng.attach(srf)
            val url = try {
                resolveUrl(url0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _status.value = PlaybackStatus.Error("解析播放地址失败: ${e.message}")
                return@launch
            }
            if (closed) return@launch
            engine?.load(url, options)
            loadedOnce = true
            _status.value = PlaybackStatus.Started
            Log.d(TAG, "loadfile issued ${System.currentTimeMillis() - startAtMs}ms after start")
        }
    }
}

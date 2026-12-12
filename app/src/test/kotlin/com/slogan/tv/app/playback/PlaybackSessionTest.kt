package com.slogan.tv.app.playback

import com.slogan.tv.player.engine.EngineState
import com.slogan.tv.player.engine.PlaybackOptions
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * PlaybackSession 编排器（播放页资源竞争修复的可测核心）：
 * 引擎创建在后台线程、引擎与 Surface 双就绪后 attach→resolve→load 各恰好一次、
 * Surface 重建只重附不重载、close 兜底释放（快速进出播放页不泄漏 native 引擎）。
 */
class PlaybackSessionTest {

    private class FakeEngine : EngineHandle {
        val attached = mutableListOf<Any>()
        val detachCount = AtomicInteger()
        val loaded = mutableListOf<String>()
        var released = false

        override val state = MutableStateFlow<EngineState>(EngineState.Idle)

        override fun attach(surface: Any) {
            attached += surface
        }

        override fun detach() {
            detachCount.incrementAndGet()
        }

        override fun load(url: String, options: PlaybackOptions) {
            loaded += url
        }

        override fun play() = Unit
        override fun pause() = Unit
        override fun seekTo(positionMs: Long) = Unit

        override fun release() {
            released = true
        }
    }

    private fun session(
        dispatcher: kotlinx.coroutines.CoroutineDispatcher,
        createEngine: suspend () -> EngineHandle,
        resolveUrl: suspend (String) -> String = { it },
    ) = PlaybackSession(
        bgDispatcher = dispatcher,
        createEngine = createEngine,
        resolveUrl = resolveUrl,
        options = PlaybackOptions(hwdec = true),
    )

    @Test
    fun start_is_non_blocking_and_reports_creating_engine() = runTest {
        val gate = Channel<Unit>()
        val s = session(
            StandardTestDispatcher(testScheduler),
            createEngine = { gate.receive(); FakeEngine() },
        )

        val t0 = System.nanoTime()
        s.start("电影/a.mkv")
        val startReturnMs = (System.nanoTime() - t0) / 1_000_000

        assertTrue(startReturnMs < 100, "start() 必须立即返回，实际 ${startReturnMs}ms")
        assertEquals(PlaybackStatus.CreatingEngine, s.status.value)
        gate.close()
    }

    @Test
    fun engine_first_surface_later_attaches_resolves_loads_once() = runTest {
        val fake = FakeEngine()
        val resolvedUrls = mutableListOf<String>()
        val s = session(
            StandardTestDispatcher(testScheduler),
            createEngine = { fake },
            resolveUrl = { path ->
                resolvedUrls += path
                "http://127.0.0.1:9981/$path"
            },
        )

        s.start("电影/测试片.mkv")
        advanceUntilIdle()
        assertEquals(PlaybackStatus.WaitingSurface, s.status.value)
        assertTrue(fake.attached.isEmpty(), "无 Surface 时不得 attach")

        s.onSurfaceAvailable("surface-A")
        advanceUntilIdle()

        assertEquals(listOf<Any>("surface-A"), fake.attached)
        assertEquals(listOf("电影/测试片.mkv"), resolvedUrls, "resolver 收到原始路径")
        assertEquals(listOf("http://127.0.0.1:9981/电影/测试片.mkv"), fake.loaded, "load 收到解析后的 URL")
        assertEquals(1, fake.loaded.size)
        assertEquals(PlaybackStatus.Started, s.status.value)
    }

    @Test
    fun surface_first_engine_later_attaches_and_loads_once() = runTest {
        val fake = FakeEngine()
        val gate = Channel<Unit>()
        val s = session(
            StandardTestDispatcher(testScheduler),
            createEngine = { gate.receive(); fake },
        )

        s.start("电影/b.mkv")
        s.onSurfaceAvailable("surface-A")
        advanceUntilIdle()
        assertTrue(fake.attached.isEmpty(), "引擎未就绪时不得 attach")

        gate.send(Unit) // 引擎创建完成（晚于 surface）
        advanceUntilIdle()

        assertEquals(listOf<Any>("surface-A"), fake.attached)
        assertEquals(listOf("电影/b.mkv"), fake.loaded)
        assertEquals(PlaybackStatus.Started, s.status.value)
    }

    @Test
    fun surface_churn_reattaches_without_reload() = runTest {
        val fake = FakeEngine()
        val s = session(StandardTestDispatcher(testScheduler), createEngine = { fake })

        s.start("电影/c.mkv")
        s.onSurfaceAvailable("surface-A")
        advanceUntilIdle()
        assertEquals(1, fake.loaded.size)

        s.onSurfaceDestroyed()
        advanceUntilIdle()
        assertEquals(1, fake.detachCount.get())

        s.onSurfaceAvailable("surface-B")
        advanceUntilIdle()

        assertEquals(listOf<Any>("surface-A", "surface-B"), fake.attached)
        assertEquals(1, fake.loaded.size, "Surface 重建不得重新 load")
    }

    @Test
    fun close_during_creation_releases_engine_without_attach_or_load() = runTest {
        val fake = FakeEngine()
        val gate = Channel<Unit>()
        val s = session(StandardTestDispatcher(testScheduler), createEngine = { gate.receive(); fake })

        s.start("电影/d.mkv")
        s.onSurfaceAvailable("surface-A")
        s.close()
        gate.send(Unit) // 创建在 close 之后才完成——也必须被释放
        advanceUntilIdle()

        assertTrue(fake.released, "close 后完成的引擎必须立即释放（native 泄漏）")
        assertTrue(fake.attached.isEmpty())
        assertTrue(fake.loaded.isEmpty())
    }

    @Test
    fun close_releases_registered_engine() = runTest {
        val fake = FakeEngine()
        val s = session(StandardTestDispatcher(testScheduler), createEngine = { fake })

        s.start("电影/e.mkv")
        s.onSurfaceAvailable("surface-A")
        advanceUntilIdle()
        s.close()
        advanceUntilIdle()

        assertTrue(fake.released)
    }

    @Test
    fun creation_failure_sets_error_status_and_surface_events_are_noop() = runTest {
        val s = session(
            StandardTestDispatcher(testScheduler),
            createEngine = { throw IllegalStateException("mpv init 失败") },
        )

        s.start("电影/f.mkv")
        advanceUntilIdle()

        val st = s.status.value
        assertTrue(st is PlaybackStatus.Error, "应为 Error，实际 $st")
        assertTrue((st as PlaybackStatus.Error).message.contains("mpv init"))

        s.onSurfaceAvailable("surface-A") // 不得抛异常
        advanceUntilIdle()
    }

    @Test
    fun engine_state_is_forwarded_after_registration() = runTest {
        val fake = FakeEngine()
        val s = session(StandardTestDispatcher(testScheduler), createEngine = { fake })

        s.start("电影/g.mkv")
        advanceUntilIdle()
        assertEquals(EngineState.Idle, s.engineState.value)

        fake.state.value = EngineState.Preparing
        advanceUntilIdle()
        assertEquals(EngineState.Preparing, s.engineState.value)

        s.close()
    }
}

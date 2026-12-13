package com.slogan.tv.app.ui.home

import kotlin.test.Test
import kotlin.test.assertEquals

class PosterInSampleSizeTest {

    @Test
    fun `large poster downsampled to fit target`() {
        // 2000x3000 → 目标 210x315：inSample=8（250x375 仍盖住目标）
        assertEquals(8, posterInSampleSize(2000, 3000, 210, 315))
    }

    @Test
    fun `small poster not sampled`() {
        assertEquals(1, posterInSampleSize(300, 450, 210, 315))
    }

    @Test
    fun `exact fit not sampled`() {
        assertEquals(1, posterInSampleSize(210, 315, 210, 315))
    }

    @Test
    fun `extreme wide banner not sampled when height already below target`() {
        // 8000x400 横幅：高 400 < 2x315，再采样只会更糊 → 不采样（Android 官方双维规则）
        assertEquals(1, posterInSampleSize(8000, 400, 210, 315))
    }

    @Test
    fun `zero or negative target falls back to raw decode`() {
        assertEquals(1, posterInSampleSize(2000, 3000, 0, 0))
    }
}

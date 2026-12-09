package com.BeeByte.app.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class WavySliderMathTest {

    @Test
    fun `snap rounds cleanly onto step grid and respects endpoints`() {
        assertEquals(20f, SliderSnapMath.snap(18f, 0f, 100f, 5f), 0.001f)
        assertEquals(100f, SliderSnapMath.snap(99.5f, 0f, 100f, 2f), 0.001f)
        assertEquals(180f, SliderSnapMath.snap(100f, 180f, 900f, 20f), 0.001f)
        assertEquals(420f, SliderSnapMath.snap(418f, 180f, 900f, 20f), 0.001f)
    }

    @Test
    fun `fractionOf normalizes values within closed float range`() {
        assertEquals(0f, SliderSnapMath.fractionOf(-10f, 0f..100f), 0.001f)
        assertEquals(0.5f, SliderSnapMath.fractionOf(0f, -120f..120f), 0.001f)
        assertEquals(1f, SliderSnapMath.fractionOf(150f, 50f..150f), 0.001f)
    }
}

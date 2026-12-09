package com.BeeByte.app.core.events

import org.junit.Assert.assertEquals
import org.junit.Test

class FlashlightStrengthMapperTest {

    @Test
    fun `percent maps cleanly to multi-level hardware torch range`() {
        assertEquals(0, FlashlightStrengthMapper.percentToStrengthLevel(0, maxLevel = 45))
        assertEquals(1, FlashlightStrengthMapper.percentToStrengthLevel(1, maxLevel = 45))
        assertEquals(23, FlashlightStrengthMapper.percentToStrengthLevel(50, maxLevel = 45))
        assertEquals(45, FlashlightStrengthMapper.percentToStrengthLevel(100, maxLevel = 45))
    }

    @Test
    fun `binary torch hardware maps any positive percent to level 1`() {
        assertEquals(0, FlashlightStrengthMapper.percentToStrengthLevel(0, maxLevel = 1))
        assertEquals(1, FlashlightStrengthMapper.percentToStrengthLevel(35, maxLevel = 1))
        assertEquals(100, FlashlightStrengthMapper.strengthLevelToPercent(1, maxLevel = 1))
    }

    @Test
    fun `hardware strength level maps back to 0-100 percent`() {
        assertEquals(0, FlashlightStrengthMapper.strengthLevelToPercent(0, maxLevel = 10))
        assertEquals(50, FlashlightStrengthMapper.strengthLevelToPercent(5, maxLevel = 10))
        assertEquals(100, FlashlightStrengthMapper.strengthLevelToPercent(10, maxLevel = 10))
    }
}

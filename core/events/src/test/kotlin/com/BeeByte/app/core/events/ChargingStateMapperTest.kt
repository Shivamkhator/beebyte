package com.BeeByte.app.core.events

import android.os.BatteryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargingStateMapperTest {

    @Test
    fun `battery percentage clamps cleanly to 0-100`() {
        assertEquals(75, ChargingStateMapper.computeBatteryPercent(level = 75, scale = 100))
        assertEquals(50, ChargingStateMapper.computeBatteryPercent(level = 25, scale = 50))
        assertEquals(0, ChargingStateMapper.computeBatteryPercent(level = -1, scale = 100))
        assertEquals(100, ChargingStateMapper.computeBatteryPercent(level = 120, scale = 100))
    }

    @Test
    fun `plugged flags resolve expected charging labels`() {
        assertFalse(ChargingStateMapper.isPlugged(0))
        assertTrue(ChargingStateMapper.isPlugged(BatteryManager.BATTERY_PLUGGED_USB))
        assertEquals("USB Charging", ChargingStateMapper.resolveSourceLabel(BatteryManager.BATTERY_PLUGGED_USB))
        assertEquals("Charging", ChargingStateMapper.resolveSourceLabel(BatteryManager.BATTERY_PLUGGED_AC))
        assertEquals(
            "Wireless Charging",
            ChargingStateMapper.resolveSourceLabel(BatteryManager.BATTERY_PLUGGED_WIRELESS)
        )
    }

    @Test
    fun `telemetry computes voltage watts and celsius accurately`() {
        val volts = ChargingStateMapper.computeVoltageVolts(3800)
        assertEquals(3.8f, volts ?: 0f, 0.01f)
        val temp = ChargingStateMapper.computeTemperatureCelsius(370)
        assertEquals(37.0f, temp ?: 0f, 0.01f)
        val wattsMicroAmps = ChargingStateMapper.computeWatts(868_421, volts)
        assertEquals(3.3f, wattsMicroAmps ?: 0f, 0.05f)
    }
}

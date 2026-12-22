package com.gregoriogalante.carta

import com.gregoriogalante.carta.WarmLightSchedule.DAY_KELVIN
import com.gregoriogalante.carta.WarmLightSchedule.NIGHT_KELVIN
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WarmLightScheduleTest {

    private fun kelvinAt(hour: Int, minute: Int = 0) = WarmLightSchedule.kelvinAt(LocalTime.of(hour, minute))

    @Test
    fun `always mode keeps the evening warmth all day`() {
        assertEquals(NIGHT_KELVIN, WarmLightSchedule.kelvinAt(LocalTime.of(12, 0), WarmLightMode.ALWAYS))
        assertEquals(NIGHT_KELVIN, WarmLightSchedule.kelvinAt(LocalTime.of(7, 0), WarmLightMode.ALWAYS))
    }

    @Test
    fun `is neutral by day and warm at night`() {
        assertEquals(DAY_KELVIN, kelvinAt(12))
        assertEquals(DAY_KELVIN, kelvinAt(8))
        assertEquals(DAY_KELVIN, kelvinAt(19))
        assertEquals(NIGHT_KELVIN, kelvinAt(21))
        assertEquals(NIGHT_KELVIN, kelvinAt(23, 59))
        assertEquals(NIGHT_KELVIN, kelvinAt(3))
        assertEquals(NIGHT_KELVIN, kelvinAt(6))
    }

    @Test
    fun `ramps halfway through evening and morning`() {
        assertEquals(3500, kelvinAt(20))
        assertEquals(3500, kelvinAt(7))
    }

    @Test
    fun `warmth goes from day to evening`() {
        assertEquals(0f, WarmLightSchedule.warmthAt(LocalTime.of(12, 0), WarmLightMode.GRADUAL), 0f)
        assertEquals(0.5f, WarmLightSchedule.warmthAt(LocalTime.of(20, 0), WarmLightMode.GRADUAL), 0f)
        assertEquals(1f, WarmLightSchedule.warmthAt(LocalTime.of(12, 0), WarmLightMode.ALWAYS), 0f)
    }
}

package com.gregoriogalante.carta

import java.time.Duration
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Warm light through the day: close to paper-neutral by day, warmer like a reading lamp in the
 * evening, when blue light disturbs sleep the most. Changes are gradual, in small steps.
 */
object WarmLightSchedule {

    const val DAY_KELVIN = 4000
    const val NIGHT_KELVIN = 3000

    private val EVENING_START: LocalTime = LocalTime.of(19, 0)
    private val MORNING_START: LocalTime = LocalTime.of(6, 0)
    private val RAMP: Duration = Duration.ofHours(2)
    private const val KELVIN_STEP = 100

    /** Kelvin for [time]; [WarmLightMode.ALWAYS] stays at the evening warmth all day. */
    fun kelvinAt(time: LocalTime, mode: WarmLightMode = WarmLightMode.GRADUAL): Int {
        if (mode == WarmLightMode.ALWAYS) return NIGHT_KELVIN
        val warmth = when {
            time in EVENING_START..EVENING_START + RAMP -> fraction(EVENING_START, time)
            time in MORNING_START..MORNING_START + RAMP -> 1 - fraction(MORNING_START, time)
            time > EVENING_START || time < MORNING_START -> 1f
            else -> 0f
        }
        val kelvin = DAY_KELVIN - (DAY_KELVIN - NIGHT_KELVIN) * warmth
        return (kelvin / KELVIN_STEP).roundToInt() * KELVIN_STEP
    }

    /** 0 at the daytime color, 1 at the evening one. */
    fun warmthAt(time: LocalTime, mode: WarmLightMode) =
        (DAY_KELVIN - kelvinAt(time, mode)).toFloat() / (DAY_KELVIN - NIGHT_KELVIN)

    private fun fraction(start: LocalTime, time: LocalTime) =
        Duration.between(start, time).toMinutes().toFloat() / RAMP.toMinutes()
}

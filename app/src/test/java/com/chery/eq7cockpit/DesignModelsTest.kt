package com.chery.eq7cockpit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignModelsTest {
    @Test fun tripConsumptionFromSocDrop() {
        val v = TripMath.consumption(90, 80, 50.0, 67.1f)
        assertEquals(13.42f, v!!, 0.01f)
        assertNull(TripMath.consumption(90, 80, 0.5, 67.1f))
        assertNull(TripMath.consumption(null, 80, 50.0, 67.1f))
        assertNull(TripMath.consumption(80, 85, 50.0, 67.1f))
        assertNull(TripMath.consumption(90, 80, 50.0, null))
    }

    @Test fun instantConsumptionNeedsRealMovement() {
        assertEquals(22.5f, Telemetry(speed = 80, power = 18).instantConsumption!!, 0.01f)
        assertNull(Telemetry(speed = 3, power = 18).instantConsumption)
        assertNull(Telemetry(speed = 80, power = null).instantConsumption)
    }

    @Test fun consumptionHistoryKeepsLastPoints() {
        val h = ConsumptionHistory(50)
        repeat(80) { h.add(it.toFloat() / 10f) }
        h.add(Float.NaN)
        assertEquals(50, h.snapshot().size)
    }

    @Test fun weatherLabels() {
        val w = WeatherState(24, 0, 15)
        assertEquals("مشمس", w.conditionAr())
        assertEquals("Sunny", w.conditionEn())
        assertEquals("ممتازة", w.aqiLabelAr())
        assertNull(WeatherState().conditionAr())
    }

    @Test fun newVoiceCommands() {
        assertEquals(VoiceCommand.SetClimate(21), VoiceCommandParser.parse("اضبط المكيف على 21"))
        assertEquals(VoiceCommand.FindCharger, VoiceCommandParser.parse("ابحث عن أقرب محطة شحن سريع"))
        assertEquals(VoiceCommand.OpenRadio, VoiceCommandParser.parse("تشغيل الراديو"))
        assertEquals(VoiceCommand.BatteryStatus, VoiceCommandParser.parse("ما حالة البطارية"))
    }

    @Test fun overspeedMarginIsConfigurable() {
        val old = Overspeed.margin
        try {
            Overspeed.margin = 5
            assertEquals(false, Overspeed.isOver(84, 80))
            assertEquals(true, Overspeed.isOver(86, 80))
        } finally {
            Overspeed.margin = old
        }
    }

    @Test fun demoTripsMatchDesign() {
        val list = DemoTrips.list(1_700_000_000_000L, true)
        assertEquals(4, list.size)
        assertEquals(22.4, list[0].distanceKm, 0.001)
        assertEquals(36, list[0].track.size)
        assertTrue(DemoTrips.speedMax(list[0].track) <= 94)
        assertTrue(list.all { it.isSimulated })
    }
}

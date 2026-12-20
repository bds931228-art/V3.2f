package com.chery.eq7cockpit

import android.location.Location
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.roundToInt

data class Telemetry(
    val speed: Int? = null,
    val soc: Int? = null,
    val range: Int? = null,
    val power: Int? = null,
    val gear: String? = null,
    val outsideTempC: Int? = null,
    val tires: List<Float?> = List(4) { null },
    val source: String = "--",
    val vhalTsrLimit: Int? = null,
    /** Battery energy (Wh) and capacity (Wh) when the car exposes them: used for kWh / consumption maths. */
    val batteryLevelWh: Float? = null,
    val batteryCapacityWh: Float? = null,
    val odometerKm: Int? = null
) {
    val batteryKwh: Float? get() = batteryLevelWh?.let { it / 1000f }
    val capacityKwh: Float? get() = batteryCapacityWh?.let { it / 1000f }

    /** Instantaneous consumption in kWh/100km; only meaningful while really moving. */
    val instantConsumption: Float?
        get() {
            val kw = power ?: return null
            val v = speed ?: return null
            return if (v >= 5) kw * 100f / v else null
        }
}

data class AdasState(
    val ldwLeft: Boolean = false,
    val ldwRight: Boolean = false,
    val lkaActive: Boolean = false,
    val bsdLeft: Boolean = false,
    val bsdRight: Boolean = false,
    val accActive: Boolean = false,
    val accSetSpeed: Int = 90,
    val followBars: Int = 2,
    val fcwWarning: Boolean = false,
    val leadCarDistanceM: Int? = null,
    val previewMode: Boolean = true,
    val vhalHintsCount: Int = 0,
    val aebReady: Boolean = false,
    val tsrOn: Boolean = false
)

/** GPS course is only meaningful while actually moving. */
fun headingOf(l: Location): Float? =
    if (l.hasBearing() && l.hasSpeed() && l.speed >= 3f) l.bearing else null

fun fresh(l: Location) = SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos <= 3_000_000_000L

fun readTelemetry(p: CarProbe, loc: Location?, mode: Int): Telemetry {
    if (mode == 2) return Telemetry(
        speed = Demo.SPEED,
        soc = Demo.SOC,
        range = Demo.RANGE_KM,
        power = Demo.POWER_KW,
        gear = "D",
        outsideTempC = Demo.OUTSIDE_C,
        tires = listOf(2.3f, 2.3f, 2.3f, 2.3f),
        source = "محاكاة",
        vhalTsrLimit = null,
        batteryLevelWh = Demo.BATTERY_KWH * 1000f,
        batteryCapacityWh = Demo.CAPACITY_KWH * 1000f,
        odometerKm = Demo.ODOMETER_KM
    )
    fun f(id: Int, area: Int = 0) = p.value(id, Float::class.javaObjectType, area) as? Float
    val car = f(0x11600207)?.let { abs(Units.msToKmh(it)) }
    val gps = if (mode == 0) loc?.takeIf { fresh(it) && it.hasSpeed() }?.let { Units.msToKmh(it.speed) } else null
    val level = f(0x11600309)
    val capacity = f(0x11600106)
    val gear = when (p.value(0x11400400, Int::class.javaObjectType) as? Int) {
        4 -> "P"; 2 -> "R"; 1 -> "N"; 8 -> "D"; else -> null
    }
    val temp = f(0x11600703)?.roundToInt()
    return Telemetry(
        speed = (car ?: gps)?.roundToInt(),
        soc = if (level != null && capacity != null) Units.batteryPercent(level, capacity)?.roundToInt() else null,
        range = f(0x11600308)?.let { Units.mToKm(it).roundToInt() },
        power = f(0x1160030C)?.let { Units.mwToKw(it).roundToInt() },
        gear = gear,
        outsideTempC = temp,
        tires = listOf(1, 2, 4, 8).map { a -> f(0x17600309, a)?.let { (Units.kpaToBar(it) * 10).roundToInt() / 10f } },
        source = if (car != null) "السيارة" else if (gps != null) "GPS" else "--",
        vhalTsrLimit = p.readTsrSpeedLimit(),
        batteryLevelWh = level,
        batteryCapacityWh = capacity,
        odometerKm = f(0x11600204)?.roundToInt()
    )
}

/**
 * Values shown ONLY in "simulation" mode so the UI can be reviewed exactly as designed.
 * Real modes never use these numbers: anything the car does not expose shows "--".
 */
object Demo {
    const val SPEED = 80
    const val SOC = 84
    const val RANGE_KM = 412
    const val POWER_KW = 18
    const val OUTSIDE_C = 24
    const val CAPACITY_KWH = 67.1f
    const val BATTERY_KWH = 56.4f
    const val ODOMETER_KM = 12450
    const val NEXT_DEST_AR = "المنزل"
    const val NEXT_DEST_EN = "Home"
    const val NEXT_DEST_KM = 18
    const val ROAD_AR = "طريق الملك فهد"
    const val ROAD_EN = "King Fahd Road"
    const val STREET_LIMIT = 80
}

/** Turn-by-turn guidance card data (only provided by a route engine or by the simulation). */
data class Guidance(
    val turnDistanceM: Int,
    val roadAr: String,
    val roadEn: String,
    val etaClock: String,
    val etaMinutes: Int,
    val remainingKm: Float
)

val DemoGuidance = Guidance(400, Demo.ROAD_AR, Demo.ROAD_EN, "12:45", 22, 18.4f)

data class WeatherState(
    val tempC: Int? = null,
    /** WMO weather code (0 = clear sky, 1-3 = cloudy, 45+ = fog, 51+ = rain...). */
    val code: Int? = null,
    /** European AQI (0-20 excellent, 20-40 good, ...). */
    val aqi: Int? = null
) {
    fun conditionAr(): String? {
        val c = code ?: return null
        return when {
            c <= 1 -> "مشمس"
            c <= 3 -> "غائم جزئياً"
            c == 45 || c == 48 -> "ضباب"
            c in 51..67 -> "أمطار"
            c in 71..77 -> "ثلوج"
            c in 80..82 -> "زخات مطر"
            c >= 95 -> "عاصف"
            else -> "غائم"
        }
    }

    fun conditionEn(): String? {
        val c = code ?: return null
        return when {
            c <= 1 -> "Sunny"
            c <= 3 -> "Partly cloudy"
            c == 45 || c == 48 -> "Fog"
            c in 51..67 -> "Rain"
            c in 71..77 -> "Snow"
            c in 80..82 -> "Showers"
            c >= 95 -> "Thunderstorm"
            else -> "Cloudy"
        }
    }

    fun aqiLabelAr(): String? {
        val a = aqi ?: return null
        return when {
            a <= 20 -> "ممتازة"
            a <= 40 -> "جيدة"
            a <= 60 -> "متوسطة"
            else -> "ضعيفة"
        }
    }

    fun aqiLabelEn(): String? {
        val a = aqi ?: return null
        return when {
            a <= 20 -> "Excellent"
            a <= 40 -> "Good"
            a <= 60 -> "Moderate"
            else -> "Poor"
        }
    }
}

/** Rolling consumption samples (kWh/100km) for the energy chart. */
class ConsumptionHistory(private val maxPoints: Int = 50) {
    private val data = ArrayDeque<Float>()
    fun add(v: Float) {
        if (v.isNaN() || v.isInfinite()) return
        data.addLast(v.coerceIn(-30f, 60f))
        while (data.size > maxPoints) data.removeFirst()
    }
    fun snapshot(): List<Float> = data.toList()
    val average: Float? get() = if (data.isEmpty()) null else data.sum() / data.size
}

object TripMath {
    /** kWh/100km from the SOC drop of a trip; null when the inputs are not trustworthy. */
    fun consumption(startSoc: Int?, endSoc: Int?, distanceKm: Double, capacityKwh: Float?): Float? {
        if (startSoc == null || endSoc == null || capacityKwh == null || capacityKwh <= 0f) return null
        if (distanceKm < 1.0) return null
        val used = (startSoc - endSoc) / 100f * capacityKwh
        if (used <= 0f) return null
        return (used / distanceKm * 100.0).toFloat()
    }
}

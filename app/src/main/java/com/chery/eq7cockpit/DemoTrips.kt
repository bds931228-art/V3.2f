package com.chery.eq7cockpit

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Demo trips shown ONLY in simulation mode (they match the approved design screens). */
object DemoTrips {
    /** Route polyline (0..1 box) of the "work" trip, start → destination. */
    private val route = listOf(
        0.30 to 0.40, 0.31 to 0.50, 0.20 to 0.64, 0.17 to 0.74, 0.24 to 0.82,
        0.46 to 0.84, 0.55 to 0.78, 0.54 to 0.66, 0.42 to 0.64, 0.40 to 0.50,
        0.55 to 0.44, 0.70 to 0.36, 0.92 to 0.22
    )

    private fun routePoint(f: Double): Pair<Double, Double> {
        val seg = f.coerceIn(0.0, 1.0) * (route.size - 1)
        val i = seg.toInt().coerceAtMost(route.size - 2)
        val k = seg - i
        val a = route[i]
        val b = route[i + 1]
        return (a.first + (b.first - a.first) * k) to (a.second + (b.second - a.second) * k)
    }

    private fun workTrack(minutes: Int): List<TrackPoint> = (0..minutes).map { i ->
        val f = i.toDouble() / minutes
        val speed = (46 + 30 * sin(f * 2 * PI * 1.6 + 0.6) + 14 * sin(f * 2 * PI * 4.1)).coerceIn(0.0, 94.0)
        val edge = if (f < 0.04 || f > 0.96) 0.2 else 1.0
        val power = (14 + 22 * sin(f * 2 * PI * 1.6 + 0.2) + 8 * sin(f * 2 * PI * 4.1 + 1.0)) * edge
        val (x, y) = routePoint(f)
        TrackPoint(
            tSec = i * 60,
            speedKmh = (speed * edge).toInt(),
            powerKw = power.coerceIn(-20.0, 40.0).toInt(),
            lat = 24.60 + (1.0 - y) * 0.06,
            lon = 46.60 + x * 0.09
        )
    }

    fun list(now: Long, isArabic: Boolean): List<TripRecord> {
        val day = 86_400_000L
        fun rec(id: Int, title: String, agoMs: Long, km: Double, min: Int, kwh: Float, max: Int, avg: Int, track: List<TrackPoint>) =
            TripRecord(
                id = now - agoMs - id,
                startMs = now - agoMs - min * 60_000L,
                endMs = now - agoMs,
                distanceKm = km,
                maxSpeedKmh = max,
                avgSpeedKmh = avg,
                startSoc = null,
                endSoc = null,
                isSimulated = true,
                note = "محاكاة / Demo",
                title = title,
                track = track,
                kwhPer100 = kwh
            )
        return listOf(
            rec(1, if (isArabic) "رحلة اليوم (العمل)" else "Today (Work)", 3_600_000L, 22.4, 35, 13.8f, 94, 38, workTrack(35)),
            rec(2, if (isArabic) "أمس (المساء)" else "Yesterday (Evening)", day + 2 * 3_600_000L, 14.2, 22, 14.5f, 78, 39, emptyList()),
            rec(3, if (isArabic) "16 ديسمبر (رحلة طريق)" else "Dec 16 (Road trip)", 3 * day, 120.5, 105, 15.2f, 118, 69, emptyList()),
            rec(4, if (isArabic) "15 ديسمبر" else "Dec 15", 4 * day, 8.7, 15, 13.2f, 62, 35, emptyList())
        )
    }

    /** Current-trip summary tiles of the trips screen (simulation only). */
    const val CUR_CONSUMPTION = 14.1f
    const val CUR_MAX = 102
    const val CUR_AVG = 56
    const val CUR_MIN = 52
    const val CUR_KM = 48.6f
    const val EFFICIENCY = 92
    const val CO2_KG = 412

    fun speedMax(track: List<TrackPoint>) = track.maxOfOrNull { abs(it.speedKmh) } ?: 0
}

package com.chery.eq7cockpit

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** One downsampled point of a trip (for the trip-details charts and route). */
data class TrackPoint(
    val tSec: Int,
    val speedKmh: Int,
    val powerKw: Int?,
    val lat: Double?,
    val lon: Double?
)

data class TripRecord(
    val id: Long,
    val startMs: Long,
    val endMs: Long,
    val distanceKm: Double,
    val maxSpeedKmh: Int,
    val avgSpeedKmh: Int,
    val startSoc: Int?,
    val endSoc: Int?,
    val isSimulated: Boolean,
    val note: String = "",
    val title: String = "",
    val track: List<TrackPoint> = emptyList(),
    val kwhPer100: Float? = null
)

object TripCsvFormatter {
    fun format(records: List<TripRecord>): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder("\uFEFF") // UTF-8 BOM for Excel Arabic support
        sb.append("id,start_time,end_time,duration_min,distance_km,max_speed_kmh,avg_speed_kmh,start_soc,end_soc,simulated,note\n")
        for (r in records) {
            val durMin = ((r.endMs - r.startMs).coerceAtLeast(0L)) / 60000.0
            val cleanNote = r.note.replace("\"", "\"\"")
            sb.append(
                "${r.id},\"${df.format(Date(r.startMs))}\",\"${df.format(Date(r.endMs))}\"," +
                    "${"%.1f".format(Locale.US, durMin)},${"%.2f".format(Locale.US, r.distanceKm)}," +
                    "${r.maxSpeedKmh},${r.avgSpeedKmh},${r.startSoc ?: ""},${r.endSoc ?: ""}," +
                    "${r.isSimulated},\"$cleanNote\"\n"
            )
        }
        return sb.toString()
    }
}

class TripLogger(
    private val context: Context,
    private val prefs: SharedPreferences
) {
    private val file = File(context.filesDir, "eq7_trips.json")

    var trips by mutableStateOf<List<TripRecord>>(emptyList())
        private set
    var isRecording by mutableStateOf(false)
        private set
    var autoRecord by mutableStateOf(prefs.getBoolean("trip_auto_record", true))
        private set
    var activeDistanceKm by mutableStateOf(0.0)
        private set
    var activeMaxSpeedKmh by mutableStateOf(0)
        private set
    var activeDurationSec by mutableStateOf(0L)
        private set

    val activeAvgSpeedKmh: Int
        get() = if (speedCount > 0L) (speedSum.toDouble() / speedCount).roundToInt() else 0

    private var activeStartMs: Long = 0L
    private var activeStartSoc: Int? = null
    private var activeIsSimulated: Boolean = false
    private var lastLat: Double? = null
    private var lastLon: Double? = null
    private var lastSampleMs: Long = 0L
    private var speedSum: Long = 0L
    private var speedCount: Long = 0L
    private var stationarySinceMs: Long = 0L
    private val activeTrack = ArrayList<TrackPoint>()
    private var lastTrackSec: Int = -100

    init {
        load()
    }

    fun toggleAutoRecord() {
        autoRecord = !autoRecord
        prefs.edit().putBoolean("trip_auto_record", autoRecord).apply()
    }

    fun startTrip(currentSoc: Int?, isSimulated: Boolean) {
        if (isRecording) return
        val now = System.currentTimeMillis()
        isRecording = true
        activeStartMs = now
        activeStartSoc = currentSoc
        activeIsSimulated = isSimulated
        activeDistanceKm = 0.0
        activeMaxSpeedKmh = 0
        activeDurationSec = 0L
        speedSum = 0L
        speedCount = 0L
        lastLat = null
        lastLon = null
        lastSampleMs = now
        stationarySinceMs = 0L
        activeTrack.clear()
        lastTrackSec = -100
    }

    fun onSample(
        speedKmh: Int?,
        soc: Int?,
        lat: Double?,
        lon: Double?,
        gpsFresh: Boolean,
        isSimulated: Boolean,
        powerKw: Int? = null
    ) {
        val now = System.currentTimeMillis()
        val spd = speedKmh ?: 0

        // Never auto-record simulated runs
        if (!isRecording) {
            if (autoRecord && !isSimulated && spd >= 5) {
                startTrip(soc, false)
            } else {
                return
            }
        }

        val dtMs = (now - lastSampleMs).coerceIn(0L, 10_000L)
        lastSampleMs = now
        activeDurationSec = ((now - activeStartMs) / 1000L).coerceAtLeast(0L)

        var addedKm = 0.0
        if (gpsFresh && lat != null && lon != null && !isSimulated) {
            val pLat = lastLat
            val pLon = lastLon
            if (pLat != null && pLon != null) {
                val d = GeoMath.haversineKm(pLat, pLon, lat, lon)
                // Ignore GPS jitter (<3m) and unrealistic jumps (>1km per tick)
                if (d in 0.003..1.0) addedKm = d
            }
            lastLat = lat
            lastLon = lon
        } else if (dtMs > 0L && spd > 0) {
            // Fallback integration from VHAL speed
            addedKm = spd * (dtMs / 3_600_000.0)
        }

        activeDistanceKm += addedKm
        // Downsample to one track point every ~10 s (max ~720 points per two hours).
        val sec = activeDurationSec.toInt()
        if (sec - lastTrackSec >= 10 && activeTrack.size < 1500) {
            lastTrackSec = sec
            activeTrack.add(TrackPoint(sec, spd, powerKw, if (gpsFresh) lat else null, if (gpsFresh) lon else null))
        }
        if (spd > activeMaxSpeedKmh) activeMaxSpeedKmh = spd
        if (spd > 0) {
            speedSum += spd
            speedCount += 1L
            stationarySinceMs = 0L
        } else if (autoRecord && !activeIsSimulated) {
            if (stationarySinceMs == 0L) stationarySinceMs = now
            else if (now - stationarySinceMs >= 120_000L && activeDistanceKm >= 0.05) {
                stopAndSave(soc)
            }
        }
    }

    fun stopAndSave(currentSoc: Int?) {
        if (!isRecording) return
        val now = System.currentTimeMillis()
        val avg = if (speedCount > 0L) (speedSum.toDouble() / speedCount).roundToInt() else 0
        val rec = TripRecord(
            id = now,
            startMs = activeStartMs,
            endMs = now,
            distanceKm = activeDistanceKm,
            maxSpeedKmh = activeMaxSpeedKmh,
            avgSpeedKmh = avg,
            startSoc = activeStartSoc,
            endSoc = currentSoc,
            isSimulated = activeIsSimulated,
            note = if (activeIsSimulated) "محاكاة / Demo" else "",
            track = activeTrack.toList()
        )
        trips = listOf(rec) + trips
        activeTrack.clear()
        isRecording = false
        activeDistanceKm = 0.0
        activeMaxSpeedKmh = 0
        activeDurationSec = 0L
        save()
    }

    fun addDemoTrip() {
        val now = System.currentTimeMillis()
        val rec = TripRecord(
            id = now,
            startMs = now - 22 * 60_000L,
            endMs = now,
            distanceKm = 16.4,
            maxSpeedKmh = 94,
            avgSpeedKmh = 45,
            startSoc = 82,
            endSoc = 76,
            isSimulated = true,
            note = "محاكاة / Demo"
        )
        trips = listOf(rec) + trips
        save()
    }

    fun clearAll() {
        trips = emptyList()
        save()
    }

    fun exportCsv(): File? {
        return try {
            val out = File(context.getExternalFilesDir(null), "eq7-trips-${System.currentTimeMillis()}.csv")
            out.writeText(TripCsvFormatter.format(trips), Charsets.UTF_8)
            out
        } catch (_: Throwable) {
            null
        }
    }

    private fun load() {
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val list = mutableListOf<TripRecord>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                list += TripRecord(
                    id = o.optLong("id", 0L),
                    startMs = o.optLong("startMs", 0L),
                    endMs = o.optLong("endMs", 0L),
                    distanceKm = o.optDouble("distanceKm", 0.0),
                    maxSpeedKmh = o.optInt("maxSpeedKmh", 0),
                    avgSpeedKmh = o.optInt("avgSpeedKmh", 0),
                    startSoc = if (o.isNull("startSoc")) null else o.optInt("startSoc"),
                    endSoc = if (o.isNull("endSoc")) null else o.optInt("endSoc"),
                    isSimulated = o.optBoolean("isSimulated", false),
                    note = o.optString("note", ""),
                    title = o.optString("title", ""),
                    track = parseTrack(o.optJSONArray("track"))
                )
            }
            trips = list
        } catch (_: Throwable) {
        }
    }

    private fun parseTrack(arr: JSONArray?): List<TrackPoint> {
        if (arr == null) return emptyList()
        val out = ArrayList<TrackPoint>(arr.length())
        for (i in 0 until arr.length()) {
            val a = arr.optJSONArray(i) ?: continue
            // [t, speed, power|null, lat|null, lon|null]
            out += TrackPoint(
                tSec = a.optInt(0),
                speedKmh = a.optInt(1),
                powerKw = if (a.isNull(2)) null else a.optInt(2),
                lat = if (a.isNull(3)) null else a.optDouble(3),
                lon = if (a.isNull(4)) null else a.optDouble(4)
            )
        }
        return out
    }

    private fun trackToJson(track: List<TrackPoint>): JSONArray {
        val arr = JSONArray()
        track.forEach { p ->
            arr.put(JSONArray().apply {
                put(p.tSec)
                put(p.speedKmh)
                put(p.powerKw ?: JSONObject.NULL)
                put(p.lat ?: JSONObject.NULL)
                put(p.lon ?: JSONObject.NULL)
            })
        }
        return arr
    }

    private fun save() {
        try {
            val arr = JSONArray()
            trips.take(200).forEachIndexed { idx, r ->
                arr.put(JSONObject().apply {
                    put("id", r.id)
                    put("startMs", r.startMs)
                    put("endMs", r.endMs)
                    put("distanceKm", r.distanceKm)
                    put("maxSpeedKmh", r.maxSpeedKmh)
                    put("avgSpeedKmh", r.avgSpeedKmh)
                    put("startSoc", r.startSoc ?: JSONObject.NULL)
                    put("endSoc", r.endSoc ?: JSONObject.NULL)
                    put("isSimulated", r.isSimulated)
                    put("note", r.note)
                    put("title", r.title)
                    put("track", trackToJson(if (idx < 30) r.track else emptyList()))
                })
            }
            file.writeText(arr.toString(), Charsets.UTF_8)
        } catch (_: Throwable) {
        }
    }
}

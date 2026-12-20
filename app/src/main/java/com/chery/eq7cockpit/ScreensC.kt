package com.chery.eq7cockpit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chery.eq7cockpit.ui.*
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private fun f1(v: Float) = String.format(Locale.US, "%.1f", v)
private fun f1(v: Double) = String.format(Locale.US, "%.1f", v)

internal fun fmtDuration(min: Int, isArabic: Boolean): String {
    val h = min / 60
    val m = min % 60
    return if (isArabic) {
        if (h > 0) "$h س $m د" else "$min د"
    } else {
        if (h > 0) "${h}h ${m}m" else "$min min"
    }
}

private fun tripMinutes(t: TripRecord) = ((t.endMs - t.startMs) / 60000L).coerceAtLeast(1L).toInt()

private fun tripTitle(t: TripRecord, isArabic: Boolean): String {
    if (t.title.isNotBlank()) return t.title
    val df = SimpleDateFormat("d MMM  HH:mm", if (isArabic) Locale("ar") else Locale.US)
    return df.format(Date(t.startMs))
}

private fun tripConsumption(t: TripRecord, capacityKwh: Float?): Float? =
    t.kwhPer100 ?: TripMath.consumption(t.startSoc, t.endSoc, t.distanceKm, capacityKwh)

@Composable
private fun MiniChip(text: String, icon: ImageVector?, color: Color, onClick: () -> Unit) {
    val p = LocalCockpitPalette.current
    Tile(Modifier.height(30.dp).tap(onClick), radius = 8.dp, border = color.copy(alpha = 0.5f), padding = PaddingValues(horizontal = 10.dp)) {
        Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (icon != null) Ic(icon, 15, color)
            if (text.isNotEmpty()) T(text, 12.5f, p.textPrimary)
        }
    }
}

// ───────────────────────────── TRIPS & MEASUREMENTS ─────────────────────────────

@Composable
fun TripsScreen(ui: CockpitUi, a: CockpitActions) {
    val s = ui.strings
    val trips = remember(ui.sim, s.isArabic, ui.logger.trips) {
        if (ui.sim) DemoTrips.list(System.currentTimeMillis(), s.isArabic) else ui.logger.trips
    }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CurrentTripPanel(ui, Modifier.fillMaxWidth().height(142.dp))
            HistoryPanel(ui, a, trips, Modifier.fillMaxWidth().weight(1f))
        }
        Column(Modifier.width(332.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TelemetryPanel(ui, Modifier.fillMaxWidth().weight(1f))
            WeeklyPanel(ui, trips, Modifier.fillMaxWidth().height(86.dp))
        }
    }
}

@Composable
private fun CurrentTripPanel(ui: CockpitUi, modifier: Modifier) {
    val s = ui.strings
    val lg = ui.logger
    val rec = lg.isRecording
    val cap = ui.t.capacityKwh
    Panel(modifier, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            T(s.t("ملخص الرحلة الحالية", "Current trip summary"), 16.5f, FontWeight.Bold)
            Row(Modifier.fillMaxWidth().height(78.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryTile(s.t("متوسط الاستهلاك", "Avg consumption"), if (ui.sim) f1(DemoTrips.CUR_CONSUMPTION) else "--",
                    s.t("كيلوواط·س/100كم", "kWh/100km"), Modifier.weight(1f))
                SummaryTile(s.t("أقصى سرعة", "Max speed"), if (ui.sim) "${DemoTrips.CUR_MAX}" else if (rec) "${lg.activeMaxSpeedKmh}" else "--",
                    s.speedUnit, Modifier.weight(1f))
                SummaryTile(s.t("متوسط السرعة", "Avg speed"), if (ui.sim) "${DemoTrips.CUR_AVG}" else if (rec) "${lg.activeAvgSpeedKmh}" else "--",
                    s.speedUnit, Modifier.weight(1f))
                SummaryTile(s.t("زمن القيادة", "Drive time"), if (ui.sim) "${DemoTrips.CUR_MIN}" else if (rec) "${lg.activeDurationSec / 60}" else "--",
                    s.t("دقيقة", "min"), Modifier.weight(1f))
                SummaryTile(s.t("المسافة", "Distance"), if (ui.sim) f1(DemoTrips.CUR_KM) else if (rec) f1(lg.activeDistanceKm) else "--",
                    s.kmUnit, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryTile(label: String, value: String, unit: String, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    Tile(modifier.fillMaxHeight(), radius = 10.dp) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            T(label, 12.5f, p.textSecondary)
            T(value, 26, p.textPrimary, FontWeight.Bold)
            T(unit, 11.5f, p.textSecondary)
        }
    }
}

@Composable
private fun HistoryPanel(ui: CockpitUi, a: CockpitActions, trips: List<TripRecord>, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val lg = ui.logger
    val cap = ui.t.capacityKwh
    Panel(modifier, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                T(s.t("سجل الرحلات الأخيرة", "Recent trips"), 16.5f, FontWeight.Bold)
                Ltr {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        MiniChip(
                            if (lg.isRecording) s.stopTrip else s.startTrip,
                            if (lg.isRecording) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                            if (lg.isRecording) p.red else p.accent,
                            if (lg.isRecording) a.onStopTrip else a.onStartTrip
                        )
                        MiniChip("CSV", Icons.Rounded.Download, p.accent, a.onExportTripsCsv)
                        MiniChip(s.t("تلقائي", "Auto"), null, if (lg.autoRecord) p.eco else p.textSecondary, a.onToggleAutoTrip)
                        MiniChip("", Icons.Rounded.DeleteSweep, p.amber, a.onClearTrips)
                    }
                }
            }
            HDivider()
            if (trips.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    T(s.noTripsYet, 14, p.textSecondary, maxLines = 2, align = TextAlign.Center)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(trips, key = { it.id }) { trip ->
                        Column(Modifier.fillMaxWidth().tap { a.onOpenTrip(trip) }) {
                            Row(Modifier.fillMaxWidth().height(42.dp), verticalAlignment = Alignment.CenterVertically) {
                                T(tripTitle(trip, s.isArabic), 16, p.textPrimary, FontWeight.Medium, Modifier.weight(2f))
                                T("${f1(trip.distanceKm)} ${s.kmUnit}", 15, p.textPrimary, modifier = Modifier.weight(1f))
                                T(fmtDuration(tripMinutes(trip), s.isArabic), 15, p.textPrimary, modifier = Modifier.weight(1f))
                                T(
                                    tripConsumption(trip, cap)?.let { f1(it) + s.t(" ك.و.س/100كم", " kWh/100km") } ?: "--",
                                    14.5f, p.textSecondary, modifier = Modifier.weight(1.5f)
                                )
                            }
                            HDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryPanel(ui: CockpitUi, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val odo = ui.t.odometerKm
    Panel(modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            T(s.t("القياسات الفورية (Telemetry)", "Live telemetry"), 16.5f, FontWeight.Bold)
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MeasureTile(
                    Icons.Rounded.Speed, p.eco, s.t("كفاءة القيادة", "Driving efficiency"),
                    if (ui.sim) "${DemoTrips.EFFICIENCY}/100" else "--",
                    if (ui.sim) s.t("(ممتاز)", "(Excellent)") else "", Modifier.weight(1f)
                )
                MeasureTile(
                    Icons.Rounded.AvTimer, p.accent, s.t("عداد المسافة الكلي", "Total odometer"),
                    odo?.let { String.format(Locale.US, "%,d", it) } ?: "--", s.kmUnit, Modifier.weight(1f)
                )
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MeasureTile(
                    Icons.Rounded.Spa, p.eco, s.t("توفير الكربون", "Carbon saved"),
                    if (ui.sim) "${DemoTrips.CO2_KG}" else "--", if (ui.sim) s.t("كجم CO₂ محفوظ", "kg CO₂ saved") else "", Modifier.weight(1f)
                )
                MeasureTile(
                    Icons.Rounded.Memory, p.accent, s.t("القياسات اللحظية", "Instant readings"),
                    if (ui.probe.connected || ui.sim) s.t("VHAL متصل", "VHAL connected") else "VHAL --",
                    s.t("تحديث دوري (10Hz)", "Periodic update (10Hz)"), Modifier.weight(1f), small = true
                )
            }
        }
    }
}

@Composable
private fun MeasureTile(icon: ImageVector, tint: Color, label: String, value: String, sub: String, modifier: Modifier, small: Boolean = false) {
    val p = LocalCockpitPalette.current
    Tile(modifier.fillMaxHeight(), radius = 10.dp) {
        Box(Modifier.fillMaxSize().padding(8.dp)) {
            Ic(Icons.Rounded.Info, 14, p.textSecondary.copy(alpha = 0.7f), Modifier.align(Alignment.TopStart))
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Ic(icon, 26, tint)
                T(label, 12.5f, p.textPrimary, FontWeight.Medium, align = TextAlign.Center)
                T(value, if (small) 12.5f else 21, p.textPrimary, FontWeight.Bold, align = TextAlign.Center)
                if (sub.isNotEmpty()) T(sub, 11, if (small) p.textSecondary else tint, align = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun WeeklyPanel(ui: CockpitUi, trips: List<TripRecord>, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val weekAgo = System.currentTimeMillis() - 7 * 86_400_000L
    val recent = trips.filter { it.endMs >= weekAgo }
    val city = recent.filter { it.avgSpeedKmh < 40 }.sumOf { it.distanceKm }
    val mixed = recent.filter { it.avgSpeedKmh in 40..69 }.sumOf { it.distanceKm }
    val hwy = recent.filter { it.avgSpeedKmh >= 70 }.sumOf { it.distanceKm }
    val parts = if (ui.sim) listOf(0.55, 0.05, 0.40) else listOf(city, mixed, hwy)
    val total = parts.sum()
    Panel(modifier, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            T(s.t("تقرير إحصائيات الأسبوع", "Weekly statistics"), 16, FontWeight.Bold)
            Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)).background(p.hairline)) {
                if (total > 0.0) {
                    listOf(Color(0xFF2E86F6), Color(0xFF5E7392), p.eco).forEachIndexed { i, c ->
                        if (parts[i] > 0.0) Box(Modifier.weight(parts[i].toFloat()).fillMaxHeight().background(c))
                    }
                }
            }
        }
    }
}

// ───────────────────────────── TRIP DETAILS ─────────────────────────────

@Composable
fun TripDetailScreen(ui: CockpitUi, a: CockpitActions, trip: TripRecord?) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    if (trip == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            T(s.t("اختر رحلة من السجل", "Pick a trip from the list"), 16, p.textSecondary)
        }
        return
    }
    val cap = ui.t.capacityKwh
    val minutes = tripMinutes(trip)
    val cons = tripConsumption(trip, cap)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Rtl {
                    Tile(Modifier.height(36.dp).tap { a.onNavigate(Screen.TRIPS) }, radius = 9.dp, padding = PaddingValues(horizontal = 14.dp)) {
                        Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            T(s.t("العودة للسجل", "Back to list"), 14, p.textPrimary)
                            Ic(Icons.Rounded.ArrowForward, 18, p.textPrimary)
                        }
                    }
                }
                T(s.t("تفاصيل الرحلة: ", "Trip details: ") + tripTitle(trip, s.isArabic), 23, p.textPrimary, FontWeight.Bold)
            }
            Tile(Modifier.height(36.dp).tap(a.onExportTripsCsv), radius = 9.dp, padding = PaddingValues(horizontal = 14.dp)) {
                Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ic(Icons.Rounded.Download, 18, p.textPrimary)
                    T(s.t("تصدير السجل", "Export log"), 14, p.textPrimary)
                }
            }
        }
        Ltr {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Rtl {
                        Row(Modifier.fillMaxWidth().height(58.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(Icons.Rounded.Route, s.t("المسافة:", "Distance:"), "${f1(trip.distanceKm)} ${s.kmUnit}", Modifier.weight(1f))
                            StatTile(Icons.Rounded.Schedule, s.t("المدة:", "Duration:"), fmtDuration(minutes, s.isArabic), Modifier.weight(1f))
                            StatTile(Icons.Rounded.Spa, s.t("المتوسط:", "Average:"), cons?.let { f1(it) + s.t(" ك.و.س", " kWh") } ?: "--", Modifier.weight(1f))
                            StatTile(Icons.Rounded.Speed, s.t("السرعة القصوى", "Max speed"), "${trip.maxSpeedKmh} ${s.speedUnit}", Modifier.weight(1f))
                        }
                    }
                    val speeds = trip.track.map { it.speedKmh.toFloat() }
                    val powers = trip.track.map { (it.powerKw ?: 0).toFloat() }
                    val yMaxSpeed = (kotlin.math.ceil(max(90f, (speeds.maxOrNull() ?: 0f)) / 30f) * 30f)
                    ChartPanel(
                        s.t("السرعة خلال الرحلة (كم/س)", "Speed during trip (km/h)"), Icons.Rounded.Speed,
                        speeds, 0f, yMaxSpeed, listOf(yMaxSpeed.toInt(), (yMaxSpeed * 2 / 3).toInt(), (yMaxSpeed / 3).toInt(), 0).map { "$it" },
                        Color(0xFF3AA8F6), minutes, s, null, Modifier.weight(1f)
                    )
                    ChartPanel(
                        s.t("استهلاك واسترجاع الطاقة (kW)", "Power use & regen (kW)"), Icons.Rounded.ShowChart,
                        powers, -20f, 40f, listOf("+40", "0", "-20"),
                        p.eco, minutes, s, 0f, Modifier.weight(1f)
                    )
                }
                TripMapPanel(trip, ui, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun StatTile(icon: ImageVector, label: String, value: String, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    Panel(modifier.fillMaxHeight(), radius = 10.dp, padding = PaddingValues(horizontal = 10.dp)) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                T(label, 12, p.textSecondary)
                T(value, 17, p.textPrimary, FontWeight.Bold)
            }
            Ic(icon, 19, p.textSecondary)
        }
    }
}

@Composable
private fun ChartPanel(
    title: String, icon: ImageVector, values: List<Float>, yMin: Float, yMax: Float, yLabels: List<String>,
    color: Color, minutes: Int, s: CockpitStrings, zero: Float?, modifier: Modifier
) {
    val p = LocalCockpitPalette.current
    Panel(modifier, radius = 10.dp, padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Ic(icon, 17, p.textSecondary)
                T(title, 13.5f, p.textPrimary, FontWeight.Medium)
            }
            Ltr {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.fillMaxHeight().padding(bottom = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        yLabels.forEach { T(it, 11, p.textSecondary) }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            SmoothLineChart(values, Modifier.fillMaxSize(), color, yMin, yMax, gridRows = yLabels.size - 1, zeroLine = zero)
                            if (values.size < 2) {
                                T(s.t("لا توجد بيانات مسار", "No track data"), 12, p.textSecondary, modifier = Modifier.align(Alignment.Center))
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            listOf(0, minutes / 4, minutes / 2, minutes * 3 / 4, minutes).forEachIndexed { i, m ->
                                T(if (i == 4) "$m ${s.t("د", "min")}" else "$m", 11, p.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Stylised backdrop + the recorded GPS route (no map tiles: works offline). */
@Composable
private fun TripMapPanel(trip: TripRecord, ui: CockpitUi, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    var zoom by remember { mutableStateOf(1f) }
    val pts = remember(trip.id) { trip.track.filter { it.lat != null && it.lon != null } }
    Panel(modifier, radius = 12.dp) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wDp = maxWidth
            val hDp = maxHeight
            // route geometry in 0..1 box coordinates (computed once per zoom)
            val norm: List<Pair<Float, Float>> = remember(pts, zoom) {
                if (pts.size < 2) emptyList() else {
                    val latMid = pts.map { it.lat!! }.average()
                    val k = cos(Math.toRadians(latMid))
                    val xs = pts.map { it.lon!! * k }
                    val ys = pts.map { -it.lat!! }
                    val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
                    val span = max(max(maxX - minX, maxY - minY), 1e-9)
                    val cxm = (minX + maxX) / 2; val cym = (minY + maxY) / 2
                    xs.indices.map { i ->
                        (((xs[i] - cxm) / span) * 0.72 * zoom + 0.5).toFloat() to (((ys[i] - cym) / span) * 0.72 * zoom + 0.5).toFloat()
                    }
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(Color(0xFF0F1826))
                // park patches
                listOf(0.08f to 0.12f, 0.62f to 0.66f, 0.80f to 0.10f).forEach { (x, y) ->
                    drawRect(Color(0xFF1B3A2C).copy(alpha = 0.55f), Offset(w * x, h * y), androidx.compose.ui.geometry.Size(w * 0.12f, h * 0.12f))
                }
                // street grid (decorative)
                for (i in 0..13) {
                    val x = w * (i / 13f) + sin(i * 2.1f) * 6f
                    drawLine(Color(0xFF263447), Offset(x, 0f), Offset(x + sin(i * 1.3f) * 30f, h), if (i % 4 == 0) 3.dp.toPx() else 1.2.dp.toPx())
                }
                for (j in 0..9) {
                    val y = h * (j / 9f) + sin(j * 1.7f) * 6f
                    drawLine(Color(0xFF263447), Offset(0f, y), Offset(w, y + cos(j * 1.1f) * 24f), if (j % 3 == 0) 3.dp.toPx() else 1.2.dp.toPx())
                }
                drawLine(Color(0xFF263447), Offset(0f, h * 0.9f), Offset(w, h * 0.1f), 2.5.dp.toPx())
                if (norm.size >= 2) {
                    val path = Path()
                    norm.forEachIndexed { i, (nx, ny) ->
                        if (i == 0) path.moveTo(nx * w, ny * h) else path.lineTo(nx * w, ny * h)
                    }
                    drawPath(path, p.accent.copy(alpha = 0.25f), style = Stroke(9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(path, p.accent, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    val st = norm.first()
                    val en = norm.last()
                    drawCircle(Color(0xFF34D17B), 7.dp.toPx(), Offset(st.first * w, st.second * h))
                    drawCircle(Color.White, 3.dp.toPx(), Offset(st.first * w, st.second * h))
                    drawCircle(Color(0xFFFF5A52), 7.dp.toPx(), Offset(en.first * w, en.second * h))
                    drawCircle(Color.White, 3.dp.toPx(), Offset(en.first * w, en.second * h))
                }
            }
            if (norm.size >= 2) {
                val st = norm.first()
                val en = norm.last()
                T(s.t("البداية", "Start"), 13, p.textPrimary, FontWeight.Medium,
                    Modifier.offset(x = (wDp * st.first - 16.dp).coerceAtLeast(0.dp), y = (hDp * st.second - 34.dp).coerceAtLeast(0.dp)))
                T(s.t("الوجهة", "Destination"), 13, p.textPrimary, FontWeight.Medium,
                    Modifier.offset(x = (wDp * en.first - 20.dp).coerceIn(0.dp, wDp - 60.dp), y = (hDp * en.second - 34.dp).coerceAtLeast(0.dp)))
            } else {
                T(s.t("لا يوجد مسار GPS مسجّل لهذه الرحلة", "No GPS route recorded for this trip"), 13.5f, p.textSecondary,
                    modifier = Modifier.align(Alignment.Center), maxLines = 2, align = TextAlign.Center)
            }
            // zoom controls
            Column(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MapBtn(Icons.Rounded.MyLocation) { zoom = 1f }
                Column(Modifier.clip(RoundedCornerShape(9.dp)).background(Color(0xE60F1A29)).border(1.dp, p.hairline, RoundedCornerShape(9.dp))) {
                    Box(Modifier.size(34.dp).tap { zoom = min(zoom + 0.25f, 2.5f) }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Add, 19, p.textPrimary) }
                    HDivider()
                    Box(Modifier.size(34.dp).tap { zoom = max(zoom - 0.25f, 0.6f) }, contentAlignment = Alignment.Center) { Ic(Icons.Rounded.Remove, 19, p.textPrimary) }
                }
            }
            Tile(
                Modifier.align(Alignment.BottomEnd).padding(10.dp), radius = 9.dp, fill = Color(0xE60F1A29),
                padding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                T(
                    (if (ui.sim) s.t(Demo.ROAD_AR, Demo.ROAD_EN) + "  •  " else "") + "${f1(trip.distanceKm)} ${s.kmUnit}",
                    13, p.textPrimary
                )
            }
        }
    }
}

@Composable
private fun MapBtn(icon: ImageVector, onClick: () -> Unit) {
    val p = LocalCockpitPalette.current
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(Color(0xE60F1A29)).border(1.dp, p.hairline, CircleShape).tap(onClick),
        contentAlignment = Alignment.Center
    ) { Ic(icon, 18, p.textPrimary) }
}

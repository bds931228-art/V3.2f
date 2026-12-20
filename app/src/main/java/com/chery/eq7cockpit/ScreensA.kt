package com.chery.eq7cockpit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chery.eq7cockpit.ui.*
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette
import java.util.Locale

private val MusicPurple = Color(0xFFB07CFF)
private val NavBlue = Color(0xFF4C9CFF)

internal fun mediaSourceLabel(idx: Int, isArabic: Boolean): String = when (idx) {
    0 -> if (isArabic) "بلوتوث" else "Bluetooth"
    1 -> if (isArabic) "راديو FM" else "FM Radio"
    2 -> "USB"
    else -> if (isArabic) "الملفات المحلية" else "Local files"
}

/** One-line description of what is playing (real title, or the demo string in simulation). */
internal fun mediaLine(ui: CockpitUi): String {
    val s = ui.strings
    if (ui.sim) return s.t("إذاعة - 98.2 FM - طريق السفر", "FM 98.2 - Open Road")
    val title = PlayerService.title
    val src = mediaSourceLabel(ui.mediaSource, s.isArabic)
    return if (title.isNullOrBlank()) "$src - --" else "$src - $title"
}

internal fun fmtTime(ms: Int): String {
    val sec = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
}

@Composable
internal fun AlbumArt(size: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 6).dp))
            .background(Brush.linearGradient(listOf(Color(0xFFD9822B), Color(0xFF7A3B5C), Color(0xFF1E2A4A)))),
        contentAlignment = Alignment.Center
    ) { Ic(Icons.Rounded.MusicNote, size * 0.5f, Color.White.copy(alpha = 0.85f)) }
}

// ───────────────────────────── HOME ─────────────────────────────

@Composable
fun HomeScreen(ui: CockpitUi, a: CockpitActions) {
    Row(Modifier.fillMaxSize()) {
        HomeSpeedCard(ui, a, Modifier.width(277.dp).fillMaxHeight())
        Box(Modifier.weight(1f).fillMaxHeight()) {
            CarPlatform(R.drawable.car_home_studio, Modifier.fillMaxSize())
        }
        Column(Modifier.width(278.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            WeatherCard(ui, Modifier.weight(1f))
            MediaCard(ui, a, Modifier.weight(1.5f))
            DestinationCard(ui, a, Modifier.weight(1f))
        }
    }
}

@Composable
private fun HomeSpeedCard(ui: CockpitUi, a: CockpitActions, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val t = ui.t
    val over = ui.isOverspeed
    val driveLabels = listOf("ECO", "COMFORT", "SPORT")
    Panel(modifier, rtl = false) {
        Column(
            Modifier.fillMaxSize().padding(top = 18.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                T(t.speed?.toString() ?: "--", 64, if (over) p.red else p.textPrimary, FontWeight.Bold)
                T(s.speedUnit, 16, p.textSecondary, modifier = Modifier.padding(start = 8.dp, bottom = 12.dp))
            }
            T(
                if (t.gear != null || ui.sim) "READY" + s.t(" جاهز", "") else "--",
                16, if (t.gear != null || ui.sim) p.eco else p.textSecondary, FontWeight.Medium
            )
            T(driveLabels[ui.driveModeIdx.coerceIn(0, 2)], 20, p.eco, FontWeight.Bold, Modifier.tap(a.onCycleDriveMode))
            RingGauge((t.soc ?: 0) / 100f, 62.dp, 6.dp, if ((t.soc ?: 100) <= 20) p.red else p.eco) {
                T(t.soc?.let { "$it%" } ?: "--%", 16, p.textPrimary, FontWeight.SemiBold)
            }
            T("${s.range}: ${t.range?.toString() ?: "--"} ${s.kmUnit}", 14, p.textSecondary)
        }
        // gear column
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("R", "P", "D").forEach { g ->
                val on = t.gear == g
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (on) p.chip else Color.Transparent)
                        .border(1.dp, if (on) p.textSecondary.copy(alpha = 0.8f) else Color.Transparent, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    T(g, 17, if (on) p.textPrimary else p.textSecondary.copy(alpha = 0.7f), if (on) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun CardTitle(icon: @Composable () -> Unit, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        icon()
        T(text, 16, FontWeight.Bold)
    }
}

@Composable
private fun WeatherCard(ui: CockpitUi, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val w = ui.weather
    val temp = w.tempC ?: ui.t.outsideTempC
    val cond = if (s.isArabic) w.conditionAr() else w.conditionEn()
    val aqi = if (s.isArabic) w.aqiLabelAr() else w.aqiLabelEn()
    val line = if (temp == null && cond == null) "--" else {
        val head = listOfNotNull(cond, temp?.let { "$it°C" }).joinToString(" ")
        if (aqi != null) head + " - " + s.t("جودة الهواء: ", "Air Quality: ") + aqi else head
    }
    Panel(modifier, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            CardTitle({ Ic(Icons.Rounded.WbSunny, 21, Color(0xFFFFC53D)) }, s.t("الطقس:", "Weather:"))
            T(line, 14.5f, p.textSecondary)
        }
    }
}

@Composable
private fun MediaCard(ui: CockpitUi, a: CockpitActions, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val frac = if (ui.sim) 0.45f
    else if (PlayerService.durationMs > 0) PlayerService.positionMs.toFloat() / PlayerService.durationMs else 0f
    val playing = PlayerService.playing
    Panel(modifier.tap { a.onNavigate(Screen.MEDIA) }, rtl = false, padding = PaddingValues(12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                AlbumArt(48)
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        T(s.t("مشغل الوسائط:", "Media Player:"), 16, FontWeight.Bold)
                        Ic(Icons.Rounded.MusicNote, 20, MusicPurple)
                    }
                    Spacer(Modifier.height(6.dp))
                    T(mediaLine(ui), 13.5f, p.textSecondary, align = TextAlign.End, modifier = Modifier.width(170.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ProgressBar(frac, Modifier.weight(1f), height = 4.dp)
                Spacer(Modifier.width(14.dp))
                Ic(Icons.Rounded.SkipPrevious, 24, p.textPrimary, Modifier.tap { a.onMedia("prev") })
                Spacer(Modifier.width(10.dp))
                Ic(if (playing || ui.sim) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 28, p.textPrimary, Modifier.tap { a.onMedia("toggle") })
                Spacer(Modifier.width(10.dp))
                Ic(Icons.Rounded.SkipNext, 24, p.textPrimary, Modifier.tap { a.onMedia("next") })
            }
        }
    }
}

@Composable
private fun DestinationCard(ui: CockpitUi, a: CockpitActions, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val body = if (ui.guidance != null)
        "${s.t(Demo.NEXT_DEST_AR, Demo.NEXT_DEST_EN)} (${Demo.NEXT_DEST_KM} ${s.kmUnit})"
    else s.t("لا توجد وجهة نشطة", "No active destination")
    Panel(modifier.tap { a.onNavigate(Screen.NAV) }, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            CardTitle({ Ic(Icons.Rounded.Navigation, 21, NavBlue) }, s.t("الوجهة التالية:", "Next Destination:"))
            T(body, 14.5f, p.textSecondary)
        }
    }
}

// ───────────────────────────── NAVIGATION ─────────────────────────────

@Composable
fun NavScreen(ui: CockpitUi, a: CockpitActions) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val controller = remember { MapController() }
    var chargersOpen by remember { mutableStateOf(true) }

    Box(Modifier.fillMaxSize()) {
        LiveOsmMapCard(
            lat = ui.lat, lon = ui.lon, hasLiveGps = ui.gpsFresh, followGps = ui.followGps,
            isDark = p.isDark, strings = s,
            onToggleFollow = a.onToggleFollowGps,
            onFindChargers = { a.onNavigateExternal("geo:${ui.lat},${ui.lon}?q=EV charging station") },
            modifier = Modifier.fillMaxSize(),
            plain = true,
            controller = controller
        )

        GuidanceCard(ui, Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 18.dp).width(282.dp), a)

        if (chargersOpen) {
            ChargersCard(
                ui, a, { chargersOpen = false },
                Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 62.dp).width(268.dp)
            )
        }

        // bottom map tools
        Ltr {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 62.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MapTile(Modifier.width(100.dp)) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f).fillMaxHeight().tap { controller.zoom(1) }, contentAlignment = Alignment.Center) {
                            Ic(Icons.Rounded.Add, 22, p.textPrimary)
                        }
                        VDivider(Modifier.padding(vertical = 10.dp))
                        Box(Modifier.weight(1f).fillMaxHeight().tap { controller.zoom(-1) }, contentAlignment = Alignment.Center) {
                            Ic(Icons.Rounded.Remove, 22, p.textPrimary)
                        }
                    }
                }
                MapTile(Modifier.width(320.dp).tap { a.onNavigateExternal(null) }) {
                    Rtl {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            T(s.t("ابحث عن وجهة أو محطة شحن...", "Search destination or charger..."), 15, p.textSecondary)
                            Ic(Icons.Rounded.Search, 22, p.textSecondary)
                        }
                    }
                }
                MapTile(Modifier.size(42.dp).tap { a.onToggleFollowGps(); controller.recenter() }) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Ic(Icons.Rounded.MyLocation, 22, if (ui.followGps) p.accent else p.textPrimary)
                    }
                }
                MapTile(Modifier.size(42.dp).tap { a.onNavigateExternal(null) }) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Ic(Icons.Rounded.Route, 22, p.textPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MapTile(modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    val p = LocalCockpitPalette.current
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .height(42.dp)
            .clip(shape)
            .background(Color(0xE60F1A29))
            .border(1.dp, p.hairline, shape),
        content = content
    )
}

@Composable
internal fun SpeedSign(limit: Int?, size: Int, over: Boolean = false) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color.White)
            .border((size * 0.12f).dp, if (over) Color(0xFFFF1E1E) else Color(0xFFD92626), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        T(limit?.toString() ?: "--", size * 0.36f, Color(0xFF111827), FontWeight.Black)
    }
}

@Composable
private fun GuidanceCard(ui: CockpitUi, modifier: Modifier, a: CockpitActions) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val g = ui.guidance
    Panel(modifier, padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
            CardTitle({ Ic(Icons.Rounded.Navigation, 19, p.accent) }, s.t("توجيهات الملاحة", "Navigation guidance"))
            HDivider()
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                T(
                    if (g != null) s.t(
                        "بعد ${g.turnDistanceM} م: انعطف يميناً نحو ${g.roadAr}",
                        "In ${g.turnDistanceM} m: turn right onto ${g.roadEn}"
                    ) else s.t("لا توجد وجهة نشطة", "No active route"),
                    17.5f, p.textPrimary, FontWeight.SemiBold, Modifier.weight(1f), maxLines = 3
                )
                TurnArrowIcon(42, p.textPrimary)
            }
            HDivider()
            GuidanceRow(Icons.Rounded.Schedule, s.t("الوصول المتوقع: ", "ETA: ") +
                (g?.let { "${it.etaClock} (${it.etaMinutes} ${s.t("دقيقة", "min")})" } ?: "--"))
            GuidanceRow(Icons.Rounded.Place, s.t("المسافة المتبقية: ", "Remaining: ") +
                (g?.let { "${it.remainingKm} ${s.kmUnit}" } ?: "--"))
            GuidanceRow(Icons.Rounded.Speed, s.t("السرعة الحالية: ", "Current speed: ") +
                (ui.t.speed?.let { "$it ${s.speedUnit}" } ?: "--"))
            HDivider()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HudBadge(p.accent, 20)
                    T(
                        s.t("شاشة HUD: ", "HUD: ") + if (ui.hudRunning) s.t("نشطة", "On") else s.t("متوقفة", "Off"),
                        14.5f, if (ui.hudRunning) p.eco else p.textSecondary
                    )
                }
                Box(Modifier.tap(a.onOpenSpeedLimitDialog)) { SpeedSign(ui.limit.activeLimit, 38, ui.isOverspeed) }
            }
        }
    }
}

@Composable
private fun GuidanceRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    val p = LocalCockpitPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        T(text, 14.5f, p.textSecondary)
        Ic(icon, 19, p.textSecondary)
    }
}

@Composable
private fun ChargersCard(ui: CockpitUi, a: CockpitActions, onClose: () -> Unit, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    Panel(modifier, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                CardTitle({
                    Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(p.eco.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Ic(Icons.Rounded.EvStation, 18, p.eco)
                    }
                }, s.t("محطات الشحن EV", "EV chargers"))
                Ic(Icons.Rounded.Close, 21, p.textSecondary, Modifier.tap(onClose))
            }
            HDivider()
            if (ui.sim) {
                repeat(2) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Ic(Icons.Rounded.EvStation, 19, p.textSecondary)
                            T(s.t("محطة شحن سريع", "Fast charger"), 15, p.textPrimary)
                        }
                        T("2.4 ${s.kmUnit}", 15, p.textSecondary)
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().tap { a.onNavigateExternal("geo:${ui.lat},${ui.lon}?q=EV charging station") },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Ic(Icons.Rounded.EvStation, 19, p.accent)
                    T(s.t("ابحث عن أقرب محطات الشحن", "Find nearest chargers"), 15, p.accent)
                }
            }
        }
    }
}

// ───────────────────────────── VEHICLE STATUS ─────────────────────────────

@Composable
fun VehicleScreen(ui: CockpitUi, a: CockpitActions) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val t = ui.t
    val probe = ui.probe
    val sim = ui.sim
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // CarProbe integrated check
        Panel(
            Modifier.width(250.dp).fillMaxHeight().tap { a.onNavigate(Screen.VHAL) },
            padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                T(s.t("فحص الأنظمة المتكامل (CarProbe)", "Integrated system check (CarProbe)"), 15, FontWeight.SemiBold, maxLines = 2)
                HDivider()
                val connected = probe.connected || sim
                ProbeRow(s.t("حالة VHAL:", "VHAL status:"), if (connected) s.t("متصل", "Connected") else probe.status, connected)
                ProbeRow(s.t("عدد الخصائص:", "Properties:"), if (sim) "128" else if (probe.propertyCount > 0) probe.propertyCount.toString() else "--", sim || probe.propertyCount > 0)
                ProbeRow(s.t("جهد البطارية:", "12V battery:"), if (sim) s.t("12.8 فولت", "12.8 V") else "--", sim)
                ProbeRow(s.t("درجة حرارة المحرك:", "Motor temp:"), if (sim) "38°C" else "--", sim)
                ProbeRow(s.t("سائل التبريد:", "Coolant:"), if (sim) s.t("طبيعي", "Normal") else "--", sim)
                ProbeRow(s.t("نظام الفرامل:", "Brakes:"), if (sim) s.t("سليم 100%", "OK 100%") else "--", sim)
            }
        }

        // X-ray car + TPMS
        Box(Modifier.weight(1f).fillMaxHeight()) {
            CarImage(R.drawable.car_xray_3d, Modifier.fillMaxSize().padding(bottom = 70.dp))
            TpmsPanel(ui, Modifier.align(Alignment.BottomCenter).width(310.dp))
        }

        // Status & maintenance report
        Panel(Modifier.width(246.dp).fillMaxHeight(), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                T(s.t("تقرير الحالة والصيانة", "Status & maintenance"), 15.5f, FontWeight.SemiBold)
                HDivider()
                ReportRow(
                    { Ic(Icons.Rounded.BatteryFull, 26, p.eco) },
                    s.t("البطارية الرئيسية:", "Main battery:"),
                    t.soc?.let { "$it%" + s.t(" (سليمة)", " (healthy)") } ?: "--"
                )
                ReportRow({ Ic(Icons.Rounded.BatteryFull, 26, p.eco) }, s.t("صحة البطارية SOH:", "Battery SOH:"), if (sim) "98%" else "--")
                ReportRow({ Ic(Icons.Rounded.Sensors, 26, p.eco) }, s.t("المدى المتبقي:", "Remaining range:"), t.range?.let { "$it ${s.kmUnit}" } ?: "--")
                ReportRow({ Ic(Icons.Rounded.Build, 26, p.textSecondary) }, s.t("الخدمة القادمة:", "Next service:"), if (sim) s.t("بعد 7,500 كم", "In 7,500 km") else "--")
                Box(Modifier.tap { a.onNavigate(Screen.VHAL) }) {
                    ReportRow({ Ic(Icons.Rounded.Search, 26, p.accent) }, s.t("زر فحص شامل:", "Full check:"), s.t("بدء الفحص السريع", "Start quick check"), p.accent)
                }
            }
        }
    }
}

@Composable
private fun ProbeRow(label: String, value: String, ok: Boolean) {
    val p = LocalCockpitPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (ok) CheckBadge(p.eco, 23) else Box(Modifier.size(23.dp).clip(CircleShape).border(1.5.dp, p.textSecondary.copy(alpha = 0.5f), CircleShape))
        Column(Modifier.weight(1f)) {
            T(label, 13, p.textSecondary)
            T(value, 17, if (ok) p.textPrimary else p.textSecondary, FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ReportRow(icon: @Composable () -> Unit, label: String, value: String, valueColor: Color = LocalCockpitPalette.current.textPrimary) {
    val p = LocalCockpitPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            T(label, 13, p.textSecondary)
            T(value, 16.5f, valueColor, FontWeight.SemiBold)
        }
        icon()
    }
}

@Composable
private fun TpmsPanel(ui: CockpitUi, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    Panel(modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            T(s.t("ضغط وحرارة الإطارات (TPMS)", "Tyre pressure & temperature (TPMS)"), 14.5f, p.textPrimary, FontWeight.Medium,
                Modifier.fillMaxWidth(), align = TextAlign.Center)
            Ltr {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to 1, 2 to 3).forEach { (l, r) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TireCell(ui, l)
                            TireCell(ui, r)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TireCell(ui: CockpitUi, idx: Int) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val bar = ui.t.tires.getOrNull(idx)
    val ok = bar != null && bar >= 2.0f && bar <= 3.0f
    val status = when {
        bar == null -> "--"
        ok -> s.t("طبيعي", "Normal")
        else -> s.t("تنبيه", "Check")
    }
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
        T(status, 13.5f, if (bar == null) p.textSecondary else if (ok) p.eco else p.amber, FontWeight.Medium)
        T(if (ui.sim) "24°C" else "--°C", 13.5f, p.textSecondary)
        T(bar?.let { String.format(Locale.US, "%.1f", it) + s.t(" بار", " bar") } ?: "--", 14, p.textPrimary, FontWeight.SemiBold)
    }
}

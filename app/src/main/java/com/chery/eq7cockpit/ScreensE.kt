package com.chery.eq7cockpit

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chery.eq7cockpit.ui.*
import com.chery.eq7cockpit.ui.components.CheryEmblemIcon
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

@Composable
private fun Mono(text: String, size: Number, color: Color, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier) {
    Text(
        text = text, color = color, fontSize = size.toFloat().sp, fontFamily = FontFamily.Monospace,
        fontWeight = weight, modifier = modifier, maxLines = 1
    )
}

// ───────────────────────────── VHAL DETAILED REPORT ─────────────────────────────

private class PropLine(val id: String, val name: String, val value: String, val ok: Boolean = true)

@Composable
fun VhalReportScreen(ui: CockpitUi, a: CockpitActions) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val t = ui.t
    val probe = ui.probe
    var raw by remember { mutableStateOf(false) }

    val adas: List<PropLine> = remember(ui.probeTick, ui.sim, s.isArabic) {
        if (ui.sim) listOf(
            PropLine("0x11400801", "TRAFFIC_SIGN (TSR)", s.t("80 كم/س (نشط)", "80 km/h (active)")),
            PropLine("0x11400920", "LANE_KEEP_ASSIST (LKA)", s.t("نشط", "Active")),
            PropLine("0x11400925", "BLIND_SPOT (BSD)", s.t("نشط", "Active")),
            PropLine("0x11400930", "CRUISE_ACC", s.t("80 كم/س (مفعل)", "80 km/h (enabled)")),
            PropLine("0x11400940", "COLLISION_FCW", s.t("آمن (جاهز)", "Safe (ready)")),
            PropLine("0x11400945", "AUTO_BRAKE_AEB", s.t("نشط", "Active")),
            PropLine("0x11400950", "LANE_DEPARTURE_LDW", s.t("نشط", "Active"))
        ) else probe.adasScan().take(9).map {
            PropLine("0x%08X".format(it.id), it.name.ifBlank { "PROPERTY" }, it.value, it.value != "--")
        }
    }
    val adasCount = if (ui.sim) 14 else probe.adasPropertyHints.size
    val vhalCount = if (ui.sim) 128 else probe.propertyCount
    val connected = probe.connected || ui.sim

    val gearText = when (t.gear) {
        "D" -> "D (Drive)"; "R" -> "R (Reverse)"; "P" -> "P (Park)"; "N" -> "N (Neutral)"; null -> "--"; else -> t.gear
    }
    val tire = t.tires.firstOrNull()
    val core = listOf(
        PropLine("0x11600207", "PERF_VEHICLE_SPEED", t.speed?.let { "$it ${s.speedUnit}" } ?: "--", t.speed != null),
        PropLine("0x11600309", "EV_BATTERY_LEVEL", t.soc?.let { "$it% (${t.range ?: "--"} ${s.kmUnit})" } ?: "--", t.soc != null),
        PropLine("0x11600106", "INFO_EV_BATTERY_CAPACITY", t.capacityKwh?.let { String.format(Locale.US, "%.1f", it) + s.t(" كيلوواط·س", " kWh") } ?: "--", t.capacityKwh != null),
        PropLine("0x1160030C", "EV_BATTERY_CHARGE_RATE", t.power?.let { "$it " + s.t("كيلوواط", "kW") } ?: "--", t.power != null),
        PropLine("0x11600308", "RANGE_REMAINING", t.range?.let { "$it ${s.kmUnit}" } ?: "--", t.range != null),
        PropLine("0x11400400", "GEAR_SELECTION", gearText ?: "--", t.gear != null),
        PropLine("0x17600309", "TIRE_PRESSURE", tire?.let { String.format(Locale.US, "%.1f", it) + s.t(" بار (طبيعي)", " bar (normal)") } ?: "--", tire != null),
        PropLine("0x11600703", "ENV_OUTSIDE_TEMPERATURE", t.outsideTempC?.let { "$it°C" } ?: "--", t.outsideTempC != null)
    )

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            T(s.t("تقرير فحص VHAL التفصيلي (CarProbe)", "Detailed VHAL report (CarProbe)"), 22, FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ReportChip(
                    s.t("حالة VHAL: ", "VHAL: ") + if (connected) s.t("متصل", "Connected") else probe.status,
                    if (connected) p.eco else p.amber, if (connected) Icons.Rounded.Check else null, true
                )
                ReportChip(s.t("خصائص VHAL المكتشفة: ", "VHAL properties: ") + vhalCount, p.textSecondary, null, false)
                ReportChip(s.t("خصائص ADAS/TSR: ", "ADAS/TSR properties: ") + adasCount, p.textSecondary, null, false)
                ReportChip(s.t("إعادة فحص الخصائص (Rescan)", "Rescan properties"), p.textPrimary, Icons.Rounded.Refresh, false, a.onRescanVhal)
            }
        }
        if (raw) {
            Panel(Modifier.weight(1f).fillMaxWidth(), padding = PaddingValues(14.dp)) {
                val lines = remember(ui.probeTick) { probe.report() }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(lines) { line -> Mono(line, 12.5f, p.textPrimary.copy(alpha = 0.9f)) }
                }
            }
        } else {
            Ltr {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    // core properties (left in the design)
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Panel(Modifier.weight(1f).fillMaxWidth(), rtl = false, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                T(s.t("الخصائص الحيوية للمركبة (VHAL Core Properties)", "VHAL core properties"), 15.5f, FontWeight.SemiBold,
                                    Modifier.fillMaxWidth(), align = TextAlign.End)
                                core.forEach { PropRow(it) }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            ReportChip(s.t("عرض البيانات الخام (Hex)", "Show raw data (Hex)"), p.textPrimary, Icons.Rounded.Code, false) { raw = true }
                            ReportChip(s.t("تصدير سجل الفحص (.log)", "Export scan log (.log)"), p.textPrimary, Icons.Rounded.Download, false, a.onExportVhal)
                        }
                    }
                    // ADAS / TSR scan (right in the design)
                    Panel(Modifier.weight(1.25f).fillMaxHeight(), rtl = false, padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            T(s.t("مسح خصائص السلامة والمساعدة (ADAS / TSR Property Scan)", "ADAS / TSR property scan"), 15.5f, FontWeight.SemiBold,
                                Modifier.fillMaxWidth(), align = TextAlign.End)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
                                if (adas.isEmpty()) {
                                    T(s.t("لم يتم العثور على خصائص ADAS", "No ADAS properties found"), 14, p.textSecondary)
                                } else adas.take(7).forEach { PropRow(it) }
                            }
                            Tile(Modifier.fillMaxWidth(), radius = 8.dp, fill = Color(0xFF0A111C), padding = PaddingValues(10.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Mono("[CarProbe] " + if (connected) s.t("تم العثور بنجاح على CarPropertyManager", "CarPropertyManager found") else probe.status, 11.5f, p.textSecondary)
                                    Mono("[CarProbe] " + s.t("فحص ADAS: $adasCount مؤشراً متوافقاً", "ADAS scan: $adasCount compatible properties"), 11.5f, p.textSecondary)
                                    val tsr = if (ui.sim) Demo.STREET_LIMIT else t.vhalTsrLimit
                                    if (tsr != null) Mono("[CarProbe] " + s.t("استرجاع حد السرعة TSR: $tsr كم/س", "TSR speed limit read: $tsr km/h"), 11.5f, p.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (raw) {
            Row { ReportChip(s.t("رجوع", "Back"), p.textPrimary, null, false) { raw = false } }
        }
    }
}

@Composable
private fun ReportChip(text: String, color: Color, icon: ImageVector?, tinted: Boolean, onClick: (() -> Unit)? = null) {
    val p = LocalCockpitPalette.current
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .height(32.dp)
            .clip(shape)
            .background(if (tinted) color.copy(alpha = 0.12f) else p.chip)
            .border(1.dp, if (tinted) color.copy(alpha = 0.6f) else p.hairline, shape)
            .then(if (onClick != null) Modifier.tap(onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        T(text, 12.5f, color)
        if (icon != null) Ic(icon, 16, color)
    }
}

@Composable
private fun PropRow(line: PropLine) {
    val p = LocalCockpitPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Mono(line.id, 12.5f, p.accent)
        Mono(line.name, 13.5f, p.textPrimary.copy(alpha = 0.92f))
        Canvas(Modifier.weight(1f).height(10.dp)) {
            drawLine(
                p.textSecondary.copy(alpha = 0.55f), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f),
                1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f))
            )
        }
        T(line.value, 14, if (line.ok) p.eco else p.textSecondary, FontWeight.Medium)
    }
}

// ───────────────────────────── SPLASH ─────────────────────────────

@Composable
fun SplashScreen(progress: Float, isArabic: Boolean) {
    val p = LocalCockpitPalette.current
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0E1A2B), Color(0xFF070D17), Color(0xFF060B14)))),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CheryEmblemIcon(Modifier.size(width = 130.dp, height = 70.dp), accentColor = Color(0xFFC9D3DE))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                T("CHERY eQ7 COCKPIT", 38, Color(0xFFE3EAF1), FontWeight.Bold, letterSpacing = 1.5.sp)
                Tile(radius = 6.dp, border = p.accent.copy(alpha = 0.6f), fill = p.accent.copy(alpha = 0.12f), padding = PaddingValues(horizontal = 9.dp, vertical = 3.dp)) {
                    T("v3.2", 14, p.accent)
                }
            }
            CarPlatform(R.drawable.car_home_studio, Modifier.width(560.dp).height(270.dp), ringStrength = 1.3f)
            ProgressBar(progress, Modifier.width(430.dp), height = 5.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(16.dp), color = p.accent, strokeWidth = 2.dp)
                T(
                    if (isArabic) "جارٍ تهيئة أنظمة المركبة والاتصال بـ VHAL..." else "Initialising vehicle systems and connecting to VHAL...",
                    14.5f, p.textSecondary
                )
            }
        }
    }
}

// ───────────────────────────── VOICE ASSISTANT OVERLAY ─────────────────────────────

@Composable
fun VoiceOverlay(
    s: CockpitStrings,
    transcript: String?,
    status: String,
    onCancel: () -> Unit,
    onChip: (String) -> Unit,
    onMic: () -> Unit
) {
    val p = LocalCockpitPalette.current
    val inf = rememberInfiniteTransition(label = "voice")
    val t by inf.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "t")
    Box(Modifier.fillMaxSize().background(Color(0x99030812)).tap(onCancel), contentAlignment = Alignment.Center) {
        Panel(
            Modifier.width(490.dp).fillMaxHeight(0.84f).tap { },
            radius = 18.dp, border = p.accent.copy(alpha = 0.55f), padding = PaddingValues(horizontal = 22.dp, vertical = 16.dp)
        ) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.fillMaxWidth()) {
                    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        T(s.t("مساعد شيري الصوتي", "Chery Voice Assistant"), 21, p.accent, FontWeight.SemiBold)
                        Ic(Icons.Rounded.GraphicEq, 24, p.accent)
                    }
                    Tile(Modifier.align(Alignment.CenterStart).height(30.dp).tap(onCancel), radius = 7.dp, padding = PaddingValues(horizontal = 12.dp)) {
                        Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) { T(s.t("إلغاء", "Cancel"), 13, p.textPrimary) }
                    }
                }
                Canvas(Modifier.fillMaxWidth().height(96.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val n = 22
                    for (side in listOf(-1f, 1f)) {
                        for (i in 0 until n) {
                            val dist = 56.dp.toPx() + i * 9.dp.toPx()
                            val env = 1f - i.toFloat() / n
                            val h = size.height * (0.12f + 0.62f * env * (0.5f + 0.5f * sin(i * 0.8f + t * side)).coerceIn(0f, 1f))
                            drawLine(
                                p.accent.copy(alpha = 0.25f + 0.65f * env), Offset(cx + side * dist, cy - h / 2f), Offset(cx + side * dist, cy + h / 2f),
                                3.dp.toPx(), StrokeCap.Round
                            )
                        }
                    }
                    drawCircle(p.accent.copy(alpha = 0.12f), 44.dp.toPx(), Offset(cx, cy))
                    drawCircle(p.accent, 38.dp.toPx(), Offset(cx, cy), style = Stroke(3.dp.toPx()))
                    drawCircle(p.accent.copy(alpha = 0.35f), 44.dp.toPx() + 2.dp.toPx() * (1f + sin(t)), Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Dot(p.accent, 7)
                        T(s.t("جارِ الاستماع...", "Listening..."), 14, p.accent)
                    }
                    T(
                        if (transcript.isNullOrBlank()) s.t("تحدث الآن...", "Speak now...") else "«$transcript»",
                        23, p.textPrimary, FontWeight.SemiBold, Modifier.fillMaxWidth(), align = TextAlign.Center, maxLines = 2
                    )
                    T(status, 14, p.textSecondary, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    VoiceChip(s.t("اضبط المكيف على 21°", "Set AC to 21°"), Icons.Rounded.Tune) { onChip(s.t("اضبط المكيف على 21", "set climate 21")) }
                    VoiceChip(s.t("ما حالة البطارية؟", "Battery status?"), Icons.Rounded.BatteryFull) { onChip(s.t("ما حالة البطارية", "battery status")) }
                    VoiceChip(s.t("تشغيل الراديو", "Play radio"), Icons.Rounded.Radio) { onChip(s.t("تشغيل الراديو", "radio")) }
                }
                Box(
                    Modifier.size(64.dp).clip(CircleShape).background(p.accent.copy(alpha = 0.14f)).border(2.dp, p.accent, CircleShape).tap(onMic),
                    contentAlignment = Alignment.Center
                ) { Ic(Icons.Rounded.Mic, 30, p.accent) }
            }
        }
    }
}

@Composable
private fun VoiceChip(text: String, icon: ImageVector, onClick: () -> Unit) {
    val p = LocalCockpitPalette.current
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(p.chip).border(1.dp, p.hairline, shape).tap(onClick).padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        T(text, 12.5f, p.textPrimary)
        Ic(icon, 16, p.textSecondary)
    }
}

// ───────────────────────────── OVERSPEED WARNING ─────────────────────────────

@Composable
fun OverspeedWarning(s: CockpitStrings, speed: Int, limit: Int, onAck: () -> Unit) {
    val p = LocalCockpitPalette.current
    val red = Color(0xFFFF4D4F)
    val inf = rememberInfiniteTransition(label = "warn")
    val glow by inf.animateFloat(0.55f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse), label = "g")
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color.Transparent, red.copy(alpha = 0.22f * glow)), radius = 1100f))
            .border(4.dp, red.copy(alpha = 0.75f * glow)),
        contentAlignment = Alignment.Center
    ) {
        Panel(
            Modifier.width(540.dp),
            radius = 14.dp, border = red, padding = PaddingValues(horizontal = 22.dp, vertical = 18.dp)
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Ic(Icons.Rounded.Warning, 46, red)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        T(s.t("تحذير: تجاوز السرعة المحددة", "Warning: speed limit exceeded"), 23, red, FontWeight.Bold)
                        T(
                            s.t("السرعة الحالية $speed كم/س — الحد المسموح $limit كم/س", "Current speed $speed km/h — limit $limit km/h"),
                            16.5f, p.textPrimary, FontWeight.Medium
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Tile(radius = 20.dp, border = red, fill = red.copy(alpha = 0.14f), padding = PaddingValues(horizontal = 14.dp, vertical = 5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                T("$speed", 20, p.textPrimary, FontWeight.Bold)
                                Ic(Icons.Rounded.Warning, 17, red)
                                T(s.speedUnit, 13, p.textPrimary)
                            }
                        }
                    }
                    Box(
                        Modifier.clip(RoundedCornerShape(10.dp)).background(red.copy(alpha = 0.18f)).border(1.2.dp, red, RoundedCornerShape(10.dp))
                            .tap(onAck).padding(horizontal = 34.dp, vertical = 9.dp)
                    ) { T(s.t("إقرار", "Acknowledge"), 16, p.textPrimary, FontWeight.SemiBold) }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    T(
                        s.t("يرجى تخفيف السرعة للحفاظ على مسافة أمان كافية", "Please slow down and keep a safe distance"),
                        13.5f, p.amber, maxLines = 2, modifier = Modifier.weight(1f)
                    )
                    SpeedSign(limit, 42, true)
                }
            }
        }
    }
}

// ───────────────────────────── CAMERA OVERLAY & LOCK ─────────────────────────────

@Composable
fun CameraOverlay(ui: CockpitUi, a: CockpitActions, onClose: () -> Unit) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    var lens by remember { mutableStateOf(0) }
    Box(Modifier.fillMaxSize().background(Color(0xE6050A12)).padding(22.dp)) {
        Panel(Modifier.fillMaxSize(), padding = PaddingValues(16.dp)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    T(s.cameraTitle, 20, FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(s.rearView, s.frontView, s.surround360).forEachIndexed { i, label ->
                            val on = lens == i
                            Box(
                                Modifier.clip(RoundedCornerShape(9.dp))
                                    .background(if (on) p.accent.copy(alpha = 0.16f) else p.chip)
                                    .border(1.dp, if (on) p.accent else p.hairline, RoundedCornerShape(9.dp))
                                    .tap { lens = i }.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) { T(label, 13.5f, if (on) p.accent else p.textPrimary) }
                        }
                        Ic(Icons.Rounded.Close, 28, p.textPrimary, Modifier.tap(onClose))
                    }
                }
                CameraPreviewCard(lens, s, a.onRequestCameraPermission, a.onOpenNativeCamera, Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
fun MoveLockScreen(s: CockpitStrings) {
    val p = LocalCockpitPalette.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Panel(Modifier.width(520.dp), padding = PaddingValues(26.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Ic(Icons.Rounded.Lock, 44, p.amber)
                T(s.parkRequiredNote, 17, p.textPrimary, FontWeight.Medium, align = TextAlign.Center, maxLines = 3)
            }
        }
    }
}

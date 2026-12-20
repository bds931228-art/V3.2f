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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chery.eq7cockpit.ui.*
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette
import java.util.Locale
import kotlin.math.sin

private fun f1(v: Float) = String.format(Locale.US, "%.1f", v)

// ───────────────────────────── ENERGY FLOW ─────────────────────────────

@Composable
fun EnergyScreen(ui: CockpitUi, a: CockpitActions) {
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        BatteryPanel(ui, Modifier.width(262.dp).fillMaxHeight())
        EnergyCenter(ui, a, Modifier.weight(1f).fillMaxHeight())
        Column(Modifier.width(262.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ConsumptionPanel(ui, Modifier.weight(1.6f))
            BreakdownPanel(ui, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BatteryPanel(ui: CockpitUi, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val t = ui.t
    val soc = t.soc
    val cap = t.capacityKwh
    val now = t.batteryKwh ?: if (cap != null && soc != null) cap * soc / 100f else null
    val charging = (t.power ?: 0) < 0 && (t.speed ?: 0) == 0
    Panel(modifier, padding = PaddingValues(16.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                T(s.t("حالة البطارية الرئيسية", "Main battery status"), 17, FontWeight.Bold)
                Ic(Icons.Rounded.Info, 21, p.textSecondary)
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ArcGauge((soc ?: 0) / 100f, 168.dp, 14.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            T(soc?.toString() ?: "--", 46, p.textPrimary, FontWeight.Bold)
                            T("%", 22, p.textPrimary, modifier = Modifier.padding(bottom = 7.dp))
                        }
                        T("${s.range}: ${t.range ?: "--"} ${s.kmUnit}", 13.5f, p.textSecondary)
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                T(s.t("السعة المتبقية:", "Remaining capacity:"), 13.5f, p.textSecondary)
                T(
                    if (now != null && cap != null) "${f1(now)} ${s.t("كيلوواط·س", "kWh")} / ${f1(cap)} ${s.t("كيلوواط·س", "kWh")}" else "--",
                    15.5f, p.textPrimary, FontWeight.SemiBold
                )
                InfoLine(s.t("درجة حرارة البطارية: ", "Battery temp: "), if (ui.sim) s.t("28°C (مثالية)", "28°C (optimal)") else "--")
                InfoLine(s.t("كفاءة الطاقة: ", "Energy efficiency: "), if (ui.sim) "96%" else "--")
                InfoLine(
                    s.t("حالة الشحن: ", "Charging: "),
                    when {
                        t.power == null && !ui.sim -> "--"
                        charging -> s.t("قيد الشحن", "Charging")
                        else -> s.t("غير متصل (جاهز)", "Not connected (ready)")
                    }
                )
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val p = LocalCockpitPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        T(label, 13.5f, p.textSecondary)
        T(value, 14, p.textPrimary, FontWeight.SemiBold)
    }
}

@Composable
private fun EnergyCenter(ui: CockpitUi, a: CockpitActions, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val regen = if (s.isArabic) listOf("منخفض", "متوسط", "عالٍ") else listOf("Low", "Medium", "High")
    val eco = ui.driveModeIdx == 0
    Box(modifier) {
        CarImage(R.drawable.car_energy_3d, Modifier.fillMaxSize().padding(top = 70.dp, bottom = 46.dp))
        Panel(
            Modifier.align(Alignment.TopCenter).fillMaxWidth(0.94f),
            padding = PaddingValues(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StripCell(s.t("استرجاع الطاقة (Regen):", "Energy recovery (Regen):"), regen[ui.regenIdx.coerceIn(0, 2)], p.textPrimary, Modifier.weight(1f).tap(a.onCycleRegen))
                VDivider(Modifier.height(34.dp))
                StripCell(
                    s.t("توفير الطاقة:", "Energy saving:"),
                    if (eco) s.t("نشط (وضع ECO)", "Active (ECO mode)") else s.t("غير نشط", "Off"),
                    if (eco) p.eco else p.textSecondary, Modifier.weight(1f).tap(a.onCycleDriveMode)
                )
                VDivider(Modifier.height(34.dp))
                StripCell(
                    s.t("الاستهلاك الفوري:", "Instant consumption:"),
                    ui.t.instantConsumption?.let { f1(it) + s.t(" كيلوواط·س/100كم", " kWh/100km") } ?: "--",
                    p.textPrimary, Modifier.weight(1f)
                )
            }
        }
        Panel(
            Modifier.align(Alignment.BottomCenter).width(280.dp),
            radius = 10.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
        ) {
            T(s.t("إعدادات الشحن وتحديد الحد: 80% / 100%", "Charge limit settings: 80% / 100%"), 14, p.textPrimary,
                modifier = Modifier.fillMaxWidth(), align = TextAlign.Center)
        }
    }
}

@Composable
private fun StripCell(label: String, value: String, valueColor: Color, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    Column(modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        T(label, 12.5f, p.textSecondary)
        T(value, 14, valueColor, FontWeight.SemiBold)
    }
}

private fun demoConsumption(): List<Float> = (0..50).map { i ->
    (8.2 + 3.0 * sin(i / 3.2) + 2.2 * sin(i / 1.3 + 1.0) + if (i in 28..33) 6.0 * sin((i - 28) / 5.0 * Math.PI) else 0.0)
        .toFloat().coerceIn(4f, 18f)
}

@Composable
private fun ConsumptionPanel(ui: CockpitUi, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val data = if (ui.sim) demoConsumption() else ui.consumption
    val avg = if (ui.sim) 14.5f else if (data.isNotEmpty()) data.sum() / data.size else null
    Panel(modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                T(s.t("تحليل استهلاك الطاقة", "Energy consumption"), 17, FontWeight.Bold)
                Ic(Icons.Rounded.ShowChart, 22, p.textSecondary)
            }
            T(s.t("المتوسط: ", "Average: ") + (avg?.let { f1(it) } ?: "--") + s.t(" كيلوواط·س/100كم", " kWh/100km"), 13.5f, p.textSecondary)
            Ltr {
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(Modifier.fillMaxHeight().padding(bottom = 20.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        listOf(20, 15, 10, 5, 0).forEach { T("$it", 12, p.textSecondary) }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            SmoothLineChart(
                                values = data, modifier = Modifier.fillMaxSize(), line = p.eco,
                                yMin = 0f, yMax = 20f, avgLine = avg, endDot = true, gridRows = 4
                            )
                            if (data.size < 2) {
                                T(s.t("لا توجد بيانات استهلاك بعد", "No consumption data yet"), 12.5f, p.textSecondary,
                                    modifier = Modifier.align(Alignment.Center))
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            listOf(0, 10, 20, 30, 40, 50).forEach { T("$it", 12, p.textSecondary) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownPanel(ui: CockpitUi, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val blue = Color(0xFF2E86F6)
    val light = Color(0xFF63B3FF)
    val grey = Color(0xFF5E7392)
    Panel(modifier, padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        if (!ui.sim) {
            T(s.t("توزيع الاستهلاك غير متاح من السيارة", "Consumption breakdown is not exposed by the car"), 13.5f, p.textSecondary,
                modifier = Modifier.align(Alignment.Center), maxLines = 2, align = TextAlign.Center)
        } else {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BarLine(s.t("الدفع:", "Propulsion:"), 82, blue)
                    BarLine(s.t("التكييف:", "Climate:"), 11, light)
                    BarLine(s.t("الأنظمة الداخلية:", "Interior systems:"), 7, grey)
                }
                PieChart(listOf(82f to blue, 11f to light, 7f to grey), 78.dp)
            }
        }
    }
}

@Composable
private fun BarLine(label: String, percent: Int, color: Color) {
    val p = LocalCockpitPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            T(label, 13, p.textSecondary)
            T("$percent%", 13, p.textPrimary, FontWeight.SemiBold)
        }
        ProgressBar(percent / 100f, Modifier.fillMaxWidth(), color = color, height = 5.dp)
    }
}

// ───────────────────────────── ADAS SAFETY ─────────────────────────────

@Composable
fun AdasScreen(ui: CockpitUi, a: CockpitActions) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    val adas = ui.adas
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.width(300.dp).fillMaxHeight(), padding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                T(s.t("أنظمة مساعدة السائق النشطة (ADAS)", "Active driver assistance (ADAS)"), 15.5f, FontWeight.Bold, maxLines = 2)
                val bsdOn = adas.bsdLeft || adas.bsdRight
                AdasRow(s.t("الحفاظ على المسار (LKA):", "Lane keeping (LKA):"), adas.lkaActive, s.t("نشط", "Active"), s.t("غير نشط", "Off")) {
                    a.onUpdateAdas(adas.copy(lkaActive = !adas.lkaActive))
                }
                AdasRow(
                    s.t("مثبت السرعة التكيفي (ACC):", "Adaptive cruise (ACC):"), adas.accActive,
                    s.t("نشط - ${adas.accSetSpeed} كم/س", "Active - ${adas.accSetSpeed} km/h"), s.t("غير نشط", "Off")
                ) { a.onUpdateAdas(adas.copy(accActive = !adas.accActive)) }
                AdasRow(s.t("كاشف النقاط العمياء (BSD):", "Blind spot (BSD):"), bsdOn, s.t("مفعل", "Enabled"), s.t("غير نشط", "Off")) {
                    a.onUpdateAdas(adas.copy(bsdLeft = !bsdOn, bsdRight = !bsdOn))
                }
                AdasRow(s.t("مكابح الطوارئ (AEB):", "Emergency brake (AEB):"), adas.aebReady, s.t("جاهز", "Ready"), s.t("غير نشط", "Off")) {
                    a.onUpdateAdas(adas.copy(aebReady = !adas.aebReady))
                }
                AdasRow(s.t("التعرف على لوحات المرور (TSR):", "Traffic signs (TSR):"), adas.tsrOn, s.t("نشط", "Active"), s.t("غير نشط", "Off")) {
                    a.onUpdateAdas(adas.copy(tsrOn = !adas.tsrOn))
                }
                AdasRow(
                    s.t("تنبيه الاصطدام الأمامي (FCW):", "Forward collision (FCW):"), true,
                    if (adas.fcwWarning) s.t("تحذير", "Warning") else s.t("آمن", "Safe"),
                    "",
                    if (adas.fcwWarning) p.red else p.eco
                ) { a.onUpdateAdas(adas.copy(fcwWarning = !adas.fcwWarning)) }
                if (!ui.sim) {
                    T(
                        s.t("المفاتيح لتجربة الواجهة فقط ولا تعكس حالة أنظمة السيارة الفعلية.",
                            "Toggles only preview the UI; they do not reflect the car's real ADAS state."),
                        11.5f, p.amber, maxLines = 3
                    )
                }
            }
        }

        Box(Modifier.weight(1f).fillMaxHeight()) {
            AdasRoad(ui, Modifier.fillMaxSize())
            Panel(
                Modifier.align(Alignment.BottomCenter).width(330.dp),
                radius = 10.dp, padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    T(
                        s.t("حالة الطريق: ", "Road: ") + if (ui.sim) s.t("آمنة", "Safe") else "--",
                        13.5f, if (ui.sim) p.eco else p.textSecondary
                    )
                    if (ui.sim) {
                        T("  |  ", 13.5f, p.textSecondary)
                        T(s.t("جميع الحساسات نشطة 100%", "All sensors active 100%"), 13.5f, p.textPrimary)
                    }
                }
            }
        }

        Panel(Modifier.width(300.dp).fillMaxHeight(), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                T(s.t("التعرف على الطريق والسرعة", "Road & speed recognition"), 15.5f, FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        T(s.t("السرعة الحالية:", "Current speed:"), 13, p.textSecondary)
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            T(ui.t.speed?.toString() ?: "--", 32, if (ui.isOverspeed) p.red else p.textPrimary, FontWeight.Bold)
                            T(s.speedUnit, 17, p.textPrimary, modifier = Modifier.padding(bottom = 5.dp))
                        }
                    }
                    SpeedSign(ui.limit.activeLimit, 70, ui.isOverspeed)
                }
                T(
                    s.t("مسافة الأمان: ", "Safe distance: ") + if (ui.sim) s.t("آمنة (1.8 ثانية)", "Safe (1.8 s)") else "--",
                    13.5f, if (ui.sim) p.eco else p.textSecondary
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, p.hairline, RoundedCornerShape(12.dp))
                        .tap(a.onOpenCamera)
                ) {
                    RoadCameraPreview(ui.adas.lkaActive, Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun AdasRow(
    label: String,
    on: Boolean,
    statusOn: String,
    statusOff: String,
    onColor: Color = LocalCockpitPalette.current.eco,
    onToggle: () -> Unit
) {
    val p = LocalCockpitPalette.current
    Tile(Modifier.fillMaxWidth().height(42.dp).tap(onToggle), radius = 10.dp, padding = PaddingValues(horizontal = 12.dp)) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Dot(if (on) onColor else p.textSecondary.copy(alpha = 0.5f), 10)
            T(label, 13.5f, p.textPrimary.copy(alpha = 0.92f))
            T(if (on) statusOn else statusOff, 13.5f, if (on) onColor else p.textSecondary, FontWeight.Medium)
        }
    }
}

@Composable
private fun AdasRoad(ui: CockpitUi, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val adas = ui.adas
    val green = p.eco
    val cyan = p.accent
    val inf = rememberInfiniteTransition(label = "adasRoad")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "dash")
    val moving = (ui.t.speed ?: 0) > 2
    val bsd = adas.bsdLeft || adas.bsdRight

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val horizon = h * 0.08f
            fun half(y: Float): Float {
                val k = ((y - horizon) / (h - horizon)).coerceIn(0f, 1f)
                return w * (0.06f + 0.44f * k)
            }
            fun laneX(frac: Float, y: Float) = cx + frac * half(y)

            // road surface
            val road = Path().apply {
                moveTo(laneX(-1f, horizon), horizon)
                lineTo(laneX(1f, horizon), horizon)
                lineTo(laneX(1f, h), h)
                lineTo(laneX(-1f, h), h)
                close()
            }
            drawPath(road, Brush.verticalGradient(listOf(Color(0x00101A2A), Color(0xFF0E1828), Color(0xFF121E31)), startY = horizon, endY = h))
            // ego lane tint
            val lane = Path().apply {
                moveTo(laneX(-0.34f, horizon), horizon)
                lineTo(laneX(0.34f, horizon), horizon)
                lineTo(laneX(0.34f, h), h)
                lineTo(laneX(-0.34f, h), h)
                close()
            }
            drawPath(lane, Brush.verticalGradient(listOf(Color.Transparent, green.copy(alpha = if (adas.lkaActive) 0.14f else 0.05f)), startY = horizon, endY = h))
            // edges
            listOf(-1f, 1f).forEach { f ->
                drawLine(Color(0x88CBD5E1), Offset(laneX(f, horizon), horizon), Offset(laneX(f, h), h), 3.dp.toPx())
            }
            // lane dividers (green when lane keeping is on)
            val phasePx = if (moving || ui.sim) phase * 60f else 0f
            listOf(-0.34f, 0.34f).forEach { f ->
                drawLine(
                    color = if (adas.lkaActive) green else Color(0x88CBD5E1),
                    start = Offset(laneX(f, horizon), horizon),
                    end = Offset(laneX(f, h), h),
                    strokeWidth = (if (adas.lkaActive) 4 else 3).dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(34f, 26f), phasePx)
                )
            }
            listOf(-0.67f, 0.67f).forEach { f ->
                drawLine(
                    Color(0x44CBD5E1),
                    Offset(laneX(f, horizon), horizon), Offset(laneX(f, h), h), 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(30f, 30f), phasePx)
                )
            }

            // surrounding vehicles (wireframes)
            fun car(frac: Float, y: Float, scale: Float) {
                val cw = w * 0.17f * scale
                val ch = cw * 0.78f
                val x = laneX(frac, y)
                val tl = Offset(x - cw / 2f, y - ch)
                drawRoundRect(cyan.copy(alpha = 0.10f), tl, Size(cw, ch), CornerRadius(8.dp.toPx()))
                drawRoundRect(cyan.copy(alpha = 0.85f), tl, Size(cw, ch), CornerRadius(8.dp.toPx()), style = Stroke(1.8.dp.toPx()))
                drawLine(cyan.copy(alpha = 0.6f), Offset(tl.x + cw * 0.12f, tl.y + ch * 0.35f), Offset(tl.x + cw * 0.88f, tl.y + ch * 0.35f), 1.2.dp.toPx())
            }
            if (ui.sim || adas.bsdLeft || adas.bsdRight || adas.accActive) {
                car(0f, h * 0.30f, 0.75f)
                car(-0.67f, h * 0.27f, 0.55f)
                car(0.67f, h * 0.24f, 0.5f)
                car(-0.67f, h * 0.60f, 1.05f)
                car(0.67f, h * 0.66f, 1.1f)
            }

            // ego car (rear view)
            val cw = w * 0.20f
            val ch = h * 0.20f
            val bottom = h * 0.95f
            val left = cx - cw / 2f
            val top = bottom - ch
            // radar arcs
            if (bsd) {
                for (i in 0..2) {
                    val r = cw * (0.62f + 0.30f * i)
                    val alpha = 0.7f - 0.2f * i
                    drawArc(green.copy(alpha = alpha), 120f, 120f, false, Offset(left - r * 0.45f - r, top + ch * 0.55f - r), Size(r * 2f, r * 2f), style = Stroke(3.dp.toPx()))
                    drawArc(green.copy(alpha = alpha), -60f, 120f, false, Offset(left + cw + r * 0.45f - r, top + ch * 0.55f - r), Size(r * 2f, r * 2f), style = Stroke(3.dp.toPx()))
                }
            }
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFD3E4F2), Color(0xFF8DAAC4)), startY = top, endY = bottom), Offset(left, top), Size(cw, ch * 0.88f), CornerRadius(cw * 0.18f))
            drawRoundRect(Color(0xFF16222F), Offset(left + cw * 0.14f, top + ch * 0.10f), Size(cw * 0.72f, ch * 0.28f), CornerRadius(cw * 0.08f))
            drawRoundRect(Color(0xFFFF4D4F), Offset(left + cw * 0.08f, top + ch * 0.47f), Size(cw * 0.84f, ch * 0.05f), CornerRadius(3.dp.toPx()))
            drawRoundRect(Color(0xFFE9EEF3), Offset(cx - cw * 0.14f, top + ch * 0.60f), Size(cw * 0.28f, ch * 0.10f), CornerRadius(2.dp.toPx()))
            drawRoundRect(Color(0xFF0B121B), Offset(left + cw * 0.04f, top + ch * 0.74f), Size(cw * 0.16f, ch * 0.26f), CornerRadius(3.dp.toPx()))
            drawRoundRect(Color(0xFF0B121B), Offset(left + cw * 0.80f, top + ch * 0.74f), Size(cw * 0.16f, ch * 0.26f), CornerRadius(3.dp.toPx()))
        }
        if (ui.sim) {
            T("32 ${ui.strings.t("م", "m")}", 14, p.textPrimary, FontWeight.Medium, Modifier.align(BiasAlignment(-0.55f, 0.50f)))
            T("32 ${ui.strings.t("م", "m")}", 14, p.textPrimary, FontWeight.Medium, Modifier.align(BiasAlignment(0.55f, 0.50f)))
        }
    }
}

/** Stylised forward-camera view (tap opens the live camera screen). */
@Composable
private fun RoadCameraPreview(laneAssist: Boolean, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val horizon = h * 0.42f
        drawRect(Brush.verticalGradient(listOf(Color(0xFF9DB8CE), Color(0xFFD5E2EC)), startY = 0f, endY = horizon), size = Size(w, horizon))
        drawRect(Color(0xFF6F7C86), Offset(0f, horizon), Size(w, h - horizon))
        // buildings
        var x = 0f
        val hs = listOf(0.18f, 0.28f, 0.2f, 0.34f, 0.22f, 0.3f, 0.16f)
        hs.forEachIndexed { i, bh ->
            val bw = w * 0.07f
            drawRect(Color(0xFF8FA2B2), Offset(x, horizon - h * bh), Size(bw, h * bh))
            drawRect(Color(0xFF8FA2B2), Offset(w - x - bw, horizon - h * hs[(i + 3) % hs.size]), Size(bw, h * hs[(i + 3) % hs.size]))
            x += bw + w * 0.01f
        }
        val road = Path().apply {
            moveTo(w * 0.44f, horizon); lineTo(w * 0.56f, horizon); lineTo(w * 0.98f, h); lineTo(w * 0.02f, h); close()
        }
        drawPath(road, Color(0xFF59646E))
        if (laneAssist) {
            val path = Path().apply {
                moveTo(w * 0.47f, horizon); lineTo(w * 0.53f, horizon); lineTo(w * 0.72f, h); lineTo(w * 0.28f, h); close()
            }
            drawPath(path, p.eco.copy(alpha = 0.45f))
        }
        drawLine(Color.White.copy(alpha = 0.85f), Offset(w * 0.45f, horizon), Offset(w * 0.08f, h), 2.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.85f), Offset(w * 0.55f, horizon), Offset(w * 0.92f, h), 2.dp.toPx())
    }
}

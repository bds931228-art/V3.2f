package com.chery.eq7cockpit.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chery.eq7cockpit.ui.components.CheryEmblemIcon
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette
import java.util.Locale

/** Every full screen of the cockpit. The first six are the top tabs. */
enum class Screen { HOME, NAV, VEHICLE, ENERGY, ADAS, TRIPS, MEDIA, SETTINGS, VHAL, TRIP_DETAIL }

val TAB_SCREENS = listOf(Screen.HOME, Screen.NAV, Screen.VEHICLE, Screen.ENERGY, Screen.ADAS, Screen.TRIPS)

/** Which top tab is lit for each screen (null = none, like the media player). */
fun Screen.activeTab(): Screen? = when (this) {
    Screen.MEDIA -> null
    Screen.SETTINGS -> Screen.HOME
    Screen.VHAL -> Screen.VEHICLE
    Screen.TRIP_DETAIL -> Screen.TRIPS
    else -> this
}

/** Home, media, settings and the VHAL report share the boxed-tab "home" chrome of the design. */
fun Screen.isHomeFamily(): Boolean =
    this == Screen.HOME || this == Screen.MEDIA || this == Screen.SETTINGS || this == Screen.VHAL

data class NetInfo(val wifi: Boolean = true, val cellular: Boolean = true, val bluetooth: Boolean = false)

data class ChromeInfo(
    val clock: String = "--:--",
    val outsideTempC: Int? = null,
    val soc: Int? = null,
    val net: NetInfo = NetInfo(),
    val voiceListening: Boolean = false
)

/** Cabin climate values shown in the bottom bar. UI preview only: the app never sends HVAC commands. */
data class ClimateState(
    val left: Float = 22f,
    val right: Float = 22f,
    val fan: Int = 3,
    val seatHeat: Boolean = false,
    val recirc: Boolean = false,
    val defrost: Boolean = false,
    val airMode: Int = 0
)

private val TabLabelsAr = listOf("الرئيسية", "الملاحة", "حالة المركبة", "تدفق الطاقة", "السلامة ADAS", "الرحلات والقياسات")
private val TabLabelsEn = listOf("Home", "Navigation", "Vehicle", "Energy", "ADAS Safety", "Trips")

fun tabLabel(screen: Screen, isArabic: Boolean): String {
    val i = TAB_SCREENS.indexOf(screen)
    if (i < 0) return ""
    return if (isArabic) TabLabelsAr[i] else TabLabelsEn[i]
}

@Composable
private fun TabIcon(screen: Screen, tint: Color, size: Number = 22) {
    when (screen) {
        Screen.HOME -> Ic(Icons.Rounded.Home, size, tint)
        Screen.NAV -> Ic(Icons.Rounded.Navigation, size, tint)
        Screen.VEHICLE -> Ic(Icons.Rounded.DirectionsCar, size, tint)
        Screen.ENERGY -> Ic(Icons.Rounded.SwapHoriz, size, tint)
        Screen.ADAS -> SteeringIcon(size, tint)
        else -> Ic(Icons.Rounded.ShowChart, size, tint)
    }
}

// ───────────────────────────── top status bar ─────────────────────────────

@Composable
private fun BatteryGlyph(percent: Int?, tint: Color) {
    Canvas(Modifier.size(width = 26.dp, height = 13.dp)) {
        val w = size.width
        val h = size.height
        val body = w - 3.dp.toPx()
        drawRoundRect(tint, Offset.Zero, Size(body, h), CornerRadius(3.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.4.dp.toPx()))
        drawRoundRect(tint, Offset(body + 1.dp.toPx(), h * 0.3f), Size(2.dp.toPx(), h * 0.4f), CornerRadius(1.dp.toPx()))
        val f = ((percent ?: 0) / 100f).coerceIn(0f, 1f)
        if (f > 0f) {
            val pad = 2.dp.toPx()
            drawRoundRect(tint, Offset(pad, pad), Size((body - pad * 2f) * f, h - pad * 2f), CornerRadius(1.5.dp.toPx()))
        }
    }
}

@Composable
fun TopStatusBar(
    isArabic: Boolean,
    chrome: ChromeInfo,
    voicePill: Boolean,
    showBluetooth: Boolean,
    onVoice: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalCockpitPalette.current
    val soft = p.textPrimary.copy(alpha = 0.78f)
    Box(modifier.fillMaxWidth().height(44.dp)) {
        // brand (tap → settings)
        Row(
            Modifier.align(Alignment.CenterStart).padding(start = 27.dp).tap(onOpenSettings),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            CheryEmblemIcon(Modifier.size(width = 46.dp, height = 24.dp), accentColor = Color(0xFFC9D3DE))
            T("CHERY eQ7 COCKPIT v3.2", 15, soft, letterSpacing = 0.5.sp)
        }

        // voice assistant status
        val voiceText = when {
            chrome.voiceListening -> if (isArabic) "مساعد شيري الصوتي: جارٍ الاستماع" else "Chery Voice: Listening"
            else -> if (isArabic) "مساعد شيري الصوتي: مستعد" else "Chery Voice: Ready"
        }
        val pillShape = RoundedCornerShape(bottomStart = 22.dp, bottomEnd = 22.dp)
        val voiceMod = Modifier
            .align(Alignment.TopCenter)
            .then(
                if (voicePill) Modifier
                    .clip(pillShape)
                    .background(Brush.verticalGradient(listOf(Color(0xFF14212F), Color(0xFF0F1A28))))
                    .border(1.dp, p.accent.copy(alpha = 0.30f), pillShape)
                    .padding(horizontal = 26.dp)
                    .height(40.dp)
                else Modifier.fillMaxHeight().padding(horizontal = 8.dp)
            )
            .tap(onVoice)
        Row(
            voiceMod,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            T(voiceText, 15.5f, p.textPrimary.copy(alpha = 0.92f))
            if (voicePill) {
                Box(
                    Modifier.size(20.dp).clip(CircleShape).background(p.accent.copy(alpha = 0.18f))
                        .border(1.2.dp, p.accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) { Box(Modifier.size(8.dp).clip(CircleShape).background(p.accent)) }
            } else {
                Ic(Icons.Rounded.GraphicEq, 22, p.accent)
            }
        }

        // clock / temp / connectivity / battery
        Row(
            Modifier.align(Alignment.CenterEnd).padding(end = 27.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            T(chrome.clock, 15, soft)
            T(chrome.outsideTempC?.let { "$it°C" } ?: "--°C", 15, soft)
            if (showBluetooth) Ic(Icons.Rounded.Bluetooth, 17, soft.copy(alpha = if (chrome.net.bluetooth) 0.9f else 0.45f))
            Ic(Icons.Rounded.SignalCellularAlt, 18, soft.copy(alpha = if (chrome.net.cellular) 0.9f else 0.35f))
            Ic(Icons.Rounded.Wifi, 18, soft.copy(alpha = if (chrome.net.wifi) 0.9f else 0.35f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BatteryGlyph(chrome.soc, soft)
                T(chrome.soc?.let { "$it%" } ?: "--%", 15, soft)
            }
        }
    }
}

// ───────────────────────────── tab bars ─────────────────────────────

@Composable
private fun BoxedTabs(active: Screen?, weakActive: Boolean, isArabic: Boolean, onNavigate: (Screen) -> Unit) {
    val p = LocalCockpitPalette.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 26.dp),
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        TAB_SCREENS.forEach { s ->
            val on = s == active
            val shape = RoundedCornerShape(12.dp)
            val strong = on && !weakActive
            Box(
                Modifier
                    .weight(1f)
                    .height(49.dp)
                    .clip(shape)
                    .background(
                        if (strong) Brush.verticalGradient(listOf(Color(0xFF123247), Color(0xFF0E2536)))
                        else Brush.verticalGradient(listOf(p.tabFill, p.tabFill.copy(alpha = 0.85f)))
                    )
                    .border(
                        if (strong) 1.6.dp else 1.dp,
                        if (strong) p.accent else p.hairline.copy(alpha = 0.7f),
                        shape
                    )
                    .tap { onNavigate(s) },
                contentAlignment = Alignment.Center
            ) {
                // icon sits on the right of the label (RTL reading order of the design)
                Rtl {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        TabIcon(s, if (on) p.accent else p.textSecondary.copy(alpha = 0.95f), 22)
                        T(
                            tabLabel(s, isArabic), 16,
                            if (on) p.textPrimary else p.textPrimary.copy(alpha = 0.82f),
                            if (on) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                if (on && weakActive) {
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.8f).height(2.dp)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, p.accent, Color.Transparent)))
                    )
                }
            }
        }
    }
}

@Composable
private fun FlatTabs(active: Screen?, isArabic: Boolean, onNavigate: (Screen) -> Unit) {
    val p = LocalCockpitPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
            TAB_SCREENS.forEach { s ->
                val on = s == active
                Box(
                    Modifier
                        .weight(1f)
                        .height(46.dp)
                        .then(
                            if (on) Modifier.background(
                                Brush.verticalGradient(listOf(Color.Transparent, p.accent.copy(alpha = 0.16f)))
                            ) else Modifier
                        )
                        .tap { onNavigate(s) },
                    contentAlignment = Alignment.Center
                ) {
                    Rtl {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TabIcon(s, if (on) p.accent else p.textSecondary, 21)
                            T(
                                tabLabel(s, isArabic), 16,
                                if (on) p.accent else p.textPrimary.copy(alpha = 0.78f),
                                if (on) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                    if (on) {
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(2.dp)
                                .background(Brush.horizontalGradient(listOf(Color.Transparent, p.accent, Color.Transparent)))
                        )
                    }
                }
            }
        }
        HDivider(Modifier.padding(horizontal = 14.dp))
    }
}

// ───────────────────────────── climate bars (UI preview only) ─────────────────────────────

private fun fmtTemp(v: Float) = String.format(Locale.US, "%.1f", v)

@Composable
private fun TempStepper(
    value: Float,
    warmRight: Boolean,
    tempSize: Number = 22,
    onChange: (Float) -> Unit
) {
    val p = LocalCockpitPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Ic(Icons.Rounded.ChevronLeft, 24, p.textSecondary, Modifier.tap { onChange((value - 0.5f).coerceAtLeast(16f)) })
        Row(verticalAlignment = Alignment.Bottom) {
            T(fmtTemp(value), tempSize, p.textPrimary, FontWeight.Medium)
            T("°C", tempSize.toFloat() * 0.6f, p.textSecondary, modifier = Modifier.padding(bottom = 2.dp))
        }
        Ic(
            Icons.Rounded.ChevronRight, 24,
            if (warmRight) Color(0xFFFF5A52) else p.textSecondary,
            Modifier.tap { onChange((value + 0.5f).coerceAtMost(30f)) }
        )
    }
}

@Composable
private fun ClimateIcons(c: ClimateState, onClimate: (ClimateState) -> Unit, spacing: Int = 34) {
    val p = LocalCockpitPalette.current
    val red = Color(0xFFFF5A52)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.dp)) {
        Ic(Icons.Rounded.EventSeat, 25, if (c.seatHeat) red else red.copy(alpha = 0.75f), Modifier.tap { onClimate(c.copy(seatHeat = !c.seatHeat)) })
        Ic(Icons.Rounded.Air, 25, p.textPrimary.copy(alpha = 0.85f), Modifier.tap { onClimate(c.copy(airMode = (c.airMode + 1) % 3)) })
        Box(Modifier.tap { onClimate(c.copy(fan = if (c.fan >= 7) 1 else c.fan + 1)) }) { FanIcon(27, p.accent) }
        Ic(Icons.Rounded.DirectionsCar, 25, if (c.recirc) p.accent else p.accent.copy(alpha = 0.8f), Modifier.tap { onClimate(c.copy(recirc = !c.recirc)) })
        Ic(Icons.Rounded.AcUnit, 25, if (c.defrost) p.accent else p.textPrimary.copy(alpha = 0.78f), Modifier.tap { onClimate(c.copy(defrost = !c.defrost)) })
    }
}

@Composable
fun ClimateBarFull(
    c: ClimateState,
    doorsText: String,
    lightsText: String,
    doorsLocked: Boolean?,
    onClimate: (ClimateState) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalCockpitPalette.current
    Column(modifier.fillMaxWidth().height(51.dp).background(p.barBg)) {
        HDivider()
        Row(
            Modifier.fillMaxSize().padding(horizontal = 36.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(40.dp)) {
                TempStepper(c.left, false) { onClimate(c.copy(left = it)) }
                TempStepper(c.right, true) { onClimate(c.copy(right = it)) }
            }
            VDivider(Modifier.padding(vertical = 10.dp))
            ClimateIcons(c, onClimate)
            VDivider(Modifier.padding(vertical = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Rtl { T(doorsText, 15, p.textPrimary.copy(alpha = 0.92f)) }
                    Ic(if (doorsLocked == false) Icons.Rounded.LockOpen else Icons.Rounded.Lock, 20, p.textSecondary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Rtl { T(lightsText, 15, p.textPrimary.copy(alpha = 0.92f)) }
                    Ic(Icons.Rounded.LightMode, 22, p.textSecondary)
                }
            }
        }
    }
}

@Composable
fun ClimateBarWide(
    c: ClimateState,
    onClimate: (ClimateState) -> Unit,
    onHome: () -> Unit,
    onApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalCockpitPalette.current
    Column(modifier.fillMaxWidth().height(52.dp).background(p.barBg)) {
        HDivider()
        Row(
            Modifier.fillMaxSize().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Ic(Icons.Rounded.Home, 27, p.textPrimary, Modifier.tap(onHome))
            TempStepper(c.left, false, 21) { onClimate(c.copy(left = it)) }
            VDivider(Modifier.padding(vertical = 12.dp))
            ClimateIcons(c, onClimate, spacing = 30)
            VDivider(Modifier.padding(vertical = 12.dp))
            TempStepper(c.right, false, 21) { onClimate(c.copy(right = it)) }
            Ic(Icons.Rounded.Apps, 27, p.textPrimary, Modifier.tap(onApps))
        }
    }
}

@Composable
fun ClimatePill(
    c: ClimateState,
    onClimate: (ClimateState) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalCockpitPalette.current
    val shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    Row(
        modifier
            .width(540.dp)
            .height(46.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF2131F2E), Color(0xF20D1623))))
            .border(1.dp, p.hairline, shape)
            .padding(horizontal = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            T(fmtTemp(c.left), 21, p.textPrimary, FontWeight.Medium)
            T("°C", 13, p.textSecondary, modifier = Modifier.padding(bottom = 2.dp))
        }
        Ic(Icons.Rounded.ExpandMore, 22, p.accent, Modifier.tap { onClimate(c.copy(left = (c.left - 0.5f).coerceAtLeast(16f))) })
        Ic(Icons.Rounded.Waves, 22, p.textPrimary.copy(alpha = 0.8f), Modifier.tap { onClimate(c.copy(defrost = !c.defrost)) })
        Ic(Icons.Rounded.Air, 22, p.textPrimary.copy(alpha = 0.8f), Modifier.tap { onClimate(c.copy(airMode = (c.airMode + 1) % 3)) })
        Box(Modifier.tap { onClimate(c.copy(fan = if (c.fan >= 7) 1 else c.fan + 1)) }) { FanIcon(25, p.accent) }
        Ic(Icons.Rounded.DirectionsCar, 22, p.textPrimary.copy(alpha = 0.8f), Modifier.tap { onClimate(c.copy(recirc = !c.recirc)) })
        Ic(Icons.Rounded.ExpandLess, 22, Color(0xFFFF5A52), Modifier.tap { onClimate(c.copy(right = (c.right + 0.5f).coerceAtMost(30f))) })
        Row(verticalAlignment = Alignment.Bottom) {
            T(fmtTemp(c.right), 21, p.textPrimary, FontWeight.Medium)
            T("°C", 13, p.textSecondary, modifier = Modifier.padding(bottom = 2.dp))
        }
    }
}

// ───────────────────────────── scaffold ─────────────────────────────

@Composable
fun CockpitScaffold(
    screen: Screen,
    isArabic: Boolean,
    chrome: ChromeInfo,
    climate: ClimateState,
    doorsText: String,
    lightsText: String,
    doorsLocked: Boolean?,
    onClimate: (ClimateState) -> Unit,
    onNavigate: (Screen) -> Unit,
    onVoice: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalCockpitPalette.current
    val home = screen.isHomeFamily()
    val fullBleed = screen == Screen.NAV
    val bottomKind = when {
        home -> 0
        screen == Screen.ADAS -> 1
        else -> 2
    }

    Ltr {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(p.bgElevated, p.bg, p.bg)
                    )
                )
        ) {
            Column(Modifier.fillMaxSize()) {
                TopStatusBar(
                    isArabic = isArabic,
                    chrome = chrome,
                    voicePill = !home,
                    showBluetooth = screen == Screen.NAV || screen == Screen.VEHICLE,
                    onVoice = onVoice,
                    onOpenSettings = { onNavigate(Screen.SETTINGS) },
                    modifier = Modifier.background(if (fullBleed) p.barBg.copy(alpha = 0.55f) else Color.Transparent)
                )
                if (home) {
                    Spacer(Modifier.height(20.dp))
                    BoxedTabs(screen.activeTab(), screen == Screen.SETTINGS, isArabic, onNavigate)
                    Spacer(Modifier.height(26.dp))
                } else {
                    Spacer(Modifier.height(4.dp))
                    FlatTabs(screen.activeTab(), isArabic, onNavigate)
                    if (!fullBleed) Spacer(Modifier.height(12.dp))
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (fullBleed) 0.dp else if (home) 26.dp else 18.dp,
                            vertical = 0.dp
                        )
                        .padding(bottom = if (fullBleed) 0.dp else if (bottomKind == 2) 56.dp else 12.dp),
                    content = content
                )
                when (bottomKind) {
                    0 -> ClimateBarFull(climate, doorsText, lightsText, doorsLocked, onClimate)
                    1 -> ClimateBarWide(climate, onClimate, onHome = { onNavigate(Screen.HOME) }, onApps = { onNavigate(Screen.MEDIA) })
                    else -> Spacer(Modifier.height(0.dp))
                }
            }
            if (bottomKind == 2) {
                ClimatePill(climate, onClimate, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

package com.chery.eq7cockpit

import android.content.Context
import android.media.AudioManager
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chery.eq7cockpit.ui.*
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette
import com.chery.eq7cockpit.ui.theme.ThemeMode
import kotlin.math.abs
import kotlin.math.sin

// ───────────────────────────── shared small controls ─────────────────────────────

@Composable
fun CockpitSwitch(on: Boolean, onToggle: () -> Unit) {
    val p = LocalCockpitPalette.current
    Box(
        Modifier
            .size(width = 48.dp, height = 26.dp)
            .clip(RoundedCornerShape(50))
            .background(if (on) p.accent else p.hairline)
            .tap(onToggle)
            .padding(3.dp),
        contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(Color.White))
    }
}

@Composable
private fun SegmentedPill(items: List<String>, selected: Int, itemWidth: Int = 98, height: Int = 40, onSelect: (Int) -> Unit) {
    val p = LocalCockpitPalette.current
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(p.chip).border(1.dp, p.hairline, shape).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .width(itemWidth.dp)
                    .height((height - 6).dp)
                    .clip(shape)
                    .then(
                        if (on) Modifier.background(Brush.verticalGradient(listOf(Color(0xFF52C9F2), Color(0xFF2FA6DC))))
                        else Modifier
                    )
                    .tap { onSelect(i) },
                contentAlignment = Alignment.Center
            ) {
                T(label, 15, if (on) Color(0xFF04141F) else p.textPrimary.copy(alpha = 0.8f), if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

// ───────────────────────────── MEDIA PLAYER ─────────────────────────────

private data class DemoTrack(val ar: String, val en: String, val sec: Int)

private val demoPlaylist = listOf(
    DemoTrack("طريق السفر", "Open Road", 255),
    DemoTrack("أضواء المساء", "Evening Lights", 228),
    DemoTrack("هدوء المدينة", "City Calm", 302),
    DemoTrack("رحلة الصباح", "Morning Ride", 200)
)

@Composable
fun MediaScreen(ui: CockpitUi, a: CockpitActions) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    // visual order (left → right): local files, USB, FM, Bluetooth(active in the design)
    val order = listOf(3, 2, 1, 0)
    val local = ui.mediaSource >= 2

    val title: String
    val subtitle: String
    val posMs: Int
    val durMs: Int
    val playing: Boolean
    val names: List<String>
    val durs: List<Int>
    val current: Int
    if (ui.sim) {
        title = s.t(demoPlaylist[0].ar, demoPlaylist[0].en)
        subtitle = s.t("موسيقى هادئة", "Calm music")
        posMs = 102_000; durMs = 255_000; playing = true
        names = demoPlaylist.map { s.t(it.ar, it.en) }
        durs = demoPlaylist.map { it.sec * 1000 }
        current = 0
    } else if (local) {
        title = PlayerService.title?.takeIf { it.isNotBlank() } ?: "--"
        subtitle = mediaSourceLabel(ui.mediaSource, s.isArabic)
        posMs = PlayerService.positionMs; durMs = PlayerService.durationMs; playing = PlayerService.playing
        names = PlayerService.queueTitles; durs = PlayerService.queueDurations; current = PlayerService.currentIndex
    } else {
        title = if (ui.mediaSource == 0) s.t("جهاز بلوتوث", "Bluetooth device") else s.t("راديو FM", "FM radio")
        subtitle = if (ui.mediaSource == 0) s.t("التحكم عبر أزرار الوسائط", "Controlled with media keys")
        else s.t("يُدار عبر راديو السيارة", "Handled by the car radio")
        posMs = 0; durMs = 0; playing = false
        names = emptyList(); durs = emptyList(); current = -1
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            T(s.t("مشغل الوسائط", "Media Player"), 27, FontWeight.Bold)
            Ltr {
                SegmentedPill(order.map { mediaSourceLabel(it, s.isArabic) }, order.indexOf(ui.mediaSource)) { a.onSetMediaSource(order[it]) }
            }
        }
        Ltr {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // player card
                Panel(Modifier.weight(1f).fillMaxHeight(), rtl = false, padding = PaddingValues(18.dp)) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        BoxWithConstraints(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true)) {
                            AlbumArt(minOf(maxWidth.value.toInt(), maxHeight.value.toInt()).coerceAtLeast(120), Modifier.align(Alignment.Center))
                        }
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                Column {
                                    T(title, 29, p.textPrimary, FontWeight.SemiBold, Modifier.widthIn(max = 260.dp))
                                    T(subtitle, 17, p.textSecondary)
                                }
                                Waveform(playing, Modifier.size(width = 200.dp, height = 56.dp))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                SeekBar(if (durMs > 0) posMs.toFloat() / durMs else 0f)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    T(fmtTime(posMs), 13, p.textSecondary)
                                    T(fmtTime(durMs), 13, p.textSecondary)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Ic(Icons.Rounded.Shuffle, 24, p.textSecondary)
                                Spacer(Modifier.weight(1f))
                                Ic(Icons.Rounded.SkipPrevious, 30, p.textPrimary, Modifier.tap { a.onMedia("prev") })
                                Spacer(Modifier.width(22.dp))
                                Box(
                                    Modifier.size(58.dp).clip(CircleShape).border(2.dp, p.accent, CircleShape).tap { a.onMedia("toggle") },
                                    contentAlignment = Alignment.Center
                                ) { Ic(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 32, p.textPrimary) }
                                Spacer(Modifier.width(22.dp))
                                Ic(Icons.Rounded.SkipNext, 30, p.textPrimary, Modifier.tap { a.onMedia("next") })
                                Spacer(Modifier.weight(1f))
                                Ic(Icons.Rounded.Repeat, 24, p.textSecondary)
                                Spacer(Modifier.width(26.dp))
                                VolumeControl(ui.sim)
                            }
                        }
                    }
                }
                // playlist
                Panel(Modifier.width(300.dp).fillMaxHeight(), padding = PaddingValues(14.dp)) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            T(s.t("قائمة التشغيل", "Playlist"), 17.5f, FontWeight.Bold)
                            Ic(Icons.Rounded.FormatListBulleted, 21, p.textSecondary)
                        }
                        if (names.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                T(
                                    if (local) s.t("لا توجد ملفات صوتية", "No audio files found") else s.t("لا توجد قائمة لهذا المصدر", "No playlist for this source"),
                                    13.5f, p.textSecondary, maxLines = 2, align = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(Modifier.fillMaxSize()) {
                                itemsIndexed(names) { i, name ->
                                    val on = i == current
                                    Column(Modifier.fillMaxWidth().tap { if (!ui.sim) a.onMedia("index:$i") }) {
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .height(44.dp)
                                                .then(
                                                    if (on) Modifier
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(p.accent.copy(alpha = 0.13f))
                                                        .border(1.dp, p.accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                                                    else Modifier
                                                )
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            T(
                                                name + "  -  " + fmtTime(durs.getOrElse(i) { 0 }), 15,
                                                if (on) p.accent else p.textPrimary.copy(alpha = 0.9f), modifier = Modifier.weight(1f)
                                            )
                                            if (on) Ic(Icons.Rounded.GraphicEq, 20, p.accent)
                                            else if (i == current + 1) Ic(Icons.Rounded.PlayArrow, 20, p.textSecondary)
                                        }
                                        if (!on) HDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeekBar(fraction: Float) {
    val p = LocalCockpitPalette.current
    BoxWithConstraints(Modifier.fillMaxWidth().height(16.dp), contentAlignment = Alignment.CenterStart) {
        ProgressBar(fraction, Modifier.fillMaxWidth(), height = 5.dp)
        Box(
            Modifier
                .offset(x = maxWidth * fraction.coerceIn(0f, 1f) - 8.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(p.accent)
        )
    }
}

@Composable
private fun VolumeControl(sim: Boolean) {
    val p = LocalCockpitPalette.current
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var vol by remember { mutableStateOf(if (sim) 0.7f else am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Ic(if (vol <= 0.01f) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, 24, p.textSecondary)
        Slider(
            value = vol,
            onValueChange = {
                vol = it
                if (!sim) try { am.setStreamVolume(AudioManager.STREAM_MUSIC, (it * max).toInt(), 0) } catch (_: Throwable) {}
            },
            modifier = Modifier.width(150.dp),
            colors = SliderDefaults.colors(
                thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.hairline
            )
        )
    }
}

@Composable
private fun Waveform(active: Boolean, modifier: Modifier) {
    val p = LocalCockpitPalette.current
    val inf = rememberInfiniteTransition(label = "wave")
    val t by inf.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "t")
    Canvas(modifier) {
        val n = 38
        val gap = size.width / n
        for (i in 0 until n) {
            val env = 1f - abs(i - n / 2f) / (n / 2f) * 0.55f
            val h = size.height * (0.18f + 0.82f * env * (0.5f + 0.5f * sin(i * 0.9f + if (active) t else 0f)).coerceIn(0f, 1f))
            val x = gap * i + gap / 2f
            drawLine(
                p.accent.copy(alpha = 0.35f + 0.5f * env), Offset(x, (size.height - h) / 2f), Offset(x, (size.height + h) / 2f),
                2.2.dp.toPx(), StrokeCap.Round
            )
        }
    }
}

// ───────────────────────────── SETTINGS ─────────────────────────────

@Composable
fun SettingsScreen(ui: CockpitUi, a: CockpitActions) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth().height(300.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            // ── steering wheel customisation (right in the design) ──
            Panel(Modifier.weight(1f).fillMaxHeight(), padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    T(s.t("تخصيص أزرار عجلة القيادة", "Steering wheel buttons"), 19, FontWeight.Bold)
                    Ltr {
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            WheelArt(Modifier.size(210.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SteeringSlot.values().forEach { slot -> SlotRow(ui, a, slot) }
                            }
                        }
                    }
                }
            }
            // ── system & safety settings (left in the design) ──
            Panel(Modifier.weight(1f).fillMaxHeight(), rtl = false, padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    T(s.t("إعدادات النظام والسلامة", "System & safety"), 19, FontWeight.Bold, Modifier.fillMaxWidth(), align = TextAlign.End)
                    SettingLine(Icons.Rounded.PlayCircleOutline, s.t("التشغيل التلقائي عند الإقلاع", "Auto-launch on boot")) {
                        OnOff(ui.autoLaunch, s, a.onToggleAutoLaunch)
                    }
                    SettingLine(Icons.Rounded.Speed, s.t("تنبيه تجاوز السرعة", "Overspeed alert")) {
                        Tile(Modifier.height(30.dp), radius = 8.dp, padding = PaddingValues(horizontal = 6.dp)) {
                            Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Ic(Icons.Rounded.Remove, 18, p.textPrimary, Modifier.tap { a.onSetOverspeedMargin((ui.overspeedMargin - 1).coerceAtLeast(0)) })
                                T("+${ui.overspeedMargin} ${s.speedUnit}", 13, p.textPrimary)
                                Ic(Icons.Rounded.Add, 18, p.textPrimary, Modifier.tap { a.onSetOverspeedMargin((ui.overspeedMargin + 1).coerceAtMost(30)) })
                            }
                        }
                        OnOff(ui.voiceEnabled, s, a.onToggleVoiceAlerts)
                    }
                    SettingLine(null, s.t("شاشة HUD العائمة", "Floating HUD"), iconContent = { HudBadge(p.textSecondary, 20) }) {
                        OnOff(ui.hudRunning, s, a.onToggleHudOverlay)
                    }
                    SettingLine(Icons.Rounded.Translate, s.t("اللغة", "Language")) {
                        val langs = listOf(AppLanguage.EN, AppLanguage.AR)
                        SegmentedPill(langs.map { it.label }, langs.indexOf(ui.language), itemWidth = 82, height = 34) { a.onSetLanguage(langs[it]) }
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(p.accent.copy(alpha = 0.10f))
                            .border(1.4.dp, p.accent.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                            .tap { a.onNavigate(Screen.VHAL) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        T(s.t("تقرير فحص VHAL (CarProbe)", "VHAL (CarProbe) check report"), 15.5f, p.textPrimary, FontWeight.Medium)
                        Spacer(Modifier.width(10.dp))
                        Ic(Icons.Rounded.Build, 22, p.accent)
                    }
                }
            }
        }
        AdvancedSettings(ui, a)
    }
}

@Composable
private fun OnOff(on: Boolean, s: CockpitStrings, onToggle: () -> Unit) {
    val p = LocalCockpitPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CockpitSwitch(on, onToggle)
        T(if (on) s.t("مفعل", "On") else s.t("معطل", "Off"), 14.5f, if (on) p.textPrimary else p.textSecondary)
    }
}

@Composable
private fun SettingLine(
    icon: ImageVector?,
    label: String,
    iconContent: (@Composable () -> Unit)? = null,
    controls: @Composable () -> Unit
) {
    val p = LocalCockpitPalette.current
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().height(38.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { controls() }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                T(label, 16.5f, p.textPrimary)
                if (iconContent != null) iconContent() else if (icon != null) Ic(icon, 22, p.textSecondary)
            }
        }
        HDivider()
    }
}

private fun slotIcon(slot: SteeringSlot): ImageVector = when (slot) {
    SteeringSlot.VOICE -> Icons.Rounded.Mic
    SteeringSlot.NEXT -> Icons.Rounded.SkipNext
    SteeringSlot.MUTE -> Icons.Rounded.VolumeOff
    SteeringSlot.MENU -> Icons.Rounded.FormatListBulleted
}

@Composable
private fun SlotRow(ui: CockpitUi, a: CockpitActions, slot: SteeringSlot) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    var open by remember { mutableStateOf(false) }
    val action = ui.steering.slotActions[slot] ?: slot.default
    Box {
        Tile(Modifier.fillMaxWidth().height(42.dp).tap { open = true }, radius = 10.dp, padding = PaddingValues(horizontal = 12.dp)) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Ic(Icons.Rounded.ExpandMore, 20, p.textSecondary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Rtl {
                        T(
                            slot.label(s.isArabic) + "  ←  " + (if (s.isArabic) action.labelAr else action.labelEn),
                            14.5f, p.textPrimary
                        )
                    }
                    Ic(slotIcon(slot), 20, p.textSecondary)
                }
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SteeringAction.values().forEach { act ->
                DropdownMenuItem(
                    text = { Text(if (s.isArabic) act.labelAr else act.labelEn) },
                    onClick = { a.onSetSteeringSlot(slot, act); open = false }
                )
            }
        }
    }
}

@Composable
private fun WheelArt(modifier: Modifier) {
    val p = LocalCockpitPalette.current
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.minDimension
            val c = Offset(size.width / 2f, size.height / 2f)
            // rim
            drawCircle(Color(0xFF151C26), radius = s * 0.44f, center = c, style = Stroke(s * 0.12f))
            drawCircle(Color(0xFF2B3644), radius = s * 0.485f, center = c, style = Stroke(1.5.dp.toPx()))
            // spokes
            drawRoundRect(Color(0xFF1A222D), Offset(c.x - s * 0.40f, c.y - s * 0.05f), Size(s * 0.80f, s * 0.16f), CornerRadius(s * 0.07f))
            // hub
            drawRoundRect(Color(0xFF202A36), Offset(c.x - s * 0.17f, c.y - s * 0.15f), Size(s * 0.34f, s * 0.34f), CornerRadius(s * 0.10f))
            // glowing button clusters
            listOf(-1f, 1f).forEach { side ->
                val x = c.x + side * s * 0.27f
                drawRoundRect(p.accent.copy(alpha = 0.16f), Offset(x - s * 0.085f, c.y - s * 0.10f), Size(s * 0.17f, s * 0.2f), CornerRadius(s * 0.04f))
                drawRoundRect(p.accent.copy(alpha = 0.85f), Offset(x - s * 0.075f, c.y - s * 0.085f), Size(s * 0.15f, s * 0.17f), CornerRadius(s * 0.035f), style = Stroke(1.6.dp.toPx()))
                for (k in 0..2) {
                    drawLine(p.accent.copy(alpha = 0.8f), Offset(x - s * 0.04f, c.y - s * 0.04f + k * s * 0.04f), Offset(x + s * 0.04f, c.y - s * 0.04f + k * s * 0.04f), 1.4.dp.toPx())
                }
            }
        }
        T("CHERY", 10, p.textSecondary, FontWeight.Medium, letterSpacing = 2.sp)
    }
}

// ───────────────────────────── advanced (below the fold) ─────────────────────────────

@Composable
private fun AdvancedSettings(ui: CockpitUi, a: CockpitActions) {
    val p = LocalCockpitPalette.current
    val s = ui.strings
    Panel(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            T(s.t("إعدادات متقدمة", "Advanced"), 19, FontWeight.Bold)
            HDivider()
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                T(s.dataSourceLabel, 15, p.textSecondary)
                listOf(s.sourceAuto, s.sourceCar, s.sourceSim).forEachIndexed { i, label ->
                    ChoiceChip(label, ui.mode == i) { a.onSetMode(i) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                T(s.themeLabel, 15, p.textSecondary)
                listOf(ThemeMode.AUTO to s.themeAuto, ThemeMode.DARK to s.themeDark, ThemeMode.LIGHT to s.themeLight).forEach { (m, label) ->
                    ChoiceChip(label, ui.themeMode == m) { a.onSetThemeMode(m) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f)) {
                    StreetSpeedSourceDropdown(
                        selected = ui.speedSource, isArabic = s.isArabic, label = s.streetLimitSourceLabel,
                        onSelect = a.onSelectSpeedSource, onRefreshOsm = a.onRefreshOsm, modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(Modifier.weight(1f)) {
                    ManualSpeedLimitDropdown(
                        current = ui.manualLimit, isArabic = s.isArabic, label = s.manualLimitPresetLabel,
                        unit = s.speedUnit, onChange = a.onSetManualLimit, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                ChoiceChip(s.t("قفل الشاشات أثناء القيادة", "Lock data screens while driving") + ": " + if (ui.moveLock) s.t("مفعل", "On") else s.t("معطل", "Off"), ui.moveLock, a.onToggleMoveLock)
                ChoiceChip(s.testVoice, false, a.onTestVoice)
                ChoiceChip(s.voiceCommand, false, a.onStartVoiceCommand)
                ChoiceChip(s.enterPip, false, a.onEnterPip)
                if (!ui.overlayAllowed) ChoiceChip(s.t("السماح بالعرض فوق التطبيقات", "Allow overlay permission"), false, a.onRequestOverlayPermission)
            }
            HDivider()
            T(s.steeringMappingTitle, 15.5f, p.textPrimary, FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(
                    SteeringAction.MEDIA_PREV, SteeringAction.MEDIA_PLAY_PAUSE, SteeringAction.VOICE_CMD, SteeringAction.OPEN_HOME
                ).forEach { act ->
                    val learning = ui.steering.learningAction == act
                    ChoiceChip(
                        (if (s.isArabic) act.labelAr else act.labelEn) + ": " + (if (learning) s.pressKeyPrompt else ui.steering.bindingLabel(act, s.isArabic)),
                        learning
                    ) { a.onStartLearnKey(if (learning) null else act) }
                }
                ChoiceChip(s.resetKeys, false, a.onResetKeys)
            }
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalCockpitPalette.current
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) p.accent.copy(alpha = 0.16f) else p.chip)
            .border(1.dp, if (selected) p.accent else p.hairline, shape)
            .tap(onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        T(label, 13.5f, if (selected) p.accent else p.textPrimary, maxLines = 2)
    }
}

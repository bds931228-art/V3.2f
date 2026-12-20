package com.chery.eq7cockpit

import com.chery.eq7cockpit.ui.ClimateState
import com.chery.eq7cockpit.ui.Screen
import com.chery.eq7cockpit.ui.theme.ThemeMode

/** Immutable snapshot of everything the screens display (built once per frame in MainActivity). */
class CockpitUi(
    val strings: CockpitStrings,
    val t: Telemetry,
    val mode: Int,
    val limit: SpeedLimitState,
    val speedSource: StreetSpeedSource,
    val manualLimit: Int,
    val weather: WeatherState,
    val guidance: Guidance?,
    val consumption: List<Float>,
    val probe: CarProbe,
    val adas: AdasState,
    val logger: TripLogger,
    val clock: String,
    val climate: ClimateState,
    val driveModeIdx: Int,
    val regenIdx: Int,
    val mediaSource: Int,
    val language: AppLanguage,
    val themeMode: ThemeMode,
    val displayTitle: String,
    val voiceEnabled: Boolean,
    val autoLaunch: Boolean,
    val moveLock: Boolean,
    val overspeedMargin: Int,
    val hudRunning: Boolean,
    val overlayAllowed: Boolean,
    val steering: SteeringMapper,
    val followGps: Boolean,
    val lat: Double,
    val lon: Double,
    val gpsFresh: Boolean,
    val probeTick: Int
) {
    val sim: Boolean get() = mode == 2
    val isOverspeed: Boolean get() = limit.isOver(t.speed)
}

data class CockpitActions(
    val onMedia: (String) -> Unit,
    val onNavigateExternal: (String?) -> Unit,
    val onExportVhal: () -> Unit,
    val onOpenSpeedLimitDialog: () -> Unit,
    val onSelectSpeedSource: (StreetSpeedSource) -> Unit,
    val onSetManualLimit: (Int) -> Unit,
    val onRefreshOsm: () -> Unit,
    val onRequestCameraPermission: () -> Unit,
    val onOpenNativeCamera: () -> Unit,
    val onSetMode: (Int) -> Unit,
    val onSetLanguage: (AppLanguage) -> Unit,
    val onSetDisplayTitle: (String) -> Unit,
    val onSetThemeMode: (ThemeMode) -> Unit,
    val onToggleVoiceAlerts: () -> Unit,
    val onToggleMoveLock: () -> Unit,
    val onTestVoice: () -> Unit,
    val onStartVoiceCommand: () -> Unit,
    val onToggleHudOverlay: () -> Unit,
    val onRequestOverlayPermission: () -> Unit,
    val onEnterPip: () -> Unit,
    val onToggleAutoLaunch: () -> Unit,
    val onToggleFollowGps: () -> Unit,
    val onStartTrip: () -> Unit,
    val onStopTrip: () -> Unit,
    val onClearTrips: () -> Unit,
    val onExportTripsCsv: () -> Unit,
    val onToggleAutoTrip: () -> Unit,
    val onAddDemoTrip: () -> Unit,
    val onUpdateAdas: (AdasState) -> Unit,
    val onStartLearnKey: (SteeringAction?) -> Unit,
    val onResetKeys: () -> Unit,
    // ── new in the redesigned cockpit ──
    val onNavigate: (Screen) -> Unit,
    val onOpenTrip: (TripRecord) -> Unit,
    val onOpenCamera: () -> Unit,
    val onSetOverspeedMargin: (Int) -> Unit,
    val onSetMediaSource: (Int) -> Unit,
    val onSetSteeringSlot: (SteeringSlot, SteeringAction) -> Unit,
    val onRescanVhal: () -> Unit,
    val onCycleDriveMode: () -> Unit,
    val onCycleRegen: () -> Unit
)

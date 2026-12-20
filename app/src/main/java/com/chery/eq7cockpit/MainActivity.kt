package com.chery.eq7cockpit

import android.Manifest
import android.app.PictureInPictureParams
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognizerIntent
import android.util.Rational
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.chery.eq7cockpit.ui.*
import com.chery.eq7cockpit.ui.theme.CheryEq7CockpitTheme
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette
import com.chery.eq7cockpit.ui.theme.ThemeMode
import com.chery.eq7cockpit.ui.theme.isNightHour
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private lateinit var probe: CarProbe
    private lateinit var speedLimitManager: SpeedLimitManager
    private lateinit var voiceAssistant: VoiceAssistant
    private lateinit var steeringMapper: SteeringMapper
    private lateinit var tripLogger: TripLogger

    private val prefs by lazy { getSharedPreferences("chery_eq7_prefs", MODE_PRIVATE) }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val consumptionHistory = ConsumptionHistory(50)

    private var location by mutableStateOf<Location?>(null)
    private var screen by mutableStateOf(Screen.HOME)
    private var selectedTrip by mutableStateOf<TripRecord?>(null)
    private var mode by mutableStateOf(0) // 0 auto, 1 car only, 2 simulation
    private var bars by mutableStateOf(false)
    private var autoLaunch by mutableStateOf(true)
    private var language by mutableStateOf(AppLanguage.AR)
    private var displayTitle by mutableStateOf("Chery eQ7 Cockpit")
    private var themeMode by mutableStateOf(ThemeMode.AUTO)
    private var voiceEnabled by mutableStateOf(true)
    private var moveLockEnabled by mutableStateOf(true)
    private var followGps by mutableStateOf(true)
    private var inPipMode by mutableStateOf(false)
    private var showSpeedDialog by mutableStateOf(false)
    private var latestTelemetry by mutableStateOf(Telemetry())
    private var adasState by mutableStateOf(AdasState())

    // redesigned cockpit state
    private var splashDone by mutableStateOf(false)
    private var splashProgress by mutableStateOf(0f)
    private var cameraOpen by mutableStateOf(false)
    private var voiceOpen by mutableStateOf(false)
    private var voiceTranscript by mutableStateOf<String?>(null)
    private var voiceStatus by mutableStateOf("")
    private var overNow by mutableStateOf(false)
    private var overAcked by mutableStateOf(false)
    private var climate by mutableStateOf(ClimateState())
    private var driveModeIdx by mutableStateOf(0)
    private var regenIdx by mutableStateOf(1)
    private var mediaSource by mutableStateOf(3)
    private var overspeedMargin by mutableStateOf(Overspeed.TOLERANCE_KMH)
    private var weather by mutableStateOf(WeatherState())
    private var consumptionSnap by mutableStateOf<List<Float>>(emptyList())
    private var clock by mutableStateOf("--:--")
    private var net by mutableStateOf(NetInfo())
    private var probeTick by mutableStateOf(0)
    private var hudRunningState by mutableStateOf(false)

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(l: Location) { location = l }
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
        override fun onProviderEnabled(p: String) {}
        override fun onProviderDisabled(p: String) { location = null }
    }

    private val askPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        startGps()
        probe.disconnect()
        probe.connect()
    }

    private val askCamera = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) toast(if (language == AppLanguage.AR) "تم رفض إذن الكاميرا" else "Camera permission denied")
    }

    private val voiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            voiceTranscript = spoken
            handleVoiceCommand(spoken)
            closeVoiceSoon()
        } else {
            voiceOpen = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        mode = prefs.getInt("telemetry_mode", 0).coerceIn(0, 2)
        autoLaunch = prefs.getBoolean("auto_launch_enabled", true)
        language = AppLanguage.fromCode(prefs.getString("app_lang", AppLanguage.AR.code))
        displayTitle = prefs.getString("display_title", "Chery eQ7 Cockpit") ?: "Chery eQ7 Cockpit"
        themeMode = ThemeMode.fromKey(prefs.getString("theme_mode", ThemeMode.DARK.key))
        voiceEnabled = prefs.getBoolean("voice_alerts_enabled", true)
        moveLockEnabled = prefs.getBoolean("move_lock_enabled", true)
        driveModeIdx = prefs.getInt("drive_mode_idx", 0).coerceIn(0, 2)
        regenIdx = prefs.getInt("regen_idx", 1).coerceIn(0, 2)
        mediaSource = prefs.getInt("media_source", 3).coerceIn(0, 3)
        overspeedMargin = prefs.getInt("overspeed_margin", 5).coerceIn(0, 30)
        Overspeed.margin = overspeedMargin
        climate = ClimateState(
            left = prefs.getFloat("climate_left", 22f),
            right = prefs.getFloat("climate_right", 22f),
            fan = prefs.getInt("climate_fan", 3),
            seatHeat = prefs.getBoolean("climate_seat", false),
            recirc = prefs.getBoolean("climate_recirc", false),
            defrost = prefs.getBoolean("climate_defrost", false),
            airMode = prefs.getInt("climate_air", 0)
        )
        showBars(prefs.getBoolean("show_system_bars", false))

        speedLimitManager = SpeedLimitManager(prefs)
        steeringMapper = SteeringMapper(prefs)
        tripLogger = TripLogger(applicationContext, prefs)
        voiceAssistant = VoiceAssistant(applicationContext).apply {
            enabled = voiceEnabled
            currentLang = language
        }

        probe = CarProbe(applicationContext) {
            adasState = adasState.copy(vhalHintsCount = probe.adasPropertyHints.size)
            probeTick++
        }
        probe.connect()

        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        perms += if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (Build.VERSION.SDK_INT >= 33) {
            perms += Manifest.permission.POST_NOTIFICATIONS
        }
        listOf("SPEED", "ENERGY", "POWERTRAIN", "INFO", "TIRES").forEach {
            perms += "android.car.permission.CAR_$it"
        }
        askPermissions.launch(perms.toTypedArray())

        setContent {
            val nightNow = isNightHour()
            CheryEq7CockpitTheme(themeMode = themeMode, nightNow = nightNow) {
                TelemetryEngine()
                if (inPipMode) PipHud() else DesignScaled { CockpitRoot() }
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipMode = isInPictureInPictureMode
    }

    // ───────────────────────── background loops (no UI) ─────────────────────────

    @Composable
    private fun TelemetryEngine() {
        val scope = rememberCoroutineScope()

        // Main telemetry, OSM lookup, trip logging, HUD sync & voice alert loop
        LaunchedEffect(mode, language) {
            var wasOver = false
            var overSinceMs = 0L
            var tick = 0
            while (true) {
                val snap = withContext(Dispatchers.Default) { readTelemetry(probe, location, mode) }
                latestTelemetry = snap
                val resolved = speedLimitManager.resolve(snap.vhalTsrLimit, language == AppLanguage.AR)
                val activeLimit = resolved.activeLimit
                val isOver = Overspeed.isOver(snap.speed, activeLimit, wasOver)
                wasOver = isOver
                val nowMs = System.currentTimeMillis()
                if (isOver) { if (overSinceMs == 0L) overSinceMs = nowMs } else overSinceMs = 0L
                overNow = isOver && resolved.alertable
                if (!isOver) overAcked = false

                hudRunningState = HudOverlayService.running
                HudOverlayService.snapshot = HudSnapshot(
                    title = displayTitle,
                    speed = snap.speed,
                    limit = activeLimit,
                    gear = snap.gear,
                    soc = snap.soc,
                    overspeed = isOver,
                    isArabic = language == AppLanguage.AR,
                    rangeKm = snap.range,
                    turnMeters = if (mode == 2) 300 else null
                )

                // Only for trustworthy limits (not an AUTO fallback) and only after 3 s of sustained overspeed
                if (voiceEnabled && isOver && resolved.alertable && activeLimit != null &&
                    nowMs - overSinceMs >= 3_000L
                ) {
                    voiceAssistant.alertOverspeed(activeLimit, stringsFor(language))
                }
                if (voiceEnabled && mode != 2 && snap.soc != null && snap.soc <= 15) {
                    voiceAssistant.alertLowBattery(snap.soc, language == AppLanguage.AR)
                }

                val locNow = location
                val locFresh = locNow != null && fresh(locNow)
                tripLogger.onSample(
                    speedKmh = snap.speed,
                    soc = snap.soc,
                    lat = locNow?.latitude,
                    lon = locNow?.longitude,
                    gpsFresh = locFresh,
                    isSimulated = mode == 2,
                    powerKw = snap.power
                )

                // consumption chart: one sample every ~2 s while moving
                tick++
                if (tick % 3 == 0) {
                    snap.instantConsumption?.let {
                        consumptionHistory.add(it)
                        consumptionSnap = consumptionHistory.snapshot()
                    }
                }

                if (locFresh && locNow != null && mode != 2) {
                    scope.launch {
                        speedLimitManager.queryOsmIfNeeded(
                            locNow.latitude, locNow.longitude, language == AppLanguage.AR,
                            headingDeg = headingOf(locNow)
                        )
                    }
                }
                delay(650L)
            }
        }

        // clock + connectivity
        LaunchedEffect(Unit) {
            val fmt = SimpleDateFormat("HH:mm", Locale.US)
            while (true) {
                clock = fmt.format(Date())
                net = readNet()
                delay(10_000L)
            }
        }

        // simulation preset for the ADAS list (matches the design); real modes reset it
        LaunchedEffect(mode) {
            adasState = if (mode == 2) {
                AdasState(
                    lkaActive = true, accActive = true, accSetSpeed = Demo.SPEED,
                    bsdLeft = true, bsdRight = true, aebReady = true, tsrOn = true,
                    previewMode = true, vhalHintsCount = probe.adasPropertyHints.size
                )
            } else AdasState(vhalHintsCount = probe.adasPropertyHints.size)
        }

        // weather (Open-Meteo, no key) refreshed every 15 minutes once there is a location
        val hasLoc = location != null
        LaunchedEffect(hasLoc, mode) {
            if (mode == 2) {
                weather = WeatherState(Demo.OUTSIDE_C, 0, 15)
                return@LaunchedEffect
            }
            while (hasLoc) {
                val l = location
                if (l != null) {
                    val w = withContext(Dispatchers.IO) { fetchWeather(l.latitude, l.longitude) }
                    if (w != null) weather = w
                }
                delay(15 * 60_000L)
            }
        }

        // splash progress
        LaunchedEffect(Unit) {
            for (i in 1..22) {
                splashProgress = i / 22f
                delay(100L)
            }
            splashDone = true
        }
    }

    private fun readNet(): NetInfo = try {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val bt = try {
            (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter?.isEnabled == true
        } catch (_: Throwable) { false }
        NetInfo(
            wifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true,
            cellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
            bluetooth = bt
        )
    } catch (_: Throwable) { NetInfo() }

    private fun httpGet(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        return try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
    }

    private fun fetchWeather(lat: Double, lon: Double): WeatherState? = try {
        val cur = JSONObject(
            httpGet("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code")
        ).getJSONObject("current")
        val aqi = try {
            JSONObject(
                httpGet("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=european_aqi")
            ).getJSONObject("current").getInt("european_aqi")
        } catch (_: Throwable) { null }
        WeatherState(cur.getDouble("temperature_2m").roundToInt(), cur.getInt("weather_code"), aqi)
    } catch (_: Throwable) { null }

    // ───────────────────────── UI ─────────────────────────

    @Composable
    private fun PipHud() {
        val strings = stringsFor(language)
        val palette = LocalCockpitPalette.current
        val limitState = speedLimitManager.resolve(latestTelemetry.vhalTsrLimit, strings.isArabic)
        val isOver = limitState.isOver(latestTelemetry.speed)
        Row(
            modifier = Modifier.fillMaxSize().background(palette.bg).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(displayTitle, color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "${latestTelemetry.speed ?: "--"} ${strings.speedUnit}",
                    color = if (isOver) palette.red else palette.textPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "${latestTelemetry.gear ?: "--"}  ·  ${latestTelemetry.soc?.let { "$it%" } ?: "--%"}",
                    color = palette.textSecondary,
                    fontSize = 12.sp
                )
            }
            CircularSpeedLimitSign(
                limit = limitState.activeLimit,
                isOverspeed = isOver,
                sourceLabel = "",
                size = 56.dp
            )
        }
    }

    @Composable
    private fun CockpitRoot() {
        val strings = stringsFor(language)
        val palette = LocalCockpitPalette.current
        val scope = rememberCoroutineScope()
        val limitState = speedLimitManager.resolve(latestTelemetry.vhalTsrLimit, strings.isArabic)
        val currentLoc = location
        val gpsFresh = currentLoc != null && fresh(currentLoc)
        val mapLat = currentLoc?.latitude ?: 36.1911
        val mapLon = currentLoc?.longitude ?: 44.0092

        val actions = remember(strings, mode, language, themeMode, voiceEnabled, moveLockEnabled, autoLaunch, followGps) {
            buildActions(strings, scope)
        }

        val ui = CockpitUi(
            strings = strings,
            t = latestTelemetry,
            mode = mode,
            limit = limitState,
            speedSource = speedLimitManager.selectedSource,
            manualLimit = speedLimitManager.manualLimit,
            weather = weather,
            guidance = if (mode == 2) DemoGuidance else null,
            consumption = consumptionSnap,
            probe = probe,
            adas = adasState,
            logger = tripLogger,
            clock = clock,
            climate = climate,
            driveModeIdx = driveModeIdx,
            regenIdx = regenIdx,
            mediaSource = mediaSource,
            language = language,
            themeMode = themeMode,
            displayTitle = displayTitle,
            voiceEnabled = voiceEnabled,
            autoLaunch = autoLaunch,
            moveLock = moveLockEnabled,
            overspeedMargin = overspeedMargin,
            hudRunning = hudRunningState,
            overlayAllowed = Settings.canDrawOverlays(this@MainActivity),
            steering = steeringMapper,
            followGps = followGps,
            lat = mapLat,
            lon = mapLon,
            gpsFresh = gpsFresh,
            probeTick = probeTick
        )

        if (!splashDone) {
            SplashScreen(splashProgress, strings.isArabic)
            return
        }

        val sim = mode == 2
        val chrome = ChromeInfo(
            clock = clock,
            outsideTempC = weather.tempC ?: latestTelemetry.outsideTempC,
            soc = latestTelemetry.soc,
            net = net,
            voiceListening = voiceOpen
        )
        val locked = moveLockEnabled && Safety.isMoving(latestTelemetry.speed, sim) &&
            (screen == Screen.VEHICLE || screen == Screen.TRIPS || screen == Screen.SETTINGS ||
                screen == Screen.VHAL || screen == Screen.TRIP_DETAIL)

        Box(Modifier.fillMaxSize()) {
            CockpitScaffold(
                screen = screen,
                isArabic = strings.isArabic,
                chrome = chrome,
                climate = climate,
                doorsText = strings.t("الأبواب: ", "Doors: ") + if (sim) strings.t("مقفلة", "Locked") else "--",
                lightsText = strings.t("الإضاءة: ", "Lights: ") + if (sim) strings.t("تلقائي", "Auto") else "--",
                doorsLocked = if (sim) true else null,
                onClimate = { updateClimate(it) },
                onNavigate = { goTo(it) },
                onVoice = { openVoice() }
            ) {
                if (locked) MoveLockScreen(strings) else when (screen) {
                    Screen.HOME -> HomeScreen(ui, actions)
                    Screen.NAV -> NavScreen(ui, actions)
                    Screen.VEHICLE -> VehicleScreen(ui, actions)
                    Screen.ENERGY -> EnergyScreen(ui, actions)
                    Screen.ADAS -> AdasScreen(ui, actions)
                    Screen.TRIPS -> TripsScreen(ui, actions)
                    Screen.MEDIA -> MediaScreen(ui, actions)
                    Screen.SETTINGS -> SettingsScreen(ui, actions)
                    Screen.VHAL -> VhalReportScreen(ui, actions)
                    Screen.TRIP_DETAIL -> TripDetailScreen(ui, actions, selectedTrip)
                }
            }

            if (cameraOpen) CameraOverlay(ui, actions) { cameraOpen = false }

            val limit = limitState.activeLimit
            val spd = latestTelemetry.speed
            if (overNow && !overAcked && limit != null && spd != null && !voiceOpen) {
                OverspeedWarning(strings, spd, limit) { overAcked = true }
            }

            if (voiceOpen) {
                VoiceOverlay(
                    s = strings,
                    transcript = voiceTranscript,
                    status = voiceStatus,
                    onCancel = { voiceOpen = false },
                    onChip = { text ->
                        voiceTranscript = text
                        handleVoiceCommand(text)
                        closeVoiceSoon()
                    },
                    onMic = { startVoiceRecognition() }
                )
            }
        }

        // Quick street speed limit source & value dialog
        if (showSpeedDialog) {
            AlertDialog(
                onDismissRequest = { showSpeedDialog = false },
                title = { Text(strings.streetLimitSourceLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StreetSpeedSourceDropdown(
                            selected = speedLimitManager.selectedSource,
                            isArabic = strings.isArabic,
                            label = strings.streetLimitSourceLabel,
                            onSelect = actions.onSelectSpeedSource,
                            onRefreshOsm = actions.onRefreshOsm
                        )
                        ManualSpeedLimitDropdown(
                            current = speedLimitManager.manualLimit,
                            isArabic = strings.isArabic,
                            label = strings.manualLimitPresetLabel,
                            unit = strings.speedUnit,
                            onChange = actions.onSetManualLimit
                        )
                        Text(
                            text = "${if (strings.isArabic) "الحالة" else "Status"}: ${limitState.osmStatus}",
                            color = if (limitState.ocrPreviewNote) palette.amber else palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = { showSpeedDialog = false }) {
                        Text(if (strings.isArabic) "تم" else "Done")
                    }
                }
            )
        }
    }

    private fun buildActions(strings: CockpitStrings, scope: kotlinx.coroutines.CoroutineScope) = CockpitActions(
        onMedia = { media(it) },
        onNavigateExternal = { navigate(it) },
        onExportVhal = { exportVhalReport() },
        onOpenSpeedLimitDialog = { showSpeedDialog = true },
        onSelectSpeedSource = { src ->
            speedLimitManager.selectSource(src)
            val locNow = location
            if (locNow != null && (src == StreetSpeedSource.AUTO || src == StreetSpeedSource.OSM_GPS)) {
                scope.launch {
                    speedLimitManager.queryOsmIfNeeded(
                        locNow.latitude, locNow.longitude, strings.isArabic,
                        force = true, headingDeg = headingOf(locNow)
                    )
                }
            }
        },
        onSetManualLimit = { speedLimitManager.setManualLimitValue(it) },
        onRefreshOsm = {
            val locNow = location
            if (locNow != null) {
                scope.launch {
                    speedLimitManager.queryOsmIfNeeded(
                        locNow.latitude, locNow.longitude, strings.isArabic,
                        force = true, headingDeg = headingOf(locNow)
                    )
                }
            } else {
                toast(if (strings.isArabic) "انتظر إشارة GPS أولاً" else "Wait for GPS fix first")
            }
        },
        onRequestCameraPermission = { askCamera.launch(Manifest.permission.CAMERA) },
        onOpenNativeCamera = { openNativeCameraApp() },
        onSetMode = {
            mode = it
            prefs.edit().putInt("telemetry_mode", it).apply()
        },
        onSetLanguage = { lang ->
            language = lang
            prefs.edit().putString("app_lang", lang.code).apply()
            voiceAssistant.applyLanguage(lang)
        },
        onSetDisplayTitle = { title ->
            displayTitle = title
            prefs.edit().putString("display_title", title).apply()
        },
        onSetThemeMode = { tm ->
            themeMode = tm
            prefs.edit().putString("theme_mode", tm.key).apply()
        },
        onToggleVoiceAlerts = {
            voiceEnabled = !voiceEnabled
            voiceAssistant.enabled = voiceEnabled
            prefs.edit().putBoolean("voice_alerts_enabled", voiceEnabled).apply()
        },
        onToggleMoveLock = {
            moveLockEnabled = !moveLockEnabled
            prefs.edit().putBoolean("move_lock_enabled", moveLockEnabled).apply()
        },
        onTestVoice = {
            voiceAssistant.speakNow(
                if (strings.isArabic) "مرحباً بك في مقصورة شيري إي كيو سبعة، الأنظمة جاهزة"
                else "Welcome to Chery eQ7 Cockpit, systems ready"
            )
        },
        onStartVoiceCommand = { openVoice() },
        onToggleHudOverlay = { toggleHudOverlay() },
        onRequestOverlayPermission = {
            safely {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
        },
        onEnterPip = { enterPip() },
        onToggleAutoLaunch = {
            autoLaunch = !autoLaunch
            prefs.edit().putBoolean("auto_launch_enabled", autoLaunch).apply()
        },
        onToggleFollowGps = { followGps = !followGps },
        onStartTrip = { tripLogger.startTrip(latestTelemetry.soc, mode == 2) },
        onStopTrip = { tripLogger.stopAndSave(latestTelemetry.soc) },
        onClearTrips = { tripLogger.clearAll() },
        onExportTripsCsv = {
            val f = tripLogger.exportCsv()
            toast(f?.absolutePath ?: if (strings.isArabic) "تعذر تصدير CSV" else "CSV export failed")
        },
        onToggleAutoTrip = { tripLogger.toggleAutoRecord() },
        onAddDemoTrip = { tripLogger.addDemoTrip() },
        onUpdateAdas = { updated ->
            val prev = adasState
            adasState = updated
            // Preview toggles are UI demos: never speak them as if they were real warnings.
            if (!updated.previewMode) {
                if (updated.fcwWarning && !prev.fcwWarning) {
                    voiceAssistant.alertAdas(if (strings.isArabic) "تحذير تصادم أمامي" else "Forward collision warning")
                } else if ((updated.ldwLeft && !prev.ldwLeft) || (updated.ldwRight && !prev.ldwRight)) {
                    voiceAssistant.alertAdas(if (strings.isArabic) "تنبيه مغادرة المسار" else "Lane departure warning")
                }
            }
        },
        onStartLearnKey = { steeringMapper.learningAction = it },
        onResetKeys = { steeringMapper.resetAll() },
        onNavigate = { goTo(it) },
        onOpenTrip = { trip ->
            selectedTrip = trip
            screen = Screen.TRIP_DETAIL
        },
        onOpenCamera = { cameraOpen = true },
        onSetOverspeedMargin = {
            overspeedMargin = it
            Overspeed.margin = it
            prefs.edit().putInt("overspeed_margin", it).apply()
        },
        onSetMediaSource = {
            mediaSource = it
            prefs.edit().putInt("media_source", it).apply()
        },
        onSetSteeringSlot = { slot, act -> steeringMapper.setSlotAction(slot, act) },
        onRescanVhal = {
            probe.rescan()
            probeTick++
        },
        onCycleDriveMode = {
            driveModeIdx = (driveModeIdx + 1) % 3
            prefs.edit().putInt("drive_mode_idx", driveModeIdx).apply()
        },
        onCycleRegen = {
            regenIdx = (regenIdx + 1) % 3
            prefs.edit().putInt("regen_idx", regenIdx).apply()
        }
    )

    private fun goTo(s: Screen) {
        screen = s
    }

    private fun updateClimate(c: ClimateState) {
        climate = c
        prefs.edit()
            .putFloat("climate_left", c.left).putFloat("climate_right", c.right)
            .putInt("climate_fan", c.fan).putBoolean("climate_seat", c.seatHeat)
            .putBoolean("climate_recirc", c.recirc).putBoolean("climate_defrost", c.defrost)
            .putInt("climate_air", c.airMode)
            .apply()
    }

    // ───────────────────────── voice ─────────────────────────

    private fun openVoice() {
        voiceOpen = true
        voiceTranscript = null
        voiceStatus = if (language == AppLanguage.AR) "تحدث الآن..." else "Speak now..."
        startVoiceRecognition()
    }

    private fun closeVoiceSoon() {
        mainHandler.postDelayed({ voiceOpen = false }, 1600L)
    }

    private fun startVoiceRecognition() {
        val intent = voiceAssistant.createVoiceCommandIntent(language)
        if (intent == null) {
            toast(if (language == AppLanguage.AR) "خدمة التعرف الصوتي غير مثبتة على الشاشة" else "Speech recognizer not available")
            return
        }
        safely { voiceLauncher.launch(intent) }
    }

    private fun handleVoiceCommand(text: String) {
        val ar = language == AppLanguage.AR
        when (val cmd = VoiceCommandParser.parse(text)) {
            is VoiceCommand.OpenTab -> when (cmd.tabIndex) {
                0 -> screen = Screen.HOME
                1, 4 -> screen = Screen.VEHICLE
                2 -> screen = Screen.ADAS
                3 -> cameraOpen = true
                5 -> screen = Screen.NAV
                6 -> screen = Screen.ENERGY
                7 -> screen = Screen.TRIPS
                else -> screen = Screen.SETTINGS
            }
            is VoiceCommand.Media -> media(cmd.action)
            is VoiceCommand.SetSpeedLimit -> {
                speedLimitManager.setManualLimitValue(cmd.kmh)
                speedLimitManager.selectSource(StreetSpeedSource.MANUAL)
                toast(if (ar) "تم ضبط حد السرعة على ${cmd.kmh}" else "Speed limit set to ${cmd.kmh}")
            }
            VoiceCommand.EnterPip -> enterPip()
            VoiceCommand.ToggleTheme -> {
                themeMode = if (themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                prefs.edit().putString("theme_mode", themeMode.key).apply()
            }
            VoiceCommand.FindCharger -> {
                screen = Screen.NAV
                voiceStatus = if (ar) "جارِ البحث عن محطات الشحن القريبة..." else "Searching for nearby chargers..."
            }
            is VoiceCommand.SetClimate -> {
                // UI preview only: the app never sends HVAC commands to the car.
                updateClimate(climate.copy(left = cmd.tempC.toFloat(), right = cmd.tempC.toFloat()))
                voiceStatus = if (ar) "تم ضبط المكيف على ${cmd.tempC}° (معاينة)" else "AC set to ${cmd.tempC}° (preview)"
            }
            VoiceCommand.BatteryStatus -> {
                val t = latestTelemetry
                val msg = if (t.soc != null) {
                    if (ar) "البطارية ${t.soc} بالمئة، والمدى ${t.range ?: "غير معروف"} كيلومتر"
                    else "Battery ${t.soc} percent, range ${t.range ?: "unknown"} kilometres"
                } else if (ar) "بيانات البطارية غير متاحة" else "Battery data is not available"
                voiceStatus = msg
                voiceAssistant.speakNow(msg)
                screen = Screen.ENERGY
            }
            VoiceCommand.OpenRadio -> {
                mediaSource = 1
                prefs.edit().putInt("media_source", 1).apply()
                screen = Screen.MEDIA
            }
            VoiceCommand.Unknown -> {
                voiceStatus = if (ar) "لم أفهم الأمر" else "Command not understood"
                toast(text)
            }
        }
    }

    // ───────────────────────── system actions ─────────────────────────

    private fun toggleHudOverlay() {
        if (HudOverlayService.running) HudOverlayService.stop(this) else HudOverlayService.start(this)
        hudRunningState = !HudOverlayService.running
    }

    private fun enterPip() {
        safely {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    /** Local files / USB use the built-in player; Bluetooth sources are driven with media keys. */
    private fun media(action: String) = safely {
        when {
            action.startsWith("index:") -> PlayerService.send(this, action)
            mediaSource == 0 -> sendMediaKey(action)
            mediaSource == 1 -> toast(if (language == AppLanguage.AR) "راديو FM يُدار من راديو السيارة" else "FM radio is handled by the car radio")
            else -> PlayerService.send(this, action)
        }
    }

    private fun sendMediaKey(action: String) {
        val code = when (action) {
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "toggle" -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            else -> return
        }
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private fun startGps() = safely {
        val lm = getSystemService(LOCATION_SERVICE) as LocationManager
        lm.removeUpdates(locationListener)
        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, locationListener)
        }
        if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 2f, locationListener)
        }
    }

    private fun navigate(query: String?) {
        if (query == null) {
            for (pkg in listOf("com.autopai.navi", "com.google.android.apps.maps", "com.autonavi.amapauto", "ru.yandex.yandexnavi")) {
                val launch = packageManager.getLaunchIntentForPackage(pkg) ?: continue
                safely { startActivity(launch) }
                return
            }
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(query ?: "geo:0,0")))
        } catch (_: Throwable) {
            toast(if (language == AppLanguage.AR) "لا يوجد تطبيق ملاحة" else "No navigation app found")
        }
    }

    private fun openNativeCameraApp() {
        for (pkg in listOf("com.chery.avm", "com.autolink.avm", "com.incall.apps.camera", "com.android.camera2")) {
            val launch = packageManager.getLaunchIntentForPackage(pkg) ?: continue
            safely { startActivity(launch) }
            return
        }
        safely { startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
    }

    private fun exportVhalReport() = safely {
        val f = File(getExternalFilesDir(null), "eq7-report-${System.currentTimeMillis()}.txt")
        val d = resources.displayMetrics
        val lines = listOf(
            "Chery eQ7 Cockpit v3.2",
            "API ${Build.VERSION.SDK_INT} ${Build.MODEL}",
            "${d.widthPixels}x${d.heightPixels} ${d.densityDpi}dpi"
        ) + probe.report() + listOf("--- Captured Keys ---") + steeringMapper.recentKeys
        f.writeText(lines.joinToString("\n"), Charsets.UTF_8)
        toast(f.absolutePath)
    }

    private fun showBars(show: Boolean) {
        bars = show
        prefs.edit().putBoolean("show_system_bars", show).apply()
        WindowCompat.setDecorFitsSystemWindows(window, show)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (show) c.show(WindowInsetsCompat.Type.systemBars()) else c.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun safely(block: () -> Unit) {
        try {
            block()
        } catch (_: Throwable) {
            toast(if (language == AppLanguage.AR) "تعذر التنفيذ" else "Action failed")
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val firstPress = event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
        if (firstPress) {
            steeringMapper.recordRawKey(event.keyCode)
            val targetLearn = steeringMapper.learningAction
            if (targetLearn != null && event.keyCode != KeyEvent.KEYCODE_BACK) {
                steeringMapper.bindLearnedKey(targetLearn, event.keyCode)
                toast(
                    if (language == AppLanguage.AR) "تم ربط ${targetLearn.labelAr}"
                    else "Bound ${targetLearn.labelEn}"
                )
                return true
            }
            val mapped = steeringMapper.resolveAction(event.keyCode)
            if (mapped != null) {
                when (mapped) {
                    SteeringAction.MEDIA_NEXT -> media("next")
                    SteeringAction.MEDIA_PREV -> media("prev")
                    SteeringAction.MEDIA_PLAY_PAUSE -> media("toggle")
                    SteeringAction.OPEN_HOME -> screen = Screen.HOME
                    SteeringAction.OPEN_ADAS -> screen = Screen.ADAS
                    SteeringAction.OPEN_CAMERA -> cameraOpen = true
                    SteeringAction.OPEN_NAV -> screen = Screen.NAV
                    SteeringAction.OPEN_MEDIA -> screen = Screen.MEDIA
                    SteeringAction.VOICE_CMD -> openVoice()
                    SteeringAction.TOGGLE_HUD -> toggleHudOverlay()
                    SteeringAction.TOGGLE_THEME -> {
                        themeMode = if (themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
                        prefs.edit().putString("theme_mode", themeMode.key).apply()
                    }
                    SteeringAction.ENTER_PIP -> enterPip()
                }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        safely { (getSystemService(LOCATION_SERVICE) as LocationManager).removeUpdates(locationListener) }
        voiceAssistant.shutdown()
        probe.disconnect()
        super.onDestroy()
    }
}

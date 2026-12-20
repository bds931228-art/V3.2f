package com.chery.eq7cockpit

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette

@Composable
fun GlassStatCard(
    title: String,
    value: String,
    subtitle: String? = null,
    accent: Color? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val shape = RoundedCornerShape(16.dp)
    val effectiveAccent = accent ?: palette.accent
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.cardBg)
            .border(1.dp, if (accent != null) accent.copy(alpha = 0.65f) else palette.cardBorder, shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            color = palette.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = if (accent != null) effectiveAccent else palette.textPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = palette.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RadialSpeedGauge(
    speed: Int?,
    maxSpeed: Int = 180,
    limit: Int?,
    unit: String,
    size: Dp = 176.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val isOverspeed = Overspeed.isOver(speed, limit)
    val targetFraction = ((speed ?: 0).coerceIn(0, maxSpeed)).toFloat() / maxSpeed.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 380),
        label = "speedArc"
    )
    val arcColor = if (isOverspeed) palette.red else palette.accent

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = size.toPx() * 0.085f
            val inset = strokeW * 0.7f
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Outer ambient glow track
            drawArc(
                color = palette.textSecondary.copy(alpha = 0.22f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )

            // Active speed sweep
            if (animatedFraction > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to palette.eco,
                        0.55f to arcColor,
                        1.0f to if (isOverspeed) palette.red else arcColor
                    ),
                    startAngle = 140f,
                    sweepAngle = 260f * animatedFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }

            // Speed limit tick marker on the arc
            if (limit != null && limit in 1..maxSpeed) {
                val limitFrac = limit.toFloat() / maxSpeed.toFloat()
                val angleRad = Math.toRadians((140f + 260f * limitFrac).toDouble())
                val r = arcSize.width / 2f
                val cx = this.size.width / 2f
                val cy = this.size.height / 2f
                val p1 = Offset(
                    cx + ((r - strokeW * 0.65f) * kotlin.math.cos(angleRad)).toFloat(),
                    cy + ((r - strokeW * 0.65f) * kotlin.math.sin(angleRad)).toFloat()
                )
                val p2 = Offset(
                    cx + ((r + strokeW * 0.65f) * kotlin.math.cos(angleRad)).toFloat(),
                    cy + ((r + strokeW * 0.65f) * kotlin.math.sin(angleRad)).toFloat()
                )
                drawLine(
                    color = palette.red,
                    start = p1,
                    end = p2,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = speed?.toString() ?: "--",
                color = if (isOverspeed) palette.red else palette.textPrimary,
                fontSize = (size.value * 0.27f).sp,
                fontWeight = FontWeight.Black,
                lineHeight = (size.value * 0.28f).sp
            )
            Text(
                text = unit,
                color = if (isOverspeed) palette.red else palette.textSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun RadialPowerGauge(
    powerKw: Int?,
    maxKw: Int = 150,
    label: String,
    size: Dp = 150.dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val isRegen = (powerKw ?: 0) < 0
    val absKw = kotlin.math.abs(powerKw ?: 0).coerceAtMost(maxKw)
    val frac by animateFloatAsState(absKw.toFloat() / maxKw.toFloat(), tween(360), label = "pwrArc")
    val color = if (isRegen) palette.eco else palette.accent

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = size.toPx() * 0.085f
            val inset = strokeW * 0.7f
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = palette.textSecondary.copy(alpha = 0.2f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(strokeW, cap = StrokeCap.Round)
            )
            if (frac > 0.01f) {
                drawArc(
                    color = color,
                    startAngle = 140f,
                    sweepAngle = 260f * frac,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(strokeW, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = powerKw?.let { if (it > 0) "+$it" else "$it" } ?: "--",
                color = color,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black
            )
            Text("kW", color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text(label, color = palette.textSecondary, fontSize = 10.sp)
        }
    }
}

/** Interactive 3D ADAS perspective road visualization with animated lane lines, BSD halos, and ACC follow bars. */
@Composable
fun AdasRoadVisualization(
    adas: AdasState,
    speedKmh: Int?,
    limitState: SpeedLimitState,
    strings: CockpitStrings,
    onSignClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    val moving = (speedKmh ?: 0) > 2 || adas.accActive
    val inf = rememberInfiniteTransition(label = "adasRoad")
    val scroll by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(if (moving) 900 else 3600, easing = LinearEasing)),
        label = "laneScroll"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "adasPulse"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (palette.isDark) {
                        listOf(Color(0xFF060C16), Color(0xFF0B1829), Color(0xFF070D17))
                    } else {
                        listOf(Color(0xFFCDE0F4), Color(0xFFE4EEF8), Color(0xFFD0DFEE))
                    }
                )
            )
            .border(1.dp, palette.cardBorder, RoundedCornerShape(22.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.14f
            val cx = w / 2f

            // Road surface trapezoid
            val roadPath = Path().apply {
                moveTo(cx - w * 0.11f, horizonY)
                lineTo(cx + w * 0.11f, horizonY)
                lineTo(cx + w * 0.46f, h)
                lineTo(cx - w * 0.46f, h)
                close()
            }
            drawPath(
                path = roadPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF0F1B2C), Color(0xFF132237))
                )
            )

            // Left & Right Lane lines (red on LDW alert, cyan on LKA active)
            val leftColor = when {
                adas.ldwLeft -> Color(0xFFFF3B30).copy(alpha = pulse)
                adas.lkaActive -> Color(0xFF00E5FF)
                else -> Color(0x88CBD5E1)
            }
            val rightColor = when {
                adas.ldwRight -> Color(0xFFFF3B30).copy(alpha = pulse)
                adas.lkaActive -> Color(0xFF00E5FF)
                else -> Color(0x88CBD5E1)
            }
            drawLine(
                color = leftColor,
                start = Offset(cx - w * 0.085f, horizonY),
                end = Offset(cx - w * 0.34f, h),
                strokeWidth = if (adas.ldwLeft || adas.lkaActive) 4.dp.toPx() else 2.5.dp.toPx()
            )
            drawLine(
                color = rightColor,
                start = Offset(cx + w * 0.085f, horizonY),
                end = Offset(cx + w * 0.34f, h),
                strokeWidth = if (adas.ldwRight || adas.lkaActive) 4.dp.toPx() else 2.5.dp.toPx()
            )

            // Animated center dashed road lines
            val dashes = 6
            for (i in 0 until dashes) {
                val t0 = ((i + scroll) / dashes).coerceIn(0f, 1f)
                val t1 = ((i + scroll + 0.42f) / dashes).coerceIn(0f, 1f)
                val y0 = horizonY + (h - horizonY) * (t0 * t0)
                val y1 = horizonY + (h - horizonY) * (t1 * t1)
                drawLine(
                    color = Color(0x6694A3B8),
                    start = Offset(cx, y0),
                    end = Offset(cx, y1),
                    strokeWidth = (1.5f + t1 * 3f).dp.toPx()
                )
            }

            // BSD blind-spot glowing arcs on left & right shoulders
            if (adas.bsdLeft) {
                drawArc(
                    color = Color(0xFFFFB300).copy(alpha = pulse),
                    startAngle = 140f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(cx - w * 0.34f, h * 0.46f),
                    size = Size(w * 0.22f, h * 0.38f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            if (adas.bsdRight) {
                drawArc(
                    color = Color(0xFFFFB300).copy(alpha = pulse),
                    startAngle = -40f,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(cx + w * 0.12f, h * 0.46f),
                    size = Size(w * 0.22f, h * 0.38f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // ACC follow-distance bars ahead of the car
            if (adas.accActive) {
                val bars = adas.followBars.coerceIn(1, 3)
                for (b in 1..bars) {
                    val f = 0.50f - b * 0.08f
                    val y = h * f
                    val halfW = w * (0.14f - b * 0.02f)
                    drawLine(
                        color = Color(0xFF00E676).copy(alpha = 0.9f),
                        start = Offset(cx - halfW, y),
                        end = Offset(cx + halfW, y),
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Lead vehicle silhouette & FCW alert ring
            if (adas.fcwWarning) {
                drawRoundRect(
                    color = Color(0xFFFF3B30).copy(alpha = pulse),
                    topLeft = Offset(cx - w * 0.065f, h * 0.18f),
                    size = Size(w * 0.13f, h * 0.14f),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0x88FF3B30),
                    topLeft = Offset(cx - w * 0.055f, h * 0.20f),
                    size = Size(w * 0.11f, h * 0.10f),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        // Ego vehicle upright top-down 3D render
        Image(
            painter = painterResource(R.drawable.car_topdown_3d),
            contentDescription = "Chery eQ7 Top Down",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .fillMaxHeight(0.46f)
        )

        // Top-start Preview / VHAL badge
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xD00B1424))
                .border(1.dp, palette.amber.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = palette.amber, modifier = Modifier.size(16.dp))
            Text(
                text = "${strings.adasPreviewBadge} · VHAL: ${adas.vhalHintsCount}",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Top-end TSR Circular Speed Limit Sign
        CircularSpeedLimitSign(
            limit = limitState.activeLimit,
            isOverspeed = limitState.isOver(speedKmh),
            sourceLabel = limitState.activeSourceLabel,
            size = 64.dp,
            onClick = onSignClick,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        )

        // Bottom-start FCW banner if active
        if (adas.fcwWarning) {
            Text(
                text = if (strings.isArabic) "محاكاة تحذير تصادم (ليست حالة السيارة)" else "FCW demo (not real vehicle state)",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xDDDC2626))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

/** Live Camera2 Preview with safe teardown and dynamic parking guide lines. */
@Composable
fun CameraPreviewCard(
    lensMode: Int, // 0 = Rear, 1 = Front, 2 = 360 Surround
    strings: CockpitStrings,
    onRequestPermission: () -> Unit,
    onOpenNativeCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalCockpitPalette.current
    val hasPermission = ContextCompat.checkSelfPermission(
        context, Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
    var camError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF060B12))
            .border(1.dp, palette.cardBorder, RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (lensMode == 2) {
            // 360° Surround synthetic radar view around upright top-down Chery eQ7
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = minOf(size.width, size.height) * 0.46f
                listOf(0.45f, 0.72f, 1.0f).forEachIndexed { idx, f ->
                    drawCircle(
                        color = palette.accent.copy(alpha = 0.25f - idx * 0.05f),
                        radius = maxR * f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }
                // Crosshair sonar arcs
                drawLine(palette.accent.copy(alpha = 0.22f), Offset(cx - maxR, cy), Offset(cx + maxR, cy), 1.dp.toPx())
                drawLine(palette.accent.copy(alpha = 0.22f), Offset(cx, cy - maxR), Offset(cx, cy + maxR), 1.dp.toPx())
            }
            Image(
                painter = painterResource(R.drawable.car_topdown_3d),
                contentDescription = "360° Surround",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxHeight(0.76f)
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCC0A111D))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Cameraswitch, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Text(
                    text = if (strings.isArabic) "منظور 360° تفاعلي · كاميرات المصنع عبر الزر الجانبي" else "360° View · Factory cameras via side button",
                    color = Color.White,
                    fontSize = 11.sp
                )
            }
        } else if (!hasPermission) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(Icons.Rounded.Videocam, contentDescription = null, tint = palette.accent, modifier = Modifier.size(48.dp))
                Text(
                    text = if (strings.isArabic) "يلزم منح إذن الكاميرا لعرض المعاينة الحية" else "Camera permission required for live preview",
                    color = Color.White,
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onRequestPermission) {
                        Text(if (strings.isArabic) "منح الإذن" else "Grant Permission")
                    }
                    OutlinedButton(onClick = onOpenNativeCamera) {
                        Text(if (strings.isArabic) "كاميرا السيارة" else "Car Camera", color = Color.White)
                    }
                }
            }
        } else {
            val facing = if (lensMode == 1) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
            key(facing) {
                Camera2TextureView(
                    desiredFacing = facing,
                    onError = { camError = it },
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Parking Guidelines Overlay (Rear View)
            if (lensMode == 0 && camError == null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    // Red close line
                    drawLine(Color(0xCCFF3B30), Offset(w * 0.24f, h * 0.86f), Offset(w * 0.76f, h * 0.86f), 3.dp.toPx())
                    // Amber mid line
                    drawLine(Color(0xCCFFB300), Offset(w * 0.30f, h * 0.72f), Offset(w * 0.70f, h * 0.72f), 2.5.dp.toPx())
                    // Green far line
                    drawLine(Color(0xCC00E676), Offset(w * 0.36f, h * 0.58f), Offset(w * 0.64f, h * 0.58f), 2.dp.toPx())
                    // Perspective side rails
                    drawLine(Color(0xAA00E5FF), Offset(w * 0.20f, h * 0.96f), Offset(w * 0.38f, h * 0.50f), 3.dp.toPx())
                    drawLine(Color(0xAA00E5FF), Offset(w * 0.80f, h * 0.96f), Offset(w * 0.62f, h * 0.50f), 3.dp.toPx())
                }
            }
            if (camError != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xDD0A111D))
                        .padding(16.dp)
                ) {
                    Text(
                        text = if (strings.isArabic) "تعذر فتح الكاميرا: $camError" else "Camera unavailable: $camError",
                        color = palette.amber,
                        fontSize = 12.sp
                    )
                    Button(onClick = onOpenNativeCamera) {
                        Text(if (strings.isArabic) "فتح كاميرا السيارة الأصلية" else "Open Native Car Camera")
                    }
                }
            }
        }
    }
}

private class CameraHolder {
    var device: CameraDevice? = null
    var session: CameraCaptureSession? = null
    var thread: HandlerThread? = null
    var handler: Handler? = null

    fun closeAll() {
        runCatching { session?.close() }
        session = null
        runCatching { device?.close() }
        device = null
        runCatching { thread?.quitSafely() }
        thread = null
        handler = null
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun Camera2TextureView(
    desiredFacing: Int,
    onError: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cameraHolder = remember { CameraHolder() }

    DisposableEffect(desiredFacing) {
        onDispose { cameraHolder.closeAll() }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                        openCamera(context, desiredFacing, st, cameraHolder, onError)
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        cameraHolder.closeAll()
                        return true
                    }
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        },
        modifier = modifier
    )
}

@SuppressLint("MissingPermission")
private fun openCamera(
    context: Context,
    desiredFacing: Int,
    surfaceTexture: SurfaceTexture,
    holder: CameraHolder,
    onError: (String?) -> Unit
) {
    try {
        holder.closeAll()
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val ids = cm.cameraIdList
        if (ids.isEmpty()) {
            onError("No camera found")
            return
        }
        val chosen = ids.firstOrNull { id ->
            runCatching {
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == desiredFacing
            }.getOrDefault(false)
        } ?: ids.first()

        val ht = HandlerThread("eq7_cam").apply { start() }
        val h = Handler(ht.looper)
        holder.thread = ht
        holder.handler = h

        cm.openCamera(chosen, object : CameraDevice.StateCallback() {
            override fun onOpened(camera: CameraDevice) {
                holder.device = camera
                onError(null)
                runCatching {
                    surfaceTexture.setDefaultBufferSize(1280, 720)
                    val surface = Surface(surfaceTexture)
                    val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                        addTarget(surface)
                    }
                    @Suppress("DEPRECATION")
                    camera.createCaptureSession(listOf(surface), object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(session: CameraCaptureSession) {
                            holder.session = session
                            runCatching { session.setRepeatingRequest(req.build(), null, h) }
                        }
                        override fun onConfigureFailed(session: CameraCaptureSession) {
                            onError("Session config failed")
                        }
                    }, h)
                }.onFailure { onError(it.message ?: "Preview failed") }
            }
            override fun onDisconnected(camera: CameraDevice) {
                camera.close()
                if (holder.device == camera) holder.device = null
                onError("Disconnected")
            }
            override fun onError(camera: CameraDevice, error: Int) {
                camera.close()
                if (holder.device == camera) holder.device = null
                onError("Error $error")
            }
        }, h)
    } catch (t: Throwable) {
        onError(t.message ?: "Unavailable")
    }
}

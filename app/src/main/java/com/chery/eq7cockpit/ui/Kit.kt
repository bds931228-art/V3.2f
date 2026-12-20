package com.chery.eq7cockpit.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chery.eq7cockpit.ui.theme.LocalCockpitPalette
import kotlin.math.cos
import kotlin.math.sin

/** Reference width (dp) of the approved design: 1 design pixel == 1dp, scaled to any real screen. */
const val DESIGN_WIDTH_DP = 1160f

/**
 * Makes the whole UI scale like the approved screenshots: the screen width always equals
 * [DESIGN_WIDTH_DP] dp, so spacing, text and icons keep the exact proportions at any resolution.
 */
@Composable
fun DesignScaled(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val dens = Density(density = widthPx / DESIGN_WIDTH_DP, fontScale = 1f)
        CompositionLocalProvider(LocalDensity provides dens) { content() }
    }
}

// ───────────────────────────── text & icons ─────────────────────────────

@Composable
fun T(
    text: String,
    size: Number = 15,
    color: Color = LocalCockpitPalette.current.textPrimary,
    weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = 1,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified
) {
    Text(
        text = text,
        color = color,
        fontSize = size.toFloat().sp,
        fontWeight = weight,
        modifier = modifier,
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        letterSpacing = letterSpacing,
        lineHeight = lineHeight
    )
}

/** Shorthand overload: `T("text", 16, FontWeight.Bold)` with the default text colour. */
@Composable
fun T(
    text: String,
    size: Number,
    weight: FontWeight,
    modifier: Modifier = Modifier,
    align: TextAlign? = null,
    maxLines: Int = 1,
    color: Color = LocalCockpitPalette.current.textPrimary
) {
    T(text, size, color, weight, modifier, align, maxLines)
}

@Composable
fun Ic(
    icon: ImageVector,
    size: Number = 20,
    tint: Color = LocalCockpitPalette.current.textSecondary,
    modifier: Modifier = Modifier
) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = modifier.size(size.toFloat().dp))
}

@Composable
fun Modifier.tap(onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    return this.clickable(interactionSource = src, indication = null, onClick = onClick)
}

/** Everything inside flows right-to-left like the screenshots (titles / icons on the right). */
@Composable
fun Rtl(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { content() }
}

@Composable
fun Ltr(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { content() }
}

// ───────────────────────────── panels ─────────────────────────────

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    radius: Dp = 14.dp,
    border: Color? = null,
    padding: PaddingValues = PaddingValues(0.dp),
    rtl: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalCockpitPalette.current
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(p.panelTop, p.panelBottom)))
            .border(1.dp, border ?: p.hairline, shape)
            .padding(padding)
    ) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            content()
        }
    }
}

/** Small rounded chip used for sub-tiles inside panels. */
@Composable
fun Tile(
    modifier: Modifier = Modifier,
    radius: Dp = 10.dp,
    border: Color? = null,
    fill: Color? = null,
    padding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalCockpitPalette.current
    val shape = RoundedCornerShape(radius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(fill ?: p.chip)
            .border(1.dp, border ?: p.hairline, shape)
            .padding(padding),
        content = content
    )
}

@Composable
fun Dot(color: Color, size: Number = 9, modifier: Modifier = Modifier) {
    Box(modifier.size(size.toFloat().dp).clip(CircleShape).background(color))
}

@Composable
fun CheckBadge(color: Color, size: Number = 22) {
    Box(
        Modifier.size(size.toFloat().dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center
    ) {
        Ic(Icons.Rounded.Check, size = size.toFloat() * 0.66f, tint = Color(0xFF07130C))
    }
}

@Composable
fun HDivider(modifier: Modifier = Modifier) {
    val p = LocalCockpitPalette.current
    Box(modifier.fillMaxWidth().height(1.dp).background(p.hairline))
}

@Composable
fun VDivider(modifier: Modifier = Modifier) {
    val p = LocalCockpitPalette.current
    Box(modifier.fillMaxHeight().width(1.dp).background(p.hairline))
}

// ───────────────────────────── custom drawn icons ─────────────────────────────

@Composable
fun SteeringIcon(size: Number = 22, tint: Color = LocalCockpitPalette.current.textSecondary) {
    Canvas(Modifier.size(size.toFloat().dp)) {
        val s = this.size.minDimension
        val c = Offset(s / 2f, s / 2f)
        val sw = s * 0.09f
        drawCircle(tint, radius = s * 0.42f, center = c, style = Stroke(sw))
        drawCircle(tint, radius = s * 0.10f, center = c)
        drawLine(tint, Offset(s * 0.10f, s * 0.52f), Offset(s * 0.40f, s * 0.52f), sw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.60f, s * 0.52f), Offset(s * 0.90f, s * 0.52f), sw, StrokeCap.Round)
        drawLine(tint, Offset(s * 0.50f, s * 0.60f), Offset(s * 0.50f, s * 0.90f), sw, StrokeCap.Round)
    }
}

/** "Turn right" manoeuvre arrow drawn with a Canvas (no dependency on icon-set coverage). */
@Composable
fun TurnArrowIcon(size: Number = 40, tint: Color = LocalCockpitPalette.current.textPrimary) {
    Canvas(Modifier.size(size.toFloat().dp)) {
        val w = this.size.width
        val h = this.size.height
        val sw = w * 0.11f
        val stem = Path().apply {
            moveTo(w * 0.24f, h * 0.92f)
            lineTo(w * 0.24f, h * 0.48f)
            quadraticBezierTo(w * 0.24f, h * 0.26f, w * 0.48f, h * 0.26f)
            lineTo(w * 0.80f, h * 0.26f)
        }
        drawPath(stem, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val head = Path().apply {
            moveTo(w * 0.62f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.26f)
            lineTo(w * 0.62f, h * 0.46f)
        }
        drawPath(head, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun FanIcon(size: Number = 24, tint: Color = LocalCockpitPalette.current.accent) {
    Canvas(Modifier.size(size.toFloat().dp)) {
        val s = this.size.minDimension
        val c = Offset(s / 2f, s / 2f)
        for (i in 0 until 3) {
            val a = Math.toRadians((i * 120 - 90).toDouble())
            val tip = Offset(c.x + (s * 0.40f * cos(a)).toFloat(), c.y + (s * 0.40f * sin(a)).toFloat())
            val a2 = a + Math.toRadians(55.0)
            val side = Offset(c.x + (s * 0.30f * cos(a2)).toFloat(), c.y + (s * 0.30f * sin(a2)).toFloat())
            val path = Path().apply {
                moveTo(c.x, c.y)
                quadraticBezierTo(tip.x, tip.y, side.x, side.y)
                close()
            }
            drawPath(path, tint)
        }
        drawCircle(Color(0xFF0B1522), radius = s * 0.07f, center = c)
    }
}

@Composable
fun HudBadge(tint: Color = LocalCockpitPalette.current.textSecondary, size: Number = 22) {
    val s = size.toFloat()
    Box(
        Modifier
            .size(width = (s * 1.15f).dp, height = (s * 0.8f).dp)
            .border(1.2.dp, tint, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        T("HUD", size = s * 0.38f, color = tint, weight = FontWeight.Bold)
    }
}

// ───────────────────────────── gauges & charts ─────────────────────────────

/** Round progress ring with optional centre text (the small "84%" ring, 6-8dp stroke). */
@Composable
fun RingGauge(
    fraction: Float,
    size: Dp,
    stroke: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    track: Color = LocalCockpitPalette.current.hairline,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val inset = sw / 2f
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(sw))
            drawArc(
                color, -90f, 360f * fraction.coerceIn(0f, 1f), false,
                Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

/** 240° open-bottom arc gauge with a blue→green gradient (battery panel of the energy screen). */
@Composable
fun ArcGauge(
    fraction: Float,
    size: Dp,
    stroke: Dp,
    modifier: Modifier = Modifier,
    startColor: Color = Color(0xFF2E7CF6),
    endColor: Color = Color(0xFF34D17B),
    track: Color = LocalCockpitPalette.current.hairline,
    content: @Composable BoxScope.() -> Unit = {}
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val inset = sw / 2f
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            val start = 150f
            val sweep = 240f
            drawArc(track, start, sweep, false, Offset(inset, inset), arcSize, style = Stroke(sw, cap = StrokeCap.Round))
            drawArc(
                brush = Brush.sweepGradient(
                    0.0f to endColor,
                    0.083f to endColor,
                    0.4167f to startColor,
                    0.75f to lerp(startColor, endColor, 0.5f),
                    1.0f to endColor
                ),
                startAngle = start,
                sweepAngle = sweep * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(sw, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

private fun smoothPath(pts: List<Offset>, closeToBottom: Float? = null): Path {
    val path = Path()
    if (pts.isEmpty()) return path
    path.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) {
        val a = pts[i - 1]
        val b = pts[i]
        val cx = (a.x + b.x) / 2f
        path.cubicTo(cx, a.y, cx, b.y, b.x, b.y)
    }
    if (closeToBottom != null) {
        path.lineTo(pts.last().x, closeToBottom)
        path.lineTo(pts.first().x, closeToBottom)
        path.close()
    }
    return path
}

@Composable
fun SmoothLineChart(
    values: List<Float>,
    modifier: Modifier,
    line: Color,
    yMin: Float,
    yMax: Float,
    fill: Boolean = true,
    gridRows: Int = 4,
    avgLine: Float? = null,
    endDot: Boolean = false,
    strokeWidth: Dp = 2.2.dp,
    zeroLine: Float? = null
) {
    val p = LocalCockpitPalette.current
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        for (i in 0..gridRows) {
            val y = h * i / gridRows
            drawLine(p.hairline.copy(alpha = 0.55f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
        }
        val range = (yMax - yMin).coerceAtLeast(0.001f)
        fun yOf(v: Float) = h - ((v - yMin) / range).coerceIn(0f, 1f) * h
        if (zeroLine != null) {
            drawLine(
                p.textSecondary.copy(alpha = 0.5f), Offset(0f, yOf(zeroLine)), Offset(w, yOf(zeroLine)),
                1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )
        }
        if (avgLine != null) {
            drawLine(
                p.textSecondary.copy(alpha = 0.6f), Offset(0f, yOf(avgLine)), Offset(w, yOf(avgLine)),
                1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
        }
        if (values.size >= 2) {
            val pts = values.mapIndexed { i, v -> Offset(w * i / (values.size - 1), yOf(v)) }
            if (fill) {
                drawPath(
                    smoothPath(pts, closeToBottom = h),
                    Brush.verticalGradient(listOf(line.copy(alpha = 0.32f), Color.Transparent))
                )
            }
            drawPath(
                smoothPath(pts), line,
                style = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            if (endDot) {
                drawCircle(line, 4.dp.toPx(), pts.last())
            }
        }
    }
}

/** Filled pie (no hole) used for the energy-consumption breakdown. */
@Composable
fun PieChart(slices: List<Pair<Float, Color>>, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val total = slices.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.0001f)
        var start = -90f
        slices.forEach { (v, c) ->
            val sweep = 360f * v / total
            drawArc(c, start, sweep, true, Offset.Zero, this.size)
            start += sweep
        }
        // thin separators
        var a = -90f
        slices.forEach { (v, _) ->
            val rad = Math.toRadians(a.toDouble())
            val r = this.size.minDimension / 2f
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            drawLine(
                Color(0xFF0D1624), c,
                Offset(c.x + (r * cos(rad)).toFloat(), c.y + (r * sin(rad)).toFloat()), 1.5.dp.toPx()
            )
            a += 360f * v / total
        }
    }
}

@Composable
fun ProgressBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = LocalCockpitPalette.current.accent,
    track: Color = LocalCockpitPalette.current.hairline,
    height: Dp = 6.dp
) {
    val shape = RoundedCornerShape(50)
    BoxWithConstraints(modifier.height(height).clip(shape).background(track)) {
        val f = fraction.coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxHeight()
                .width(maxWidth * f)
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), color)))
        )
    }
}

// ───────────────────────────── car presentation ─────────────────────────────

/** Studio platform: a flat glowing ellipse under the car, like the home screen / splash screen. */
@Composable
fun CarPlatform(
    painterRes: Int,
    modifier: Modifier = Modifier,
    ring: Color = LocalCockpitPalette.current.accent,
    ringStrength: Float = 0.5f
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.79f
            val rw = w * 0.50f
            val rh = h * 0.115f
            drawOval(
                brush = Brush.radialGradient(
                    listOf(ring.copy(alpha = 0.18f * ringStrength * 2f), Color.Transparent),
                    center = Offset(cx, cy), radius = rw
                ),
                topLeft = Offset(cx - rw, cy - rh * 1.6f),
                size = Size(rw * 2f, rh * 3.2f)
            )
            drawOval(
                brush = Brush.verticalGradient(
                    listOf(Color(0x33203248), Color(0x55101C2E)), startY = cy - rh, endY = cy + rh
                ),
                topLeft = Offset(cx - rw, cy - rh),
                size = Size(rw * 2f, rh * 2f)
            )
            drawOval(
                color = ring.copy(alpha = 0.35f * ringStrength * 2f),
                topLeft = Offset(cx - rw, cy - rh),
                size = Size(rw * 2f, rh * 2f),
                style = Stroke(1.6.dp.toPx())
            )
            drawOval(
                color = ring.copy(alpha = 0.16f * ringStrength * 2f),
                topLeft = Offset(cx - rw * 0.82f, cy - rh * 0.82f),
                size = Size(rw * 1.64f, rh * 1.64f),
                style = Stroke(1.dp.toPx())
            )
        }
        Image(
            painter = painterResource(painterRes),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(bottom = 6.dp)
        )
    }
}

/** Soft-edged cut for car render previews inside panels. */
@Composable
fun CarImage(res: Int, modifier: Modifier = Modifier, alpha: Float = 1f) {
    Image(
        painter = painterResource(res),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.alpha(alpha)
    )
}

fun DrawScope.dashedLine(color: Color, a: Offset, b: Offset, width: Float) {
    drawLine(color, a, b, width, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
}

fun roundedShape(r: Number): Shape = RoundedCornerShape(r.toFloat().dp)

fun cornerRadius(r: Float) = CornerRadius(r, r)

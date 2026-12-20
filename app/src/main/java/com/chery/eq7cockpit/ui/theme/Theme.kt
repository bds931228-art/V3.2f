package com.chery.eq7cockpit.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.ProvideTextStyle
import com.chery.eq7cockpit.R
import java.util.Calendar

// Preserved constants used by CheryEq7Branding.kt
val CockpitBgDark = Color(0xFF0A1220)
val CockpitBgElevated = Color(0xFF0F1A2B)
val CockpitCardBg = Color(0xD9101929)
val CockpitCardBorder = Color(0x4000E5FF)
val CockpitCyan = Color(0xFF3CCBF4)
val CockpitDeepBlue = Color(0xFF0077FF)
val CockpitEcoGreen = Color(0xFF34D17B)
val CockpitAlertRed = Color(0xFFFF3B30)
val CockpitWarningAmber = Color(0xFFFFB300)
val CockpitTextPrimary = Color(0xFFF5F9FC)
val CockpitTextSecondary = Color(0xFF8D9BB0)

enum class ThemeMode(val key: String) {
    AUTO("auto"),
    DARK("dark"),
    LIGHT("light");

    companion object {
        fun fromKey(k: String?): ThemeMode = values().firstOrNull { it.key == k } ?: AUTO
    }
}

fun isNightHour(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): Boolean =
    hourOfDay >= 18 || hourOfDay < 6

data class CockpitPalette(
    val isDark: Boolean,
    val bg: Color,
    val bgElevated: Color,
    val cardBg: Color,
    val cardBorder: Color,
    val glassBg: Color,
    val accent: Color,
    val accentSoft: Color,
    val eco: Color,
    val amber: Color,
    val red: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val sidebarBg: Color,
    /** Panel gradient (top → bottom), 1dp hairlines and chip fills used by the cockpit design. */
    val panelTop: Color = cardBg,
    val panelBottom: Color = cardBg,
    val hairline: Color = cardBorder,
    val chip: Color = accentSoft,
    val tabFill: Color = accentSoft,
    val barBg: Color = sidebarBg
)

val DarkCockpitPalette = CockpitPalette(
    isDark = true,
    bg = CockpitBgDark,
    bgElevated = CockpitBgElevated,
    cardBg = Color(0xE6111B2C),
    cardBorder = Color(0xFF1F2C40),
    glassBg = Color(0xCC0E1828),
    accent = CockpitCyan,
    accentSoft = Color(0x2800E5FF),
    eco = CockpitEcoGreen,
    amber = CockpitWarningAmber,
    red = CockpitAlertRed,
    textPrimary = CockpitTextPrimary,
    textSecondary = CockpitTextSecondary,
    sidebarBg = Color(0xFF0A111D),
    panelTop = Color(0xF2152033),
    panelBottom = Color(0xF20F1827),
    hairline = Color(0xFF223047),
    chip = Color(0xFF172234),
    tabFill = Color(0xFF182233),
    barBg = Color(0xF20C1522)
)

val LightCockpitPalette = CockpitPalette(
    isDark = false,
    bg = Color(0xFFEAF0F7),
    bgElevated = Color(0xFFF7FAFE),
    cardBg = Color(0xE8FFFFFF),
    cardBorder = Color(0x550077CC),
    glassBg = Color(0xDCFFFFFF),
    accent = Color(0xFF0077CC),
    accentSoft = Color(0x1E0077CC),
    eco = Color(0xFF008F4C),
    amber = Color(0xFFD97706),
    red = Color(0xFFDC2626),
    textPrimary = Color(0xFF0D1B2A),
    textSecondary = Color(0xFF475B72),
    sidebarBg = Color(0xFFDCE6F2),
    panelTop = Color(0xF2FFFFFF),
    panelBottom = Color(0xF2F1F6FC),
    hairline = Color(0x330077CC),
    chip = Color(0xFFE3ECF6),
    tabFill = Color(0xFFE3ECF6),
    barBg = Color(0xF2E6EEF7)
)

val LocalCockpitPalette = staticCompositionLocalOf { DarkCockpitPalette }

/** IBM Plex Sans Arabic (bundled in res/font): Arabic + Latin digits as in the approved design. */
val CockpitFont = FontFamily(
    Font(R.font.plex_regular, FontWeight.Normal),
    Font(R.font.plex_medium, FontWeight.Medium),
    Font(R.font.plex_semibold, FontWeight.SemiBold),
    Font(R.font.plex_semibold, FontWeight.ExtraBold),
    Font(R.font.plex_bold, FontWeight.Bold),
    Font(R.font.plex_bold, FontWeight.Black)
)

private val DarkMaterialScheme = darkColorScheme(
    primary = CockpitCyan,
    secondary = CockpitEcoGreen,
    tertiary = CockpitWarningAmber,
    background = CockpitBgDark,
    surface = CockpitBgElevated,
    error = CockpitAlertRed,
    onPrimary = CockpitBgDark,
    onSecondary = CockpitBgDark,
    onBackground = CockpitTextPrimary,
    onSurface = CockpitTextPrimary
)

private val LightMaterialScheme = lightColorScheme(
    primary = Color(0xFF0077CC),
    secondary = Color(0xFF008F4C),
    tertiary = Color(0xFFD97706),
    background = Color(0xFFEAF0F7),
    surface = Color(0xFFFFFFFF),
    error = Color(0xFFDC2626),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF0D1B2A),
    onSurface = Color(0xFF0D1B2A)
)

@Composable
fun CheryEq7CockpitTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    nightNow: Boolean = isNightHour(),
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.AUTO -> nightNow
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val palette = if (useDark) DarkCockpitPalette else LightCockpitPalette
    val scheme = if (useDark) DarkMaterialScheme else LightMaterialScheme
    CompositionLocalProvider(LocalCockpitPalette provides palette) {
        MaterialTheme(colorScheme = scheme) {
            ProvideTextStyle(TextStyle(fontFamily = CockpitFont, color = palette.textPrimary)) {
                content()
            }
        }
    }
}

package mk.bitola.bus.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// ---------- Core palette (dark glass) ----------

val Ink = Color(0xFF07090D)          // app background, text on bright line colours
val Mint = Color(0xFF4AF0C0)         // accent: live, primary actions
val MintDim = Color(0xFF4AF0C0).copy(alpha = 0.14f)
val Violet = Color(0xFF8B7CFF)       // secondary glow
val Gold = Color(0xFFFFC857)         // favourites

/** Translucent panel fill. Compose can't blur the map behind it, so we tint instead. */
val GlassFill = Color(0xE0121821)
val GlassFillStrong = Color(0xF2111620)
val NavFill = Color(0xFF111620)
val GlassBorder = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f)))

private val Colors = darkColorScheme(
    primary = Mint,
    onPrimary = Color(0xFF00281C),
    primaryContainer = Color(0xFF0E3A2F),
    onPrimaryContainer = Color(0xFFB8FFE8),
    secondary = Violet,
    onSecondary = Color(0xFF140C4A),
    secondaryContainer = Color(0xFF231E4A),
    onSecondaryContainer = Color(0xFFDCD6FF),
    tertiary = Gold,
    onTertiary = Ink,
    background = Ink,
    onBackground = Color(0xFFEAF0F7),
    surface = Color(0xFF10141B),
    onSurface = Color(0xFFEAF0F7),
    surfaceVariant = Color(0xFF1A2029),
    onSurfaceVariant = Color(0xFF8B97A8),
    surfaceContainerLowest = Color(0xFF0A0D12),
    surfaceContainerLow = Color(0xFF12171F),
    surfaceContainer = Color(0xFF161C25),
    surfaceContainerHigh = Color(0xFF1C232D),
    surfaceContainerHighest = Color(0xFF242C38),
    outline = Color(0xFF4A5566),
    outlineVariant = Color(0xFF1F2631),
    error = Color(0xFFFF6B6B),
    onError = Ink,
    errorContainer = Color(0xFF3A1418),
    onErrorContainer = Color(0xFFFFC9C9),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
)

private val base = Typography()
private val AppType = base.copy(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.03).em),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Black, letterSpacing = (-0.03).em),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.02).em),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = base.labelSmall.copy(letterSpacing = 0.08.em),
)

/** Small all-caps section label style. */
val SectionStyle = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.14.em)

@Composable
fun BusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, shapes = AppShapes, typography = AppType) {
        CompositionLocalProvider(LocalContentColor provides Colors.onBackground, content = content)
    }
}

// ---------- Line colours ----------

/** Bright, distinct colours for Bitola's lines; text on them is always [Ink]. */
private val known = mapOf(
    "1" to 0xFF4D9DFF, "4" to 0xFFFF5C7A, "5" to 0xFF2EE59D, "6" to 0xFFFFB443,
    "10" to 0xFFB57BFF, "14" to 0xFF22D3EE, "15" to 0xFFFF8A4C,
)
private val fallback = listOf(
    0xFF4D9DFF, 0xFFFF5C7A, 0xFF2EE59D, 0xFFFFB443, 0xFFB57BFF,
    0xFF22D3EE, 0xFFFF8A4C, 0xFFFF6FD8, 0xFFA3E635, 0xFF94A3B8,
)

fun lineColorInt(line: String): Long =
    known[line] ?: fallback[(line.toIntOrNull() ?: line.hashCode()).mod(fallback.size)]

fun lineColorHex(line: String): String = "#%06X".format(lineColorInt(line) and 0xFFFFFF)

fun lineColor(line: String): Color = Color(lineColorInt(line))

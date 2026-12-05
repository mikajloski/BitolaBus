package mk.bitola.bus.ui

import kotlinx.coroutines.delay
import mk.bitola.bus.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.FastOutSlowInEasing
import android.os.SystemClock
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------- Glass ----------

/** Translucent dark panel with a soft light edge. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(22.dp), fill: Color = GlassFill): Modifier =
    this.clip(shape).background(fill, shape).border(1.dp, GlassBorder, shape)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    fill: Color = GlassFill,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .glass(shape, fill)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    active: Boolean = false,
    size: Dp = 46.dp,
) {
    Box(
        modifier
            .size(size)
            .glass(CircleShape, if (active) Mint.copy(alpha = 0.22f) else GlassFill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = if (active) Mint else tint, modifier = Modifier.size(20.dp))
    }
}

/** Faint mint/violet glow at the top of list screens. */
fun Modifier.ambientBackground(accent: Color = Mint): Modifier = this
    .background(Ink)
    .drawWithCache {
        // Gradients are built once per size, not on every frame (lists redraw this while scrolling).
        val c1 = Offset(size.width * 0.15f, 0f)
        val r1 = size.width * 0.9f
        val b1 = Brush.radialGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent), center = c1, radius = r1)
        val c2 = Offset(size.width, size.height * 0.08f)
        val r2 = size.width * 0.7f
        val b2 = Brush.radialGradient(listOf(Violet.copy(alpha = 0.12f), Color.Transparent), center = c2, radius = r2)
        onDrawBehind {
            drawCircle(b1, radius = r1, center = c1)
            drawCircle(b2, radius = r2, center = c2)
        }
    }

/** Space to leave at the bottom of tab screens so content clears the floating nav bar. */
@Composable
fun navClearance(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 96.dp

@Composable
fun bottomInset(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp

// ---------- Line badge / live ----------

@Composable
fun LineBadge(line: String, modifier: Modifier = Modifier, compact: Boolean = false, glow: Boolean = !compact) {
    val col = lineColor(line)
    val shape = RoundedCornerShape(if (compact) 8.dp else 12.dp)
    Box(
        modifier
            .then(if (glow) Modifier.shadow(10.dp, shape, ambientColor = col, spotColor = col) else Modifier)
            .defaultMinSize(minWidth = if (compact) 30.dp else 42.dp, minHeight = if (compact) 22.dp else 34.dp)
            .background(col, shape)
            .padding(horizontal = if (compact) 7.dp else 10.dp, vertical = if (compact) 2.dp else 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = line,
            color = Ink,
            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
        )
    }
}

@Composable
fun PulseDot(color: Color = Mint, size: Dp = 7.dp) {
    // Same 0.9s ease in/out fade as before, but sampled ~30x/s from one shared clock instead of
    // every display frame: each pulse step forces a full-window redraw (expensive with the glass
    // panels over the map), so this halves-to-quarters idle GPU work on the map screen.
    // All dots step on the same boundaries, so several dots share frames instead of adding more.
    val alpha = remember { mutableFloatStateOf(1f) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = SystemClock.uptimeMillis()
            alpha.floatValue = pulseAlpha(now)
            delay(PULSE_STEP_MS - now % PULSE_STEP_MS)
        }
    }
    // Read in the draw phase only: no recomposition or relayout per step.
    Box(Modifier.size(size).graphicsLayer { this.alpha = alpha.floatValue }.background(color, CircleShape))
}

private const val PULSE_STEP_MS = 33L
private const val PULSE_HALF_MS = 900f

/** 1 → 0.3 → 1 with FastOutSlowIn easing each way (what tween(900) + RepeatMode.Reverse did). */
private fun pulseAlpha(nowMs: Long): Float {
    val p = (nowMs % (2 * PULSE_HALF_MS.toLong())) / PULSE_HALF_MS
    return if (p < 1f) {
        1f - 0.7f * FastOutSlowInEasing.transform(p)
    } else {
        0.3f + 0.7f * FastOutSlowInEasing.transform(p - 1f)
    }
}

@Composable
fun LivePill(text: String? = null, modifier: Modifier = Modifier) {
    Row(
        modifier
            .background(MintDim, RoundedCornerShape(50))
            .border(1.dp, Mint.copy(alpha = 0.3f), RoundedCornerShape(50))
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PulseDot()
        Text(text ?: stringResource(R.string.live_badge), style = SectionStyle.copy(fontSize = 10.sp), color = Mint)
    }
}

/** Big countdown, e.g. "3 мин". */
@Composable
fun BigEta(seconds: Int, modifier: Modifier = Modifier, color: Color = Mint) {
    val num = if (seconds < 60) "<1" else "${(seconds + 59) / 60}"
    val unit = stringResource(R.string.unit_min)
    Row(modifier, verticalAlignment = Alignment.Bottom) {
        Text(num, color = color, fontSize = 26.sp, fontWeight = FontWeight.Black, lineHeight = 26.sp)
        Text(
            " $unit",
            color = color.copy(alpha = 0.75f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 2.dp),
        )
    }
}



fun String.titleCase(): String =
    split(" ").joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text, style = SectionStyle, color = color, modifier = modifier)
}

@Composable
fun TimeChip(time: String, highlight: Boolean = false, dim: Boolean = false) {
    Text(
        time,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (highlight) FontWeight.Black else FontWeight.SemiBold,
        color = when {
            highlight -> Ink
            dim -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier
            .background(
                when {
                    highlight -> Mint
                    dim -> Color.Transparent
                    else -> Color.White.copy(alpha = 0.07f)
                },
                RoundedCornerShape(9.dp),
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

// ---------- Headers ----------

/**
 * Hero header for detail screens: colour wash from [accent] into the background,
 * glass back button, big title.
 */
@Composable
fun DetailHeader(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    accent: Color = Mint,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
    below: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.06f), Color.Transparent)))
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack, size = 42.dp)
            Box(Modifier.weight(1f))
            trailing()
        }
        Row(
            Modifier.padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
        below()
    }
}

/** Big screen title used on tab screens. */
@Composable
fun ScreenTitle(title: String, subtitle: String? = null, trailing: @Composable BoxScope.() -> Unit = {}) {
    Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)) {
        Column {
            Text(title, style = MaterialTheme.typography.headlineLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Box(Modifier.align(Alignment.CenterEnd), content = trailing)
    }
}

/** Primary mint action button. */
@Composable
fun MintButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Mint)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, tint = Ink, modifier = Modifier.size(18.dp))
        Text(text, color = Ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}

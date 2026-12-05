package mk.bitola.bus.ui

import mk.bitola.bus.R
import mk.bitola.bus.domain.DayService
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import mk.bitola.bus.data.Stop
import mk.bitola.bus.data.StopDetails
import mk.bitola.bus.domain.LatLon
import mk.bitola.bus.domain.distM
import mk.bitola.bus.domain.hhmmToMin
import kotlin.math.ceil

private const val NEARBY_MAX_M = 600.0
private const val WALK_M_PER_MIN = 80.0
private const val WALKABLE_M = 2000.0  // beyond this, walking minutes are meaningless

/**
 * "When's my next bus?" — the closest stop (plus up to two more nearby, usually the
 * opposite side of the road) with live ETAs / next scheduled departures.
 */
@Composable
fun NearestStopCard(
    vm: AppViewModel,
    stops: List<Stop>,
    loc: LatLon?,
    hasPermission: Boolean,
    lineOf: Map<String, String>,
    onRequestLocation: () -> Unit,
    onOpenStop: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        !hasPermission -> PromptRow(
            title = stringResource(R.string.nearest_stop_title),
            subtitle = stringResource(R.string.nearest_allow_hint),
            onClick = onRequestLocation,
            modifier = modifier,
        )
        loc == null || stops.isEmpty() -> Row(
            modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(Modifier.size(16.dp), color = Mint, strokeWidth = 2.dp)
            Text(
                stringResource(R.string.finding_nearest),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        else -> Loaded(vm, stops, loc, lineOf, onOpenStop, modifier)
    }
}

@Composable
private fun Loaded(
    vm: AppViewModel,
    stops: List<Stop>,
    loc: LatLon,
    lineOf: Map<String, String>,
    onOpenStop: (String) -> Unit,
    modifier: Modifier,
) {
    val nearby = remember(stops, loc) {
        stops.map { it to distM(loc, LatLon(it.lat, it.lon)) }
            .sortedBy { it.second }
            .take(3)
            .filterIndexed { i, (_, d) -> i == 0 || d <= NEARBY_MAX_M }
    }
    // Keep the chosen stop when the location updates, as long as it's still nearby.
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selIdx = nearby.indexOfFirst { it.first.id == selectedId }.takeIf { it >= 0 } ?: 0
    val (stop, dist) = nearby[selIdx]

    val details by produceState<StopDetails?>(null, stop.id) {
        value = null
        while (true) {
            runCatching { vm.stopDetails(stop.id) }.onSuccess { value = it }
            delay(15_000)
        }
    }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { onOpenStop(stop.id) }
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp).background(MintDim, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.NearMe, null, tint = Mint, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                val walkable = dist <= WALKABLE_M
                SectionLabel(stringResource(if (walkable) R.string.nearest_to_you_caps else R.string.nearest_stop_caps), color = Mint)
                Text(
                    place(stop.name),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (walkable) {
                        Icon(
                            Icons.Default.DirectionsWalk,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        if (walkable) walkLabel(dist) else stringResource(R.string.dist_away, distText(dist)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.stop_details),
                tint = MaterialTheme.colorScheme.outline,
            )
        }

        // Opposite side of the road / other close stops.
        if (nearby.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 6.dp),
            ) {
                itemsIndexed(nearby, key = { _, p -> "near-" + p.first.id }) { i, (s, _) ->
                    val sel = i == selIdx
                    Text(
                        place(s.direction.ifBlank { s.name }),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(1.dp, if (sel) Mint.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(50))
                            .clickable { selectedId = s.id }
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
            }
        }

        val d = details
        val today = rememberTodayService(vm)
        val rows = remember(d, lineOf, today) { d?.let { soonestFirst(departureRows(it, lineOf, today)) } }
        Box(Modifier.fillMaxWidth().height(46.dp).padding(top = 8.dp), contentAlignment = Alignment.CenterStart) {
            when {
                rows == null -> CircularProgressIndicator(
                    Modifier.padding(start = 18.dp).size(16.dp),
                    color = Mint,
                    strokeWidth = 2.dp,
                )
                rows.none { it.liveSeconds != null || it.nextTimes.isNotEmpty() } -> Text(
                    // A holiday explains an empty list better than "no more departures".
                    rows.firstNotNullOfOrNull { r -> r.today?.takeIf { it is DayService.NationalHoliday } }
                        ?.let { serviceNote(it) } ?: stringResource(R.string.no_more_departures_today),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 18.dp),
                )
                else -> LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(rows.filter { it.liveSeconds != null || it.nextTimes.isNotEmpty() }.distinctBy { it.key }, key = { it.key }) { r ->
                        DeparturePill(r)
                    }
                }
            }
        }
    }
}

@Composable
private fun DeparturePill(r: StopPopupLine) {
    Row(
        Modifier
            .background(
                if (r.liveSeconds != null) MintDim else Color.White.copy(alpha = 0.06f),
                RoundedCornerShape(14.dp),
            )
            .padding(start = 6.dp, end = 11.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LineBadge(r.line, compact = true)
        if (r.liveSeconds != null) {
            PulseDot(size = 6.dp)
            Text(etaText(r.liveSeconds), color = Mint, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
        } else {
            Text(r.nextTimes.first(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            r.nextTimes.getOrNull(1)?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun PromptRow(title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).background(MintDim, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.NearMe, null, tint = Mint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(stringResource(R.string.allow), color = Mint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}


@Composable
private fun walkLabel(m: Double): String {
    val min = ceil(m / WALK_M_PER_MIN).toInt().coerceAtLeast(1)
    return stringResource(R.string.walk_label, min, distText(m))
}

/** Live arrivals first (soonest), then by next scheduled time; lines with nothing left go last. */
fun soonestFirst(rows: List<StopPopupLine>): List<StopPopupLine> = rows.sortedWith(
    compareBy<StopPopupLine> { if (it.liveSeconds != null) 0 else if (it.nextTimes.isNotEmpty()) 1 else 2 }
        .thenBy { it.liveSeconds ?: Int.MAX_VALUE }
        .thenBy { it.nextTimes.firstOrNull()?.let(::hhmmToMin) ?: Int.MAX_VALUE }
)


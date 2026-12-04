@file:OptIn(ExperimentalLayoutApi::class)

package mk.bitola.bus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import mk.bitola.bus.data.ActiveBus
import mk.bitola.bus.data.OperatingHours
import mk.bitola.bus.domain.upcoming
import java.util.Calendar

@Composable
fun LinesScreen(vm: AppViewModel, onOpen: (String) -> Unit) {
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val buses by vm.liveBuses.collectAsStateWithLifecycle()

    if (snap.list.isEmpty()) {
        Box(Modifier.fillMaxSize().ambientBackground(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Mint)
        }
        return
    }
    // The backend can list the same route-direction more than once (e.g. several buses running on it).
    // LazyColumn crashes on duplicate keys, so keep one entry per id.
    val sorted = snap.list.distinctBy { it.id }.sortedBy { it.line.toIntOrNull() ?: 999 }
    val liveById = buses.associateBy { it.routeId }
    val liveRoutes = sorted.filter { it.id in liveById }
    val idleRoutes = sorted.filter { it.id !in liveById }

    LazyColumn(
        modifier = Modifier.fillMaxSize().ambientBackground().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navClearance()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenTitle(
                "Линии",
                subtitle = "${sorted.size} насоки · ${liveRoutes.size} во живо",
            )
        }
        if (liveRoutes.isNotEmpty()) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp),
                ) {
                    PulseDot()
                    SectionLabel("ВО ЖИВО СЕГА", color = Mint)
                }
            }
            items(liveRoutes, key = { "live-" + it.id }) { r -> LineCard(r, liveById[r.id], onOpen) }
        }
        if (idleRoutes.isNotEmpty()) {
            item { SectionLabel("СИТЕ ЛИНИИ", modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) }
            items(idleRoutes, key = { "all-" + it.id }) { r -> LineCard(r, null, onOpen) }
        }
    }
}

@Composable
private fun LineCard(r: ActiveBus, live: LiveBus?, onOpen: (String) -> Unit) {
    val col = lineColor(r.line)
    GlassCard(
        onClick = { onOpen(r.id) },
        modifier = Modifier.fillMaxWidth(),
        fill = if (live != null) col.copy(alpha = 0.10f).compositeOnGlass() else GlassFill,
    ) {
        Row(
            Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineBadge(r.line, glow = live != null)
            Column(Modifier.weight(1f)) {
                Text(
                    r.description.titleCase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (live != null) {
                    Text(
                        "Следна: ${live.nextStopName}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            if (live != null) {
                BigEta(live.secondsLeft)
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

/** Line tint over the glass base so it stays dark enough for text. */
private fun Color.compositeOnGlass(): Color = Color(
    red = red * alpha + 0.07f * (1 - alpha),
    green = green * alpha + 0.094f * (1 - alpha),
    blue = blue * alpha + 0.13f * (1 - alpha),
    alpha = 0.92f,
)

private val DAYS = listOf("sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday")

private fun todayText(h: OperatingHours?): String {
    if (h == null) return ""
    val today = DAYS[Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1]
    val d = h.default.firstOrNull { it.day == today } ?: return "Денес не вози"
    return "Денес ${d.start} – ${d.end}"
}

@Composable
fun LineDetailScreen(
    vm: AppViewModel,
    routeId: String,
    back: () -> Unit,
    onStop: (String) -> Unit,
    onShowOnMap: (String) -> Unit,
) {
    val models by vm.lineModels.collectAsStateWithLifecycle()
    val buses by vm.liveBuses.collectAsStateWithLifecycle()
    LaunchedEffect(routeId) { vm.ensureLine(routeId) }
    val hours by produceState<OperatingHours?>(null, routeId) { value = runCatching { vm.operatingHours(routeId) }.getOrNull() }

    val model = models[routeId]
    val live = buses.firstOrNull { it.routeId == routeId }
    val lineNo = model?.details?.line
    val accent = if (lineNo != null) lineColor(lineNo) else Mint

    Column(Modifier.fillMaxSize().background(Ink)) {
        DetailHeader(
            title = model?.details?.description?.titleCase() ?: "Линија $routeId",
            onBack = back,
            accent = accent,
            leading = lineNo?.let { { LineBadge(it) } },
            subtitle = todayText(hours).ifEmpty { null },
        ) {
            if (model != null) {
                Row(
                    Modifier.padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MintButton(
                        "Прикажи на мапа",
                        Icons.Default.Map,
                        onClick = { onShowOnMap(model.details.line) },
                        modifier = Modifier.weight(1f),
                    )
                    if (live != null) LivePill()
                }
                if (live != null) {
                    GlassCard(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        Row(
                            Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier.size(38.dp).background(MintDim, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.DirectionsBus, null, tint = Mint, modifier = Modifier.size(20.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                SectionLabel("СЛЕДНА ПОСТОЈКА")
                                Text(
                                    live.nextStopName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BigEta(live.secondsLeft)
                        }
                    }
                }
            }
        }

        if (model == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Mint) }
            return@Column
        }
        val lastIdx = model.ordered.lastIndex
        val liveIdx = live?.let { l -> model.ordered.indexOfFirst { it.id == l.nextStopId } } ?: -1

        LazyColumn(
            contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 4.dp, bottom = bottomInset()),
        ) {
            item {
                SectionLabel(
                    "${model.ordered.size} ПОСТОЈКИ",
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                )
            }
            itemsIndexed(model.ordered, key = { _, s -> s.id }) { idx, s ->
                val here = live?.nextStopId == s.id
                val passed = liveIdx >= 0 && idx < liveIdx
                val next = upcoming(s.scheduledTime, 2)
                val terminal = idx == 0 || idx == lastIdx
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(16.dp))
                        .then(if (here) Modifier.background(accent.copy(alpha = 0.12f)) else Modifier)
                        .clickable { onStop(s.id) }
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Timeline rail
                    Box(Modifier.width(28.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.width(3.dp).weight(1f)
                                    .background(if (idx > 0) accent.copy(alpha = if (passed || here) 0.25f else 0.7f) else Color.Transparent)
                            )
                            Box(
                                Modifier.width(3.dp).weight(1f)
                                    .background(if (idx < lastIdx) accent.copy(alpha = if (passed) 0.25f else 0.7f) else Color.Transparent)
                            )
                        }
                        when {
                            here -> Box(
                                Modifier
                                    .size(28.dp)
                                    .shadow(12.dp, CircleShape, ambientColor = accent, spotColor = accent)
                                    .background(accent, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.DirectionsBus, null, tint = Ink, modifier = Modifier.size(16.dp))
                            }
                            terminal -> Box(
                                Modifier.size(16.dp).background(accent, CircleShape)
                                    .border(3.dp, Ink, CircleShape)
                            )
                            else -> Box(
                                Modifier.size(11.dp)
                                    .background(Ink, CircleShape)
                                    .border(2.5.dp, accent.copy(alpha = if (passed) 0.35f else 1f), CircleShape)
                            )
                        }
                    }
                    Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                        Text(
                            s.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (here || terminal) FontWeight.Bold else FontWeight.Normal,
                            color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        if (here && live != null) {
                            Text(
                                "Автобусот пристигнува · ${etaText(live.secondsLeft)}",
                                color = accent,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                    if (next.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            next.forEach { t -> TimeChip(t) }
                        }
                    }
                }
            }
        }
    }
}


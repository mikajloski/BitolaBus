@file:OptIn(ExperimentalLayoutApi::class)

package mk.bitola.bus.ui

import mk.bitola.bus.R
import mk.bitola.bus.domain.DayService
import mk.bitola.bus.domain.Ymd
import mk.bitola.bus.domain.covers
import mk.bitola.bus.domain.serviceOn
import mk.bitola.bus.domain.upcomingHolidays
import mk.bitola.bus.domain.runs
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.ui.res.stringResource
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
    val todayService = rememberTodayService(vm)
    val liveRoutes = sorted.filter { it.id in liveById }
    val idleRoutes = sorted.filter { it.id !in liveById }

    LazyColumn(
        modifier = Modifier.fillMaxSize().ambientBackground().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navClearance()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenTitle(
                stringResource(R.string.tab_lines),
                subtitle = stringResource(R.string.lines_subtitle, sorted.size, liveRoutes.size),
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
                    SectionLabel(stringResource(R.string.live_now_caps), color = Mint)
                }
            }
            items(liveRoutes, key = { "live-" + it.id }) { r -> LineCard(r, liveById[r.id], onOpen) }
        }
        if (idleRoutes.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.all_lines_caps), modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)) }
            items(idleRoutes, key = { "all-" + it.id }) { r -> LineCard(r, null, onOpen, todayService(r.id)) }
        }
    }
}

@Composable
private fun LineCard(r: ActiveBus, live: LiveBus?, onOpen: (String) -> Unit, today: DayService? = null) {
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
                    place(r.description.titleCase()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                // Not running today (holiday / seasonal day off): say so instead of looking like a normal day.
                if (live == null) serviceNote(today)?.let { note ->
                    Text(
                        note,
                        color = if (today is DayService.ReligiousHoliday) Gold else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (live != null) {
                    Text(
                        stringResource(R.string.next_stop_inline, place(live.nextStopName)),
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
    val today = Ymd.today()
    val service = remember(hours, today) { hours?.let { serviceOn(it, today) } }

    val model = models[routeId]
    val live = buses.firstOrNull { it.routeId == routeId }
    val lineNo = model?.details?.line
    val accent = if (lineNo != null) lineColor(lineNo) else Mint

    Column(Modifier.fillMaxSize().background(Ink)) {
        DetailHeader(
            title = model?.details?.description?.titleCase()?.let { place(it) } ?: stringResource(R.string.line_n, routeId),
            onBack = back,
            accent = accent,
            leading = lineNo?.let { { LineBadge(it) } },
            subtitle = todayServiceText(service),
        ) {
            if (model != null) {
                Row(
                    Modifier.padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MintButton(
                        stringResource(R.string.show_on_map),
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
                                SectionLabel(stringResource(R.string.next_stop_caps))
                                Text(
                                    place(live.nextStopName),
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
            hours?.let { h -> item(key = "holidays") { HolidaysSeasonsCard(h, today) } }
            item {
                SectionLabel(
                    stringResource(R.string.n_stops_caps, model.ordered.size),
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                )
            }
            itemsIndexed(model.ordered, key = { _, s -> s.id }) { idx, s ->
                val here = live?.nextStopId == s.id
                val passed = liveIdx >= 0 && idx < liveIdx
                val next = if (service?.runs == false && live == null) emptyList() else upcoming(s.scheduledTime, 2)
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
                            place(s.name),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (here || terminal) FontWeight.Bold else FontWeight.Normal,
                            color = if (passed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                        if (here && live != null) {
                            Text(
                                stringResource(R.string.bus_arriving_eta, etaText(live.secondsLeft)),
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


/** Seasonal timetables of this line and its non-working days in the next 60 days. Hidden when there are none. */
@Composable
private fun HolidaysSeasonsCard(h: OperatingHours, today: Ymd) {
    val upcoming = remember(h, today) { upcomingHolidays(h, today, 60).take(4) }
    // Seasons identical to the normal week tell the user nothing, so they are left out.
    val seasons = h.overrides.filter {
        Ymd.parse(it.startDate) != null && Ymd.parse(it.endDate) != null && it.days.toSet() != h.default.toSet()
    }
    if (upcoming.isEmpty() && seasons.isEmpty()) return
    val weekdays = stringArrayResource(R.array.weekdays_short)

    GlassCard(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 14.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionLabel(stringResource(R.string.holidays_seasons_caps))
            seasons.forEach { o ->
                val from = Ymd.parse(o.startDate)!!
                val to = Ymd.parse(o.endDate)!!
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        Icons.Default.DateRange,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                stringResource(R.string.season_range, from.short(), to.short()),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (covers(o, today)) {
                                Text(
                                    stringResource(R.string.season_now),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Mint,
                                    modifier = Modifier
                                        .background(MintDim, RoundedCornerShape(50))
                                        .padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            weekSummary(o.days, weekdays),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
            upcoming.forEach { (date, s) ->
                val religious = s is DayService.ReligiousHoliday
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        Icons.Default.Event,
                        null,
                        tint = if (religious) MaterialTheme.colorScheme.onSurfaceVariant else Gold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        date.short(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (date == today) Gold else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        serviceNote(s).orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * Compact week: days with the same hours are grouped, runs of 3+ days become a range:
 * "Mon–Sat 06:20–21:00", "Tue, Fri 05:30–20:55".
 */
private fun weekSummary(days: List<mk.bitola.bus.data.DayHours>, names: Array<String>): String =
    days.groupBy { it.start to it.end }.entries.joinToString("  ·  ") { (hours, group) ->
        val idx = group.map { DAYS.indexOf(it.day.lowercase()) }.filter { it >= 0 }.distinct().sorted()
        val dayText = if (idx.size >= 3 && idx.last() - idx.first() == idx.size - 1) {
            "${names[idx.first()]}–${names[idx.last()]}"
        } else {
            idx.joinToString(", ") { names[it] }
        }
        "$dayText ${hours.first}–${hours.second}"
    }

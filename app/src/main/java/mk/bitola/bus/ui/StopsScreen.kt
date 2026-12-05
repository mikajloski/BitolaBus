@file:OptIn(ExperimentalLayoutApi::class)

package mk.bitola.bus.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import mk.bitola.bus.R
import mk.bitola.bus.i18n.searchFold
import mk.bitola.bus.domain.DayService
import mk.bitola.bus.domain.runs
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import mk.bitola.bus.alerts.ArrivalAlert
import mk.bitola.bus.alerts.ArrivalAlerts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import mk.bitola.bus.data.Stop
import mk.bitola.bus.data.StopDetails
import mk.bitola.bus.data.StopSchedule
import mk.bitola.bus.domain.LatLon
import mk.bitola.bus.domain.distM
import mk.bitola.bus.domain.hhmmToMin
import mk.bitola.bus.domain.lastKnownLocation
import mk.bitola.bus.domain.nowMinutes
import mk.bitola.bus.domain.upcoming


private fun Stop.lineNumbers() = lines.map { it.line }.distinct().sortedBy { it.toIntOrNull() ?: 999 }

@Composable
fun StopsScreen(vm: AppViewModel, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    val stops by vm.stops.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val loc by vm.userLoc.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { if (vm.userLoc.value == null) vm.userLoc.value = lastKnownLocation(ctx) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.userLoc.value = lastKnownLocation(ctx)
    }

    if (stops.isEmpty()) {
        Box(Modifier.fillMaxSize().ambientBackground(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Mint)
        }
        return
    }

    val order = nameOrder()
    val filtered = remember(stops, query, loc, order) {
        // Matches Cyrillic or Latin, with or without accents ("sheherezada" finds Шехерезада).
        val q = searchFold(query.trim())
        val f = stops.filter { q.isEmpty() || searchFold(it.name).contains(q) || searchFold(it.neighbourhood).contains(q) }
        loc?.let { me -> f.sortedBy { distM(me, LatLon(it.lat, it.lon)) } } ?: f.sortedWith(compareBy(order) { it.name })
    }
    val favStops = remember(stops, favs) { stops.filter { it.id in favs } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().ambientBackground().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = navClearance()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenTitle(stringResource(R.string.tab_stops), subtitle = if (loc != null) stringResource(R.string.nearest_to_you_sub) else stringResource(R.string.stops_count, stops.size))
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
            ) {
                SearchField(query, { query = it }, Modifier.weight(1f))
                GlassIconButton(
                    Icons.Default.MyLocation,
                    stringResource(R.string.nearest_to_me),
                    onClick = {
                        permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    },
                    active = loc != null,
                    size = 52.dp,
                )
            }
        }
        if (query.isBlank() && favStops.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.favourites_caps), color = Gold, modifier = Modifier.padding(top = 10.dp)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(favStops, key = { "fav-" + it.id }) { s -> FavCard(s, loc, onOpen) }
                }
            }
            item { SectionLabel(stringResource(if (loc != null) R.string.nearby_caps else R.string.all_stops_caps), modifier = Modifier.padding(top = 12.dp)) }
        }
        items(filtered, key = { it.id }) { s -> StopRow(s, loc, s.id in favs, onOpen) { vm.toggleFav(s.id) } }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.glass(RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(stringResource(R.string.search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(Mint),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Default.Close,
                stringResource(R.string.clear),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp).clickable { onChange("") },
            )
        }
    }
}

@Composable
private fun FavCard(s: Stop, loc: LatLon?, onOpen: (String) -> Unit) {
    GlassCard(
        onClick = { onOpen(s.id) },
        modifier = Modifier.width(180.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Star, null, tint = Gold, modifier = Modifier.size(14.dp))
                if (loc != null) {
                    Text(
                        distText(distM(loc, LatLon(s.lat, s.lon))),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                place(s.name),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                s.lineNumbers().take(4).forEach { LineBadge(it, compact = true) }
            }
        }
    }
}

@Composable
private fun StopRow(s: Stop, loc: LatLon?, fav: Boolean, onOpen: (String) -> Unit, onFav: () -> Unit) {
    GlassCard(onClick = { onOpen(s.id) }, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val dist = loc?.let { distM(it, LatLon(s.lat, s.lon)) }
            Column(
                Modifier.widthIn(min = 46.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(38.dp).background(MintDim, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.NearMe, null, tint = Mint, modifier = Modifier.size(18.dp))
                }
                if (dist != null) {
                    Text(
                        distText(dist),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(place(s.name), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (s.direction.isNotBlank()) {
                    Text(
                        place(s.direction),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlowRow(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    s.lineNumbers().forEach { LineBadge(it, compact = true) }
                }
            }
            IconButton(onClick = onFav) {
                Icon(
                    if (fav) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = stringResource(R.string.favourite),
                    tint = if (fav) Gold else MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}

@Composable
fun StopDetailScreen(
    vm: AppViewModel,
    stopId: String,
    back: () -> Unit,
    onShowOnMap: (String) -> Unit = {},
) {
    val ctx = LocalContext.current
    val stops by vm.stops.collectAsStateWithLifecycle()
    val favs by vm.favorites.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val alerts by ArrivalAlerts.active.collectAsStateWithLifecycle()
    val etas by ArrivalAlerts.etas.collectAsStateWithLifecycle()
    val details by produceState<StopDetails?>(null, stopId) {
        while (true) {
            runCatching { vm.stopDetails(stopId) }.onSuccess { value = it }
            delay(10_000)
        }
    }
    val lineOf = remember(snap.list) { snap.list.associate { it.id to it.line } }
    val todayService = rememberTodayService(vm)
    val stop = stops.firstOrNull { it.id == stopId }
    val fav = stopId in favs
    val stopName = details?.stopName ?: stop?.name ?: ""
    val alertsHere = alerts.filter { it.stopId == stopId }

    // Bell → dialog → (notification permission) → start alert.
    var dialogFor by remember { mutableStateOf<Pair<String, String>?>(null) } // routeId to line
    var pending by remember { mutableStateOf<ArrivalAlert?>(null) }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val a = pending
        pending = null
        if (granted && a != null) {
            ArrivalAlerts.set(ctx, a)
        } else if (a != null) {
            Toast.makeText(ctx, ctx.getString(R.string.notif_permission_denied), Toast.LENGTH_LONG).show()
        }
    }
    fun startAlert(a: ArrivalAlert) {
        val needsPerm = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPerm) {
            pending = a
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ArrivalAlerts.set(ctx, a)
        }
    }

    dialogFor?.let { (routeId, line) ->
        AlertDialogSheet(
            line = line,
            stopName = stopName,
            existing = alertsHere.firstOrNull { it.routeId == routeId },
            onSet = { mins ->
                dialogFor = null
                startAlert(ArrivalAlert(stopId, stopName, routeId, line, mins * 60))
            },
            onCancelAlert = {
                dialogFor = null
                ArrivalAlerts.cancel(ctx, "$stopId|$routeId")
            },
            onDismiss = { dialogFor = null },
        )
    }

    Column(Modifier.fillMaxSize().background(Ink)) {
        DetailHeader(
            title = place(stopName),
            subtitle = (details?.direction?.takeIf { it.isNotBlank() } ?: stop?.direction)?.let { place(it) },
            onBack = back,
            trailing = {
                GlassIconButton(
                    if (fav) Icons.Default.Star else Icons.Default.StarBorder,
                    stringResource(R.string.favourite),
                    onClick = { vm.toggleFav(stopId) },
                    tint = if (fav) Gold else MaterialTheme.colorScheme.onSurface,
                    size = 42.dp,
                )
            },
        ) {
            MintButton(
                stringResource(R.string.show_on_map),
                Icons.Default.Map,
                onClick = { onShowOnMap(stopId) },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
        }
        val d = details
        if (d == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Mint) }
            return@Column
        }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomInset()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(alertsHere, key = { "alert-" + it.key }) { a ->
                AlertBanner(a, etas[a.key], onCancel = { ArrivalAlerts.cancel(ctx, a.key) })
            }
            if (d.activeBuses.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = if (alertsHere.isEmpty()) 0.dp else 6.dp),
                    ) {
                        PulseDot()
                        SectionLabel(stringResource(R.string.arriving_caps), color = Mint)
                    }
                }
                itemsIndexed(d.activeBuses.sortedBy { it.totalTime }, key = { i, it -> "live-${it.line}-$i" }) { _, b ->
                    val line = lineOf[b.line] ?: b.line
                    val on = alertsHere.any { it.routeId == b.line }
                    GlassCard(Modifier.fillMaxWidth(), fill = GlassFill) {
                        Row(
                            Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LineBadge(line)
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.line_n, line), style = MaterialTheme.typography.titleMedium)
                                Text(
                                    stringResource(R.string.arriving),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            BigEta(b.totalTime.toInt())
                            BellButton(on) { dialogFor = b.line to line }
                        }
                    }
                }
            }
            item { SectionLabel(stringResource(R.string.timetable_caps), modifier = Modifier.padding(top = 10.dp)) }
            items(d.scheduled, key = { "sch-" + it.id }) { s ->
                val line = lineOf[s.id] ?: s.line
                ScheduleCard(s, line, todayService(s.id), alertOn = alertsHere.any { it.routeId == s.id }) { dialogFor = s.id to line }
            }
        }
    }
}

@Composable
private fun BellButton(on: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            if (on) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
            contentDescription = stringResource(if (on) R.string.alert_on else R.string.notify_me),
            tint = if (on) Mint else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AlertBanner(a: ArrivalAlert, eta: Int?, onCancel: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MintDim, RoundedCornerShape(18.dp))
            .border(1.dp, Mint.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Default.NotificationsActive, null, tint = Mint, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.alert_banner_title, a.line, a.thresholdSec / 60),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (eta == null) stringResource(R.string.alert_waiting) else stringResource(R.string.alert_now_away, etaText(eta)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onCancel) {
            Icon(Icons.Default.Close, stringResource(R.string.cancel_alert), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AlertDialogSheet(
    line: String,
    stopName: String,
    existing: ArrivalAlert?,
    onSet: (Int) -> Unit,
    onCancelAlert: () -> Unit,
    onDismiss: () -> Unit,
) {
    var mins by remember { mutableIntStateOf(existing?.thresholdSec?.div(60) ?: 5) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(28.dp), NavFill)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LineBadge(line)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.notify_me), style = MaterialTheme.typography.titleLarge)
                    Text(
                        place(stopName),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                stringResource(R.string.alert_when_line, line),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArrivalAlerts.THRESHOLDS_MIN.forEach { m ->
                    val sel = m == mins
                    Text(
                        stringResource(R.string.eta_min, m),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        color = if (sel) Ink else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) Mint else Color.White.copy(alpha = 0.06f))
                            .clickable { mins = m }
                            .padding(vertical = 12.dp),
                    )
                }
            }
            Text(
                stringResource(R.string.alert_footnote),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
            MintButton(
                stringResource(if (existing != null) R.string.alert_update else R.string.alert_set),
                Icons.Default.NotificationsActive,
                onClick = { onSet(mins) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (existing != null) {
                Text(
                    stringResource(R.string.cancel_alert),
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onCancelAlert)
                        .padding(vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ScheduleCard(s: StopSchedule, line: String, today: DayService?, alertOn: Boolean, onBell: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    // No departures on days the line doesn't run (holidays, seasonal days off); the full timetable stays available.
    val next = if (today?.runs == false) emptyList() else upcoming(s.scheduledTime, 4)
    val now = nowMinutes()
    GlassCard(Modifier.fillMaxWidth(), onClick = { open = !open }) {
        Column(Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LineBadge(line, glow = false)
                if (next.isEmpty()) {
                    Text(
                        serviceNote(today)?.takeIf { today?.runs == false } ?: stringResource(R.string.no_more_departures_today),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        next.forEachIndexed { idx, t -> TimeChip(t, highlight = idx == 0) }
                    }
                }
                BellButton(alertOn, onBell)
                Icon(
                    if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = stringResource(if (open) R.string.hide_timetable else R.string.show_timetable),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (today is DayService.ReligiousHoliday) {
                Text(
                    serviceNote(today).orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Gold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            AnimatedVisibility(visible = open) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 12.dp, end = 8.dp),
                ) {
                    s.scheduledTime.forEach { t -> TimeChip(t, dim = (hhmmToMin(t) ?: 0) < now) }
                }
            }
        }
    }
}

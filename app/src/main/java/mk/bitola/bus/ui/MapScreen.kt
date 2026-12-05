@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package mk.bitola.bus.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.RectF
import mk.bitola.bus.R
import mk.bitola.bus.i18n.AppLanguage
import mk.bitola.bus.domain.DayService
import mk.bitola.bus.domain.runs
import androidx.compose.material.icons.filled.Language
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Route
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import android.view.Gravity
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.animation.core.tween
import mk.bitola.bus.BuildConfig
import mk.bitola.bus.domain.freshLocation
import mk.bitola.bus.domain.hasLocationPermission
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import mk.bitola.bus.data.Stop
import mk.bitola.bus.data.StopDetails
import mk.bitola.bus.domain.LatLon
import mk.bitola.bus.domain.LineModel
import mk.bitola.bus.domain.distM
import mk.bitola.bus.domain.lastKnownLocation
import mk.bitola.bus.domain.upcoming
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor as mapLineColor
import org.maplibre.android.style.layers.PropertyFactory.lineBlur
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleBlur
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import kotlin.math.hypot
import kotlin.math.roundToInt

// Injected from local.properties at build time (see app/build.gradle.kts); not stored in the repo.
private val MAPTILER_KEY = BuildConfig.MAPTILER_KEY
private val STYLE_URL = "https://api.maptiler.com/maps/streets-v4-dark/style.json?key=$MAPTILER_KEY"
private val SAT_STYLE_URL = "https://api.maptiler.com/maps/hybrid-v4/style.json?key=$MAPTILER_KEY"
private const val EMPTY = """{"type":"FeatureCollection","features":[]}"""
private val BITOLA = LatLng(41.0297, 21.3347)
private const val STOP_POPUP_ZOOM = 15.5
private const val STOP_CENTER_MAX_DIST_M = 120.0
private const val STOP_CENTER_MAX_DP = 72f

private sealed interface StopPopupState {
    data object Loading : StopPopupState
    data class Loaded(val details: StopDetails) : StopPopupState
    data object Error : StopPopupState
}

@Composable
fun MapScreen(
    vm: AppViewModel,
    onOpenLine: (String) -> Unit,
    onOpenStop: (String) -> Unit = {},
    // The map stays composed under the other tabs (see App) so it never reloads; false while hidden.
    visible: Boolean = true,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val headerBottomPx = WindowInsets.statusBars.getTop(LocalDensity.current) + (68 * density).toInt()
    val buses by vm.liveBuses.collectAsStateWithLifecycle()
    val selected by vm.selectedLines.collectAsStateWithLifecycle()
    val models by vm.lineModels.collectAsStateWithLifecycle()
    val lineNumbers by vm.lineNumbers.collectAsStateWithLifecycle()
    val stops by vm.stops.collectAsStateWithLifecycle()
    val snap by vm.snapshot.collectAsStateWithLifecycle()
    val focusStopId by vm.focusStopId.collectAsStateWithLifecycle()
    val satellite by vm.satellite.collectAsStateWithLifecycle()
    val offline by vm.offline.collectAsStateWithLifecycle()

    var picked by remember { mutableStateOf<String?>(null) }
    var tappedStopId by remember { mutableStateOf<String?>(null) }
    var autoStopId by remember { mutableStateOf<String?>(null) }
    var dismissedStopId by remember { mutableStateOf<String?>(null) }
    var stopScreenPos by remember { mutableStateOf<Offset?>(null) }
    var mapSize by remember { mutableStateOf(IntSize.Zero) }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    val mapView = remember { MapView(ctx) }

    val pickedBus = buses.firstOrNull { it.routeId == picked }
    val activeStopId = if (pickedBus == null) (tappedStopId ?: autoStopId) else null
    val activeStop = remember(activeStopId, stops) { activeStopId?.let { id -> stops.firstOrNull { it.id == id } } }
    val lineOf = remember(snap.list) { snap.list.associate { it.id to it.line } }
    val todayService = rememberTodayService(vm)

    val latestStops by rememberUpdatedState(stops)
    val latestPickedBus by rememberUpdatedState(pickedBus)
    val latestMapSize by rememberUpdatedState(mapSize)

    fun updateStopFromCamera(m: MapLibreMap) {
        val cam = m.cameraPosition
        val zoom = cam.zoom
        val target = cam.target
        val curStops = latestStops
        val size = latestMapSize

        if (latestPickedBus == null && tappedStopId == null) {
            if (zoom < STOP_POPUP_ZOOM || target == null || curStops.isEmpty() || size.width == 0) {
                autoStopId = null
                if (zoom < STOP_POPUP_ZOOM) dismissedStopId = null
            } else {
                val centerLatLon = LatLon(target.latitude, target.longitude)
                val centerX = size.width / 2f
                val centerY = size.height / 2f
                val maxScreenPx = STOP_CENTER_MAX_DP * density

                var bestStop: Stop? = null
                var bestDistPx = Float.MAX_VALUE
                for (s in curStops) {
                    if (distM(centerLatLon, LatLon(s.lat, s.lon)) > STOP_CENTER_MAX_DIST_M) continue
                    val pt = m.projection.toScreenLocation(LatLng(s.lat, s.lon))
                    val distPx = hypot(pt.x - centerX, pt.y - centerY)
                    if (distPx <= maxScreenPx && distPx < bestDistPx) {
                        bestDistPx = distPx
                        bestStop = s
                    }
                }

                if (bestStop == null) {
                    autoStopId = null
                    dismissedStopId = null
                } else if (bestStop.id != dismissedStopId) {
                    autoStopId = bestStop.id
                    if (dismissedStopId != null && dismissedStopId != bestStop.id) {
                        dismissedStopId = null
                    }
                }
            }
        }

        val shownId = if (latestPickedBus == null) (tappedStopId ?: autoStopId) else null
        val shownStop = shownId?.let { id -> curStops.firstOrNull { it.id == id } }
        stopScreenPos = shownStop?.let {
            val pt = m.projection.toScreenLocation(LatLng(it.lat, it.lon))
            Offset(pt.x, pt.y)
        }
    }

    // --- MapView lifecycle ---
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        var destroyed = false
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> if (!destroyed) { destroyed = true; mapView.onDestroy() }
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            if (!destroyed) {
                destroyed = true
                mapView.onPause(); mapView.onStop(); mapView.onDestroy()
            }
        }
    }

    // --- Map + style setup ---
    LaunchedEffect(mapView) {
        mapView.getMapAsync { m ->
            map = m
            m.uiSettings.isLogoEnabled = false
            val initialStop = vm.focusStopId.value?.let { id -> latestStops.firstOrNull { it.id == id } }
            if (initialStop != null) {
                m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(initialStop.lat, initialStop.lon), 16.5))
            } else {
                m.moveCamera(CameraUpdateFactory.newLatLngZoom(BITOLA, 13.0))
            }
            m.addOnCameraMoveListener { updateStopFromCamera(m) }
            m.addOnCameraIdleListener { updateStopFromCamera(m) }
            m.addOnMapClickListener { ll ->
                val pt = m.projection.toScreenLocation(ll)
                val busHits = m.queryRenderedFeatures(pt, "buses-circle")
                if (busHits.isNotEmpty()) {
                    picked = busHits[0].getStringProperty("routeId")
                    tappedStopId = null
                    autoStopId = null
                    stopScreenPos = null
                    return@addOnMapClickListener true
                }

                val tapHalfPx = 20f * density
                val tapBox = RectF(pt.x - tapHalfPx, pt.y - tapHalfPx, pt.x + tapHalfPx, pt.y + tapHalfPx)
                val stopHits = m.queryRenderedFeatures(tapBox, "stops-layer", "all-stops-layer")
                val hitStop = stopHits
                    .mapNotNull { f -> f.getStringProperty("id")?.let { id -> latestStops.firstOrNull { it.id == id } } }
                    .minByOrNull { s -> distM(LatLon(ll.latitude, ll.longitude), LatLon(s.lat, s.lon)) }

                if (hitStop != null) {
                    picked = null
                    tappedStopId = hitStop.id
                    dismissedStopId = null
                    val sPt = m.projection.toScreenLocation(LatLng(hitStop.lat, hitStop.lon))
                    stopScreenPos = Offset(sPt.x, sPt.y)
                    true
                } else {
                    val hadSelection = picked != null || tappedStopId != null || autoStopId != null
                    if (autoStopId != null) dismissedStopId = autoStopId
                    picked = null
                    tappedStopId = null
                    autoStopId = null
                    stopScreenPos = null
                    hadSelection
                }
            }
        }
    }

    // Keep attribution + compass just under the floating header (the sheet covers the bottom).
    // Re-applied when the status bar inset becomes known.
    LaunchedEffect(map, headerBottomPx) {
        val m = map ?: return@LaunchedEffect
        val side = (14 * density).toInt()
        m.uiSettings.attributionGravity = Gravity.TOP or Gravity.START
        m.uiSettings.setAttributionMargins(side, headerBottomPx, 0, 0)
        m.uiSettings.compassGravity = Gravity.TOP or Gravity.END
        m.uiSettings.setCompassMargins(0, headerBottomPx, side, 0)
    }

    // Style (re)load: street <-> satellite. Layers are re-added each time.
    val latinLabels = isLatin()
    LaunchedEffect(map, satellite, latinLabels) {
        val m = map ?: return@LaunchedEffect
        val sat = satellite ?: return@LaunchedEffect
        styleReady = false
        val b = Style.Builder().fromUri(if (sat) SAT_STYLE_URL else STYLE_URL)
        m.setStyle(b) { style -> localizeLabels(style, latinLabels); setupLayers(style); styleReady = true }
    }

    // Focus requested stop when navigating from StopDetailScreen.
    LaunchedEffect(map, focusStopId, stops) {
        val m = map ?: return@LaunchedEffect
        val id = focusStopId ?: return@LaunchedEffect
        val stop = stops.firstOrNull { it.id == id } ?: return@LaunchedEffect
        picked = null
        dismissedStopId = null
        tappedStopId = stop.id
        m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(stop.lat, stop.lon), 16.5))
        val pt = m.projection.toScreenLocation(LatLng(stop.lat, stop.lon))
        stopScreenPos = Offset(pt.x, pt.y)
        vm.focusStopId.value = null
    }

    // --- Push data into the map ---
    val shown = remember(buses, selected) { if (selected.isEmpty()) buses else buses.filter { it.line in selected } }
    // GeoJSON strings are built on a background thread; only the hand-off to MapLibre runs on main.
    // Bus positions tick every second, so skip them while the map is hidden under another tab.
    LaunchedEffect(styleReady, shown, visible) {
        if (!styleReady || !visible) return@LaunchedEffect
        val json = withContext(Dispatchers.Default) { busesJson(shown) }
        map?.style?.getSourceAs<GeoJsonSource>("buses-src")?.setGeoJson(json)
    }
    LaunchedEffect(styleReady, selected, models) {
        if (!styleReady) return@LaunchedEffect
        val (routes, lineStops) = withContext(Dispatchers.Default) {
            val sel = models.values.filter { it.details.line in selected }
            routesJson(sel) to stopsJson(sel)
        }
        map?.style?.getSourceAs<GeoJsonSource>("routes-src")?.setGeoJson(routes)
        map?.style?.getSourceAs<GeoJsonSource>("stops-src")?.setGeoJson(lineStops)
    }
    LaunchedEffect(styleReady, stops) {
        if (!styleReady) return@LaunchedEffect
        val json = withContext(Dispatchers.Default) { allStopsJson(stops) }
        map?.style?.getSourceAs<GeoJsonSource>("all-stops-src")?.setGeoJson(json)
        map?.let { updateStopFromCamera(it) }
    }
    LaunchedEffect(styleReady, activeStop) {
        if (!styleReady) return@LaunchedEffect
        map?.style?.getSourceAs<GeoJsonSource>("picked-stop-src")?.setGeoJson(pickedStopJson(activeStop))
        val m = map ?: return@LaunchedEffect
        stopScreenPos = activeStop?.let {
            val pt = m.projection.toScreenLocation(LatLng(it.lat, it.lon))
            Offset(pt.x, pt.y)
        }
    }
    LaunchedEffect(map, mapSize, activeStop) {
        val m = map ?: return@LaunchedEffect
        val s = activeStop ?: return@LaunchedEffect
        if (mapSize.width > 0 && mapSize.height > 0) {
            val pt = m.projection.toScreenLocation(LatLng(s.lat, s.lon))
            stopScreenPos = Offset(pt.x, pt.y)
        }
    }

    // Fetch live + scheduled details for the focused stop while its popup is open.
    val stopPopupState by produceState<StopPopupState>(StopPopupState.Loading, activeStop?.id, visible) {
        if (!visible) return@produceState // keep the last result, just stop polling while hidden
        val id = activeStop?.id ?: return@produceState
        if ((value as? StopPopupState.Loaded)?.details?.id != id) value = StopPopupState.Loading
        delay(150)
        while (true) {
            val res = runCatching { vm.stopDetails(id) }
            if (res.isSuccess) {
                value = StopPopupState.Loaded(res.getOrThrow())
            } else if (value is StopPopupState.Loading) {
                value = StopPopupState.Error
            }
            delay(10_000)
        }
    }

    // --- Location ---
    val userLoc by vm.userLoc.collectAsStateWithLifecycle()
    var hasLocPerm by remember { mutableStateOf(hasLocationPermission(ctx)) }
    val scope = rememberCoroutineScope()
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) {
            hasLocPerm = true
            vm.userLoc.value = lastKnownLocation(ctx)
            enableLocation(ctx, map)
            scope.launch { freshLocation(ctx)?.let { vm.userLoc.value = it } }
        }
    }
    // Keep the "nearest stop" current while the map is on screen.
    LaunchedEffect(hasLocPerm, visible) {
        if (!hasLocPerm || !visible) return@LaunchedEffect
        while (true) {
            freshLocation(ctx)?.let { vm.userLoc.value = it }
            delay(30_000)
        }
    }

    var sheetExpanded by remember { mutableStateOf(false) }
    val isSat = satellite == true

    Box(Modifier.fillMaxSize().onSizeChanged { mapSize = it }) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

        // Hidden under another tab: swallow touches that fall through that screen's
        // non-interactive areas so they can't pan the map or open popups behind it.
        if (!visible) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    }
            )
        }

        // Map UI fades together with the tab, like the screen did before it stayed alive.
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(200)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize()) {

                // Dark scrim behind the status bar / header so they stay readable over the map.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(Brush.verticalGradient(listOf(Ink.copy(alpha = 0.8f), Color.Transparent)))
                )

                val pos = stopScreenPos
                if (activeStop != null && pos != null && pickedBus == null) {
                    val marginPx = 60f * density
                    val onScreen = pos.x >= -marginPx && pos.x <= mapSize.width + marginPx &&
                        pos.y >= -marginPx && pos.y <= mapSize.height + marginPx
                    if (onScreen) {
                        MapCalloutLayout(anchor = pos) {
                            StopPopup(
                                stop = activeStop,
                                state = stopPopupState,
                                lineOf = lineOf,
                                today = todayService,
                                onOpenStop = { onOpenStop(activeStop.id) },
                                onDismiss = {
                                    if (tappedStopId == activeStop.id) tappedStopId = null
                                    if (autoStopId == activeStop.id) {
                                        dismissedStopId = activeStop.id
                                        autoStopId = null
                                    }
                                    stopScreenPos = null
                                },
                            )
                        }
                    }
                }

                MapHeader(liveCount = buses.size, offline = offline, modifier = Modifier.align(Alignment.TopCenter))

                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = navClearance()),
                ) {
                    Column(
                        Modifier.align(Alignment.End).padding(end = 14.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassIconButton(Icons.Default.Layers, stringResource(R.string.satellite), onClick = { vm.toggleSatellite() }, active = isSat)
                        GlassIconButton(
                            Icons.Default.MyLocation,
                            stringResource(R.string.my_location),
                            onClick = {
                                permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                            },
                            tint = Mint,
                        )
                    }

                    AnimatedContent(
                        targetState = pickedBus?.routeId,
                        transitionSpec = {
                            (slideInVertically { it / 3 } + fadeIn()) togetherWith (slideOutVertically { it / 3 } + fadeOut())
                        },
                        label = "sheet",
                    ) { rid ->
                        val bus = rid?.let { id -> buses.firstOrNull { it.routeId == id } }
                        if (bus != null) {
                            BusSheet(bus, onClose = { picked = null }, onOpenLine = { onOpenLine(bus.routeId) })
                        } else {
                            LinesSheet(
                                lineNumbers = lineNumbers,
                                selected = selected,
                                buses = buses,
                                expanded = sheetExpanded,
                                onExpandedChange = { sheetExpanded = it },
                                onToggleLine = { vm.toggleLine(it) },
                                onClearLines = { vm.selectedLines.value = emptySet() },
                                nearest = {
                                    NearestStopCard(
                                        vm = vm,
                                        stops = stops,
                                        loc = userLoc,
                                        hasPermission = hasLocPerm,
                                        lineOf = lineOf,
                                        onRequestLocation = {
                                            permLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                        },
                                        onOpenStop = onOpenStop,
                                    )
                                },
                                onPickBus = { b ->
                                    picked = b.routeId
                                    sheetExpanded = false
                                    tappedStopId = null
                                    autoStopId = null
                                    stopScreenPos = null
                                    b.pos?.let { p -> map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(p.lat, p.lon), 15.0), 600) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapHeader(liveCount: Int, offline: Boolean, modifier: Modifier = Modifier) {
    val activity = LocalContext.current.findActivity()
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.glass(RoundedCornerShape(50), GlassFillStrong).padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(28.dp).background(Mint, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.DirectionsBus, null, tint = Ink, modifier = Modifier.size(16.dp))
            }
            Text(stringResource(R.string.brand), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Black)
        }
        // Language switch: shows the current language, tap for the other one.
        Row(
            Modifier
                .padding(start = 8.dp)
                .glass(RoundedCornerShape(50), GlassFillStrong)
                .clickable(enabled = activity != null) { activity?.let { AppLanguage.toggle(it) } }
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                Icons.Default.Language,
                contentDescription = stringResource(R.string.lang_switch_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Text(stringResource(R.string.lang_button), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f))
        Row(
            Modifier.glass(RoundedCornerShape(50), GlassFillStrong).padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (offline) {
                Box(Modifier.size(7.dp).background(MaterialTheme.colorScheme.error, CircleShape))
                Text(stringResource(R.string.offline_short), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            } else {
                PulseDot(if (liveCount > 0) Mint else MaterialTheme.colorScheme.outline)
                Text(
                    if (liveCount > 0) stringResource(R.string.live_count, liveCount) else stringResource(R.string.no_live),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun LinesSheet(
    lineNumbers: List<String>,
    selected: Set<String>,
    buses: List<LiveBus>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onToggleLine: (String) -> Unit,
    onClearLines: () -> Unit,
    onPickBus: (LiveBus) -> Unit,
    nearest: @Composable () -> Unit,
) {
    val latestExpanded by rememberUpdatedState(expanded)
    val sorted = remember(buses) { buses.sortedBy { it.secondsLeft } }
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .glass(RoundedCornerShape(28.dp), GlassFillStrong)
            .pointerInput(Unit) {
                var acc = 0f
                detectVerticalDragGestures(
                    onDragStart = { acc = 0f },
                    onDragEnd = {
                        if (acc < -40f && !latestExpanded) onExpandedChange(true)
                        else if (acc > 40f && latestExpanded) onExpandedChange(false)
                    },
                ) { _, dy -> acc += dy }
            }
            .animateContentSize()
            .padding(bottom = 14.dp),
    ) {
        // Drag handle
        Box(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onExpandedChange(!expanded) }
                .padding(top = 10.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(width = 38.dp, height = 4.dp)
                    .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(50))
            )
        }

        nearest()

        Box(
            Modifier
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.07f))
        )

        // Live header (tap to expand/collapse)
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onExpandedChange(!expanded) }
                .padding(horizontal = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.live_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        when (buses.size) {
                            0 -> stringResource(R.string.no_buses_now)
                            else -> pluralStringResource(R.plurals.buses_on_road, buses.size, buses.size)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                    contentDescription = stringResource(if (expanded) R.string.collapse else R.string.expand),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 12.dp),
        ) {
            item(key = "all") {
                FilterChip(label = stringResource(R.string.all_chip), color = Mint, selected = selected.isEmpty(), onClick = onClearLines)
            }
            items(lineNumbers, key = { it }) { n ->
                FilterChip(label = stringResource(R.string.line_n, n), color = lineColor(n), selected = n in selected, onClick = { onToggleLine(n) })
            }
        }

        if (expanded) {
            if (sorted.isEmpty()) {
                Text(
                    stringResource(R.string.empty_live_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    Modifier.heightIn(max = 300.dp).padding(top = 12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(sorted, key = { i, b -> "${b.routeId}-$i" }) { _, b ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .clickable { onPickBus(b) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            LineBadge(b.line)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    place(b.description.titleCase()),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "→ ${place(b.nextStopName)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BigEta(b.secondsLeft)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterChip(label: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(if (selected) color else Color.White.copy(alpha = 0.06f), shape)
            .border(1.dp, if (selected) color else Color.White.copy(alpha = 0.10f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(8.dp).background(if (selected) Ink else color, CircleShape))
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Ink else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun BusSheet(bus: LiveBus, onClose: () -> Unit, onOpenLine: () -> Unit) {
    val accent = lineColor(bus.line)
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .shadow(24.dp, RoundedCornerShape(28.dp), ambientColor = accent, spotColor = accent)
            .glass(RoundedCornerShape(28.dp), GlassFillStrong)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), Color.Transparent)))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LineBadge(bus.line)
            Column(Modifier.weight(1f)) {
                Text(
                    place(bus.description.titleCase()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                LivePill(modifier = Modifier.padding(top = 6.dp))
            }
            GlassIconButton(Icons.Default.Close, stringResource(R.string.close), onClick = onClose, size = 36.dp)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                SectionLabel(stringResource(R.string.next_stop_caps))
                Text(
                    place(bus.nextStopName),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            BigEta(bus.secondsLeft, color = accent)
        }
        MintButton(stringResource(R.string.line_details), Icons.Default.Route, onClick = onOpenLine, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun MapCalloutLayout(
    anchor: Offset,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.getTop(density)
    val edgePadPx = with(density) { 12.dp.roundToPx() }
    val topMarginPx = statusTopPx + with(density) { 64.dp.roundToPx() }
    val gapPx = with(density) { 14.dp.roundToPx() }

    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val placeable = measurables.first().measure(childConstraints)
        layout(constraints.maxWidth, constraints.maxHeight) {
            val maxX = (constraints.maxWidth - placeable.width - edgePadPx).coerceAtLeast(edgePadPx)
            val x = (anchor.x - placeable.width / 2f).roundToInt().coerceIn(edgePadPx, maxX)
            val aboveY = (anchor.y - placeable.height - gapPx).roundToInt()
            val maxY = (constraints.maxHeight - placeable.height - edgePadPx).coerceAtLeast(edgePadPx)
            val y = if (aboveY >= topMarginPx) aboveY else (anchor.y + gapPx).roundToInt().coerceIn(edgePadPx, maxY)
            placeable.placeRelative(x, y)
        }
    }
}

/** One line's departures at a stop: live ETA (if a bus is on its way) and next scheduled times. */
data class StopPopupLine(
    val key: String,
    val line: String,
    val liveSeconds: Int?,
    val nextTimes: List<String>,
    /** How the route runs today (holiday / season); null when the hours aren't known yet. */
    val today: DayService? = null,
)

/** Merges a stop's timetable with its live arrivals, one row per route-direction. Unsorted. */
fun departureRows(
    details: StopDetails,
    lineOf: Map<String, String>,
    /** Today's service per route id (holidays, seasons); scheduled times are hidden when it doesn't run. */
    today: (String) -> DayService? = { null },
): List<StopPopupLine> {
    val liveByRoute = details.activeBuses.groupBy { it.line }
        .mapValues { (_, list) -> list.minOf { it.totalTime }.toInt() }
    val schIds = details.scheduled.map { it.id }.toSet()
    val fromSch = details.scheduled.map { s ->
        val service = today(s.id)
        StopPopupLine(
            key = "sch-${s.id}",
            line = lineOf[s.id] ?: s.line,
            liveSeconds = liveByRoute[s.id],
            nextTimes = if (service?.runs == false) emptyList() else upcoming(s.scheduledTime, 3),
            today = service,
        )
    }
    val extraLive = details.activeBuses
        .filter { it.line !in schIds }
        .groupBy { it.line }
        .map { (route, list) ->
            StopPopupLine(
                key = "live-$route",
                line = lineOf[route] ?: route,
                liveSeconds = list.minOf { it.totalTime }.toInt(),
                nextTimes = emptyList(),
            )
        }
    return fromSch + extraLive
}

@Composable
private fun StopPopup(
    stop: Stop,
    state: StopPopupState,
    lineOf: Map<String, String>,
    today: (String) -> DayService?,
    onOpenStop: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier
            .widthIn(min = 208.dp, max = 280.dp)
            .shadow(20.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black, spotColor = Color.Black)
            .glass(RoundedCornerShape(20.dp), GlassFillStrong),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.weight(1f).clickable(onClick = onOpenStop),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            place(stop.name),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (stop.direction.isNotBlank()) {
                            Text(
                                place(stop.direction),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.stop_details),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Box(
                    modifier = Modifier.size(24.dp).clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            when (state) {
                StopPopupState.Loading -> {
                    val badges = remember(stop) { stop.lines.map { it.line }.distinct().sortedBy { it.toIntOrNull() ?: 999 } }
                    if (badges.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 8.dp),
                        ) {
                            badges.forEach { LineBadge(it, compact = true) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.loading_timetable), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                StopPopupState.Error -> {
                    val badges = remember(stop) { stop.lines.map { it.line }.distinct().sortedBy { it.toIntOrNull() ?: 999 } }
                    if (badges.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 6.dp),
                        ) {
                            badges.forEach { LineBadge(it, compact = true) }
                        }
                    }
                    Text(stringResource(R.string.server_offline), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }

                is StopPopupState.Loaded -> {
                    val details = state.details
                    val rows = remember(details, lineOf, today) {
                        departureRows(details, lineOf, today).sortedBy { it.line.toIntOrNull() ?: 999 }
                    }

                    if (rows.isEmpty()) {
                        val badges = remember(stop) { stop.lines.map { it.line }.distinct().sortedBy { it.toIntOrNull() ?: 999 } }
                        if (badges.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(bottom = 6.dp),
                            ) {
                                badges.forEach { LineBadge(it, compact = true) }
                            }
                        }
                        Text(stringResource(R.string.no_timetable), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Column(
                            modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            rows.forEach { row ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    LineBadge(row.line, compact = true)
                                    Column(Modifier.weight(1f)) {
                                        if (row.liveSeconds != null) {
                                            Text(
                                                stringResource(R.string.eta_in, etaText(row.liveSeconds)),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        if (row.nextTimes.isNotEmpty()) {
                                            Text(
                                                row.nextTimes.joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        } else if (row.liveSeconds == null) {
                                            Text(
                                                serviceNote(row.today) ?: stringResource(R.string.no_more_today_short),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun setupLayers(style: Style) {
    style.addSource(GeoJsonSource("routes-src", EMPTY))
    style.addSource(GeoJsonSource("all-stops-src", EMPTY))
    style.addSource(GeoJsonSource("stops-src", EMPTY))
    style.addSource(GeoJsonSource("picked-stop-src", EMPTY))
    style.addSource(GeoJsonSource("buses-src", EMPTY))
    val color = Expression.toColor(Expression.get("color"))
    val ink = "#07090D"
    val mint = "#4AF0C0"

    // Routes: soft wide glow under a crisp line.
    style.addLayer(
        LineLayer("routes-glow", "routes-src").withProperties(
            mapLineColor(color), lineWidth(14f), lineOpacity(0.22f), lineBlur(6f),
            lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
        )
    )
    style.addLayer(
        LineLayer("routes-layer", "routes-src").withProperties(
            mapLineColor(color), lineWidth(4.5f), lineOpacity(1f),
            lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND),
        )
    )
    style.addLayer(
        CircleLayer("all-stops-layer", "all-stops-src").withProperties(
            circleRadius(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(11, 2.5f),
                    Expression.stop(13, 3.5f),
                    Expression.stop(15, 5.5f),
                )
            ),
            circleColor(ink),
            circleStrokeColor(mint),
            circleStrokeOpacity(0.85f),
            circleStrokeWidth(
                Expression.interpolate(
                    Expression.linear(),
                    Expression.zoom(),
                    Expression.stop(11, 1.2f),
                    Expression.stop(13, 1.6f),
                    Expression.stop(15, 2.2f),
                )
            ),
        )
    )
    style.addLayer(
        CircleLayer("stops-layer", "stops-src").withProperties(
            circleRadius(5.5f), circleColor(ink), circleStrokeColor(color), circleStrokeWidth(2.5f),
        )
    )
    style.addLayer(
        CircleLayer("picked-stop-halo", "picked-stop-src").withProperties(
            circleRadius(20f), circleColor(mint), circleOpacity(0.22f), circleBlur(0.5f),
        )
    )
    style.addLayer(
        CircleLayer("picked-stop-layer", "picked-stop-src").withProperties(
            circleRadius(8.5f), circleColor(mint), circleStrokeColor(ink), circleStrokeWidth(3f),
        )
    )
    style.addLayer(
        CircleLayer("buses-halo", "buses-src").withProperties(
            circleRadius(26f), circleColor(color), circleOpacity(0.3f), circleBlur(0.7f),
        )
    )
    style.addLayer(
        CircleLayer("buses-circle", "buses-src").withProperties(
            circleRadius(14f), circleColor(color), circleStrokeColor(ink), circleStrokeWidth(3f),
        )
    )
    style.addLayer(
        SymbolLayer("buses-label", "buses-src").withProperties(
            textField(Expression.get("label")), textColor(ink), textSize(12.5f),
            textFont(arrayOf("Noto Sans Bold")), textAllowOverlap(true), textIgnorePlacement(true),
        )
    )
}

@SuppressLint("MissingPermission")
private fun enableLocation(ctx: Context, map: MapLibreMap?) {
    val style = map?.style ?: return
    val lc = map.locationComponent
    if (!lc.isLocationComponentActivated) {
        lc.activateLocationComponent(LocationComponentActivationOptions.builder(ctx, style).build())
    }
    lc.isLocationComponentEnabled = true
    lc.cameraMode = CameraMode.TRACKING
}

// ---------- GeoJSON builders ----------

private fun feature(lat: Double, lon: Double, props: JsonObject): JsonObject = buildJsonObject {
    put("type", "Feature")
    putJsonObject("geometry") {
        put("type", "Point")
        putJsonArray("coordinates") { add(lon); add(lat) }
    }
    put("properties", props)
}

private fun collection(features: List<JsonObject>): String = buildJsonObject {
    put("type", "FeatureCollection")
    putJsonArray("features") { features.forEach { add(it) } }
}.toString()

private fun busesJson(list: List<LiveBus>): String = collection(
    list.mapNotNull { b ->
        val p = b.pos ?: return@mapNotNull null
        feature(p.lat, p.lon, buildJsonObject {
            put("routeId", b.routeId); put("label", b.line); put("color", lineColorHex(b.line))
        })
    }
)

private fun stopsJson(models: List<LineModel>): String {
    val seen = HashSet<String>()
    val feats = ArrayList<JsonObject>()
    for (m in models) for (s in m.ordered) {
        if (!seen.add(s.id)) continue
        feats += feature(s.lat, s.lon, buildJsonObject {
            put("id", s.id); put("name", s.name); put("color", lineColorHex(m.details.line))
        })
    }
    return collection(feats)
}

private fun allStopsJson(stops: List<Stop>): String = collection(
    stops.map { s ->
        feature(s.lat, s.lon, buildJsonObject {
            put("id", s.id); put("name", s.name)
        })
    }
)

private fun pickedStopJson(stop: Stop?): String =
    if (stop == null) EMPTY else collection(listOf(feature(stop.lat, stop.lon, buildJsonObject { put("id", stop.id) })))

private fun routesJson(models: List<LineModel>): String = buildJsonObject {
    put("type", "FeatureCollection")
    putJsonArray("features") {
        for (m in models) {
            if (m.route.pts.isEmpty()) continue
            add(buildJsonObject {
                put("type", "Feature")
                putJsonObject("geometry") {
                    put("type", "LineString")
                    putJsonArray("coordinates") {
                        for (p in m.route.pts) add(buildJsonArrayOf(p))
                    }
                }
                putJsonObject("properties") { put("color", lineColorHex(m.details.line)) }
            })
        }
    }
}.toString()

private fun buildJsonArrayOf(p: LatLon) = kotlinx.serialization.json.buildJsonArray { add(p.lon); add(p.lat) }

/**
 * Map labels in the app's language. The MapTiler styles mostly show the local (Cyrillic) `name`,
 * plus `name:en` for a few places. English: prefer English, then the tiles' Latin form, then local.
 * Macedonian: prefer the Macedonian name ("Битола" instead of "Bitola"). Road numbers (`ref`)
 * and anything not label-by-name is left alone.
 */
private fun localizeLabels(style: Style, latin: Boolean) {
    val expr = if (latin) {
        Expression.coalesce(Expression.get("name:en"), Expression.get("name:latin"), Expression.get("name"))
    } else {
        Expression.coalesce(Expression.get("name:mk"), Expression.get("name"))
    }
    for (layer in style.layers) {
        if (layer !is SymbolLayer) continue
        val current = layer.textField
        val text = (current.expression?.toString() ?: current.value?.toString()).orEmpty()
        if ("name" !in text || "ref" in text) continue
        layer.setProperties(textField(expr))
    }
}

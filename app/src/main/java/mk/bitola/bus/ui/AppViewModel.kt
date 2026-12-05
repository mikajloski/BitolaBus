package mk.bitola.bus.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import mk.bitola.bus.data.ActiveBus
import mk.bitola.bus.data.OperatingHours
import mk.bitola.bus.data.Repository
import mk.bitola.bus.data.Stop
import mk.bitola.bus.data.StopDetails
import mk.bitola.bus.domain.LatLon
import mk.bitola.bus.domain.LineModel
import mk.bitola.bus.domain.Route
import java.util.concurrent.ConcurrentHashMap

data class Snapshot(val list: List<ActiveBus>, val at: Long)

data class LiveBus(
    val routeId: String,
    val line: String,
    val description: String,
    val nextStopId: String,
    val nextStopName: String,
    val secondsLeft: Int,
    val pos: LatLon?,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repository(app)

    val snapshot = MutableStateFlow(Snapshot(emptyList(), 0L))
    val stops = MutableStateFlow<List<Stop>>(emptyList())
    val selectedLines = MutableStateFlow<Set<String>>(emptySet())
    val lineModels = MutableStateFlow<Map<String, LineModel>>(emptyMap())
    /** True while the last live poll failed (UI shows a localized "offline" badge). */
    val offline = MutableStateFlow(false)
    val userLoc = MutableStateFlow<LatLon?>(null)
    val focusStopId = MutableStateFlow<String?>(null)
    val favorites = repo.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
    val satellite = repo.satellite.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Operating hours (weekly, seasonal, holidays) per route id; filled in once the route list is known. */
    val hours = MutableStateFlow<Map<String, OperatingHours>>(emptyMap())
    private val hoursLoading = ConcurrentHashMap.newKeySet<String>()

    val lineNumbers: StateFlow<List<String>> = snapshot
        .map { s -> s.list.map { it.line }.distinct().sortedBy { it.toIntOrNull() ?: 999 } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val ticker = flow { while (true) { emit(Unit); delay(1000) } }

    /** Re-computed every second: counts timeToNextStop down locally between server polls. */
    val liveBuses: StateFlow<List<LiveBus>> = combine(snapshot, lineModels, ticker) { snap, models, _ ->
        val elapsed = (SystemClock.elapsedRealtime() - snap.at) / 1000.0
        snap.list.filter { it.isLive }.map { b ->
            val left = (b.timeToNextStop!! - elapsed).coerceAtLeast(0.0)
            val nextId = b.nextStop!!.id!!
            LiveBus(b.id, b.line, b.description, nextId, b.nextStop.name.orEmpty(), left.toInt(), models[b.id]?.position(nextId, left))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val loading = ConcurrentHashMap.newKeySet<String>()

    init {
        // Stops are static: fetch them right away, in parallel with the first live poll
        // (they used to wait for activeBuses to finish first). Retries until it works.
        viewModelScope.launch {
            while (stops.value.isEmpty()) {
                try {
                    stops.value = repo.stops()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    delay(5_000)
                }
            }
        }
    }

    suspend fun refreshBuses() {
        try {
            val list = repo.activeBuses()
            snapshot.value = Snapshot(list, SystemClock.elapsedRealtime())
            offline.value = false
            val sel = selectedLines.value
            list.filter { it.isLive || it.line in sel }.forEach { ensureLine(it.id) }
            list.map { it.id }.distinct().forEach { ensureHours(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            offline.value = true
        }
    }

    fun ensureLine(routeId: String) {
        if (lineModels.value.containsKey(routeId) || !loading.add(routeId)) return
        viewModelScope.launch {
            try {
                val (d, r) = coroutineScope {
                    val d = async { repo.lineDetails(routeId) }
                    val r = async { repo.route(routeId) }
                    d.await() to r.await()
                }
                // Ordering stops + snapping them onto the route polyline is CPU work: keep it off the UI thread.
                val model = withContext(Dispatchers.Default) { LineModel(d, Route(r)) }
                lineModels.update { it + (routeId to model) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                loading.remove(routeId)
            }
        }
    }

    private fun ensureHours(routeId: String) {
        if (hours.value.containsKey(routeId) || !hoursLoading.add(routeId)) return
        viewModelScope.launch {
            try {
                repo.operatingHours(routeId).let { h -> hours.update { it + (routeId to h) } }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            } finally {
                hoursLoading.remove(routeId)
            }
        }
    }

    fun toggleLine(line: String) {
        selectedLines.update { if (line in it) it - line else it + line }
        snapshot.value.list.filter { it.line == line }.forEach { ensureLine(it.id) }
    }

    fun selectOnly(line: String) {
        selectedLines.value = setOf(line)
        snapshot.value.list.filter { it.line == line }.forEach { ensureLine(it.id) }
    }

    fun focusStopOnMap(stopId: String) {
        focusStopId.value = stopId
    }

    fun toggleFav(stopId: String) { viewModelScope.launch { repo.toggleFav(stopId) } }
    fun toggleSatellite() { viewModelScope.launch { repo.toggleSatellite() } }

    suspend fun stopDetails(id: String): StopDetails = repo.stopDetails(id)
    suspend fun operatingHours(id: String): OperatingHours = repo.operatingHours(id)
}

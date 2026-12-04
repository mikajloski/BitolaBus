package mk.bitola.bus.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mk.bitola.bus.domain.LatLon
import java.util.concurrent.ConcurrentHashMap

private val Context.prefs by preferencesDataStore("bitolabus")

/** In-memory cache for static data + favourites. Live data (activeBuses, stopDetails) is never cached here. */
class Repository(private val ctx: Context) {
    private val favKey = stringSetPreferencesKey("fav_stops")
    private val satKey = booleanPreferencesKey("satellite_map")
    val favorites: Flow<Set<String>> = ctx.prefs.data.map { it[favKey] ?: emptySet() }
    val satellite: Flow<Boolean> = ctx.prefs.data.map { it[satKey] ?: false }

    suspend fun toggleFav(stopId: String) {
        ctx.prefs.edit {
            val s = (it[favKey] ?: emptySet()).toMutableSet()
            if (!s.add(stopId)) s.remove(stopId)
            it[favKey] = s
        }
    }

    suspend fun toggleSatellite() {
        ctx.prefs.edit { it[satKey] = !(it[satKey] ?: false) }
    }

    private var stopsCache: List<Stop>? = null
    private val lineCache = ConcurrentHashMap<String, LineDetails>()
    private val routeCache = ConcurrentHashMap<String, List<LatLon>>()

    suspend fun activeBuses() = Api.activeBuses()
    suspend fun stopDetails(id: String) = Api.stopDetails(id)
    suspend fun operatingHours(id: String) = Api.operatingHours(id)

    suspend fun stops(): List<Stop> = stopsCache ?: Api.stops().also { stopsCache = it }
    suspend fun lineDetails(id: String): LineDetails = lineCache[id] ?: Api.lineDetails(id).also { lineCache[id] = it }
    suspend fun route(id: String): List<LatLon> = routeCache[id] ?: Api.route(id).also { routeCache[id] = it }
}

package mk.bitola.bus.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mk.bitola.bus.domain.LatLon
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * Thin client for the (unofficial) backend used by bitolacitybus.mk.
 * If they change anything, this is the only file that should need fixing.
 */
object Api {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }
    private var client: OkHttpClient? = null

    @Synchronized
    fun init(ctx: Context) {
        if (client != null) return
        client = OkHttpClient.Builder()
            .cache(Cache(File(ctx.cacheDir, "http"), 10L * 1024 * 1024)) // server sends ETags -> cheap 304s
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("Origin", "https://bitolacitybus.mk")
                        .header("User-Agent", "BitolaBus/0.1 (unofficial)")
                        .build()
                )
            }
            .build()
    }

    private fun host(service: String) = "https://$service-hx67ea5zua-ew.a.run.app"

    /** Blocking GET; only call from [Dispatchers.IO]. */
    private fun fetch(url: String): String {
        val req = Request.Builder().url(url).build()
        return client!!.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            r.body!!.string()
        }
    }

    /** Download *and* decode off the main thread (decoding used to run on the caller's thread, i.e. UI). */
    private suspend fun <T> load(url: String, decode: (String) -> T): T =
        withContext(Dispatchers.IO) { decode(fetch(url)) }

    suspend fun activeBuses(): List<ActiveBus> =
        load("${host("activebuses")}/activeBuses") { json.decodeFromString(ListSerializer(ActiveBus.serializer()), it) }

    suspend fun stops(): List<Stop> =
        load("${host("getstops")}/search?") { json.decodeFromString(ListSerializer(Stop.serializer()), it) }

    suspend fun lineDetails(routeId: String): LineDetails =
        load("${host("linedetails")}/lineDetails?lineParam=$routeId") { json.decodeFromString(LineDetails.serializer(), it) }

    suspend fun stopDetails(stopId: String): StopDetails =
        load("${host("getstopdetails")}/stop?stopId=$stopId") {
            json.decodeFromString(ListSerializer(StopDetails.serializer()), it).first()
        }

    suspend fun operatingHours(routeId: String): OperatingHours =
        load("${host("getoperatinghours")}/bus/$routeId") { json.decodeFromString(OperatingHours.serializer(), it) }

    /** GeoJSON FeatureCollection of LineStrings -> flat list of points (some routes have 2 segments). */
    suspend fun route(routeId: String): List<LatLon> = load("${host("getroute")}/getRoute?busId=$routeId") { body ->
        val root = json.parseToJsonElement(body).jsonObject
        val out = ArrayList<LatLon>()
        for (f in root["features"]?.jsonArray.orEmpty()) {
            val g = f.jsonObject["geometry"]?.jsonObject ?: continue
            if (g["type"]?.jsonPrimitive?.content != "LineString") continue
            for (c in g["coordinates"]!!.jsonArray) {
                val a = c.jsonArray
                out += LatLon(a[1].jsonPrimitive.double, a[0].jsonPrimitive.double) // GeoJSON is [lon, lat]
            }
        }
        out
    }
}

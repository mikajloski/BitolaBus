package mk.bitola.bus.domain

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import mk.bitola.bus.data.LineDetails
import mk.bitola.bus.data.LineStop
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max

data class LatLon(val lat: Double, val lon: Double)

/** Fast flat-earth distance in metres, fine at city scale. */
fun distM(a: LatLon, b: LatLon): Double {
    val dy = (a.lat - b.lat) * 110_540.0
    val dx = (a.lon - b.lon) * 111_320.0 * cos(Math.toRadians((a.lat + b.lat) / 2))
    return hypot(dx, dy)
}

class Route(val pts: List<LatLon>) {
    /** cumulative distance (m) at every vertex */
    val cum = DoubleArray(pts.size).also { for (i in 1 until pts.size) it[i] = it[i - 1] + distM(pts[i - 1], pts[i]) }
    val total: Double get() = cum.lastOrNull() ?: 0.0

    /** Nearest vertex to [p] looking only forward from [fromIdx], up to [maxDist] metres along the route. */
    fun nearestFrom(p: LatLon, fromIdx: Int, maxDist: Double): Int {
        var best = fromIdx
        var bd = Double.MAX_VALUE
        var i = fromIdx
        while (i < pts.size && cum[i] - cum[fromIdx] <= maxDist) {
            val d = distM(p, pts[i])
            if (d < bd) { bd = d; best = i }
            i++
        }
        return best
    }

    fun pointAt(dist: Double): LatLon {
        if (pts.size < 2) return pts.first()
        val t = dist.coerceIn(0.0, total)
        var lo = 0
        var hi = pts.size - 1
        while (lo < hi - 1) {
            val mid = (lo + hi) / 2
            if (cum[mid] <= t) lo = mid else hi = mid
        }
        val seg = cum[lo + 1] - cum[lo]
        val f = if (seg <= 0.0) 0.0 else (t - cum[lo]) / seg
        return LatLon(
            pts[lo].lat + (pts[lo + 1].lat - pts[lo].lat) * f,
            pts[lo].lon + (pts[lo + 1].lon - pts[lo].lon) * f,
        )
    }
}

/**
 * The API gives no GPS, only "next stop + seconds to it". We estimate the position by:
 * ordering stops via the nextStop chain, snapping each stop onto the route polyline,
 * then placing the bus between previous and next stop by (1 - secondsLeft / segmentDuration).
 */
class LineModel(val details: LineDetails, val route: Route) {
    val ordered: List<LineStop>
    private val stopIdx: IntArray

    init {
        val byId = details.stops.associateBy { it.id }
        val start = details.stops.firstOrNull { it.isFirstStop } ?: details.stops.firstOrNull()
        val chain = ArrayList<LineStop>()
        val seen = HashSet<String>()
        var cur = start
        while (cur != null && seen.add(cur.id)) {
            chain += cur
            cur = cur.nextStop?.let { byId[it] }
        }
        ordered = chain

        stopIdx = IntArray(ordered.size)
        if (route.pts.isNotEmpty()) {
            var prev = 0
            for (i in 1 until ordered.size) {
                val a = LatLon(ordered[i - 1].lat, ordered[i - 1].lon)
                val b = LatLon(ordered[i].lat, ordered[i].lon)
                val maxD = max(2000.0, distM(a, b) * 4)
                prev = route.nearestFrom(b, prev, maxD)
                stopIdx[i] = prev
            }
        }
    }

    fun position(nextStopId: String, secondsLeft: Double): LatLon? {
        if (route.pts.isEmpty() || ordered.size < 2) return null
        val k = ordered.indexOfFirst { it.id == nextStopId }
        if (k < 0) return null
        val n = ordered.size
        val p = (k - 1 + n) % n
        val segSeconds = (ordered[p].estimatedTimeToNextStop ?: 60).coerceAtLeast(1)
        val f = (1.0 - secondsLeft / segSeconds).coerceIn(0.0, 1.0)
        val dPrev = route.cum[stopIdx[p]]
        var dNext = if (k == 0) route.total else route.cum[stopIdx[k]]
        if (dNext < dPrev) dNext = dPrev
        return route.pointAt(dPrev + f * (dNext - dPrev))
    }
}

fun hhmmToMin(s: String): Int? {
    val p = s.split(":")
    if (p.size < 2) return null
    return (p[0].toIntOrNull() ?: return null) * 60 + (p[1].toIntOrNull() ?: return null)
}

fun nowMinutes(): Int = Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }

fun upcoming(times: List<String>, n: Int): List<String> {
    val now = nowMinutes()
    return times.filter { (hhmmToMin(it) ?: -1) >= now }.take(n)
}

@SuppressLint("MissingPermission")
fun lastKnownLocation(ctx: Context): LatLon? {
    val ok = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
    if (!ok) return null
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val best = lm.getProviders(true).mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time } ?: return null
    return LatLon(best.latitude, best.longitude)
}

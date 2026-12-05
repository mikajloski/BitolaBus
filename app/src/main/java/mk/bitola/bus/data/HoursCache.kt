package mk.bitola.bus.data

import java.util.concurrent.ConcurrentHashMap

/**
 * Operating hours (weekly + seasonal + holidays) per route, cached in memory for 12 h.
 * Shared by the app and the home-screen widget, so a widget refresh doesn't refetch every line.
 */
object HoursCache {
    private const val TTL_MS = 12 * 60 * 60 * 1000L
    private val cache = ConcurrentHashMap<String, Pair<Long, OperatingHours>>()

    fun peek(routeId: String): OperatingHours? =
        cache[routeId]?.takeIf { System.currentTimeMillis() - it.first < TTL_MS }?.second

    /** Cached value, or fetched now. Throws on network error when nothing is cached. */
    suspend fun get(routeId: String): OperatingHours =
        peek(routeId) ?: Api.operatingHours(routeId).also { cache[routeId] = System.currentTimeMillis() to it }

    /** Like [get] but never throws: falls back to a stale copy, then null. */
    suspend fun getOrNull(routeId: String): OperatingHours? =
        runCatching { get(routeId) }.getOrElse { cache[routeId]?.second }
}

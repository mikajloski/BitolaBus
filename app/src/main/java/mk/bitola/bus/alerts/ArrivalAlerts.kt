package mk.bitola.bus.alerts

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** "Tell me when [line] is [thresholdSec] away from [stopName]." */
data class ArrivalAlert(
    val stopId: String,
    val stopName: String,
    val routeId: String,
    val line: String,
    val thresholdSec: Int,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val key: String get() = "$stopId|$routeId"
}

/**
 * In-process store of active alerts, shared by the UI and [ArrivalAlertService].
 * Alerts live only as long as the process (the service keeps it alive while any exist).
 */
object ArrivalAlerts {
    const val MAX_AGE_MS = 90 * 60 * 1000L
    val THRESHOLDS_MIN = listOf(2, 5, 10)

    private val _active = MutableStateFlow<List<ArrivalAlert>>(emptyList())
    val active: StateFlow<List<ArrivalAlert>> = _active

    /** Latest live ETA (seconds) per alert key; null = no bus on the way yet. */
    private val _etas = MutableStateFlow<Map<String, Int?>>(emptyMap())
    val etas: StateFlow<Map<String, Int?>> = _etas

    fun set(ctx: Context, alert: ArrivalAlert) {
        _active.update { list -> list.filterNot { it.key == alert.key } + alert }
        ContextCompat.startForegroundService(ctx, Intent(ctx, ArrivalAlertService::class.java))
    }

    fun cancel(ctx: Context, key: String) {
        remove(key)
        if (_active.value.isEmpty()) {
            ctx.startService(Intent(ctx, ArrivalAlertService::class.java).setAction(ArrivalAlertService.ACTION_STOP))
        }
    }

    internal fun remove(key: String) {
        _active.update { list -> list.filterNot { it.key == key } }
        _etas.update { it - key }
    }

    internal fun clear() {
        _active.value = emptyList()
        _etas.value = emptyMap()
    }

    internal fun setEta(key: String, sec: Int?) {
        _etas.update { it + (key to sec) }
    }
}

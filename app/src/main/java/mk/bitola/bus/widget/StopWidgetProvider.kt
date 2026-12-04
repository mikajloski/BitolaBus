package mk.bitola.bus.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import mk.bitola.bus.MainActivity
import mk.bitola.bus.R
import mk.bitola.bus.data.Api
import mk.bitola.bus.data.StopDetails
import mk.bitola.bus.domain.hhmmToMin
import mk.bitola.bus.ui.StopPopupLine
import mk.bitola.bus.ui.departureRows
import mk.bitola.bus.ui.lineColorInt
import mk.bitola.bus.ui.soonestFirst
import java.util.Calendar

/**
 * Home-screen widget: one chosen stop + its next three departures.
 *
 * Times are shown as clock times ("14:20", live as "≈14:17") so they stay correct between
 * refreshes. It refreshes shortly after the next shown departure (inexact alarm, no special
 * permission), every 30 min via updatePeriodMillis, and on the refresh button.
 */
class StopWidgetProvider : AppWidgetProvider() {

    companion object {
        private const val ACTION_REFRESH = "mk.bitola.bus.widget.REFRESH"
        private const val ROWS = 3
        private const val FETCH_TIMEOUT_MS = 8_000L
        private const val MIN_NEXT_MS = 2 * 60_000L
        private const val MAX_NEXT_MS = 30 * 60_000L

        private val rowIds = intArrayOf(R.id.row0, R.id.row1, R.id.row2)
        private val badgeBgIds = intArrayOf(R.id.badge_bg0, R.id.badge_bg1, R.id.badge_bg2)
        private val badgeTxtIds = intArrayOf(R.id.badge_txt0, R.id.badge_txt1, R.id.badge_txt2)
        private val timeIds = intArrayOf(R.id.time0, R.id.time1, R.id.time2)
        private val subIds = intArrayOf(R.id.sub0, R.id.sub1, R.id.sub2)
        private val liveIds = intArrayOf(R.id.live0, R.id.live1, R.id.live2)

        /** Called by the config screen after a stop is picked. */
        fun refresh(ctx: Context, widgetId: Int) {
            ctx.sendBroadcast(refreshIntent(ctx, widgetId))
        }

        private fun refreshIntent(ctx: Context, widgetId: Int) =
            Intent(ctx, StopWidgetProvider::class.java)
                .setAction(ACTION_REFRESH)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)

        private fun refreshPending(ctx: Context, widgetId: Int): PendingIntent = PendingIntent.getBroadcast(
            ctx, widgetId, refreshIntent(ctx, widgetId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        update(ctx, ids)
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == ACTION_REFRESH) {
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                // Instant feedback while the request runs.
                AppWidgetManager.getInstance(ctx).partiallyUpdateAppWidget(
                    id, RemoteViews(ctx.packageName, R.layout.widget_stop).apply {
                        setTextViewText(R.id.subtitle, "Се ажурира…")
                    },
                )
                update(ctx, intArrayOf(id))
            }
            return
        }
        super.onReceive(ctx, intent)
    }

    override fun onDeleted(ctx: Context, ids: IntArray) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        ids.forEach { id ->
            am.cancel(refreshPending(ctx, id))
            WidgetPrefs.remove(ctx, id)
        }
    }

    /** Fetches + renders [ids] in the background, keeping the receiver alive until done. */
    private fun update(ctx: Context, ids: IntArray) {
        val pending = goAsync()
        val app = ctx.applicationContext
        scope.launch {
            try {
                Api.init(app)
                val mgr = AppWidgetManager.getInstance(app)
                for (id in ids) {
                    val stop = WidgetPrefs.get(app, id)
                    if (stop == null) {
                        mgr.updateAppWidget(id, notConfigured(app, id))
                        continue
                    }
                    val result = withTimeoutOrNull(FETCH_TIMEOUT_MS) { runCatching { fetch(stop.stopId) }.getOrNull() }
                    mgr.updateAppWidget(id, render(app, id, stop, result))
                    scheduleNext(app, id, result?.second)
                }
            } finally {
                pending.finish()
            }
        }
    }

    /** Stop details + route-id → line-number map (for direction variants like "1T" → "1"). */
    private suspend fun fetch(stopId: String): Pair<StopDetails, List<StopPopupLine>> = coroutineScope {
        val details = async { Api.stopDetails(stopId) }
        val lines = async { runCatching { Api.activeBuses() }.getOrNull() }
        val d = details.await()
        val lineOf = lines.await()?.associate { it.id to it.line }
            ?: d.scheduled.associate { it.id to it.line }
        val rows = soonestFirst(departureRows(d, lineOf))
            .filter { it.liveSeconds != null || it.nextTimes.isNotEmpty() }
            .distinctBy { it.key }
            .take(ROWS)
        d to rows
    }

    private fun render(
        ctx: Context,
        id: Int,
        stop: WidgetStop,
        result: Pair<StopDetails, List<StopPopupLine>>?,
    ): RemoteViews = RemoteViews(ctx.packageName, R.layout.widget_stop).apply {
        setOnClickPendingIntent(R.id.widget_root, openStopIntent(ctx, id, stop.stopId))
        setOnClickPendingIntent(R.id.refresh, refreshPending(ctx, id))
        setTextViewText(R.id.title, result?.first?.stopName ?: stop.name)

        val dir = (result?.first?.direction ?: stop.direction).takeIf { it.isNotBlank() }
        val status = if (result == null) "Нема врска" else "ажурирано ${clock(System.currentTimeMillis())}"
        setTextViewText(R.id.subtitle, listOfNotNull(dir, status).joinToString(" · "))

        val rows = result?.second.orEmpty()
        for (i in 0 until ROWS) {
            val r = rows.getOrNull(i)
            if (r == null) {
                setViewVisibility(rowIds[i], View.GONE)
                continue
            }
            setViewVisibility(rowIds[i], View.VISIBLE)
            setTextViewText(badgeTxtIds[i], r.line)
            setInt(badgeBgIds[i], "setColorFilter", lineColorInt(r.line).toInt())
            if (r.liveSeconds != null) {
                setTextViewText(timeIds[i], "≈" + clock(System.currentTimeMillis() + r.liveSeconds * 1000L))
                setTextColor(timeIds[i], 0xFF4AF0C0.toInt())
                setTextViewText(subIds[i], "")
                setViewVisibility(liveIds[i], View.VISIBLE)
            } else {
                setTextViewText(timeIds[i], r.nextTimes.first())
                setTextColor(timeIds[i], 0xFFEAF0F7.toInt())
                setTextViewText(subIds[i], r.nextTimes.drop(1).take(2).joinToString("  "))
                setViewVisibility(liveIds[i], View.GONE)
            }
        }
        val empty = when {
            result == null -> "Допри ↻ за обид повторно"
            rows.isEmpty() -> "Нема повеќе поласци денес"
            else -> null
        }
        setViewVisibility(R.id.empty, if (empty != null) View.VISIBLE else View.GONE)
        setTextViewText(R.id.empty, empty ?: "")
    }

    private fun notConfigured(ctx: Context, id: Int) = RemoteViews(ctx.packageName, R.layout.widget_stop).apply {
        setTextViewText(R.id.title, "Битола Бус")
        setTextViewText(R.id.subtitle, "Отстрани го и додај го повторно за да избереш постојка")
        setOnClickPendingIntent(R.id.widget_root, openStopIntent(ctx, id, null))
    }

    private fun openStopIntent(ctx: Context, id: Int, stopId: String?): PendingIntent = PendingIntent.getActivity(
        ctx, id,
        Intent(ctx, MainActivity::class.java)
            .setAction("mk.bitola.bus.OPEN_STOP.$id") // unique per widget so extras aren't merged
            .putExtra(MainActivity.EXTRA_STOP_ID, stopId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Refresh soon after the earliest shown departure has passed (2–30 min from now). */
    private fun scheduleNext(ctx: Context, id: Int, rows: List<StopPopupLine>?) {
        val now = System.currentTimeMillis()
        val earliest = rows.orEmpty().mapNotNull { r ->
            r.liveSeconds?.let { now + it * 1000L } ?: r.nextTimes.firstOrNull()?.let { todayAt(it) }
        }.minOrNull()
        val at = ((earliest ?: (now + MAX_NEXT_MS)) + 60_000L).coerceIn(now + MIN_NEXT_MS, now + MAX_NEXT_MS)
        ctx.getSystemService(AlarmManager::class.java)
            .set(AlarmManager.RTC, at, refreshPending(ctx, id)) // inexact: no exact-alarm permission needed
    }

    private fun todayAt(hhmm: String): Long? {
        val min = hhmmToMin(hhmm) ?: return null
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, min / 60)
            set(Calendar.MINUTE, min % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun clock(ms: Long): String =
        Calendar.getInstance().apply { timeInMillis = ms }.let {
            "%02d:%02d".format(it.get(Calendar.HOUR_OF_DAY), it.get(Calendar.MINUTE))
        }
}

/** Updates every placed widget (e.g. after favourites change). */
fun refreshAllStopWidgets(ctx: Context) {
    val mgr = AppWidgetManager.getInstance(ctx)
    val ids = mgr.getAppWidgetIds(ComponentName(ctx, StopWidgetProvider::class.java))
    ids.forEach { StopWidgetProvider.refresh(ctx, it) }
}

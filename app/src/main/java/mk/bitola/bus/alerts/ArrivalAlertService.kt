package mk.bitola.bus.alerts

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mk.bitola.bus.i18n.cyrToLatin
import mk.bitola.bus.i18n.AppLanguage
import mk.bitola.bus.MainActivity
import mk.bitola.bus.R
import mk.bitola.bus.data.Api

/**
 * Polls live arrivals for the stops in [ArrivalAlerts] and fires a loud notification when a
 * tracked bus gets within the chosen time. Runs in the foreground (with a quiet ongoing
 * notification) so it keeps working with the screen off; stops itself when no alerts remain.
 *
 * Everything runs on the main thread (network calls hop to IO inside [Api]), so start
 * commands and the polling loop never race each other.
 */
class ArrivalAlertService : Service() {

    companion object {
        const val ACTION_STOP = "mk.bitola.bus.alerts.STOP"
        private const val ID_TRACKING = 1001
        private const val POLL_MS = 15_000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    // Pre-13 in-app language override (13+ applies the per-app language automatically).
    override fun attachBaseContext(base: Context) = super.attachBaseContext(AppLanguage.wrap(base))

    /** Stop name in the current UI script (Latin in English mode). */
    private fun stopName(a: ArrivalAlert) = if (AppLanguage.isMacedonian(this)) a.stopName else cyrToLatin(a.stopName)

    override fun onCreate() {
        super.onCreate()
        Api.init(applicationContext)
        createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must go foreground promptly after startForegroundService(), even if we're about to stop.
        goForeground(trackingNotification())
        if (intent?.action == ACTION_STOP || ArrivalAlerts.active.value.isEmpty()) {
            ArrivalAlerts.clear()
            shutDown()
            return START_NOT_STICKY
        }
        if (loop?.isActive != true) loop = scope.launch { pollLoop() }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun pollLoop() {
        while (true) {
            val now = System.currentTimeMillis()
            ArrivalAlerts.active.value.filter { now - it.createdAt > ArrivalAlerts.MAX_AGE_MS }.forEach {
                ArrivalAlerts.remove(it.key)
                notifyExpired(it)
            }
            val alerts = ArrivalAlerts.active.value
            if (alerts.isEmpty()) break

            for ((stopId, forStop) in alerts.groupBy { it.stopId }) {
                val details = runCatching { Api.stopDetails(stopId) }.getOrNull() ?: continue
                for (a in forStop) {
                    // Alert may have been cancelled while we were waiting on the network.
                    if (ArrivalAlerts.active.value.none { it.key == a.key }) continue
                    val eta = details.activeBuses.filter { it.line == a.routeId }.minOfOrNull { it.totalTime }?.toInt()
                    ArrivalAlerts.setEta(a.key, eta)
                    if (eta != null && eta <= a.thresholdSec) {
                        ArrivalAlerts.remove(a.key)
                        notifyArrival(a, eta)
                    }
                }
            }
            if (ArrivalAlerts.active.value.isEmpty()) break
            NotificationManagerCompat.from(this).safeNotify(ID_TRACKING, trackingNotification())
            delay(POLL_MS)
        }
        shutDown()
    }

    private fun shutDown() {
        loop = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun goForeground(n: Notification) {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, ID_TRACKING, n, type)
    }

    // ---------- Notifications ----------

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this, 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun trackingNotification(): Notification {
        val alerts = ArrivalAlerts.active.value
        val etas = ArrivalAlerts.etas.value
        val lines = alerts.map { a ->
            val eta = etas[a.key]
            val status = if (eta == null) getString(R.string.notif_waiting_bus) else getString(R.string.eta_min, (eta + 59) / 60)
            getString(R.string.notif_tracking_line, a.line, stopName(a), status)
        }
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, ArrivalAlertService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CH_TRACKING)
            .setSmallIcon(R.drawable.ic_stat_bus)
            .setContentTitle(if (alerts.size <= 1) getString(R.string.notif_tracking_one) else getString(R.string.notif_tracking_many, alerts.size))
            .setContentText(lines.firstOrNull() ?: getString(R.string.notif_preparing))
            .setStyle(NotificationCompat.InboxStyle().also { s -> lines.forEach { s.addLine(it) } })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppIntent())
            .addAction(0, getString(R.string.cancel), stop)
            .setColor(0xFF4AF0C0.toInt())
            .build()
    }

    private fun notifyArrival(a: ArrivalAlert, etaSec: Int) {
        val mins = if (etaSec < 60) getString(R.string.eta_lt1_words) else getString(R.string.eta_min, (etaSec + 59) / 60)
        val n = NotificationCompat.Builder(this, CH_ARRIVAL)
            .setSmallIcon(R.drawable.ic_stat_bus)
            .setContentTitle(getString(R.string.notif_arriving_title, a.line))
            .setContentText(getString(R.string.notif_arriving_text, mins, stopName(a)))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .setColor(0xFF4AF0C0.toInt())
            .build()
        NotificationManagerCompat.from(this).safeNotify(a.key.hashCode(), n)
    }

    private fun notifyExpired(a: ArrivalAlert) {
        val n = NotificationCompat.Builder(this, CH_TRACKING)
            .setSmallIcon(R.drawable.ic_stat_bus)
            .setContentTitle(getString(R.string.notif_expired_title))
            .setContentText(getString(R.string.notif_expired_text, a.line, stopName(a)))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        NotificationManagerCompat.from(this).safeNotify(a.key.hashCode(), n)
    }
}

private fun NotificationManagerCompat.safeNotify(id: Int, n: Notification) {
    if (areNotificationsEnabled()) runCatching { notify(id, n) }
}

private fun createChannels(ctx: Context) {
    if (Build.VERSION.SDK_INT < 26) return
    val nm = ctx.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(
        NotificationChannel(CH_TRACKING, ctx.getString(R.string.channel_tracking), NotificationManager.IMPORTANCE_LOW).apply {
            description = ctx.getString(R.string.channel_tracking_desc)
        }
    )
    nm.createNotificationChannel(
        NotificationChannel(CH_ARRIVAL, ctx.getString(R.string.channel_arrival), NotificationManager.IMPORTANCE_HIGH).apply {
            description = ctx.getString(R.string.channel_arrival_desc)
            enableVibration(true)
        }
    )
}

private const val CH_TRACKING = "alerts_tracking"
private const val CH_ARRIVAL = "alerts_arrival"

package mk.bitola.bus

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import mk.bitola.bus.data.Api
import mk.bitola.bus.i18n.AppLanguage
import mk.bitola.bus.ui.App
import mk.bitola.bus.ui.BusTheme
import mk.bitola.bus.widget.refreshAllStopWidgets
import org.maplibre.android.MapLibre

class MainActivity : ComponentActivity() {

    companion object {
        /** Stop to open on launch (set by the home-screen widget). */
        const val EXTRA_STOP_ID = "mk.bitola.bus.STOP_ID"
    }

    private val openStop = mutableStateOf<String?>(null)

    // Pre-13 in-app language override (13+ uses the system per-app language).
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        Api.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // Only on a fresh start; after rotation/process restore the back stack already has it.
        if (savedInstanceState == null) openStop.value = intent?.getStringExtra(EXTRA_STOP_ID)
        setContent {
            BusTheme { App(openStopId = openStop.value, onOpenStopHandled = { openStop.value = null }) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_STOP_ID)?.let { openStop.value = it }
    }

    override fun onStop() {
        super.onStop()
        // You've just looked at buses: bring any home-screen widgets up to date too.
        refreshAllStopWidgets(applicationContext)
    }
}

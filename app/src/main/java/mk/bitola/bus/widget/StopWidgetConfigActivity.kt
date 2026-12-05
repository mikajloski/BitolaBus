package mk.bitola.bus.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.content.Context
import mk.bitola.bus.R
import mk.bitola.bus.i18n.AppLanguage
import mk.bitola.bus.ui.nameOrder
import mk.bitola.bus.ui.place
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.remember
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import mk.bitola.bus.data.Api
import mk.bitola.bus.data.Repository
import mk.bitola.bus.data.Stop
import mk.bitola.bus.ui.BusTheme
import mk.bitola.bus.ui.Gold
import mk.bitola.bus.ui.GlassCard
import mk.bitola.bus.ui.LineBadge
import mk.bitola.bus.ui.Mint
import mk.bitola.bus.ui.ScreenTitle
import mk.bitola.bus.ui.SectionLabel
import mk.bitola.bus.ui.ambientBackground

/** Shown when the widget is added (or reconfigured): pick the stop it should follow. */
class StopWidgetConfigActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Backing out without picking cancels adding the widget.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        Api.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        setContent { BusTheme { Picker(onPick = ::pick) } }
    }

    private fun pick(stop: Stop) {
        WidgetPrefs.set(this, widgetId, WidgetStop(stop.id, stop.name, stop.direction))
        StopWidgetProvider.refresh(this, widgetId)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    @Composable
    private fun Picker(onPick: (Stop) -> Unit) {
        val data by produceState<Pair<List<Stop>, Set<String>>?>(null) {
            val favs = runCatching { Repository(applicationContext).favorites.first() }.getOrDefault(emptySet())
            val stops = runCatching { Api.stops() }.getOrDefault(emptyList())
            value = stops to favs
        }
        val d = data
        if (d == null) {
            Box(Modifier.fillMaxSize().ambientBackground(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Mint)
            }
            return
        }
        val order = nameOrder()
        val stops = remember(d, order) { d.first.sortedWith(compareBy(order) { it.name }) }
        val favs = d.second
        val favStops = stops.filter { it.id in favs }
        LazyColumn(
            Modifier.fillMaxSize().ambientBackground().statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { ScreenTitle(stringResource(R.string.picker_title), subtitle = stringResource(R.string.picker_subtitle)) }
            if (stops.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.picker_offline),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            if (favStops.isNotEmpty()) {
                item { SectionLabel(stringResource(R.string.favourites_caps), color = Gold, modifier = Modifier.padding(top = 8.dp)) }
                items(favStops, key = { "fav-" + it.id }) { StopChoice(it, fav = true, onPick) }
                item { SectionLabel(stringResource(R.string.all_stops_caps), modifier = Modifier.padding(top = 12.dp)) }
            }
            items(stops, key = { it.id }) { StopChoice(it, fav = it.id in favs, onPick) }
        }
    }

    @Composable
    private fun StopChoice(s: Stop, fav: Boolean, onPick: (Stop) -> Unit) {
        GlassCard(Modifier.fillMaxWidth(), onClick = { onPick(s) }) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(place(s.name), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (s.direction.isNotBlank()) {
                        Text(
                            place(s.direction),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        s.lines.map { it.line }.distinct().sortedBy { it.toIntOrNull() ?: 999 }.take(6)
                            .forEach { LineBadge(it, compact = true) }
                    }
                }
                if (fav) Icon(Icons.Default.Star, stringResource(R.string.favourite), tint = Gold, modifier = Modifier.size(20.dp))
            }
        }
    }
}

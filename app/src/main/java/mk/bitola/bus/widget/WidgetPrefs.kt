package mk.bitola.bus.widget

import android.content.Context

data class WidgetStop(val stopId: String, val name: String, val direction: String)

/** Which stop each placed widget shows. Plain SharedPreferences: tiny, synchronous, widget-safe. */
object WidgetPrefs {
    private const val FILE = "stop_widgets"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun get(ctx: Context, widgetId: Int): WidgetStop? {
        val p = prefs(ctx)
        val id = p.getString("stop_$widgetId", null) ?: return null
        return WidgetStop(id, p.getString("name_$widgetId", "").orEmpty(), p.getString("dir_$widgetId", "").orEmpty())
    }

    fun set(ctx: Context, widgetId: Int, stop: WidgetStop) {
        prefs(ctx).edit()
            .putString("stop_$widgetId", stop.stopId)
            .putString("name_$widgetId", stop.name)
            .putString("dir_$widgetId", stop.direction)
            .apply()
    }

    fun remove(ctx: Context, widgetId: Int) {
        prefs(ctx).edit().remove("stop_$widgetId").remove("name_$widgetId").remove("dir_$widgetId").apply()
    }
}

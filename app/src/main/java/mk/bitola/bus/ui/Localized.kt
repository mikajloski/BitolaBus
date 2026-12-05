package mk.bitola.bus.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import mk.bitola.bus.data.Holiday
import mk.bitola.bus.domain.DayService
import mk.bitola.bus.domain.Ymd
import mk.bitola.bus.domain.serviceOn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import mk.bitola.bus.R
import mk.bitola.bus.domain.MacedonianOrder
import mk.bitola.bus.i18n.AppLanguage
import mk.bitola.bus.i18n.cyrToLatin
import java.text.Collator
import java.util.Locale

/** True in English (or any non-Macedonian) mode: show place names in Latin letters. */
@Composable
@ReadOnlyComposable
fun isLatin(): Boolean = !AppLanguage.isMacedonian(LocalConfiguration.current)

/** A stop/line name as the user should see it: unchanged in Macedonian, transliterated otherwise. */
@Composable
fun place(name: String): String {
    val latin = isLatin()
    return remember(name, latin) { if (latin) cyrToLatin(name) else name }
}

/** Alphabetical order of names in the current language. */
@Composable
fun nameOrder(): Comparator<String> {
    val latin = isLatin()
    return remember(latin) {
        if (!latin) {
            MacedonianOrder
        } else {
            val c = Collator.getInstance(Locale.ENGLISH).apply { strength = Collator.SECONDARY }
            Comparator { a: String, b: String -> c.compare(cyrToLatin(a), cyrToLatin(b)) }
        }
    }
}

@Composable
@ReadOnlyComposable
fun etaText(sec: Int): String =
    if (sec < 60) stringResource(R.string.eta_lt1) else stringResource(R.string.eta_min, (sec + 59) / 60)

@Composable
@ReadOnlyComposable
fun distText(m: Double): String =
    if (m < 1000) stringResource(R.string.dist_m, m.toInt()) else stringResource(R.string.dist_km, m / 1000)

/** The Activity behind a (possibly wrapped) context, for things like switching language. */
tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

// ---------- Holidays & seasonal timetables ----------

/** Operator's Macedonian holiday description → English name (by keyword; order matters). */
private val HOLIDAY_NAMES = listOf(
    "нова година" to R.string.hol_new_year,
    "бадник" to R.string.hol_christmas_eve,
    "божи" to R.string.hol_christmas,
    "богојавление" to R.string.hol_epiphany,
    "водици" to R.string.hol_epiphany,
    "бајрам" to R.string.hol_bayram,
    "рамазан" to R.string.hol_bayram,
    "велики петок" to R.string.hol_good_friday,
    "велигден" to R.string.hol_easter_monday,
    "духовден" to R.string.hol_pentecost,
    "трудот" to R.string.hol_labour,
    "кирил" to R.string.hol_cyril_methodius,
    "републиката" to R.string.hol_republic,
    "успение" to R.string.hol_dormition,
    "независноста" to R.string.hol_independence,
    "востание" to R.string.hol_uprising,
    "револуционерна" to R.string.hol_revolutionary,
    "климент" to R.string.hol_st_clement,
)

/** Holiday name in the UI language: the operator's text in Macedonian, an English name otherwise. */
fun holidayName(ctx: Context, h: Holiday): String {
    if (AppLanguage.isMacedonian(ctx)) return h.description
    val d = h.description.lowercase()
    return HOLIDAY_NAMES.firstOrNull { it.first in d }?.let { ctx.getString(it.second) } ?: cyrToLatin(h.description)
}

/** Short note for a route that isn't running normally today, or null when it is. */
fun serviceNote(ctx: Context, s: DayService?): String? = when (s) {
    is DayService.NationalHoliday -> ctx.getString(R.string.holiday_no_service, holidayName(ctx, s.holiday))
    is DayService.ReligiousHoliday -> ctx.getString(R.string.religious_may_not_run, holidayName(ctx, s.holiday))
    is DayService.NotScheduled -> ctx.getString(R.string.no_service_today)
    else -> null
}

@Composable
fun serviceNote(s: DayService?): String? {
    LocalConfiguration.current // re-read strings when the language changes
    return serviceNote(LocalContext.current, s)
}

/** "Today 06:20 – 21:00", "… · seasonal timetable", or why it isn't running today. */
@Composable
fun todayServiceText(s: DayService?): String? = when (s) {
    null -> null
    is DayService.Runs ->
        if (s.season != null) stringResource(R.string.today_hours_seasonal, s.start, s.end)
        else stringResource(R.string.today_hours, s.start, s.end)
    else -> serviceNote(s)
}

/** Today's service per route id, from the view model's operating hours (null until loaded). */
@Composable
fun rememberTodayService(vm: AppViewModel): (String) -> DayService? {
    val hours by vm.hours.collectAsStateWithLifecycle()
    val today = Ymd.today()
    return remember(hours, today) {
        val memo = HashMap<String, DayService?>()
        val f: (String) -> DayService? = { id -> memo.getOrPut(id) { hours[id]?.let { serviceOn(it, today) } } }
        f
    }
}

package mk.bitola.bus.domain

import android.icu.util.IslamicCalendar
import android.icu.util.TimeZone
import mk.bitola.bus.data.Holiday
import mk.bitola.bus.data.MonthlyOverride
import mk.bitola.bus.data.OperatingHours
import java.util.Calendar
import java.util.GregorianCalendar

/** A calendar date without time (java.time needs API 26; minSdk is 24). */
data class Ymd(val year: Int, val month: Int, val day: Int) : Comparable<Ymd> {
    override fun compareTo(other: Ymd) = compareValuesBy(this, other, { it.year }, { it.month }, { it.day })

    private fun cal() = GregorianCalendar(year, month - 1, day)

    /** Calendar.SUNDAY (1) … Calendar.SATURDAY (7). */
    val dayOfWeek: Int get() = cal().get(Calendar.DAY_OF_WEEK)

    fun plusDays(n: Int): Ymd = cal().apply { add(Calendar.DAY_OF_MONTH, n) }.let(::of)

    /** "01.01." style, the same in both languages. */
    fun short(): String = "%02d.%02d.".format(day, month)

    companion object {
        fun of(c: Calendar) = Ymd(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
        fun today() = of(Calendar.getInstance())

        /** "2024-06-11" → Ymd, or null. */
        fun parse(s: String): Ymd? = s.split("-").mapNotNull { it.toIntOrNull() }
            .takeIf { it.size == 3 }?.let { (y, m, d) -> Ymd(y, m, d) }
    }
}

/** What a line does on one date. */
sealed interface DayService {
    /** Runs [start]–[end]; [season] is set when a seasonal timetable applies. */
    data class Runs(val start: String, val end: String, val season: MonthlyOverride?) : DayService

    /** Not in the timetable that day (e.g. Sunday, or a weekday the seasonal timetable skips). */
    data class NotScheduled(val season: MonthlyOverride?) : DayService

    /** National holiday: the operator lists these as non-working days, so no service. */
    data class NationalHoliday(val holiday: Holiday) : DayService

    /**
     * Religious holiday (only some lines list these). The operator doesn't call them non-working days,
     * so the normal hours still apply, but the bus may not run: [normal] is what would otherwise apply.
     */
    data class ReligiousHoliday(val holiday: Holiday, val normal: DayService) : DayService
}

/** True when buses are expected to run (religious holidays: expected, but flagged in the UI). */
val DayService.runs: Boolean
    get() = when (this) {
        is DayService.Runs -> true
        is DayService.ReligiousHoliday -> normal.runs
        else -> false
    }

private val WEEKDAYS = listOf("sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday")
private val MONTHS = listOf(
    "january", "february", "march", "april", "may", "june",
    "july", "august", "september", "october", "november", "december",
)

/**
 * How the line described by [h] runs on [date]:
 * 1. a national holiday means no service,
 * 2. a seasonal timetable covering the date replaces the normal week (unlisted days = no service),
 * 3. otherwise the normal weekly hours apply,
 * and a religious holiday is reported on top of that.
 */
fun serviceOn(h: OperatingHours, date: Ymd): DayService {
    h.holidays.flatMap { it.national }.firstOrNull { holidayDate(it, date.year) == date }
        ?.let { return DayService.NationalHoliday(it) }

    val weekday = WEEKDAYS[date.dayOfWeek - 1]
    val season = h.overrides.firstOrNull { covers(it, date) }
    val week = season?.days ?: h.default
    val normal = week.firstOrNull { it.day == weekday }
        ?.let { DayService.Runs(it.start, it.end, season) }
        ?: DayService.NotScheduled(season)

    h.holidays.flatMap { it.religious }.firstOrNull { holidayDate(it, date.year) == date }
        ?.let { return DayService.ReligiousHoliday(it, normal) }
    return normal
}

/** Holidays of this line from [from] (inclusive) over the next [days] days, soonest first. */
fun upcomingHolidays(h: OperatingHours, from: Ymd, days: Int): List<Pair<Ymd, DayService>> =
    (0 until days).map { from.plusDays(it) }.mapNotNull { d ->
        when (val s = serviceOn(h, d)) {
            is DayService.NationalHoliday, is DayService.ReligiousHoliday -> d to s
            else -> null
        }
    }

/**
 * Seasonal timetables repeat every year: the API's ranges are dated 2024, but they are the summer
 * and January school-holiday seasons, so only month/day are compared. Ranges may wrap over New Year.
 */
fun covers(o: MonthlyOverride, date: Ymd): Boolean {
    val s = Ymd.parse(o.startDate) ?: return false
    val e = Ymd.parse(o.endDate) ?: return false
    val md = date.month * 100 + date.day
    val sMd = s.month * 100 + s.day
    val eMd = e.month * 100 + e.day
    return if (sMd <= eMd) md in sMd..eMd else md >= sMd || md <= eMd
}

/**
 * When [h] falls in [year]. Fixed-date holidays use the API's month/day. Movable ones are recomputed,
 * because the API's dates are for one particular year (2025: Good Friday 18.04): Easter-based feasts
 * from the Orthodox Easter date, Ramazan Bayram from the Islamic calendar (moved to Monday if it
 * falls on a Sunday, as in the operator's data).
 */
fun holidayDate(h: Holiday, year: Int): Ymd? {
    val d = h.description.lowercase()
    val easter by lazy { orthodoxEaster(year) }
    return when {
        "велики петок" in d -> easter.plusDays(-2)
        "велигден" in d -> easter.plusDays(1) // the non-working day is Easter Monday ("втор ден")
        "духовден" in d -> easter.plusDays(47) // the Friday before Orthodox Pentecost
        "рамазан" in d || "бајрам" in d -> ramazanBayram(year)
        else -> MONTHS.indexOf(h.month.lowercase()).takeIf { it >= 0 }?.let { Ymd(year, it + 1, h.day) }
    }
}

/** Orthodox Easter Sunday (Meeus' Julian algorithm, +13 days to Gregorian; valid 1900–2099). */
fun orthodoxEaster(year: Int): Ymd {
    val a = year % 4
    val b = year % 7
    val c = year % 19
    val d = (19 * c + 15) % 30
    val e = (2 * a + 4 * b - d + 34) % 7
    val month = (d + e + 114) / 31
    val day = (d + e + 114) % 31 + 1
    return Ymd(year, month, day).plusDays(13)
}

/** 1 Shawwal (Umm al-Qura) in [year]; Sunday → Monday. Null if the calendar can't tell. */
fun ramazanBayram(year: Int): Ymd? = runCatching {
    val cal = IslamicCalendar(TimeZone.getTimeZone("Europe/Skopje")).apply {
        calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
    }
    // Islamic year that starts in this Gregorian year ± 1: find the 1 Shawwal landing in [year].
    cal.timeInMillis = GregorianCalendar(year, Calendar.JUNE, 30).timeInMillis
    val hijriYear = cal.get(IslamicCalendar.EXTENDED_YEAR)
    for (hy in hijriYear - 1..hijriYear + 1) {
        cal.clear()
        cal.set(IslamicCalendar.EXTENDED_YEAR, hy)
        cal.set(IslamicCalendar.MONTH, IslamicCalendar.SHAWWAL)
        cal.set(IslamicCalendar.DAY_OF_MONTH, 1)
        val g = Ymd.of(GregorianCalendar().apply { timeInMillis = cal.timeInMillis })
        if (g.year == year) return@runCatching if (g.dayOfWeek == Calendar.SUNDAY) g.plusDays(1) else g
    }
    null
}.getOrNull()

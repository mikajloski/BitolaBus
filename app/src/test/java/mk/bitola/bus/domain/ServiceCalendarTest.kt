package mk.bitola.bus.domain

import kotlinx.serialization.json.Json
import mk.bitola.bus.data.MonthlyOverride
import mk.bitola.bus.data.OperatingHours
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** Uses real getoperatinghours responses (src/test/resources/hours), captured 2026-12-05. */
class ServiceCalendarTest {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    private fun route(id: String): OperatingHours {
        val text = javaClass.classLoader!!.getResource("hours/route_$id.json")!!.readText()
        return json.decodeFromString(OperatingHours.serializer(), text)
    }

    @Test fun parsesAllSections() {
        val h = route("4")
        assertEquals(6, h.default.size)
        assertEquals(2, h.overrides.size)
        assertEquals(15, h.holidays.flatMap { it.national }.size)
        assertEquals(7, h.holidays.flatMap { it.religious }.size)
    }

    @Test fun weekdays() {
        assertEquals(Calendar.FRIDAY, Ymd(2026, 12, 4).dayOfWeek)
        assertEquals(Calendar.SUNDAY, Ymd(2026, 3, 8).dayOfWeek)
        assertEquals(Ymd(2027, 1, 1), Ymd(2026, 12, 31).plusDays(1))
    }

    @Test fun orthodoxEasterDates() {
        assertEquals(Ymd(2024, 5, 5), orthodoxEaster(2024))
        assertEquals(Ymd(2025, 4, 20), orthodoxEaster(2025))
        assertEquals(Ymd(2026, 4, 12), orthodoxEaster(2026))
        assertEquals(Ymd(2027, 5, 2), orthodoxEaster(2027))
    }

    /** The API's movable holidays are 2025 dates: recomputing them for 2025 must give exactly the API's dates. */
    @Test fun movableHolidaysMatchApiFor2025() {
        val movable = listOf("велики петок", "велигден", "духовден")
        val all = route("4").holidays.flatMap { it.national + it.religious }
        val checked = all.filter { h -> movable.any { it in h.description.lowercase() } }
        assertTrue(checked.size >= 4)
        for (h in checked) {
            val months = listOf("january", "february", "march", "april", "may", "june")
            val api = Ymd(2025, months.indexOf(h.month) + 1, h.day)
            assertEquals(h.description, api, holidayDate(h, 2025))
        }
    }

    @Test fun movableHolidaysMoveIn2026() {
        val all = route("4").holidays.flatMap { it.national + it.religious }
        fun dateOf(key: String) = holidayDate(all.first { key in it.description.lowercase() }, 2026)
        assertEquals(Ymd(2026, 4, 10), dateOf("велики петок"))
        assertEquals(Ymd(2026, 4, 13), dateOf("велигден"))
        assertEquals(Ymd(2026, 5, 29), dateOf("духовден"))
        assertEquals(Ymd(2026, 1, 1), dateOf("нова година"))
    }

    @Test fun nationalHolidayMeansNoService() {
        val s = serviceOn(route("1"), Ymd(2026, 1, 1))
        assertTrue(s is DayService.NationalHoliday)
        assertFalse(s.runs)
        // Easter Monday 2026 is 13 April (the stale API date, 21 April, is a normal Tuesday).
        assertTrue(serviceOn(route("1"), Ymd(2026, 4, 13)) is DayService.NationalHoliday)
        assertTrue(serviceOn(route("1"), Ymd(2026, 4, 21)) is DayService.Runs)
    }

    @Test fun normalDayUsesDefaultHours() {
        val s = serviceOn(route("1"), Ymd(2026, 3, 4)) as DayService.Runs // Wednesday, no season
        assertEquals("06:20", s.start)
        assertEquals("21:00", s.end)
        assertNull(s.season)
    }

    @Test fun sundayIsNotScheduled() {
        val s = serviceOn(route("1"), Ymd(2026, 3, 8))
        assertTrue(s is DayService.NotScheduled)
        assertFalse(s.runs)
    }

    /** Line 15 in summer: only Tuesday and Friday, 05:30–20:55, and the season repeats every year. */
    @Test fun seasonalTimetableReplacesTheWeek() {
        val h = route("15")
        val tue = serviceOn(h, Ymd(2026, 7, 7)) as DayService.Runs
        assertEquals("05:30", tue.start)
        assertEquals("20:55", tue.end)
        assertNotNull(tue.season)
        val mon = serviceOn(h, Ymd(2026, 7, 6))
        assertTrue(mon is DayService.NotScheduled && mon.season != null)
        // Outside the season (October): back to the normal week.
        assertTrue(serviceOn(h, Ymd(2026, 10, 5)) is DayService.Runs)
    }

    @Test fun religiousHolidayKeepsNormalHoursButIsFlagged() {
        // Духовден 2026 (Friday 29 May) is only in line 4's religious list.
        val s = serviceOn(route("4"), Ymd(2026, 5, 29))
        assertTrue(s is DayService.ReligiousHoliday)
        assertTrue(s.runs)
        assertTrue((s as DayService.ReligiousHoliday).normal is DayService.Runs)
        // Lines without a religious list just run normally that day.
        assertTrue(serviceOn(route("1"), Ymd(2026, 5, 29)) is DayService.Runs)
    }

    @Test fun seasonsCanWrapOverNewYear() {
        val o = MonthlyOverride("2024-12-20", "2025-01-10")
        assertTrue(covers(o, Ymd(2026, 12, 24)))
        assertTrue(covers(o, Ymd(2027, 1, 5)))
        assertFalse(covers(o, Ymd(2026, 6, 1)))
    }

    @Test fun upcomingHolidaysAreSoonestFirst() {
        val list = upcomingHolidays(route("1"), Ymd(2026, 12, 5), 60)
        assertEquals(listOf(Ymd(2026, 12, 8), Ymd(2027, 1, 1), Ymd(2027, 1, 6), Ymd(2027, 1, 7)), list.take(4).map { it.first })
    }
}

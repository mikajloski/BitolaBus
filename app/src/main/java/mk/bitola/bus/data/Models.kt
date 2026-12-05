package mk.bitola.bus.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NextStopRef(val id: String? = null, val name: String? = null)

/** One entry per route-direction ("1", "1T", "4", "4T"...). Live fields are only set while the bus runs. */
@Serializable
data class ActiveBus(
    val id: String,
    val line: String,
    val description: String = "",
    val timeToNextStop: Double? = null,
    val nextStop: NextStopRef? = null,
) {
    val isLive: Boolean get() = timeToNextStop != null && !nextStop?.id.isNullOrEmpty()
}

@Serializable
data class LineRef(val id: String, val line: String)

@Serializable
data class Stop(
    val id: String,
    val name: String,
    val location: List<Double> = emptyList(),
    val direction: String = "",
    val neighbourhood: String = "",
    val lines: List<LineRef> = emptyList(),
) {
    val lat: Double get() = location.getOrElse(0) { 0.0 }
    val lon: Double get() = location.getOrElse(1) { 0.0 }
}

@Serializable
data class LineStop(
    val id: String,
    val name: String,
    val location: List<Double> = emptyList(),
    val isFirstStop: Boolean = false,
    val nextStop: String? = null,
    val estimatedTimeToThisStop: Int? = null,
    val estimatedTimeToNextStop: Int? = null,
    val scheduledTime: List<String> = emptyList(),
) {
    val lat: Double get() = location.getOrElse(0) { 0.0 }
    val lon: Double get() = location.getOrElse(1) { 0.0 }
}

@Serializable
data class LineDetails(
    val id: String,
    val line: String,
    val desc: String = "",
    val description: String = "",
    val stops: List<LineStop> = emptyList(),
)

@Serializable
data class StopSchedule(val id: String, val line: String, val scheduledTime: List<String> = emptyList())

@Serializable
data class StopLive(val line: String, val totalTime: Double = 0.0)

@Serializable
data class StopDetails(
    val id: String,
    val stopName: String,
    val direction: String = "",
    val location: List<Double> = emptyList(),
    val scheduled: List<StopSchedule> = emptyList(),
    val activeBuses: List<StopLive> = emptyList(),
)

@Serializable
data class DayHours(val day: String, val start: String, val end: String)


/** A seasonal timetable: during [startDate]..[endDate] (yyyy-MM-dd), [days] replaces the normal week. */
@Serializable
data class MonthlyOverride(
    @SerialName("start_date") val startDate: String,
    @SerialName("end_date") val endDate: String,
    val days: List<DayHours> = emptyList(),
)

/** One holiday; [month] is an English month name ("january"), [description] is Macedonian. */
@Serializable
data class Holiday(
    val month: String,
    val day: Int,
    val start: String = "00:00",
    val end: String = "23:59",
    val description: String = "",
)

/** The API wraps each holiday list in its own object: [{national_holidays:[…]}, {religious_holidays:[…]}]. */
@Serializable
data class HolidayGroup(
    @SerialName("national_holidays") val national: List<Holiday> = emptyList(),
    @SerialName("religious_holidays") val religious: List<Holiday> = emptyList(),
)

@Serializable
data class OperatingHours(
    val default: List<DayHours> = emptyList(),
    @SerialName("monthly_overrides") val overrides: List<MonthlyOverride> = emptyList(),
    val holidays: List<HolidayGroup> = emptyList(),
)

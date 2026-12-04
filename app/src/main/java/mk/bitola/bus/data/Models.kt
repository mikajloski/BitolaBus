package mk.bitola.bus.data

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

@Serializable
data class OperatingHours(val default: List<DayHours> = emptyList())

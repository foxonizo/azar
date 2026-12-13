package ir.timeir.domain.event

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * JSON DTOs that mirror `assets/events/events.json` exactly (the crawler's
 * output schema). These are the wire types only; [EventRule] is the domain
 * model the rest of the app consumes.
 */
@Serializable
data class EventsFileDto(
    val source: String,
    val fetchedAt: String,
    val year: Int,
    val counts: CountsDto,
    val months: List<MonthSummaryDto>,
    val events: List<EventDto>,
)

@Serializable
data class CountsDto(
    val months: Int,
    val events: Int,
    val holidays: Int,
)

@Serializable
data class MonthSummaryDto(
    val month: Int,
    val name: String,
    val eventCount: Int,
    val holidayCount: Int,
)

@Serializable
data class EventDto(
    val id: Int,
    val title: String,
    val month: Int,
    val monthName: String,
    val calendar: String, // "jalali" | "gregorian" | "hijri"
    val dateLabel: String,
    val isHoliday: Boolean,
    val isRecurring: Boolean,
    val dates: DatesDto,
    val description: String? = null,
    val reference: String? = null,
    val url: String? = null,
    val image: ImageDto? = null,
)

@Serializable
data class DatesDto(
    val jalali: DatePartDto,
    val gregorian: DatePartDto,
    val hijri: DatePartDto,
)

@Serializable
data class DatePartDto(
    val year: Int,
    val month: Int,
    val day: Int,
    val weekday: String,
)

@Serializable
data class ImageDto(
    val url: String,
    val thumbnail: String? = null,
    @SerialName("title") val title: String? = null,
)

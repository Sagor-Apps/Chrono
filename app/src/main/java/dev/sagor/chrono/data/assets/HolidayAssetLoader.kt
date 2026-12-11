package dev.sagor.chrono.data.assets

import android.content.Context
import dev.sagor.chrono.domain.model.EventOccurrence
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class HolidayJsonItem(
    val date: String,
    val title: String,
    val description: String = ""
)

@Singleton
class HolidayAssetLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private data class ParsedHoliday(
        val id: Long,
        val date: LocalDate,
        val title: String,
        val description: String
    )

    private val cachedHolidays: List<ParsedHoliday> by lazy {
        runCatching {
            val raw = context.assets.open("holidays_offline.json").bufferedReader().use { it.readText() }
            json.decodeFromString<List<HolidayJsonItem>>(raw).mapIndexedNotNull { idx, item ->
                val date = runCatching { LocalDate.parse(item.date) }.getOrNull() ?: return@mapIndexedNotNull null
                ParsedHoliday(
                    id = -(idx + 1000L),
                    date = date,
                    title = item.title,
                    description = item.description
                )
            }
        }.getOrDefault(emptyList())
    }

    fun getHolidaysInRange(
        startDate: LocalDate,
        endDate: LocalDate,
        holidayCategoryColorArgb: Long = 0xFFFF6B4A
    ): List<EventOccurrence> {
        val zone = ZoneId.systemDefault()
        return cachedHolidays.mapNotNull { item ->
            val date = item.date
            if (date.isBefore(startDate) || date.isAfter(endDate)) return@mapNotNull null
            EventOccurrence(
                eventId = item.id,
                title = item.title,
                description = item.description,
                location = "",
                occurrenceDate = date,
                startDateTime = ZonedDateTime.of(date, LocalTime.MIDNIGHT, zone),
                endDateTime = ZonedDateTime.of(date, LocalTime.of(23, 59, 59), zone),
                isAllDay = true,
                categoryId = 4L,
                categoryName = "Holiday",
                categoryColorArgb = holidayCategoryColorArgb,
                isRecurring = false,
                isHoliday = true
            )
        }
    }

    fun searchHolidays(
        query: String,
        holidayCategoryColorArgb: Long = 0xFFFF6B4A
    ): List<EventOccurrence> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val zone = ZoneId.systemDefault()
        return cachedHolidays.mapNotNull { item ->
            val matches = item.title.contains(trimmed, ignoreCase = true) ||
                item.description.contains(trimmed, ignoreCase = true)
            if (!matches) return@mapNotNull null
            val date = item.date
            EventOccurrence(
                eventId = item.id,
                title = item.title,
                description = item.description,
                location = "",
                occurrenceDate = date,
                startDateTime = ZonedDateTime.of(date, LocalTime.MIDNIGHT, zone),
                endDateTime = ZonedDateTime.of(date, LocalTime.of(23, 59, 59), zone),
                isAllDay = true,
                categoryId = 4L,
                categoryName = "Holiday",
                categoryColorArgb = holidayCategoryColorArgb,
                isRecurring = false,
                isHoliday = true
            )
        }
    }
}

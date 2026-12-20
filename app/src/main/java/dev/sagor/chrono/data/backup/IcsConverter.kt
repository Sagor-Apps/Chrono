package dev.sagor.chrono.data.backup

import dev.sagor.chrono.domain.model.CalendarEvent
import dev.sagor.chrono.domain.model.RecurrenceFrequency
import dev.sagor.chrono.domain.model.RecurrenceRule
import dev.sagor.chrono.domain.model.Reminder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class IcsImportResult(
    val imported: Int,
    val skipped: Int
)

/**
 * 100% offline RFC 5545 iCalendar (.ics) exporter and parser.
 */
object IcsConverter {

    private val icsDateFormat = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val icsDateTimeUtcFormat = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
    private val icsLocalDateTimeFormat = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")

    fun exportEvents(events: List<CalendarEvent>): String {
        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//Chrono//Offline Calendar//EN")
        sb.appendLine("CALSCALE:GREGORIAN")

        for (event in events) {
            sb.appendLine("BEGIN:VEVENT")
            sb.appendLine("UID:chrono-${event.id}@offline")
            sb.appendLine("SUMMARY:${escapeText(event.title)}")
            if (event.description.isNotBlank()) {
                sb.appendLine("DESCRIPTION:${escapeText(event.description)}")
            }
            if (event.location.isNotBlank()) {
                sb.appendLine("LOCATION:${escapeText(event.location)}")
            }
            if (event.isAllDay) {
                sb.appendLine("DTSTART;VALUE=DATE:${event.startDate.format(icsDateFormat)}")
                sb.appendLine("DTEND;VALUE=DATE:${event.endDate.plusDays(1).format(icsDateFormat)}")
            } else {
                val zone = runCatching { ZoneId.of(event.zoneId) }.getOrDefault(ZoneId.systemDefault())
                val startUtc = ZonedDateTime.of(event.startDate, event.startTime, zone).withZoneSameInstant(ZoneId.of("UTC"))
                val endUtc = ZonedDateTime.of(event.endDate, event.endTime, zone).withZoneSameInstant(ZoneId.of("UTC"))
                sb.appendLine("DTSTART:${startUtc.format(icsDateTimeUtcFormat)}")
                sb.appendLine("DTEND:${endUtc.format(icsDateTimeUtcFormat)}")
            }
            event.recurrenceRule?.let { rule ->
                if (rule.frequency != RecurrenceFrequency.NONE) {
                    val freq = when (rule.frequency) {
                        RecurrenceFrequency.DAILY -> "DAILY"
                        RecurrenceFrequency.WEEKLY, RecurrenceFrequency.CUSTOM -> "WEEKLY"
                        RecurrenceFrequency.MONTHLY -> "MONTHLY"
                        RecurrenceFrequency.YEARLY -> "YEARLY"
                        RecurrenceFrequency.NONE -> ""
                    }
                    if (freq.isNotEmpty()) {
                        val parts = mutableListOf("FREQ=$freq", "INTERVAL=${rule.interval.coerceAtLeast(1)}")
                        if (rule.count != null) parts += "COUNT=${rule.count}"
                        sb.appendLine("RRULE:${parts.joinToString(";")}")
                    }
                }
            }
            sb.appendLine("END:VEVENT")
        }

        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }

    fun parseEvents(icsContent: String, defaultReminderMinutes: Int = 10): List<CalendarEvent> {
        val unfolded = icsContent
            .replace("\r\n ", "")
            .replace("\n ", "")
            .replace("\r\n\t", "")
            .replace("\n\t", "")

        val lines = unfolded.lines()
        val parsed = mutableListOf<CalendarEvent>()
        var inEvent = false
        var summary = ""
        var description = ""
        var location = ""
        var dtStartRaw: String? = null
        var dtEndRaw: String? = null
        var rruleRaw: String? = null

        for (line in lines) {
            val trimmed = line.trim()
            when {
                trimmed.equals("BEGIN:VEVENT", ignoreCase = true) -> {
                    inEvent = true
                    summary = ""
                    description = ""
                    location = ""
                    dtStartRaw = null
                    dtEndRaw = null
                    rruleRaw = null
                }
                trimmed.equals("END:VEVENT", ignoreCase = true) -> {
                    val startRaw = dtStartRaw
                    if (inEvent && summary.isNotBlank() && startRaw != null) {
                        buildEvent(
                            title = summary,
                            description = description,
                            location = location,
                            dtStartRaw = startRaw,
                            dtEndRaw = dtEndRaw,
                            rruleRaw = rruleRaw,
                            defaultReminderMinutes = defaultReminderMinutes
                        )?.let { parsed += it }
                    }
                    inEvent = false
                }
                inEvent -> {
                    val colonIdx = trimmed.indexOf(':')
                    if (colonIdx > 0) {
                        val keyPart = trimmed.substring(0, colonIdx).uppercase()
                        val valuePart = trimmed.substring(colonIdx + 1)
                        val propName = keyPart.substringBefore(';')
                        when (propName) {
                            "SUMMARY" -> summary = unescapeText(valuePart)
                            "DESCRIPTION" -> description = unescapeText(valuePart)
                            "LOCATION" -> location = unescapeText(valuePart)
                            "DTSTART" -> dtStartRaw = trimmed
                            "DTEND" -> dtEndRaw = trimmed
                            "RRULE" -> rruleRaw = valuePart
                        }
                    }
                }
            }
        }
        return parsed
    }

    private fun buildEvent(
        title: String,
        description: String,
        location: String,
        dtStartRaw: String,
        dtEndRaw: String?,
        rruleRaw: String?,
        defaultReminderMinutes: Int
    ): CalendarEvent? {
        val startVal = dtStartRaw.substringAfter(':').trim()
        val isAllDay = dtStartRaw.uppercase().contains("VALUE=DATE") && !startVal.contains("T")
        val localZone = ZoneId.systemDefault()

        val (startDate, startTime) = if (isAllDay) {
            val d = runCatching { LocalDate.parse(startVal.take(8), icsDateFormat) }.getOrNull() ?: return null
            d to LocalTime.MIDNIGHT
        } else {
            parseIcsDateTime(startVal, localZone) ?: return null
        }

        val endVal = dtEndRaw?.substringAfter(':')?.trim()
        val (endDate, endTime) = if (isAllDay) {
            val d = endVal?.let { runCatching { LocalDate.parse(it.take(8), icsDateFormat).minusDays(1) }.getOrNull() }
                ?.let { if (it.isBefore(startDate)) startDate else it }
                ?: startDate
            d to LocalTime.of(23, 59)
        } else {
            val parsedEnd = endVal?.let { parseIcsDateTime(it, localZone) }
            parsedEnd ?: (startDate to startTime.plusHours(1))
        }

        val rule = rruleRaw?.let { parseRRule(it) }

        return CalendarEvent(
            title = title,
            description = description,
            location = location,
            startDate = startDate,
            startTime = startTime,
            endDate = endDate,
            endTime = endTime,
            isAllDay = isAllDay,
            zoneId = localZone.id,
            categoryId = 1L,
            recurrenceRule = rule,
            reminders = if (defaultReminderMinutes >= 0) listOf(Reminder(minutesBefore = defaultReminderMinutes)) else emptyList()
        )
    }

    private fun parseIcsDateTime(value: String, targetZone: ZoneId): Pair<LocalDate, LocalTime>? {
        return runCatching {
            if (value.endsWith("Z", ignoreCase = true)) {
                val ldt = LocalDateTime.parse(value.dropLast(1), icsLocalDateTimeFormat)
                val zdt = ZonedDateTime.of(ldt, ZoneId.of("UTC")).withZoneSameInstant(targetZone)
                zdt.toLocalDate() to zdt.toLocalTime()
            } else if (value.contains("T")) {
                val ldt = LocalDateTime.parse(value.take(15), icsLocalDateTimeFormat)
                ldt.toLocalDate() to ldt.toLocalTime()
            } else {
                LocalDate.parse(value.take(8), icsDateFormat) to LocalTime.MIDNIGHT
            }
        }.getOrNull()
    }

    private fun parseRRule(raw: String): RecurrenceRule? {
        val parts = raw.split(";").mapNotNull {
            val idx = it.indexOf('=')
            if (idx > 0) it.substring(0, idx).uppercase() to it.substring(idx + 1).uppercase() else null
        }.toMap()
        val freq = when (parts["FREQ"]) {
            "DAILY" -> RecurrenceFrequency.DAILY
            "WEEKLY" -> RecurrenceFrequency.WEEKLY
            "MONTHLY" -> RecurrenceFrequency.MONTHLY
            "YEARLY" -> RecurrenceFrequency.YEARLY
            else -> return null
        }
        val interval = parts["INTERVAL"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val count = parts["COUNT"]?.toIntOrNull()
        return RecurrenceRule(
            frequency = freq,
            interval = interval,
            count = count,
            endType = if (count != null) dev.sagor.chrono.domain.model.RecurrenceEndType.COUNT else dev.sagor.chrono.domain.model.RecurrenceEndType.NEVER
        )
    }

    /**
     * Generates a deterministic natural key for idempotent ICS re-import deduplication.
     */
    fun eventDedupeKey(event: CalendarEvent): String {
        val titleKey = event.title.trim().lowercase()
        val startTimeKey = if (event.isAllDay) "ALLDAY" else event.startTime.toString()
        val endTimeKey = if (event.isAllDay) "ALLDAY" else event.endTime.toString()
        return "$titleKey|${event.startDate}|$startTimeKey|${event.endDate}|$endTimeKey"
    }

    /**
     * Filters [incoming] events so duplicates already present in [existing] (or repeated within
     * [incoming] itself) are skipped on re-import.
     */
    fun dedupeAgainstExisting(
        incoming: List<CalendarEvent>,
        existing: List<CalendarEvent>
    ): List<CalendarEvent> {
        val seenKeys = existing.mapTo(mutableSetOf()) { eventDedupeKey(it) }
        val unique = mutableListOf<CalendarEvent>()
        for (ev in incoming) {
            val key = eventDedupeKey(ev)
            if (seenKeys.add(key)) {
                unique.add(ev)
            }
        }
        return unique
    }

    private fun escapeText(input: String): String =
        input.replace("\\", "\\\\").replace("\n", "\\n").replace(",", "\\,").replace(";", "\\;")

    private fun unescapeText(input: String): String =
        input.replace("\\n", "\n").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\")
}

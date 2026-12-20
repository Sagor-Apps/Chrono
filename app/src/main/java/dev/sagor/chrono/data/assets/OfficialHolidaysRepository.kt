package dev.sagor.chrono.data.assets

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sagor.chrono.domain.holiday.HolidayOverride
import dev.sagor.chrono.domain.holiday.HolidayRuleEngine
import dev.sagor.chrono.domain.holiday.OfficialHolidayFile
import dev.sagor.chrono.domain.holiday.ResolvedHoliday
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline repository for official Bangladesh gazette holiday files combined with
 * [HolidayRuleEngine] rules and optional user overrides.
 */
@Singleton
class OfficialHolidaysRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private val officialCache = ConcurrentHashMap<Int, OfficialHolidayFile?>()
    private val sentinelMissing = OfficialHolidayFile(country = "NONE", year = -1, holidays = emptyList())

    fun loadOfficialFile(year: Int): OfficialHolidayFile? {
        val cached = officialCache[year]
        if (cached != null) return if (cached === sentinelMissing) null else cached

        val loaded = runCatching {
            val fileName = "holidays_bd_$year.json"
            val raw = context.assets.open(fileName).bufferedReader().use { it.readText() }
            json.decodeFromString(OfficialHolidayFile.serializer(), raw)
        }.getOrNull()

        officialCache[year] = loaded ?: sentinelMissing
        return loaded
    }

    fun getHolidaysForYear(
        year: Int,
        hijriOffsetDays: Int = 0,
        includeObservances: Boolean = false,
        overrides: List<HolidayOverride> = emptyList()
    ): List<ResolvedHoliday> {
        return HolidayRuleEngine.resolveYear(
            year = year,
            officialFile = loadOfficialFile(year),
            overrides = overrides,
            hijriOffsetDays = hijriOffsetDays,
            includeObservances = includeObservances
        )
    }

    fun getHolidaysInRange(
        startDate: LocalDate,
        endDate: LocalDate,
        hijriOffsetDays: Int = 0,
        includeObservances: Boolean = false,
        overrides: List<HolidayOverride> = emptyList()
    ): List<ResolvedHoliday> {
        val years = (startDate.year..endDate.year)
        return years
            .flatMap { y ->
                getHolidaysForYear(
                    year = y,
                    hijriOffsetDays = hijriOffsetDays,
                    includeObservances = includeObservances,
                    overrides = overrides
                )
            }
            .filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
            .sortedWith(compareBy({ it.date }, { !it.isOffDay }, { it.title }))
    }

    fun getUpcomingHolidays(
        fromDate: LocalDate,
        limit: Int = 3,
        hijriOffsetDays: Int = 0,
        includeObservances: Boolean = false,
        overrides: List<HolidayOverride> = emptyList()
    ): List<ResolvedHoliday> {
        return getHolidaysInRange(
            startDate = fromDate,
            endDate = fromDate.plusYears(1),
            hijriOffsetDays = hijriOffsetDays,
            includeObservances = includeObservances,
            overrides = overrides
        ).take(limit)
    }
}

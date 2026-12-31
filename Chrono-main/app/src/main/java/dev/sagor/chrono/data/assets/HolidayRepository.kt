package dev.sagor.chrono.data.assets

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sagor.chrono.data.local.dao.HolidayOverrideDao
import dev.sagor.chrono.data.local.entity.HolidayOverrideEntity
import dev.sagor.chrono.domain.holiday.HolidayColors
import dev.sagor.chrono.domain.holiday.HolidayOverrideRecord
import dev.sagor.chrono.domain.holiday.HolidayRuleEngine
import dev.sagor.chrono.domain.holiday.HolidayRulesFile
import dev.sagor.chrono.domain.holiday.HolidayType
import dev.sagor.chrono.domain.holiday.OfficialHolidayFile
import dev.sagor.chrono.domain.holiday.ResolvedHoliday
import dev.sagor.chrono.domain.model.EventOccurrence
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thread-safe offline holiday repository backed by:
 *   1. User overrides in Room (holiday_overrides)
 *   2. Official yearly Bangladesh gazette assets (assets/holidays/bd_official_<year>.json)
 *   3. Rule engine definitions (assets/holidays/rules.json)
 */
@Singleton
class HolidayRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json,
    private val overrideDao: HolidayOverrideDao
) {
    companion object {
        private const val TAG = "HolidayRepository"
        private const val RULES_ASSET = "holidays/rules.json"
    }

    private val officialCache = ConcurrentHashMap<Int, OfficialHolidayFile>()
    private val missingOfficialYears = ConcurrentHashMap.newKeySet<Int>()
    private val resolutionCache = ConcurrentHashMap<String, HolidayRuleEngine.YearResolution>()

    @Volatile
    private var cachedRules: HolidayRulesFile? = null
    private val rulesLock = Any()

    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    val overridesFlow: Flow<List<HolidayOverrideRecord>> = overrideDao.observeAll().map { list ->
        list.map { it.toRecord() }
    }

    private fun loadRules(): HolidayRulesFile {
        cachedRules?.let { return it }
        synchronized(rulesLock) {
            cachedRules?.let { return it }
            return try {
                val raw = context.assets.open(RULES_ASSET).bufferedReader().use { it.readText() }
                val parsed = json.decodeFromString(HolidayRulesFile.serializer(), raw)
                cachedRules = parsed
                _loadError.value = null
                parsed
            } catch (err: Exception) {
                Log.e(TAG, "Failed to load $RULES_ASSET", err)
                _loadError.value = err.localizedMessage ?: "Failed to load holiday rules"
                HolidayRulesFile()
            }
        }
    }

    fun loadOfficialFile(year: Int): OfficialHolidayFile? {
        officialCache[year]?.let { return it }
        if (year in missingOfficialYears) return null

        val fileName = "holidays/bd_official_$year.json"
        return try {
            val raw = context.assets.open(fileName).bufferedReader().use { it.readText() }
            val parsed = json.decodeFromString(OfficialHolidayFile.serializer(), raw)
            officialCache[year] = parsed
            parsed
        } catch (_: java.io.FileNotFoundException) {
            missingOfficialYears.add(year)
            null
        } catch (err: Exception) {
            Log.e(TAG, "Failed to parse $fileName", err)
            _loadError.value = err.localizedMessage ?: "Failed to load $fileName"
            missingOfficialYears.add(year)
            null
        }
    }

    fun resolveYear(
        year: Int,
        overrides: List<HolidayOverrideRecord> = emptyList(),
        hijriOffsetDays: Int = 0,
        showPublicHolidays: Boolean = true,
        showNationalObservances: Boolean = true,
        showInternationalDays: Boolean = true
    ): HolidayRuleEngine.YearResolution {
        val ovHash = overrides.filter { it.year == year }.hashCode()
        val cacheKey = "$year|$hijriOffsetDays|$showPublicHolidays|$showNationalObservances|$showInternationalDays|$ovHash"
        resolutionCache[cacheKey]?.let { return it }

        val resolution = HolidayRuleEngine.resolveYear(
            year = year,
            rules = loadRules().rules,
            officialFile = loadOfficialFile(year),
            overrides = overrides,
            hijriOffsetDays = hijriOffsetDays,
            showPublicHolidays = showPublicHolidays,
            showNationalObservances = showNationalObservances,
            showInternationalDays = showInternationalDays
        )
        if (resolutionCache.size > 64) resolutionCache.clear()
        resolutionCache[cacheKey] = resolution
        return resolution
    }

    fun invalidateCache() {
        resolutionCache.clear()
    }

    suspend fun getAllOverridesOnce(): List<HolidayOverrideRecord> =
        overrideDao.getAllOnce().map { it.toRecord() }

    suspend fun saveOverride(holidayKey: String, year: Int, newDate: LocalDate) {
        overrideDao.upsert(
            HolidayOverrideEntity(
                holidayKey = holidayKey,
                year = year,
                overrideEpochDay = newDate.toEpochDay(),
                isHidden = false
            )
        )
        invalidateCache()
    }

    suspend fun resetOverride(holidayKey: String, year: Int) {
        overrideDao.delete(holidayKey, year)
        invalidateCache()
    }

    fun getResolvedHolidaysInRange(
        startDate: LocalDate,
        endDate: LocalDate,
        overrides: List<HolidayOverrideRecord> = emptyList(),
        hijriOffsetDays: Int = 0,
        showPublicHolidays: Boolean = true,
        showNationalObservances: Boolean = true,
        showInternationalDays: Boolean = true
    ): List<ResolvedHoliday> {
        return (startDate.year..endDate.year)
            .flatMap { y ->
                resolveYear(
                    year = y,
                    overrides = overrides,
                    hijriOffsetDays = hijriOffsetDays,
                    showPublicHolidays = showPublicHolidays,
                    showNationalObservances = showNationalObservances,
                    showInternationalDays = showInternationalDays
                ).holidays
            }
            .filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
    }

    fun getUpcomingHolidays(
        fromDate: LocalDate,
        limit: Int = 3,
        overrides: List<HolidayOverrideRecord> = emptyList(),
        hijriOffsetDays: Int = 0,
        includeObservances: Boolean = false
    ): List<ResolvedHoliday> {
        return getResolvedHolidaysInRange(
            startDate = fromDate,
            endDate = fromDate.plusYears(1),
            overrides = overrides,
            hijriOffsetDays = hijriOffsetDays,
            showPublicHolidays = true,
            showNationalObservances = includeObservances,
            showInternationalDays = includeObservances
        ).take(limit)
    }

    /**
     * Backward-compatible EventOccurrence range query used by CalendarRepositoryImpl and widgets.
     * ONLY public holidays (isOffDay == true) have isHoliday = true.
     */
    fun getHolidaysInRange(
        startDate: LocalDate,
        endDate: LocalDate,
        overrides: List<HolidayOverrideRecord> = emptyList(),
        hijriOffsetDays: Int = 0,
        showPublicHolidays: Boolean = true,
        showNationalObservances: Boolean = true,
        showInternationalDays: Boolean = true,
        isBangla: Boolean = Locale.getDefault().language.equals("bn", ignoreCase = true)
    ): List<EventOccurrence> {
        val zone = ZoneId.systemDefault()
        return getResolvedHolidaysInRange(
            startDate = startDate,
            endDate = endDate,
            overrides = overrides,
            hijriOffsetDays = hijriOffsetDays,
            showPublicHolidays = showPublicHolidays,
            showNationalObservances = showNationalObservances,
            showInternationalDays = showInternationalDays
        ).mapIndexed { idx, item -> item.toEventOccurrence(idx, zone, isBangla) }
    }

    fun searchHolidays(
        query: String,
        overrides: List<HolidayOverrideRecord> = emptyList(),
        hijriOffsetDays: Int = 0,
        showPublicHolidays: Boolean = true,
        showNationalObservances: Boolean = true,
        showInternationalDays: Boolean = true,
        isBangla: Boolean = Locale.getDefault().language.equals("bn", ignoreCase = true)
    ): List<EventOccurrence> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        val nowYear = LocalDate.now().year
        val zone = ZoneId.systemDefault()
        return ((nowYear - 1)..(nowYear + 1))
            .flatMap { y ->
                resolveYear(
                    year = y,
                    overrides = overrides,
                    hijriOffsetDays = hijriOffsetDays,
                    showPublicHolidays = showPublicHolidays,
                    showNationalObservances = showNationalObservances,
                    showInternationalDays = showInternationalDays
                ).holidays
            }
            .filter { item ->
                item.titleEn.contains(trimmed, ignoreCase = true) ||
                    item.titleBn.contains(trimmed, ignoreCase = true) ||
                    item.descEn.contains(trimmed, ignoreCase = true) ||
                    item.descBn.contains(trimmed, ignoreCase = true)
            }
            .mapIndexed { idx, item -> item.toEventOccurrence(idx, zone, isBangla) }
    }

    private fun ResolvedHoliday.toEventOccurrence(
        idx: Int,
        zone: ZoneId,
        isBangla: Boolean
    ): EventOccurrence {
        val label = when (type) {
            HolidayType.PUBLIC_GENERAL,
            HolidayType.PUBLIC_EXECUTIVE,
            HolidayType.PUBLIC_REGIONAL -> if (isBangla) "সরকারি ছুটি" else "Public Holiday"
            HolidayType.NATIONAL_OBSERVANCE -> if (isBangla) "জাতীয় দিবস" else "Observance"
            HolidayType.INTERNATIONAL -> if (isBangla) "আন্তর্জাতিক" else "International"
        }
        val stableEventId = -((key.hashCode().toLong() and 0x7FFFFFFFL) + 10_000L + idx.toLong() * 0L)
        return EventOccurrence(
            eventId = stableEventId,
            title = localizedTitle(isBangla),
            description = localizedDescription(isBangla),
            location = regionNote.orEmpty(),
            occurrenceDate = date,
            startDateTime = ZonedDateTime.of(date, LocalTime.MIDNIGHT, zone),
            endDateTime = ZonedDateTime.of(date, LocalTime.of(23, 59, 59), zone),
            isAllDay = true,
            categoryId = 4L,
            categoryName = label,
            categoryColorArgb = HolidayColors.colorForType(type),
            isRecurring = false,
            isHoliday = isOffDay,
            holidayType = type,
            isTentativeHoliday = tentative,
            holidayRegionNote = regionNote,
            holidayKey = key
        )
    }

    private fun HolidayOverrideEntity.toRecord() = HolidayOverrideRecord(
        holidayKey = holidayKey,
        year = year,
        overrideEpochDay = overrideEpochDay,
        isHidden = isHidden
    )
}

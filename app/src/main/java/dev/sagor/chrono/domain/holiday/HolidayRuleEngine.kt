package dev.sagor.chrono.domain.holiday

import dev.sagor.chrono.domain.calendar.SecondaryCalendarConverter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit

/**
 * Pure-Kotlin Bangladesh & global holiday rule engine.
 *
 * Strict precedence:
 *   1. User override (Room holiday_overrides)
 *   2. Official yearly gazette file (bd_official_<year>.json)
 *   3. Rule engine (rules.json)
 *
 * Rules:
 * - For years WITH an official file: public holidays (isOffDay == true) come ONLY from that file.
 * - For years WITHOUT an official file: public holidays come from rules and ALL are marked tentative = true.
 * - National/religious observances and international days ALWAYS come from rules.json.
 * - Overriding a group anchor (offset == 0, e.g. Eid-ul-Fitr, Eid-ul-Azha, Durga Puja Bijoya Dashami)
 *   shifts every sibling sharing the same group by the same day delta.
 */
object HolidayRuleEngine {

    data class YearResolution(
        val year: Int,
        val hasOfficialFile: Boolean,
        val officialSource: String,
        val holidays: List<ResolvedHoliday>
    )

    fun resolveYear(
        year: Int,
        rules: List<HolidayRuleEntry>,
        officialFile: OfficialHolidayFile? = null,
        overrides: List<HolidayOverrideRecord> = emptyList(),
        hijriOffsetDays: Int = 0,
        showPublicHolidays: Boolean = true,
        showNationalObservances: Boolean = true,
        showInternationalDays: Boolean = true
    ): YearResolution {
        val hasOfficial = officialFile != null &&
            officialFile.year == year &&
            officialFile.holidays.isNotEmpty()

        val resolvedByKey = linkedMapOf<String, ResolvedHoliday>()

        // 1. Evaluate rules.
        // If this year has an official gazette file, skip rule-generated PUBLIC holidays completely
        // so public holidays come strictly from the official file.
        for (rule in rules) {
            if (hasOfficial && rule.type.isOffDay) continue
            val date = evaluateRuleDate(rule, year, hijriOffsetDays) ?: continue
            val isTentative = if (!hasOfficial && rule.type.isOffDay) {
                true
            } else {
                rule.tentative || rule.kind == RuleKind.HIJRI_DATE || rule.kind == RuleKind.LAST_FRIDAY_OF_HIJRI_MONTH
            }
            resolvedByKey[rule.key] = ResolvedHoliday(
                key = rule.key,
                date = date,
                titleEn = rule.titleEn,
                titleBn = rule.titleBn,
                descEn = rule.descEn,
                descBn = rule.descBn,
                type = rule.type,
                source = HolidaySource.RULE,
                tentative = isTentative,
                regionNote = rule.regionNote,
                group = rule.group,
                offset = rule.offset
            )
        }

        // 2. Load official file entries for public holidays.
        if (hasOfficial && officialFile != null) {
            for (entry in officialFile.holidays) {
                val parsedDate = runCatching { LocalDate.parse(entry.date) }.getOrNull() ?: continue
                resolvedByKey[entry.key] = ResolvedHoliday(
                    key = entry.key,
                    date = parsedDate,
                    titleEn = entry.titleEn,
                    titleBn = entry.titleBn.ifBlank { entry.titleEn },
                    descEn = entry.descEn,
                    descBn = entry.descBn.ifBlank { entry.descEn },
                    type = entry.type,
                    source = HolidaySource.OFFICIAL,
                    tentative = entry.tentative,
                    regionNote = entry.regionNote,
                    group = entry.group,
                    offset = entry.offset
                )
            }
        }

        // 3. Apply user overrides for this year (OVERRIDE > OFFICIAL > RULE)
        val yearOverrides = overrides.filter { it.year == year }.associateBy { it.holidayKey }
        val groupShiftDays = mutableMapOf<String, Long>()
        val hiddenKeys = mutableSetOf<String>()

        for ((key, ov) in yearOverrides) {
            val existing = resolvedByKey[key] ?: continue
            if (ov.isHidden) {
                hiddenKeys.add(key)
                continue
            }
            val overrideEpoch = ov.overrideEpochDay ?: continue
            val newDate = LocalDate.ofEpochDay(overrideEpoch)
            if (existing.isAnchor && existing.group != null) {
                val delta = ChronoUnit.DAYS.between(existing.date, newDate)
                if (delta != 0L) {
                    groupShiftDays[existing.group] = delta
                }
            }
            resolvedByKey[key] = existing.copy(
                date = newDate,
                source = HolidaySource.OVERRIDE,
                tentative = false,
                isOverridden = true
            )
        }

        // 4. Shift linked siblings in any group whose anchor was overridden
        if (groupShiftDays.isNotEmpty()) {
            for ((key, item) in resolvedByKey.entries.toList()) {
                if (key in yearOverrides) continue
                val g = item.group ?: continue
                val delta = groupShiftDays[g] ?: continue
                resolvedByKey[key] = item.copy(
                    date = item.date.plusDays(delta),
                    source = HolidaySource.OVERRIDE,
                    tentative = false,
                    isOverridden = true
                )
            }
        }

        val filtered = resolvedByKey.values
            .filter { item ->
                if (item.key in hiddenKeys) return@filter false
                when (item.type) {
                    HolidayType.PUBLIC_GENERAL,
                    HolidayType.PUBLIC_EXECUTIVE,
                    HolidayType.PUBLIC_REGIONAL -> showPublicHolidays
                    HolidayType.NATIONAL_OBSERVANCE -> showNationalObservances
                    HolidayType.INTERNATIONAL -> showInternationalDays
                }
            }
            .sortedWith(
                compareBy(
                    { it.date },
                    { !it.isOffDay },
                    { it.type.ordinal },
                    { it.titleEn }
                )
            )

        return YearResolution(
            year = year,
            hasOfficialFile = hasOfficial,
            officialSource = if (hasOfficial && officialFile != null) officialFile.source else "",
            holidays = filtered
        )
    }

    fun evaluateRuleDate(
        rule: HolidayRuleEntry,
        year: Int,
        hijriOffsetDays: Int = 0
    ): LocalDate? {
        return when (rule.kind) {
            RuleKind.FIXED_GREGORIAN -> {
                val ym = YearMonth.of(year, rule.month.coerceIn(1, 12))
                LocalDate.of(year, ym.monthValue, rule.day.coerceIn(1, ym.lengthOfMonth()))
            }
            RuleKind.NTH_WEEKDAY -> {
                val dow = rule.parsedWeekday() ?: return null
                nthWeekdayOfMonth(year, rule.month, dow, rule.nth)
            }
            RuleKind.BANGLA_DATE -> {
                findBanglaDateInGregorianYear(year, rule.month, rule.day)
            }
            RuleKind.HIJRI_DATE -> {
                findHijriDateInGregorianYear(year, rule.month, rule.day, hijriOffsetDays)
                    ?.plusDays(rule.offset.toLong())
            }
            RuleKind.LAST_FRIDAY_OF_HIJRI_MONTH -> {
                findLastFridayOfHijriMonth(year, rule.month, hijriOffsetDays)
            }
        }
    }

    fun nthWeekdayOfMonth(year: Int, month: Int, dayOfWeek: DayOfWeek, occurrence: Int): LocalDate? {
        if (occurrence <= 0) return null
        val first = LocalDate.of(year, month.coerceIn(1, 12), 1)
        val delta = (dayOfWeek.value - first.dayOfWeek.value + 7) % 7
        val targetDay = 1 + delta + (occurrence - 1) * 7
        val ym = YearMonth.of(year, first.monthValue)
        return if (targetDay <= ym.lengthOfMonth()) LocalDate.of(year, first.monthValue, targetDay) else null
    }

    fun findBanglaDateInGregorianYear(year: Int, banglaMonth: Int, banglaDay: Int): LocalDate? {
        var d = LocalDate.of(year, 1, 1)
        val end = LocalDate.of(year, 12, 31)
        while (!d.isAfter(end)) {
            val b = SecondaryCalendarConverter.toBangla(d)
            if (b.monthNumber == banglaMonth && b.day == banglaDay) return d
            d = d.plusDays(1)
        }
        return null
    }

    fun findHijriDateInGregorianYear(
        year: Int,
        hijriMonth: Int,
        hijriDay: Int,
        offsetDays: Int
    ): LocalDate? {
        val startHijriYear = HijrahDate.from(LocalDate.of(year, 1, 1)).get(ChronoField.YEAR) - 1
        val endHijriYear = HijrahDate.from(LocalDate.of(year, 12, 31)).get(ChronoField.YEAR) + 1
        for (hYear in startHijriYear..endHijriYear) {
            val base = runCatching {
                LocalDate.from(HijrahDate.of(hYear, hijriMonth, hijriDay))
            }.getOrNull() ?: continue
            // Match SecondaryCalendarConverter.toHijri convention: offset > 0 shifts Hijri day forward,
            // so the corresponding Gregorian date moves earlier by offsetDays.
            val adjusted = base.minusDays(offsetDays.toLong())
            if (adjusted.year == year) return adjusted
        }
        return null
    }

    fun findLastFridayOfHijriMonth(
        year: Int,
        hijriMonth: Int,
        offsetDays: Int
    ): LocalDate? {
        val startHijriYear = HijrahDate.from(LocalDate.of(year, 1, 1)).get(ChronoField.YEAR) - 1
        val endHijriYear = HijrahDate.from(LocalDate.of(year, 12, 31)).get(ChronoField.YEAR) + 1
        for (hYear in startHijriYear..endHijriYear) {
            val firstOfMonth = runCatching { HijrahDate.of(hYear, hijriMonth, 1) }.getOrNull() ?: continue
            val monthLength = firstOfMonth.lengthOfMonth()
            val lastGregorian = LocalDate.from(firstOfMonth)
                .plusDays((monthLength - 1).toLong())
                .minusDays(offsetDays.toLong())
            val firstGregorian = LocalDate.from(firstOfMonth).minusDays(offsetDays.toLong())
            var candidate = lastGregorian
            while (!candidate.isBefore(firstGregorian)) {
                if (candidate.dayOfWeek == DayOfWeek.FRIDAY) {
                    if (candidate.year == year) return candidate
                    break
                }
                candidate = candidate.minusDays(1)
            }
        }
        return null
    }
}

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
 * Precedence: OVERRIDE > OFFICIAL > RULE.
 * If an anchor holiday in a group (e.g., Eid-ul-Fitr / Eid-ul-Azha) is overridden,
 * every other holiday sharing the same groupId shifts by the same day delta.
 * Years without an official gazette file mark public holidays (GENERAL/EXECUTIVE) as tentative.
 */
object HolidayRuleEngine {

    val defaultBangladeshRules: List<HolidayRule> = listOf(
        HolidayRule.FixedGregorian("bd_language_day", "Shaheed Day & Int'l Mother Language Day", "শহীদ দিবস ও আন্তর্জাতিক মাতৃভাষা দিবস", 2, 21, HolidayCategory.GENERAL),
        HolidayRule.FixedGregorian("bd_independence_day", "Independence and National Day", "স্বাধীনতা ও জাতীয় দিবস", 3, 26, HolidayCategory.GENERAL),
        HolidayRule.BanglaSolarDate("bd_pohela_boishakh", "Pahela Baishakh (Bangla New Year)", "পহেলা বৈশাখ (বাংলা নববর্ষ)", 1, 1, HolidayCategory.GENERAL),
        HolidayRule.FixedGregorian("bd_may_day", "May Day", "মে দিবস", 5, 1, HolidayCategory.GENERAL),
        HolidayRule.FixedGregorian("bd_july_uprising", "July Mass Uprising Day", "জুলাই গণঅভ্যুত্থান দিবস", 8, 5, HolidayCategory.GENERAL),
        HolidayRule.FixedGregorian("bd_revolution_day", "National Revolution & Solidarity Day", "জাতীয় বিপ্লব ও সংহতি দিবস", 11, 7, HolidayCategory.GENERAL),
        HolidayRule.FixedGregorian("bd_victory_day", "Victory Day", "বিজয় দিবস", 12, 16, HolidayCategory.GENERAL),
        HolidayRule.FixedGregorian("bd_christmas", "Christmas Day", "বড়দিন", 12, 25, HolidayCategory.GENERAL),

        // Lunar / Hijri rules (anchor + sibling days in Eid groups)
        HolidayRule.HijriDateRule("bd_shab_e_barat", "Shab-e-Barat", "শবে বরাত", 8, 15, category = HolidayCategory.EXECUTIVE),
        HolidayRule.HijriDateRule("bd_shab_e_qadr", "Shab-e-Qadr", "শবে কদর", 9, 27, category = HolidayCategory.EXECUTIVE),
        HolidayRule.HijriDateRule("bd_eid_fitr_pre2", "Eid-ul-Fitr (Holiday)", "ঈদুল ফিতর (ছাড়)", 10, 1, dayOffsetFromBase = -2, category = HolidayCategory.EXECUTIVE, groupId = "eid_fitr"),
        HolidayRule.HijriDateRule("bd_eid_fitr_pre1", "Eid-ul-Fitr (Eve)", "ঈদুল ফিতর (পূর্বদিন)", 10, 1, dayOffsetFromBase = -1, category = HolidayCategory.EXECUTIVE, groupId = "eid_fitr"),
        HolidayRule.HijriDateRule("bd_eid_fitr_day", "Eid-ul-Fitr", "ঈদুল ফিতর", 10, 1, category = HolidayCategory.GENERAL, groupId = "eid_fitr", isAnchor = true),
        HolidayRule.HijriDateRule("bd_eid_fitr_post1", "Eid-ul-Fitr (2nd Day)", "ঈদুল ফিতর (২য় দিন)", 10, 1, dayOffsetFromBase = 1, category = HolidayCategory.EXECUTIVE, groupId = "eid_fitr"),
        HolidayRule.HijriDateRule("bd_eid_fitr_post2", "Eid-ul-Fitr (3rd Day)", "ঈদুল ফিতর (৩য় দিন)", 10, 1, dayOffsetFromBase = 2, category = HolidayCategory.EXECUTIVE, groupId = "eid_fitr"),

        HolidayRule.HijriDateRule("bd_eid_azha_pre2", "Eid-ul-Azha (Holiday)", "ঈদুল আজহা (ছাড়)", 12, 10, dayOffsetFromBase = -2, category = HolidayCategory.EXECUTIVE, groupId = "eid_azha"),
        HolidayRule.HijriDateRule("bd_eid_azha_pre1", "Eid-ul-Azha (Arafat)", "ঈদুল আজহা (আরাফাত)", 12, 10, dayOffsetFromBase = -1, category = HolidayCategory.EXECUTIVE, groupId = "eid_azha"),
        HolidayRule.HijriDateRule("bd_eid_azha_day", "Eid-ul-Azha", "ঈদুল আজহা", 12, 10, category = HolidayCategory.GENERAL, groupId = "eid_azha", isAnchor = true),
        HolidayRule.HijriDateRule("bd_eid_azha_post1", "Eid-ul-Azha (2nd Day)", "ঈদুল আজহা (২য় দিন)", 12, 10, dayOffsetFromBase = 1, category = HolidayCategory.EXECUTIVE, groupId = "eid_azha"),
        HolidayRule.HijriDateRule("bd_eid_azha_post2", "Eid-ul-Azha (3rd Day)", "ঈদুল আজহা (৩য় দিন)", 12, 10, dayOffsetFromBase = 2, category = HolidayCategory.EXECUTIVE, groupId = "eid_azha"),

        HolidayRule.HijriDateRule("bd_ashura", "Ashura", "আশুরা", 1, 10, category = HolidayCategory.EXECUTIVE),
        HolidayRule.HijriDateRule("bd_milad_un_nabi", "Eid-e-Milad-un-Nabi (S)", "ঈদে মিলাদুন্নবী (সা.)", 3, 12, category = HolidayCategory.GENERAL),

        // Observances (global)
        HolidayRule.FixedGregorian("obs_new_year", "New Year's Day", "ইংরেজি নববর্ষ", 1, 1, HolidayCategory.OBSERVANCE, isOffDay = false),
        HolidayRule.FixedGregorian("obs_womens_day", "International Women's Day", "আন্তর্জাতিক নারী দিবস", 3, 8, HolidayCategory.OBSERVANCE, isOffDay = false),
        HolidayRule.NthWeekdayOfMonth("obs_mothers_day", "Mother's Day", "মা দিবস", 5, DayOfWeek.SUNDAY, 2, HolidayCategory.OBSERVANCE, isOffDay = false),
        HolidayRule.NthWeekdayOfMonth("obs_fathers_day", "Father's Day", "বাবা দিবস", 6, DayOfWeek.SUNDAY, 3, HolidayCategory.OBSERVANCE, isOffDay = false),
        HolidayRule.FixedGregorian("obs_earth_day", "Earth Day", "ধরিত্রী দিবস", 4, 22, HolidayCategory.OBSERVANCE, isOffDay = false)
    )

    fun resolveYear(
        year: Int,
        rules: List<HolidayRule> = defaultBangladeshRules,
        officialFile: OfficialHolidayFile? = null,
        overrides: List<HolidayOverride> = emptyList(),
        hijriOffsetDays: Int = 0,
        includeObservances: Boolean = true
    ): List<ResolvedHoliday> {
        val hasOfficialFile = officialFile != null && officialFile.year == year && officialFile.holidays.isNotEmpty()
        val resolvedById = linkedMapOf<String, ResolvedHoliday>()

        // 1. Evaluate base rules
        for (rule in rules) {
            val date = evaluateRuleDate(rule, year, hijriOffsetDays) ?: continue
            val isPublic = rule.category == HolidayCategory.GENERAL || rule.category == HolidayCategory.EXECUTIVE
            resolvedById[rule.id] = ResolvedHoliday(
                id = rule.id,
                date = date,
                title = rule.title,
                titleBn = rule.titleBn,
                category = rule.category,
                isOffDay = rule.isOffDay,
                source = HolidaySource.RULE,
                isTentative = if (!hasOfficialFile && isPublic) true else rule.moonSightingDependent && !hasOfficialFile,
                region = rule.region,
                groupId = rule.groupId,
                isAnchor = rule.isAnchor
            )
        }

        // 2. Overlay official entries (OFFICIAL > RULE)
        if (hasOfficialFile) {
            for (entry in officialFile!!.holidays) {
                val parsedDate = runCatching { LocalDate.parse(entry.date) }.getOrNull() ?: continue
                resolvedById[entry.id] = ResolvedHoliday(
                    id = entry.id,
                    date = parsedDate,
                    title = entry.title,
                    titleBn = entry.titleBn.ifBlank { entry.title },
                    category = entry.category,
                    isOffDay = entry.isOffDay,
                    source = HolidaySource.OFFICIAL,
                    isTentative = entry.moonSightingDependent,
                    region = entry.region,
                    groupId = entry.groupId,
                    isAnchor = entry.isAnchor
                )
            }
        }

        // 3. Apply user overrides (OVERRIDE > OFFICIAL > RULE) and track Eid/group anchor deltas
        val overrideMap = overrides.associateBy { it.id }
        val groupShiftDays = mutableMapOf<String, Long>()

        for ((id, ov) in overrideMap) {
            val existing = resolvedById[id] ?: continue
            if (existing.isAnchor && existing.groupId != null) {
                val delta = ChronoUnit.DAYS.between(existing.date, ov.overrideDate)
                if (delta != 0L) {
                    groupShiftDays[existing.groupId] = delta
                }
            }
            resolvedById[id] = existing.copy(
                date = ov.overrideDate,
                source = HolidaySource.OVERRIDE,
                isTentative = false
            )
        }

        // 4. Shift sibling holidays in any group whose anchor was overridden (unless individually overridden)
        if (groupShiftDays.isNotEmpty()) {
            for ((id, item) in resolvedById.entries.toList()) {
                if (id in overrideMap) continue
                val gId = item.groupId ?: continue
                val delta = groupShiftDays[gId] ?: continue
                resolvedById[id] = item.copy(
                    date = item.date.plusDays(delta),
                    source = HolidaySource.OVERRIDE,
                    isTentative = false
                )
            }
        }

        return resolvedById.values
            .filter { includeObservances || it.isOffDay }
            .sortedWith(compareBy({ it.date }, { !it.isOffDay }, { it.title }))
    }

    fun evaluateRuleDate(rule: HolidayRule, year: Int, hijriOffsetDays: Int = 0): LocalDate? {
        return when (rule) {
            is HolidayRule.FixedGregorian -> {
                val ym = YearMonth.of(year, rule.month)
                LocalDate.of(year, rule.month, rule.day.coerceAtMost(ym.lengthOfMonth()))
            }
            is HolidayRule.NthWeekdayOfMonth -> {
                nthWeekdayOfMonth(year, rule.month, rule.dayOfWeek, rule.occurrence)
            }
            is HolidayRule.BanglaSolarDate -> {
                findBanglaDateInGregorianYear(year, rule.banglaMonth, rule.banglaDay)
            }
            is HolidayRule.HijriDateRule -> {
                findHijriDateInGregorianYear(year, rule.hijriMonth, rule.hijriDay, hijriOffsetDays)
                    ?.plusDays(rule.dayOffsetFromBase.toLong())
            }
        }
    }

    fun nthWeekdayOfMonth(year: Int, month: Int, dayOfWeek: DayOfWeek, occurrence: Int): LocalDate? {
        if (occurrence <= 0) return null
        val first = LocalDate.of(year, month, 1)
        val delta = (dayOfWeek.value - first.dayOfWeek.value + 7) % 7
        val targetDay = 1 + delta + (occurrence - 1) * 7
        val ym = YearMonth.of(year, month)
        return if (targetDay <= ym.lengthOfMonth()) LocalDate.of(year, month, targetDay) else null
    }

    private fun findBanglaDateInGregorianYear(year: Int, banglaMonth: Int, banglaDay: Int): LocalDate? {
        var d = LocalDate.of(year, 1, 1)
        val end = LocalDate.of(year, 12, 31)
        while (!d.isAfter(end)) {
            val b = SecondaryCalendarConverter.toBangla(d)
            if (b.monthNumber == banglaMonth && b.day == banglaDay) return d
            d = d.plusDays(1)
        }
        return null
    }

    private fun findHijriDateInGregorianYear(
        year: Int,
        hijriMonth: Int,
        hijriDay: Int,
        offsetDays: Int
    ): LocalDate? {
        val jan1 = LocalDate.of(year, 1, 1)
        val dec31 = LocalDate.of(year, 12, 31)
        val startHijriYear = HijrahDate.from(jan1).get(ChronoField.YEAR) - 1
        val endHijriYear = HijrahDate.from(dec31).get(ChronoField.YEAR) + 1
        for (hYear in startHijriYear..endHijriYear) {
            val base = runCatching {
                LocalDate.from(HijrahDate.of(hYear, hijriMonth, hijriDay))
            }.getOrNull() ?: continue
            // Match SecondaryCalendarConverter.toHijri convention: offset > 0 shifts Hijri day forward,
            // so the corresponding Gregorian date is earlier by offsetDays.
            val adjusted = base.minusDays(offsetDays.toLong())
            if (adjusted.year == year) return adjusted
        }
        return null
    }
}

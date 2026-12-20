package dev.sagor.chrono.domain.holiday

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate

@Serializable
enum class HolidayCategory {
    GENERAL,
    EXECUTIVE,
    OBSERVANCE
}

@Serializable
enum class HolidaySource {
    RULE,
    OFFICIAL,
    OVERRIDE
}

@Serializable
data class OfficialHolidayEntry(
    val id: String,
    val date: String,
    val title: String,
    val titleBn: String = "",
    val category: HolidayCategory,
    val isOffDay: Boolean = true,
    val region: String? = null,
    val groupId: String? = null,
    val isAnchor: Boolean = false,
    val moonSightingDependent: Boolean = false
)

@Serializable
data class OfficialHolidayFile(
    val country: String = "BD",
    val year: Int,
    val holidays: List<OfficialHolidayEntry> = emptyList()
)

sealed interface HolidayRule {
    val id: String
    val title: String
    val titleBn: String
    val category: HolidayCategory
    val isOffDay: Boolean
    val region: String?
    val groupId: String?
    val isAnchor: Boolean
    val moonSightingDependent: Boolean

    data class FixedGregorian(
        override val id: String,
        override val title: String,
        override val titleBn: String,
        val month: Int,
        val day: Int,
        override val category: HolidayCategory = HolidayCategory.GENERAL,
        override val isOffDay: Boolean = true,
        override val region: String? = null,
        override val groupId: String? = null,
        override val isAnchor: Boolean = false,
        override val moonSightingDependent: Boolean = false
    ) : HolidayRule

    data class NthWeekdayOfMonth(
        override val id: String,
        override val title: String,
        override val titleBn: String,
        val month: Int,
        val dayOfWeek: DayOfWeek,
        val occurrence: Int, // 1 = first, 2 = second, ...
        override val category: HolidayCategory = HolidayCategory.OBSERVANCE,
        override val isOffDay: Boolean = false,
        override val region: String? = null,
        override val groupId: String? = null,
        override val isAnchor: Boolean = false,
        override val moonSightingDependent: Boolean = false
    ) : HolidayRule

    data class BanglaSolarDate(
        override val id: String,
        override val title: String,
        override val titleBn: String,
        val banglaMonth: Int,
        val banglaDay: Int,
        override val category: HolidayCategory = HolidayCategory.GENERAL,
        override val isOffDay: Boolean = true,
        override val region: String? = null,
        override val groupId: String? = null,
        override val isAnchor: Boolean = false,
        override val moonSightingDependent: Boolean = false
    ) : HolidayRule

    data class HijriDateRule(
        override val id: String,
        override val title: String,
        override val titleBn: String,
        val hijriMonth: Int,
        val hijriDay: Int,
        val dayOffsetFromBase: Int = 0,
        override val category: HolidayCategory = HolidayCategory.GENERAL,
        override val isOffDay: Boolean = true,
        override val region: String? = null,
        override val groupId: String? = null,
        override val isAnchor: Boolean = false,
        override val moonSightingDependent: Boolean = true
    ) : HolidayRule
}

data class HolidayOverride(
    val id: String,
    val overrideDate: LocalDate,
    val note: String? = null
)

data class ResolvedHoliday(
    val id: String,
    val date: LocalDate,
    val title: String,
    val titleBn: String,
    val category: HolidayCategory,
    val isOffDay: Boolean,
    val source: HolidaySource,
    val isTentative: Boolean,
    val region: String? = null,
    val groupId: String? = null,
    val isAnchor: Boolean = false
)

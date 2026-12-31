package dev.sagor.chrono.domain.holiday

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate

@Serializable
enum class HolidayType {
    PUBLIC_GENERAL,
    PUBLIC_EXECUTIVE,
    PUBLIC_REGIONAL,
    NATIONAL_OBSERVANCE,
    INTERNATIONAL;

    val isOffDay: Boolean
        get() = this == PUBLIC_GENERAL || this == PUBLIC_EXECUTIVE || this == PUBLIC_REGIONAL
}

@Serializable
enum class HolidaySource {
    RULE,
    OFFICIAL,
    OVERRIDE
}

@Serializable
enum class RuleKind {
    FIXED_GREGORIAN,
    NTH_WEEKDAY,
    BANGLA_DATE,
    HIJRI_DATE,
    LAST_FRIDAY_OF_HIJRI_MONTH
}

@Serializable
data class HolidayRuleEntry(
    val key: String,
    val kind: RuleKind,
    val month: Int,
    val day: Int = 1,
    val weekday: String? = null,
    val nth: Int = 1,
    val titleEn: String,
    val titleBn: String,
    val descEn: String = "",
    val descBn: String = "",
    val type: HolidayType,
    val tentative: Boolean = false,
    val regionNote: String? = null,
    val group: String? = null,
    val offset: Int = 0
) {
    fun parsedWeekday(): DayOfWeek? = weekday?.let {
        runCatching { DayOfWeek.valueOf(it.uppercase()) }.getOrNull()
    }
}

@Serializable
data class HolidayRulesFile(
    val version: Int = 1,
    val rules: List<HolidayRuleEntry> = emptyList()
)

@Serializable
data class OfficialHolidayEntry(
    val key: String,
    val date: String,
    val titleEn: String,
    val titleBn: String = "",
    val descEn: String = "",
    val descBn: String = "",
    val type: HolidayType,
    val tentative: Boolean = false,
    val regionNote: String? = null,
    val group: String? = null,
    val offset: Int = 0
)

@Serializable
data class OfficialHolidayFile(
    val country: String = "BD",
    val year: Int,
    val source: String = "",
    val holidays: List<OfficialHolidayEntry> = emptyList()
)

data class HolidayOverrideRecord(
    val holidayKey: String,
    val year: Int,
    val overrideEpochDay: Long? = null,
    val isHidden: Boolean = false
)

data class ResolvedHoliday(
    val key: String,
    val date: LocalDate,
    val titleEn: String,
    val titleBn: String,
    val descEn: String,
    val descBn: String,
    val type: HolidayType,
    val source: HolidaySource,
    val tentative: Boolean,
    val regionNote: String? = null,
    val group: String? = null,
    val offset: Int = 0,
    val isOverridden: Boolean = false
) {
    val isOffDay: Boolean get() = type.isOffDay
    val isAnchor: Boolean get() = group != null && offset == 0

    fun localizedTitle(isBangla: Boolean): String =
        if (isBangla && titleBn.isNotBlank()) titleBn else titleEn

    fun localizedDescription(isBangla: Boolean): String =
        if (isBangla && descBn.isNotBlank()) descBn else descEn
}

/**
 * Per-type accent colors readable across both light and dark surfaces.
 */
object HolidayColors {
    const val PUBLIC_ARGB: Long = 0xFFFF6B4A
    const val NATIONAL_ARGB: Long = 0xFF1B8A5A
    const val INTERNATIONAL_ARGB: Long = 0xFF1E78C8

    fun colorForType(type: HolidayType): Long = when (type) {
        HolidayType.PUBLIC_GENERAL,
        HolidayType.PUBLIC_EXECUTIVE,
        HolidayType.PUBLIC_REGIONAL -> PUBLIC_ARGB
        HolidayType.NATIONAL_OBSERVANCE -> NATIONAL_ARGB
        HolidayType.INTERNATIONAL -> INTERNATIONAL_ARGB
    }
}

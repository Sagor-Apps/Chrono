package dev.sagor.chrono.domain.model

/**
 * Customizable cards on the Home (Today Hub) screen.
 * Stable string keys are persisted in DataStore for forward compatibility.
 */
enum class HomeSectionId(
    val key: String,
    val titleBn: String,
    val titleEn: String,
    val subtitleBn: String
) {
    OVERDUE(
        key = "overdue",
        titleBn = "বকেয়া কাজ",
        titleEn = "Overdue Tasks",
        subtitleBn = "গত দিনের বাকি কাজগুলো (ফাঁকা থাকলে লুকানো)"
    ),
    HIGHLIGHT(
        key = "highlight",
        titleBn = "কাউন্টডাউন ও হাইলাইট",
        titleEn = "Countdown & Highlight",
        subtitleBn = "পরবর্তী ইভেন্টের কাউন্টডাউন ও আজকের সারাংশ"
    ),
    SCHEDULE(
        key = "schedule",
        titleBn = "আজকের সূচি",
        titleEn = "Today's Schedule",
        subtitleBn = "আজকের ইভেন্ট, কাজ ও অগ্রগতি রিং"
    ),
    NEXT_7_DAYS(
        key = "next7days",
        titleBn = "পরবর্তী ৭ দিন",
        titleEn = "Next 7 Days",
        subtitleBn = "ইভেন্ট ডট ও ছুটির চিহ্নসহ সাপ্তাহিক স্ট্রিপ"
    ),
    TOMORROW(
        key = "tomorrow",
        titleBn = "আগামীকাল",
        titleEn = "Tomorrow",
        subtitleBn = "আগামীকালের প্রথম ৪টি ইভেন্ট ও কাজ"
    ),
    BIRTHDAYS(
        key = "birthdays",
        titleBn = "জন্মদিন ও বার্ষিকী",
        titleEn = "Birthdays & Anniversaries",
        subtitleBn = "পরবর্তী ৩০ দিনের জন্মদিন ও বার্ষিকী"
    ),
    HOLIDAYS(
        key = "holidays",
        titleBn = "আসন্ন ছুটি",
        titleEn = "Upcoming Holidays",
        subtitleBn = "পরবর্তী ৩টি ছুটি ও আঞ্চলিক তথ্য"
    ),
    EXPLORE(
        key = "explore",
        titleBn = "আরও জানুন",
        titleEn = "Explore",
        subtitleBn = "বিশ্ব ক্যালেন্ডার, ছুটি ও চাঁদ, তারিখ ক্যালকুলেটর"
    );

    companion object {
        val defaultOrder: List<HomeSectionId> = entries.toList()
        private val byKey: Map<String, HomeSectionId> = entries.associateBy { it.key }

        fun fromKey(key: String): HomeSectionId? = byKey[key.trim().lowercase()]
    }
}

data class HomeSectionItem(
    val id: HomeSectionId,
    val enabled: Boolean = true
)

data class HomeCustomization(
    val items: List<HomeSectionItem> = HomeSectionId.defaultOrder.map { HomeSectionItem(it, true) }
) {
    val enabledOrderedIds: List<HomeSectionId>
        get() = items.filter { it.enabled }.map { it.id }

    fun isEnabled(id: HomeSectionId): Boolean =
        items.firstOrNull { it.id == id }?.enabled ?: true

    fun toggle(id: HomeSectionId, enabled: Boolean): HomeCustomization =
        copy(items = items.map { if (it.id == id) it.copy(enabled = enabled) else it })

    fun moveUp(id: HomeSectionId): HomeCustomization {
        val idx = items.indexOfFirst { it.id == id }
        if (idx <= 0) return this
        val mutable = items.toMutableList()
        val temp = mutable[idx - 1]
        mutable[idx - 1] = mutable[idx]
        mutable[idx] = temp
        return copy(items = mutable)
    }

    fun moveDown(id: HomeSectionId): HomeCustomization {
        val idx = items.indexOfFirst { it.id == id }
        if (idx < 0 || idx >= items.lastIndex) return this
        val mutable = items.toMutableList()
        val temp = mutable[idx + 1]
        mutable[idx + 1] = mutable[idx]
        mutable[idx] = temp
        return copy(items = mutable)
    }

    fun serializeOrder(): String = items.joinToString(",") { it.id.key }

    fun serializeDisabled(): String = items.filter { !it.enabled }.joinToString(",") { it.id.key }

    companion object {
        val DEFAULT = HomeCustomization()

        /**
         * Forward-compatible parser:
         * - Unknown keys are ignored safely.
         * - Missing known keys are appended at the end in default order with enabled = true.
         * - Blank/null rawOrder falls back cleanly to default order.
         */
        fun parse(rawOrder: String?, rawDisabled: String?): HomeCustomization {
            val disabledKeys = rawDisabled
                ?.split(",")
                ?.map { it.trim().lowercase() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty()

            val seen = LinkedHashSet<HomeSectionId>()
            rawOrder
                ?.split(",")
                ?.forEach { token ->
                    HomeSectionId.fromKey(token)?.let { seen.add(it) }
                }
            HomeSectionId.defaultOrder.forEach { seen.add(it) }

            val items = seen.map { id ->
                HomeSectionItem(
                    id = id,
                    enabled = id.key !in disabledKeys
                )
            }
            return HomeCustomization(items)
        }
    }
}

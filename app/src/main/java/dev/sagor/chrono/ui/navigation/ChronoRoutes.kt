package dev.sagor.chrono.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data class HomeRoute(val initialEpochDay: Long? = null)

@Serializable
data class EventEditorRoute(
    val eventId: Long? = null,
    val initialDateEpochDay: Long? = null,
    val initialHour: Int? = null,
    val initialMinute: Int? = null
)

@Serializable
data class EventDetailRoute(
    val eventId: Long,
    val occurrenceEpochDay: Long
)

@Serializable
data class TaskEditorRoute(
    val taskId: Long? = null,
    val initialDateEpochDay: Long? = null
)

@Serializable
data object SearchRoute

@Serializable
data object SettingsRoute

@Serializable
data object CategoriesRoute

@Serializable
data object WidgetSettingsRoute

@Serializable
data object HomeCustomizeRoute

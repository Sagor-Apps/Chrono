package dev.sagor.chrono.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.sagor.chrono.MainActivity
import dev.sagor.chrono.R
import dev.sagor.chrono.data.preferences.SettingsDataStore
import dev.sagor.chrono.domain.format.LocalizedFormat
import dev.sagor.chrono.domain.model.AppLanguage
import dev.sagor.chrono.domain.model.TaskPriority
import dev.sagor.chrono.domain.reminder.ReminderPlanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale

class ReminderReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReminderReceiverEntryPoint {
        fun settingsDataStore(): SettingsDataStore
    }

    companion object {
        private const val CHANNEL_PREFIX = "chrono_reminders_"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val rawTitle = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE).orEmpty()
        val itemType = intent.getStringExtra(ReminderScheduler.EXTRA_ITEM_TYPE) ?: ReminderScheduler.TYPE_EVENT
        val itemId = intent.getLongExtra(ReminderScheduler.EXTRA_ITEM_ID, -1L)
        val epochDay = intent.getLongExtra(ReminderScheduler.EXTRA_OCCURRENCE_EPOCH_DAY, -1L)
        val isAllDay = intent.getBooleanExtra(ReminderScheduler.EXTRA_IS_ALL_DAY, false)
        val startHour = intent.getIntExtra(ReminderScheduler.EXTRA_START_HOUR, 9)
        val startMinute = intent.getIntExtra(ReminderScheduler.EXTRA_START_MINUTE, 0)
        val location = intent.getStringExtra(ReminderScheduler.EXTRA_LOCATION).orEmpty()
        val priorityName = intent.getStringExtra(ReminderScheduler.EXTRA_PRIORITY).orEmpty()
        val slot = intent.getIntExtra(ReminderScheduler.EXTRA_SLOT, 0)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(
                    context.applicationContext,
                    ReminderReceiverEntryPoint::class.java
                )
                val prefs = entryPoint.settingsDataStore().preferencesFlow.first()
                showNotification(
                    context = context,
                    rawTitle = rawTitle,
                    itemType = itemType,
                    itemId = itemId,
                    epochDay = epochDay,
                    isAllDay = isAllDay,
                    startHour = startHour,
                    startMinute = startMinute,
                    location = location,
                    priorityName = priorityName,
                    slot = slot,
                    soundUriString = prefs.notificationSoundUri,
                    is24Hour = prefs.is24HourFormat,
                    appLanguage = prefs.appLanguage
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun localizedContext(base: Context, appLanguage: AppLanguage): Pair<Context, Locale> {
        val targetLocale = when (appLanguage) {
            AppLanguage.BANGLA -> Locale("bn")
            AppLanguage.ENGLISH -> Locale.ENGLISH
            AppLanguage.SYSTEM -> base.resources.configuration.locales[0] ?: Locale.getDefault()
        }
        val config = android.content.res.Configuration(base.resources.configuration)
        config.setLocale(targetLocale)
        return base.createConfigurationContext(config) to targetLocale
    }

    private fun showNotification(
        context: Context,
        rawTitle: String,
        itemType: String,
        itemId: Long,
        epochDay: Long,
        isAllDay: Boolean,
        startHour: Int,
        startMinute: Int,
        location: String,
        priorityName: String,
        slot: Int,
        soundUriString: String?,
        is24Hour: Boolean,
        appLanguage: AppLanguage
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val (lctx, locale) = localizedContext(context, appLanguage)

        val soundUri = soundUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val channelId = "$CHANNEL_PREFIX${soundUri.toString().hashCode()}"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Delete stale chrono_reminders_* channels when the sound URI changes
        manager.notificationChannels
            ?.filter { it.id.startsWith(CHANNEL_PREFIX) && it.id != channelId }
            ?.forEach { stale ->
                runCatching { manager.deleteNotificationChannel(stale.id) }
            }

        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId,
                lctx.getString(R.string.notification_channel_reminders_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = lctx.getString(R.string.notification_channel_reminders_desc)
                enableVibration(true)
                setSound(
                    soundUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            manager.createNotificationChannel(channel)
        }

        val title = if (itemType == ReminderScheduler.TYPE_TASK) {
            val name = rawTitle.ifBlank { lctx.getString(R.string.notif_default_title) }
            lctx.getString(R.string.notif_task_title_fmt, name)
        } else {
            rawTitle.ifBlank { lctx.getString(R.string.notif_default_title) }
        }

        val subtitle = if (itemType == ReminderScheduler.TYPE_TASK) {
            val priority = runCatching { TaskPriority.valueOf(priorityName) }.getOrDefault(TaskPriority.MEDIUM)
            val priorityLabel = when (priority) {
                TaskPriority.LOW -> lctx.getString(R.string.priority_low)
                TaskPriority.MEDIUM -> lctx.getString(R.string.priority_medium)
                TaskPriority.HIGH -> lctx.getString(R.string.priority_high)
            }
            lctx.getString(R.string.notif_task_priority_fmt, priorityLabel)
        } else {
            val timePart = if (isAllDay) {
                lctx.getString(R.string.all_day)
            } else {
                LocalizedFormat.time(LocalTime.of(startHour.coerceIn(0, 23), startMinute.coerceIn(0, 59)), is24Hour, locale)
            }
            if (location.isNotBlank()) "$timePart • $location" else timePart
        }.ifBlank { lctx.getString(R.string.notif_scheduled_in_chrono) }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (itemType == ReminderScheduler.TYPE_EVENT && itemId > 0) {
                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_EVENT)
                putExtra(MainActivity.EXTRA_EVENT_ID, itemId)
            } else if (itemType == ReminderScheduler.TYPE_TASK && itemId > 0) {
                putExtra(MainActivity.EXTRA_NAV_ACTION, MainActivity.ACTION_OPEN_TASK)
                putExtra(MainActivity.EXTRA_TASK_ID, itemId)
            }
            if (epochDay > 0) {
                putExtra(MainActivity.EXTRA_EPOCH_DAY, epochDay)
            }
        }
        val stableId = ReminderPlanner.buildNotificationId(itemType, itemId, epochDay, slot)
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            stableId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_chrono)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(stableId, notification)
    }
}

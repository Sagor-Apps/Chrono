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
import dev.sagor.chrono.MainActivity
import dev.sagor.chrono.R
import dev.sagor.chrono.data.preferences.SettingsDataStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ReminderReceiverEntryPoint {
        fun settingsDataStore(): SettingsDataStore
    }

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "Upcoming Reminder"
        val subtitle = intent.getStringExtra(ReminderScheduler.EXTRA_SUBTITLE) ?: ""
        val itemType = intent.getStringExtra(ReminderScheduler.EXTRA_ITEM_TYPE) ?: ReminderScheduler.TYPE_EVENT
        val itemId = intent.getLongExtra(ReminderScheduler.EXTRA_ITEM_ID, -1L)
        val epochDay = intent.getLongExtra(ReminderScheduler.EXTRA_OCCURRENCE_EPOCH_DAY, -1L)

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
                    title = title,
                    subtitle = subtitle,
                    itemType = itemType,
                    itemId = itemId,
                    epochDay = epochDay,
                    soundUriString = prefs.notificationSoundUri
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(
        context: Context,
        title: String,
        subtitle: String,
        itemType: String,
        itemId: Long,
        epochDay: Long,
        soundUriString: String?
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val soundUri = soundUriString?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val channelId = "chrono_reminders_${soundUri.toString().hashCode()}"
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId,
                context.getString(R.string.notification_channel_reminders_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_reminders_desc)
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
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (itemId.toInt() shl 4) xor itemType.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(subtitle.ifBlank { "Scheduled in Chrono" })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify((itemId.toInt() * 31) + epochDay.toInt(), notification)
    }
}

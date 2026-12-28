package com.kushaagra.leddmx.service

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kushaagra.leddmx.MainActivity
import com.kushaagra.leddmx.R
import com.kushaagra.leddmx.ble.LedRepository
import com.kushaagra.leddmx.data.ScheduleAlertEvent
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.StripPreferencesStore
import com.kushaagra.leddmx.data.WeekdayMask
import com.kushaagra.leddmx.data.db.LedDmxDatabase
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ScheduleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ScheduleAlarmScheduler.ACTION_SCHEDULE_ALARM) return
        val scheduleId = intent.getLongExtra(ScheduleAlarmScheduler.EXTRA_SCHEDULE_ID, -1L)
        if (scheduleId <= 0L) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = StripPreferencesStore(appContext).preferences.first()
                val dao = LedDmxDatabase.getInstance(appContext).scheduleDao()
                val items = dao.observeAll().first().map { entity ->
                    ScheduleItem(
                        id = entity.id,
                        hour = entity.hour,
                        minute = entity.minute,
                        actionCode = entity.actionCode,
                        daysBitmask = entity.daysBitmask,
                        isEnabled = entity.isEnabled,
                    )
                }
                val triggered = items.firstOrNull { it.id == scheduleId }

                if (triggered != null && triggered.isEnabled) {
                    val nowZoned = ZonedDateTime.now()
                    val nowMinutes = nowZoned.hour * 60 + nowZoned.minute
                    val triggeredMinutes =
                        triggered.hour.coerceIn(0, 23) * 60 + triggered.minute.coerceIn(0, 59)
                    val occurrenceDate = if (triggeredMinutes > nowMinutes + 60) {
                        nowZoned.toLocalDate().minusDays(1)
                    } else {
                        nowZoned.toLocalDate()
                    }
                    val occurrenceKey = ScheduleAlarmScheduler.computeOccurrenceKey(
                        date = occurrenceDate,
                        hour = triggered.hour,
                        minute = triggered.minute,
                    )
                    if (ScheduleAlarmScheduler.tryClaimTrigger(appContext, triggered.id, occurrenceKey)) {
                        val timeLabel = ScheduleAlarmScheduler.formatTimeLabel(
                            triggered.hour,
                            triggered.minute,
                        )
                        val actionLabel = ScheduleAlarmScheduler.formatActionLabel(
                            triggered.actionCode,
                        )
                        val event = ScheduleAlertEvent(
                            scheduleId = triggered.id,
                            timeLabel = timeLabel,
                            actionLabel = actionLabel,
                            message = "$timeLabel · $actionLabel",
                        )
                        if (AppForegroundTracker.isInForeground) {
                            LedRepository.getInstance(appContext).emitScheduleAlert(event)
                        } else if (prefs.scheduleAlertsEnabled) {
                            postNotification(appContext, event)
                        }
                    }
                }

                if (triggered != null &&
                    triggered.isEnabled &&
                    (triggered.daysBitmask and WeekdayMask.EVERY_DAY) == 0
                ) {
                    dao.setEnabled(triggered.id, false)
                    val updated = items.map { item ->
                        if (item.id == triggered.id) item.copy(isEnabled = false) else item
                    }
                    ScheduleAlarmScheduler.syncAll(appContext, updated)
                } else {
                    ScheduleAlarmScheduler.syncAll(appContext, items)
                }
            } catch (error: Exception) {
                android.util.Log.w("ScheduleAlarmReceiver", "Failed to process schedule alarm $scheduleId", error)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun postNotification(context: Context, event: ScheduleAlertEvent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ScheduleAlarmScheduler.ensureNotificationChannel(context)

        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_BASE_ID + event.scheduleId.toInt(),
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, ScheduleAlarmScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_led_strip)
            .setContentTitle("LEDDMX-03 Schedule")
            .setContentText(event.message)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            NotificationManagerCompat.from(context)
                .notify(NOTIFICATION_BASE_ID + event.scheduleId.toInt(), notification)
        } catch (_: SecurityException) {
            // Notification permission revoked concurrently.
        }
    }

    companion object {
        private const val NOTIFICATION_BASE_ID = 2000
    }
}

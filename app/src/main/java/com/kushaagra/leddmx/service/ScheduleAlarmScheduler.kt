package com.kushaagra.leddmx.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.kushaagra.leddmx.data.ModeCatalog
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.TimerAction
import com.kushaagra.leddmx.data.WeekdayMask
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.util.Locale

object ScheduleAlarmScheduler {
    const val CHANNEL_ID = "leddmx_schedule_alerts"
    const val ACTION_SCHEDULE_ALARM = "com.kushaagra.leddmx.action.SCHEDULE_ALARM"
    const val EXTRA_SCHEDULE_ID = "com.kushaagra.leddmx.extra.SCHEDULE_ID"
    const val EXTRA_HOUR = "com.kushaagra.leddmx.extra.HOUR"
    const val EXTRA_MINUTE = "com.kushaagra.leddmx.extra.MINUTE"
    const val EXTRA_ACTION_CODE = "com.kushaagra.leddmx.extra.ACTION_CODE"

    private const val PREFS_NAME = "leddmx_alarm_ids"
    private const val KEY_ACTIVE_IDS = "active_ids"
    private const val KEY_FIRED_PREFIX = "fired_"

    private val syncLock = Any()
    private val claimedOccurrences = mutableMapOf<Long, Long>()

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.applicationContext.getSystemService(AlarmManager::class.java)
            ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    fun isScheduleDueAt(schedule: ScheduleItem, dateTime: LocalDateTime): Boolean {
        if (!schedule.isEnabled || schedule.id <= 0L) return false
        val hour = schedule.hour.coerceIn(0, 23)
        val minute = schedule.minute.coerceIn(0, 59)
        if (hour != dateTime.hour || minute != dateTime.minute) return false
        val mask = schedule.daysBitmask and WeekdayMask.EVERY_DAY
        return mask == 0 || (mask and dateTime.dayOfWeek.toWeekdayMaskBit()) != 0
    }

    fun computeOccurrenceKey(date: LocalDate, hour: Int, minute: Int): Long =
        date.toEpochDay() * 1440L + hour.coerceIn(0, 23) * 60L + minute.coerceIn(0, 59)

    fun tryClaimInMemory(
        claimedByScheduleId: MutableMap<Long, Long>,
        scheduleId: Long,
        occurrenceKey: Long,
    ): Boolean {
        if (claimedByScheduleId[scheduleId] == occurrenceKey) return false
        claimedByScheduleId[scheduleId] = occurrenceKey
        return true
    }

    fun tryClaimTrigger(context: Context, scheduleId: Long, occurrenceKey: Long): Boolean {
        val appContext = context.applicationContext
        return synchronized(syncLock) {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = "$KEY_FIRED_PREFIX$scheduleId"
            val persisted = if (prefs.contains(key)) prefs.getLong(key, Long.MIN_VALUE) else null
            if (persisted == occurrenceKey) {
                claimedOccurrences[scheduleId] = occurrenceKey
                return@synchronized false
            }
            if (!tryClaimInMemory(claimedOccurrences, scheduleId, occurrenceKey)) {
                return@synchronized false
            }
            prefs.edit().putLong(key, occurrenceKey).commit()
            true
        }
    }

    /**
     * Computes the next trigger timestamp (epoch ms) strictly after [now], or null if disabled.
     */
    fun computeNextTriggerEpochMs(schedule: ScheduleItem, now: ZonedDateTime): Long? {
        if (!schedule.isEnabled) return null
        val hour = schedule.hour.coerceIn(0, 23)
        val minute = schedule.minute.coerceIn(0, 59)
        val mask = schedule.daysBitmask and WeekdayMask.EVERY_DAY

        if (mask == 0) {
            var candidate = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
            if (!candidate.isAfter(now)) {
                candidate = candidate.plusDays(1)
            }
            return candidate.toInstant().toEpochMilli()
        }

        for (dayOffset in 0..7) {
            val candidate = now.plusDays(dayOffset.toLong())
                .withHour(hour)
                .withMinute(minute)
                .withSecond(0)
                .withNano(0)
            if (!candidate.isAfter(now)) continue
            if ((mask and candidate.dayOfWeek.toWeekdayMaskBit()) != 0) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }

    fun formatTimeLabel(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun formatActionLabel(actionCode: Int): String = when (actionCode) {
        TimerAction.TURN_OFF -> "Turn Off"
        TimerAction.TURN_ON -> "Turn On"
        TimerAction.AUTO -> "AUTO"
        else -> ModeCatalog.findByCode(actionCode)?.displayTitle ?: "Mode #$actionCode"
    }

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Schedule Alerts",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Reminders when a LEDDMX-03 schedule fires."
        }
        manager.createNotificationChannel(channel)
    }

    fun syncAll(
        context: Context,
        schedules: List<ScheduleItem>,
        now: ZonedDateTime = ZonedDateTime.now(),
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(AlarmManager::class.java) ?: return

        synchronized(syncLock) {
            val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val previousIds = prefs.getStringSet(KEY_ACTIVE_IDS, emptySet())
                ?.mapNotNull { it.toLongOrNull() }
                ?.toSet()
                .orEmpty()
            val newIds = mutableSetOf<Long>()

            for (schedule in schedules) {
                if (schedule.id <= 0L) continue
                val triggerAtMs = computeNextTriggerEpochMs(schedule, now)
                if (triggerAtMs == null) {
                    cancelAlarm(appContext, alarmManager, schedule.id)
                } else {
                    val pi = buildAlarmPendingIntent(appContext, schedule)
                    scheduleExactOrWindow(alarmManager, triggerAtMs, pi)
                    newIds.add(schedule.id)
                }
            }

            for (staleId in previousIds - newIds) {
                cancelAlarm(appContext, alarmManager, staleId)
            }

            prefs.edit()
                .putStringSet(KEY_ACTIVE_IDS, newIds.map { it.toString() }.toSet())
                .apply()
        }
    }

    private fun scheduleExactOrWindow(
        alarmManager: AlarmManager,
        triggerAtMs: Long,
        pendingIntent: PendingIntent,
    ) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        if (canExact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pendingIntent,
                )
                return
            } catch (_: SecurityException) {
                // Fall back to an idle-allowed inexact alarm if exact alarm permission was revoked concurrently.
            }
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMs,
            pendingIntent,
        )
    }

    private fun cancelAlarm(
        context: Context,
        alarmManager: AlarmManager,
        scheduleId: Long,
    ) {
        val pi = PendingIntent.getBroadcast(
            context,
            requestCodeFor(scheduleId),
            Intent(context, ScheduleAlarmReceiver::class.java).setAction(ACTION_SCHEDULE_ALARM),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pi)
        pi.cancel()
    }

    private fun buildAlarmPendingIntent(
        context: Context,
        schedule: ScheduleItem,
    ): PendingIntent {
        val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
            action = ACTION_SCHEDULE_ALARM
            putExtra(EXTRA_SCHEDULE_ID, schedule.id)
            putExtra(EXTRA_HOUR, schedule.hour)
            putExtra(EXTRA_MINUTE, schedule.minute)
            putExtra(EXTRA_ACTION_CODE, schedule.actionCode)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeFor(schedule.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestCodeFor(scheduleId: Long): Int =
        (scheduleId xor (scheduleId ushr 32)).toInt()

    private fun DayOfWeek.toWeekdayMaskBit(): Int = when (this) {
        DayOfWeek.SUNDAY -> WeekdayMask.SUN
        DayOfWeek.MONDAY -> WeekdayMask.MON
        DayOfWeek.TUESDAY -> WeekdayMask.TUE
        DayOfWeek.WEDNESDAY -> WeekdayMask.WED
        DayOfWeek.THURSDAY -> WeekdayMask.THU
        DayOfWeek.FRIDAY -> WeekdayMask.FRI
        DayOfWeek.SATURDAY -> WeekdayMask.SAT
    }
}

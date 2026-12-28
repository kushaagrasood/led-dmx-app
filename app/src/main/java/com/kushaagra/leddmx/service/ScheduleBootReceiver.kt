package com.kushaagra.leddmx.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kushaagra.leddmx.data.ScheduleItem
import com.kushaagra.leddmx.data.db.LedDmxDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ScheduleBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in ALLOWED_ACTIONS) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entities = LedDmxDatabase.getInstance(appContext)
                    .scheduleDao()
                    .observeAll()
                    .first()
                val items = entities.map { entity ->
                    ScheduleItem(
                        id = entity.id,
                        hour = entity.hour,
                        minute = entity.minute,
                        actionCode = entity.actionCode,
                        daysBitmask = entity.daysBitmask,
                        isEnabled = entity.isEnabled,
                    )
                }
                ScheduleAlarmScheduler.syncAll(appContext, items)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val ALLOWED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}

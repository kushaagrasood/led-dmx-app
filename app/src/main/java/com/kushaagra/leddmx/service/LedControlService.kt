package com.kushaagra.leddmx.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.kushaagra.leddmx.MainActivity
import com.kushaagra.leddmx.R
import com.kushaagra.leddmx.ble.LedRepository
import com.kushaagra.leddmx.data.StripState
import com.kushaagra.leddmx.data.SyncSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service keeping Phone Mic Beat Sync and Sleep Fade-Out alive.
 *
 * Automatically upgrades, downgrades, or stops itself based on [LedRepository.state].
 * Notification stop/cancel actions target this service via [PendingIntent.getService]
 * with [PendingIntent.FLAG_IMMUTABLE] and never call [ContextCompat.startForegroundService].
 */
class LedControlService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: LedRepository
    private var phoneMicCapture: PhoneMicCapture? = null

    private var hasEnteredForeground = false
    private var activeFgsType = -1
    private var lastNotificationSignature: String? = null
    private var observerStarted = false

    override fun onCreate() {
        super.onCreate()
        repository = LedRepository.getInstance(applicationContext)
        phoneMicCapture = PhoneMicCapture(
            context = applicationContext,
            scope = serviceScope,
            onStarted = { sampleRateHz ->
                repository.onPhoneMicStarted(sampleRateHz)
            },
            onPcmFrame = { pcm, sampleRateHz, nowMs ->
                repository.onPhoneMicFrame(pcm, sampleRateHz, nowMs)
            },
            onError = { message ->
                repository.onPhoneMicError(message)
            },
        )
        ensureNotificationChannel()
        startObservingRepository()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_MIC -> repository.stopPhoneMicSync()
            ACTION_CANCEL_SLEEP -> repository.cancelSleepTimer()
        }
        val currentState = repository.state.value
        val startedViaForegroundHelper = intent?.action == ACTION_SYNC_STATE
        applyServiceState(currentState, startedViaForegroundHelper = startedViaForegroundHelper)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        phoneMicCapture?.stop()
        phoneMicCapture = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startObservingRepository() {
        if (observerStarted) return
        observerStarted = true
        serviceScope.launch {
            repository.state.collect { state ->
                applyServiceState(state, startedViaForegroundHelper = false)
            }
        }
    }

    private fun applyServiceState(
        state: StripState,
        startedViaForegroundHelper: Boolean,
    ) {
        val sleepActive = state.sleepTimer.isActive
        val micRequested = state.syncState.activeSource == SyncSource.PHONE_MIC
        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val micAllowed = micRequested && hasMicPermission

        if (micRequested && !hasMicPermission) {
            phoneMicCapture?.stop()
            repository.onPhoneMicError("Microphone permission required")
        }

        if (!sleepActive && !micAllowed) {
            phoneMicCapture?.stop()
            if (startedViaForegroundHelper && !hasEnteredForeground) {
                // Satisfy Android's startForeground() contract before immediately tearing down.
                val fgsType = resolveFgsType(includeMic = false)
                val notification = buildNotification(
                    sleepActive = false,
                    micActive = false,
                    remainingSeconds = 0,
                    sampleRateHz = 0,
                )
                tryStartForeground(notification, fgsType)
            }
            if (hasEnteredForeground) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                hasEnteredForeground = false
                activeFgsType = -1
                lastNotificationSignature = null
            }
            stopSelf()
            return
        }

        if (!micAllowed) {
            phoneMicCapture?.stop()
        }

        val desiredFgsType = resolveFgsType(includeMic = micAllowed)
        val remainingSeconds = state.sleepTimer.remainingSeconds
        val sampleRateHz = state.syncState.micSampleRateHz
        val signature = "$sleepActive|$micAllowed|$remainingSeconds|$sampleRateHz"

        val notification = buildNotification(
            sleepActive = sleepActive,
            micActive = micAllowed,
            remainingSeconds = remainingSeconds,
            sampleRateHz = sampleRateHz,
        )

        val needsStartForeground = !hasEnteredForeground || desiredFgsType != activeFgsType
        if (needsStartForeground) {
            val promoted = tryStartForeground(notification, desiredFgsType)
            if (!promoted) {
                phoneMicCapture?.stop()
                if (micAllowed) {
                    repository.onPhoneMicError("Unable to start microphone service")
                }
                stopSelf()
                return
            }
            activeFgsType = desiredFgsType
            lastNotificationSignature = signature
        } else if (signature != lastNotificationSignature) {
            lastNotificationSignature = signature
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, notification)
        }

        if (micAllowed && phoneMicCapture?.isRunning != true) {
            phoneMicCapture?.start()
        }
    }

    private fun tryStartForeground(notification: Notification, fgsType: Int): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, fgsType)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            hasEnteredForeground = true
            true
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalStateException) {
            // Covers ForegroundServiceStartNotAllowedException on API 31+ safely on API 26+.
            false
        }
    }

    private fun resolveFgsType(includeMic: Boolean): Int = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
            if (includeMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            }
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        }
        else -> 0
    }

    private fun buildNotification(
        sleepActive: Boolean,
        micActive: Boolean,
        remainingSeconds: Int,
        sampleRateHz: Int,
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            REQ_OPEN_APP,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = when {
            micActive && sleepActive -> "LEDDMX-03 Sync & Sleep"
            micActive -> "LEDDMX-03 Beat Sync"
            sleepActive -> "LEDDMX-03 Sleep Fade"
            else -> "LEDDMX-03"
        }

        val text = when {
            micActive && sleepActive -> "Beat sync active · Sleep ${formatRemaining(remainingSeconds)}"
            micActive && sampleRateHz > 0 -> "Listening for beats (${sampleRateHz / 1000} kHz)"
            micActive -> "Listening for beats"
            sleepActive -> "Fading out · ${formatRemaining(remainingSeconds)} left"
            else -> "Updating strip state"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_led_strip)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (micActive) {
            val stopMicIntent = PendingIntent.getService(
                this,
                REQ_STOP_MIC,
                Intent(this, LedControlService::class.java).setAction(ACTION_STOP_MIC),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Stop Mic", stopMicIntent)
        }

        if (sleepActive) {
            val cancelSleepIntent = PendingIntent.getService(
                this,
                REQ_CANCEL_SLEEP,
                Intent(this, LedControlService::class.java).setAction(ACTION_CANCEL_SLEEP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, "Cancel Sleep", cancelSleepIntent)
        }

        return builder.build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Active Strip Control",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shown while Phone Mic Beat Sync or Sleep Fade-Out is active."
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun formatRemaining(totalSeconds: Int): String {
        val clamped = totalSeconds.coerceAtLeast(0)
        val minutes = clamped / 60
        val seconds = clamped % 60
        return if (minutes > 0) "${minutes}m ${seconds}s" else "${seconds}s"
    }

    companion object {
        const val CHANNEL_ID = "leddmx_active_control"
        const val NOTIFICATION_ID = 1001
        const val ACTION_SYNC_STATE = "com.kushaagra.leddmx.action.SYNC_STATE"
        const val ACTION_STOP_MIC = "com.kushaagra.leddmx.action.STOP_MIC"
        const val ACTION_CANCEL_SLEEP = "com.kushaagra.leddmx.action.CANCEL_SLEEP"

        private const val REQ_OPEN_APP = 100
        private const val REQ_STOP_MIC = 101
        private const val REQ_CANCEL_SLEEP = 102

        fun ensureRunning(context: Context) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, LedControlService::class.java)
                .setAction(ACTION_SYNC_STATE)
            try {
                ContextCompat.startForegroundService(appContext, intent)
            } catch (_: SecurityException) {
                // Ignored when required runtime permissions are missing.
            } catch (_: IllegalStateException) {
                // Covers ForegroundServiceStartNotAllowedException on API 31+ safely on API 26+.
            }
        }
    }
}

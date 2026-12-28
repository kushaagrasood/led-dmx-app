package com.kushaagra.leddmx.service

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.palette.graphics.Palette
import com.kushaagra.leddmx.ble.LedRepository
import com.kushaagra.leddmx.data.NowPlayingTrack
import com.kushaagra.leddmx.data.RgbColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Notification listener observing active media sessions and extracting album-art palettes
 * via an LRU-cached [Palette] pipeline on [Dispatchers.Default].
 */
class NowPlayingListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var extractionJob: Job? = null

    @Volatile
    private var activeTrackKey: String = ""

    private val paletteCacheLock = Any()
    private val paletteCache = object : LinkedHashMap<String, CachedPalette>(MAX_CACHE_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CachedPalette>?,
        ): Boolean = size > MAX_CACHE_ENTRIES
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            updateActiveController(controllers.orEmpty())
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishFromController(activeController)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishFromController(activeController)
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        LedRepository.getInstance(applicationContext).refreshNotificationAccessState()
        val manager = getSystemService(MediaSessionManager::class.java)
        mediaSessionManager = manager
        if (manager != null) {
            val component = ComponentName(this, NowPlayingListenerService::class.java)
            try {
                manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component)
                updateActiveController(manager.getActiveSessions(component))
            } catch (_: SecurityException) {
                LedRepository.getInstance(applicationContext).refreshNotificationAccessState()
            }
        }
    }

    override fun onListenerDisconnected() {
        unregisterListeners()
        extractionJob?.cancel()
        LedRepository.getInstance(applicationContext).refreshNotificationAccessState()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        unregisterListeners()
        extractionJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun refreshSessions() {
        val manager = mediaSessionManager ?: return
        val component = ComponentName(this, NowPlayingListenerService::class.java)
        try {
            updateActiveController(manager.getActiveSessions(component))
        } catch (_: SecurityException) {
            updateActiveController(emptyList())
        }
    }

    private fun unregisterListeners() {
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: IllegalArgumentException) {
            // Callback was already unregistered.
        }
        activeController = null
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        } catch (_: IllegalArgumentException) {
            // Listener was already unregistered.
        }
    }

    private fun updateActiveController(controllers: List<MediaController>) {
        val selected = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull { it.metadata != null }

        if (selected?.sessionToken != activeController?.sessionToken) {
            try {
                activeController?.unregisterCallback(controllerCallback)
            } catch (_: IllegalArgumentException) {
                // Ignore stale callback unregister.
            }
            activeController = selected
            if (selected != null) {
                try {
                    selected.registerCallback(controllerCallback)
                } catch (_: SecurityException) {
                    activeController = null
                }
            }
        }

        publishFromController(activeController)
    }

    private fun publishFromController(controller: MediaController?) {
        val repo = LedRepository.getInstance(applicationContext)
        if (controller == null) {
            activeTrackKey = ""
            extractionJob?.cancel()
            repo.onNowPlayingTrackUpdated(null)
            return
        }

        val metadata = controller.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val packageName = controller.packageName.orEmpty()
        val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING

        val artwork = metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

        if (title.isBlank() && artist.isBlank() && artwork == null) {
            activeTrackKey = ""
            extractionJob?.cancel()
            repo.onNowPlayingTrackUpdated(null)
            return
        }

        val artworkKey = if (artwork != null && !artwork.isRecycled) {
            "$packageName|$title|$artist|${artwork.width}x${artwork.height}|${artwork.generationId}"
        } else {
            "$packageName|$title|$artist|no_art"
        }
        activeTrackKey = artworkKey

        val cached = synchronized(paletteCacheLock) { paletteCache[artworkKey] }
        if (cached != null) {
            repo.onNowPlayingTrackUpdated(
                NowPlayingTrack(
                    title = title,
                    artist = artist,
                    packageName = packageName,
                    isPlaying = isPlaying,
                    extractedColors = cached.colors,
                    primaryColor = cached.primary,
                )
            )
            return
        }

        if (artwork == null || artwork.isRecycled) {
            repo.onNowPlayingTrackUpdated(
                NowPlayingTrack(
                    title = title,
                    artist = artist,
                    packageName = packageName,
                    isPlaying = isPlaying,
                    extractedColors = emptyList(),
                    primaryColor = null,
                )
            )
            return
        }

        // Emit track metadata immediately while Palette runs on Dispatchers.Default.
        repo.onNowPlayingTrackUpdated(
            NowPlayingTrack(
                title = title,
                artist = artist,
                packageName = packageName,
                isPlaying = isPlaying,
                extractedColors = emptyList(),
                primaryColor = null,
            )
        )

        extractionJob?.cancel()
        extractionJob = serviceScope.launch {
            val extracted = extractPalette(artwork)
            synchronized(paletteCacheLock) {
                paletteCache[artworkKey] = extracted
            }
            if (activeTrackKey == artworkKey) {
                repo.onNowPlayingTrackUpdated(
                    NowPlayingTrack(
                        title = title,
                        artist = artist,
                        packageName = packageName,
                        isPlaying = isPlaying,
                        extractedColors = extracted.colors,
                        primaryColor = extracted.primary,
                    )
                )
            }
        }
    }

    private fun extractPalette(bitmap: Bitmap): CachedPalette {
        if (bitmap.isRecycled) return CachedPalette(emptyList(), null)
        val softwareCopy: Bitmap? = try {
            if (bitmap.config == Bitmap.Config.HARDWARE) {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                null
            }
        } catch (_: IllegalStateException) {
            return CachedPalette(emptyList(), null)
        }
        val target = softwareCopy ?: bitmap
        return try {
            val palette = Palette.from(target)
                .maximumColorCount(8)
                .generate()

            val orderedSwatches = listOfNotNull(
                palette.vibrantSwatch,
                palette.lightVibrantSwatch,
                palette.dominantSwatch,
                palette.darkVibrantSwatch,
                palette.mutedSwatch,
                palette.lightMutedSwatch,
            ) + palette.swatches.sortedByDescending { it.population }

            val filtered = orderedSwatches
                .map { it.rgb.toRgbColor() }
                .filterNot { isNearBlack(it) }
                .distinct()
                .take(MAX_EXTRACTED_COLORS)

            val primary = palette.vibrantSwatch?.rgb?.toRgbColor()?.takeUnless(::isNearBlack)
                ?: palette.lightVibrantSwatch?.rgb?.toRgbColor()?.takeUnless(::isNearBlack)
                ?: palette.dominantSwatch?.rgb?.toRgbColor()?.takeUnless(::isNearBlack)
                ?: filtered.firstOrNull()

            CachedPalette(colors = filtered, primary = primary)
        } finally {
            softwareCopy?.recycle()
        }
    }

    private fun Int.toRgbColor(): RgbColor = RgbColor(
        r = (this ushr 16) and 0xFF,
        g = (this ushr 8) and 0xFF,
        b = this and 0xFF,
    )

    private fun isNearBlack(color: RgbColor): Boolean =
        maxOf(color.r, color.g, color.b) < MIN_NON_BLACK_CHANNEL

    private data class CachedPalette(
        val colors: List<RgbColor>,
        val primary: RgbColor?,
    )

    companion object {
        private const val MAX_CACHE_ENTRIES = 16
        private const val MAX_EXTRACTED_COLORS = 4
        private const val MIN_NON_BLACK_CHANNEL = 32
        private const val ENABLED_NOTIFICATION_LISTENERS = "enabled_notification_listeners"

        fun isNotificationAccessGranted(context: Context): Boolean {
            return try {
                val flat = Settings.Secure.getString(
                    context.contentResolver,
                    ENABLED_NOTIFICATION_LISTENERS,
                ) ?: return false
                val target = ComponentName(context, NowPlayingListenerService::class.java)
                flat.split(':').any { entry ->
                    ComponentName.unflattenFromString(entry) == target
                }
            } catch (_: Exception) {
                false
            }
        }
    }
}

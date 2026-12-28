package com.kushaagra.leddmx.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.kushaagra.leddmx.MainActivity
import com.kushaagra.leddmx.ble.LedRepository
import com.kushaagra.leddmx.data.BleConnectionState
import com.kushaagra.leddmx.data.StripState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Quick Settings tile toggling the paired LEDDMX-03 strip power.
 */
class LedQuickTileService : TileService() {

    private val tileScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        val state = LedRepository.getInstance(applicationContext).state.value
        updateTile(state)
    }

    override fun onClick() {
        super.onClick()
        val repo = LedRepository.getInstance(applicationContext)

        val missingBluetoothConnect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) != PackageManager.PERMISSION_GRANTED

        if (missingBluetoothConnect) {
            openMainActivity()
            return
        }

        tileScope.launch {
            if (!repo.hasPairedStrip()) {
                openMainActivity()
                return@launch
            }
            if (repo.state.value.connectionState !is BleConnectionState.Connected) {
                qsTile?.let { tile ->
                    tile.state = Tile.STATE_ACTIVE
                    tile.label = TILE_LABEL
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        tile.subtitle = "Connecting..."
                    }
                    tile.updateTile()
                }
            }
            repo.togglePowerFromTile()
            updateTile(repo.state.value)
        }
    }

    override fun onDestroy() {
        tileScope.cancel()
        super.onDestroy()
    }

    private fun openMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQ_OPEN_APP,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            @SuppressLint("StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile(state: StripState) {
        val tile = qsTile ?: return
        val hasPairedStrip = state.preferences.deviceMac.isNotBlank()
        val isConnected = state.connectionState is BleConnectionState.Connected
        val isConnecting = state.connectionState is BleConnectionState.Connecting
        val isOn = state.preferences.isPowerOn

        tile.label = TILE_LABEL
        when {
            !hasPairedStrip -> {
                tile.state = Tile.STATE_INACTIVE
                setSubtitle(tile, "Tap to pair")
            }
            isConnecting -> {
                tile.state = Tile.STATE_ACTIVE
                setSubtitle(tile, "Connecting...")
            }
            isConnected && isOn -> {
                tile.state = Tile.STATE_ACTIVE
                setSubtitle(tile, "On · ${state.preferences.brightness}%")
            }
            isConnected && !isOn -> {
                tile.state = Tile.STATE_INACTIVE
                setSubtitle(tile, "Off")
            }
            else -> {
                tile.state = Tile.STATE_INACTIVE
                setSubtitle(tile, "Tap to toggle")
            }
        }
        tile.updateTile()
    }

    private fun setSubtitle(tile: Tile, subtitle: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
    }

    companion object {
        private const val TILE_LABEL = "LEDDMX-03"
        private const val REQ_OPEN_APP = 300
    }
}

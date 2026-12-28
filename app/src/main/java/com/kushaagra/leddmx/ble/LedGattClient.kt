package com.kushaagra.leddmx.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.kushaagra.leddmx.data.BleConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

/**
 * Single-instance BLE GATT client for LEDDMX-03 controllers.
 *
 * Enforces:
 * - At most one open [BluetoothGatt] instance at any time.
 * - Mandatory [BluetoothGatt.close] and reference clearing on disconnect, error, or replacement.
 * - API 33+ modern writeCharacteristic/writeDescriptor overloads with isolated API 26-32 fallback.
 * - Bounded coroutine backoff reconnect only on unintended disconnects.
 */
class LedGattClient(
    context: Context,
    private val scope: CoroutineScope,
    private val onNotification: (ByteArray) -> Unit = {}
) {
    private val appContext: Context = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)

    private val _connectionState =
        MutableStateFlow<BleConnectionState>(BleConnectionState.Disconnected)
    val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val lock = Any()
    private var connectionGeneration: Long = 0L
    private var bluetoothGatt: BluetoothGatt? = null
    private var writeCharacteristic: BluetoothGattCharacteristic? = null
    private var notifyCharacteristic: BluetoothGattCharacteristic? = null
    private var activeMac: String? = null
    private var activeName: String? = null
    private var userInitiatedDisconnect = false
    private var isShutDown = false
    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var connectTimeoutJob: Job? = null
    private var cccdTimeoutJob: Job? = null

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            val mac: String
            val name: String
            val gen: Long
            val isStale: Boolean
            synchronized(lock) {
                isStale = gatt !== bluetoothGatt
                if (isStale) {
                    mac = ""
                    name = ""
                    gen = -1L
                } else {
                    mac = activeMac ?: gatt.device?.address.orEmpty()
                    name = activeName ?: mac
                    gen = connectionGeneration
                }
            }
            if (isStale) {
                if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    safeDisconnectAndClose(gatt, callDisconnect = false)
                }
                return
            }

            if (status == BluetoothGatt.GATT_SUCCESS &&
                newState == BluetoothProfile.STATE_CONNECTED
            ) {
                Log.i(TAG, "Connected to $mac; discovering services")
                if (!hasConnectPermission()) {
                    handleFailure(
                        gatt = gatt,
                        expectedGeneration = gen,
                        mac = mac,
                        name = name,
                        message = "Bluetooth connect permission denied.",
                        allowReconnect = false
                    )
                    return
                }
                val started = try {
                    gatt.discoverServices()
                } catch (e: SecurityException) {
                    Log.w(TAG, "SecurityException in discoverServices", e)
                    false
                }
                if (!started) {
                    handleFailure(
                        gatt = gatt,
                        expectedGeneration = gen,
                        mac = mac,
                        name = name,
                        message = "Failed to start service discovery.",
                        allowReconnect = true
                    )
                }
                return
            }

            if (newState == BluetoothProfile.STATE_DISCONNECTED ||
                status != BluetoothGatt.GATT_SUCCESS
            ) {
                val shouldReconnect: Boolean
                val emittedGen: Long
                val reconnectDelayMs: Long?
                synchronized(lock) {
                    if (gatt !== bluetoothGatt || gen != connectionGeneration) {
                        return
                    }
                    shouldReconnect = !userInitiatedDisconnect && !isShutDown
                    clearSessionLocked(cancelReconnect = true)
                    val scheduled = if (shouldReconnect) {
                        scheduleReconnectLocked(mac, name)
                    } else {
                        null
                    }
                    emittedGen = scheduled?.first ?: gen
                    reconnectDelayMs = scheduled?.second
                    val nextState = if (shouldReconnect) {
                        val message = if (status == BluetoothGatt.GATT_SUCCESS) {
                            "Disconnected from strip"
                        } else {
                            "Connection lost (status $status)"
                        }
                        BleConnectionState.Error(message, mac)
                    } else {
                        BleConnectionState.Disconnected
                    }
                    if (connectionGeneration == emittedGen) {
                        _connectionState.value = nextState
                    }
                }
                safeDisconnectAndClose(
                    gatt,
                    callDisconnect = newState != BluetoothProfile.STATE_DISCONNECTED
                )
                if (reconnectDelayMs != null) {
                    Log.i(TAG, "Scheduling reconnect to $mac in ${reconnectDelayMs}ms")
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val mac: String
            val name: String
            val gen: Long
            synchronized(lock) {
                if (gatt !== bluetoothGatt) return
                mac = activeMac ?: gatt.device?.address.orEmpty()
                name = activeName ?: mac
                gen = connectionGeneration
            }

            if (status != BluetoothGatt.GATT_SUCCESS) {
                handleFailure(
                    gatt = gatt,
                    expectedGeneration = gen,
                    mac = mac,
                    name = name,
                    message = "Service discovery failed (status $status).",
                    allowReconnect = true
                )
                return
            }

            val service = gatt.getService(SERVICE_UUID)
            val writeChar = service?.getCharacteristic(WRITE_CHAR_UUID)
            if (service == null || writeChar == null) {
                handleFailure(
                    gatt = gatt,
                    expectedGeneration = gen,
                    mac = mac,
                    name = name,
                    message = "LEDDMX service 0xFFE0 / char 0xFFE1 not found.",
                    allowReconnect = false
                )
                return
            }

            val notifyChar = service.getCharacteristic(NOTIFY_CHAR_UUID)
            synchronized(lock) {
                if (gatt !== bluetoothGatt || gen != connectionGeneration) return
                writeCharacteristic = writeChar
                notifyCharacteristic = notifyChar
            }

            val cccdStarted = enableNotifications(gatt, notifyChar)
            if (cccdStarted) {
                startCccdTimeout(gatt, gen, mac, name)
            } else {
                markConnected(gatt, gen, mac, name)
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            val mac: String
            val name: String
            val gen: Long
            synchronized(lock) {
                if (gatt !== bluetoothGatt) return
                mac = activeMac ?: gatt.device?.address.orEmpty()
                name = activeName ?: mac
                gen = connectionGeneration
            }
            if (descriptor.uuid == CCCD_UUID) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    Log.w(TAG, "CCCD write returned status=$status for $mac")
                }
                markConnected(gatt, gen, mac, name)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (!isActiveGatt(gatt)) return
            if (characteristic.uuid == NOTIFY_CHAR_UUID) {
                onNotification(value.copyOf())
            }
        }

        @Suppress("DEPRECATION")
        @Deprecated("Used on API 26-32 only")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
            if (!isActiveGatt(gatt)) return
            if (characteristic.uuid == NOTIFY_CHAR_UUID) {
                characteristic.value?.let { onNotification(it.copyOf()) }
            }
        }
    }

    fun connect(mac: String, name: String) {
        val gen: Long
        synchronized(lock) {
            if (isShutDown) return
            userInitiatedDisconnect = false
            reconnectAttempt = 0
            reconnectJob?.cancel()
            reconnectJob = null
            gen = ++connectionGeneration
        }
        connectInternal(mac, name, expectedGeneration = gen)
    }

    fun disconnect() {
        val gattToClose: BluetoothGatt?
        synchronized(lock) {
            connectionGeneration++
            userInitiatedDisconnect = true
            reconnectAttempt = 0
            gattToClose = clearSessionLocked(cancelReconnect = true)
            _connectionState.value = BleConnectionState.Disconnected
        }
        safeDisconnectAndClose(gattToClose)
    }

    fun shutdown() {
        val gattToClose: BluetoothGatt?
        synchronized(lock) {
            connectionGeneration++
            isShutDown = true
            userInitiatedDisconnect = true
            gattToClose = clearSessionLocked(cancelReconnect = true)
            _connectionState.value = BleConnectionState.Disconnected
        }
        safeDisconnectAndClose(gattToClose)
    }

    @SuppressLint("MissingPermission")
    suspend fun write(payload: ByteArray): Boolean {
        if (!hasConnectPermission()) return false
        val gatt: BluetoothGatt
        val writeChar: BluetoothGattCharacteristic
        synchronized(lock) {
            if (isShutDown) return false
            gatt = bluetoothGatt ?: return false
            writeChar = writeCharacteristic ?: return false
        }

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val status = gatt.writeCharacteristic(
                    writeChar,
                    payload,
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                )
                status == BluetoothStatusCodes.SUCCESS
            } else {
                writeCharacteristicLegacy(gatt, writeChar, payload)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException writing to 0xFFE1", e)
            false
        } catch (e: IllegalStateException) {
            Log.w(TAG, "IllegalStateException writing to 0xFFE1", e)
            false
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun writeCharacteristicLegacy(
        gatt: BluetoothGatt,
        writeChar: BluetoothGattCharacteristic,
        payload: ByteArray
    ): Boolean {
        writeChar.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        writeChar.value = payload
        return gatt.writeCharacteristic(writeChar)
    }

    @SuppressLint("MissingPermission")
    private fun connectInternal(mac: String, name: String, expectedGeneration: Long) {
        if (!hasConnectPermission()) {
            abortConnection(expectedGeneration, "Bluetooth connect permission is required.", mac)
            return
        }
        val adapter = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            abortConnection(expectedGeneration, "Bluetooth is turned off.", mac)
            return
        }
        if (!BluetoothAdapter.checkBluetoothAddress(mac)) {
            abortConnection(expectedGeneration, "Invalid Bluetooth MAC address: $mac", mac)
            return
        }

        val previousGatt: BluetoothGatt?
        synchronized(lock) {
            if (isShutDown || userInitiatedDisconnect || expectedGeneration != connectionGeneration) {
                return
            }
            previousGatt = clearSessionLocked(cancelReconnect = false)
            activeMac = mac
            activeName = name
            _connectionState.value = BleConnectionState.Connecting(mac, name)
        }
        safeDisconnectAndClose(previousGatt)

        val device = try {
            adapter.getRemoteDevice(mac)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Invalid remote device address: $mac", e)
            abortConnection(expectedGeneration, "Invalid device address: $mac", mac)
            return
        }

        val newGatt = try {
            device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException in connectGatt", e)
            abortConnection(expectedGeneration, "Bluetooth connect permission denied.", mac)
            return
        }

        if (newGatt == null) {
            abortConnection(expectedGeneration, "Unable to open BLE GATT connection.", mac)
            return
        }

        var aborted = false
        synchronized(lock) {
            if (isShutDown || userInitiatedDisconnect || expectedGeneration != connectionGeneration) {
                aborted = true
            } else {
                bluetoothGatt = newGatt
                connectTimeoutJob = scope.launch {
                    delay(CONNECT_TIMEOUT_MS.milliseconds)
                    handleFailure(
                        gatt = newGatt,
                        expectedGeneration = expectedGeneration,
                        mac = mac,
                        name = name,
                        message = "Connection timed out.",
                        allowReconnect = true
                    )
                }
            }
        }
        if (aborted) {
            safeDisconnectAndClose(newGatt)
        }
    }

    private fun abortConnection(expectedGeneration: Long, message: String, mac: String) {
        val gattToClose: BluetoothGatt?
        synchronized(lock) {
            if (isShutDown || expectedGeneration != connectionGeneration) {
                return
            }
            gattToClose = clearSessionLocked(cancelReconnect = true)
            _connectionState.value = BleConnectionState.Error(message, mac)
        }
        safeDisconnectAndClose(gattToClose)
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(
        gatt: BluetoothGatt,
        notifyChar: BluetoothGattCharacteristic?
    ): Boolean {
        if (notifyChar == null || !hasConnectPermission()) return false
        return try {
            val notificationsEnabled = gatt.setCharacteristicNotification(notifyChar, true)
            if (!notificationsEnabled) {
                Log.w(TAG, "setCharacteristicNotification returned false for 0xFFE2")
                return false
            }
            val cccd = notifyChar.getDescriptor(CCCD_UUID) ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ==
                    BluetoothStatusCodes.SUCCESS
            } else {
                writeCccdLegacy(gatt, cccd)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException enabling CCCD notifications", e)
            false
        } catch (e: IllegalStateException) {
            Log.w(TAG, "IllegalStateException enabling CCCD notifications", e)
            false
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun writeCccdLegacy(
        gatt: BluetoothGatt,
        cccd: BluetoothGattDescriptor
    ): Boolean {
        cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        return gatt.writeDescriptor(cccd)
    }

    private fun startCccdTimeout(gatt: BluetoothGatt, gen: Long, mac: String, name: String) {
        synchronized(lock) {
            if (gatt !== bluetoothGatt || gen != connectionGeneration) return
            cccdTimeoutJob?.cancel()
            cccdTimeoutJob = scope.launch {
                delay(CCCD_TIMEOUT_MS.milliseconds)
                markConnected(gatt, gen, mac, name)
            }
        }
    }

    private fun markConnected(gatt: BluetoothGatt, gen: Long, mac: String, name: String) {
        synchronized(lock) {
            if (gatt !== bluetoothGatt ||
                gen != connectionGeneration ||
                isShutDown ||
                userInitiatedDisconnect
            ) {
                return
            }
            connectTimeoutJob?.cancel()
            connectTimeoutJob = null
            cccdTimeoutJob?.cancel()
            cccdTimeoutJob = null
            reconnectAttempt = 0
            _connectionState.value = BleConnectionState.Connected(mac, name)
        }
    }

    private fun handleFailure(
        gatt: BluetoothGatt,
        expectedGeneration: Long,
        mac: String,
        name: String,
        message: String,
        allowReconnect: Boolean
    ) {
        val reconnectDelayMs: Long?
        synchronized(lock) {
            if (gatt !== bluetoothGatt || expectedGeneration != connectionGeneration) return
            val shouldReconnect = allowReconnect && !userInitiatedDisconnect && !isShutDown
            clearSessionLocked(cancelReconnect = true)
            val scheduled = if (shouldReconnect) {
                scheduleReconnectLocked(mac, name)
            } else {
                null
            }
            val emittedGen = scheduled?.first ?: expectedGeneration
            reconnectDelayMs = scheduled?.second
            if (connectionGeneration == emittedGen) {
                _connectionState.value = BleConnectionState.Error(message, mac)
            }
        }
        safeDisconnectAndClose(gatt)
        if (reconnectDelayMs != null) {
            Log.i(TAG, "Scheduling reconnect to $mac in ${reconnectDelayMs}ms")
        }
    }

    /** Must be called while holding [lock]. Returns (reconnectGeneration, delayMs) if scheduled. */
    private fun scheduleReconnectLocked(mac: String, name: String): Pair<Long, Long>? {
        if (isShutDown || userInitiatedDisconnect) return null
        if (reconnectAttempt >= RECONNECT_BACKOFF_MS.size) return null
        val delayMs = RECONNECT_BACKOFF_MS[reconnectAttempt]
        reconnectAttempt++
        val reconnectGen = ++connectionGeneration
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(delayMs.milliseconds)
            connectInternal(mac, name, expectedGeneration = reconnectGen)
        }
        return reconnectGen to delayMs
    }

    /** Must be called while holding [lock]. Returns previous GATT handle to close outside [lock]. */
    private fun clearSessionLocked(cancelReconnect: Boolean): BluetoothGatt? {
        if (cancelReconnect) {
            reconnectJob?.cancel()
            reconnectJob = null
        }
        connectTimeoutJob?.cancel()
        connectTimeoutJob = null
        cccdTimeoutJob?.cancel()
        cccdTimeoutJob = null
        val previous = bluetoothGatt
        bluetoothGatt = null
        writeCharacteristic = null
        notifyCharacteristic = null
        activeMac = null
        activeName = null
        return previous
    }

    @SuppressLint("MissingPermission")
    private fun safeDisconnectAndClose(
        gatt: BluetoothGatt?,
        callDisconnect: Boolean = true
    ) {
        if (gatt == null) return
        if (callDisconnect) {
            try {
                if (hasConnectPermission()) {
                    gatt.disconnect()
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "SecurityException disconnecting GATT", e)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "IllegalStateException disconnecting GATT", e)
            }
        }
        try {
            gatt.close()
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException closing GATT", e)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "IllegalStateException closing GATT", e)
        }
    }

    private fun isActiveGatt(gatt: BluetoothGatt): Boolean = synchronized(lock) {
        gatt === bluetoothGatt
    }

    private fun hasConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    companion object {
        private const val TAG = "LedGattClient"
        private const val CONNECT_TIMEOUT_MS = 12_000L
        private const val CCCD_TIMEOUT_MS = 1_500L
        private val RECONNECT_BACKOFF_MS = longArrayOf(1_500L, 3_000L, 6_000L)

        private val SERVICE_UUID: UUID = UUID.fromString(LedDmxProtocol.SERVICE_UUID)
        private val WRITE_CHAR_UUID: UUID = UUID.fromString(LedDmxProtocol.WRITE_CHAR_UUID)
        private val NOTIFY_CHAR_UUID: UUID = UUID.fromString(LedDmxProtocol.NOTIFY_CHAR_UUID)
        private val CCCD_UUID: UUID = UUID.fromString(LedDmxProtocol.CCCD_UUID)
    }
}

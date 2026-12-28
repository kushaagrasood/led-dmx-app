package com.kushaagra.leddmx.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import com.kushaagra.leddmx.data.ScannedStrip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds

/**
 * Unfiltered BLE scanner for LEDDMX devices.
 *
 * Intentionally passes an empty ScanFilter list because some LEDDMX-03 controllers
 * omit Service UUID 0xFFE0 from advertising packets. Devices are tagged in Kotlin
 * via [ScannedStrip.isLedDmx] while retaining all nearby devices for the UI toggle.
 */
class BleScanner(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext: Context = context.applicationContext
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(BluetoothManager::class.java)

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedStrip>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedStrip>> = _scannedDevices.asStateFlow()

    private val _scanError = MutableStateFlow<String?>(null)
    val scanError: StateFlow<String?> = _scanError.asStateFlow()

    private val devicesByMac = ConcurrentHashMap<String, ScannedStrip>()
    private var timeoutJob: Job? = null

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            recordResult(result)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach(::recordResult)
        }

        override fun onScanFailed(errorCode: Int) {
            Log.w(TAG, "BLE scan failed with code=$errorCode")
            _scanError.value = describeScanFailure(errorCode)
            stopScanInternal()
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!hasScanPermission()) {
            _scanError.value = "Bluetooth scan permission is required."
            _isScanning.value = false
            return
        }
        val adapter = bluetoothManager?.adapter
        if (adapter == null) {
            _scanError.value = "Bluetooth is unavailable on this device."
            _isScanning.value = false
            return
        }
        if (!adapter.isEnabled) {
            _scanError.value = "Turn on Bluetooth to scan for LEDDMX strips."
            _isScanning.value = false
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _scanError.value = "BLE scanner is unavailable. Check Bluetooth state."
            _isScanning.value = false
            return
        }

        stopScanInternal()
        devicesByMac.clear()
        _scannedDevices.value = emptyList()
        _scanError.value = null

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .build()

        try {
            // Deliberately unfiltered: LEDDMX-03 strips may omit 0xFFE0 from adv packets.
            scanner.startScan(emptyList(), settings, scanCallback)
            _isScanning.value = true
            timeoutJob = scope.launch {
                delay(SCAN_TIMEOUT_MS.milliseconds)
                stopScanInternal()
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException starting BLE scan", e)
            _scanError.value = "Bluetooth scan permission denied."
            _isScanning.value = false
        } catch (e: IllegalStateException) {
            Log.w(TAG, "IllegalStateException starting BLE scan", e)
            _scanError.value = "Bluetooth must be enabled to scan."
            _isScanning.value = false
        }
    }

    fun stopScan() {
        stopScanInternal()
    }

    @SuppressLint("MissingPermission")
    private fun stopScanInternal() {
        timeoutJob?.cancel()
        timeoutJob = null
        if (!_isScanning.compareAndSet(expect = true, update = false)) return
        if (!hasScanPermission()) return
        try {
            val adapter = bluetoothManager?.adapter
            if (adapter != null && adapter.isEnabled) {
                adapter.bluetoothLeScanner?.stopScan(scanCallback)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException stopping BLE scan", e)
        } catch (e: IllegalStateException) {
            Log.w(TAG, "IllegalStateException stopping BLE scan", e)
        }
    }

    @SuppressLint("MissingPermission")
    private fun recordResult(result: ScanResult) {
        val device = result.device ?: return
        val mac = device.address ?: return
        val advertisedName = result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
        val deviceName = if (advertisedName == null && hasConnectPermission()) {
            try {
                device.name?.takeIf { it.isNotBlank() }
            } catch (_: SecurityException) {
                null
            }
        } else {
            advertisedName
        }

        val existing = devicesByMac[mac]
        val resolvedName = deviceName ?: existing?.name
        val isLedDmx = resolvedName?.startsWith(LEDDMX_PREFIX, ignoreCase = true) == true

        devicesByMac[mac] = ScannedStrip(
            mac = mac,
            name = resolvedName,
            rssi = result.rssi,
            isLedDmx = isLedDmx
        )

        _scannedDevices.value = devicesByMac.values.sortedWith(DEVICE_COMPARATOR)
    }

    private fun hasScanPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_SCAN
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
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

    private fun describeScanFailure(errorCode: Int): String = when (errorCode) {
        ScanCallback.SCAN_FAILED_ALREADY_STARTED -> "A BLE scan is already running."
        ScanCallback.SCAN_FAILED_APPLICATION_REGISTRATION_FAILED ->
            "BLE scan failed to register. Toggle Bluetooth and retry."
        ScanCallback.SCAN_FAILED_FEATURE_UNSUPPORTED ->
            "BLE scanning is not supported on this device."
        ScanCallback.SCAN_FAILED_INTERNAL_ERROR ->
            "Internal Bluetooth error during scan."
        else -> "BLE scan failed (code $errorCode)."
    }

    companion object {
        private const val TAG = "BleScanner"
        private const val LEDDMX_PREFIX = "LEDDMX"
        const val SCAN_TIMEOUT_MS = 15_000L

        private val DEVICE_COMPARATOR: Comparator<ScannedStrip> =
            compareByDescending<ScannedStrip> { it.isLedDmx }
                .thenByDescending { !it.name.isNullOrBlank() }
                .thenByDescending { it.rssi }
    }
}

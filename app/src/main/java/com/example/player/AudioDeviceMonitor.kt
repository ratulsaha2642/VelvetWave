package com.example.player

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.data.model.AudioOutputDeviceInfo
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AudioDeviceMonitor(context: Context) {

    companion object {
        private val WIRELESS_TYPES: Set<Int> = buildSet {
            add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                add(AudioDeviceInfo.TYPE_HEARING_AID)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AudioDeviceInfo.TYPE_BLE_HEADSET)
                add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
            }
        }

        private val WIRED_TYPES: Set<Int> = buildSet {
            add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
            add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
            add(AudioDeviceInfo.TYPE_USB_DEVICE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(AudioDeviceInfo.TYPE_USB_HEADSET)
            }
            add(AudioDeviceInfo.TYPE_LINE_ANALOG)
            add(AudioDeviceInfo.TYPE_LINE_DIGITAL)
            add(AudioDeviceInfo.TYPE_AUX_LINE)
        }

        private val BASE_RELEVANT_TYPES: Set<Int> = setOf(
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_HDMI,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_LINE_DIGITAL,
            AudioDeviceInfo.TYPE_AUX_LINE
        )
    }

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val _devices = MutableStateFlow<List<AudioOutputDeviceInfo>>(emptyList())
    val devices: StateFlow<List<AudioOutputDeviceInfo>> = _devices.asStateFlow()

    private val _activeLabel = MutableStateFlow("Device Speaker")
    val activeLabel: StateFlow<String> = _activeLabel.asStateFlow()

    private val _activeRouteKey = MutableStateFlow("SPEAKER")
    val activeRouteKey: StateFlow<String> = _activeRouteKey.asStateFlow()

    private val _activeDeviceKey = MutableStateFlow("SPEAKER")
    val activeDeviceKey: StateFlow<String> = _activeDeviceKey.asStateFlow()

    private val monitorScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> }
    )
    private val refreshLock = Any()

    @Volatile
    private var released: Boolean = false
    private var callbackRegistered: Boolean = false

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshAsync()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshAsync()
        }
    }

    init {
        monitorScope.launch {
            if (released) return@launch
            refresh()
            synchronized(refreshLock) {
                if (!released && !callbackRegistered) {
                    runCatching {
                        audioManager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
                        callbackRegistered = audioManager != null
                    }
                }
            }
        }
    }

    fun refreshAsync() {
        if (released) return
        monitorScope.launch {
            if (!released) refresh()
        }
    }

    fun refresh() = synchronized(refreshLock) {
        if (released) return@synchronized
        val raw = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.toList().orEmpty()
        }.getOrDefault(emptyList())

        val mapped = raw.filter { isUserRelevantOutput(it.type) }.map { info ->
            val typeName = describeType(info.type)
            val product = info.productName?.toString()?.takeIf { it.isNotBlank() }
            val name = if (product != null && !product.equals(Build.MODEL, ignoreCase = true)) {
                "$product ($typeName)"
            } else {
                typeName
            }
            AudioOutputDeviceInfo(
                id = info.id,
                name = name,
                typeLabel = typeName,
                sampleRatesHz = info.sampleRates?.toList().orEmpty().sorted(),
                isWireless = info.type in WIRELESS_TYPES,
                isUsbOrWired = info.type in WIRED_TYPES
            )
        }.distinctBy { it.name }

        _devices.value = mapped

        val preferred = mapped.firstOrNull { it.isUsbOrWired }
            ?: mapped.firstOrNull { it.isWireless }
            ?: mapped.firstOrNull()
        val resolvedLabel = preferred?.name ?: "Device Speaker"
        val resolvedRoute = when {
            preferred == null -> "SPEAKER"
            preferred.typeLabel.contains("USB", ignoreCase = true) -> "USB_DAC"
            preferred.isUsbOrWired -> "WIRED"
            preferred.isWireless -> "BLUETOOTH"
            else -> "SPEAKER"
        }
        _activeLabel.value = resolvedLabel
        _activeRouteKey.value = resolvedRoute
        _activeDeviceKey.value = DeviceProfileMatcher.buildDeviceKey(resolvedLabel, resolvedRoute)
    }

    private fun isUserRelevantOutput(type: Int): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && type == AudioDeviceInfo.TYPE_USB_HEADSET) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
        ) {
            return true
        }
        return type in BASE_RELEVANT_TYPES
    }

    private fun describeType(type: Int): String = when {
        type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Device Speaker"
        type == AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
        type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
        type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
        type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && type == AudioDeviceInfo.TYPE_USB_HEADSET) -> "USB DAC / Audio"
        type == AudioDeviceInfo.TYPE_HDMI -> "HDMI Audio"
        type == AudioDeviceInfo.TYPE_LINE_ANALOG || type == AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Line Out"
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER) -> "LE Audio"
        type == AudioDeviceInfo.TYPE_AUX_LINE -> "AUX Out"
        else -> "Audio Output"
    }

    fun release() {
        synchronized(refreshLock) {
            released = true
            if (callbackRegistered) {
                callbackRegistered = false
                runCatching {
                    audioManager?.unregisterAudioDeviceCallback(callback)
                }
            }
        }
        monitorScope.cancel()
    }
}

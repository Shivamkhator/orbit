package com.orbit.app.core.events

import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.usb.UsbManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.orbit.app.core.model.ActivityEventSink
import com.orbit.app.core.model.ActivityId
import com.orbit.app.core.model.ActivityPriority
import com.orbit.app.core.model.ActivitySource
import com.orbit.app.core.model.EventTogglesConfig
import com.orbit.app.core.model.LiveActivity
import com.orbit.app.core.model.ScreenRecordActivityPayload
import com.orbit.app.core.model.SystemAlertPayload
import com.orbit.app.core.model.SystemAlertType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Monitors transient device/connectivity state transitions (Low Battery, Wi-Fi, Headphones,
 * Bluetooth, Airplane mode, Hotspot, VPN, Do Not Disturb, Adaptive Brightness, Dark Mode,
 * Auto-Rotate, and USB devices) cleanly on-device without background polling.
 */
@Singleton
class SystemEventMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val activitySink: ActivityEventSink
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val connectivityManager by lazy { context.getSystemService(ConnectivityManager::class.java) }
    private val audioManager by lazy { context.getSystemService(AudioManager::class.java) }
    private val notificationManager by lazy { context.getSystemService(NotificationManager::class.java) }

    private var started = false
    private var toggles = EventTogglesConfig()
    private var transientClearJob: Job? = null
    @Volatile
    private var transientPausedForExpanded: Boolean = false

    fun setExpandedActive(expanded: Boolean) {
        if (transientPausedForExpanded == expanded) return
        transientPausedForExpanded = expanded
        if (expanded) {
            transientClearJob?.cancel()
        } else if (activeSystemAlertPresent) {
            scheduleTransientClear()
        }
    }

    private var activeSystemAlertPresent: Boolean = false

    private fun scheduleTransientClear() {
        transientClearJob?.cancel()
        if (transientPausedForExpanded) return
        transientClearJob = scope.launch {
            delay(5_000L)
            activeSystemAlertPresent = false
            activitySink.removeActivity(SYSTEM_ALERT_ACTIVITY_ID)
        }
    }
    private var lowBatteryActive = false
    private var micRecordingActive = false
    private var micRecordingStartMs = 0L

    private var lastWifiConnected: Boolean? = null
    private var lastMobileDataConnected: Boolean? = null
    private var lastVpnConnected: Boolean? = null
    private var lastHeadphonesConnected: Boolean? = null
    private var lastRingerMode: Int? = null
    private var lastDarkMode: Boolean? = null
    private var lastBrightnessMode: Int? = null
    private var lastAutoRotate: Int? = null
    private var lastBluetoothOn: Boolean? = null
    private var lastHotspotOn: Boolean? = null
    private var lastDndActive: Boolean? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                Intent.ACTION_BATTERY_CHANGED -> handleBattery(intent)
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                    val on = intent.getBooleanExtra("state", false)
                    emitTransient(
                        SystemAlertType.AIRPLANE_MODE,
                        title = if (on) "Airplane Mode On" else "Airplane Mode Off",
                        subtitle = if (on) "Radios disabled" else "Radios restored",
                        isPositive = on
                    )
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val on = when (state) {
                        BluetoothAdapter.STATE_ON -> true
                        BluetoothAdapter.STATE_OFF -> false
                        else -> return
                    }
                    if (lastBluetoothOn != on) {
                        lastBluetoothOn = on
                        emitTransient(
                            SystemAlertType.BLUETOOTH,
                            title = if (on) "Bluetooth On" else "Bluetooth Off",
                            subtitle = if (on) "Ready to pair" else "Disconnected",
                            isPositive = on
                        )
                    }
                }
                ACTION_BT_BATTERY_LEVEL_CHANGED -> {
                    val level = intent.getIntExtra(EXTRA_BT_BATTERY_LEVEL, -1)
                    if (level in 0..100) {
                        val connectedName = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                            ?.firstOrNull { it.isBluetoothOutput() }
                            ?.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                            ?: "Bluetooth Audio"
                        emitTransient(
                            SystemAlertType.BLUETOOTH,
                            title = connectedName,
                            subtitle = "Battery $level%",
                            isPositive = level > 15,
                            deviceName = connectedName,
                            batteryPercent = level
                        )
                    }
                }
                ACTION_WIFI_AP_STATE_CHANGED -> {
                    val state = intent.getIntExtra("wifi_state", -1)
                    val on = when (state) {
                        13 -> true
                        11 -> false
                        else -> return
                    }
                    if (lastHotspotOn != on) {
                        lastHotspotOn = on
                        emitTransient(
                            SystemAlertType.HOTSPOT,
                            title = if (on) "Hotspot Active" else "Hotspot Off",
                            subtitle = if (on) "Sharing network" else "Tethering stopped",
                            isPositive = on
                        )
                    }
                }
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    val dndOn = notificationManager?.currentInterruptionFilter !=
                        NotificationManager.INTERRUPTION_FILTER_ALL
                    if (dndOn && toggles.autoVibrateOnDnd) {
                        runCatching {
                            if (notificationManager?.isNotificationPolicyAccessGranted == true) {
                                notificationManager.setInterruptionFilter(
                                    NotificationManager.INTERRUPTION_FILTER_ALL
                                )
                            }
                            audioManager?.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                        }
                    }
                    if (lastDndActive != null && lastDndActive != dndOn) {
                        emitTransient(
                            SystemAlertType.DO_NOT_DISTURB,
                            title = if (dndOn) "Do Not Disturb On" else "Do Not Disturb Off",
                            subtitle = if (dndOn) "Alerts silenced" else "All alerts allowed",
                            isPositive = dndOn
                        )
                    }
                    lastDndActive = dndOn
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> emitTransient(
                    SystemAlertType.USB_DEVICE,
                    title = "USB Connected",
                    subtitle = "External USB accessory",
                    isPositive = true
                )
                UsbManager.ACTION_USB_DEVICE_DETACHED -> emitTransient(
                    SystemAlertType.USB_DEVICE,
                    title = "USB",
                    subtitle = "Removed",
                    isPositive = false
                )
                AudioManager.RINGER_MODE_CHANGED_ACTION,
                "android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION" -> {
                    val mode = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)
                    if (mode != -1 && (lastRingerMode == null || lastRingerMode != mode)) {
                        val (label, positive) = when (mode) {
                            AudioManager.RINGER_MODE_NORMAL -> "Ring" to true
                            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate" to true
                            AudioManager.RINGER_MODE_SILENT -> "Silent" to false
                            else -> "Ring" to true
                        }
                        emitTransient(
                            SystemAlertType.RINGER_MODE,
                            title = label,
                            subtitle = "",
                            isPositive = positive
                        )
                    }
                    if (mode != -1) lastRingerMode = mode
                }
                "android.media.VOLUME_CHANGED_ACTION" -> {
                    val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                    val newVal = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", -1)
                    val prevVal = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_PREV_VALUE", -1)
                    if (streamType != -1 && newVal != -1 && newVal != prevVal &&
                        (streamType == AudioManager.STREAM_MUSIC ||
                            streamType == AudioManager.STREAM_RING ||
                            streamType == AudioManager.STREAM_VOICE_CALL ||
                            streamType == AudioManager.STREAM_ALARM ||
                            streamType == AudioManager.STREAM_NOTIFICATION)
                    ) {
                        val maxVol = (audioManager?.getStreamMaxVolume(streamType) ?: 15).coerceAtLeast(1)
                        val pct = ((newVal * 100f) / maxVol).toInt().coerceIn(0, 100)
                        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
                        val ringerTag = when {
                            ringer == AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
                            ringer == AudioManager.RINGER_MODE_SILENT || pct == 0 -> "Silent"
                            else -> "Ring"
                        }
                        val streamLabel = when (streamType) {
                            AudioManager.STREAM_MUSIC -> "Media Volume"
                            AudioManager.STREAM_RING -> "Ring Volume"
                            AudioManager.STREAM_VOICE_CALL -> "Call Volume"
                            AudioManager.STREAM_ALARM -> "Alarm Volume"
                            else -> "Notification Volume"
                        }
                        emitTransient(
                            type = SystemAlertType.RINGER_MODE,
                            title = "$ringerTag $pct",
                            subtitle = streamLabel,
                            isPositive = ringer != AudioManager.RINGER_MODE_SILENT && pct > 0,
                            volumePercent = pct
                        )
                    }
                }
            }
        }
    }

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (lastWifiConnected == false) {
                emitTransient(SystemAlertType.WIFI, "On", "Wi-Fi", true)
            }
            lastWifiConnected = true
        }

        override fun onLost(network: Network) {
            if (lastWifiConnected == true) {
                emitTransient(SystemAlertType.WIFI, "Off", "Wi-Fi", false)
            }
            lastWifiConnected = false
        }
    }

    private val mobileDataCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (lastMobileDataConnected == false) {
                emitTransient(SystemAlertType.MOBILE_DATA, "Data On", "Mobile", true)
            }
            lastMobileDataConnected = true
        }

        override fun onLost(network: Network) {
            if (lastMobileDataConnected == true) {
                emitTransient(SystemAlertType.MOBILE_DATA, "Data Off", "Mobile", false)
            }
            lastMobileDataConnected = false
        }
    }

    private val vpnCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (lastVpnConnected == false) {
                emitTransient(SystemAlertType.VPN, "VPN Connected", "Protected tunnel", true)
            }
            lastVpnConnected = true
        }

        override fun onLost(network: Network) {
            if (lastVpnConnected == true) {
                emitTransient(SystemAlertType.VPN, "VPN Disconnected", "Tunnel closed", false)
            }
            lastVpnConnected = false
        }
    }

    private val audioCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val external = addedDevices?.firstOrNull { it.isExternalHeadset() } ?: return
            if (lastHeadphonesConnected != true) {
                lastHeadphonesConnected = true
                val deviceLabel = external.productName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                emitTransient(
                    type = SystemAlertType.HEADPHONES,
                    title = deviceLabel ?: "Audio Connected",
                    subtitle = if (deviceLabel != null) "Connected" else "Headphones active",
                    isPositive = true,
                    deviceName = deviceLabel
                )
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            val removedHeadset = removedDevices?.any { it.isExternalHeadset() } == true
            val stillConnected = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                ?.any { it.isExternalHeadset() } == true
            if (removedHeadset && !stillConnected && lastHeadphonesConnected == true) {
                lastHeadphonesConnected = false
                emitTransient(
                    SystemAlertType.HEADPHONES,
                    "Audio Disconnected",
                    "Speaker output",
                    false
                )
            }
        }
    }

    private val recordingCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>?) {
            val active = !configs.isNullOrEmpty()
            updateMicRecordingState(active)
        }
    }

    private fun updateMicRecordingState(active: Boolean) {
        val mode = audioManager?.mode
        val isCallAudioActive = mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION
        if (!toggles.voiceRecordingEnabled || !active || isCallAudioActive) {
            if (micRecordingActive) {
                micRecordingActive = false
                micRecordingStartMs = 0L
                scope.launch { activitySink.removeActivity(MIC_RECORD_ACTIVITY_ID) }
            }
            return
        }
        if (!micRecordingActive) {
            micRecordingActive = true
            micRecordingStartMs = SystemClock.elapsedRealtime()
        }
        scope.launch {
            activitySink.upsertActivity(
                LiveActivity(
                    id = MIC_RECORD_ACTIVITY_ID,
                    source = ActivitySource.SYSTEM,
                    priority = ActivityPriority.HIGH,
                    title = "Voice recording",
                    subtitle = "Microphone active",
                    screenRecord = ScreenRecordActivityPayload(
                        label = "Voice recording",
                        isCast = false,
                        isMicRecording = true,
                        startElapsedRealtimeMs = micRecordingStartMs
                    ),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    private val settingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            checkBrightnessAndRotate()
        }
    }

    private val configCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            val dark = (newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            if (lastDarkMode != null && lastDarkMode != dark) {
                emitTransient(
                    SystemAlertType.DARK_MODE,
                    title = if (dark) "Dark Theme" else "Light Theme",
                    subtitle = if (dark) "Night mode active" else "Daylight mode active",
                    isPositive = dark
                )
            }
            lastDarkMode = dark
        }

        override fun onLowMemory() {}
    }

    fun setEventToggles(config: EventTogglesConfig) {
        toggles = config
        if (!config.lowBatteryEnabled && lowBatteryActive) {
            lowBatteryActive = false
            scope.launch { activitySink.removeActivity(LOW_BATTERY_ACTIVITY_ID) }
        }
        if (!config.voiceRecordingEnabled && micRecordingActive) {
            updateMicRecordingState(false)
        }
    }

    fun start() {
        if (started) return
        started = true
        seedBaselines()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(ACTION_BT_BATTERY_LEVEL_CHANGED)
            addAction(ACTION_WIFI_AP_STATE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction("android.media.INTERNAL_RINGER_MODE_CHANGED_ACTION")
            addAction("android.media.VOLUME_CHANGED_ACTION")
        }
        context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)

        runCatching {
            val wifiReq = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            connectivityManager?.registerNetworkCallback(wifiReq, wifiCallback)

            val mobileReq = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                .build()
            connectivityManager?.registerNetworkCallback(mobileReq, mobileDataCallback)

            val vpnReq = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                .build()
            connectivityManager?.registerNetworkCallback(vpnReq, vpnCallback)
        }

        audioManager?.registerAudioDeviceCallback(audioCallback, mainHandler)
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS_MODE),
            false,
            settingsObserver
        )
        context.contentResolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),
            false,
            settingsObserver
        )
        context.registerComponentCallbacks(configCallbacks)
    }

    fun stop() {
        if (!started) return
        started = false
        transientClearJob?.cancel()
        runCatching { context.unregisterReceiver(receiver) }
        runCatching { connectivityManager?.unregisterNetworkCallback(wifiCallback) }
        runCatching { connectivityManager?.unregisterNetworkCallback(mobileDataCallback) }
        runCatching { connectivityManager?.unregisterNetworkCallback(vpnCallback) }
        runCatching { audioManager?.unregisterAudioDeviceCallback(audioCallback) }
        runCatching { audioManager?.unregisterAudioRecordingCallback(recordingCallback) }
        runCatching { context.contentResolver.unregisterContentObserver(settingsObserver) }
        runCatching { context.unregisterComponentCallbacks(configCallbacks) }
        lowBatteryActive = false
        micRecordingActive = false
        scope.launch {
            activitySink.removeActivity(LOW_BATTERY_ACTIVITY_ID)
            activitySink.removeActivity(SYSTEM_ALERT_ACTIVITY_ID)
            activitySink.removeActivity(MIC_RECORD_ACTIVITY_ID)
        }
    }

    private fun seedBaselines() {
        val activeNet = connectivityManager?.activeNetwork
        val caps = connectivityManager?.getNetworkCapabilities(activeNet)
        lastWifiConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        lastMobileDataConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        lastVpnConnected = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        lastHeadphonesConnected = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            ?.any { it.isExternalHeadset() } == true
        lastRingerMode = runCatching { audioManager?.ringerMode }.getOrNull()
        lastDarkMode = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        lastDndActive = notificationManager?.currentInterruptionFilter !=
            NotificationManager.INTERRUPTION_FILTER_ALL
        lastBrightnessMode = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
        }.getOrNull()
        lastAutoRotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION)
        }.getOrNull()
    }

    private fun checkBrightnessAndRotate() {
        val brightness = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
        }.getOrNull()
        if (brightness != null && lastBrightnessMode != null && brightness != lastBrightnessMode) {
            val adaptive = brightness == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            emitTransient(
                SystemAlertType.ADAPTIVE_BRIGHTNESS,
                title = if (adaptive) "Adaptive Brightness On" else "Manual Brightness",
                subtitle = if (adaptive) "Auto-adjusting display" else "Fixed brightness",
                isPositive = adaptive
            )
        }
        lastBrightnessMode = brightness

        val rotate = runCatching {
            Settings.System.getInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION)
        }.getOrNull()
        if (rotate != null && lastAutoRotate != null && rotate != lastAutoRotate) {
            val auto = rotate == 1
            emitTransient(
                SystemAlertType.AUTO_ROTATE,
                title = if (auto) "Auto-Rotate On" else "Rotation Locked",
                subtitle = if (auto) "Screen follows orientation" else "Portrait locked",
                isPositive = auto
            )
        }
        lastAutoRotate = rotate
    }

    private fun handleBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) (level * 100) / scale else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val shouldWarnLow = toggles.lowBatteryEnabled && !isCharging && pct in 1..15
        if (shouldWarnLow && !lowBatteryActive) {
            lowBatteryActive = true
            scope.launch {
                activitySink.upsertActivity(
                    LiveActivity(
                        id = LOW_BATTERY_ACTIVITY_ID,
                        source = ActivitySource.CHARGING,
                        priority = ActivityPriority.HIGH,
                        title = "Low Battery • $pct%",
                        subtitle = "Connect charger",
                        systemAlert = SystemAlertPayload(
                            eventType = SystemAlertType.LOW_BATTERY,
                            title = "Low Battery • $pct%",
                            subtitle = "Connect charger",
                            isPositive = false
                        ),
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
        } else if (!shouldWarnLow && lowBatteryActive) {
            lowBatteryActive = false
            scope.launch { activitySink.removeActivity(LOW_BATTERY_ACTIVITY_ID) }
        }
    }

    private fun emitTransient(
        type: SystemAlertType,
        title: String,
        subtitle: String,
        isPositive: Boolean,
        deviceName: String? = null,
        batteryPercent: Int? = null,
        volumePercent: Int? = null
    ) {
        if (!toggles.isSystemAlertEnabled(type)) return
        transientClearJob?.cancel()
        activeSystemAlertPresent = true
        scope.launch {
            activitySink.upsertActivity(
                LiveActivity(
                    id = SYSTEM_ALERT_ACTIVITY_ID,
                    source = ActivitySource.SYSTEM,
                    priority = ActivityPriority.HIGH,
                    title = title,
                    subtitle = subtitle,
                    systemAlert = SystemAlertPayload(
                        eventType = type,
                        title = title,
                        subtitle = subtitle,
                        isPositive = isPositive,
                        deviceName = deviceName,
                        batteryPercent = batteryPercent,
                        volumePercent = volumePercent
                    ),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
        scheduleTransientClear()
    }

    private fun AudioDeviceInfo.isBluetoothOutput(): Boolean = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> true
        else -> false
    }

    private fun AudioDeviceInfo.isExternalHeadset(): Boolean = when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> true
        else -> false
    }

    companion object {
        private const val ACTION_WIFI_AP_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
        private const val ACTION_BT_BATTERY_LEVEL_CHANGED =
            "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
        private const val EXTRA_BT_BATTERY_LEVEL = "android.bluetooth.device.extra.BATTERY_LEVEL"
        val SYSTEM_ALERT_ACTIVITY_ID = ActivityId("system:alert")
        val LOW_BATTERY_ACTIVITY_ID = ActivityId("battery:low")
        val MIC_RECORD_ACTIVITY_ID = ActivityId("system:mic_record")
    }
}

package com.litapp.listen

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Reports whether the active output for speech media is a protected headset.
 * On API 31+ the platform exposes the actual media output devices; older
 * releases only expose legacy flags, so an unresolved route is marked uncertain
 * and headphones-only playback fails closed.
 */
class AndroidAudioRouteMonitor(
    context: Context,
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val _output = MutableStateFlow(readOutput())
    val output: StateFlow<AudioOutputState> = _output
    private val listeners = mutableSetOf<(AudioOutputState) -> Unit>()
    private var registered = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refresh()
    }

    fun currentOutput(): AudioOutputState = readOutput()

    fun start(listener: (AudioOutputState) -> Unit) {
        listeners += listener
        if (!registered) {
            runCatching {
                audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler)
                registered = true
            }
        }
        listener(readOutput())
    }

    fun stop(listener: (AudioOutputState) -> Unit) {
        listeners -= listener
        if (listeners.isEmpty() && registered) {
            runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
            registered = false
        }
    }

    private fun refresh() {
        val latest = readOutput()
        _output.value = latest
        listeners.toList().forEach { it(latest) }
    }

    private fun readOutput(): AudioOutputState {
        val manager = audioManager ?: return AudioOutputState(false, true, true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val devices = runCatching { manager.getAudioDevicesForAttributes(attributes) }.getOrNull()
                ?: return AudioOutputState(false, true, true)
            if (devices.isEmpty()) return AudioOutputState(false, false, true)
            val protectedCount = devices.count { isProtectedHeadset(it.type) }
            val speakerCount = devices.count { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            val unknownCount = devices.size - protectedCount - speakerCount
            return AudioOutputState(
                hasProtectedHeadset = protectedCount > 0,
                hasSpeaker = speakerCount > 0,
                uncertain = speakerCount > 0 || unknownCount > 0,
            )
        }
        // Pre-33 has no active-output-for-attributes API; legacy flags describe connected
        // devices rather than the actual media route, so headphones-only must fail closed.
        return AudioOutputState(hasProtectedHeadset = false, hasSpeaker = false, uncertain = true)
    }

    private fun isProtectedHeadset(type: Int): Boolean = when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_HEARING_AID,
        -> true
        else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && type == AudioDeviceInfo.TYPE_BLE_HEADSET
    }
}

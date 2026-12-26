package com.litapp.listen

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.app.NotificationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Timeout and retry bounds for one playback failure episode. */
data class ListenTimeouts(
    val engineInitMs: Long = ENGINE_INIT_TIMEOUT_MS,
    val firstAudioMs: Long = FIRST_AUDIO_TIMEOUT_MS,
    val segmentTimeoutCalculator: (Int, Float) -> Long = { length, rate ->
        com.litapp.listen.segmentTimeoutMs(length, rate) ?: 30_000L
    },
    val previewMs: Long = 8_000L,
    val serviceReadyMs: Long = 5_000L,
    val failoverMaxElapsedMs: Long = 45_000L,
    val failoverMaxAttempts: Int = 6,
    val failoverMaxPerProvider: Int = 2,
    val timerTickMs: Long = 500L,
    val routeCheckMs: Long = 1_000L,
)

/**
 * Android host boundary for the playback controller. Keeping platform calls behind this
 * interface lets the production controller be exercised on the JVM with controllable
 * engine, route, focus, service, clock and storage fakes.
 */
interface ListenPlaybackPlatform {
    fun online(): Boolean
    fun elapsedRealtime(): Long
    fun createEngine(): ListenSpeechEngine
    fun discoverEngines(localeTag: String?, callback: (List<SpeechEngineInstall>) -> Unit)
    fun post(block: () -> Unit)
    fun loadPreferences(): ListenPreferences
    fun savePreferences(preferences: ListenPreferences): Boolean
    fun loadConsent(): ListenConsentState
    fun saveConsent(consent: ListenConsentState): Boolean
    fun hasPendingConsentRevocation(): Boolean = false
    fun currentOutput(): AudioOutputState
    fun startRouteMonitor(listener: (AudioOutputState) -> Unit)
    fun stopRouteMonitor(listener: (AudioOutputState) -> Unit)
    fun requestAudioFocus(onFocusChange: (FocusEvent) -> Unit): Boolean
    fun abandonAudioFocus()
    fun notificationsAllowed(): Boolean
    fun startForegroundService(onReady: () -> Unit, onFailed: (String?) -> Unit): Boolean
    fun stopForegroundService()
    fun setServiceGoneListener(listener: (() -> Unit)?) {}
}

/** Process-wide token-keyed signals between the foreground service and the controller that started it. */
internal object ListenServiceSignals {
    private val gate = ListenServiceSignalGate()

    fun beginStart(ready: () -> Unit, failed: (String?) -> Unit): Long = gate.beginStart(ready, failed)

    fun ready(token: Long): Boolean = gate.ready(token)

    fun failed(token: Long, message: String?): Boolean = gate.failed(token, message)

    fun timedOut(token: Long, message: String?): Boolean = gate.timedOut(token, message)

    fun destroyed(token: Long, message: String?): Boolean = gate.destroyed(token, message)

    fun cancel(token: Long? = null): Boolean = gate.cancel(token)

    fun isCurrent(token: Long): Boolean = gate.isCurrent(token)

    fun acceptsAction(token: Long): Boolean = gate.acceptsAction(token)

    fun setGoneListener(listener: (() -> Unit)?) = gate.setGoneListener(listener)
}

class AndroidListenPlaybackPlatform(context: Context) : ListenPlaybackPlatform {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val engineFactory = AndroidListenSpeechEngineFactory(appContext)
    private val routeMonitor = AndroidAudioRouteMonitor(appContext)
    private val catalog = AndroidTtsCatalog(appContext)
    private val store = ListenPreferencesStore(appContext)
    private var focusListener: ((FocusEvent) -> Unit)? = null

    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener { change ->
                val event = mapFocusChange(change)
                mainHandler.post { focusListener?.invoke(event) }
            }
            .build()

    override fun online(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()

    override fun createEngine(): ListenSpeechEngine = engineFactory.create()

    override fun discoverEngines(localeTag: String?, callback: (List<SpeechEngineInstall>) -> Unit) {
        catalog.discover(localeTag) { found -> mainHandler.post { callback(found) } }
    }

    override fun post(block: () -> Unit) {
        mainHandler.post(block)
    }

    override fun loadPreferences(): ListenPreferences = store.loadPreferences()

    override fun savePreferences(preferences: ListenPreferences): Boolean = store.savePreferences(preferences)

    override fun loadConsent(): ListenConsentState = store.loadConsent()

    override fun saveConsent(consent: ListenConsentState): Boolean = store.saveConsent(consent)

    override fun hasPendingConsentRevocation(): Boolean = store.hasPendingRevocation()

    override fun currentOutput(): AudioOutputState = routeMonitor.currentOutput()

    override fun startRouteMonitor(listener: (AudioOutputState) -> Unit) = routeMonitor.start(listener)

    override fun stopRouteMonitor(listener: (AudioOutputState) -> Unit) = routeMonitor.stop(listener)

    override fun requestAudioFocus(onFocusChange: (FocusEvent) -> Unit): Boolean {
        val manager = audioManager ?: return false
        focusListener = onFocusChange
        val result = runCatching { manager.requestAudioFocus(focusRequest) }
            .getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        if (result != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusListener = null
            return false
        }
        return true
    }

    override fun abandonAudioFocus() {
        focusListener = null
        audioManager?.let { runCatching { it.abandonAudioFocusRequest(focusRequest) } }
    }

    override fun notificationsAllowed(): Boolean {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(ListenPlaybackService.CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    override fun startForegroundService(onReady: () -> Unit, onFailed: (String?) -> Unit): Boolean {
        val token = ListenServiceSignals.beginStart(onReady, onFailed)
        val started = ListenPlaybackService.ensureStarted(appContext, token)
        if (!started) {
            ListenServiceSignals.cancel(token)
            return false
        }
        mainHandler.postDelayed(
            { ListenServiceSignals.timedOut(token, "Background narration didn't start in time.") },
            ListenTimeouts().serviceReadyMs,
        )
        return true
    }

    override fun stopForegroundService() {
        ListenServiceSignals.cancel()
        ListenPlaybackService.stopService(appContext)
    }

    override fun setServiceGoneListener(listener: (() -> Unit)?) {
        ListenServiceSignals.setGoneListener(listener)
    }

    private fun mapFocusChange(change: Int): FocusEvent = when (change) {
        AudioManager.AUDIOFOCUS_LOSS -> FocusEvent.PermanentLoss
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
        -> FocusEvent.TransientLoss
        AudioManager.AUDIOFOCUS_GAIN -> FocusEvent.Gain
        else -> FocusEvent.None
    }
}

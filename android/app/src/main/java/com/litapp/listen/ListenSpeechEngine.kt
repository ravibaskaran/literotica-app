package com.litapp.listen

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale

enum class SpeechEngineInitResult { Ready, Failed, EngineMismatch }

enum class SpeechStopOutcome { Stopped, Uncertain }

internal fun mapSpeechStopResult(stopResult: Int, successResult: Int): SpeechStopOutcome =
    if (stopResult == successResult) SpeechStopOutcome.Stopped else SpeechStopOutcome.Uncertain

internal fun mapSpeechStopCall(stopCall: (() -> Int)?, successResult: Int): SpeechStopOutcome {
    val call = stopCall ?: return SpeechStopOutcome.Uncertain
    return runCatching { mapSpeechStopResult(call(), successResult) }
        .getOrDefault(SpeechStopOutcome.Uncertain)
}

// Before initialization completes or before any utterance was accepted there is no platform queue
// to clear, so stopping is already confirmed even if TextToSpeech.stop() cannot report success yet.
internal fun resolveSpeechStopOutcome(
    hasEngine: Boolean,
    initialized: Boolean,
    speechAccepted: Boolean,
    stopCall: (() -> Int)?,
    successResult: Int,
): SpeechStopOutcome = if (!hasEngine || !initialized || !speechAccepted) {
    SpeechStopOutcome.Stopped
} else {
    mapSpeechStopCall(stopCall, successResult)
}

enum class SpeechEngineError {
    InitFailed,
    VoiceUnavailable,
    EngineMismatch,
    SpeakFailed,
    Network,
    Audio,
    Stopped,
    Unknown,
}

data class SpeechRequest(
    val text: String,
    val utteranceId: String,
    val route: SpeechRoute,
    val rate: Float,
    val pitch: Float,
    /** True only for the neutral preview phrase; narrative prose requires a constrained recipient. */
    val allowUnverifiedProvider: Boolean = false,
)

interface ListenSpeechEngine {
    interface Listener {
        fun onInit(result: SpeechEngineInitResult)
        fun onStart(utteranceId: String)
        fun onDone(utteranceId: String)
        fun onError(utteranceId: String, error: SpeechEngineError)
        fun onStop(utteranceId: String?, interrupted: Boolean)
    }

    fun initialize(enginePackage: String, listener: Listener)
    fun speak(request: SpeechRequest)

    /** Stopped only when the platform confirms the queue was cleared; otherwise Uncertain. */
    fun stop(): SpeechStopOutcome
    fun shutdown()
    val activeVoiceName: String?
    val recipientConstraint: ProviderRecipientConstraint
}

interface ListenSpeechEngineFactory {
    fun create(): ListenSpeechEngine
}

/**
 * Android TextToSpeech adapter. The public framework API cannot report which
 * engine actually bound to this instance; getDefaultEngine() reports the user's
 * system default, not the bound service, and the public constructor falls back
 * to the default engine when binding the request fails. This adapter therefore
 * constraints narrative speech to the current system default engine request and
 * allows non-default requests only for the neutral preview phrase.
 */
class AndroidListenSpeechEngine(
    context: Context,
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) : ListenSpeechEngine {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var listener: ListenSpeechEngine.Listener? = null
    private var initialized = false
    private var speechAccepted = false
    private var session = 0
    private var requestedPackage: String? = null
    private var systemDefaultAtInit: String? = null

    override val recipientConstraint: ProviderRecipientConstraint
        get() {
            if (!initialized) return ProviderRecipientConstraint.Unknown
            val systemDefault = runCatching { tts?.getDefaultEngine() }.getOrNull()
            return recipientConstraint(requestedPackage.orEmpty(), systemDefault)
        }

    override val activeVoiceName: String?
        get() = if (!initialized) null else runCatching { tts?.voice?.name }.getOrNull()

    override fun initialize(enginePackage: String, listener: ListenSpeechEngine.Listener) {
        val requested = enginePackage.trim()
        val token = ++session
        this.listener = listener
        requestedPackage = requested.takeIf { it.isNotEmpty() }
        initialized = false
        speechAccepted = false
        systemDefaultAtInit = null
        val previous = tts
        tts = null
        runCatching { previous?.stop() }
        runCatching { previous?.shutdown() }
        if (requested.isEmpty()) {
            mainHandler.post {
                if (token == session) listener.onInit(SpeechEngineInitResult.Failed)
            }
            return
        }
        val created = runCatching {
            TextToSpeech(appContext, { status ->
                mainHandler.post {
                    if (token != session) return@post
                    val current = tts
                    if (status != TextToSpeech.SUCCESS || current == null) {
                        initialized = false
                        systemDefaultAtInit = null
                        listener.onInit(SpeechEngineInitResult.Failed)
                        return@post
                    }
                    systemDefaultAtInit = runCatching { current.getDefaultEngine() }.getOrNull()
                    initialized = true
                    listener.onInit(SpeechEngineInitResult.Ready)
                }
            }, requested)
        }.getOrNull()
        if (created == null) {
            mainHandler.post {
                if (token == session) listener.onInit(SpeechEngineInitResult.Failed)
            }
            return
        }
        tts = created
        created.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId != null) {
                    mainHandler.post {
                        if (token == session) listener.onStart(utteranceId)
                    }
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId != null) {
                    mainHandler.post {
                        if (token == session) listener.onDone(utteranceId)
                    }
                }
            }

            @Deprecated("Deprecated in Android API")
            override fun onError(utteranceId: String?) {
                if (utteranceId != null) {
                    mainHandler.post {
                        if (token == session) listener.onError(utteranceId, SpeechEngineError.Unknown)
                    }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId != null) {
                    mainHandler.post {
                        if (token == session) listener.onError(utteranceId, mapError(errorCode))
                    }
                }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                mainHandler.post {
                    if (token == session) listener.onStop(utteranceId, interrupted)
                }
            }
        })
    }

    override fun speak(request: SpeechRequest) {
        val engine = tts
        if (engine == null ||
            !initialized ||
            isProviderRequestBlocked(
                currentSpeakRejection(request.route.enginePackage),
                request.allowUnverifiedProvider,
            )
        ) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.EngineMismatch) }
            return
        }
        val availability = runCatching {
            engine.isLanguageAvailable(Locale.forLanguageTag(request.route.localeTag))
        }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (availability == TextToSpeech.LANG_MISSING_DATA ||
            availability == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.VoiceUnavailable) }
            return
        }
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val voice = voices.firstOrNull { candidate -> voiceMatches(candidate, request.route) }
        if (voice == null) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.VoiceUnavailable) }
            return
        }
        val setResult = runCatching { engine.setVoice(voice) }.getOrDefault(TextToSpeech.ERROR)
        if (setResult != TextToSpeech.SUCCESS) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.VoiceUnavailable) }
            return
        }
        val selected = runCatching { engine.voice }.getOrNull()
        if (selected == null ||
            !voiceMatches(selected, request.route) ||
            tts !== engine ||
            isProviderRequestBlocked(
                currentSpeakRejection(request.route.enginePackage),
                request.allowUnverifiedProvider,
            )
        ) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.EngineMismatch) }
            return
        }
        val rateResult = runCatching {
            engine.setSpeechRate(request.rate.coerceIn(0.5f, 2.5f))
        }.getOrDefault(TextToSpeech.ERROR)
        val pitchResult = runCatching {
            engine.setPitch(request.pitch.coerceIn(0.5f, 2.0f))
        }.getOrDefault(TextToSpeech.ERROR)
        if (rateResult != TextToSpeech.SUCCESS || pitchResult != TextToSpeech.SUCCESS) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.SpeakFailed) }
            return
        }
        // Re-check the current system default immediately before narrative text is submitted.
        if (tts !== engine ||
            isProviderRequestBlocked(
                currentSpeakRejection(request.route.enginePackage),
                request.allowUnverifiedProvider,
            )
        ) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.EngineMismatch) }
            return
        }
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        val result = runCatching {
            engine.speak(request.text, TextToSpeech.QUEUE_FLUSH, params, request.utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.SpeakFailed) }
        } else {
            speechAccepted = true
        }
    }

    override fun stop(): SpeechStopOutcome {
        val engine = tts
        return resolveSpeechStopOutcome(
            hasEngine = engine != null,
            initialized = initialized,
            speechAccepted = speechAccepted,
            stopCall = { engine?.stop() ?: TextToSpeech.ERROR },
            successResult = TextToSpeech.SUCCESS,
        )
    }

    override fun shutdown() {
        session += 1
        initialized = false
        speechAccepted = false
        requestedPackage = null
        systemDefaultAtInit = null
        val engine = tts
        tts = null
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        listener = null
    }

    private fun currentSpeakRejection(routePackage: String): ProviderSpeakRejection {
        val engine = tts
        val currentDefault = if (initialized && engine != null) {
            runCatching { engine.getDefaultEngine() }.getOrNull()
        } else {
            null
        }
        return providerSpeakRejection(
            initialized = initialized && engine != null,
            requestedPackage = requestedPackage,
            routePackage = routePackage,
            systemDefaultAtInit = systemDefaultAtInit,
            currentSystemDefault = currentDefault,
        )
    }

    private fun voiceMatches(candidate: Voice, route: SpeechRoute): Boolean = runCatching {
        voiceMatchesRoute(
            candidate = SpeechVoiceMatchCandidate(
                name = candidate.name,
                localeTag = candidate.locale?.toLanguageTag(),
                networkRequired = candidate.isNetworkConnectionRequired,
                features = candidate.features,
            ),
            route = route,
            notInstalledFeature = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED,
        )
    }.getOrDefault(false)

    private fun mapError(code: Int): SpeechEngineError = when (code) {
        TextToSpeech.ERROR_NETWORK -> SpeechEngineError.Network
        TextToSpeech.ERROR_NETWORK_TIMEOUT -> SpeechEngineError.Network
        TextToSpeech.ERROR_OUTPUT -> SpeechEngineError.Audio
        TextToSpeech.ERROR_SERVICE -> SpeechEngineError.InitFailed
        TextToSpeech.ERROR_SYNTHESIS -> SpeechEngineError.SpeakFailed
        TextToSpeech.ERROR_INVALID_REQUEST -> SpeechEngineError.EngineMismatch
        TextToSpeech.ERROR_NOT_INSTALLED_YET -> SpeechEngineError.VoiceUnavailable
        else -> SpeechEngineError.Unknown
    }
}

class AndroidListenSpeechEngineFactory(private val context: Context) : ListenSpeechEngineFactory {
    override fun create(): ListenSpeechEngine = AndroidListenSpeechEngine(context)
}


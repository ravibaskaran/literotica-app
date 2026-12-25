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
    fun stop()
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
    private var session = 0
    private var requestedPackage: String? = null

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
                        listener.onInit(SpeechEngineInitResult.Failed)
                        return@post
                    }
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
            requestedPackage != request.route.enginePackage ||
            (!request.allowUnverifiedProvider &&
                !isRecipientConstrainedForNarrative(recipientConstraint))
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
            requestedPackage != request.route.enginePackage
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
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        val result = runCatching {
            engine.speak(request.text, TextToSpeech.QUEUE_FLUSH, params, request.utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.SpeakFailed) }
        }
    }

    override fun stop() {
        runCatching { tts?.stop() }
    }

    override fun shutdown() {
        session += 1
        initialized = false
        requestedPackage = null
        val engine = tts
        tts = null
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        listener = null
    }

    private fun voiceMatches(candidate: Voice, route: SpeechRoute): Boolean = runCatching {
        val localeTag = candidate.locale?.toLanguageTag().orEmpty()
        val features = runCatching { candidate.features }.getOrNull()
        candidate.name == route.voiceName &&
            speechLanguageMatches(localeTag, route.localeTag) &&
            candidate.isNetworkConnectionRequired == route.networkRequired &&
            !voiceMarkedNotInstalled(features, TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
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

internal fun speechLocaleMatches(voiceLocaleTag: String, requestedLocaleTag: String): Boolean {
    val voice = normalizeLocaleTag(voiceLocaleTag)
    val requested = normalizeLocaleTag(requestedLocaleTag)
    if (voice.isEmpty() || requested.isEmpty()) return false
    val voiceLanguage = voice.substringBefore('-')
    val requestedLanguage = requested.substringBefore('-')
    return voiceLanguage == requestedLanguage
}

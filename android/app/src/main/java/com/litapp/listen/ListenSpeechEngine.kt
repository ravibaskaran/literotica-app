package com.litapp.listen

import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

enum class SpeechEngineInitResult { Ready, Failed }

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
}

interface ListenSpeechEngineFactory {
    fun create(): ListenSpeechEngine
}

/**
 * Android TextToSpeech adapter. It deliberately pins the engine package and
 * verifies the returned Voice after setVoice as far as the public framework API
 * allows; if the platform substitutes an engine or voice we fail closed.
 */
class AndroidListenSpeechEngine(
    context: Context,
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) : ListenSpeechEngine {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var listener: ListenSpeechEngine.Listener? = null
    private var initialized = false

    override val activeVoiceName: String?
        get() = runCatching { tts?.voice?.name }.getOrNull()

    override fun initialize(enginePackage: String, listener: ListenSpeechEngine.Listener) {
        this.listener = listener
        initialized = false
        val created = runCatching {
            TextToSpeech(appContext, { status ->
                mainHandler.post {
                    if (status == TextToSpeech.SUCCESS && tts != null) {
                        initialized = true
                        listener.onInit(SpeechEngineInitResult.Ready)
                    } else {
                        listener.onInit(SpeechEngineInitResult.Failed)
                    }
                }
            }, enginePackage)
        }.getOrNull()
        if (created == null) {
            mainHandler.post { listener.onInit(SpeechEngineInitResult.Failed) }
            return
        }
        tts = created
        created.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId != null) mainHandler.post { listener.onStart(utteranceId) }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId != null) mainHandler.post { listener.onDone(utteranceId) }
            }

            @Deprecated("Deprecated in Android API")
            override fun onError(utteranceId: String?) {
                if (utteranceId != null) {
                    mainHandler.post { listener.onError(utteranceId, SpeechEngineError.Unknown) }
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                if (utteranceId != null) {
                    mainHandler.post { listener.onError(utteranceId, mapError(errorCode)) }
                }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                mainHandler.post { listener.onStop(utteranceId, interrupted) }
            }
        })
    }

    override fun speak(request: SpeechRequest) {
        val engine = tts
        if (engine == null || !initialized) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.InitFailed) }
            return
        }
        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val voice = voices.firstOrNull { candidate ->
            runCatching {
                candidate.name == request.route.voiceName &&
                    speechLanguageMatches(candidate.locale.toLanguageTag(), request.route.localeTag)
            }.getOrDefault(false)
        }
        if (voice == null) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.VoiceUnavailable) }
            return
        }
        val networkRequired = runCatching { voice.isNetworkConnectionRequired }.getOrDefault(true)
        if (networkRequired != request.route.networkRequired) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.EngineMismatch) }
            return
        }
        val setResult = runCatching { engine.setVoice(voice) }.getOrDefault(TextToSpeech.ERROR)
        if (setResult != TextToSpeech.SUCCESS) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.VoiceUnavailable) }
            return
        }
        val selected = runCatching { engine.voice }.getOrNull()
        val selectedNetwork = selected?.let { runCatching { it.isNetworkConnectionRequired }.getOrDefault(true) }
        if (selected == null ||
            runCatching { selected.name }.getOrNull() != request.route.voiceName ||
            runCatching { speechLanguageMatches(selected.locale.toLanguageTag(), request.route.localeTag) }.getOrDefault(false) != true ||
            selectedNetwork != request.route.networkRequired
        ) {
            mainHandler.post { listener?.onError(request.utteranceId, SpeechEngineError.EngineMismatch) }
            return
        }
        runCatching {
            engine.setSpeechRate(request.rate.coerceIn(0.5f, 2.5f))
            engine.setPitch(request.pitch.coerceIn(0.5f, 2.0f))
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
        initialized = false
        val engine = tts
        tts = null
        runCatching { engine?.stop() }
        runCatching { engine?.shutdown() }
        listener = null
    }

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

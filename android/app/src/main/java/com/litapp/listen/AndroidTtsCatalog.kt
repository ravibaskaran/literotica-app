package com.litapp.listen

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech

/**
 * Discovers installed Android speech services and their usable voices on
 * demand. Visibility is limited to TTS_SERVICE queries in the manifest; this
 * never enumerates arbitrary packages or installs/changes a system engine.
 */
class AndroidTtsCatalog(
    context: Context,
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
) {
    private val appContext = context.applicationContext

    private data class EngineRow(val packageName: String, val label: String)

    fun discover(
        localeTag: String? = null,
        callback: (List<SpeechEngineInstall>) -> Unit,
    ) {
        val rows = queryEngines()
        if (rows.isEmpty()) {
            callback(emptyList())
            return
        }
        val results = ArrayList<SpeechEngineInstall>(rows.size)
        probeEngine(rows, 0, localeTag, results, callback)
    }

    private fun queryEngines(): List<EngineRow> {
        val pm = appContext.packageManager
        val intent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
        val services = runCatching {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(intent, 0)
        }.getOrNull().orEmpty()
        val seen = LinkedHashMap<String, EngineRow>()
        services.forEach { info ->
            val service = info.serviceInfo ?: return@forEach
            val packageName = service.packageName ?: return@forEach
            if (packageName !in seen) {
                val label = runCatching { service.loadLabel(pm).toString() }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: packageName
                seen[packageName] = EngineRow(packageName, label)
            }
        }
        return seen.values.toList()
    }

    private fun probeEngine(
        rows: List<EngineRow>,
        index: Int,
        localeTag: String?,
        results: MutableList<SpeechEngineInstall>,
        callback: (List<SpeechEngineInstall>) -> Unit,
    ) {
        if (index >= rows.size) {
            callback(results.toList())
            return
        }
        val row = rows[index]
        var finished = false
        var engine: TextToSpeech? = null
        val timeout = Runnable {
            if (!finished) {
                finished = true
                results += SpeechEngineInstall(row.packageName, row.label, SpeechEngineState.InitFailure)
                runCatching { engine?.shutdown() }
                probeEngine(rows, index + 1, localeTag, results, callback)
            }
        }
        mainHandler.postDelayed(timeout, PROBE_TIMEOUT_MS)
        fun finish(install: SpeechEngineInstall) {
            if (finished) return
            finished = true
            mainHandler.removeCallbacks(timeout)
            results += install
            runCatching { engine?.shutdown() }
            probeEngine(rows, index + 1, localeTag, results, callback)
        }
        val created = runCatching {
            TextToSpeech(appContext, { status ->
                mainHandler.post {
                    val activeEngine = engine
                    if (status != TextToSpeech.SUCCESS || activeEngine == null) {
                        finish(SpeechEngineInstall(row.packageName, row.label, SpeechEngineState.InitFailure))
                        return@post
                    }
                    val systemDefault = runCatching { activeEngine.getDefaultEngine() }.getOrNull()
                    val isSystemDefault = systemDefault == row.packageName
                    val voices = runCatching { activeEngine.voices }.getOrNull().orEmpty().mapNotNull { voice ->
                        val name = runCatching { voice.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val locale = runCatching { voice.locale?.toLanguageTag() }.getOrNull()
                            ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                        val features = runCatching { voice.features }.getOrNull()
                        if (voiceMarkedNotInstalled(features, TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)) {
                            return@mapNotNull null
                        }
                        SpeechVoice(
                            enginePackage = row.packageName,
                            engineLabel = row.label,
                            voiceName = name,
                            localeTag = locale,
                            networkRequired = runCatching { voice.isNetworkConnectionRequired }.getOrDefault(true),
                            quality = runCatching { voice.quality }.getOrDefault(0),
                            latency = runCatching { voice.latency }.getOrDefault(0),
                        )
                    }
                    val state = when {
                        voices.isEmpty() -> SpeechEngineState.MissingData
                        localeTag != null && voices.none { speechLanguageMatches(it.localeTag, localeTag) } ->
                            SpeechEngineState.UnsupportedLanguage
                        else -> SpeechEngineState.Ready
                    }
                    finish(
                        SpeechEngineInstall(
                            row.packageName,
                            row.label,
                            state,
                            voices,
                            isSystemDefault = isSystemDefault,
                        ),
                    )
                }
            }, row.packageName)
        }.getOrNull()
        if (created == null) {
            finish(SpeechEngineInstall(row.packageName, row.label, SpeechEngineState.InitFailure))
            return
        }
        engine = created
    }

    private companion object {
        const val PROBE_TIMEOUT_MS = 6_000L
    }
}

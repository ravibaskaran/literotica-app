package com.litapp.listen

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import java.util.Base64

/** Local-only Listen preferences and consent. No narrative text is stored. */
class ListenPreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Consent controls privacy boundaries, so any read error falls back to deny-all consent.
    fun loadConsent(): ListenConsentState = runCatching {
        mergePendingRevocation(
            storedConsent = ListenConsentState(
                approvedEngines = prefs.getStringSet(KEY_APPROVED, emptySet()).orEmpty().toSet(),
                networkApprovedEngines = prefs.getStringSet(KEY_NETWORK, emptySet()).orEmpty().toSet(),
                localOnly = prefs.getBoolean(KEY_LOCAL_ONLY, true),
            ),
            rawMarker = prefs.getString(KEY_PENDING_REVOCATION, null),
        )
    }.getOrElse { ListenConsentState() }

    fun hasPendingRevocation(): Boolean =
        runCatching { prefs.contains(KEY_PENDING_REVOCATION) }.getOrDefault(true)

    // Consent and revocation affect privacy boundaries, so persist synchronously before speech resumes or stops.
    @SuppressLint("ApplySharedPref")
    fun saveConsent(consent: ListenConsentState): Boolean = runCatching {
        val outcome = persistConsentChange(
            previous = loadConsent(),
            next = consent,
            writer = object : ConsentPersistenceWriter {
                override fun writePendingMarker(marker: String): Boolean =
                    prefs.edit().putString(KEY_PENDING_REVOCATION, marker).commit()

                override fun writeConsent(consent: ListenConsentState): Boolean =
                    prefs.edit()
                        .putStringSet(KEY_APPROVED, consent.approvedEngines)
                        .putStringSet(KEY_NETWORK, consent.networkApprovedEngines)
                        .putBoolean(KEY_LOCAL_ONLY, consent.localOnly)
                        .commit()

                override fun clearPendingMarker(): Boolean =
                    if (!prefs.contains(KEY_PENDING_REVOCATION)) {
                        true
                    } else {
                        prefs.edit().remove(KEY_PENDING_REVOCATION).commit()
                    }
            },
        )
        outcome.saved
    }.getOrDefault(false)

    fun loadPreferences(): ListenPreferences {
        val languages = prefs.getStringSet(KEY_LANGUAGES, emptySet()).orEmpty()
        val routes = decodeListenRoutes(languages) { tag ->
            prefs.getString(listenRoutesPreferenceKey(tag), null)
        }
        return ListenPreferences(
            routesByLanguage = routes,
            rate = prefs.getFloat(KEY_RATE, 1.0f).coerceIn(0.5f, 2.5f),
            pitch = prefs.getFloat(KEY_PITCH, 1.0f).coerceIn(0.5f, 2.0f),
            follow = prefs.getBoolean(KEY_FOLLOW, false),
            headphonesOnly = prefs.getBoolean(KEY_HEADPHONES_ONLY, false),
        )
    }

    @SuppressLint("ApplySharedPref")
    fun savePreferences(preferences: ListenPreferences): Boolean =
        runCatching {
            val editor = prefs.edit()
                .putFloat(KEY_RATE, preferences.rate.coerceIn(0.5f, 2.5f))
                .putFloat(KEY_PITCH, preferences.pitch.coerceIn(0.5f, 2.0f))
                .putBoolean(KEY_FOLLOW, preferences.follow)
                .putBoolean(KEY_HEADPHONES_ONLY, preferences.headphonesOnly)
                .putStringSet(KEY_LANGUAGES, preferences.routesByLanguage.keys.toSet())
            preferences.routesByLanguage.forEach { (tag, entries) ->
                editor.putString(listenRoutesPreferenceKey(tag), encodeListenPreferenceEntries(entries))
            }
            editor.commit()
        }.getOrDefault(false)

    private companion object {
        const val PREFS_NAME = "litapp_listen_controls"
        const val KEY_APPROVED = "consent_approved_engines"
        const val KEY_NETWORK = "consent_network_engines"
        const val KEY_LOCAL_ONLY = "consent_local_only"
        const val KEY_PENDING_REVOCATION = "consent_pending_revocation"
        const val KEY_LANGUAGES = "route_languages"
        const val KEY_RATE = "rate"
        const val KEY_PITCH = "pitch"
        const val KEY_FOLLOW = "follow"
        const val KEY_HEADPHONES_ONLY = "headphones_only"
    }
}

internal fun listenRoutesPreferenceKey(tag: String): String = "routes_${encodeListenPreferenceField(tag)}"

// A language key is stored only when its entry list is present. An explicit empty list is encoded
// as an empty string so removed voices stay removed after restart instead of falling back to defaults.
internal fun decodeListenRoutes(
    languages: Set<String>,
    readRaw: (String) -> String?,
): Map<String, List<ListenPreferenceEntry>> {
    val routes = LinkedHashMap<String, List<ListenPreferenceEntry>>()
    languages.forEach { tag ->
        val raw = readRaw(tag) ?: return@forEach
        routes[tag] = decodeListenPreferenceEntries(raw)
    }
    return routes
}

internal fun encodeListenPreferenceEntries(entries: List<ListenPreferenceEntry>): String =
    entries.joinToString("\n") { entry ->
        val route = entry.route
        listOf(
            encodeListenPreferenceField(route.enginePackage),
            encodeListenPreferenceField(route.engineLabel),
            encodeListenPreferenceField(route.voiceName),
            encodeListenPreferenceField(route.localeTag),
            if (route.networkRequired) "1" else "0",
            if (entry.enabled) "1" else "0",
        ).joinToString("|")
    }

internal fun decodeListenPreferenceEntries(raw: String): List<ListenPreferenceEntry> =
    raw.split('\n').mapNotNull { line ->
        val parts = line.split('|')
        if (parts.size != 6) return@mapNotNull null
        val enginePackage = decodeListenPreferenceField(parts[0])
        val engineLabel = decodeListenPreferenceField(parts[1])
        val voiceName = decodeListenPreferenceField(parts[2])
        val localeTag = decodeListenPreferenceField(parts[3])
        if (enginePackage.isBlank() || voiceName.isBlank() || localeTag.isBlank()) return@mapNotNull null
        ListenPreferenceEntry(
            route = SpeechRoute(
                enginePackage = enginePackage,
                engineLabel = engineLabel.ifBlank { enginePackage },
                voiceName = voiceName,
                localeTag = localeTag,
                networkRequired = parts[4] == "1",
            ),
            enabled = parts[5] == "1",
        )
    }

private fun encodeListenPreferenceField(value: String): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

private fun decodeListenPreferenceField(value: String): String =
    runCatching {
        String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
    }.getOrDefault("")

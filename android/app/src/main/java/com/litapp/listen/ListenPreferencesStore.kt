package com.litapp.listen

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import java.util.Base64

/** Local-only Listen preferences and consent. No narrative text is stored. */
class ListenPreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConsent(): ListenConsentState {
        val approved = prefs.getStringSet(KEY_APPROVED, emptySet()).orEmpty().toSet()
        val network = prefs.getStringSet(KEY_NETWORK, emptySet()).orEmpty().toSet()
        val localOnly = prefs.getBoolean(KEY_LOCAL_ONLY, true)
        return ListenConsentState(
            approvedEngines = approved,
            networkApprovedEngines = network,
            localOnly = localOnly,
        )
    }

    // Consent and revocation affect privacy boundaries, so persist synchronously before speech resumes or stops.
    @SuppressLint("ApplySharedPref")
    fun saveConsent(consent: ListenConsentState): Boolean =
        runCatching {
            prefs.edit()
                .putStringSet(KEY_APPROVED, consent.approvedEngines)
                .putStringSet(KEY_NETWORK, consent.networkApprovedEngines)
                .putBoolean(KEY_LOCAL_ONLY, consent.localOnly)
                .commit()
        }.getOrDefault(false)

    fun loadPreferences(): ListenPreferences {
        val languages = prefs.getStringSet(KEY_LANGUAGES, emptySet()).orEmpty()
        val routes = LinkedHashMap<String, List<ListenPreferenceEntry>>()
        languages.forEach { tag ->
            val raw = prefs.getString(routesKey(tag), null) ?: return@forEach
            val entries = decodeEntries(raw)
            if (entries.isNotEmpty()) routes[tag] = entries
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
                editor.putString(routesKey(tag), encodeEntries(entries))
            }
            editor.commit()
        }.getOrDefault(false)

    private fun routesKey(tag: String): String = "routes_${encodeField(tag)}"

    private fun encodeEntries(entries: List<ListenPreferenceEntry>): String =
        entries.joinToString("\n") { entry ->
            val route = entry.route
            listOf(
                encodeField(route.enginePackage),
                encodeField(route.engineLabel),
                encodeField(route.voiceName),
                encodeField(route.localeTag),
                if (route.networkRequired) "1" else "0",
                if (entry.enabled) "1" else "0",
            ).joinToString("|")
        }

    private fun decodeEntries(raw: String): List<ListenPreferenceEntry> =
        raw.split('\n').mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size != 6) return@mapNotNull null
            val enginePackage = decodeField(parts[0])
            val engineLabel = decodeField(parts[1])
            val voiceName = decodeField(parts[2])
            val localeTag = decodeField(parts[3])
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

    private fun encodeField(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decodeField(value: String): String =
        runCatching {
            String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
        }.getOrDefault("")

    private companion object {
        const val PREFS_NAME = "litapp_listen_controls"
        const val KEY_APPROVED = "consent_approved_engines"
        const val KEY_NETWORK = "consent_network_engines"
        const val KEY_LOCAL_ONLY = "consent_local_only"
        const val KEY_LANGUAGES = "route_languages"
        const val KEY_RATE = "rate"
        const val KEY_PITCH = "pitch"
        const val KEY_FOLLOW = "follow"
        const val KEY_HEADPHONES_ONLY = "headphones_only"
    }
}

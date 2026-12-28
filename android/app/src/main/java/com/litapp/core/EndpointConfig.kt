package com.litapp.core

import android.content.Context
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.File

data class EndpointConfig(
    val siteOrigin: HttpUrl,
    val apiV3BaseUrl: HttpUrl,
    val apiV1BaseUrl: HttpUrl,
    val authBaseUrl: HttpUrl,
    val submissionsAppId: String,
    val submissionsApiKey: String,
    val languageId: Int,
) {
    companion object {
        const val OVERRIDE_FILE_NAME = "literotica_endpoints.json"
        private val allowedHosts = setOf("literotica.com", "www.literotica.com", "auth.literotica.com")

        fun default(): EndpointConfig = EndpointConfig(
            siteOrigin = "https://www.literotica.com/".toHttpUrlOrNull()!!,
            apiV3BaseUrl = "https://literotica.com/api/3/".toHttpUrlOrNull()!!,
            apiV1BaseUrl = "https://literotica.com/api/1/".toHttpUrlOrNull()!!,
            authBaseUrl = "https://auth.literotica.com/".toHttpUrlOrNull()!!,
            submissionsAppId = "24b7c3f9d904ebd679299b1ce5506bc305a5ab40",
            submissionsApiKey = "70b3a71911b398a98d3dac695f34cf279c270ea0",
            languageId = 1,
        )

        fun load(context: Context): EndpointConfig {
            val overrideFile = File(context.filesDir, OVERRIDE_FILE_NAME)
            val jsonText = runCatching {
                if (overrideFile.isFile) overrideFile.readText(Charsets.UTF_8)
                else context.assets.open(OVERRIDE_FILE_NAME).bufferedReader().use { it.readText() }
            }.getOrNull() ?: return default()
            return parseOrDefault(jsonText)
        }

        internal fun parseOrDefault(jsonText: String): EndpointConfig {
            val defaults = default()
            return runCatching {
                val json = JSONObject(jsonText)
                EndpointConfig(
                    siteOrigin = pinnedUrl(json.optString("siteOrigin"), defaults.siteOrigin),
                    apiV3BaseUrl = pinnedUrl(json.optString("apiV3BaseUrl"), defaults.apiV3BaseUrl),
                    apiV1BaseUrl = pinnedUrl(json.optString("apiV1BaseUrl"), defaults.apiV1BaseUrl),
                    authBaseUrl = pinnedUrl(json.optString("authBaseUrl"), defaults.authBaseUrl),
                    submissionsAppId = json.optString("submissionsAppId").ifBlank { defaults.submissionsAppId },
                    submissionsApiKey = json.optString("submissionsApiKey").ifBlank { defaults.submissionsApiKey },
                    languageId = json.optInt("languageId", defaults.languageId).coerceAtLeast(1),
                )
            }.getOrElse { defaults }
        }

        internal fun isPinnedOrigin(url: HttpUrl): Boolean =
            url.isHttps &&
                url.port == 443 &&
                url.username.isEmpty() &&
                url.password.isEmpty() &&
                url.host.lowercase() in allowedHosts

        internal fun pinnedUrl(raw: String?, fallback: HttpUrl): HttpUrl {
            val candidate = raw?.takeIf { it.isNotBlank() }?.toHttpUrlOrNull() ?: return fallback
            return if (isPinnedOrigin(candidate)) candidate else fallback
        }
    }
}

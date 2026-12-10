package com.litapp.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal enum class FixtureLinkAction { Share, Browser }

internal class FixtureWorkLink private constructor(val url: String) {
    fun preview(action: FixtureLinkAction) = FixtureLinkPreview(action, url)

    companion object {
        fun fromCanonicalUrl(raw: String): FixtureWorkLink? {
            val parsed = raw.toHttpUrlOrNull() ?: return null
            if (!FixtureUrlPolicy.accepts(parsed) || raw != parsed.toString()) return null
            return FixtureWorkLink(parsed.toString())
        }
    }
}

/** Data only. Never passed to Android's intent dispatcher in the fixture build. */
internal data class FixtureLinkPreview(val action: FixtureLinkAction, val url: String)

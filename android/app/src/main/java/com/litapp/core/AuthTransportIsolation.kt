package com.litapp.core

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

/**
 * Cookie jar scoped to a single login attempt. Never shared between attempts
 * and cleared in login's finally block on every exit path.
 */
internal class AuthAttemptCookieJar : CookieJar {
    private val store = mutableListOf<Cookie>()

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { incoming ->
            store.removeAll {
                it.name == incoming.name &&
                    it.domain == incoming.domain &&
                    it.path == incoming.path
            }
            store.add(incoming)
        }
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        store.removeAll { it.expiresAt < now }
        return store.filter { it.matches(url) }
    }

    @Synchronized
    fun clear() = store.clear()

    @Synchronized
    fun isEmpty(): Boolean = store.isEmpty()

    /** Seeds permitted in-memory Cloudflare clearance so the isolated jar sends it with login/check. */
    @Synchronized
    fun seedClearance(url: HttpUrl, cookies: Map<String, String>, nowMillis: Long = System.currentTimeMillis()) {
        cookies.forEach { (name, value) ->
            if (!isClearanceCookieName(name) || value.isBlank()) return@forEach
            store.removeAll { it.name == name && it.domain == url.host && it.path == "/" }
            store.add(
                Cookie.Builder()
                    .name(name)
                    .value(value)
                    .hostOnlyDomain(url.host)
                    .path("/")
                    .expiresAt(nowMillis + CLEARANCE_SEED_TTL_MS)
                    .build(),
            )
        }
    }

    private companion object {
        const val CLEARANCE_SEED_TTL_MS = 60L * 60L * 1000L
    }
}

/**
 * Minimal flat-JSON claim reader used by JWT parsing so it works deterministically in
 * host unit tests without Android's stubbed org.json implementation. Only top-level
 * scalar values are needed for sub/exp/username/name; nested values are skipped.
 */
internal object JwtClaimParser {
    fun parseFlatObject(payload: String): Map<String, Any?>? {
        val parser = Parser(payload)
        return parser.parse()
    }

    private class Parser(private val text: String) {
        private var index = 0

        fun parse(): Map<String, Any?>? {
            skipWhitespace()
            if (!consume('{')) return null
            val out = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (consume('}')) {
                skipWhitespace()
                return if (index == text.length) out else null
            }
            while (true) {
                skipWhitespace()
                val key = readString() ?: return null
                skipWhitespace()
                if (!consume(':')) return null
                skipWhitespace()
                val value = readValue()
                if (value === INVALID) return null
                out[key] = if (value === JSON_NULL) null else value
                skipWhitespace()
                if (consume(',')) continue
                if (consume('}')) {
                    skipWhitespace()
                    return if (index == text.length) out else null
                }
                return null
            }
        }

        private fun readValue(): Any {
            if (index >= text.length) return INVALID
            return when (text[index]) {
                '"' -> readString() ?: INVALID
                '{', '[' -> skipComposite() ?: INVALID
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", JSON_NULL)
                '-', in '0'..'9' -> readNumber()
                else -> INVALID
            }
        }

        private fun readLiteral(word: String, value: Any): Any {
            if (!text.startsWith(word, index)) return INVALID
            index += word.length
            return value
        }

        private fun readNumber(): Any {
            val start = index
            if (text[index] == '-') index += 1
            while (index < text.length && text[index] in '0'..'9') index += 1
            var isDecimal = false
            if (index < text.length && text[index] == '.') {
                isDecimal = true
                index += 1
                while (index < text.length && text[index] in '0'..'9') index += 1
            }
            if (index < text.length && (text[index] == 'e' || text[index] == 'E')) {
                isDecimal = true
                index += 1
                if (index < text.length && (text[index] == '+' || text[index] == '-')) index += 1
                while (index < text.length && text[index] in '0'..'9') index += 1
            }
            val raw = text.substring(start, index)
            if (raw == "-" || raw.endsWith(".") || raw.endsWith("e") || raw.endsWith("E")) return INVALID
            return if (isDecimal) raw.toDoubleOrNull() ?: INVALID else raw.toLongOrNull() ?: raw.toDoubleOrNull() ?: INVALID
        }

        private fun readString(): String? {
            if (index >= text.length || text[index] != '"') return null
            index += 1
            val sb = StringBuilder()
            while (index < text.length) {
                val c = text[index++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (index >= text.length) return null
                        when (val escaped = text[index++]) {
                            '"', '\\', '/' -> sb.append(escaped)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (index + 4 > text.length) return null
                                val hex = text.substring(index, index + 4)
                                val code = hex.toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                index += 4
                            }
                            else -> return null
                        }
                    }
                    else -> {
                        if (c.code < 0x20) return null
                        sb.append(c)
                    }
                }
            }
            return null
        }

        private fun skipComposite(): Any? {
            val opening = text[index]
            val closing = if (opening == '{') '}' else ']'
            index += 1
            var depth = 1
            while (index < text.length) {
                when (val c = text[index++]) {
                    '"' -> if (!skipString()) return null
                    opening -> depth += 1
                    closing -> {
                        depth -= 1
                        if (depth == 0) return SKIPPED
                    }
                    else -> Unit
                }
            }
            return null
        }

        private fun skipString(): Boolean {
            if (text[index - 1] != '"') return false
            while (index < text.length) {
                val c = text[index++]
                when (c) {
                    '"' -> return true
                    '\\' -> if (index >= text.length) return false else index += 1
                    else -> Unit
                }
            }
            return false
        }

        private fun skipWhitespace() {
            while (index < text.length && text[index] in " \t\r\n") index += 1
        }

        private fun consume(expected: Char): Boolean {
            if (index < text.length && text[index] == expected) {
                index += 1
                return true
            }
            return false
        }
    }

    private val INVALID = Any()
    private val SKIPPED = Any()
    private val JSON_NULL = Any()
}

/**
 * One in-flight login attempt: its own cookie jar and HTTP client, dropped on close.
 */
internal class AuthAttempt internal constructor(
    val cookies: AuthAttemptCookieJar,
    internal val client: OkHttpClient,
) : AutoCloseable {
    override fun close() = cookies.clear()
}

/**
 * Transport chosen for logout. Logout uses the public client only and never
 * clears an in-flight auth attempt's cookies.
 */
internal data class LogoutTransportPlan(
    val client: OkHttpClient,
    val cookiesToClearAfter: AuthAttemptCookieJar?,
)

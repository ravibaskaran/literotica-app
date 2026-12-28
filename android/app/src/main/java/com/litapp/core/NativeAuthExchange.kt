package com.litapp.core

import okhttp3.Cookie
import okhttp3.HttpUrl
import java.security.MessageDigest
import java.util.Base64

/**
 * H-02 v2 pure validation and proof types for the fresh native sign-in exchange.
 * The proof is deliberately not serializable and can only be produced by an
 * attempt token created for one explicit sign-in; raw token text cannot mint it.
 */
internal const val DEFAULT_AUTH_ORIGIN = "https://auth.literotica.com"
internal const val MAX_AUTH_RESPONSE_BYTES = 64 * 1024
internal const val MAX_MEMBER_READ_BODY_BYTES = 4 * 1024 * 1024

internal fun authOriginOf(url: HttpUrl): String {
    val defaultPort = if (url.isHttps) 443 else 80
    val portSuffix = if (url.port == defaultPort) "" else ":${url.port}"
    return "${url.scheme}://${url.host}$portSuffix"
}

internal class FreshAuthAttemptToken internal constructor(
    internal val attemptId: Long,
    internal val generation: Long,
    internal val expectedOrigin: String,
    internal val credentialDigest: String,
) {
    override fun toString(): String = "FreshAuthAttemptToken(redacted)"
}

internal class FreshIssuanceProof internal constructor(
    internal val attempt: FreshAuthAttemptToken,
    internal val origin: String,
    internal val expectedGeneration: Long,
    internal val credentialDigest: String,
    internal val sessionDigest: String,
) {
    override fun toString(): String = "FreshIssuanceProof(redacted)"
}

internal fun newFreshAuthAttemptToken(
    attemptId: Long,
    generation: Long,
    expectedOrigin: String,
    username: String,
    password: String,
): FreshAuthAttemptToken = FreshAuthAttemptToken(
    attemptId = attemptId,
    generation = generation,
    expectedOrigin = expectedOrigin,
    credentialDigest = credentialBindingDigest(username, password),
)

internal fun FreshAuthAttemptToken.issueFreshProof(
    session: MemberSession,
    origin: String,
    username: String,
    password: String,
): FreshIssuanceProof = FreshIssuanceProof(
    attempt = this,
    origin = origin,
    expectedGeneration = generation,
    credentialDigest = credentialBindingDigest(username, password),
    sessionDigest = sessionBindingDigest(session.userId, session.jwt),
)

private fun digest(value: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

internal fun credentialBindingDigest(username: String, password: String): String =
    digest("$username\u0000$password")

internal fun sessionBindingDigest(userId: Long, jwt: String): String =
    digest("$userId\u0000$jwt")

internal fun areLoginCredentialsWellFormed(username: String, password: String): Boolean {
    if (username.isEmpty() || username.length > 200 || username.any { it.isISOControl() }) return false
    val user = username.trim()
    if (user.isEmpty() || user.length > 200 || user.any { it.isISOControl() }) return false
    if (password.isEmpty() || password.length > 1024) return false
    if (password.any { it == '\u0000' || it == '\r' || it == '\n' }) return false
    return true
}

/** New sealed transport result so a raw LiveResult<MemberSession> cannot carry fresh authority. */
internal sealed interface FreshAuthTransportResult {
    data class Issued(
        val session: MemberSession,
        val proof: FreshIssuanceProof,
    ) : FreshAuthTransportResult

    data class ChallengeRequired(val verifyUrl: String, val message: String) : FreshAuthTransportResult
    data class Rejected(val message: String) : FreshAuthTransportResult
    data class Failure(val message: String) : FreshAuthTransportResult
    data class Offline(val message: String) : FreshAuthTransportResult
    data class RateLimited(val message: String) : FreshAuthTransportResult
    data class Unavailable(val message: String) : FreshAuthTransportResult
}

internal enum class MemberReadIssue {
    GuestFallback,
    UnexpectedShape,
    InvalidToken,
}

/** Distinct outcomes of the session-dependent Current Activity acceptance read. */
internal sealed interface MemberReadAcceptance {
    data class Accepted(val rawCount: Int) : MemberReadAcceptance
    data class Rejected(val issue: MemberReadIssue, val message: String) : MemberReadAcceptance
    data class Challenge(val verifyUrl: String, val message: String) : MemberReadAcceptance
    data class Unauthorized(val message: String) : MemberReadAcceptance
    data class Offline(val message: String) : MemberReadAcceptance
    data class RateLimited(val message: String) : MemberReadAcceptance
    data class Unavailable(val message: String) : MemberReadAcceptance
}

internal enum class LoginBodyCheck {
    Accepted,
    Empty,
    Oversized,
    ChallengePage,
    HtmlPage,
    MalformedJson,
    ErrorResponse,
}

internal fun validateLoginResponseBody(
    raw: String?,
    maxBytes: Int = MAX_AUTH_RESPONSE_BYTES,
): LoginBodyCheck {
    if (raw == null) return LoginBodyCheck.Empty
    if (raw.toByteArray(Charsets.UTF_8).size > maxBytes) return LoginBodyCheck.Oversized
    val text = raw.trim()
    if (text.isEmpty()) return LoginBodyCheck.Empty
    if (looksLikeChallengeBody(text)) return LoginBodyCheck.ChallengePage
    if (looksLikeHtmlBody(text)) return LoginBodyCheck.HtmlPage
    val startsJson = text.startsWith("{") || text.startsWith("[")
    if (startsJson) {
        val parsed = when (val result = parseStrictJson(text)) {
            is JsonParseResult.Parsed -> result.value
            JsonParseResult.Invalid -> return LoginBodyCheck.MalformedJson
        }
        if (parsed is Map<*, *>) {
            if (hasDetectableJsonError(parsed)) return LoginBodyCheck.ErrorResponse
            return LoginBodyCheck.Accepted
        }
        if (parsed is List<*>) return LoginBodyCheck.Accepted
        return LoginBodyCheck.MalformedJson
    }
    val normalized = text.lowercase()
    if (normalized == "false" || normalized == "error" || normalized == "failed" || normalized == "invalid") {
        return LoginBodyCheck.ErrorResponse
    }
    return LoginBodyCheck.Accepted
}

internal enum class AuthCookieContext {
    SessionCookiePresent,
    ClearanceOnly,
    Empty,
}

internal fun classifyAuthCookieContext(
    cookies: List<Cookie>,
    authUrl: HttpUrl,
    nowMillis: Long = System.currentTimeMillis(),
): AuthCookieContext {
    val matching = cookies.filter { it.matches(authUrl) && it.expiresAt > nowMillis }
    if (matching.isEmpty()) return AuthCookieContext.Empty
    return if (matching.any { !isClearanceCookieName(it.name) }) {
        AuthCookieContext.SessionCookiePresent
    } else {
        AuthCookieContext.ClearanceOnly
    }
}

internal fun isClearanceCookieName(name: String): Boolean {
    val lower = name.trim().lowercase()
    return lower == "cf_clearance" ||
        lower == "__cf_bm" ||
        lower == "__cfduid" ||
        lower.startsWith("cf_chl_")
}

internal enum class ActivityWallRejection {
    GuestFallback,
    UnexpectedShape,
    ChallengePage,
    HtmlPage,
    MalformedJson,
    ErrorResponse,
    Oversized,
}

internal sealed interface ActivityWallBodyResult {
    data class Valid(val dataCount: Int) : ActivityWallBodyResult
    data class Rejected(val reason: ActivityWallRejection) : ActivityWallBodyResult
}

internal fun validateActivityWallBody(
    raw: String?,
    maxBytes: Int = MAX_MEMBER_READ_BODY_BYTES,
): ActivityWallBodyResult {
    if (raw == null) return ActivityWallBodyResult.Rejected(ActivityWallRejection.UnexpectedShape)
    if (raw.toByteArray(Charsets.UTF_8).size > maxBytes) {
        return ActivityWallBodyResult.Rejected(ActivityWallRejection.Oversized)
    }
    val text = raw.trim()
    if (text.isEmpty()) return ActivityWallBodyResult.Rejected(ActivityWallRejection.UnexpectedShape)
    if (looksLikeChallengeBody(text)) {
        return ActivityWallBodyResult.Rejected(ActivityWallRejection.ChallengePage)
    }
    if (looksLikeHtmlBody(text)) return ActivityWallBodyResult.Rejected(ActivityWallRejection.HtmlPage)
    val parsed = when (val result = parseStrictJson(text)) {
        is JsonParseResult.Parsed -> result.value
        JsonParseResult.Invalid -> return ActivityWallBodyResult.Rejected(
            if (text.startsWith("{") || text.startsWith("[")) {
                ActivityWallRejection.MalformedJson
            } else {
                ActivityWallRejection.UnexpectedShape
            },
        )
    }
    val obj = parsed as? Map<*, *> ?: return ActivityWallBodyResult.Rejected(ActivityWallRejection.UnexpectedShape)
    if (hasDetectableJsonError(obj)) {
        return ActivityWallBodyResult.Rejected(
            if (looksLikeGuestFallback(obj)) {
                ActivityWallRejection.GuestFallback
            } else {
                ActivityWallRejection.ErrorResponse
            },
        )
    }
    val data = obj["data"]
    val count = obj["new_activity_count"]
    if (data !is List<*> || !isNonNegativeIntegral(count)) {
        return ActivityWallBodyResult.Rejected(ActivityWallRejection.UnexpectedShape)
    }
    if (data.any { it !is Map<*, *> }) {
        return ActivityWallBodyResult.Rejected(ActivityWallRejection.UnexpectedShape)
    }
    return ActivityWallBodyResult.Valid(data.size)
}

internal fun parseStrictJwtResponse(raw: String?, nowEpochSeconds: Long): MemberSession? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    if (looksLikeChallengeBody(trimmed) || looksLikeHtmlBody(trimmed)) return null
    val token = if (trimmed.length >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
        trimmed.substring(1, trimmed.length - 1).trim()
    } else {
        trimmed
    }
    if (token.any { it.isWhitespace() }) return null
    return LiteroticaApiClient.parseJwtSession(token, nowEpochSeconds)
}

internal fun isStrictJwtTokenFormat(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed != raw) return false
    val parts = trimmed.split('.')
    if (parts.size != 3 || parts.any { it.isEmpty() }) return false
    return parts.all { part -> part.all(::isBase64UrlChar) }
}

private fun isBase64UrlChar(c: Char): Boolean =
    c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '_'

private fun looksLikeChallengeBody(text: String): Boolean =
    text.contains("cf-browser-verification", ignoreCase = true) ||
        text.contains("challenge-platform", ignoreCase = true) ||
        text.contains("Just a moment", ignoreCase = true) ||
        text.contains("__cf_chl_", ignoreCase = true)

private fun looksLikeHtmlBody(text: String): Boolean {
    val lower = text.lowercase()
    return lower.startsWith("<") ||
        lower.contains("<html") ||
        lower.contains("<!doctype") ||
        lower.contains("<body") ||
        lower.contains("<script") ||
        lower.contains("</html>")
}

private fun isNonNegativeIntegral(value: Any?): Boolean = when (value) {
    is Long -> value >= 0L
    is Int -> value >= 0
    is Double -> value.isFinite() && value >= 0.0 && value == Math.floor(value)
    else -> false
}

private fun hasDetectableJsonError(obj: Map<*, *>): Boolean {
    fun isFalse(value: Any?): Boolean = value == false || value == "false" || value == 0L || value == 0
    listOf("success", "ok", "authenticated", "logged_in").forEach { key ->
        if (obj.containsKey(key) && isFalse(obj[key])) return true
    }
    val error = obj["error"]
    if (error != null && error != false && error != 0L && error != 0 && error.toString().isNotBlank()) return true
    val errors = obj["errors"]
    if (errors is List<*> && errors.isNotEmpty()) return true
    val status = obj["status"]
    if (status is String && status.trim().lowercase() in setOf("error", "failed", "failure", "unauthorized", "forbidden")) {
        return true
    }
    return false
}

private fun looksLikeGuestFallback(obj: Map<*, *>): Boolean {
    if (obj["guest"] == true) return true
    if (obj["authenticated"] == false || obj["logged_in"] == false) return true
    val status = obj["status"]
    if (status == 401L || status == 401 || status == "401") return true
    val text = listOf("error", "message", "detail", "reason", "status")
        .mapNotNull { obj[it] }
        .filterIsInstance<String>()
        .joinToString(" ")
        .lowercase()
    return text.contains("guest") ||
        text.contains("login") ||
        text.contains("log in") ||
        text.contains("sign in") ||
        text.contains("sign-in") ||
        text.contains("unauthorized") ||
        text.contains("authentication") ||
        text.contains("session")
}

internal sealed interface JsonParseResult {
    data class Parsed(val value: Any?) : JsonParseResult
    data object Invalid : JsonParseResult
}

internal fun parseStrictJson(text: String): JsonParseResult = try {
    JsonParseResult.Parsed(StrictJsonReader(text).readRoot())
} catch (_: JsonSyntaxException) {
    JsonParseResult.Invalid
} catch (_: NumberFormatException) {
    JsonParseResult.Invalid
}

private class JsonSyntaxException : RuntimeException()

private class StrictJsonReader(private val text: String) {
    private var index = 0

    fun readRoot(): Any? {
        skipWhitespace()
        val value = readValue(0)
        skipWhitespace()
        if (index != text.length) throw JsonSyntaxException()
        return value
    }

    private fun readValue(depth: Int): Any? {
        if (depth > MAX_JSON_DEPTH || index >= text.length) throw JsonSyntaxException()
        return when (val c = text[index]) {
            '{' -> readObject(depth)
            '[' -> readArray(depth)
            '"' -> readString()
            't' -> readLiteral("true", true)
            'f' -> readLiteral("false", false)
            'n' -> readLiteral("null", null)
            '-', in '0'..'9' -> readNumber()
            else -> throw JsonSyntaxException()
        }
    }

    private fun readObject(depth: Int): Map<String, Any?> {
        expect('{')
        skipWhitespace()
        val out = LinkedHashMap<String, Any?>()
        if (consume('}')) return out
        while (true) {
            skipWhitespace()
            if (index >= text.length || text[index] != '"') throw JsonSyntaxException()
            val key = readString()
            skipWhitespace()
            expect(':')
            skipWhitespace()
            out[key] = readValue(depth + 1)
            skipWhitespace()
            if (consume(',')) continue
            if (consume('}')) return out
            throw JsonSyntaxException()
        }
    }

    private fun readArray(depth: Int): List<Any?> {
        expect('[')
        skipWhitespace()
        val out = ArrayList<Any?>()
        if (consume(']')) return out
        while (true) {
            skipWhitespace()
            out += readValue(depth + 1)
            skipWhitespace()
            if (consume(',')) continue
            if (consume(']')) return out
            throw JsonSyntaxException()
        }
    }

    private fun readLiteral(word: String, value: Any?): Any? {
        if (!text.startsWith(word, index)) throw JsonSyntaxException()
        index += word.length
        return value
    }

    private fun readNumber(): Number {
        val start = index
        if (text[index] == '-') index++
        if (index >= text.length) throw JsonSyntaxException()
        when (text[index]) {
            '0' -> index++
            in '1'..'9' -> while (index < text.length && text[index] in '0'..'9') index++
            else -> throw JsonSyntaxException()
        }
        var decimal = false
        if (index < text.length && text[index] == '.') {
            decimal = true
            index++
            if (index >= text.length || text[index] !in '0'..'9') throw JsonSyntaxException()
            while (index < text.length && text[index] in '0'..'9') index++
        }
        if (index < text.length && (text[index] == 'e' || text[index] == 'E')) {
            decimal = true
            index++
            if (index < text.length && (text[index] == '+' || text[index] == '-')) index++
            if (index >= text.length || text[index] !in '0'..'9') throw JsonSyntaxException()
            while (index < text.length && text[index] in '0'..'9') index++
        }
        val raw = text.substring(start, index)
        return if (decimal) {
            raw.toDoubleOrNull() ?: throw JsonSyntaxException()
        } else {
            raw.toLongOrNull() ?: raw.toDoubleOrNull() ?: throw JsonSyntaxException()
        }
    }

    private fun readString(): String {
        expect('"')
        val sb = StringBuilder()
        while (index < text.length) {
            val c = text[index++]
            when (c) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (index >= text.length) throw JsonSyntaxException()
                    when (val escaped = text[index++]) {
                        '"', '\\', '/' -> sb.append(escaped)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (index + 4 > text.length) throw JsonSyntaxException()
                            val code = text.substring(index, index + 4).toIntOrNull(16)
                                ?: throw JsonSyntaxException()
                            sb.append(code.toChar())
                            index += 4
                        }
                        else -> throw JsonSyntaxException()
                    }
                }
                else -> {
                    if (c.code < 0x20) throw JsonSyntaxException()
                    sb.append(c)
                }
            }
        }
        throw JsonSyntaxException()
    }

    private fun skipWhitespace() {
        while (index < text.length && text[index] in " \t\r\n") index++
    }

    private fun expect(expected: Char) {
        if (index >= text.length || text[index] != expected) throw JsonSyntaxException()
        index++
    }

    private fun consume(expected: Char): Boolean {
        if (index < text.length && text[index] == expected) {
            index++
            return true
        }
        return false
    }

    private companion object {
        const val MAX_JSON_DEPTH = 32
    }
}

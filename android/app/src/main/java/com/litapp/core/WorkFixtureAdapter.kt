package com.litapp.core

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONException
import org.json.JSONObject

/** A source paragraph split into a reader-sized block by the Rust fixture parser. */
internal data class WorkFixtureBlock(
    val ordinal: Long,
    val paragraphIndex: Long,
    val text: String,
    /** Hash of the normalized source paragraph, shared by its split blocks. */
    val textHash: String,
)

internal data class WorkFixture(
    val identity: String,
    val coverKey: String,
    val canonicalUrl: HttpUrl,
    val title: String,
    val blocks: List<WorkFixtureBlock>,
    val next: HttpUrl?,
)

internal sealed interface WorkFixtureResult {
    data class Parsed(val work: WorkFixture, val generation: Long) : WorkFixtureResult
    data class Failed(val error: CoreError) : WorkFixtureResult
}

/**
 * URL checks shared by the JNI adapter and host tests. This adapter is for static
 * synthetic fixtures only, and never makes a request itself.
 */
internal object FixtureUrlPolicy {
    private val origin = "https://fixture.invalid/".toHttpUrl()

    fun accepts(url: HttpUrl): Boolean = url.scheme == "https" && url.host == origin.host &&
        url.port == 443 && url.username.isEmpty() && url.password.isEmpty() &&
        url.query == null && url.fragment == null &&
        url.encodedPath.removePrefix("/").isNotEmpty() &&
        url.encodedPath.split('/').none { it == "." || it == ".." } &&
        url.encodedPath.none { it.isWhitespace() || it.isISOControl() || it == '\\' }

    /** Canonical work identity is pinned to this exact post-redirect response URL. */
    fun canonicalUrl(finalUrl: HttpUrl, value: String): HttpUrl? {
        if (!accepts(finalUrl)) return null
        val resolved = finalUrl.resolve(value) ?: return null
        return resolved.takeIf { accepts(it) && it == finalUrl }
    }

    /** Resolve only safe relative continuations, never an absolute or authority URL. */
    fun resolveNext(finalUrl: HttpUrl, reference: String): HttpUrl? {
        if (!accepts(finalUrl) || reference.isEmpty() ||
            reference.any { it.isWhitespace() || it.isISOControl() || it == '\\' || it == '#' || it == '@' } ||
            reference.startsWith('/') || reference.startsWith('\\') || reference.contains("://") || reference.contains('?') ||
            reference.split('/', '?').any { it == "." || it == ".." }
        ) return null
        val resolved = finalUrl.resolve(reference) ?: return null
        return resolved.takeIf(::accepts)
    }
}

/** Validates the typed projection after parsing JSON, without Android JSON dependencies. */
internal object WorkFixtureProjection {
    fun create(
        policy: FixtureUrlPolicy,
        finalUrl: HttpUrl,
        identity: String,
        coverKey: String,
        canonicalUrl: String,
        title: String,
        blocks: List<WorkFixtureBlock>,
        next: String?,
    ): WorkFixture? {
        if (!policy.accepts(finalUrl) || identity.isBlank() || coverKey.isBlank() || title.isBlank()) return null
        val safeCanonical = policy.canonicalUrl(finalUrl, canonicalUrl) ?: return null
        if (blocks.isEmpty()) return null
        if (blocks.withIndex().any { (index, block) ->
                block.ordinal != index.toLong() || block.paragraphIndex < 0 || block.text.isBlank() ||
                    !block.textHash.matches(Regex("[0-9a-f]{64}"))
            }) return null
        val safeNext = next?.let { policy.resolveNext(finalUrl, it) ?: return null }
        return WorkFixture(identity, coverKey, safeCanonical, title, blocks.toList(), safeNext)
    }
}

/** Calls the existing native JSON dispatcher with only a validated fixture response URL. */
internal class WorkFixtureAdapter {
    fun parse(record: ResponseRecord): WorkFixtureResult {
        if (!FixtureUrlPolicy.accepts(record.finalUrl)) return WorkFixtureResult.Failed(CoreError.UnsupportedMarkup)
        if (record.status !in 200..299 || record.generation < 0) {
            return WorkFixtureResult.Failed(CoreError.UnsupportedMarkup)
        }

        return try {
            if (record.bytes.size !in 1..NativeTransport.byteLimit()) {
                return WorkFixtureResult.Failed(CoreError.UnsupportedMarkup)
            }
            val request = JSONObject()
                .put("method", "parse_work_fixture")
                .put("response", NativeTransport.encode(record))
            readReply(record, JSONObject(Native.call(request.toString())))
        } catch (_: JSONException) {
            WorkFixtureResult.Failed(CoreError.UnsupportedMarkup)
        } catch (_: IllegalArgumentException) {
            WorkFixtureResult.Failed(CoreError.UnsupportedMarkup)
        }
    }

    private fun readReply(record: ResponseRecord, reply: JSONObject): WorkFixtureResult {
        if (reply.has("coreError")) {
            val error = runCatching { CoreError.valueOf(reply.getString("coreError")) }
                .getOrElse { return WorkFixtureResult.Failed(CoreError.UnsupportedMarkup) }
            return WorkFixtureResult.Failed(error)
        }
        return try {
            val generation = reply.getLong("generation")
            if (generation != record.generation) return WorkFixtureResult.Failed(CoreError.StaleGeneration)
            val work = reply.getJSONObject("work")
            val blocksJson = work.getJSONArray("blocks")
            val blocks = (0 until blocksJson.length()).map { index ->
                val block = blocksJson.getJSONObject(index)
                WorkFixtureBlock(
                    ordinal = block.getLong("ordinal"),
                    paragraphIndex = block.getLong("paragraphIndex"),
                    text = block.getString("text"),
                    textHash = block.getString("textHash"),
                )
            }
            val next = if (work.isNull("next")) null else work.getString("next")
            val projected = WorkFixtureProjection.create(
                policy = FixtureUrlPolicy,
                finalUrl = record.finalUrl,
                identity = work.getString("identity"),
                coverKey = work.getString("coverKey"),
                canonicalUrl = work.getString("canonicalUrl"),
                title = work.getString("title"),
                blocks = blocks,
                next = next,
            ) ?: return WorkFixtureResult.Failed(CoreError.UnsupportedMarkup)
            WorkFixtureResult.Parsed(projected, generation)
        } catch (_: JSONException) {
            WorkFixtureResult.Failed(CoreError.UnsupportedMarkup)
        } catch (_: IllegalArgumentException) {
            WorkFixtureResult.Failed(CoreError.UnsupportedMarkup)
        }
    }
}

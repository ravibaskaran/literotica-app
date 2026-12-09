package com.litapp.core

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import okhttp3.HttpUrl
import org.json.JSONArray
import org.json.JSONObject

internal sealed interface FixtureParse {
    data class Parsed(val identity: String, val generation: Long, val next: HttpUrl?) : FixtureParse
    data class Failed(val error: CoreError) : FixtureParse
}

internal sealed interface DownloadResult<out T> {
    data class Ok<T>(val value: T) : DownloadResult<T>
    data class Failed(val error: CoreError) : DownloadResult<Nothing>
}

/** One synthetic download, not a production job or account session. */
internal class NativeDownload(private val database: File, val id: String, val generation: Long) {
    fun begin(sourceRevision: Long, partCount: Int): DownloadResult<Unit> = result(call("begin_download") {
        put("download", JSONObject().put("downloadId", id).put("generation", generation)
            .put("sourceRevision", sourceRevision).put("partCount", partCount))
    }) { Unit }

    fun parse(record: ResponseRecord): FixtureParse {
        if (record.generation != generation) return FixtureParse.Failed(CoreError.StaleGeneration)
        return NativeTransport.readReply(record, call("parse_download_response") {
            put("response", NativeTransport.encode(record))
        })
    }

    fun stage(record: ResponseRecord, partIndex: Int): DownloadResult<Unit> {
        if (record.generation != generation) return DownloadResult.Failed(CoreError.StaleGeneration)
        if (record.bytes.size !in 1..NativeTransport.byteLimit()) {
            return DownloadResult.Failed(CoreError.UnsupportedMarkup)
        }
        val parent = database.absoluteFile.parentFile ?: return DownloadResult.Failed(CoreError.StorageFailure)
        return try {
            val root = parent.toPath().toRealPath().resolve("staging")
            Files.createDirectories(root)
            if (root.toRealPath() != root) return DownloadResult.Failed(CoreError.StorageFailure)
            val file = Files.createTempFile(root, "part-", ".json")
            try {
                Files.write(file, record.bytes)
                val hash = MessageDigest.getInstance("SHA-256").digest(record.bytes)
                    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                result(call("stage_part") {
                    put("part", JSONObject().put("path", file.fileName.toString()).put("length", record.bytes.size)
                        .put("sha256", hash).put("generation", generation).put("downloadId", id)
                        .put("partIndex", partIndex))
                }) { Unit }
            } finally {
                Files.deleteIfExists(file)
            }
        } catch (_: IOException) {
            DownloadResult.Failed(CoreError.StorageFailure)
        }
    }

    fun publish(): DownloadResult<Long> = result(call("publish_download")) { it.getLong("revisionId") }

    private fun call(method: String, extra: JSONObject.() -> Unit = {}) = JSONObject(Native.call(
        JSONObject().put("method", method).put("dbPath", database.absolutePath).put("downloadId", id)
            .put("generation", generation).apply(extra).toString(),
    ))

    private fun <T> result(reply: JSONObject, value: (JSONObject) -> T): DownloadResult<T> = when {
        reply.has("coreError") -> DownloadResult.Failed(CoreError.valueOf(reply.getString("coreError")))
        reply.has("error") -> DownloadResult.Failed(CoreError.StorageFailure)
        else -> DownloadResult.Ok(value(reply))
    }
}

internal object NativeTransport {
    fun byteLimit(): Int = call("response_byte_limit").getInt("byteLimit")

    fun parse(record: ResponseRecord): FixtureParse = readReply(record, call("parse_fixture_response", encode(record)))

    fun encode(record: ResponseRecord): JSONObject {
        val bytes = JSONArray()
        record.bytes.forEach { bytes.put(it.toInt() and 0xff) }
        return JSONObject().put("bytes", bytes).put("finalUrl", record.finalUrl.toString())
            .put("status", record.status).put("contentType", record.contentType)
            .put("charset", record.charset).put("generation", record.generation)
    }

    fun readReply(record: ResponseRecord, reply: JSONObject): FixtureParse {
        if (reply.has("coreError")) return FixtureParse.Failed(CoreError.valueOf(reply.getString("coreError")))
        if (!reply.has("part")) return FixtureParse.Failed(CoreError.StorageFailure)
        val part = reply.getJSONObject("part")
        val next = if (part.isNull("next")) null else {
            record.finalUrl.resolve(part.getString("next")) ?: return FixtureParse.Failed(CoreError.UnsupportedMarkup)
        }
        return FixtureParse.Parsed(reply.getString("identity"), reply.getLong("generation"), next)
    }

    private fun call(method: String, response: JSONObject? = null): JSONObject = JSONObject(Native.call(
        JSONObject().put("method", method).put("response", response).toString(),
    ))
}

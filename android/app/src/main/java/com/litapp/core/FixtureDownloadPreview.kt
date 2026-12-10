package com.litapp.core

import java.io.File
import java.security.MessageDigest
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject

/** Runs only bundled, invented text. Each step is explicit and makes no HTTP request. */
internal class FixtureDownloadPreview(database: File) {
    private val db = database
    private val source = URL.toHttpUrl()

    fun native(generation: Long) = NativeDownload(db, workId, generation)

    fun checkpoint(): DownloadCheckpoint? = native(0).checkpoint().value()

    fun start(prior: DownloadCheckpoint?) {
        native((prior?.generation ?: 0) + 1).begin((prior?.sourceRevision ?: 0) + 1, 2).value()
    }

    fun step(job: DownloadCheckpoint) {
        val download = native(job.generation)
        val index = job.pendingPartIndices.firstOrNull()
        if (index == null) {
            download.publish().value()
            return
        }
        val body = JSONObject().put("title", TITLE).put("workUrl", source.toString()).put(
            "paragraphs",
            JSONArray().apply {
                if (index == 0) {
                    if (job.sourceRevision > 1) put("After the storm, the harbour keeper lit a new beacon.")
                    put("A paper lantern marked the ferry landing.")
                } else put("At dawn the ferry returned with the tide.")
            },
        )
        when (val staged = download.stage(
            ResponseRecord(body.toString().toByteArray(), source, 200, "application/json", "utf-8", job.generation),
            index,
        )) {
            is DownloadResult.Ok -> Unit
            is DownloadResult.Failed -> {
                download.fail(staged.error).value()
                staged.value()
            }
        }
    }

    companion object {
        const val TITLE = "The Lantern Crossing"
        const val URL = "https://fixture.invalid/work/lantern-crossing"
        val workId = "url:" + MessageDigest.getInstance("SHA-256").digest(URL.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }
}

internal fun <T> DownloadResult<T>.value(): T = when (this) {
    is DownloadResult.Ok -> value
    is DownloadResult.Failed -> error(error.name)
}

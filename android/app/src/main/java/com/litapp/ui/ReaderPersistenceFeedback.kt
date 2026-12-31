package com.litapp.ui

import kotlin.coroutines.cancellation.CancellationException

// Pure reader persistence feedback copy and notice transitions. No Android
// imports so JVM tests can check the wording, de-duplication and cancellation.

/** Reader persistence that may fail without interrupting reading. */
internal enum class ReaderPersistenceFailure(val message: String) {
    /** History could not record the work; the next open of the work retries. */
    History("Couldn't add this work to History on this device."),

    /** The position was not saved; the viewport pipeline retries on the next sample. */
    Progress("Couldn't save your place on this device. Retrying as you read."),
}

/** The notice to show, or null when the reader already shows this exact failure. */
internal fun readerPersistenceNotice(failure: ReaderPersistenceFailure, current: String?): String? =
    failure.message.takeIf { it != current }

/** Keeps the start-of-reading message and appends a history failure after it. */
internal fun readerOpenMessage(startMessage: String?, historyFailed: Boolean): String? {
    if (!historyFailed) return startMessage
    val failure = ReaderPersistenceFailure.History.message
    return if (startMessage.isNullOrBlank()) failure else "$startMessage $failure"
}

/** False only for cancellation, which must be rethrown instead of degraded. */
internal fun isRecoverableReaderFailure(failure: Throwable): Boolean =
    failure !is CancellationException

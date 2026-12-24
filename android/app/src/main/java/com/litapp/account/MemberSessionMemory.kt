package com.litapp.account

import com.litapp.core.MemberSession

/**
 * Process-scoped, memory-only holder for a verified SessionOnly (B) session.
 * It survives Activity recreation (rotation) in the same process, is never serialized
 * or written to disk, and is cleared on sign-out, removal, account switch or process death.
 */
internal class MemberSessionMemory {
    private val lock = Any()
    private var session: MemberSession? = null

    fun store(session: MemberSession) {
        synchronized(lock) { this.session = session }
    }

    fun current(): MemberSession? = synchronized(lock) { session }

    fun clear() {
        synchronized(lock) { session = null }
    }
}

internal object MemberSessionMemoryRegistry {
    private val memory = MemberSessionMemory()

    fun current(): MemberSession? = memory.current()

    fun store(session: MemberSession) = memory.store(session)

    fun clear() = memory.clear()
}

package com.litapp.litxdb

// Pure local LitXDB 18+ confirmation policy. No Android imports so JVM tests can
// exercise fail-closed storage, notice versioning, withdrawal and scope isolation.

// v3 describes the one-action selection (LX67). A stored v2 record becomes
// NEEDS_RECONFIRMATION, so the next explicit selection re-consents and nothing
// prompts on launch, restore, preset or switch.
const val LITXDB_NOTICE_VERSION = 3

const val LITXDB_DISCLOSURE_TEXT =
    "I confirm I'm 18 or older.\n\n" +
        "This confirmation stays on this device. LitApp never sends this confirmation, your exact age or your date " +
        "of birth to LitXDB. Choosing LitXDB sends the search you can see once, and so does each later switch into " +
        "LitXDB. Confirming in Privacy only records the check. Suggestion lookups stay optional and you can " +
        "withdraw this confirmation in Privacy."

private const val PAYLOAD_PREFIX = "litxdb-terms"
private const val CONFIRMED_KEY = "confirmed="
private const val NOTICE_KEY = "notice="

/** Local affirmative flag and disclosure notice version. Never contains age, DOB or identity data. */
data class LitXdbTermsRecord(
    val confirmed: Boolean,
    val noticeVersion: Int,
)

enum class LitXdbTermsStatus {
    MISSING,
    DECLINED,
    CONFIRMED,
    NEEDS_RECONFIRMATION,
    INVALID,
}

object LitXdbTermsPolicy {
    /** The affirmative record for the current disclosure version. */
    fun accept(): LitXdbTermsRecord =
        LitXdbTermsRecord(confirmed = true, noticeVersion = LITXDB_NOTICE_VERSION)

    /** The non-affirmative record; repositories clear storage instead of persisting it. */
    fun withdraw(): LitXdbTermsRecord =
        LitXdbTermsRecord(confirmed = false, noticeVersion = LITXDB_NOTICE_VERSION)

    fun encode(record: LitXdbTermsRecord): String {
        require(record.noticeVersion >= 0) { "noticeVersion must be non-negative" }
        return listOf(
            PAYLOAD_PREFIX,
            "$CONFIRMED_KEY${if (record.confirmed) "1" else "0"}",
            "$NOTICE_KEY${record.noticeVersion}",
        ).joinToString("|")
    }

    /** Strict parser: only the exact three-field payload is accepted; anything else is null. */
    fun decode(raw: String?): LitXdbTermsRecord? {
        if (raw == null) return null
        val parts = raw.split('|')
        if (parts.size != 3 || parts[0] != PAYLOAD_PREFIX) return null
        val confirmed = when (parts[1]) {
            "${CONFIRMED_KEY}1" -> true
            "${CONFIRMED_KEY}0" -> false
            else -> return null
        }
        if (!parts[2].startsWith(NOTICE_KEY)) return null
        val versionText = parts[2].removePrefix(NOTICE_KEY)
        if (versionText.isEmpty() || versionText.any { it !in '0'..'9' }) return null
        if (versionText.length > 1 && versionText.startsWith('0')) return null
        val noticeVersion = versionText.toIntOrNull() ?: return null
        return LitXdbTermsRecord(confirmed = confirmed, noticeVersion = noticeVersion)
    }

    fun status(raw: String?): LitXdbTermsStatus {
        if (raw == null) return LitXdbTermsStatus.MISSING
        val record = decode(raw) ?: return LitXdbTermsStatus.INVALID
        return when {
            !record.confirmed -> LitXdbTermsStatus.DECLINED
            record.noticeVersion == LITXDB_NOTICE_VERSION -> LitXdbTermsStatus.CONFIRMED
            record.noticeVersion in 0 until LITXDB_NOTICE_VERSION -> LitXdbTermsStatus.NEEDS_RECONFIRMATION
            else -> LitXdbTermsStatus.INVALID
        }
    }

    fun canEnable(raw: String?): Boolean = canEnable(decode(raw))

    fun canEnable(record: LitXdbTermsRecord?): Boolean =
        record != null && record.confirmed && record.noticeVersion == LITXDB_NOTICE_VERSION

    fun needsReconfirmation(raw: String?): Boolean = needsReconfirmation(decode(raw))

    fun needsReconfirmation(record: LitXdbTermsRecord?): Boolean =
        record != null && record.confirmed && record.noticeVersion in 0 until LITXDB_NOTICE_VERSION
}

/**
 * What storage actually accepted during a withdrawal.
 *
 * Only [CLEARED] erased the record. [REPLACED] wrote a verified non-affirmative
 * record in its place, which denies a restart but leaves the old value unerased.
 * [UNSAVED] reached no durable storage; only this process blocks the scope.
 */
enum class LitXdbWithdrawalOutcome {
    CLEARED,
    REPLACED,
    UNSAVED,
}

/** Scoped local persistence supplied by the caller (guest profile or local opaque profile). */
interface LitXdbTermsStore {
    fun read(scopeKey: String): String?

    fun write(scopeKey: String, value: String): Boolean

    fun clear(scopeKey: String): Boolean
}

class LitXdbTermsRepository(
    private val store: LitXdbTermsStore,
    private val scopeKey: String,
) {
    init {
        require(scopeKey.isNotBlank()) { "scopeKey is required" }
    }

    // Set when clear fails so a failed withdrawal cannot leave the old record eligible in-process.
    private var blockAfterFailedWithdrawal = false

    val isAllowed: Boolean
        get() = !blockAfterFailedWithdrawal &&
            scopeKey !in failedWithdrawalScopes(store) &&
            LitXdbTermsPolicy.canEnable(readStored())

    fun confirm(): Boolean {
        val encoded = LitXdbTermsPolicy.encode(LitXdbTermsPolicy.accept())
        val written = runCatching { store.write(scopeKey, encoded) }.getOrDefault(false)
        if (!written) return false
        val allowed = LitXdbTermsPolicy.canEnable(readStored())
        if (allowed) {
            blockAfterFailedWithdrawal = false
            failedWithdrawalScopes(store).remove(scopeKey)
        }
        return allowed
    }

    /**
     * Withdraws the confirmation and reports what storage accepted. A failed
     * removal always blocks this process, and is backed by a durable
     * non-affirmative record only when a fresh read verifies that record.
     */
    fun withdrawOutcome(): LitXdbWithdrawalOutcome {
        val cleared = runCatching { store.clear(scopeKey) }.getOrDefault(false)
        if (cleared && !LitXdbTermsPolicy.canEnable(readStored())) {
            blockAfterFailedWithdrawal = false
            failedWithdrawalScopes(store).remove(scopeKey)
            return LitXdbWithdrawalOutcome.CLEARED
        }
        // When deletion fails, try to replace the affirmative record with a
        // durable non-affirmative tombstone so a restart cannot re-enable it.
        val replaced = runCatching {
            store.write(scopeKey, LitXdbTermsPolicy.encode(LitXdbTermsPolicy.withdraw()))
        }.getOrDefault(false) && LitXdbTermsPolicy.status(readStored()) == LitXdbTermsStatus.DECLINED
        blockAfterFailedWithdrawal = true
        failedWithdrawalScopes(store).add(scopeKey)
        return if (replaced) LitXdbWithdrawalOutcome.REPLACED else LitXdbWithdrawalOutcome.UNSAVED
    }

    /**
     * True only when the stored record was erased. Callers that show copy must
     * use [withdrawOutcome], which also reports a durable replacement record.
     */
    fun withdraw(): Boolean = withdrawOutcome() == LitXdbWithdrawalOutcome.CLEARED

    fun disclosureText(): String = LITXDB_DISCLOSURE_TEXT

    private fun readStored(): String? = runCatching { store.read(scopeKey) }.getOrNull()

    private companion object {
        private val failedWithdrawalStores =
            java.util.Collections.synchronizedMap(java.util.WeakHashMap<LitXdbTermsStore, MutableSet<String>>())

        fun failedWithdrawalScopes(store: LitXdbTermsStore): MutableSet<String> =
            synchronized(failedWithdrawalStores) {
                failedWithdrawalStores.getOrPut(store) { java.util.Collections.synchronizedSet(mutableSetOf()) }
            }
    }
}

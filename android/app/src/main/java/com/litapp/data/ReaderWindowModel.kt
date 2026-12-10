package com.litapp.data

/**
 * Bounded, ordinal-indexed reader cache for large chapters.
 *
 * This type is deliberately independent of Compose and synchronous so callers
 * can load windows from their IO dispatcher and publish only the requested
 * window to UI state. Paragraph ordinals remain the identity; a cache miss
 * reloads the same range rather than renumbering the visible rows.
 */
class ReaderWindowModel(
    val manifest: ReaderManifest,
    private val windowSize: Int = DEFAULT_WINDOW_SIZE,
    private val maxWindows: Int = DEFAULT_MAX_WINDOWS,
    private val byteBudget: Long = DEFAULT_BYTE_BUDGET,
) {
    init {
        require(windowSize > 0) { "windowSize must be positive" }
        require(maxWindows > 0) { "maxWindows must be positive" }
        require(byteBudget > 0) { "byteBudget must be positive" }
        require(manifest.blockCount >= 0) { "blockCount cannot be negative" }
    }

    private val windows = LinkedHashMap<Long, List<Block>>(maxWindows, 0.75f, true)

    /** Number of retained blocks, never more than maxWindows * windowSize. */
    val cachedBlockCount: Int
        @Synchronized get() = windows.values.sumOf { it.size }

    val cachedWindowCount: Int
        @Synchronized get() = windows.size

    /**
     * Load the bounded window containing [ordinal], or return an empty list if
     * the ordinal is outside the manifest. The loader must be backed by
     * `Repo.readBlocks` and called from an IO dispatcher, not the UI thread.
     */
    @Synchronized
    fun windowFor(
        ordinal: Long,
        load: (from: Long, limit: Long, byteBudget: Long) -> List<Block>,
    ): List<Block> {
        if (ordinal < 0 || ordinal >= manifest.blockCount) return emptyList()

        val start = ordinal / windowSize * windowSize
        windows[start]?.let { return it }

        val count = minOf(windowSize.toLong(), manifest.blockCount - start)
        val loaded = ArrayList<Block>(count.toInt())
        var nextOrdinal = start
        val endExclusive = start + count
        while (nextOrdinal < endExclusive) {
            val page = load(nextOrdinal, endExclusive - nextOrdinal, byteBudget)
            require(page.isNotEmpty()) {
                "reader loader stopped before requested ordinal $ordinal"
            }
            require(page.size.toLong() <= endExclusive - nextOrdinal) {
                "reader loader returned too many blocks"
            }
            page.forEachIndexed { index, block ->
                require(block.ordinal == nextOrdinal + index) {
                    "reader loader returned non-contiguous ordinal ${block.ordinal} at ${nextOrdinal + index}"
                }
            }
            loaded.addAll(page)
            nextOrdinal = loaded.last().ordinal + 1
        }

        windows[start] = loaded.toList()
        while (windows.size > maxWindows) {
            val eldest = windows.entries.iterator()
            eldest.next()
            eldest.remove()
        }
        return windows.getValue(start)
    }

    /** Resolve a stable persisted ordinal into its block within a loaded window. */
    fun blockAt(
        ordinal: Long,
        load: (from: Long, limit: Long, byteBudget: Long) -> List<Block>,
    ): Block? = windowFor(ordinal, load).firstOrNull { it.ordinal == ordinal }

    /** Drop cached text when the reader closes or the work revision changes. */
    @Synchronized
    fun clear() {
        windows.clear()
    }

    companion object {
        const val DEFAULT_WINDOW_SIZE = 32
        const val DEFAULT_MAX_WINDOWS = 5
        const val DEFAULT_BYTE_BUDGET = 65_536L
    }
}

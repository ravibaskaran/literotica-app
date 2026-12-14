package com.litapp.data

/**
 * Small, visibly synthetic directory projections over works already bundled in
 * seed.json. They are not captures and do not represent live Literotica data.
 */
object CatalogueDirectoryFixtures {
    const val FIXTURE_LABEL = "Synthetic fixture projection · not site data"
    private const val LAST_LIGHT_ID = "work:21"

    data class SeriesEntry(
        val order: Int,
        val title: String,
        /** Null means this synthetic entry is not included in the bundled work set. */
        val bundledWork: Work?,
        val progress: String,
    )

    /** Series-owned cover media, separate from every work's attachment identity. */
    data class SeriesCover(
        val seriesId: String,
        val mediaId: String,
        val assetPath: String,
        val attribution: String,
    )

    data class Series(
        val id: String,
        val title: String,
        val author: String,
        val authorId: String,
        val description: String,
        val entries: List<SeriesEntry>,
        val currentWorkId: String?,
        /** Null means the source has no usable cover and the series jacket is shown. */
        val cover: SeriesCover? = null,
    )

    data class Author(
        val id: String,
        val name: String,
        val description: String,
        /** Only bundled work identities are exposed for detail/read navigation. */
        val works: List<Work>,
    )

    fun series(bundledWorks: List<Work>): Series? {
        val work = bundledWorks.firstOrNull { it.id == LAST_LIGHT_ID } ?: return null
        val seriesId = "fixture:series:harbour-notes"
        return Series(
            id = seriesId,
            title = "Harbour Notes",
            author = work.author,
            authorId = fixtureAuthorId(work.author),
            description = "Three stories from the same island.",
            entries = listOf(
                SeriesEntry(1, "First Soundings", null, "Finished"),
                SeriesEntry(2, work.title, work, "Reading · 38%"),
                SeriesEntry(3, "Low Water", null, "Unread"),
            ),
            currentWorkId = work.id,
            cover = SeriesCover(
                seriesId = seriesId,
                mediaId = "fixture-series-cover-harbour-notes",
                assetPath = "attachments/quiet-map-thumb.png",
                attribution = "Synthetic series-cover sample artwork · not a work attachment",
            ),
        )
    }

    fun authors(bundledWorks: List<Work>): List<Author> =
        bundledWorks.distinctBy { it.id }.groupBy { it.author }
            .entries
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.key })
            .map { (name, works) ->
                Author(
                    id = fixtureAuthorId(name),
                    name = name,
                    description = if (name == "Mara Vale") {
                        "Island stories, crossings, and the people who stay behind."
                    } else {
                        "Fictional author profile from the bundled demo works."
                    },
                    works = works.sortedBy { it.title.lowercase() },
                )
            }

    /** Resolve only a series that actually contains the selected bundled work. */
    fun seriesForWork(bundledWorks: List<Work>, workId: String): Series? =
        series(bundledWorks)?.takeIf { series ->
            series.entries.any { entry -> entry.bundledWork?.id == workId }
        }

    /** Preserve the established preference key format; this is not a live author identity. */
    private fun fixtureAuthorId(name: String): String =
        "fixture:author:${name.lowercase().replace(' ', '-')}"

    /** Rejects media not explicitly owned by this series so the caller can draw its jacket. */
    fun usableSeriesCover(series: Series): SeriesCover? = series.cover?.takeIf {
        it.seriesId == series.id && it.mediaId.isNotBlank() && it.assetPath.isNotBlank()
    }
}

/** In-memory device-only selection state. Site-follow actions are intentionally absent. */
class LocalAuthorSaves(initialIds: Set<String> = emptySet()) {
    private val savedIds = initialIds.toMutableSet()

    fun contains(authorId: String): Boolean = authorId in savedIds

    /** Snapshot for a device-local store such as SharedPreferences; pass it back to the constructor. */
    fun snapshot(): Set<String> = savedIds.toSet()

    fun toggle(authorId: String): Boolean {
        if (!savedIds.add(authorId)) savedIds.remove(authorId)
        return authorId in savedIds
    }
}

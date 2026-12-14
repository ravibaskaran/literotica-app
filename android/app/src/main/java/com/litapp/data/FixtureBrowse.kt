package com.litapp.data

import java.util.Locale

data class BrowseCategory(
    val id: String,
    val label: String,
    val workIds: Set<String>,
)

enum class CategoryFeedOrder { New, Popular, AwardWinners }

data class CategoryFeedCursor(
    val categoryId: String,
    val order: CategoryFeedOrder,
    val offset: Int,
    val pageSize: Int,
)

data class CategoryFeedPage(
    val category: BrowseCategory,
    val order: CategoryFeedOrder,
    val works: List<Work>,
    val offset: Int,
    val total: Int,
    val previous: CategoryFeedCursor?,
    val next: CategoryFeedCursor?,
)

data class BrowseTag(
    val id: String,
    val label: String,
    val group: String,
    val workIds: Set<String>,
)

data class TagQuery(val tagIds: List<String>, val works: List<Work>)

/** Public story category labels; all feed contents and category memberships are synthetic. */
object FixtureBrowse {
    const val CATEGORY_PAGE_SIZE = 2
    const val MAX_CATEGORY_PAGE_SIZE = 50
    val INITIAL_SELECTED_TAG_IDS = listOf("coastal", "mystery")

    private val categoryList = listOf(
        BrowseCategory("anal", "Anal", emptySet()),
        BrowseCategory("audio", "Audio", setOf("work:73")),
        BrowseCategory("bdsm", "BDSM", emptySet()),
        BrowseCategory("chain-stories", "Chain Stories", emptySet()),
        BrowseCategory("crossdressing", "Crossdressing", emptySet()),
        BrowseCategory("erotic-couplings", "Erotic Couplings", emptySet()),
        BrowseCategory("erotic-horror", "Erotic Horror", emptySet()),
        BrowseCategory("exhibitionist-voyeur", "Exhibitionist & Voyeur", emptySet()),
        BrowseCategory("fan-fiction-celebrities", "Fan Fiction & Celebrities", emptySet()),
        BrowseCategory("fetish", "Fetish", emptySet()),
        BrowseCategory("first-time", "First Time", emptySet()),
        BrowseCategory("gay-male", "Gay Male", emptySet()),
        BrowseCategory("group-sex", "Group Sex", emptySet()),
        BrowseCategory("how-to", "How To", emptySet()),
        BrowseCategory("humor-satire", "Humor & Satire", emptySet()),
        BrowseCategory("illustrated", "Illustrated", setOf("work:55")),
        BrowseCategory("interracial-love", "Interracial Love", emptySet()),
        BrowseCategory("lesbian-sex", "Lesbian Sex", emptySet()),
        BrowseCategory("letters-transcripts", "Letters & Transcripts", emptySet()),
        BrowseCategory("loving-wives", "Loving Wives", emptySet()),
        BrowseCategory("mature", "Mature", emptySet()),
        BrowseCategory("mind-control", "Mind Control", emptySet()),
        BrowseCategory("non-english", "Non-English", emptySet()),
        BrowseCategory("non-erotic", "Non-Erotic", setOf("work:21", "work:6", "work:55")),
        BrowseCategory("nonhuman", "NonHuman", emptySet()),
        BrowseCategory("novels-novellas", "Novels and Novellas", emptySet()),
        BrowseCategory("reluctance-nonconsent", "Reluctance/NonConsent", emptySet()),
        BrowseCategory("reviews-essays", "Reviews & Essays", emptySet()),
        BrowseCategory("romance", "Romance", setOf("work:3")),
        BrowseCategory("sci-fi-fantasy", "Sci-Fi & Fantasy", emptySet()),
        BrowseCategory("taboo-incest", "Taboo/Incest", emptySet()),
        BrowseCategory("toys-masturbation", "Toys & Masturbation", emptySet()),
        BrowseCategory("transgender", "Transgender", emptySet()),
    )

    private val tagList = listOf(
        BrowseTag("coastal", "coastal", "Setting", setOf("work:21")),
        BrowseTag("mystery", "mystery", "Mood", setOf("work:21", "work:73")),
        BrowseTag("lighthouse", "Lighthouse", "Setting", setOf("work:21")),
        BrowseTag("small-town", "Small town", "Setting", setOf("work:21", "work:6")),
        BrowseTag("atmospheric", "Atmospheric", "Mood", setOf("work:21", "work:55")),
        BrowseTag("journey", "Journey", "Theme", setOf("work:6", "work:73")),
    )

    fun categories(): List<BrowseCategory> = categoryList
        .sortedBy { it.label.lowercase(Locale.ROOT) }

    fun category(categoryId: String): BrowseCategory? = categoryList.firstOrNull { it.id == categoryId }

    fun categoryPage(
        corpus: List<Work>,
        category: BrowseCategory,
        order: CategoryFeedOrder = CategoryFeedOrder.New,
        cursor: CategoryFeedCursor? = null,
        pageSize: Int = CATEGORY_PAGE_SIZE,
    ): CategoryFeedPage {
        require(pageSize in 1..MAX_CATEGORY_PAGE_SIZE) { "Category page size must be between 1 and $MAX_CATEGORY_PAGE_SIZE." }
        // The category membership is an explicit synthetic fixture mapping, not inferred metadata.
        val matching = if (order == CategoryFeedOrder.New) {
            corpus.filter { it.id in category.workIds }.distinctBy { it.id }
        } else emptyList()
        val sorted = matching
        val requestedOffset = cursor?.takeIf {
            it.categoryId == category.id && it.order == order && it.pageSize == pageSize && it.offset >= 0
        }?.offset ?: 0
        val offset = requestedOffset.coerceIn(0, sorted.size)
        val end = (offset + pageSize).coerceAtMost(sorted.size)
        return CategoryFeedPage(
            category = category,
            order = order,
            works = sorted.subList(offset, end),
            offset = offset,
            total = sorted.size,
            previous = if (offset > 0) CategoryFeedCursor(category.id, order, (offset - pageSize).coerceAtLeast(0), pageSize) else null,
            next = if (end < sorted.size) CategoryFeedCursor(category.id, order, end, pageSize) else null,
        )
    }

    fun tags(query: String = ""): List<BrowseTag> = tagList.filter {
        it.label.contains(query.trim(), ignoreCase = true) || it.group.contains(query.trim(), ignoreCase = true)
    }

    fun tag(tagId: String): BrowseTag? = tagList.firstOrNull { it.id == tagId }

    fun toggleTag(selectedTagIds: List<String>, tagId: String): List<String> {
        require(tag(tagId) != null) { "Unknown fixture tag: $tagId" }
        return if (tagId in selectedTagIds) selectedTagIds.filterNot { it == tagId }
        else selectedTagIds + tagId
    }

    /** AND semantics: a work must carry every selected synthetic tag. */
    fun commitTags(corpus: List<Work>, selectedTagIds: List<String>): TagQuery {
        val selected = selectedTagIds.distinct().map { id -> tag(id) ?: error("Unknown fixture tag: $id") }
        if (selected.isEmpty()) return TagQuery(emptyList(), emptyList())
        val matching = corpus.filter { work -> selected.all { work.id in it.workIds } }
        return TagQuery(selected.map { it.id }, matching)
    }
}

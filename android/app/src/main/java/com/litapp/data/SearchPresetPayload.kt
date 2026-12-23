package com.litapp.data

import com.litapp.core.validateSearchExclusions
import org.json.JSONArray
import org.json.JSONObject

/** Decoded, validated saved-search payload. Version 1 is the only shape. */
data class SavedSearchPayload(
    val query: String,
    val spec: SearchSpec,
    val languageId: Int,
)

internal object SearchPresetCodec {
    private const val VERSION = 1

    private fun stringArray(values: Collection<String>) = JSONArray().apply { values.sorted().forEach(::put) }

    fun encode(query: String, spec: SearchSpec, languageId: Int): String {
        val filters = JSONObject()
            .put("categories", stringArray(spec.filters.categories))
            .put("author", spec.filters.author ?: JSONObject.NULL)
            .put("tags", stringArray(spec.filters.tags))
            .put("popular", spec.filters.popular)
            .put("winner", spec.filters.winner)
            .put("editorsChoice", spec.filters.editorsChoice)
            .put("liveSort", spec.filters.liveSort ?: JSONObject.NULL)
            .put("excludedTags", stringArray(spec.filters.excludedTags))
            .put("excludedCategories", stringArray(spec.filters.excludedCategories))
            .put("hideRead", spec.filters.hideRead)
            .put("exactPhrase", spec.filters.exactPhrase)
        return JSONObject()
            .put("version", VERSION)
            .put("query", query.trim())
            .put("scope", spec.scope.name)
            .put("sort", spec.sort.name)
            .put("filters", filters)
            .put("languageId", languageId)
            .toString()
    }

    fun decode(payload: String): SavedSearchPayload? {
        val root = try {
            JSONObject(payload)
        } catch (_: Exception) {
            return null
        }
        if (root.optInt("version", -1) != VERSION) return null
        val query = root.optString("query", "").trim()
        val scope = parseEnum<SearchScope>(root.optString("scope", "")) ?: return null
        val sort = parseEnum<SearchSort>(root.optString("sort", "")) ?: return null
        val languageId = root.optInt("languageId", 0)
        if (languageId <= 0) return null
        val filtersJson = root.optJSONObject("filters") ?: return null
        val filters = SearchFilters(
            categories = readStringSet(filtersJson, "categories") ?: return null,
            author = readOptionalString(filtersJson, "author"),
            tags = readStringSet(filtersJson, "tags") ?: return null,
            popular = filtersJson.optBoolean("popular", false),
            winner = filtersJson.optBoolean("winner", false),
            editorsChoice = filtersJson.optBoolean("editorsChoice", false),
            liveSort = readOptionalString(filtersJson, "liveSort"),
            excludedTags = readStringSet(filtersJson, "excludedTags") ?: return null,
            excludedCategories = readStringSet(filtersJson, "excludedCategories") ?: return null,
            hideRead = filtersJson.optBoolean("hideRead", false),
            exactPhrase = filtersJson.optBoolean("exactPhrase", false),
        )
        if (validateSearchExclusions(filters) != null) return null
        return SavedSearchPayload(
            query = query,
            spec = SearchSpec(query = query, scope = scope, sort = sort, filters = filters),
            languageId = languageId,
        )
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String): T? =
        enumValues<T>().firstOrNull { it.name == raw }

    private fun readOptionalString(json: JSONObject, key: String): String? =
        if (!json.has(key) || json.isNull(key)) null else json.optString(key).trim().takeIf { it.isNotEmpty() }

    private fun readStringSet(json: JSONObject, key: String): Set<String>? {
        if (!json.has(key) || json.isNull(key)) return emptySet()
        val array = json.optJSONArray(key) ?: return null
        val values = LinkedHashSet<String>()
        for (index in 0 until array.length()) {
            val value = array.optString(index).trim()
            if (value.isEmpty() || value.length > 120) return null
            values.add(value)
        }
        return values
    }
}

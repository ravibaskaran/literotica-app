package com.litapp.data

import com.litapp.core.LITXDB_MAX_TAG_GROUPS
import com.litapp.core.LitLanguage
import com.litapp.core.litxdbSupportsLanguage
import com.litapp.core.normalizedLitxdbOptions
import com.litapp.core.validateLitxdbSpec
import com.litapp.core.validateSearchExclusions

/** Decoded, validated saved-search payload. Version 1 is the only shape. */
data class SavedSearchPayload(
    val query: String,
    val spec: SearchSpec,
    val languageId: Int,
)

/** Result of encoding a saved-search payload after shared validation. */
internal sealed interface SearchPresetEncodeResult {
    data class Encoded(val payload: String) : SearchPresetEncodeResult
    data class Rejected(val message: String) : SearchPresetEncodeResult
}

/**
 * Pure Kotlin codec so saved-search payloads can be round-tripped on the JVM
 * without Android's `org.json` stubs.
 */
internal object SearchPresetCodec {
    private const val VERSION = 1

    /** Mirrors the Rust store's 16 KiB saved-search payload cap. */
    internal const val MAX_PAYLOAD_BYTES = 16 * 1024
    internal const val MAX_QUERY_CHARS = 500
    internal const val MAX_FILTER_ITEMS = 50
    internal const val MAX_FILTER_ITEM_CHARS = 120

    /**
     * Shared validation for encode and decode. Returns a user-facing message
     * when the payload cannot be stored and read back, or null when valid.
     */
    internal fun validate(payload: SavedSearchPayload): String? {
        if (LitLanguage.entries.none { it.id == payload.languageId }) {
            return "Choose a supported language."
        }
        if (payload.query.length > MAX_QUERY_CHARS) {
            return "Search query must be $MAX_QUERY_CHARS characters or fewer."
        }
        if (payload.spec.engine == SearchEngine.LitXdb) {
            if (!litxdbSupportsLanguage(payload.languageId)) {
                return "LitXDB doesn't support the selected language."
            }
            validateLitxdbSpec(payload.spec)?.let { return it }
            return validateSearchExclusions(payload.spec.filters)
        }
        val filters = payload.spec.filters
        filterSetError(filters.categories, "categories")?.let { return it }
        filterSetError(filters.tags, "tags")?.let { return it }
        filterSetError(filters.excludedTags, "excluded tags")?.let { return it }
        filterSetError(filters.excludedCategories, "excluded categories")?.let { return it }
        if (filters.author != null && filters.author.trim().length > MAX_FILTER_ITEM_CHARS) {
            return "Author must be $MAX_FILTER_ITEM_CHARS characters or fewer."
        }
        if (filters.liveSort != null && filters.liveSort.trim().length > MAX_FILTER_ITEM_CHARS) {
            return "Sort must be $MAX_FILTER_ITEM_CHARS characters or fewer."
        }
        validateSearchExclusions(filters)?.let { return it }
        if (!payload.spec.litxdb.isDefault) {
            return "Literotica searches cannot include LitXDB options."
        }
        return null
    }

    /** Compatibility wrapper for valid searches; throws with the rejection reason otherwise. */
    fun encode(query: String, spec: SearchSpec, languageId: Int): String =
        when (val result = encodeOrError(query, spec, languageId)) {
            is SearchPresetEncodeResult.Encoded -> result.payload
            is SearchPresetEncodeResult.Rejected -> throw IllegalArgumentException(result.message)
        }

    fun encodeOrError(query: String, spec: SearchSpec, languageId: Int): SearchPresetEncodeResult {
        val normalizedQuery = query.trim()
        val validationSpec = spec.copy(
            query = normalizedQuery,
            filters = spec.filters.normalizedForPayload(),
        )
        validate(SavedSearchPayload(normalizedQuery, validationSpec, languageId))?.let {
            return SearchPresetEncodeResult.Rejected(it)
        }
        val normalizedSpec = validationSpec.copy(
            litxdb = when (validationSpec.engine) {
                SearchEngine.LitXdb -> normalizedLitxdbOptions(validationSpec.litxdb)
                SearchEngine.Literotica -> LitXdbSearchOptions()
            },
        )
        val candidate = SavedSearchPayload(normalizedQuery, normalizedSpec, languageId)
        validate(candidate)?.let { return SearchPresetEncodeResult.Rejected(it) }
        val root = linkedMapOf<String, Any?>(
            "version" to VERSION,
            "query" to normalizedQuery,
            "scope" to normalizedSpec.scope.name,
            "sort" to normalizedSpec.sort.name,
            "filters" to linkedMapOf(
                "categories" to normalizedSpec.filters.categories.sorted(),
                "author" to normalizedSpec.filters.author,
                "tags" to normalizedSpec.filters.tags.sorted(),
                "popular" to normalizedSpec.filters.popular,
                "winner" to normalizedSpec.filters.winner,
                "editorsChoice" to normalizedSpec.filters.editorsChoice,
                "liveSort" to normalizedSpec.filters.liveSort,
                "excludedTags" to normalizedSpec.filters.excludedTags.sorted(),
                "excludedCategories" to normalizedSpec.filters.excludedCategories.sorted(),
                "hideRead" to normalizedSpec.filters.hideRead,
                "exactPhrase" to normalizedSpec.filters.exactPhrase,
            ),
            "languageId" to languageId,
        )
        if (normalizedSpec.engine == SearchEngine.LitXdb) {
            root["engine"] = normalizedSpec.engine.name
            root["litxdb"] = encodeLitxdbOptions(normalizedSpec.litxdb)
        }
        val payload = MiniJson.encode(root)
        if (!withinPayloadCap(payload)) {
            return SearchPresetEncodeResult.Rejected(
                "This search is too large to save (maximum 16 KB).",
            )
        }
        if (decode(payload) != candidate) {
            return SearchPresetEncodeResult.Rejected("Couldn't save search.")
        }
        return SearchPresetEncodeResult.Encoded(payload)
    }

    fun decode(payload: String): SavedSearchPayload? {
        if (!withinPayloadCap(payload)) return null
        val root = try {
            MiniJson.parse(payload) as? Map<*, *>
        } catch (_: Exception) {
            null
        } ?: return null
        return try {
            decodeRoot(root)
        } catch (_: InvalidPayload) {
            null
        }
    }

    private fun withinPayloadCap(payload: String): Boolean =
        payload.length <= MAX_PAYLOAD_BYTES &&
            payload.toByteArray(Charsets.UTF_8).size <= MAX_PAYLOAD_BYTES

    private fun filterSetError(values: Set<String>, label: String): String? {
        if (values.size > MAX_FILTER_ITEMS) return "Use at most $MAX_FILTER_ITEMS $label."
        for (value in values) {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) return "Filter values cannot be blank."
            if (trimmed.length > MAX_FILTER_ITEM_CHARS) {
                return "Filter values must be $MAX_FILTER_ITEM_CHARS characters or fewer."
            }
        }
        return null
    }

    private fun normalizeFilterSet(values: Set<String>): Set<String> =
        values.map { it.trim() }.toSet()

    private fun normalizeOptionalFilter(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() }

    private fun SearchFilters.normalizedForPayload(): SearchFilters = copy(
        categories = normalizeFilterSet(categories),
        author = normalizeOptionalFilter(author),
        tags = normalizeFilterSet(tags),
        liveSort = normalizeOptionalFilter(liveSort),
        excludedTags = normalizeFilterSet(excludedTags),
        excludedCategories = normalizeFilterSet(excludedCategories),
    )

    private fun encodeLitxdbOptions(options: LitXdbSearchOptions): Map<String, Any?> =
        linkedMapOf<String, Any?>(
            "minRating" to options.minRating,
            "minWords" to options.minWords,
            "maxWords" to options.maxWords,
            "includeSeries" to options.includeSeries,
            "sort" to options.sort.name,
            "categories" to options.categories.sorted(),
            "tagGroups" to options.tagGroups.map { group ->
                linkedMapOf(
                    "tags" to group.tags.sorted(),
                    "logic" to group.logic.name,
                )
            },
            "excludedTags" to options.excludedTags.sorted(),
        )

    private val ROOT_KEYS = setOf(
        "version", "query", "scope", "sort", "filters", "languageId", "engine", "litxdb",
    )
    private val FILTER_KEYS = setOf(
        "categories", "author", "tags", "popular", "winner", "editorsChoice",
        "liveSort", "excludedTags", "excludedCategories", "hideRead", "exactPhrase",
    )

    private fun decodeRoot(root: Map<*, *>): SavedSearchPayload {
        for (key in root.keys) {
            if (key !is String || key !in ROOT_KEYS) fail()
        }
        if (readInt(root, "version") != VERSION) fail()
        val query = readQuery(root)
        val scope = parseEnum<SearchScope>(root["scope"] as? String ?: "") ?: fail()
        val sort = parseEnum<SearchSort>(root["sort"] as? String ?: "") ?: fail()
        val languageId = readInt(root, "languageId")
        val filtersJson = root["filters"] as? Map<*, *> ?: fail()
        for (key in filtersJson.keys) {
            if (key !is String || key !in FILTER_KEYS) fail()
        }
        val filters = SearchFilters(
            categories = readStringSet(filtersJson, "categories"),
            author = readOptionalString(filtersJson, "author"),
            tags = readStringSet(filtersJson, "tags"),
            popular = readBoolean(filtersJson, "popular"),
            winner = readBoolean(filtersJson, "winner"),
            editorsChoice = readBoolean(filtersJson, "editorsChoice"),
            liveSort = readOptionalString(filtersJson, "liveSort"),
            excludedTags = readStringSet(filtersJson, "excludedTags"),
            excludedCategories = readStringSet(filtersJson, "excludedCategories"),
            hideRead = readBoolean(filtersJson, "hideRead"),
            exactPhrase = readBoolean(filtersJson, "exactPhrase"),
        )
        val engine = readEngine(root)
        val litxdb = readLitxdb(root, engine)
        val payload = SavedSearchPayload(
            query = query,
            spec = SearchSpec(
                query = query,
                scope = scope,
                sort = sort,
                filters = filters,
                engine = engine,
                litxdb = litxdb,
            ),
            languageId = languageId,
        )
        if (validate(payload) != null) fail()
        return payload
    }

    private val LITXDB_OPTION_KEYS = setOf(
        "minRating",
        "minWords",
        "maxWords",
        "includeSeries",
        "sort",
        "categories",
        "tagGroups",
        "excludedTags",
    )

    private fun readEngine(root: Map<*, *>): SearchEngine {
        if (!root.containsKey("engine")) return SearchEngine.Literotica
        val raw = root["engine"] as? String ?: fail()
        return parseEnum<SearchEngine>(raw) ?: fail()
    }

    private fun readLitxdb(root: Map<*, *>, engine: SearchEngine): LitXdbSearchOptions {
        if (!root.containsKey("litxdb")) {
            if (engine == SearchEngine.LitXdb) fail()
            return LitXdbSearchOptions()
        }
        val raw = root["litxdb"] as? Map<*, *> ?: fail()
        return readLitxdbOptions(raw)
    }

    private fun readLitxdbOptions(json: Map<*, *>): LitXdbSearchOptions {
        for (key in json.keys) {
            if (key !is String || key !in LITXDB_OPTION_KEYS) fail()
        }
        return LitXdbSearchOptions(
            minRating = readOptionalInt(json, "minRating"),
            minWords = readOptionalInt(json, "minWords"),
            maxWords = readOptionalInt(json, "maxWords"),
            includeSeries = readBoolean(json, "includeSeries"),
            sort = readLitxdbSort(json),
            categories = readStringSet(json, "categories"),
            tagGroups = readLitxdbTagGroups(json),
            excludedTags = readStringSet(json, "excludedTags"),
        )
    }

    private fun readLitxdbSort(json: Map<*, *>): LitXdbSort {
        if (!json.containsKey("sort")) return LitXdbSort.Rating
        val raw = json["sort"] as? String ?: fail()
        return parseEnum<LitXdbSort>(raw) ?: fail()
    }

    private fun readLitxdbTagGroups(json: Map<*, *>): List<LitXdbTagGroup> {
        if (!json.containsKey("tagGroups")) return emptyList()
        val raw = json["tagGroups"] ?: fail()
        val array = raw as? List<*> ?: fail()
        if (array.size > LITXDB_MAX_TAG_GROUPS) fail()
        return array.map { item ->
            val group = item as? Map<*, *> ?: fail()
            for (key in group.keys) {
                if (key !is String || (key != "tags" && key != "logic")) fail()
            }
            if (!group.containsKey("tags") || !group.containsKey("logic")) fail()
            val tags = readStringSet(group, "tags")
            val logicRaw = group["logic"] as? String ?: fail()
            val logic = parseEnum<LitXdbTagLogic>(logicRaw) ?: fail()
            LitXdbTagGroup(tags = tags, logic = logic)
        }
    }

    private fun readOptionalInt(json: Map<*, *>, key: String): Int? {
        if (!json.containsKey(key)) return null
        val value = json[key] ?: return null
        val raw = value as? Long ?: fail()
        if (raw < Int.MIN_VALUE || raw > Int.MAX_VALUE) fail()
        return raw.toInt()
    }

    private class InvalidPayload : Exception()

    private fun fail(): Nothing = throw InvalidPayload()

    private fun readInt(json: Map<*, *>, key: String): Int {
        val raw = json[key] as? Long ?: fail()
        if (raw < Int.MIN_VALUE || raw > Int.MAX_VALUE) fail()
        return raw.toInt()
    }

    private fun readQuery(root: Map<*, *>): String {
        if (!root.containsKey("query")) return ""
        val raw = root["query"] as? String ?: fail()
        return raw.trim()
    }

    private fun readBoolean(json: Map<*, *>, key: String): Boolean {
        if (!json.containsKey(key)) return false
        return json[key] as? Boolean ?: fail()
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String): T? =
        enumValues<T>().firstOrNull { it.name == raw }

    private fun readOptionalString(json: Map<*, *>, key: String): String? {
        if (!json.containsKey(key)) return null
        val value = json[key] ?: return null
        val text = value as? String ?: fail()
        return text.trim().takeIf { it.isNotEmpty() }
    }

    private fun readStringSet(json: Map<*, *>, key: String): Set<String> {
        if (!json.containsKey(key)) return emptySet()
        val value = json[key] ?: fail()
        val array = value as? List<*> ?: fail()
        if (array.size > MAX_FILTER_ITEMS) fail()
        val values = LinkedHashSet<String>()
        for (item in array) {
            val text = (item as? String)?.trim() ?: fail()
            values.add(text)
        }
        return values
    }
}

/** Minimal JSON support for the fixed saved-search payload shape. */
private object MiniJson {
    private const val MAX_NESTING_DEPTH = 32

    fun encode(value: Any?): String = StringBuilder().also { write(value, it) }.toString()

    private fun write(value: Any?, out: StringBuilder) {
        when (value) {
            null -> out.append("null")
            is String -> writeString(value, out)
            is Boolean -> out.append(if (value) "true" else "false")
            is Number -> out.append(value)
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((key, item) in value) {
                    if (!first) out.append(',')
                    first = false
                    writeString(key.toString(), out)
                    out.append(':')
                    write(item, out)
                }
                out.append('}')
            }
            is Collection<*> -> {
                out.append('[')
                var first = true
                for (item in value) {
                    if (!first) out.append(',')
                    first = false
                    write(item, out)
                }
                out.append(']')
            }
            else -> out.append("null")
        }
    }

    private fun writeString(value: String, out: StringBuilder) {
        out.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> if (ch < ' ') {
                    out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    out.append(ch)
                }
            }
        }
        out.append('"')
    }

    fun parse(text: String): Any? {
        val parser = Parser(text)
        val result = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.atEnd()) throw IllegalArgumentException("trailing json")
        return result
    }

    private class Parser(private val text: String) {
        private var index = 0
        private var depth = 0

        fun atEnd(): Boolean = index >= text.length

        fun skipWhitespace() {
            while (index < text.length && text[index].isWhitespace()) index += 1
        }

        fun parseValue(): Any? {
            skipWhitespace()
            if (atEnd()) throw IllegalArgumentException("empty json")
            return when (text[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> literal("true", true)
                'f' -> literal("false", false)
                'n' -> literal("null", null)
                else -> parseNumber()
            }
        }

        private fun literal(word: String, value: Any?): Any? {
            if (!text.startsWith(word, index)) throw IllegalArgumentException("bad literal")
            index += word.length
            return value
        }

        private fun parseObject(): Map<String, Any?> {
            enterContainer()
            try {
                expect('{')
                val result = LinkedHashMap<String, Any?>()
                skipWhitespace()
                if (peek() == '}') {
                    index += 1
                    return result
                }
                while (true) {
                    skipWhitespace()
                    val key = parseString()
                    skipWhitespace()
                    expect(':')
                    result[key] = parseValue()
                    skipWhitespace()
                    when (peek()) {
                        ',' -> index += 1
                        '}' -> {
                            index += 1
                            return result
                        }
                        else -> throw IllegalArgumentException("bad object")
                    }
                }
            } finally {
                depth -= 1
            }
        }

        private fun parseArray(): List<Any?> {
            enterContainer()
            try {
                expect('[')
                val result = ArrayList<Any?>()
                skipWhitespace()
                if (peek() == ']') {
                    index += 1
                    return result
                }
                while (true) {
                    result.add(parseValue())
                    skipWhitespace()
                    when (peek()) {
                        ',' -> index += 1
                        ']' -> {
                            index += 1
                            return result
                        }
                        else -> throw IllegalArgumentException("bad array")
                    }
                }
            } finally {
                depth -= 1
            }
        }

        private fun enterContainer() {
            depth += 1
            if (depth > MAX_NESTING_DEPTH) throw IllegalArgumentException("json nesting too deep")
        }

        private fun parseString(): String {
            expect('"')
            val result = StringBuilder()
            while (index < text.length) {
                val ch = text[index++]
                when (ch) {
                    '"' -> return result.toString()
                    '\\' -> {
                        if (index >= text.length) throw IllegalArgumentException("bad escape")
                        when (val escaped = text[index++]) {
                            '"' -> result.append('"')
                            '\\' -> result.append('\\')
                            '/' -> result.append('/')
                            'b' -> result.append('\b')
                            'f' -> result.append('\u000C')
                            'n' -> result.append('\n')
                            'r' -> result.append('\r')
                            't' -> result.append('\t')
                            'u' -> {
                                if (index + 4 > text.length) throw IllegalArgumentException("bad unicode")
                                val value = text.substring(index, index + 4).toIntOrNull(16)
                                    ?: throw IllegalArgumentException("bad unicode")
                                result.append(value.toChar())
                                index += 4
                            }
                            else -> throw IllegalArgumentException("bad escape $escaped")
                        }
                    }
                    else -> {
                        if (ch < ' ') throw IllegalArgumentException("control character")
                        result.append(ch)
                    }
                }
            }
            throw IllegalArgumentException("unterminated string")
        }

        private fun parseNumber(): Number {
            val start = index
            if (peek() == '-') index += 1
            if (peek() == '0') {
                index += 1
                if (peek()?.isDigit() == true) throw IllegalArgumentException("leading zero")
            } else {
                val digitStart = index
                while (index < text.length && text[index].isDigit()) index += 1
                if (index == digitStart) throw IllegalArgumentException("bad number")
            }
            var floating = false
            if (peek() == '.') {
                floating = true
                index += 1
                val fractionStart = index
                while (index < text.length && text[index].isDigit()) index += 1
                if (index == fractionStart) throw IllegalArgumentException("bad fraction")
            }
            if (peek() == 'e' || peek() == 'E') {
                floating = true
                index += 1
                if (peek() == '+' || peek() == '-') index += 1
                val exponentStart = index
                while (index < text.length && text[index].isDigit()) index += 1
                if (index == exponentStart) throw IllegalArgumentException("bad exponent")
            }
            val raw = text.substring(start, index)
            if (!floating) {
                return raw.toLongOrNull() ?: throw IllegalArgumentException("number overflow")
            }
            val value = raw.toDoubleOrNull() ?: throw IllegalArgumentException("bad number")
            if (!value.isFinite()) throw IllegalArgumentException("non-finite number")
            return value
        }

        private fun peek(): Char? = if (index < text.length) text[index] else null

        private fun expect(expected: Char) {
            if (peek() != expected) throw IllegalArgumentException("expected $expected")
            index += 1
        }
    }
}

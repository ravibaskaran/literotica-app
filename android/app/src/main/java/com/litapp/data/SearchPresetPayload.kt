package com.litapp.data

import com.litapp.core.validateSearchExclusions

/** Decoded, validated saved-search payload. Version 1 is the only shape. */
data class SavedSearchPayload(
    val query: String,
    val spec: SearchSpec,
    val languageId: Int,
)

/**
 * Pure Kotlin codec so saved-search payloads can be round-tripped on the JVM
 * without Android's `org.json` stubs.
 */
internal object SearchPresetCodec {
    private const val VERSION = 1

    fun encode(query: String, spec: SearchSpec, languageId: Int): String = MiniJson.encode(
        linkedMapOf(
            "version" to VERSION,
            "query" to query.trim(),
            "scope" to spec.scope.name,
            "sort" to spec.sort.name,
            "filters" to linkedMapOf(
                "categories" to spec.filters.categories.sorted(),
                "author" to spec.filters.author,
                "tags" to spec.filters.tags.sorted(),
                "popular" to spec.filters.popular,
                "winner" to spec.filters.winner,
                "editorsChoice" to spec.filters.editorsChoice,
                "liveSort" to spec.filters.liveSort,
                "excludedTags" to spec.filters.excludedTags.sorted(),
                "excludedCategories" to spec.filters.excludedCategories.sorted(),
                "hideRead" to spec.filters.hideRead,
                "exactPhrase" to spec.filters.exactPhrase,
            ),
            "languageId" to languageId,
        ),
    )

    fun decode(payload: String): SavedSearchPayload? {
        val root = try {
            MiniJson.parse(payload) as? Map<*, *>
        } catch (_: Exception) {
            null
        } ?: return null
        if ((root["version"] as? Number)?.toInt() != VERSION) return null
        val query = (root["query"] as? String)?.trim() ?: ""
        val scope = parseEnum<SearchScope>(root["scope"] as? String ?: "") ?: return null
        val sort = parseEnum<SearchSort>(root["sort"] as? String ?: "") ?: return null
        val languageId = (root["languageId"] as? Number)?.toInt() ?: 0
        if (languageId <= 0) return null
        val filtersJson = root["filters"] as? Map<*, *> ?: return null
        val filters = SearchFilters(
            categories = readStringSet(filtersJson, "categories") ?: return null,
            author = readOptionalString(filtersJson, "author"),
            tags = readStringSet(filtersJson, "tags") ?: return null,
            popular = filtersJson["popular"] as? Boolean ?: false,
            winner = filtersJson["winner"] as? Boolean ?: false,
            editorsChoice = filtersJson["editorsChoice"] as? Boolean ?: false,
            liveSort = readOptionalString(filtersJson, "liveSort"),
            excludedTags = readStringSet(filtersJson, "excludedTags") ?: return null,
            excludedCategories = readStringSet(filtersJson, "excludedCategories") ?: return null,
            hideRead = filtersJson["hideRead"] as? Boolean ?: false,
            exactPhrase = filtersJson["exactPhrase"] as? Boolean ?: false,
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

    private fun readOptionalString(json: Map<*, *>, key: String): String? {
        val value = json[key] ?: return null
        return (value as? String)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun readStringSet(json: Map<*, *>, key: String): Set<String>? {
        val value = json[key] ?: return emptySet()
        val array = value as? List<*> ?: return null
        val values = LinkedHashSet<String>()
        for (item in array) {
            val text = (item as? String)?.trim() ?: return null
            if (text.isEmpty() || text.length > 120) return null
            values.add(text)
        }
        return values
    }
}

/** Minimal JSON support for the fixed saved-search payload shape. */
private object MiniJson {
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
        }

        private fun parseArray(): List<Any?> {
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
            while (index < text.length && text[index].isDigit()) index += 1
            var floating = false
            if (peek() == '.') {
                floating = true
                index += 1
                while (index < text.length && text[index].isDigit()) index += 1
            }
            if (peek() == 'e' || peek() == 'E') {
                floating = true
                index += 1
                if (peek() == '+' || peek() == '-') index += 1
                while (index < text.length && text[index].isDigit()) index += 1
            }
            val raw = text.substring(start, index)
            if (raw.isEmpty() || raw == "-") throw IllegalArgumentException("bad number")
            return if (floating) raw.toDouble() else raw.toLong()
        }

        private fun peek(): Char? = if (index < text.length) text[index] else null

        private fun expect(expected: Char) {
            if (peek() != expected) throw IllegalArgumentException("expected $expected")
            index += 1
        }
    }
}

package com.litapp.litxdb

/** Minimal strict JSON model, parser and encoder for the isolated LitXDB client. */
sealed interface LitxdbJsonValue {
    data class Obj(val fields: Map<String, LitxdbJsonValue>) : LitxdbJsonValue
    data class Arr(val items: List<LitxdbJsonValue>) : LitxdbJsonValue
    data class Str(val value: String) : LitxdbJsonValue
    data class Num(val raw: String) : LitxdbJsonValue
    data class Bool(val value: Boolean) : LitxdbJsonValue
    data object Null : LitxdbJsonValue
}

object LitXdbJson {
    private const val MAX_DEPTH = 32

    fun encode(value: Any?): String = StringBuilder().also { write(value, it) }.toString()

    fun parseOrNull(text: String): LitxdbJsonValue? =
        try {
            parse(text)
        } catch (_: IllegalArgumentException) {
            null
        }

    fun parse(text: String): LitxdbJsonValue {
        val parser = Parser(text)
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.atEnd()) throw IllegalArgumentException("trailing json")
        return value
    }

    private fun write(value: Any?, out: StringBuilder) {
        when (value) {
            null -> out.append("null")
            is String -> writeString(value, out)
            is Boolean -> out.append(if (value) "true" else "false")
            is Number -> out.append(value.toString())
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((key, item) in value) {
                    if (!first) out.append(',')
                    first = false
                    writeString(key as? String ?: key.toString(), out)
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

    private class Parser(private val text: String) {
        private var index = 0
        private var depth = 0

        fun atEnd(): Boolean = index >= text.length

        fun skipWhitespace() {
            while (index < text.length) {
                when (text[index]) {
                    ' ', '\t', '\n', '\r' -> index += 1
                    else -> return
                }
            }
        }

        fun parseValue(): LitxdbJsonValue {
            skipWhitespace()
            if (atEnd()) throw IllegalArgumentException("empty json")
            return when (text[index]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> LitxdbJsonValue.Str(parseString())
                't' -> {
                    literal("true")
                    LitxdbJsonValue.Bool(true)
                }
                'f' -> {
                    literal("false")
                    LitxdbJsonValue.Bool(false)
                }
                'n' -> {
                    literal("null")
                    LitxdbJsonValue.Null
                }
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("unexpected token")
            }
        }

        private fun literal(word: String) {
            if (!text.startsWith(word, index)) throw IllegalArgumentException("bad literal")
            index += word.length
        }

        private fun peek(): Char {
            if (index >= text.length) throw IllegalArgumentException("unexpected end")
            return text[index]
        }

        private fun expect(ch: Char) {
            if (index >= text.length || text[index] != ch) throw IllegalArgumentException("expected $ch")
            index += 1
        }

        private fun enterContainer() {
            depth += 1
            if (depth > MAX_DEPTH) throw IllegalArgumentException("json nesting too deep")
        }

        private fun parseObject(): LitxdbJsonValue.Obj {
            enterContainer()
            try {
                expect('{')
                val fields = LinkedHashMap<String, LitxdbJsonValue>()
                skipWhitespace()
                if (peek() == '}') {
                    index += 1
                    return LitxdbJsonValue.Obj(fields)
                }
                while (true) {
                    skipWhitespace()
                    if (peek() != '"') throw IllegalArgumentException("expected key")
                    val key = parseString()
                    if (fields.containsKey(key)) throw IllegalArgumentException("duplicate key")
                    skipWhitespace()
                    expect(':')
                    fields[key] = parseValue()
                    skipWhitespace()
                    when (peek()) {
                        ',' -> index += 1
                        '}' -> {
                            index += 1
                            return LitxdbJsonValue.Obj(fields)
                        }
                        else -> throw IllegalArgumentException("bad object")
                    }
                }
            } finally {
                depth -= 1
            }
        }

        private fun parseArray(): LitxdbJsonValue.Arr {
            enterContainer()
            try {
                expect('[')
                val items = ArrayList<LitxdbJsonValue>()
                skipWhitespace()
                if (peek() == ']') {
                    index += 1
                    return LitxdbJsonValue.Arr(items)
                }
                while (true) {
                    items.add(parseValue())
                    skipWhitespace()
                    when (peek()) {
                        ',' -> index += 1
                        ']' -> {
                            index += 1
                            return LitxdbJsonValue.Arr(items)
                        }
                        else -> throw IllegalArgumentException("bad array")
                    }
                }
            } finally {
                depth -= 1
            }
        }

        private fun parseString(): String {
            expect('"')
            val result = StringBuilder()
            while (index < text.length) {
                val ch = text[index++]
                when {
                    ch == '"' -> return result.toString()
                    ch == '\\' -> {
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
                                if (index + 4 > text.length) throw IllegalArgumentException("bad unicode escape")
                                var code = 0
                                for (offset in 0 until 4) {
                                    val digit = hexValue(text[index + offset])
                                    if (digit < 0) throw IllegalArgumentException("bad unicode escape")
                                    code = (code shl 4) or digit
                                }
                                index += 4
                                result.append(code.toChar())
                            }
                            else -> throw IllegalArgumentException("bad escape")
                        }
                    }
                    ch < ' ' -> throw IllegalArgumentException("control character in string")
                    else -> result.append(ch)
                }
            }
            throw IllegalArgumentException("unterminated string")
        }

        private fun parseNumber(): LitxdbJsonValue.Num {
            val start = index
            if (index < text.length && text[index] == '-') index += 1
            if (index >= text.length) throw IllegalArgumentException("bad number")
            if (text[index] == '0') {
                index += 1
                if (index < text.length && text[index] in '0'..'9') throw IllegalArgumentException("leading zero")
            } else if (text[index] in '1'..'9') {
                index += 1
                while (index < text.length && text[index] in '0'..'9') index += 1
            } else {
                throw IllegalArgumentException("bad number")
            }
            if (index < text.length && text[index] == '.') {
                index += 1
                if (index >= text.length || text[index] !in '0'..'9') throw IllegalArgumentException("bad fraction")
                while (index < text.length && text[index] in '0'..'9') index += 1
            }
            if (index < text.length && (text[index] == 'e' || text[index] == 'E')) {
                index += 1
                if (index < text.length && (text[index] == '+' || text[index] == '-')) index += 1
                if (index >= text.length || text[index] !in '0'..'9') throw IllegalArgumentException("bad exponent")
                while (index < text.length && text[index] in '0'..'9') index += 1
            }
            return LitxdbJsonValue.Num(text.substring(start, index))
        }

        private fun hexValue(ch: Char): Int = when (ch) {
            in '0'..'9' -> ch.code - '0'.code
            in 'a'..'f' -> ch.code - 'a'.code + 10
            in 'A'..'F' -> ch.code - 'A'.code + 10
            else -> -1
        }
    }
}

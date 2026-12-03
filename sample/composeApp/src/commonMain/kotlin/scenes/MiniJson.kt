package io.tedd.cmp.hig.sample.scenes

/** scene json 전용 최소 파서(kotlinx-serialization 의존 회피). 결과: Map/List/String/Double/Boolean/null. */
internal class MiniJson(private val s: String) {
    private var i = 0

    fun parse(): Any? = value().also { ws(); require(i == s.length) { "json: trailing data at $i" } }

    private fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }

    private fun value(): Any? {
        ws()
        return when (val c = s[i]) {
            '{' -> obj()
            '[' -> arr()
            '"' -> str()
            't' -> lit("true", true)
            'f' -> lit("false", false)
            'n' -> lit("null", null)
            else -> if (c == '-' || c.isDigit()) num() else error("json: unexpected '$c' at $i")
        }
    }

    private fun lit(word: String, v: Any?): Any? { require(s.startsWith(word, i)) { "json: bad literal at $i" }; i += word.length; return v }

    private fun num(): Double { val st = i; while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++; return s.substring(st, i).toDouble() }

    private fun str(): String {
        val sb = StringBuilder(); i++
        while (s[i] != '"') {
            if (s[i] == '\\') {
                i++
                when (val e = s[i]) {
                    'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r')
                    'u' -> { sb.append(s.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }
                    else -> sb.append(e)
                }
            } else sb.append(s[i])
            i++
        }
        i++
        return sb.toString()
    }

    private fun arr(): List<Any?> {
        val out = ArrayList<Any?>(); i++; ws()
        if (s[i] == ']') { i++; return out }
        while (true) { out += value(); ws(); if (s[i++] == ']') return out }
    }

    private fun obj(): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>(); i++; ws()
        if (s[i] == '}') { i++; return out }
        while (true) { ws(); val k = str(); ws(); require(s[i++] == ':') { "json: ':' expected at $i" }; out[k] = value(); ws(); if (s[i++] == '}') return out }
    }
}

package io.tedd.cmp.hig.tokens.type

import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TypeGoldenTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "tools/gen_typetable.py").exists() }
    private val json = File(root, "goldens/ios-native/type.json")
    private val generated = File(root, "hig/tokens/src/commonMain/kotlin/io/tedd/cmp/hig/tokens/type/DynamicTypeTable.kt")

    @Test
    fun regeneratedOutputMatchesCheckedInByteForByte() {
        val out = File.createTempFile("DynamicTypeTable", ".kt")
        try {
            val p = ProcessBuilder("python3", File(root, "tools/gen_typetable.py").path, json.path, out.path)
                .redirectErrorStream(true).start()
            val log = p.inputStream.bufferedReader().readText()
            assertEquals(0, p.waitFor(), log)
            assertTrue(generated.readBytes().contentEquals(out.readBytes()), "DynamicTypeTable.kt 가 생성기 출력과 다름")
        } finally {
            out.delete()
        }
    }

    @Test
    fun tableEqualsTypeJson() {
        val d = parse(json.readText()) as Map<*, *>
        val cats = (d["categories"] as List<*>).map { it as String }
        val styles = (d["styles"] as List<*>).map { it as String }
        val table = d["table"] as Map<*, *>
        assertEquals(HigContentSize.entries.size, cats.size)
        assertEquals(HigTextStyle.entries.size, styles.size)
        fun w(v: Double) = listOf(0.0 to 400, 0.3 to 600, 0.4 to 700).minBy { abs(it.first - v) }.second
        var checked = 0
        for ((ci, c) in cats.withIndex()) for ((si, s) in styles.withIndex()) {
            val e = (table[c] as Map<*, *>)[s] as Map<*, *>
            val em = e["emphasized"] as Map<*, *>
            fun n(m: Map<*, *>, k: String) = (m[k] as? Double) ?: 0.0
            val spec = DynamicTypeTable.specs[ci][si]
            val tag = "$c/$s"
            assertEquals(HigContentSize.entries[ci].name.lowercase(), c.lowercase(), tag)
            assertEquals(HigTextStyle.entries[si].name.lowercase(), s.lowercase(), tag)
            assertEquals(n(e, "size").toFloat(), spec.size, 5e-4f, tag)
            assertEquals(n(e, "lineHeight").toFloat(), spec.lineHeight, 5e-4f, tag)
            assertEquals(n(e, "tracking").toFloat(), spec.tracking, 5e-4f, tag)
            assertEquals(w(n(e, "weight")), spec.weight, tag)
            assertEquals(w(n(em, "weight")), spec.emphasizedWeight, tag)
            assertEquals(n(em, "tracking").toFloat(), spec.emphasizedTracking, 5e-4f, tag)
            checked++
        }
        assertEquals(12 * 11, checked)
    }

    private fun parse(text: String): Any? {
        var i = 0
        fun ws() { while (text[i].isWhitespace()) i++ }
        fun value(): Any? {
            ws()
            return when (val c = text[i]) {
                '{' -> {
                    i++; val m = LinkedHashMap<String, Any?>()
                    ws(); if (text[i] == '}') { i++; return m }
                    while (true) {
                        ws(); val k = value() as String; ws(); i++
                        m[k] = value(); ws()
                        if (text[i++] == '}') return m
                    }
                    @Suppress("UNREACHABLE_CODE") m
                }
                '[' -> {
                    i++; val l = ArrayList<Any?>()
                    while (true) {
                        l += value(); ws()
                        if (text[i++] == ']') return l
                    }
                    @Suppress("UNREACHABLE_CODE") l
                }
                '"' -> { val e = text.indexOf('"', i + 1); val s = text.substring(i + 1, e); i = e + 1; s }
                else -> {
                    val s = i
                    while (text[i] !in ",}] \n") i++
                    text.substring(s, i).let { if (it == "null") null else it.toDouble() }
                }
            }
        }
        return value()
    }
}

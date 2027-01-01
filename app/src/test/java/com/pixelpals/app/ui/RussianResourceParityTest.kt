package com.pixelpals.app.ui

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Catch silent English fallbacks and format arguments lost in a translation. */
class RussianResourceParityTest {
    private val format = Regex("""%(?:[0-9]+[$])?[-+0-9.]*[sdf]""")

    @Test
    fun allPlayerAndDebugMessagesHaveCompatibleRussianResources() {
        for (source in listOf("main", "debug")) {
            val base = File("src/$source/res").let { if (it.isDirectory) it else File("app", it.path) }
            val original = messages(File(base, "values"))
            val translated = messages(File(base, "values-ru"))
            assertTrue(source, original.isNotEmpty())
            assertEquals(source, original.keys, translated.keys)
            for ((key, message) in original) {
                val russian = translated.getValue(key)
                when (message.tagName) {
                    "plurals" -> {
                        // English singular forms can omit a literal 1. Russian "one" includes 21, 31…
                        val reference = children(message).single { it.getAttribute("quantity") == "other" }
                        val variants = children(russian).associateBy { it.getAttribute("quantity") }
                        assertEquals(key, setOf("one", "few", "many", "other"), variants.keys)
                        variants.forEach { (quantity, item) ->
                            assertEquals("$key/$quantity", arguments(reference), arguments(item))
                        }
                    }
                    "string-array" -> assertEquals(
                        key, children(message).map(::arguments), children(russian).map(::arguments),
                    )
                    else -> assertEquals(key, arguments(message), arguments(russian))
                }
            }
        }
    }

    private fun arguments(element: Element): List<String> =
        format.findAll(element.textContent).map { it.value }.sorted().toList()

    private fun children(element: Element): List<Element> =
        (0 until element.childNodes.length).mapNotNull { element.childNodes.item(it) as? Element }

    private fun messages(directory: File): Map<String, Element> {
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        return directory.listFiles().orEmpty().filter { it.extension == "xml" }
            .flatMap { children(parser.parse(it).documentElement) }
            .filter { it.tagName in setOf("string", "string-array", "plurals") && it.getAttribute("translatable") != "false" }
            .associateBy { it.tagName + "/" + it.getAttribute("name") }
    }
}
